package launcher;

import javax.swing.*;
import javax.swing.border.*;
import javax.swing.filechooser.FileNameExtensionFilter;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.io.File;
import java.util.List;
import java.util.function.Consumer;

public class ProfilesManagerDialog extends JDialog {

    private final Config config;
    private final File baseGameDir;
    private final Consumer<ProfileManager.Profile> onProfileSelected;

    private final DefaultListModel<ProfileManager.Profile> listModel = new DefaultListModel<>();
    private final JList<ProfileManager.Profile> profileList;

    private McTheme.McButton duplicateBtn;
    private McTheme.McButton renameBtn;
    private McTheme.McButton exportBtn;
    private McTheme.McButton openFolderBtn;
    private McTheme.McButton deleteBtn;
    private McTheme.McButton selectBtn;

    public ProfilesManagerDialog(JFrame owner, Config config, Consumer<ProfileManager.Profile> onProfileSelected) {
        super(owner, I18n.t("prof.dlg_title"), true);
        this.config = config;
        this.baseGameDir = new File(config.getGameDir());
        this.onProfileSelected = onProfileSelected;

        setSize(620, 440);
        setMinimumSize(new Dimension(560, 390));
        setLocationRelativeTo(owner);

        JPanel root = new JPanel(new BorderLayout(0, 10));
        root.setBackground(McTheme.PANEL_SOLID);
        root.setBorder(new CompoundBorder(
                new LineBorder(McTheme.BORDER_OUTER, 2),
                new EmptyBorder(12, 14, 12, 14)
        ));

        // Header
        JPanel header = new JPanel(new GridLayout(2, 1, 0, 2));
        header.setOpaque(false);
        JLabel title = new JLabel(I18n.t("prof.dlg_title"));
        title.setFont(new Font("Segoe UI", Font.BOLD, 15));
        title.setForeground(McTheme.TEXT_PRIMARY);
        header.add(title);
        header.add(McTheme.createMutedLabel(I18n.t("prof.dlg_hint")));
        root.add(header, BorderLayout.NORTH);

        // Center: List on left + Action buttons column on right
        JPanel center = new JPanel(new BorderLayout(10, 0));
        center.setOpaque(false);

        profileList = new JList<>(listModel);
        profileList.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        profileList.setBackground(McTheme.SURFACE_RECESSED);
        profileList.setForeground(McTheme.TEXT_PRIMARY);
        profileList.setSelectionBackground(new Color(52, 92, 46));
        profileList.setSelectionForeground(Color.WHITE);
        profileList.setFixedCellHeight(42);
        profileList.setCellRenderer(new ProfileCellRenderer());
        profileList.addListSelectionListener(e -> syncButtons());
        profileList.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2) {
                    applySelectionAndClose();
                }
            }
        });

        JScrollPane scroll = new JScrollPane(profileList);
        scroll.setBorder(McTheme.createRecessedBorder());
        scroll.getViewport().setBackground(McTheme.SURFACE_RECESSED);
        McTheme.styleScrollPane(scroll);
        center.add(scroll, BorderLayout.CENTER);

        // Right action buttons column
        JPanel sideBtns = new JPanel(new GridBagLayout());
        sideBtns.setOpaque(false);
        GridBagConstraints g = new GridBagConstraints();
        g.gridx = 0;
        g.fill = GridBagConstraints.HORIZONTAL;
        g.weightx = 1.0;
        g.insets = new Insets(0, 0, 6, 0);

        McTheme.McButton createBtn = new McTheme.McButton(I18n.t("prof.create"), McTheme.ACCENT_GREEN, McTheme.ACCENT_GREEN_HOVER);
        createBtn.setPreferredSize(new Dimension(138, 30));
        createBtn.addActionListener(e -> onCreate());
        g.gridy = 0;
        sideBtns.add(createBtn, g);

        McTheme.McButton importBtn = new McTheme.McButton(I18n.t("prof.import"), new Color(44, 110, 62), new Color(56, 134, 78));
        importBtn.setPreferredSize(new Dimension(138, 30));
        importBtn.addActionListener(e -> onImport());
        g.gridy = 1;
        sideBtns.add(importBtn, g);

        exportBtn = new McTheme.McButton(I18n.t("prof.export"));
        exportBtn.setPreferredSize(new Dimension(138, 30));
        exportBtn.addActionListener(e -> onExport());
        g.gridy = 2;
        sideBtns.add(exportBtn, g);

        duplicateBtn = new McTheme.McButton(I18n.t("prof.duplicate"));
        duplicateBtn.setPreferredSize(new Dimension(138, 30));
        duplicateBtn.addActionListener(e -> onDuplicate());
        g.gridy = 3;
        sideBtns.add(duplicateBtn, g);

        renameBtn = new McTheme.McButton(I18n.t("prof.rename"));
        renameBtn.setPreferredSize(new Dimension(138, 30));
        renameBtn.addActionListener(e -> onRename());
        g.gridy = 4;
        sideBtns.add(renameBtn, g);

        openFolderBtn = new McTheme.McButton(I18n.t("prof.open_folder"));
        openFolderBtn.setPreferredSize(new Dimension(138, 30));
        openFolderBtn.addActionListener(e -> onOpenFolder());
        g.gridy = 5;
        sideBtns.add(openFolderBtn, g);

        deleteBtn = new McTheme.McButton(I18n.t("prof.delete"), McTheme.DANGER_BTN, McTheme.DANGER_BTN_HOVER);
        deleteBtn.setPreferredSize(new Dimension(138, 30));
        deleteBtn.addActionListener(e -> onDelete());
        g.gridy = 6;
        sideBtns.add(deleteBtn, g);

        g.gridy = 7;
        g.weighty = 1.0;
        sideBtns.add(Box.createVerticalGlue(), g);

        center.add(sideBtns, BorderLayout.EAST);
        root.add(center, BorderLayout.CENTER);

        // Footer
        JPanel footer = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        footer.setOpaque(false);

        selectBtn = new McTheme.McButton(I18n.t("prof.select"), McTheme.ACCENT_GREEN, McTheme.ACCENT_GREEN_HOVER);
        selectBtn.setPreferredSize(new Dimension(112, 32));
        selectBtn.addActionListener(e -> applySelectionAndClose());

        McTheme.McButton closeBtn = new McTheme.McButton(I18n.t("prof.close"));
        closeBtn.setPreferredSize(new Dimension(96, 32));
        closeBtn.addActionListener(e -> dispose());

        footer.add(selectBtn);
        footer.add(closeBtn);
        root.add(footer, BorderLayout.SOUTH);

        setContentPane(root);
        reloadList(config.getActiveProfileId());
    }

    private void reloadList(String selectId) {
        listModel.clear();
        List<ProfileManager.Profile> profiles = ProfileManager.listProfiles(baseGameDir, config);
        int idxToSelect = 0;
        for (int i = 0; i < profiles.size(); i++) {
            ProfileManager.Profile p = profiles.get(i);
            listModel.addElement(p);
            if (p.id.equalsIgnoreCase(selectId)) {
                idxToSelect = i;
            }
        }
        if (listModel.size() > 0) {
            profileList.setSelectedIndex(idxToSelect);
        }
        syncButtons();
    }

    private void syncButtons() {
        ProfileManager.Profile sel = profileList.getSelectedValue();
        boolean hasSel = sel != null;
        boolean mutable = hasSel && !sel.isDefault();
        selectBtn.setEnabled(hasSel);
        duplicateBtn.setEnabled(hasSel);
        exportBtn.setEnabled(hasSel);
        openFolderBtn.setEnabled(hasSel);
        renameBtn.setEnabled(mutable);
        deleteBtn.setEnabled(mutable);
    }

    private void applySelectionAndClose() {
        ProfileManager.Profile sel = profileList.getSelectedValue();
        if (sel != null && onProfileSelected != null) {
            onProfileSelected.accept(sel);
        }
        dispose();
    }

    private void onCreate() {
        String name = JOptionPane.showInputDialog(this, I18n.t("prof.new_prompt"),
                I18n.t("prof.dlg_title"), JOptionPane.PLAIN_MESSAGE);
        if (name == null || name.trim().isEmpty()) return;
        try {
            ProfileManager.Profile created = ProfileManager.createProfile(
                    baseGameDir,
                    name.trim(),
                    config.getVersion(),
                    config.isUseForge(),
                    config.isUseOptiFine(),
                    config.getRamMb(),
                    config.getPerformancePreset(),
                    config.getCustomJvmArgs()
            );
            reloadList(created.id);
            if (onProfileSelected != null) {
                onProfileSelected.accept(created);
            }
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, ex.getMessage(), I18n.t("set.err"), JOptionPane.ERROR_MESSAGE);
        }
    }

    private void onDuplicate() {
        ProfileManager.Profile sel = profileList.getSelectedValue();
        if (sel == null) return;
        String suggested = sel.getDisplayName() + (I18n.isEn() ? " Copy" : " (Копия)");
        String name = (String) JOptionPane.showInputDialog(this, I18n.t("prof.dup_prompt"),
                I18n.t("prof.dlg_title"), JOptionPane.PLAIN_MESSAGE, null, null, suggested);
        if (name == null || name.trim().isEmpty()) return;

        int copySavesOpt = JOptionPane.showConfirmDialog(this, I18n.t("prof.dup_saves_q"),
                I18n.t("prof.duplicate"), JOptionPane.YES_NO_CANCEL_OPTION);
        if (copySavesOpt == JOptionPane.CANCEL_OPTION || copySavesOpt == JOptionPane.CLOSED_OPTION) return;

        try {
            ProfileManager.Profile dup = ProfileManager.duplicateProfile(baseGameDir, sel, name.trim(), copySavesOpt == JOptionPane.YES_OPTION);
            reloadList(dup.id);
            if (onProfileSelected != null) {
                onProfileSelected.accept(dup);
            }
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, ex.getMessage(), I18n.t("set.err"), JOptionPane.ERROR_MESSAGE);
        }
    }

    private void onRename() {
        ProfileManager.Profile sel = profileList.getSelectedValue();
        if (sel == null || sel.isDefault()) {
            JOptionPane.showMessageDialog(this, I18n.t("prof.cant_del_def"), I18n.t("prof.dlg_title"), JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        String name = (String) JOptionPane.showInputDialog(this, I18n.t("prof.rename_prompt"),
                I18n.t("prof.rename"), JOptionPane.PLAIN_MESSAGE, null, null, sel.getDisplayName());
        if (name == null || name.trim().isEmpty()) return;
        try {
            ProfileManager.renameProfile(baseGameDir, sel, name.trim());
            reloadList(sel.id);
            if (sel.id.equalsIgnoreCase(config.getActiveProfileId()) && onProfileSelected != null) {
                onProfileSelected.accept(sel);
            }
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, ex.getMessage(), I18n.t("set.err"), JOptionPane.ERROR_MESSAGE);
        }
    }

    private void onExport() {
        ProfileManager.Profile sel = profileList.getSelectedValue();
        if (sel == null) return;

        int savesOpt = JOptionPane.showConfirmDialog(this, I18n.t("prof.exp_saves_q"),
                I18n.t("prof.export"), JOptionPane.YES_NO_CANCEL_OPTION);
        if (savesOpt == JOptionPane.CANCEL_OPTION || savesOpt == JOptionPane.CLOSED_OPTION) return;

        JFileChooser fc = new JFileChooser();
        fc.setDialogTitle(I18n.t("prof.export"));
        fc.setFileFilter(new FileNameExtensionFilter("Modpack ZIP (*.zip)", "zip"));
        fc.setSelectedFile(new File(ProfileManager.sanitizeId(sel.getDisplayName()) + ".zip"));
        if (fc.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) return;

        File out = fc.getSelectedFile();
        if (!out.getName().toLowerCase().endsWith(".zip")) {
            out = new File(out.getParentFile(), out.getName() + ".zip");
        }
        try {
            ProfileManager.exportProfileZip(baseGameDir, sel, out, savesOpt == JOptionPane.YES_OPTION);
            JOptionPane.showMessageDialog(this, I18n.tf("prof.exp_done", out.getAbsolutePath()),
                    I18n.t("set.done"), JOptionPane.INFORMATION_MESSAGE);
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, ex.getMessage(), I18n.t("set.err"), JOptionPane.ERROR_MESSAGE);
        }
    }

    private void onImport() {
        JFileChooser fc = new JFileChooser();
        fc.setDialogTitle(I18n.t("prof.import"));
        fc.setFileFilter(new FileNameExtensionFilter("Modpack ZIP (*.zip)", "zip"));
        if (fc.showOpenDialog(this) != JFileChooser.APPROVE_OPTION) return;

        try {
            ProfileManager.Profile imported = ProfileManager.importProfileZip(baseGameDir, fc.getSelectedFile());
            reloadList(imported.id);
            if (onProfileSelected != null) {
                onProfileSelected.accept(imported);
            }
            JOptionPane.showMessageDialog(this,
                    I18n.tf("prof.imp_done", imported.getDisplayName(), imported.getBadgesText()),
                    I18n.t("set.done"), JOptionPane.INFORMATION_MESSAGE);
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, ex.getMessage(), I18n.t("set.err"), JOptionPane.ERROR_MESSAGE);
        }
    }

    private void onOpenFolder() {
        ProfileManager.Profile sel = profileList.getSelectedValue();
        if (sel == null) return;
        File dir = ProfileManager.getInstanceDir(baseGameDir, sel.id);
        if (!dir.exists()) dir.mkdirs();
        try {
            Desktop.getDesktop().open(dir);
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, dir.getAbsolutePath(), I18n.t("set.err"), JOptionPane.ERROR_MESSAGE);
        }
    }

    private void onDelete() {
        ProfileManager.Profile sel = profileList.getSelectedValue();
        if (sel == null || sel.isDefault()) {
            JOptionPane.showMessageDialog(this, I18n.t("prof.cant_del_def"), I18n.t("prof.dlg_title"), JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        int res = JOptionPane.showConfirmDialog(this,
                I18n.tf("prof.del_confirm", sel.getDisplayName()),
                I18n.t("prof.delete"), JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
        if (res != JOptionPane.YES_OPTION) return;

        boolean wasActive = sel.id.equalsIgnoreCase(config.getActiveProfileId());
        ProfileManager.deleteProfile(baseGameDir, sel);
        reloadList(wasActive ? ProfileManager.DEFAULT_ID : config.getActiveProfileId());
        if (wasActive && onProfileSelected != null) {
            onProfileSelected.accept(ProfileManager.buildDefaultProfile(config));
        }
    }

    private class ProfileCellRenderer extends JPanel implements ListCellRenderer<ProfileManager.Profile> {
        private final JLabel nameLbl = new JLabel();
        private final JLabel metaLbl = new JLabel();
        private final JLabel activeBadge = new JLabel();

        ProfileCellRenderer() {
            setLayout(new BorderLayout(8, 2));
            setBorder(new EmptyBorder(4, 10, 4, 10));

            JPanel left = new JPanel(new GridLayout(2, 1, 0, 1));
            left.setOpaque(false);
            nameLbl.setFont(McTheme.FONT_BOLD);
            metaLbl.setFont(McTheme.FONT_SMALL);
            left.add(nameLbl);
            left.add(metaLbl);

            activeBadge.setFont(new Font("Segoe UI", Font.BOLD, 11));
            activeBadge.setHorizontalAlignment(SwingConstants.RIGHT);

            add(left, BorderLayout.CENTER);
            add(activeBadge, BorderLayout.EAST);
        }

        @Override
        public Component getListCellRendererComponent(JList<? extends ProfileManager.Profile> list,
                                                      ProfileManager.Profile value, int index,
                                                      boolean isSelected, boolean cellHasFocus) {
            if (isSelected) {
                setBackground(list.getSelectionBackground());
            } else {
                setBackground(index % 2 == 0 ? McTheme.SURFACE_RECESSED : new Color(28, 28, 28));
            }
            boolean isActive = value.id.equalsIgnoreCase(config.getActiveProfileId());
            nameLbl.setText(value.getDisplayName());
            nameLbl.setForeground(Color.WHITE);

            int modsCount = ProfileManager.countProfileMods(baseGameDir, value);
            metaLbl.setText(value.getBadgesText() + "   |   " + I18n.tf("prof.mods_cnt", modsCount));
            metaLbl.setForeground(isSelected ? new Color(220, 240, 220) : McTheme.TEXT_MUTED);

            if (isActive) {
                activeBadge.setText(I18n.isEn() ? "[ACTIVE]" : "[АКТИВНА]");
                activeBadge.setForeground(McTheme.ACCENT_GREEN_BRIGHT);
            } else {
                activeBadge.setText("");
            }
            return this;
        }
    }
}
