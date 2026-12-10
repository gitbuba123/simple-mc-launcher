package launcher;

import serverlauncher.ServerLauncherWindow;

import javax.swing.*;
import javax.swing.border.*;
import java.awt.*;
import java.awt.event.*;
import java.awt.image.BufferedImage;
import java.io.File;
import java.net.URI;
import java.util.List;

public class LauncherWindow extends JFrame {
    private final Config config;
    private final DirtBackgroundPanel bgPanel;
    private JComponent headerComp;

    // Navigation Tabs
    private static final String CARD_PLAY = "PLAY";
    private static final String CARD_ONLINE = "ONLINE";
    private static final String CARD_MODS = "MODS";
    private static final String CARD_PACKS = "PACKS";
    private static final String CARD_SETTINGS = "SETTINGS";

    private final CardLayout cardLayout = new CardLayout();
    private final JPanel cardsPanel = new JPanel(cardLayout);

    private McTheme.McTabButton playTabBtn;
    private McTheme.McTabButton onlineTabBtn;
    private McTheme.McTabButton modsTabBtn;
    private McTheme.McTabButton packsTabBtn;
    private McTheme.McTabButton settingsTabBtn;

    // Play Tab Controls
    private JComponent headAvatarComp;
    private BufferedImage headAvatarImage = ElyAuthService.createDefaultSteveHead(40);
    private JPanel accountFieldHolder;
    private CardLayout accountFieldLayout = new CardLayout();
    private JTextField usernameField;
    private JLabel elyAccountLabel;
    private McTheme.McButton elyAuthBtn;
    private JComboBox<ProfileManager.Profile> profileCombo;
    private McTheme.McButton manageProfilesBtn;
    private JComboBox<MojangAPI.VersionInfo> versionCombo;
    private McTheme.McButton refreshVersionsBtn;
    private JCheckBox forgeCheckBox;
    private JCheckBox optiFineCheckBox;
    private JCheckBox elySkinsCheckBox;
    private JCheckBox forceUpdateCheck;
    private JLabel summaryLabel;
    private McTheme.McProgressBar progressBar;
    private McTheme.McButton playButton;
    private McTheme.McButton serverLauncherButton;
    private McTheme.McButton openGameDirButton;
    private ServerLauncherWindow serverWindow;

    // Content Managers
    private OnlineLanPanel onlinePanel;
    private ContentManagerPanel modsPanel;
    private ContentManagerPanel packsPanel;

    // Settings Tab Controls
    private JComboBox<String> langCombo;
    private JCheckBox showOldVersionsCheck;
    private JCheckBox showAprilFoolsCheck;
    private JCheckBox showLogoCheck;
    private JCheckBox minimizeOnLaunchCheck;
    private JComboBox<PerformanceProfile.Preset> presetCombo;
    private JLabel hwDetectLabel;
    private JComboBox<String> ramCombo;
    private JTextField customJvmField;
    private JTextField gameDirField;
    private JTextField javaPathField;
    private JLabel settingsStatusLabel;

    private final PerformanceProfile.HardwareInfo hardwareInfo = PerformanceProfile.detectHardware();

    private boolean isLaunching = false;
    private boolean isUpdating = false;
    private boolean updatingModChecks = false;
    private boolean updatingProfileCombo = false;
    private ProfileManager.Profile activeProfile;

    // Auto-update banner
    private JPanel updateBanner;
    private JLabel updateBannerLabel;
    private McTheme.McButton updateNowBtn;
    private UpdateChecker.UpdateInfo pendingUpdate;

    public LauncherWindow(Config config) {
        this.config = config;

        setTitle("Simple Minecraft Launcher v" + UpdateChecker.CURRENT_VERSION);
        setSize(740, 565);
        setMinimumSize(new Dimension(680, 520));
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setLocationRelativeTo(null);

        McTheme.applyAppIcon(this);

        bgPanel = new DirtBackgroundPanel(config);
        bgPanel.setBorder(new EmptyBorder(10, 22, 18, 22));
        setContentPane(bgPanel);

        // 1. Classic Minecraft Logo / Title Header over Dirt Background
        headerComp = createHeaderComponent();
        bgPanel.add(headerComp, BorderLayout.NORTH);

        // 2. Central Dark Stone Beveled Panel
        JPanel mainContainer = new JPanel(new BorderLayout(0, 0)) {
            @Override
            protected void paintComponent(Graphics g) {
                g.setColor(McTheme.PANEL_BG);
                g.fillRect(0, 0, getWidth(), getHeight());
                super.paintComponent(g);
            }
        };
        mainContainer.setOpaque(false);
        mainContainer.setBorder(McTheme.createStonePanelBorder());

        // Tab Strip
        JPanel tabStrip = new JPanel(new GridLayout(1, 5, 0, 0));
        tabStrip.setOpaque(false);
        playTabBtn = new McTheme.McTabButton(I18n.t("tab.play"));
        onlineTabBtn = new McTheme.McTabButton(I18n.t("tab.online"));
        modsTabBtn = new McTheme.McTabButton(I18n.t("tab.mods") + " (0)");
        packsTabBtn = new McTheme.McTabButton(I18n.t("tab.packs") + " (0)");
        settingsTabBtn = new McTheme.McTabButton(I18n.t("tab.settings"));

        playTabBtn.addActionListener(e -> switchTab(CARD_PLAY));
        onlineTabBtn.addActionListener(e -> {
            onlinePanel.onTabOpened();
            switchTab(CARD_ONLINE);
        });
        modsTabBtn.addActionListener(e -> {
            modsPanel.refresh();
            switchTab(CARD_MODS);
        });
        packsTabBtn.addActionListener(e -> {
            packsPanel.refresh();
            switchTab(CARD_PACKS);
        });
        settingsTabBtn.addActionListener(e -> switchTab(CARD_SETTINGS));

        tabStrip.add(playTabBtn);
        tabStrip.add(onlineTabBtn);
        tabStrip.add(modsTabBtn);
        tabStrip.add(packsTabBtn);
        tabStrip.add(settingsTabBtn);

        JPanel topDock = new JPanel(new BorderLayout(0, 0));
        topDock.setOpaque(false);
        topDock.add(tabStrip, BorderLayout.NORTH);
        topDock.add(createUpdateBanner(), BorderLayout.SOUTH);
        mainContainer.add(topDock, BorderLayout.NORTH);

        // Tab Cards
        cardsPanel.setOpaque(false);
        cardsPanel.add(createPlayTab(), CARD_PLAY);

        onlinePanel = new OnlineLanPanel(config);
        modsPanel = new ContentManagerPanel(ContentManagerPanel.Mode.MODS, config, this::updateContentCounters);
        packsPanel = new ContentManagerPanel(ContentManagerPanel.Mode.PACKS, config, this::updateContentCounters);
        cardsPanel.add(onlinePanel, CARD_ONLINE);
        cardsPanel.add(modsPanel, CARD_MODS);
        cardsPanel.add(packsPanel, CARD_PACKS);
        cardsPanel.add(createSettingsTab(), CARD_SETTINGS);

        mainContainer.add(cardsPanel, BorderLayout.CENTER);
        bgPanel.add(mainContainer, BorderLayout.CENTER);

        switchTab(CARD_PLAY);
        reloadProfilesCombo(config.getActiveProfileId(), true);
        syncAccountUI();
        refreshSkinAvatarAsync();
        updateContentCounters();
        loadVersionsAsync();
        checkUpdatesAsync(false);

        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                saveMainState();
                if (onlinePanel != null) {
                    onlinePanel.shutdown();
                }
            }
        });
    }

    private JComponent createHeaderComponent() {
        JComponent header = new JComponent() {
            @Override
            public Dimension getPreferredSize() {
                return new Dimension(400, 68);
            }

            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                int w = getWidth();
                int h = getHeight();
                BufferedImage logo = bgPanel.getAssembledLogo();

                if (config.isShowLogo() && logo != null) {
                    int logoW = 340;
                    int logoH = 48;
                    int x = (w - logoW) / 2;
                    int y = (h - logoH) / 2;
                    g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
                    g2.drawImage(logo, x, y, logoW, logoH, null);
                } else {
                    g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
                    Font titleFont = new Font("Arial", Font.BOLD, 32);
                    g2.setFont(titleFont);
                    FontMetrics fm = g2.getFontMetrics();
                    String titleText = "Simple Minecraft Launcher";
                    int tx = (w - fm.stringWidth(titleText)) / 2;
                    int ty = (h - fm.getHeight()) / 2 + fm.getAscent();

                    g2.setColor(new Color(10, 10, 10, 235));
                    g2.drawString(titleText, tx + 3, ty + 3);
                    g2.drawString(titleText, tx + 2, ty + 2);
                    g2.setColor(new Color(240, 240, 240));
                    g2.drawString(titleText, tx, ty);
                }
                g2.dispose();
            }
        };
        header.setOpaque(false);
        return header;
    }

    private JPanel createPlayTab() {
        JPanel panel = new JPanel(new BorderLayout(0, 10));
        panel.setOpaque(false);
        panel.setBorder(new EmptyBorder(12, 18, 14, 18));

        JPanel form = new JPanel(new GridBagLayout());
        form.setOpaque(false);

        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(5, 4, 5, 4);
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.anchor = GridBagConstraints.WEST;

        // Row 0: Account (Skin Head Avatar + Offline Nick / Ely.by Badge + Ely.by Button)
        gbc.gridx = 0; gbc.gridy = 0; gbc.weightx = 0.0;
        gbc.anchor = GridBagConstraints.WEST;
        JLabel userLbl = McTheme.createFieldLabel(I18n.t("play.account"));
        userLbl.setPreferredSize(new Dimension(108, 34));
        form.add(userLbl, gbc);

        gbc.gridx = 1; gbc.gridy = 0; gbc.weightx = 1.0; gbc.gridwidth = 1;
        JPanel accountCenter = new JPanel(new BorderLayout(8, 0));
        accountCenter.setOpaque(false);

        headAvatarComp = new JComponent() {
            @Override
            public Dimension getPreferredSize() {
                return new Dimension(34, 34);
            }

            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                int w = getWidth();
                int h = getHeight();
                g2.setColor(McTheme.BORDER_OUTER);
                g2.fillRect(0, 0, w, h);
                g2.setColor(McTheme.BORDER_LIGHT);
                g2.drawRect(0, 0, w - 1, h - 1);
                if (headAvatarImage != null) {
                    g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
                    g2.drawImage(headAvatarImage, 2, 2, w - 4, h - 4, null);
                }
                g2.dispose();
            }
        };
        headAvatarComp.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        headAvatarComp.setToolTipText(I18n.t("play.skin_tooltip"));
        headAvatarComp.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                openUrlInBrowser(ElyAuthService.ELY_SKINS_URL);
            }
        });
        accountCenter.add(headAvatarComp, BorderLayout.WEST);

        accountFieldHolder = new JPanel(accountFieldLayout);
        accountFieldHolder.setOpaque(false);

        usernameField = McTheme.createTextField(config.getUsername(), 18);
        usernameField.setPreferredSize(new Dimension(260, 34));
        usernameField.setToolTipText(I18n.t("play.nick_tooltip"));
        usernameField.addActionListener(e -> {
            refreshSkinAvatarAsync();
            triggerLaunch();
        });
        usernameField.addFocusListener(new FocusAdapter() {
            @Override
            public void focusLost(FocusEvent e) {
                refreshSkinAvatarAsync();
            }
        });
        accountFieldHolder.add(usernameField, "OFFLINE");

        JPanel elyBadgePanel = new JPanel(new BorderLayout(8, 0));
        elyBadgePanel.setBackground(McTheme.SURFACE_RECESSED);
        elyBadgePanel.setBorder(new CompoundBorder(
                new LineBorder(McTheme.ACCENT_GREEN, 1),
                new EmptyBorder(4, 10, 4, 10)
        ));
        elyAccountLabel = new JLabel();
        elyAccountLabel.setFont(McTheme.FONT_BOLD);
        elyAccountLabel.setForeground(McTheme.TEXT_PRIMARY);
        elyBadgePanel.add(elyAccountLabel, BorderLayout.CENTER);

        JLabel elyTag = new JLabel("Ely.by");
        elyTag.setFont(McTheme.FONT_SMALL);
        elyTag.setForeground(McTheme.ACCENT_GREEN_BRIGHT);
        elyBadgePanel.add(elyTag, BorderLayout.EAST);
        accountFieldHolder.add(elyBadgePanel, "ELY");

        accountCenter.add(accountFieldHolder, BorderLayout.CENTER);
        form.add(accountCenter, gbc);

        gbc.gridx = 2; gbc.gridy = 0; gbc.weightx = 0.0;
        elyAuthBtn = new McTheme.McButton("Ely.by");
        elyAuthBtn.setPreferredSize(new Dimension(96, 34));
        elyAuthBtn.addActionListener(e -> {
            if (config.isElyMode()) {
                config.clearElySession();
                config.save();
                syncAccountUI();
                refreshSkinAvatarAsync();
            } else {
                showElyLoginDialog();
            }
        });
        form.add(elyAuthBtn, gbc);

        // Row 1: Profile / Modpack selector + Manage button
        gbc.gridwidth = 1;
        gbc.gridx = 0; gbc.gridy = 1; gbc.weightx = 0.0;
        JLabel profLbl = McTheme.createFieldLabel(I18n.t("prof.label"));
        profLbl.setPreferredSize(new Dimension(108, 32));
        form.add(profLbl, gbc);

        gbc.gridx = 1; gbc.gridy = 1; gbc.weightx = 1.0;
        profileCombo = new JComboBox<>();
        McTheme.styleComboBox(profileCombo);
        profileCombo.setPreferredSize(new Dimension(320, 32));
        profileCombo.addActionListener(e -> onProfileComboChanged());
        form.add(profileCombo, gbc);

        gbc.gridx = 2; gbc.gridy = 1; gbc.weightx = 0.0;
        manageProfilesBtn = new McTheme.McButton(I18n.t("prof.manage_btn"));
        manageProfilesBtn.setPreferredSize(new Dimension(96, 32));
        manageProfilesBtn.setToolTipText(I18n.t("prof.manage_tip"));
        manageProfilesBtn.addActionListener(e -> openProfilesManagerDialog());
        form.add(manageProfilesBtn, gbc);

        // Row 2: Version selector + Refresh
        gbc.gridwidth = 1;
        gbc.gridx = 0; gbc.gridy = 2; gbc.weightx = 0.0;
        JLabel verLbl = McTheme.createFieldLabel(I18n.t("play.version"));
        verLbl.setPreferredSize(new Dimension(108, 32));
        form.add(verLbl, gbc);

        gbc.gridx = 1; gbc.gridy = 2; gbc.weightx = 1.0;
        versionCombo = new JComboBox<>();
        McTheme.styleComboBox(versionCombo);
        versionCombo.setPreferredSize(new Dimension(320, 32));
        versionCombo.setRenderer(new VersionCellRenderer());
        versionCombo.addItem(new MojangAPI.VersionInfo(I18n.t("play.loading_versions"), "info", null));
        versionCombo.addActionListener(e -> onVersionSelectionChanged());
        form.add(versionCombo, gbc);

        gbc.gridx = 2; gbc.gridy = 2; gbc.weightx = 0.0;
        refreshVersionsBtn = new McTheme.McButton(I18n.t("play.refresh"));
        refreshVersionsBtn.setPreferredSize(new Dimension(96, 32));
        refreshVersionsBtn.addActionListener(e -> loadVersionsAsync());
        form.add(refreshVersionsBtn, gbc);

        // Row 3: Mod loaders box (Forge, OptiFine, Ely.by Skins)
        gbc.gridx = 0; gbc.gridy = 3; gbc.weightx = 0.0;
        gbc.anchor = GridBagConstraints.WEST;
        JLabel modLbl = McTheme.createFieldLabel(I18n.t("play.modules"));
        modLbl.setPreferredSize(new Dimension(108, 34));
        form.add(modLbl, gbc);

        gbc.gridx = 1; gbc.gridy = 3; gbc.weightx = 1.0; gbc.gridwidth = 2;

        JPanel loaderBox = new JPanel(new GridLayout(1, 3, 10, 0));
        loaderBox.setBackground(McTheme.SURFACE_RECESSED);
        loaderBox.setBorder(new CompoundBorder(
                McTheme.createRecessedBorder(),
                new EmptyBorder(7, 10, 7, 10)
        ));

        forgeCheckBox = McTheme.createCheckBox("Forge", config.isUseForge());
        forgeCheckBox.setFont(McTheme.FONT_BOLD);
        forgeCheckBox.setMargin(new Insets(0, 0, 0, 0));
        forgeCheckBox.addActionListener(e -> {
            if (!updatingModChecks && forgeCheckBox.isEnabled()) {
                boolean fOn = forgeCheckBox.isSelected();
                config.setUseForge(fOn);
                if (!fOn) {
                    config.setUseOptiFine(false);
                }
                config.save();
                persistActiveProfile();
                syncOptiFineCheckState();
                updateSummaryStrip();
            }
        });

        optiFineCheckBox = McTheme.createCheckBox("OptiFine", config.isUseForge() && config.isUseOptiFine());
        optiFineCheckBox.setFont(McTheme.FONT_BOLD);
        optiFineCheckBox.setMargin(new Insets(0, 0, 0, 0));
        optiFineCheckBox.addActionListener(e -> {
            if (!updatingModChecks && optiFineCheckBox.isEnabled()) {
                config.setUseOptiFine(optiFineCheckBox.isSelected());
                config.save();
                persistActiveProfile();
                updateSummaryStrip();
            }
        });

        elySkinsCheckBox = McTheme.createCheckBox(I18n.t("play.skins_ely"), config.isElyMode() || config.isUseElySkins());
        elySkinsCheckBox.setFont(McTheme.FONT_BOLD);
        elySkinsCheckBox.setMargin(new Insets(0, 0, 0, 0));
        elySkinsCheckBox.addActionListener(e -> {
            if (!updatingModChecks && elySkinsCheckBox.isEnabled()) {
                config.setUseElySkins(elySkinsCheckBox.isSelected());
                config.save();
                refreshSkinAvatarAsync();
            }
        });

        loaderBox.add(forgeCheckBox);
        loaderBox.add(optiFineCheckBox);
        loaderBox.add(elySkinsCheckBox);
        form.add(loaderBox, gbc);

        // Row 4: Force Update + Quick Info Strip
        gbc.gridx = 1; gbc.gridy = 4; gbc.gridwidth = 2;
        gbc.insets = new Insets(3, 4, 3, 4);
        JPanel metaRow = new JPanel(new BorderLayout(8, 0));
        metaRow.setOpaque(false);

        forceUpdateCheck = McTheme.createCheckBox(I18n.t("play.force_update"), config.isForceUpdate());
        forceUpdateCheck.setFont(McTheme.FONT_SMALL);
        forceUpdateCheck.setForeground(McTheme.TEXT_MUTED);
        forceUpdateCheck.setMargin(new Insets(0, 0, 0, 0));
        metaRow.add(forceUpdateCheck, BorderLayout.WEST);

        summaryLabel = McTheme.createMutedLabel("");
        summaryLabel.setHorizontalAlignment(SwingConstants.RIGHT);
        metaRow.add(summaryLabel, BorderLayout.EAST);

        form.add(metaRow, gbc);

        // Row 5: Quick access shortcuts for Mods / Packs / Shaders
        gbc.gridx = 1; gbc.gridy = 5; gbc.gridwidth = 2;
        gbc.insets = new Insets(6, 4, 2, 4);
        JPanel quickBar = new JPanel(new GridLayout(1, 3, 8, 0));
        quickBar.setOpaque(false);

        McTheme.McButton quickAddModBtn = new McTheme.McButton(I18n.t("play.quick_mod"));
        quickAddModBtn.setFont(McTheme.FONT_SMALL);
        quickAddModBtn.setPreferredSize(new Dimension(130, 30));
        quickAddModBtn.addActionListener(e -> {
            modsPanel.refresh();
            switchTab(CARD_MODS);
        });

        McTheme.McButton quickAddPackBtn = new McTheme.McButton(I18n.t("play.quick_pack"));
        quickAddPackBtn.setFont(McTheme.FONT_SMALL);
        quickAddPackBtn.setPreferredSize(new Dimension(130, 30));
        quickAddPackBtn.addActionListener(e -> {
            MojangAPI.VersionInfo sel = (MojangAPI.VersionInfo) versionCombo.getSelectedItem();
            packsPanel.selectResourcePacksForVersion(sel != null ? sel.baseVersion : config.getVersion());
            switchTab(CARD_PACKS);
        });

        McTheme.McButton quickAddShaderBtn = new McTheme.McButton(I18n.t("play.quick_shader"));
        quickAddShaderBtn.setFont(McTheme.FONT_SMALL);
        quickAddShaderBtn.setPreferredSize(new Dimension(130, 30));
        quickAddShaderBtn.addActionListener(e -> {
            packsPanel.selectShaderPacks();
            switchTab(CARD_PACKS);
        });

        quickBar.add(quickAddModBtn);
        quickBar.add(quickAddPackBtn);
        quickBar.add(quickAddShaderBtn);
        form.add(quickBar, gbc);

        // Filler push
        gbc.gridx = 0; gbc.gridy = 6; gbc.weighty = 1.0;
        form.add(Box.createVerticalGlue(), gbc);

        panel.add(form, BorderLayout.CENTER);

        // Bottom Progress Bar + Play Button
        JPanel footer = new JPanel(new BorderLayout(0, 10));
        footer.setOpaque(false);

        progressBar = new McTheme.McProgressBar();
        footer.add(progressBar, BorderLayout.NORTH);

        JPanel btnRow = new JPanel(new BorderLayout(8, 0));
        btnRow.setOpaque(false);

        playButton = new McTheme.McButton(I18n.t("play.launch"), McTheme.ACCENT_GREEN, McTheme.ACCENT_GREEN_HOVER);
        playButton.setFont(McTheme.FONT_PLAY);
        playButton.setPreferredSize(new Dimension(320, 42));
        playButton.addActionListener(e -> triggerLaunch());
        btnRow.add(playButton, BorderLayout.CENTER);

        JPanel rightBtns = new JPanel(new GridLayout(1, 2, 8, 0));
        rightBtns.setOpaque(false);

        serverLauncherButton = new McTheme.McButton(I18n.t("play.server"));
        serverLauncherButton.setPreferredSize(new Dimension(108, 42));
        serverLauncherButton.setToolTipText(I18n.t("play.server_tooltip"));
        serverLauncherButton.addActionListener(e -> openServerLauncherWindow());
        rightBtns.add(serverLauncherButton);

        openGameDirButton = new McTheme.McButton(I18n.t("play.folder"));
        openGameDirButton.setPreferredSize(new Dimension(118, 42));
        openGameDirButton.addActionListener(e -> openGameFolder());
        rightBtns.add(openGameDirButton);

        btnRow.add(rightBtns, BorderLayout.EAST);

        footer.add(btnRow, BorderLayout.SOUTH);
        panel.add(footer, BorderLayout.SOUTH);

        return panel;
    }

    private JPanel createSettingsTab() {
        JPanel panel = new JPanel(new BorderLayout(0, 8));
        panel.setOpaque(false);
        panel.setBorder(new EmptyBorder(10, 14, 10, 14));

        JPanel content = new JPanel(new GridBagLayout());
        content.setOpaque(false);
        content.setBorder(new EmptyBorder(0, 2, 4, 6));
        GridBagConstraints cg = new GridBagConstraints();
        cg.gridx = 0;
        cg.weightx = 1.0;
        cg.fill = GridBagConstraints.HORIZONTAL;
        cg.anchor = GridBagConstraints.NORTHWEST;

        // Section 1: Performance & Weak PC Auto-tuning
        JLabel secPerf = McTheme.createFieldLabel(I18n.t("set.sec_perf"));
        cg.gridy = 0;
        cg.insets = new Insets(0, 2, 4, 0);
        content.add(secPerf, cg);

        JPanel perfBox = new JPanel(new GridBagLayout());
        perfBox.setBackground(McTheme.SURFACE_RECESSED);
        perfBox.setBorder(new CompoundBorder(
                McTheme.createRecessedBorder(),
                new EmptyBorder(7, 10, 7, 10)
        ));

        GridBagConstraints pg = new GridBagConstraints();
        pg.insets = new Insets(3, 4, 3, 4);
        pg.fill = GridBagConstraints.HORIZONTAL;
        pg.anchor = GridBagConstraints.WEST;

        // Row 0: Performance Preset
        pg.gridx = 0; pg.gridy = 0; pg.weightx = 0.0;
        JLabel presetLbl = McTheme.createFieldLabel(I18n.t("set.preset"));
        presetLbl.setPreferredSize(new Dimension(122, 28));
        perfBox.add(presetLbl, pg);

        pg.gridx = 1; pg.gridy = 0; pg.weightx = 1.0; pg.gridwidth = 2;
        presetCombo = new JComboBox<>(PerformanceProfile.Preset.values());
        McTheme.styleComboBox(presetCombo);
        presetCombo.setPreferredSize(new Dimension(260, 28));
        presetCombo.setSelectedItem(PerformanceProfile.Preset.fromId(config.getPerformancePreset()));
        presetCombo.addActionListener(e -> {
            PerformanceProfile.Preset sel = (PerformanceProfile.Preset) presetCombo.getSelectedItem();
            if (sel != null) {
                config.setPerformancePreset(sel.id);
                updateHardwareHintLabel();
                updateSummaryStrip();
            }
        });
        perfBox.add(presetCombo, pg);

        // Row 1: Detected PC summary
        pg.gridx = 1; pg.gridy = 1; pg.gridwidth = 2;
        pg.insets = new Insets(0, 4, 4, 4);
        hwDetectLabel = new JLabel();
        hwDetectLabel.setFont(McTheme.FONT_SMALL);
        hwDetectLabel.setForeground(McTheme.ACCENT_GREEN_BRIGHT);
        perfBox.add(hwDetectLabel, pg);

        // Row 2: RAM
        pg.insets = new Insets(3, 4, 3, 4);
        pg.gridwidth = 1;
        pg.gridx = 0; pg.gridy = 2; pg.weightx = 0.0;
        JLabel ramLbl = McTheme.createFieldLabel(I18n.t("set.ram"));
        ramLbl.setPreferredSize(new Dimension(122, 28));
        perfBox.add(ramLbl, pg);

        pg.gridx = 1; pg.gridy = 2; pg.weightx = 1.0; pg.gridwidth = 2;
        ramCombo = new JComboBox<>(new String[]{
                I18n.t("set.ram_auto"),
                "512 MB",
                "768 MB",
                "1024 MB (1 GB)",
                "1536 MB",
                "2048 MB (2 GB)",
                "3072 MB (3 GB)",
                "4096 MB (4 GB)",
                "6144 MB (6 GB)",
                "8192 MB (8 GB)"
        });
        McTheme.styleComboBox(ramCombo);
        ramCombo.setPreferredSize(new Dimension(260, 28));
        selectRamInCombo(config.getRamMb());
        ramCombo.addActionListener(e -> {
            config.setRamMb(parseRamFromCombo());
            updateHardwareHintLabel();
            updateSummaryStrip();
        });
        perfBox.add(ramCombo, pg);

        // Row 3: Custom JVM flags
        pg.gridwidth = 1;
        pg.gridx = 0; pg.gridy = 3; pg.weightx = 0.0;
        JLabel jvmLbl = McTheme.createFieldLabel(I18n.t("set.jvm"));
        jvmLbl.setPreferredSize(new Dimension(122, 28));
        perfBox.add(jvmLbl, pg);

        pg.gridx = 1; pg.gridy = 3; pg.weightx = 1.0; pg.gridwidth = 2;
        customJvmField = McTheme.createTextField(config.getCustomJvmArgs(), 22);
        customJvmField.setToolTipText(I18n.t("set.jvm_tip"));
        perfBox.add(customJvmField, pg);

        // Row 4: Quick auto-pick & optimize options.txt buttons
        pg.gridx = 1; pg.gridy = 4; pg.weightx = 1.0; pg.gridwidth = 2;
        pg.insets = new Insets(5, 4, 2, 4);
        JPanel perfBtns = new JPanel(new GridLayout(1, 2, 8, 0));
        perfBtns.setOpaque(false);

        McTheme.McButton autoDetectBtn = new McTheme.McButton(I18n.t("set.auto_btn"));
        autoDetectBtn.setFont(McTheme.FONT_SMALL);
        autoDetectBtn.setPreferredSize(new Dimension(160, 28));
        autoDetectBtn.addActionListener(e -> {
            presetCombo.setSelectedItem(PerformanceProfile.Preset.AUTO);
            ramCombo.setSelectedIndex(0);
            customJvmField.setText("");
            applySettingsFromTab();
            settingsStatusLabel.setText(I18n.t("set.auto_applied"));
        });

        McTheme.McButton optGraphicsBtn = new McTheme.McButton(I18n.t("set.opt_gfx_btn"));
        optGraphicsBtn.setFont(McTheme.FONT_SMALL);
        optGraphicsBtn.setPreferredSize(new Dimension(180, 28));
        optGraphicsBtn.addActionListener(e -> runOptimizeGraphicsForLowEnd());

        perfBtns.add(autoDetectBtn);
        perfBtns.add(optGraphicsBtn);
        perfBox.add(perfBtns, pg);

        cg.gridy = 1;
        cg.insets = new Insets(0, 0, 10, 0);
        content.add(perfBox, cg);

        // Section 2: Version Filters & Interface (incl. Language switcher)
        JLabel sec1 = McTheme.createFieldLabel(I18n.t("set.sec_ver"));
        cg.gridy = 2;
        cg.insets = new Insets(0, 2, 4, 0);
        content.add(sec1, cg);

        JPanel filterBox = new JPanel(new GridBagLayout());
        filterBox.setBackground(McTheme.SURFACE_RECESSED);
        filterBox.setBorder(new CompoundBorder(
                McTheme.createRecessedBorder(),
                new EmptyBorder(6, 10, 6, 10)
        ));

        GridBagConstraints fg = new GridBagConstraints();
        fg.fill = GridBagConstraints.HORIZONTAL;
        fg.anchor = GridBagConstraints.WEST;
        fg.insets = new Insets(2, 2, 4, 2);

        // Language row
        fg.gridx = 0; fg.gridy = 0; fg.weightx = 0.0; fg.gridwidth = 1;
        JLabel langLbl = McTheme.createFieldLabel(I18n.t("set.lang"));
        langLbl.setPreferredSize(new Dimension(126, 26));
        filterBox.add(langLbl, fg);

        fg.gridx = 1; fg.gridy = 0; fg.weightx = 1.0;
        langCombo = new JComboBox<>(new String[]{"Русский", "English"});
        McTheme.styleComboBox(langCombo);
        langCombo.setPreferredSize(new Dimension(200, 26));
        langCombo.setSelectedIndex(I18n.isEn() ? 1 : 0);
        langCombo.addActionListener(e -> onLanguageChanged());
        filterBox.add(langCombo, fg);

        fg.insets = new Insets(2, 0, 2, 0);
        fg.gridx = 0; fg.gridwidth = 2; fg.weightx = 1.0;

        showOldVersionsCheck = McTheme.createCheckBox(I18n.t("set.show_old"), config.isShowOldVersions());
        showOldVersionsCheck.addActionListener(e -> {
            config.setShowOldVersions(showOldVersionsCheck.isSelected());
            config.save();
            settingsStatusLabel.setText(I18n.t("set.updating_list"));
            loadVersionsAsync();
        });
        fg.gridy = 1;
        filterBox.add(showOldVersionsCheck, fg);

        showAprilFoolsCheck = McTheme.createCheckBox(I18n.t("set.show_april"), config.isShowAprilFools());
        showAprilFoolsCheck.addActionListener(e -> {
            config.setShowAprilFools(showAprilFoolsCheck.isSelected());
            config.save();
            settingsStatusLabel.setText(I18n.t("set.updating_list"));
            loadVersionsAsync();
        });
        fg.gridy = 2;
        filterBox.add(showAprilFoolsCheck, fg);

        showLogoCheck = McTheme.createCheckBox(I18n.t("set.show_logo"), config.isShowLogo());
        showLogoCheck.addActionListener(e -> {
            config.setShowLogo(showLogoCheck.isSelected());
            config.save();
            headerComp.repaint();
        });
        fg.gridy = 3;
        filterBox.add(showLogoCheck, fg);

        minimizeOnLaunchCheck = McTheme.createCheckBox(I18n.t("set.minimize"), config.isMinimizeOnLaunch());
        minimizeOnLaunchCheck.addActionListener(e -> {
            config.setMinimizeOnLaunch(minimizeOnLaunchCheck.isSelected());
            config.save();
        });
        fg.gridy = 4;
        filterBox.add(minimizeOnLaunchCheck, fg);

        cg.gridy = 3;
        cg.insets = new Insets(0, 0, 10, 0);
        content.add(filterBox, cg);

        // Section 3: Game Dir & Java Path
        JLabel sec2 = McTheme.createFieldLabel(I18n.t("set.sec_paths"));
        cg.gridy = 4;
        cg.insets = new Insets(0, 2, 4, 0);
        content.add(sec2, cg);

        JPanel sysBox = new JPanel(new GridBagLayout());
        sysBox.setBackground(McTheme.SURFACE_RECESSED);
        sysBox.setBorder(new CompoundBorder(
                McTheme.createRecessedBorder(),
                new EmptyBorder(6, 10, 6, 10)
        ));

        GridBagConstraints g = new GridBagConstraints();
        g.insets = new Insets(3, 4, 3, 4);
        g.fill = GridBagConstraints.HORIZONTAL;
        g.anchor = GridBagConstraints.WEST;

        // Game Dir
        g.gridx = 0; g.gridy = 0; g.weightx = 0.0;
        JLabel dirLbl = McTheme.createFieldLabel(I18n.t("set.game_dir"));
        dirLbl.setPreferredSize(new Dimension(122, 28));
        sysBox.add(dirLbl, g);

        g.gridx = 1; g.gridy = 0; g.weightx = 1.0;
        gameDirField = McTheme.createTextField(config.getGameDir(), 22);
        sysBox.add(gameDirField, g);

        g.gridx = 2; g.gridy = 0; g.weightx = 0.0;
        McTheme.McButton browseDirBtn = new McTheme.McButton(I18n.t("set.browse"));
        browseDirBtn.setPreferredSize(new Dimension(80, 28));
        browseDirBtn.addActionListener(e -> {
            JFileChooser fc = new JFileChooser(new File(gameDirField.getText()));
            fc.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
            if (fc.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
                gameDirField.setText(fc.getSelectedFile().getAbsolutePath());
            }
        });
        sysBox.add(browseDirBtn, g);

        // Java Path
        g.gridx = 0; g.gridy = 1; g.weightx = 0.0;
        JLabel javaLbl = McTheme.createFieldLabel(I18n.t("set.java_path"));
        javaLbl.setPreferredSize(new Dimension(122, 28));
        sysBox.add(javaLbl, g);

        g.gridx = 1; g.gridy = 1; g.weightx = 1.0;
        javaPathField = McTheme.createTextField(config.getJavaPath(), 22);
        javaPathField.setToolTipText(I18n.isEn() ? "Use 'auto' for automatic Java 8" : "Укажите 'auto' для автоматической Java 8");
        sysBox.add(javaPathField, g);

        g.gridx = 2; g.gridy = 1; g.weightx = 0.0;
        McTheme.McButton browseJavaBtn = new McTheme.McButton(I18n.t("set.browse"));
        browseJavaBtn.setPreferredSize(new Dimension(80, 28));
        browseJavaBtn.addActionListener(e -> {
            JFileChooser fc = new JFileChooser();
            fc.setFileSelectionMode(JFileChooser.FILES_ONLY);
            if (fc.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
                javaPathField.setText(fc.getSelectedFile().getAbsolutePath());
            }
        });
        sysBox.add(browseJavaBtn, g);

        cg.gridy = 5;
        cg.insets = new Insets(0, 0, 0, 0);
        content.add(sysBox, cg);

        cg.gridy = 6;
        cg.weighty = 1.0;
        content.add(Box.createVerticalGlue(), cg);

        JScrollPane scroll = new JScrollPane(content);
        scroll.setOpaque(false);
        scroll.getViewport().setOpaque(false);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.getVerticalScrollBar().setUnitIncrement(16);
        scroll.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        McTheme.styleScrollPane(scroll);
        panel.add(scroll, BorderLayout.CENTER);

        // Bottom Settings Action Bar
        JPanel footer = new JPanel(new BorderLayout(8, 0));
        footer.setOpaque(false);

        JPanel leftBtns = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        leftBtns.setOpaque(false);

        McTheme.McButton saveBtn = new McTheme.McButton(I18n.t("set.save"), McTheme.ACCENT_GREEN, McTheme.ACCENT_GREEN_HOVER);
        saveBtn.addActionListener(e -> applySettingsFromTab());
        leftBtns.add(saveBtn);

        McTheme.McButton resetBtn = new McTheme.McButton(I18n.t("set.reset"));
        resetBtn.addActionListener(e -> {
            gameDirField.setText(Config.getDefaultGameDir());
            javaPathField.setText("auto");
            presetCombo.setSelectedItem(PerformanceProfile.Preset.AUTO);
            ramCombo.setSelectedIndex(0);
            customJvmField.setText("");
            applySettingsFromTab();
        });
        leftBtns.add(resetBtn);

        McTheme.McButton checkUpdBtn = new McTheme.McButton(I18n.t("upd.check_btn"));
        checkUpdBtn.addActionListener(e -> checkUpdatesAsync(true));
        leftBtns.add(checkUpdBtn);

        footer.add(leftBtns, BorderLayout.WEST);

        settingsStatusLabel = McTheme.createMutedLabel("v" + UpdateChecker.CURRENT_VERSION);
        settingsStatusLabel.setHorizontalAlignment(SwingConstants.RIGHT);
        footer.add(settingsStatusLabel, BorderLayout.EAST);

        panel.add(footer, BorderLayout.SOUTH);

        updateHardwareHintLabel();
        return panel;
    }

    private JPanel createUpdateBanner() {
        updateBanner = new JPanel(new BorderLayout(8, 0));
        updateBanner.setBackground(new Color(32, 62, 30));
        updateBanner.setBorder(new CompoundBorder(
                new MatteBorder(0, 0, 1, 0, McTheme.ACCENT_GREEN),
                new EmptyBorder(5, 12, 5, 10)
        ));

        updateBannerLabel = new JLabel();
        updateBannerLabel.setFont(McTheme.FONT_BOLD);
        updateBannerLabel.setForeground(new Color(220, 248, 215));
        updateBanner.add(updateBannerLabel, BorderLayout.CENTER);

        JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        right.setOpaque(false);

        updateNowBtn = new McTheme.McButton(I18n.t("upd.btn"), McTheme.ACCENT_GREEN, McTheme.ACCENT_GREEN_HOVER);
        updateNowBtn.setFont(McTheme.FONT_SMALL);
        updateNowBtn.setPreferredSize(new Dimension(92, 24));
        updateNowBtn.addActionListener(e -> startAutoUpdate(pendingUpdate));
        right.add(updateNowBtn);

        McTheme.McButton dismissBtn = new McTheme.McButton("x");
        dismissBtn.setFont(McTheme.FONT_SMALL);
        dismissBtn.setPreferredSize(new Dimension(26, 24));
        dismissBtn.addActionListener(e -> updateBanner.setVisible(false));
        right.add(dismissBtn);

        updateBanner.add(right, BorderLayout.EAST);
        updateBanner.setVisible(false);
        return updateBanner;
    }

    private void checkUpdatesAsync(boolean manual) {
        if (manual && settingsStatusLabel != null) {
            settingsStatusLabel.setText(I18n.t("upd.checking"));
        }
        new Thread(() -> {
            try {
                UpdateChecker.UpdateInfo info = UpdateChecker.checkForUpdate();
                SwingUtilities.invokeLater(() -> {
                    if (info != null) {
                        pendingUpdate = info;
                        updateBannerLabel.setText(I18n.tf("upd.available", info.tagName));
                        updateBanner.setVisible(true);
                        if (settingsStatusLabel != null) {
                            settingsStatusLabel.setText(I18n.tf("upd.available", info.tagName));
                        }
                        if (manual) {
                            int res = JOptionPane.showConfirmDialog(
                                    LauncherWindow.this,
                                    I18n.tf("upd.confirm_msg", info.tagName),
                                    I18n.t("upd.confirm_title"),
                                    JOptionPane.YES_NO_OPTION);
                            if (res == JOptionPane.YES_OPTION) {
                                startAutoUpdate(info);
                            }
                        }
                    } else if (manual && settingsStatusLabel != null) {
                        settingsStatusLabel.setText(I18n.tf("upd.up_to_date", UpdateChecker.CURRENT_VERSION));
                    }
                });
            } catch (Exception ex) {
                if (manual) {
                    SwingUtilities.invokeLater(() -> {
                        if (settingsStatusLabel != null) {
                            settingsStatusLabel.setText(I18n.t("upd.err"));
                        }
                    });
                }
            }
        }, "GitHubUpdateChecker").start();
    }

    private void startAutoUpdate(UpdateChecker.UpdateInfo info) {
        if (info == null || isUpdating || isLaunching) return;
        isUpdating = true;
        updateNowBtn.setEnabled(false);
        setControlsEnabled(false);
        switchTab(CARD_PLAY);
        progressBar.setProgress(5, I18n.tf("upd.downloading", info.tagName));

        new Thread(() -> {
            try {
                UpdateChecker.downloadAndApplyUpdate(info, (status, pct) ->
                        SwingUtilities.invokeLater(() -> progressBar.setProgress(pct, status)));
                SwingUtilities.invokeLater(() -> {
                    saveMainState();
                    if (onlinePanel != null) {
                        onlinePanel.shutdown();
                    }
                    System.exit(0);
                });
            } catch (Exception ex) {
                SwingUtilities.invokeLater(() -> {
                    isUpdating = false;
                    updateNowBtn.setEnabled(true);
                    setControlsEnabled(true);
                    progressBar.setProgress(0, I18n.t("upd.err"));
                    JOptionPane.showMessageDialog(LauncherWindow.this,
                            ex.getMessage(),
                            I18n.t("upd.confirm_title"),
                            JOptionPane.ERROR_MESSAGE);
                });
            }
        }, "GitHubAutoUpdater").start();
    }

    private void onLanguageChanged() {
        String chosen = (langCombo.getSelectedIndex() == 1) ? "en" : "ru";
        if (chosen.equalsIgnoreCase(config.getLanguage())) {
            return;
        }
        config.setLanguage(chosen);
        config.save();
        if (onlinePanel != null && onlinePanel.isTunnelRunning()) {
            settingsStatusLabel.setText(I18n.isEn()
                    ? "Language saved. Stop tunnel or restart to apply."
                    : "Язык сохранен. Остановите туннель или перезапустите лаунчер.");
            return;
        }
        Point loc = getLocation();
        Dimension sz = getSize();
        if (onlinePanel != null) {
            onlinePanel.shutdown();
        }
        LauncherWindow fresh = new LauncherWindow(config);
        fresh.setSize(sz);
        fresh.setLocation(loc);
        fresh.openSettingsTab();
        fresh.setVisible(true);
        dispose();
    }

    public void openSettingsTab() {
        switchTab(CARD_SETTINGS);
    }

    private void runOptimizeGraphicsForLowEnd() {
        int res = JOptionPane.showConfirmDialog(
                this,
                I18n.t("set.opt_confirm_msg"),
                I18n.t("set.opt_confirm_title"),
                JOptionPane.YES_NO_OPTION
        );
        if (res != JOptionPane.YES_OPTION) return;
        try {
            String msg = PerformanceProfile.optimizeGameOptionsForLowEnd(config.getActiveInstanceDir());
            settingsStatusLabel.setText(I18n.isEn() ? "Graphics optimized" : "Графика оптимизирована");
            JOptionPane.showMessageDialog(this, msg, I18n.t("set.done"), JOptionPane.INFORMATION_MESSAGE);
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this,
                    (I18n.isEn() ? "Failed to update settings:\n" : "Не удалось обновить настройки:\n") + ex.getMessage(),
                    I18n.t("set.err"), JOptionPane.ERROR_MESSAGE);
        }
    }

    private void updateHardwareHintLabel() {
        if (hwDetectLabel == null) return;
        boolean withForge = forgeCheckBox != null && forgeCheckBox.isEnabled() && forgeCheckBox.isSelected();
        hwDetectLabel.setText(PerformanceProfile.describeActiveSetup(config, hardwareInfo, withForge));
    }

    private void switchTab(String card) {
        cardLayout.show(cardsPanel, card);
        playTabBtn.setActive(CARD_PLAY.equals(card));
        onlineTabBtn.setActive(CARD_ONLINE.equals(card));
        modsTabBtn.setActive(CARD_MODS.equals(card));
        packsTabBtn.setActive(CARD_PACKS.equals(card));
        settingsTabBtn.setActive(CARD_SETTINGS.equals(card));
    }

    private void selectRamInCombo(int mb) {
        if (mb <= 0) {
            ramCombo.setSelectedIndex(0);
            return;
        }
        for (int i = 1; i < ramCombo.getItemCount(); i++) {
            if (ramCombo.getItemAt(i).startsWith(String.valueOf(mb) + " ")) {
                ramCombo.setSelectedIndex(i);
                return;
            }
        }
        ramCombo.setSelectedIndex(0);
    }

    private int parseRamFromCombo() {
        if (ramCombo.getSelectedIndex() <= 0) {
            return 0; // Auto
        }
        String s = (String) ramCombo.getSelectedItem();
        if (s == null) return 0;
        try {
            return Integer.parseInt(s.split(" ")[0].trim());
        } catch (Exception e) {
            return 0;
        }
    }

    private void applySettingsFromTab() {
        String oldDir = config.getGameDir();
        config.setShowOldVersions(showOldVersionsCheck.isSelected());
        config.setShowAprilFools(showAprilFoolsCheck.isSelected());
        config.setShowLogo(showLogoCheck.isSelected());
        config.setMinimizeOnLaunch(minimizeOnLaunchCheck.isSelected());
        PerformanceProfile.Preset selPreset = (PerformanceProfile.Preset) presetCombo.getSelectedItem();
        if (selPreset != null) {
            config.setPerformancePreset(selPreset.id);
        }
        config.setRamMb(parseRamFromCombo());
        config.setCustomJvmArgs(customJvmField.getText());

        String newDir = gameDirField.getText().trim();
        if (!newDir.isEmpty()) {
            config.setGameDir(newDir);
        }
        String newJava = javaPathField.getText().trim();
        config.setJavaPath(newJava.isEmpty() ? "auto" : newJava);
        config.save();
        persistActiveProfile();

        headerComp.repaint();
        modsPanel.refresh();
        packsPanel.refresh();
        updateHardwareHintLabel();
        updateSummaryStrip();
        settingsStatusLabel.setText(I18n.t("set.saved"));

        if (!oldDir.equalsIgnoreCase(config.getGameDir())) {
            reloadProfilesCombo(ProfileManager.DEFAULT_ID, true);
            loadVersionsAsync();
        }
    }

    private void updateContentCounters() {
        int mCount = modsPanel != null ? modsPanel.getItemCount() : 0;
        int pCount = packsPanel != null ? packsPanel.getItemCount() : 0;
        modsTabBtn.setText(I18n.t("tab.mods") + " (" + mCount + ")");
        packsTabBtn.setText(I18n.t("tab.packs") + " (" + pCount + ")");
        updateSummaryStrip();
    }

    private void updateSummaryStrip() {
        if (summaryLabel == null) return;
        int mCount = modsPanel != null ? modsPanel.getItemCount() : 0;
        int pCount = packsPanel != null ? packsPanel.getItemCount() : 0;
        boolean withForge = forgeCheckBox != null && forgeCheckBox.isEnabled() && forgeCheckBox.isSelected();
        int effRam = PerformanceProfile.resolveEffectiveRamMb(config, hardwareInfo, withForge);
        PerformanceProfile.Preset effPreset = PerformanceProfile.resolveEffectivePreset(
                PerformanceProfile.Preset.fromId(config.getPerformancePreset()), hardwareInfo);
        summaryLabel.setText(effRam + " MB (" + PerformanceProfile.getShortPresetName(effPreset) + ")  |  "
                + I18n.t("play.summary_mods") + ": " + mCount + "  |  "
                + I18n.t("play.summary_packs") + ": " + pCount);
        updateHardwareHintLabel();
    }

    private void loadVersionsAsync() {
        refreshVersionsBtn.setEnabled(false);
        if (!isLaunching) {
            progressBar.setProgress(0, I18n.t("play.updating_versions"));
        }
        new Thread(() -> {
            List<MojangAPI.VersionInfo> versions = MojangAPI.fetchVersionList(
                    new File(config.getGameDir()),
                    config.isShowOldVersions(),
                    config.isShowAprilFools()
            );
            SwingUtilities.invokeLater(() -> {
                versionCombo.removeAllItems();
                MojangAPI.VersionInfo toSelect = null;
                MojangAPI.VersionInfo fallback1122 = null;

                for (MojangAPI.VersionInfo v : versions) {
                    versionCombo.addItem(v);
                    if (v.id.equalsIgnoreCase(config.getVersion())) {
                        toSelect = v;
                    }
                    if ("1.12.2".equals(v.id)) {
                        fallback1122 = v;
                    }
                }
                if (toSelect != null) {
                    versionCombo.setSelectedItem(toSelect);
                } else if (fallback1122 != null) {
                    versionCombo.setSelectedItem(fallback1122);
                } else if (versionCombo.getItemCount() > 0) {
                    versionCombo.setSelectedIndex(0);
                }

                onVersionSelectionChanged();
                refreshVersionsBtn.setEnabled(true);
                if (!isLaunching) {
                    progressBar.setProgress(0, I18n.t("play.ready") + " (" + versions.size() + " " + I18n.t("play.versions_short") + ")");
                }
                if (settingsStatusLabel != null) {
                    settingsStatusLabel.setText(I18n.tf("set.loaded_vers", versions.size()));
                }
            });
        }).start();
    }

    private void onVersionSelectionChanged() {
        MojangAPI.VersionInfo selected = (MojangAPI.VersionInfo) versionCombo.getSelectedItem();
        updatingModChecks = true;
        try {
            if (selected == null || "info".equals(selected.type)) {
                forgeCheckBox.setEnabled(false);
                forgeCheckBox.setSelected(false);
                forgeCheckBox.setText("Forge");
                optiFineCheckBox.setEnabled(false);
                optiFineCheckBox.setSelected(false);
                optiFineCheckBox.setText("OptiFine");
                return;
            }

            if (selected.forgeSupported) {
                forgeCheckBox.setEnabled(true);
                forgeCheckBox.setSelected(config.isUseForge());
                forgeCheckBox.setText("Forge");
                forgeCheckBox.setToolTipText(I18n.tf("play.forge_on", selected.baseVersion));
                forgeCheckBox.setForeground(McTheme.GOLD_BADGE);
            } else {
                forgeCheckBox.setEnabled(false);
                forgeCheckBox.setSelected(false);
                forgeCheckBox.setText("Forge");
                forgeCheckBox.setToolTipText(I18n.tf("play.forge_off", selected.id));
                forgeCheckBox.setForeground(McTheme.TEXT_DISABLED);
            }

            syncOptiFineCheckState();

            if (packsPanel != null) {
                packsPanel.syncPackFolderForVersion(selected.baseVersion);
            }
            if (!updatingProfileCombo && activeProfile != null && !selected.id.equalsIgnoreCase(activeProfile.version)) {
                config.setVersion(selected.id);
                persistActiveProfile();
            }
            updateSummaryStrip();
        } finally {
            updatingModChecks = false;
        }
    }

    private void syncOptiFineCheckState() {
        MojangAPI.VersionInfo selected = (MojangAPI.VersionInfo) versionCombo.getSelectedItem();
        boolean prev = updatingModChecks;
        updatingModChecks = true;
        try {
            if (selected == null || !selected.optiFineSupported || !selected.forgeSupported) {
                optiFineCheckBox.setEnabled(false);
                optiFineCheckBox.setSelected(false);
                optiFineCheckBox.setText("OptiFine");
                optiFineCheckBox.setToolTipText(selected == null ? "OptiFine"
                        : I18n.tf("play.of_off", selected.id));
                optiFineCheckBox.setForeground(McTheme.TEXT_DISABLED);
            } else if (!forgeCheckBox.isEnabled() || !forgeCheckBox.isSelected()) {
                optiFineCheckBox.setEnabled(false);
                optiFineCheckBox.setSelected(false);
                optiFineCheckBox.setText("OptiFine");
                optiFineCheckBox.setToolTipText(I18n.t("play.of_need_forge"));
                optiFineCheckBox.setForeground(McTheme.TEXT_DISABLED);
            } else {
                optiFineCheckBox.setEnabled(true);
                optiFineCheckBox.setSelected(config.isUseOptiFine());
                optiFineCheckBox.setText("OptiFine");
                optiFineCheckBox.setToolTipText(I18n.tf("play.of_on", selected.baseVersion));
                optiFineCheckBox.setForeground(McTheme.BLUE_BADGE);
            }
        } finally {
            updatingModChecks = prev;
        }
    }

    private void saveMainState() {
        String user = usernameField.getText().trim();
        config.setUsername(user.isEmpty() ? "Player" : user);
        MojangAPI.VersionInfo selected = (MojangAPI.VersionInfo) versionCombo.getSelectedItem();
        if (selected != null && !"info".equals(selected.type)) {
            config.setVersion(selected.id);
        }
        if (forgeCheckBox.isEnabled()) {
            config.setUseForge(forgeCheckBox.isSelected());
            if (!forgeCheckBox.isSelected()) {
                config.setUseOptiFine(false);
            }
        }
        if (optiFineCheckBox.isEnabled()) {
            config.setUseOptiFine(optiFineCheckBox.isSelected());
        }
        config.setForceUpdate(forceUpdateCheck.isSelected());
        config.save();
        persistActiveProfile();
    }

    private void reloadProfilesCombo(String selectId, boolean applySettings) {
        updatingProfileCombo = true;
        try {
            File baseDir = new File(config.getGameDir());
            List<ProfileManager.Profile> list = ProfileManager.listProfiles(baseDir, config);
            profileCombo.removeAllItems();
            ProfileManager.Profile chosen = null;
            for (ProfileManager.Profile p : list) {
                profileCombo.addItem(p);
                if (p.id.equalsIgnoreCase(selectId)) {
                    chosen = p;
                }
            }
            if (chosen == null && !list.isEmpty()) {
                chosen = list.get(0);
            }
            if (chosen != null) {
                profileCombo.setSelectedItem(chosen);
                activeProfile = chosen;
                config.setActiveProfileId(chosen.id);
                if (applySettings) {
                    applyProfileToUI(chosen);
                }
            }
        } finally {
            updatingProfileCombo = false;
        }
    }

    private void onProfileComboChanged() {
        if (updatingProfileCombo) return;
        ProfileManager.Profile next = (ProfileManager.Profile) profileCombo.getSelectedItem();
        if (next == null) return;
        if (activeProfile != null && activeProfile.id.equalsIgnoreCase(next.id)) return;

        // Save outgoing profile before switching
        persistActiveProfile();

        activeProfile = next;
        config.setActiveProfileId(next.id);
        applyProfileToUI(next);
        config.save();
    }

    private void applyProfileToUI(ProfileManager.Profile p) {
        if (p == null) return;
        boolean prevUpd = updatingProfileCombo;
        updatingProfileCombo = true;
        try {
            config.setVersion(p.version);
            config.setUseForge(p.useForge);
            config.setUseOptiFine(p.useForge && p.useOptiFine);
            config.setRamMb(p.ramMb);
            config.setPerformancePreset(p.performancePreset);
            config.setCustomJvmArgs(p.customJvmArgs);

            // Sync Settings tab controls
            if (presetCombo != null) {
                presetCombo.setSelectedItem(PerformanceProfile.Preset.fromId(p.performancePreset));
            }
            if (ramCombo != null) {
                selectRamInCombo(p.ramMb);
            }
            if (customJvmField != null) {
                customJvmField.setText(p.customJvmArgs != null ? p.customJvmArgs : "");
            }

            // Select matching version in versionCombo if already loaded
            boolean foundVersion = false;
            for (int i = 0; i < versionCombo.getItemCount(); i++) {
                MojangAPI.VersionInfo v = versionCombo.getItemAt(i);
                if (v != null && v.id.equalsIgnoreCase(p.version)) {
                    versionCombo.setSelectedIndex(i);
                    foundVersion = true;
                    break;
                }
            }
            if (foundVersion) {
                onVersionSelectionChanged();
            }
            if (modsPanel != null) modsPanel.refresh();
            if (packsPanel != null) packsPanel.refresh();
            updateSummaryStrip();
        } finally {
            updatingProfileCombo = prevUpd;
        }
    }

    private void persistActiveProfile() {
        if (activeProfile == null) return;
        activeProfile.version = config.getVersion();
        activeProfile.useForge = config.isUseForge();
        activeProfile.useOptiFine = config.isUseForge() && config.isUseOptiFine();
        activeProfile.ramMb = config.getRamMb();
        activeProfile.performancePreset = config.getPerformancePreset();
        activeProfile.customJvmArgs = config.getCustomJvmArgs();
        try {
            ProfileManager.saveProfile(new File(config.getGameDir()), activeProfile, config);
        } catch (Exception ignored) {}
        if (profileCombo != null) {
            profileCombo.repaint();
        }
    }

    private void openProfilesManagerDialog() {
        persistActiveProfile();
        ProfilesManagerDialog dlg = new ProfilesManagerDialog(this, config, selected -> {
            reloadProfilesCombo(selected.id, true);
            config.save();
        });
        dlg.setVisible(true);
        // Refresh dropdown labels in case a profile was renamed or deleted
        reloadProfilesCombo(config.getActiveProfileId(), false);
    }

    private void openServerLauncherWindow() {
        if (serverWindow != null && serverWindow.isDisplayable()) {
            serverWindow.setState(Frame.NORMAL);
            serverWindow.setVisible(true);
            serverWindow.toFront();
            serverWindow.requestFocus();
            return;
        }
        serverWindow = new ServerLauncherWindow(false, port -> {
            SwingUtilities.invokeLater(() -> {
                setState(Frame.NORMAL);
                setVisible(true);
                toFront();
                requestFocus();
                onlinePanel.setPortFromExternal(port);
                switchTab(CARD_ONLINE);
            });
        }, () -> new File(config.getActiveInstanceDir(), "mods"));
        serverWindow.setVisible(true);
    }

    private void openGameFolder() {
        File dir = config.getActiveInstanceDir();
        if (!dir.exists()) dir.mkdirs();
        try {
            Desktop.getDesktop().open(dir);
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, dir.getAbsolutePath(),
                    I18n.t("set.err"), JOptionPane.ERROR_MESSAGE);
        }
    }

    private void triggerLaunch() {
        if (isLaunching) return;

        MojangAPI.VersionInfo selected = (MojangAPI.VersionInfo) versionCombo.getSelectedItem();
        if (selected == null || "info".equals(selected.type)) {
            JOptionPane.showMessageDialog(this, I18n.t("play.select_version"), I18n.t("set.err"), JOptionPane.WARNING_MESSAGE);
            return;
        }

        if (!config.isElyMode()) {
            String rawNick = usernameField.getText().trim();
            if (rawNick.length() > 16) {
                JOptionPane.showMessageDialog(this,
                        I18n.tf("play.nick_too_long_msg", rawNick.length()),
                        I18n.t("play.nick_too_long_title"), JOptionPane.WARNING_MESSAGE);
                usernameField.requestFocusInWindow();
                return;
            }
        }

        saveMainState();

        boolean launchForge = forgeCheckBox.isEnabled() && forgeCheckBox.isSelected();
        boolean launchOptiFine = launchForge && optiFineCheckBox.isEnabled() && optiFineCheckBox.isSelected();

        isLaunching = true;
        setControlsEnabled(false);
        progressBar.setProgress(2, I18n.t("play.preparing"));

        GameLauncher.launch(config, selected, launchForge, launchOptiFine, new GameLauncher.LaunchCallback() {
            @Override
            public void onStatus(String status, int percent) {
                SwingUtilities.invokeLater(() -> progressBar.setProgress(percent, status));
            }

            @Override
            public void onError(String error, Throwable t) {
                SwingUtilities.invokeLater(() -> {
                    isLaunching = false;
                    setControlsEnabled(true);
                    progressBar.setProgress(0, I18n.t("play.err_launch"));
                    JOptionPane.showMessageDialog(LauncherWindow.this,
                            (I18n.isEn() ? "Failed to launch game:\n" : "Не удалось запустить игру:\n") + error,
                            I18n.t("play.err_launch"), JOptionPane.ERROR_MESSAGE);
                });
            }

            @Override
            public void onSuccess() {
                SwingUtilities.invokeLater(() -> {
                    if (config.isForceUpdate()) {
                        config.setForceUpdate(false);
                        forceUpdateCheck.setSelected(false);
                        config.save();
                    }
                    Timer t = new Timer(1200, e -> {
                        isLaunching = false;
                        setControlsEnabled(true);
                        modsPanel.refresh();
                        progressBar.setProgress(0, I18n.t("play.launched"));
                        if (config.isMinimizeOnLaunch()) {
                            setState(Frame.ICONIFIED);
                        }
                    });
                    t.setRepeats(false);
                    t.start();
                });
            }

            @Override
            public void onGameExited(int exitCode) {
                SwingUtilities.invokeLater(() -> {
                    isLaunching = false;
                    setControlsEnabled(true);
                    modsPanel.refresh();
                    if (config.isMinimizeOnLaunch()) {
                        setState(Frame.NORMAL);
                        setVisible(true);
                        toFront();
                        requestFocus();
                    }
                    if (exitCode == 0) {
                        progressBar.setProgress(0, I18n.t("play.closed"));
                    }
                });
            }

            @Override
            public void onGameCrashed(int exitCode, File logOrCrashFile, File logsFolder, String snippet) {
                SwingUtilities.invokeLater(() -> {
                    setState(Frame.NORMAL);
                    setVisible(true);
                    toFront();
                    progressBar.setProgress(0, I18n.tf("play.err_crashed", exitCode));
                    showCrashDialog(exitCode, logOrCrashFile, logsFolder, snippet);
                });
            }
        });
    }

    public void showCrashDialog(int exitCode, File logOrCrashFile, File logsFolder, String snippet) {
        JDialog dialog = new JDialog(this, I18n.t("crash.title"), true);
        dialog.setSize(640, 390);
        dialog.setLocationRelativeTo(this);
        dialog.setResizable(true);

        JPanel root = new JPanel(new BorderLayout(0, 10));
        root.setBackground(McTheme.PANEL_SOLID);
        root.setBorder(new CompoundBorder(
                new LineBorder(McTheme.BORDER_OUTER, 2),
                new EmptyBorder(14, 16, 14, 16)
        ));

        JPanel top = new JPanel(new GridLayout(2, 1, 0, 3));
        top.setOpaque(false);

        JLabel title = new JLabel(I18n.tf("crash.heading", exitCode));
        title.setFont(new Font("Segoe UI", Font.BOLD, 15));
        title.setForeground(new Color(240, 110, 110));
        top.add(title);

        String fileHint = logOrCrashFile != null ? logOrCrashFile.getName() : "launcher_game.log";
        JLabel sub = McTheme.createMutedLabel(I18n.tf("crash.prompt", fileHint));
        top.add(sub);
        root.add(top, BorderLayout.NORTH);

        JTextArea logPreview = new JTextArea(snippet != null ? snippet : "");
        logPreview.setEditable(false);
        logPreview.setLineWrap(true);
        logPreview.setWrapStyleWord(true);
        logPreview.setFont(new Font("Consolas", Font.PLAIN, 12));
        logPreview.setBackground(McTheme.SURFACE_RECESSED);
        logPreview.setForeground(McTheme.TEXT_PRIMARY);
        logPreview.setCaretPosition(0);
        logPreview.setBorder(new EmptyBorder(8, 8, 8, 8));

        JScrollPane sp = new JScrollPane(logPreview);
        sp.setBorder(McTheme.createRecessedBorder());
        root.add(sp, BorderLayout.CENTER);

        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        buttons.setOpaque(false);

        McTheme.McButton openLogBtn = new McTheme.McButton(I18n.t("crash.open_log"), McTheme.ACCENT_GREEN, McTheme.ACCENT_GREEN_HOVER);
        openLogBtn.addActionListener(e -> {
            if (logOrCrashFile != null && logOrCrashFile.exists()) {
                try {
                    Desktop.getDesktop().open(logOrCrashFile);
                } catch (Exception ex) {
                    JOptionPane.showMessageDialog(dialog, logOrCrashFile.getAbsolutePath(),
                            I18n.t("set.err"), JOptionPane.ERROR_MESSAGE);
                }
            }
            dialog.dispose();
        });

        McTheme.McButton openFolderBtn = new McTheme.McButton(I18n.t("crash.open_folder"));
        openFolderBtn.addActionListener(e -> {
            File dir = logsFolder != null && logsFolder.exists() ? logsFolder : new File(config.getGameDir());
            try {
                Desktop.getDesktop().open(dir);
            } catch (Exception ex) {
                JOptionPane.showMessageDialog(dialog, dir.getAbsolutePath(),
                        I18n.t("set.err"), JOptionPane.ERROR_MESSAGE);
            }
        });

        McTheme.McButton uploadMclogsBtn = new McTheme.McButton(I18n.t("crash.upload"), new Color(46, 98, 152), new Color(60, 120, 184));
        uploadMclogsBtn.addActionListener(e -> {
            uploadMclogsBtn.setEnabled(false);
            uploadMclogsBtn.setText(I18n.t("crash.uploading"));
            new Thread(() -> {
                try {
                    String url = MclogsUploader.upload(logOrCrashFile, snippet);
                    SwingUtilities.invokeLater(() -> {
                        Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new java.awt.datatransfer.StringSelection(url), null);
                        uploadMclogsBtn.setText(I18n.t("lan.copied"));
                        int openRes = JOptionPane.showConfirmDialog(
                                dialog,
                                I18n.tf("crash.uploaded_msg", url),
                                I18n.t("crash.uploaded_title"),
                                JOptionPane.YES_NO_OPTION,
                                JOptionPane.INFORMATION_MESSAGE);
                        if (openRes == JOptionPane.YES_OPTION) {
                            openUrlInBrowser(url);
                        }
                        uploadMclogsBtn.setEnabled(true);
                        uploadMclogsBtn.setText(I18n.t("crash.upload"));
                    });
                } catch (Exception ex) {
                    SwingUtilities.invokeLater(() -> {
                        uploadMclogsBtn.setEnabled(true);
                        uploadMclogsBtn.setText(I18n.t("crash.upload"));
                        JOptionPane.showMessageDialog(dialog, ex.getMessage(), I18n.t("set.err"), JOptionPane.ERROR_MESSAGE);
                    });
                }
            }, "MclogsUploadThread").start();
        });

        McTheme.McButton closeBtn = new McTheme.McButton(I18n.t("crash.close"));
        closeBtn.addActionListener(e -> dialog.dispose());

        buttons.add(uploadMclogsBtn);
        buttons.add(openLogBtn);
        buttons.add(openFolderBtn);
        buttons.add(closeBtn);
        root.add(buttons, BorderLayout.SOUTH);

        dialog.setContentPane(root);
        dialog.setVisible(true);
    }

    private void setControlsEnabled(boolean enabled) {
        usernameField.setEnabled(enabled);
        elyAuthBtn.setEnabled(enabled);
        if (profileCombo != null) profileCombo.setEnabled(enabled);
        if (manageProfilesBtn != null) manageProfilesBtn.setEnabled(enabled);
        versionCombo.setEnabled(enabled);
        refreshVersionsBtn.setEnabled(enabled);
        forceUpdateCheck.setEnabled(enabled);
        playButton.setEnabled(enabled);
        if (enabled) {
            onVersionSelectionChanged();
            syncAccountUI();
        } else {
            forgeCheckBox.setEnabled(false);
            optiFineCheckBox.setEnabled(false);
            elySkinsCheckBox.setEnabled(false);
        }
    }

    private void syncAccountUI() {
        boolean prev = updatingModChecks;
        updatingModChecks = true;
        try {
            if (config.isElyMode()) {
                elyAccountLabel.setText(config.getElyUsername());
                accountFieldLayout.show(accountFieldHolder, "ELY");
                elyAuthBtn.setText(I18n.t("play.logout"));
                elyAuthBtn.setColors(McTheme.DANGER_BTN, McTheme.DANGER_BTN_HOVER);
                elySkinsCheckBox.setSelected(true);
                elySkinsCheckBox.setEnabled(false);
                elySkinsCheckBox.setForeground(McTheme.ACCENT_GREEN_BRIGHT);
                elySkinsCheckBox.setToolTipText(I18n.t("play.skins_auto"));
            } else {
                accountFieldLayout.show(accountFieldHolder, "OFFLINE");
                elyAuthBtn.setText("Ely.by");
                elyAuthBtn.setColors(new Color(44, 110, 62), new Color(56, 134, 78));
                elySkinsCheckBox.setEnabled(!isLaunching);
                elySkinsCheckBox.setSelected(config.isUseElySkins());
                elySkinsCheckBox.setForeground(McTheme.ACCENT_GREEN_BRIGHT);
                elySkinsCheckBox.setToolTipText(I18n.t("play.skins_tip"));
            }
        } finally {
            updatingModChecks = prev;
        }
    }

    private void refreshSkinAvatarAsync() {
        final boolean useEly = config.isElyMode() || config.isUseElySkins();
        final String targetName = config.isElyMode()
                ? config.getElyUsername()
                : (usernameField != null ? usernameField.getText().trim() : config.getUsername());
        final String knownUuid = config.isElyMode() ? config.getElyUuid() : null;

        if (!useEly || targetName == null || targetName.isEmpty()) {
            headAvatarImage = ElyAuthService.createDefaultSteveHead(40);
            if (headAvatarComp != null) headAvatarComp.repaint();
            return;
        }

        new Thread(() -> {
            BufferedImage img = ElyAuthService.fetchHeadAvatar(targetName, knownUuid);
            SwingUtilities.invokeLater(() -> {
                headAvatarImage = img;
                if (headAvatarComp != null) headAvatarComp.repaint();
            });
        }, "ElyAvatarLoader").start();
    }

    private void openUrlInBrowser(String url) {
        try {
            if (Desktop.isDesktopSupported()) {
                Desktop.getDesktop().browse(URI.create(url));
            }
        } catch (Exception ignored) {}
    }

    public void showElyLoginDialog() {
        JDialog dialog = new JDialog(this, I18n.t("ely.title"), true);
        dialog.setSize(430, 305);
        dialog.setLocationRelativeTo(this);
        dialog.setResizable(false);

        JPanel root = new JPanel(new BorderLayout(0, 10));
        root.setBackground(McTheme.PANEL_SOLID);
        root.setBorder(new CompoundBorder(
                new LineBorder(McTheme.BORDER_OUTER, 2),
                new EmptyBorder(14, 16, 14, 16)
        ));

        JPanel header = new JPanel(new GridLayout(2, 1, 0, 2));
        header.setOpaque(false);
        JLabel title = new JLabel(I18n.t("ely.heading"));
        title.setFont(new Font("Segoe UI", Font.BOLD, 15));
        title.setForeground(McTheme.ACCENT_GREEN_BRIGHT);
        header.add(title);
        header.add(McTheme.createMutedLabel(I18n.t("ely.subtitle")));
        root.add(header, BorderLayout.NORTH);

        JPanel form = new JPanel(new GridBagLayout());
        form.setOpaque(false);
        GridBagConstraints g = new GridBagConstraints();
        g.insets = new Insets(5, 3, 5, 3);
        g.fill = GridBagConstraints.HORIZONTAL;
        g.anchor = GridBagConstraints.WEST;

        g.gridx = 0; g.gridy = 0; g.weightx = 0.0;
        form.add(McTheme.createFieldLabel(I18n.t("ely.login_lbl")), g);
        g.gridx = 1; g.weightx = 1.0;
        JTextField loginField = McTheme.createTextField(config.getUsername(), 20);
        form.add(loginField, g);

        g.gridx = 0; g.gridy = 1; g.weightx = 0.0;
        form.add(McTheme.createFieldLabel(I18n.t("ely.pass_lbl")), g);
        g.gridx = 1; g.weightx = 1.0;
        JPasswordField passField = new JPasswordField(20);
        passField.setFont(McTheme.FONT_REGULAR);
        passField.setBackground(McTheme.SURFACE_RECESSED);
        passField.setForeground(McTheme.TEXT_PRIMARY);
        passField.setCaretColor(McTheme.TEXT_PRIMARY);
        passField.setBorder(new CompoundBorder(
                new LineBorder(McTheme.BORDER_LIGHT, 1),
                new EmptyBorder(5, 8, 5, 8)
        ));
        form.add(passField, g);

        g.gridx = 0; g.gridy = 2; g.weightx = 0.0;
        form.add(McTheme.createFieldLabel(I18n.t("ely.totp_lbl")), g);
        g.gridx = 1; g.weightx = 1.0;
        JTextField totpField = McTheme.createTextField("", 10);
        totpField.setToolTipText(I18n.t("ely.totp_hint"));
        form.add(totpField, g);

        g.gridx = 0; g.gridy = 3; g.gridwidth = 2;
        JLabel statusLbl = McTheme.createMutedLabel(I18n.t("ely.totp_hint"));
        form.add(statusLbl, g);

        root.add(form, BorderLayout.CENTER);

        JPanel footer = new JPanel(new BorderLayout(6, 0));
        footer.setOpaque(false);

        McTheme.McButton regBtn = new McTheme.McButton(I18n.t("ely.reg_btn"));
        regBtn.setFont(McTheme.FONT_SMALL);
        regBtn.addActionListener(e -> openUrlInBrowser(ElyAuthService.ELY_REGISTER_URL));
        footer.add(regBtn, BorderLayout.WEST);

        JPanel rightBtns = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        rightBtns.setOpaque(false);

        McTheme.McButton loginBtn = new McTheme.McButton(I18n.t("ely.signin_btn"), McTheme.ACCENT_GREEN, McTheme.ACCENT_GREEN_HOVER);
        McTheme.McButton cancelBtn = new McTheme.McButton(I18n.t("ely.cancel_btn"));
        cancelBtn.addActionListener(e -> dialog.dispose());

        ActionListener doLogin = ev -> {
            String login = loginField.getText().trim();
            String pass = new String(passField.getPassword());
            String totp = totpField.getText().trim();
            loginBtn.setEnabled(false);
            statusLbl.setForeground(McTheme.TEXT_MUTED);
            statusLbl.setText(I18n.t("ely.working"));

            new Thread(() -> {
                try {
                    ElyAuthService.AuthResult res = ElyAuthService.authenticate(login, pass, totp, config.getElyClientToken());
                    SwingUtilities.invokeLater(() -> {
                        config.setAuthMode("ely");
                        config.setElyUsername(res.username);
                        config.setElyUuid(res.uuid);
                        config.setElyAccessToken(res.accessToken);
                        config.setElyClientToken(res.clientToken);
                        config.setUseElySkins(true);
                        config.save();
                        syncAccountUI();
                        refreshSkinAvatarAsync();
                        dialog.dispose();
                    });
                } catch (Exception ex) {
                    SwingUtilities.invokeLater(() -> {
                        loginBtn.setEnabled(true);
                        statusLbl.setForeground(new Color(240, 110, 110));
                        statusLbl.setText(ex.getMessage());
                        if (ex instanceof ElyAuthService.AuthException && ((ElyAuthService.AuthException) ex).requiresTwoFactor) {
                            totpField.requestFocusInWindow();
                        }
                    });
                }
            }, "ElyAuthThread").start();
        };

        loginBtn.addActionListener(doLogin);
        passField.addActionListener(doLogin);
        totpField.addActionListener(doLogin);

        rightBtns.add(loginBtn);
        rightBtns.add(cancelBtn);
        footer.add(rightBtns, BorderLayout.EAST);
        root.add(footer, BorderLayout.SOUTH);

        dialog.setContentPane(root);
        dialog.setVisible(true);
    }

    private static class VersionCellRenderer extends DefaultListCellRenderer {
        @Override
        public Component getListCellRendererComponent(JList<?> list, Object value, int index,
                                                      boolean isSelected, boolean cellHasFocus) {
            JLabel lbl = (JLabel) super.getListCellRendererComponent(list, value, index, isSelected, cellHasFocus);
            lbl.setBorder(new EmptyBorder(4, 8, 4, 8));
            lbl.setFont(McTheme.FONT_REGULAR);
            if (isSelected) {
                lbl.setBackground(McTheme.ACCENT_GREEN);
                lbl.setForeground(Color.WHITE);
            } else {
                lbl.setBackground(McTheme.SURFACE_RECESSED);
                if (value instanceof MojangAPI.VersionInfo) {
                    MojangAPI.VersionInfo v = (MojangAPI.VersionInfo) value;
                    if (v.forgeSupported && v.optiFineSupported) {
                        lbl.setForeground(McTheme.TEXT_PRIMARY);
                    } else if ("old_beta".equalsIgnoreCase(v.type) || "old_alpha".equalsIgnoreCase(v.type)) {
                        lbl.setForeground(new Color(205, 185, 130));
                    } else if ("april_fools".equalsIgnoreCase(v.type)) {
                        lbl.setForeground(new Color(220, 145, 220));
                    } else {
                        lbl.setForeground(McTheme.TEXT_PRIMARY);
                    }
                } else {
                    lbl.setForeground(McTheme.TEXT_PRIMARY);
                }
            }
            return lbl;
        }
    }
}
