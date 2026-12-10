package launcher;

import javax.swing.*;
import javax.swing.border.*;
import javax.swing.filechooser.FileNameExtensionFilter;
import java.awt.*;
import java.awt.datatransfer.DataFlavor;
import java.awt.dnd.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.*;
import java.util.List;

public class ContentManagerPanel extends JPanel {

    public enum Mode {
        MODS,
        PACKS
    }

    public enum PackSubDir {
        RESOURCEPACKS("resourcepacks"),
        TEXTUREPACKS("texturepacks"),
        SHADERPACKS("shaderpacks");

        public final String folderName;
        PackSubDir(String folderName) {
            this.folderName = folderName;
        }
    }

    public static class ContentItem {
        public final File file;
        public final boolean enabled;
        public final boolean managedAuto;

        public ContentItem(File file, boolean enabled, boolean managedAuto) {
            this.file = file;
            this.enabled = enabled;
            this.managedAuto = managedAuto;
        }

        public String getDisplayName() {
            String n = file.getName();
            if (n.endsWith(".disabled")) {
                n = n.substring(0, n.length() - ".disabled".length());
            }
            if (managedAuto && n.startsWith("_launcher_OptiFine_")) {
                return n.substring("_launcher_".length()) + (I18n.isEn() ? " (auto)" : " (авто)");
            }
            return n;
        }

        public String getSizeLabel() {
            if (file.isDirectory()) return I18n.t("content.dir_size");
            long bytes = file.length();
            if (bytes >= 1024 * 1024) {
                return String.format(Locale.US, "%.1f MB", bytes / (1024.0 * 1024.0));
            }
            return Math.max(1, bytes / 1024) + " KB";
        }
    }

    private final Mode mode;
    private final Config config;
    private final Runnable onCountChanged;

    private final DefaultListModel<ContentItem> listModel = new DefaultListModel<>();
    private final JList<ContentItem> itemList;
    private final JLabel folderInfoLabel;
    private final JLabel emptyHintLabel;
    private JComboBox<String> packFolderCombo;
    private McTheme.McButton addBtn;

    private PackSubDir packSubDir = PackSubDir.RESOURCEPACKS;

    public ContentManagerPanel(Mode mode, Config config, Runnable onCountChanged) {
        this.mode = mode;
        this.config = config;
        this.onCountChanged = onCountChanged;

        setOpaque(false);
        setLayout(new BorderLayout(0, 8));
        setBorder(new EmptyBorder(10, 12, 10, 12));

        // Top info bar
        JPanel topBar = new JPanel(new BorderLayout(8, 0));
        topBar.setOpaque(false);

        JPanel leftInfo = new JPanel(new GridLayout(2, 1, 0, 2));
        leftInfo.setOpaque(false);

        JLabel title = new JLabel(mode == Mode.MODS ? I18n.t("content.mods_title") : I18n.t("content.packs_title"));
        title.setFont(new Font("Segoe UI", Font.BOLD, 14));
        title.setForeground(McTheme.TEXT_PRIMARY);
        leftInfo.add(title);

        folderInfoLabel = McTheme.createMutedLabel("");
        leftInfo.add(folderInfoLabel);
        topBar.add(leftInfo, BorderLayout.CENTER);

        if (mode == Mode.PACKS) {
            packFolderCombo = new JComboBox<>(new String[]{
                    I18n.t("content.rp_new"),
                    I18n.t("content.rp_old"),
                    I18n.t("content.rp_shaders")
            });
            McTheme.styleComboBox(packFolderCombo);
            packFolderCombo.setPreferredSize(new Dimension(250, 30));
            packFolderCombo.addActionListener(e -> {
                int idx = packFolderCombo.getSelectedIndex();
                if (idx == 1) packSubDir = PackSubDir.TEXTUREPACKS;
                else if (idx == 2) packSubDir = PackSubDir.SHADERPACKS;
                else packSubDir = PackSubDir.RESOURCEPACKS;
                if (addBtn != null) {
                    addBtn.setText(packSubDir == PackSubDir.SHADERPACKS ? I18n.t("content.add_shader") : I18n.t("content.add_pack"));
                }
                refresh();
            });
            topBar.add(packFolderCombo, BorderLayout.EAST);
        }

        add(topBar, BorderLayout.NORTH);

        // Center list + Drag & Drop zone
        itemList = new JList<>(listModel);
        itemList.setBackground(McTheme.SURFACE_RECESSED);
        itemList.setForeground(McTheme.TEXT_PRIMARY);
        itemList.setSelectionBackground(new Color(52, 92, 46));
        itemList.setSelectionForeground(Color.WHITE);
        itemList.setFixedCellHeight(30);
        itemList.setCellRenderer(new ContentCellRenderer());

        // Double click toggles mod enabled/disabled
        if (mode == Mode.MODS) {
            itemList.addMouseListener(new MouseAdapter() {
                @Override
                public void mouseClicked(MouseEvent e) {
                    if (e.getClickCount() == 2) {
                        toggleSelectedMods();
                    }
                }
            });
        }

        JScrollPane scrollPane = new JScrollPane(itemList);
        scrollPane.setBorder(McTheme.createRecessedBorder());
        scrollPane.getViewport().setBackground(McTheme.SURFACE_RECESSED);
        McTheme.styleScrollPane(scrollPane);

        JPanel centerWrap = new JPanel(new BorderLayout(0, 5));
        centerWrap.setOpaque(false);
        centerWrap.add(scrollPane, BorderLayout.CENTER);

        emptyHintLabel = McTheme.createMutedLabel(mode == Mode.MODS
                ? I18n.t("content.mods_hint")
                : I18n.t("content.packs_hint"));
        centerWrap.add(emptyHintLabel, BorderLayout.SOUTH);

        add(centerWrap, BorderLayout.CENTER);

        // Bottom Action Toolbar
        JPanel actions = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        actions.setOpaque(false);

        addBtn = new McTheme.McButton(
                mode == Mode.MODS ? I18n.t("content.add_mod") : I18n.t("content.add_pack"),
                McTheme.ACCENT_GREEN, McTheme.ACCENT_GREEN_HOVER);
        addBtn.addActionListener(e -> chooseAndAddFiles());
        actions.add(addBtn);

        if (mode == Mode.MODS) {
            McTheme.McButton browseBtn = new McTheme.McButton(I18n.t("modb.open_btn"), new Color(44, 110, 62), new Color(56, 134, 78));
            browseBtn.addActionListener(e -> openModBrowser());
            actions.add(browseBtn);

            McTheme.McButton toggleBtn = new McTheme.McButton(I18n.t("content.toggle"));
            toggleBtn.addActionListener(e -> toggleSelectedMods());
            actions.add(toggleBtn);
        }

        McTheme.McButton deleteBtn = new McTheme.McButton(I18n.t("content.delete"), McTheme.DANGER_BTN, McTheme.DANGER_BTN_HOVER);
        deleteBtn.addActionListener(e -> deleteSelectedItems());
        actions.add(deleteBtn);

        McTheme.McButton openFolderBtn = new McTheme.McButton(I18n.t("content.open_folder"));
        openFolderBtn.addActionListener(e -> openTargetFolder());
        actions.add(openFolderBtn);

        McTheme.McButton refreshBtn = new McTheme.McButton(I18n.t("content.refresh"));
        refreshBtn.addActionListener(e -> refresh());
        actions.add(refreshBtn);

        add(actions, BorderLayout.SOUTH);

        installDragAndDrop(this);
        installDragAndDrop(itemList);
        installDragAndDrop(scrollPane);

        refresh();
    }

    public void syncPackFolderForVersion(String versionId) {
        if (mode != Mode.PACKS || packFolderCombo == null) return;
        if (packSubDir == PackSubDir.SHADERPACKS) return; // Don't yank user out of shaderpacks view
        boolean legacy = MojangAPI.isLegacyTexturePackVersion(versionId);
        PackSubDir wanted = legacy ? PackSubDir.TEXTUREPACKS : PackSubDir.RESOURCEPACKS;
        if (wanted != packSubDir) {
            packSubDir = wanted;
            packFolderCombo.setSelectedIndex(legacy ? 1 : 0);
            refresh();
        }
    }

    public void selectShaderPacks() {
        if (mode != Mode.PACKS || packFolderCombo == null) return;
        packSubDir = PackSubDir.SHADERPACKS;
        packFolderCombo.setSelectedIndex(2);
        refresh();
    }

    public void selectResourcePacksForVersion(String versionId) {
        if (mode != Mode.PACKS || packFolderCombo == null) return;
        boolean legacy = MojangAPI.isLegacyTexturePackVersion(versionId);
        packSubDir = legacy ? PackSubDir.TEXTUREPACKS : PackSubDir.RESOURCEPACKS;
        packFolderCombo.setSelectedIndex(legacy ? 1 : 0);
        refresh();
    }

    public File getTargetDir() {
        File gameDir = config.getActiveInstanceDir();
        if (mode == Mode.MODS) {
            return new File(gameDir, "mods");
        }
        return new File(gameDir, packSubDir.folderName);
    }

    public int getItemCount() {
        int count = 0;
        for (int i = 0; i < listModel.size(); i++) {
            ContentItem item = listModel.get(i);
            if (!item.managedAuto) {
                count++;
            }
        }
        return count;
    }

    public void refresh() {
        File dir = getTargetDir();
        folderInfoLabel.setText(I18n.t("content.folder_lbl") + dir.getAbsolutePath());

        listModel.clear();
        if (dir.exists() && dir.isDirectory()) {
            File[] files = dir.listFiles();
            if (files != null) {
                Arrays.sort(files, Comparator.comparing(f -> f.getName().toLowerCase(Locale.ROOT)));
                for (File f : files) {
                    String lower = f.getName().toLowerCase(Locale.ROOT);
                    if (mode == Mode.MODS) {
                        if (!f.isFile()) continue;
                        boolean isDisabled = lower.endsWith(".jar.disabled") || lower.endsWith(".zip.disabled");
                        boolean isEnabled = lower.endsWith(".jar") || lower.endsWith(".zip");
                        if (!isEnabled && !isDisabled) continue;
                        boolean managed = f.getName().startsWith("_launcher_OptiFine_");
                        listModel.addElement(new ContentItem(f, isEnabled, managed));
                    } else {
                        if (f.isFile() && lower.endsWith(".zip")) {
                            listModel.addElement(new ContentItem(f, true, false));
                        } else if (f.isDirectory() && !f.getName().startsWith(".")) {
                            listModel.addElement(new ContentItem(f, true, false));
                        }
                    }
                }
            }
        }

        if (onCountChanged != null) {
            onCountChanged.run();
        }
    }

    private void openModBrowser() {
        Window owner = SwingUtilities.getWindowAncestor(this);
        ModBrowserDialog dlg = new ModBrowserDialog(owner, config, config.getVersion(), getTargetDir(), this::refresh);
        dlg.setVisible(true);
    }

    private void chooseAndAddFiles() {
        JFileChooser chooser = new JFileChooser();
        chooser.setMultiSelectionEnabled(true);
        chooser.setDialogTitle(mode == Mode.MODS
                ? (I18n.isEn() ? "Select mod files (.jar / .zip)" : "Выберите файлы модов (.jar / .zip)")
                : (I18n.isEn() ? "Select resource packs (.zip)" : "Выберите текстурпаки (.zip)"));
        if (mode == Mode.MODS) {
            chooser.setFileFilter(new FileNameExtensionFilter(
                    I18n.isEn() ? "Minecraft Mods (*.jar, *.zip)" : "Моды Minecraft (*.jar, *.zip)", "jar", "zip"));
        } else {
            chooser.setFileFilter(new FileNameExtensionFilter(
                    I18n.isEn() ? "Texture / Resource Packs (*.zip)" : "Текстурпаки / Ресурспаки (*.zip)", "zip"));
        }
        if (chooser.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
            File[] selected = chooser.getSelectedFiles();
            if (selected != null && selected.length > 0) {
                importFiles(Arrays.asList(selected));
            }
        }
    }

    private void importFiles(List<File> files) {
        File dir = getTargetDir();
        if (!dir.exists()) {
            dir.mkdirs();
        }
        int copied = 0;
        int skipped = 0;
        for (File src : files) {
            if (src == null || !src.exists() || !src.isFile()) {
                skipped++;
                continue;
            }
            String lower = src.getName().toLowerCase(Locale.ROOT);
            boolean valid = (mode == Mode.MODS)
                    ? (lower.endsWith(".jar") || lower.endsWith(".zip"))
                    : lower.endsWith(".zip");
            if (!valid) {
                skipped++;
                continue;
            }
            try {
                File dest = new File(dir, src.getName());
                Files.copy(src.toPath(), dest.toPath(), StandardCopyOption.REPLACE_EXISTING);
                copied++;
            } catch (Exception ex) {
                JOptionPane.showMessageDialog(this,
                        "Не удалось скопировать " + src.getName() + ":\n" + ex.getMessage(),
                        "Ошибка копирования", JOptionPane.ERROR_MESSAGE);
            }
        }
        refresh();
        if (copied > 0) {
            emptyHintLabel.setText(I18n.tf("content.added", copied) + (skipped > 0 ? (I18n.isEn() ? " (skipped: " : " (пропущено: ") + skipped + ")" : ""));
        } else if (skipped > 0) {
            emptyHintLabel.setText(mode == Mode.MODS
                    ? (I18n.isEn() ? "Only .jar and .zip files are supported" : "Поддерживаются только файлы .jar и .zip")
                    : (I18n.isEn() ? "Only .zip archives are supported" : "Поддерживаются только архивы .zip"));
        }
    }

    private void toggleSelectedMods() {
        List<ContentItem> selected = itemList.getSelectedValuesList();
        if (selected.isEmpty()) return;
        for (ContentItem item : selected) {
            if (item.managedAuto) continue;
            File f = item.file;
            File target;
            if (item.enabled) {
                target = new File(f.getParentFile(), f.getName() + ".disabled");
            } else {
                String name = f.getName();
                if (name.endsWith(".disabled")) {
                    name = name.substring(0, name.length() - ".disabled".length());
                }
                target = new File(f.getParentFile(), name);
            }
            f.renameTo(target);
        }
        refresh();
    }

    private void deleteSelectedItems() {
        List<ContentItem> selected = itemList.getSelectedValuesList();
        if (selected.isEmpty()) return;

        int res = JOptionPane.showConfirmDialog(this,
                I18n.tf("content.del_confirm", selected.size()),
                I18n.t("content.del_title"), JOptionPane.YES_NO_OPTION);
        if (res != JOptionPane.YES_OPTION) return;

        for (ContentItem item : selected) {
            deleteRecursively(item.file);
        }
        refresh();
    }

    private void deleteRecursively(File f) {
        if (f.isDirectory()) {
            File[] children = f.listFiles();
            if (children != null) {
                for (File c : children) {
                    deleteRecursively(c);
                }
            }
        }
        f.delete();
    }

    private void openTargetFolder() {
        File dir = getTargetDir();
        if (!dir.exists()) {
            dir.mkdirs();
        }
        try {
            Desktop.getDesktop().open(dir);
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, "Не удалось открыть папку:\n" + dir.getAbsolutePath(),
                    "Ошибка", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void installDragAndDrop(Component comp) {
        new DropTarget(comp, new DropTargetAdapter() {
            @Override
            public void dragOver(DropTargetDragEvent dtde) {
                if (dtde.isDataFlavorSupported(DataFlavor.javaFileListFlavor)) {
                    dtde.acceptDrag(DnDConstants.ACTION_COPY);
                } else {
                    dtde.rejectDrag();
                }
            }

            @Override
            @SuppressWarnings("unchecked")
            public void drop(DropTargetDropEvent dtde) {
                try {
                    if (dtde.isDataFlavorSupported(DataFlavor.javaFileListFlavor)) {
                        dtde.acceptDrop(DnDConstants.ACTION_COPY);
                        List<File> files = (List<File>) dtde.getTransferable().getTransferData(DataFlavor.javaFileListFlavor);
                        importFiles(files);
                        dtde.dropComplete(true);
                    } else {
                        dtde.rejectDrop();
                    }
                } catch (Exception ex) {
                    dtde.dropComplete(false);
                }
            }
        });
    }

    private class ContentCellRenderer extends JPanel implements ListCellRenderer<ContentItem> {
        private final JLabel statusBadge = new JLabel();
        private final JLabel nameLabel = new JLabel();
        private final JLabel sizeLabel = new JLabel();

        ContentCellRenderer() {
            setLayout(new BorderLayout(8, 0));
            setBorder(new EmptyBorder(4, 8, 4, 10));

            statusBadge.setFont(new Font("Segoe UI", Font.BOLD, 11));
            statusBadge.setPreferredSize(new Dimension(54, 18));
            statusBadge.setHorizontalAlignment(SwingConstants.CENTER);

            nameLabel.setFont(McTheme.FONT_REGULAR);
            sizeLabel.setFont(McTheme.FONT_SMALL);
            sizeLabel.setHorizontalAlignment(SwingConstants.RIGHT);

            add(statusBadge, BorderLayout.WEST);
            add(nameLabel, BorderLayout.CENTER);
            add(sizeLabel, BorderLayout.EAST);
        }

        @Override
        public Component getListCellRendererComponent(JList<? extends ContentItem> list, ContentItem value,
                                                      int index, boolean isSelected, boolean cellHasFocus) {
            if (isSelected) {
                setBackground(list.getSelectionBackground());
            } else {
                setBackground(index % 2 == 0 ? McTheme.SURFACE_RECESSED : new Color(28, 28, 28));
            }

            if (mode == Mode.MODS) {
                statusBadge.setVisible(true);
                if (value.managedAuto) {
                    statusBadge.setText(I18n.t("content.auto"));
                    statusBadge.setForeground(McTheme.BLUE_BADGE);
                } else if (value.enabled) {
                    statusBadge.setText(I18n.t("content.on"));
                    statusBadge.setForeground(McTheme.ACCENT_GREEN_BRIGHT);
                } else {
                    statusBadge.setText(I18n.t("content.off"));
                    statusBadge.setForeground(McTheme.TEXT_DISABLED);
                }
            } else {
                statusBadge.setVisible(true);
                if (packSubDir == PackSubDir.SHADERPACKS) {
                    statusBadge.setText("[SHDR]");
                    statusBadge.setForeground(new Color(185, 130, 255));
                } else {
                    statusBadge.setText("[ZIP]");
                    statusBadge.setForeground(McTheme.GOLD_BADGE);
                }
            }

            nameLabel.setText(value.getDisplayName());
            nameLabel.setForeground(value.enabled ? McTheme.TEXT_PRIMARY : McTheme.TEXT_DISABLED);

            sizeLabel.setText(value.getSizeLabel());
            sizeLabel.setForeground(isSelected ? Color.WHITE : McTheme.TEXT_MUTED);
            return this;
        }
    }
}
