package launcher;

import javax.swing.*;
import javax.swing.border.*;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.io.File;
import java.net.URI;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class ModBrowserDialog extends JDialog {

    private final Config config;
    private final String mcVersion;
    private final File targetModsDir;
    private final Runnable onModInstalled;

    private final JComboBox<ModCatalogService.Source> sourceCombo;
    private final JTextField searchField;
    private final McTheme.McButton searchBtn;
    private final McTheme.McButton cfKeyBtn;

    private final DefaultListModel<ModCatalogService.ModEntry> listModel = new DefaultListModel<>();
    private final JList<ModCatalogService.ModEntry> modList;
    private final JLabel statusLabel;
    private final McTheme.McButton loadMoreBtn;
    private final McTheme.McButton installBtn;
    private final McTheme.McButton openPageBtn;

    private final ExecutorService iconPool = Executors.newFixedThreadPool(4);
    private volatile boolean busy = false;
    private int currentOffset = 0;
    private int totalHits = 0;
    private static final int PAGE_SIZE = 50;

    public ModBrowserDialog(Window owner, Config config, String mcVersion, File targetModsDir, Runnable onModInstalled) {
        super(owner, I18n.t("modb.title"), ModalityType.APPLICATION_MODAL);
        this.config = config;
        this.mcVersion = (mcVersion == null || mcVersion.trim().isEmpty()) ? "1.12.2" : mcVersion.trim();
        this.targetModsDir = targetModsDir;
        this.onModInstalled = onModInstalled;

        setSize(730, 520);
        setMinimumSize(new Dimension(640, 440));
        setLocationRelativeTo(owner);

        JPanel root = new JPanel(new BorderLayout(0, 8));
        root.setBackground(McTheme.PANEL_SOLID);
        root.setBorder(new CompoundBorder(
                new LineBorder(McTheme.BORDER_OUTER, 2),
                new EmptyBorder(12, 14, 12, 14)
        ));

        // Top Search Toolbar
        JPanel topWrap = new JPanel(new BorderLayout(0, 5));
        topWrap.setOpaque(false);

        JPanel searchRow = new JPanel(new BorderLayout(6, 0));
        searchRow.setOpaque(false);

        sourceCombo = new JComboBox<>(ModCatalogService.Source.values());
        McTheme.styleComboBox(sourceCombo);
        sourceCombo.setPreferredSize(new Dimension(126, 30));
        searchRow.add(sourceCombo, BorderLayout.WEST);

        searchField = McTheme.createTextField("", 24);
        searchField.setPreferredSize(new Dimension(280, 30));
        searchField.addActionListener(e -> triggerSearch());
        searchRow.add(searchField, BorderLayout.CENTER);

        JPanel rightTop = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        rightTop.setOpaque(false);

        searchBtn = new McTheme.McButton(I18n.t("modb.search_btn"), McTheme.ACCENT_GREEN, McTheme.ACCENT_GREEN_HOVER);
        searchBtn.setPreferredSize(new Dimension(92, 30));
        searchBtn.addActionListener(e -> triggerSearch());
        rightTop.add(searchBtn);

        cfKeyBtn = new McTheme.McButton(I18n.t("modb.cf_key_btn"));
        cfKeyBtn.setFont(McTheme.FONT_SMALL);
        cfKeyBtn.setPreferredSize(new Dimension(102, 30));
        cfKeyBtn.setVisible(false);
        cfKeyBtn.addActionListener(e -> promptCurseForgeApiKey());
        rightTop.add(cfKeyBtn);

        searchRow.add(rightTop, BorderLayout.EAST);
        topWrap.add(searchRow, BorderLayout.NORTH);

        JLabel infoLbl = McTheme.createMutedLabel(
                (I18n.isEn() ? "Target: Minecraft " : "Для версии: Minecraft ")
                        + this.mcVersion + " (Forge)   |   " + targetModsDir.getAbsolutePath());
        topWrap.add(infoLbl, BorderLayout.SOUTH);
        root.add(topWrap, BorderLayout.NORTH);

        sourceCombo.addActionListener(e -> {
            ModCatalogService.Source s = (ModCatalogService.Source) sourceCombo.getSelectedItem();
            cfKeyBtn.setVisible(s == ModCatalogService.Source.CURSEFORGE);
            topWrap.revalidate();
            triggerSearch();
        });

        // Center Mod List
        modList = new JList<>(listModel);
        modList.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        modList.setBackground(McTheme.SURFACE_RECESSED);
        modList.setForeground(McTheme.TEXT_PRIMARY);
        modList.setSelectionBackground(new Color(52, 92, 46));
        modList.setSelectionForeground(Color.WHITE);
        modList.setFixedCellHeight(52);
        modList.setCellRenderer(new ModEntryCellRenderer());
        modList.addListSelectionListener(e -> syncActionButtons());
        modList.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2 && !busy) {
                    installSelectedMod();
                }
            }
        });

        JScrollPane scroll = new JScrollPane(modList);
        scroll.setBorder(McTheme.createRecessedBorder());
        scroll.getViewport().setBackground(McTheme.SURFACE_RECESSED);
        McTheme.styleScrollPane(scroll);
        root.add(scroll, BorderLayout.CENTER);

        // Footer
        JPanel footer = new JPanel(new BorderLayout(8, 0));
        footer.setOpaque(false);

        statusLabel = McTheme.createMutedLabel("");
        footer.add(statusLabel, BorderLayout.CENTER);

        JPanel btns = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        btns.setOpaque(false);

        loadMoreBtn = new McTheme.McButton(I18n.t("modb.load_more"));
        loadMoreBtn.setPreferredSize(new Dimension(88, 32));
        loadMoreBtn.setEnabled(false);
        loadMoreBtn.addActionListener(e -> runSearch(true));

        installBtn = new McTheme.McButton(I18n.t("modb.install_btn"), McTheme.ACCENT_GREEN, McTheme.ACCENT_GREEN_HOVER);
        installBtn.setPreferredSize(new Dimension(112, 32));
        installBtn.setEnabled(false);
        installBtn.addActionListener(e -> installSelectedMod());

        openPageBtn = new McTheme.McButton(I18n.t("modb.page_btn"));
        openPageBtn.setPreferredSize(new Dimension(114, 32));
        openPageBtn.addActionListener(e -> openSelectedOrWebSearch());

        McTheme.McButton closeBtn = new McTheme.McButton(I18n.t("prof.close"));
        closeBtn.setPreferredSize(new Dimension(86, 32));
        closeBtn.addActionListener(e -> dispose());

        btns.add(loadMoreBtn);
        btns.add(installBtn);
        btns.add(openPageBtn);
        btns.add(closeBtn);
        footer.add(btns, BorderLayout.EAST);

        root.add(footer, BorderLayout.SOUTH);
        setContentPane(root);

        addWindowListener(new java.awt.event.WindowAdapter() {
            @Override
            public void windowClosed(java.awt.event.WindowEvent e) {
                iconPool.shutdownNow();
            }
        });

        // Initial load of top popular mods
        triggerSearch();
    }

    private void syncActionButtons() {
        ModCatalogService.ModEntry sel = modList.getSelectedValue();
        installBtn.setEnabled(!busy && sel != null);
        loadMoreBtn.setEnabled(!busy && listModel.size() > 0 && listModel.size() < totalHits);
    }

    private void promptCurseForgeApiKey() {
        String key = (String) JOptionPane.showInputDialog(
                this,
                I18n.t("modb.cf_key_prompt"),
                I18n.t("modb.cf_key_btn"),
                JOptionPane.PLAIN_MESSAGE,
                null,
                null,
                config.getCurseForgeApiKey()
        );
        if (key == null) return;
        config.setCurseForgeApiKey(key.trim());
        config.save();
        if (!config.getCurseForgeApiKey().isEmpty()) {
            triggerSearch();
        }
    }

    private void triggerSearch() {
        runSearch(false);
    }

    private void runSearch(boolean append) {
        if (busy) return;
        ModCatalogService.Source src = (ModCatalogService.Source) sourceCombo.getSelectedItem();
        if (src == null) src = ModCatalogService.Source.MODRINTH;
        final ModCatalogService.Source activeSource = src;
        final String query = searchField.getText().trim();

        if (activeSource == ModCatalogService.Source.CURSEFORGE && config.getCurseForgeApiKey().isEmpty()) {
            listModel.clear();
            totalHits = 0;
            currentOffset = 0;
            statusLabel.setForeground(McTheme.GOLD_BADGE);
            statusLabel.setText(I18n.isEn()
                    ? "CurseForge requires a free API key ('CF API Key') or click 'Open Page'."
                    : "Для CurseForge нужен бесплатный ключ («API ключ CF») или «Открыть сайт».");
            syncActionButtons();
            return;
        }

        if (!append) {
            currentOffset = 0;
            totalHits = 0;
        }
        final int offsetToUse = currentOffset;

        busy = true;
        searchBtn.setEnabled(false);
        installBtn.setEnabled(false);
        loadMoreBtn.setEnabled(false);
        statusLabel.setForeground(McTheme.TEXT_MUTED);
        statusLabel.setText(I18n.t("modb.searching"));

        new Thread(() -> {
            try {
                ModCatalogService.SearchPage page;
                if (activeSource == ModCatalogService.Source.CURSEFORGE) {
                    page = ModCatalogService.searchCurseForgePage(config.getCurseForgeApiKey(), query, mcVersion, true, offsetToUse, PAGE_SIZE);
                } else {
                    page = ModCatalogService.searchModrinthPage(query, mcVersion, true, offsetToUse, PAGE_SIZE);
                }
                SwingUtilities.invokeLater(() -> {
                    if (!append) {
                        listModel.clear();
                    }
                    for (ModCatalogService.ModEntry m : page.entries) {
                        listModel.addElement(m);
                    }
                    currentOffset = listModel.size();
                    totalHits = page.totalHits;

                    if (listModel.isEmpty()) {
                        statusLabel.setForeground(McTheme.GOLD_BADGE);
                        statusLabel.setText(I18n.t("modb.none"));
                    } else {
                        if (!append) modList.setSelectedIndex(0);
                        statusLabel.setForeground(McTheme.ACCENT_GREEN_BRIGHT);
                        statusLabel.setText(I18n.tf("modb.found", listModel.size(), totalHits, mcVersion));
                        prefetchIcons(page.entries);
                    }
                    busy = false;
                    searchBtn.setEnabled(true);
                    syncActionButtons();
                });
            } catch (Exception ex) {
                SwingUtilities.invokeLater(() -> {
                    if (!append) listModel.clear();
                    statusLabel.setForeground(new Color(240, 110, 110));
                    statusLabel.setText(ex.getMessage());
                    busy = false;
                    searchBtn.setEnabled(true);
                    syncActionButtons();
                });
            }
        }, "ModSearchThread").start();
    }

    private void prefetchIcons(List<ModCatalogService.ModEntry> entries) {
        for (ModCatalogService.ModEntry m : entries) {
            if (m.iconUrl == null || m.iconUrl.isEmpty() || ModCatalogService.getCachedIcon(m.iconUrl) != null) {
                continue;
            }
            if (iconPool.isShutdown()) break;
            iconPool.submit(() -> {
                BufferedImage img = ModCatalogService.loadIcon(m.iconUrl);
                if (img != null) {
                    SwingUtilities.invokeLater(modList::repaint);
                }
            });
        }
    }

    private void installSelectedMod() {
        ModCatalogService.ModEntry sel = modList.getSelectedValue();
        if (sel == null || busy) return;

        busy = true;
        searchBtn.setEnabled(false);
        installBtn.setEnabled(false);
        statusLabel.setForeground(McTheme.GOLD_BADGE);
        statusLabel.setText(I18n.tf("modb.installing", sel.title));

        new Thread(() -> {
            try {
                ModCatalogService.InstallResult res;
                if (sel.source == ModCatalogService.Source.CURSEFORGE) {
                    res = ModCatalogService.installCurseForgeMod(
                            config.getCurseForgeApiKey(), sel, mcVersion, true, targetModsDir,
                            s -> SwingUtilities.invokeLater(() -> statusLabel.setText(s)));
                } else {
                    res = ModCatalogService.installModrinthMod(
                            sel, mcVersion, true, targetModsDir,
                            s -> SwingUtilities.invokeLater(() -> statusLabel.setText(s)));
                }
                SwingUtilities.invokeLater(() -> {
                    busy = false;
                    searchBtn.setEnabled(true);
                    syncActionButtons();
                    statusLabel.setForeground(McTheme.ACCENT_GREEN_BRIGHT);
                    String summary = String.join(", ", res.installedFiles);
                    statusLabel.setText(I18n.tf("modb.installed", summary));
                    if (onModInstalled != null) {
                        onModInstalled.run();
                    }
                });
            } catch (Exception ex) {
                SwingUtilities.invokeLater(() -> {
                    busy = false;
                    searchBtn.setEnabled(true);
                    syncActionButtons();
                    statusLabel.setForeground(new Color(240, 110, 110));
                    statusLabel.setText(ex.getMessage());
                    JOptionPane.showMessageDialog(ModBrowserDialog.this, ex.getMessage(),
                            I18n.t("set.err"), JOptionPane.WARNING_MESSAGE);
                });
            }
        }, "ModInstallThread").start();
    }

    private void openSelectedOrWebSearch() {
        ModCatalogService.ModEntry sel = modList.getSelectedValue();
        String url;
        if (sel != null && sel.pageUrl != null && !sel.pageUrl.isEmpty()) {
            url = sel.pageUrl;
        } else if (sourceCombo.getSelectedItem() == ModCatalogService.Source.CURSEFORGE) {
            url = ModCatalogService.buildCurseForgeWebSearchUrl(searchField.getText(), mcVersion);
        } else {
            url = "https://modrinth.com/mods?v=" + mcVersion + "&g=categories:forge";
        }
        try {
            if (Desktop.isDesktopSupported()) {
                Desktop.getDesktop().browse(URI.create(url));
            }
        } catch (Exception ignored) {}
    }

    private static class ModEntryCellRenderer extends JPanel implements ListCellRenderer<ModCatalogService.ModEntry> {
        private final JLabel iconLbl = new JLabel();
        private final JLabel titleLbl = new JLabel();
        private final JLabel descLbl = new JLabel();
        private final JLabel metaLbl = new JLabel();

        ModEntryCellRenderer() {
            setLayout(new BorderLayout(10, 0));
            setBorder(new EmptyBorder(6, 10, 6, 10));

            iconLbl.setPreferredSize(new Dimension(38, 38));
            iconLbl.setHorizontalAlignment(SwingConstants.CENTER);
            iconLbl.setOpaque(true);
            iconLbl.setBackground(new Color(28, 28, 28));
            iconLbl.setBorder(new LineBorder(McTheme.BORDER_LIGHT, 1));
            add(iconLbl, BorderLayout.WEST);

            JPanel mid = new JPanel(new GridLayout(2, 1, 0, 2));
            mid.setOpaque(false);
            titleLbl.setFont(McTheme.FONT_BOLD);
            descLbl.setFont(McTheme.FONT_SMALL);
            mid.add(titleLbl);
            mid.add(descLbl);
            add(mid, BorderLayout.CENTER);

            metaLbl.setFont(McTheme.FONT_SMALL);
            metaLbl.setHorizontalAlignment(SwingConstants.RIGHT);
            add(metaLbl, BorderLayout.EAST);
        }

        @Override
        public Component getListCellRendererComponent(JList<? extends ModCatalogService.ModEntry> list,
                                                      ModCatalogService.ModEntry value, int index,
                                                      boolean isSelected, boolean cellHasFocus) {
            setBackground(isSelected
                    ? list.getSelectionBackground()
                    : (index % 2 == 0 ? McTheme.SURFACE_RECESSED : new Color(28, 28, 28)));

            BufferedImage icon = ModCatalogService.getCachedIcon(value.iconUrl);
            if (icon != null) {
                iconLbl.setIcon(new ImageIcon(icon));
                iconLbl.setText("");
            } else {
                iconLbl.setIcon(null);
                iconLbl.setText(value.source == ModCatalogService.Source.CURSEFORGE ? "CF" : "MR");
                iconLbl.setForeground(value.source == ModCatalogService.Source.CURSEFORGE ? McTheme.GOLD_BADGE : McTheme.ACCENT_GREEN_BRIGHT);
            }

            titleLbl.setText(value.title + (value.author.isEmpty() ? "" : "  by " + value.author));
            titleLbl.setForeground(Color.WHITE);

            String desc = value.description.replace('\n', ' ').trim();
            if (desc.length() > 90) desc = desc.substring(0, 87) + "...";
            descLbl.setText(desc);
            descLbl.setForeground(isSelected ? new Color(225, 242, 225) : McTheme.TEXT_MUTED);

            metaLbl.setText(value.formatDownloads() + " DL");
            metaLbl.setForeground(isSelected ? Color.WHITE : McTheme.GOLD_BADGE);
            return this;
        }
    }
}
