package serverlauncher;

import launcher.I18n;
import launcher.McTheme;

import javax.imageio.ImageIO;
import javax.swing.*;
import javax.swing.border.*;
import javax.swing.text.DefaultCaret;
import java.awt.*;
import java.awt.event.*;
import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.IntConsumer;
import java.util.function.Supplier;

public class ServerLauncherWindow extends JFrame {

    private final boolean standalone;
    private final IntConsumer onOpenOnlinePort;
    private final Supplier<File> clientModsDirSupplier;
    private final ServerConfig config = new ServerConfig();
    private final ServerProcessManager processManager = new ServerProcessManager();

    private JComboBox<Object> versionCombo;
    private JCheckBox forgeCheck;
    private JCheckBox showOldCheck;
    private JComboBox<String> ramCombo;
    private JTextField portField;
    private JComboBox<String> authModeCombo;
    private JSpinner maxPlayersSpinner;

    private McTheme.McButton startBtn;
    private McTheme.McButton stopBtn;
    private McTheme.McButton killBtn;
    private McTheme.McButton openFolderBtn;
    private McTheme.McButton editPropBtn;
    private McTheme.McButton copyModsBtn;
    private McTheme.McButton openOnlineBtn;

    private JLabel statusLabel;
    private JTextArea consoleArea;
    private JTextField commandField;
    private McTheme.McButton sendBtn;

    private final List<String> commandHistory = new ArrayList<>();
    private int historyIndex = -1;

    private BufferedImage dirtTexture;
    private BufferedImage stoneLogo;

    private String customJarLabel() {
        return I18n.t("srv.custom_jar");
    }

    public ServerLauncherWindow() {
        this(true, null, null);
    }

    public ServerLauncherWindow(boolean standalone, IntConsumer onOpenOnlinePort) {
        this(standalone, onOpenOnlinePort, null);
    }

    public ServerLauncherWindow(boolean standalone, IntConsumer onOpenOnlinePort, Supplier<File> clientModsDirSupplier) {
        super("Simple Minecraft Server Launcher");
        this.standalone = standalone;
        this.onOpenOnlinePort = onOpenOnlinePort;
        this.clientModsDirSupplier = clientModsDirSupplier;
        config.load();
        loadAssets();
        initUI();
        setupListeners();
    }

    private void loadAssets() {
        try {
            dirtTexture = ImageIO.read(getClass().getResourceAsStream("/resources/dirt.png"));
        } catch (Exception ignored) {}
        try {
            stoneLogo = ImageIO.read(getClass().getResourceAsStream("/resources/minecraft_assembled_logo.png"));
        } catch (Exception ignored) {}
    }

    private void initUI() {
        setDefaultCloseOperation(JFrame.DO_NOTHING_ON_CLOSE);
        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                handleExit();
            }
        });

        McTheme.applyAppIcon(this);

        setSize(820, 640);
        setMinimumSize(new Dimension(740, 560));
        setLocationRelativeTo(null);

        JPanel contentPane = new JPanel(new BorderLayout(0, 8)) {
            @Override
            protected void paintComponent(Graphics g) {
                super.paintComponent(g);
                Graphics2D g2 = (Graphics2D) g.create();
                if (dirtTexture != null) {
                    int tile = 32;
                    g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
                    for (int x = 0; x < getWidth(); x += tile) {
                        for (int y = 0; y < getHeight(); y += tile) {
                            g2.drawImage(dirtTexture, x, y, tile, tile, null);
                        }
                    }
                    g2.setColor(new Color(0, 0, 0, 150));
                    g2.fillRect(0, 0, getWidth(), getHeight());
                } else {
                    g2.setColor(new Color(35, 23, 16));
                    g2.fillRect(0, 0, getWidth(), getHeight());
                }
                g2.dispose();
            }
        };
        contentPane.setBorder(new EmptyBorder(10, 18, 14, 18));
        setContentPane(contentPane);

        // 1. Header over dirt background
        contentPane.add(createHeader(), BorderLayout.NORTH);

        // 2. Main Dark Stone Panel
        JPanel mainStone = new JPanel(new BorderLayout(0, 10)) {
            @Override
            protected void paintComponent(Graphics g) {
                g.setColor(McTheme.PANEL_BG);
                g.fillRect(0, 0, getWidth(), getHeight());
                super.paintComponent(g);
            }
        };
        mainStone.setOpaque(false);
        mainStone.setBorder(new CompoundBorder(
                McTheme.createStonePanelBorder(),
                new EmptyBorder(12, 14, 12, 14)
        ));

        mainStone.add(createConfigPanel(), BorderLayout.NORTH);
        mainStone.add(createConsolePanel(), BorderLayout.CENTER);
        mainStone.add(createCommandBar(), BorderLayout.SOUTH);

        contentPane.add(mainStone, BorderLayout.CENTER);

        updateButtonStates(ServerProcessManager.ServerState.STOPPED);
    }

    private JComponent createHeader() {
        JPanel header = new JPanel(new FlowLayout(FlowLayout.CENTER, 12, 2));
        header.setOpaque(false);

        if (stoneLogo != null) {
            JComponent logoComp = new JComponent() {
                @Override
                public Dimension getPreferredSize() {
                    return new Dimension(245, 36);
                }

                @Override
                protected void paintComponent(Graphics g) {
                    Graphics2D g2 = (Graphics2D) g.create();
                    g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
                    g2.drawImage(stoneLogo, 0, 0, getWidth(), getHeight(), null);
                    g2.dispose();
                }
            };
            header.add(logoComp);
        }

        JLabel title = new JLabel(I18n.t("srv.header")) {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
                g2.setFont(getFont());
                FontMetrics fm = g2.getFontMetrics();
                int y = (getHeight() - fm.getHeight()) / 2 + fm.getAscent();
                g2.setColor(new Color(15, 15, 15, 220));
                g2.drawString(getText(), 2, y + 2);
                g2.setColor(McTheme.GOLD_BADGE);
                g2.drawString(getText(), 0, y);
                g2.dispose();
            }
        };
        title.setFont(new Font("Arial", Font.BOLD, 24));
        title.setPreferredSize(new Dimension(120, 36));
        header.add(title);
        return header;
    }

    private JPanel createConfigPanel() {
        JPanel wrapper = new JPanel(new BorderLayout(0, 8));
        wrapper.setOpaque(false);

        JPanel form = new JPanel(new GridBagLayout());
        form.setBackground(McTheme.SURFACE_RECESSED);
        form.setBorder(new CompoundBorder(
                McTheme.createRecessedBorder(),
                new EmptyBorder(8, 10, 8, 10)
        ));

        GridBagConstraints c = new GridBagConstraints();
        c.fill = GridBagConstraints.HORIZONTAL;
        c.anchor = GridBagConstraints.WEST;
        c.insets = new Insets(3, 4, 3, 4);

        // Row 0: Version + Forge + Old versions checkbox
        c.gridx = 0; c.gridy = 0; c.weightx = 0;
        JLabel vLbl = McTheme.createFieldLabel(I18n.t("srv.version"));
        vLbl.setPreferredSize(new Dimension(102, 28));
        form.add(vLbl, c);

        c.gridx = 1; c.gridy = 0; c.weightx = 1.0; c.gridwidth = 2;
        versionCombo = new JComboBox<>();
        McTheme.styleComboBox(versionCombo);
        versionCombo.setPreferredSize(new Dimension(240, 28));
        form.add(versionCombo, c);

        c.gridx = 3; c.gridy = 0; c.weightx = 0.0; c.gridwidth = 1;
        JPanel verOpts = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        verOpts.setOpaque(false);
        forgeCheck = McTheme.createCheckBox("Forge", config.useForge);
        forgeCheck.setFont(McTheme.FONT_BOLD);
        forgeCheck.setForeground(McTheme.GOLD_BADGE);
        forgeCheck.setMargin(new Insets(0, 0, 0, 0));
        showOldCheck = McTheme.createCheckBox(I18n.t("srv.old_check"), config.showOldVersions);
        showOldCheck.setFont(McTheme.FONT_SMALL);
        showOldCheck.setForeground(McTheme.TEXT_MUTED);
        showOldCheck.setMargin(new Insets(0, 0, 0, 0));
        verOpts.add(forgeCheck);
        verOpts.add(showOldCheck);
        form.add(verOpts, c);

        populateVersionCombo();

        // Row 1: RAM & Port
        c.gridwidth = 1;
        c.gridx = 0; c.gridy = 1; c.weightx = 0;
        form.add(McTheme.createFieldLabel(I18n.t("srv.ram")), c);

        c.gridx = 1; c.gridy = 1; c.weightx = 0.55;
        ramCombo = new JComboBox<>(new String[]{
                "512 MB",
                "1024 MB (1 GB)",
                "2048 MB (2 GB)",
                "3072 MB (3 GB)",
                "4096 MB (4 GB)",
                "6144 MB (6 GB)",
                "8192 MB (8 GB)"
        });
        McTheme.styleComboBox(ramCombo);
        ramCombo.setPreferredSize(new Dimension(180, 28));
        selectRam(config.ramMb);
        form.add(ramCombo, c);

        c.gridx = 2; c.gridy = 1; c.weightx = 0;
        JLabel portLbl = McTheme.createFieldLabel(I18n.t("srv.port"));
        portLbl.setBorder(new EmptyBorder(0, 8, 0, 0));
        form.add(portLbl, c);

        c.gridx = 3; c.gridy = 1; c.weightx = 0.45;
        portField = McTheme.createTextField(String.valueOf(config.port), 8);
        form.add(portField, c);

        // Row 2: Auth mode & Max Players
        c.gridx = 0; c.gridy = 2; c.weightx = 0;
        form.add(McTheme.createFieldLabel(I18n.t("srv.auth")), c);

        c.gridx = 1; c.gridy = 2; c.weightx = 0.55;
        authModeCombo = new JComboBox<>(new String[]{
                I18n.t("srv.auth_off"),
                I18n.t("srv.auth_on")
        });
        McTheme.styleComboBox(authModeCombo);
        authModeCombo.setPreferredSize(new Dimension(240, 28));
        ServerCatalog.ServerEntry initial = ServerCatalog.findById(config.selectedVersion);
        boolean initOnline = config.onlineMode && !(initial != null && ServerProcessManager.isLegacyDeadAuth(initial));
        authModeCombo.setSelectedIndex(initOnline ? 1 : 0);
        form.add(authModeCombo, c);

        c.gridx = 2; c.gridy = 2; c.weightx = 0;
        JLabel maxLbl = McTheme.createFieldLabel(I18n.t("srv.players"));
        maxLbl.setBorder(new EmptyBorder(0, 8, 0, 0));
        form.add(maxLbl, c);

        c.gridx = 3; c.gridy = 2; c.weightx = 0.45;
        maxPlayersSpinner = new JSpinner(new SpinnerNumberModel(Math.max(1, config.maxPlayers), 1, 200, 1));
        styleSpinner(maxPlayersSpinner);
        form.add(maxPlayersSpinner, c);

        wrapper.add(form, BorderLayout.CENTER);

        // Action Buttons Row
        JPanel actionBar = new JPanel(new BorderLayout(8, 0));
        actionBar.setOpaque(false);

        JPanel btnRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 5, 0));
        btnRow.setOpaque(false);

        startBtn = new McTheme.McButton(I18n.t("srv.start"), McTheme.ACCENT_GREEN, McTheme.ACCENT_GREEN_HOVER);
        stopBtn = new McTheme.McButton(I18n.t("srv.stop"), McTheme.DANGER_BTN, McTheme.DANGER_BTN_HOVER);
        killBtn = new McTheme.McButton(I18n.t("srv.kill"), new Color(108, 38, 38), new Color(132, 48, 48));
        openFolderBtn = new McTheme.McButton(I18n.t("srv.folder"));
        editPropBtn = new McTheme.McButton(I18n.t("srv.props"));
        copyModsBtn = new McTheme.McButton(I18n.t("srv.copy_mods"));
        copyModsBtn.setToolTipText(I18n.t("srv.copy_mods_tip"));

        btnRow.add(startBtn);
        btnRow.add(stopBtn);
        btnRow.add(killBtn);
        btnRow.add(openFolderBtn);
        btnRow.add(editPropBtn);
        btnRow.add(copyModsBtn);

        if (onOpenOnlinePort != null) {
            openOnlineBtn = new McTheme.McButton(I18n.t("srv.online"), new Color(44, 110, 62), new Color(56, 134, 78));
            openOnlineBtn.setToolTipText(I18n.isEn()
                    ? "Send this server port to the Online tab to share with friends"
                    : "Передать порт сервера во вкладку «Онлайн» для открытия друзьям");
            btnRow.add(openOnlineBtn);
        }

        actionBar.add(btnRow, BorderLayout.WEST);

        statusLabel = new JLabel(I18n.t("srv.st_stopped"));
        statusLabel.setFont(McTheme.FONT_BOLD);
        statusLabel.setForeground(McTheme.TEXT_MUTED);
        statusLabel.setHorizontalAlignment(SwingConstants.RIGHT);

        wrapper.add(actionBar, BorderLayout.SOUTH);
        return wrapper;
    }

    private void styleSpinner(JSpinner spinner) {
        spinner.setBorder(new LineBorder(McTheme.BORDER_LIGHT, 1));
        JComponent ed = spinner.getEditor();
        if (ed instanceof JSpinner.DefaultEditor) {
            JTextField tf = ((JSpinner.DefaultEditor) ed).getTextField();
            tf.setBackground(McTheme.SURFACE_RECESSED);
            tf.setForeground(McTheme.TEXT_PRIMARY);
            tf.setCaretColor(McTheme.TEXT_PRIMARY);
            tf.setFont(McTheme.FONT_REGULAR);
            tf.setBorder(new EmptyBorder(3, 6, 3, 6));
        }
    }

    private JPanel createConsolePanel() {
        JPanel panel = new JPanel(new BorderLayout(0, 5));
        panel.setOpaque(false);

        JPanel top = new JPanel(new BorderLayout(10, 0));
        top.setOpaque(false);
        top.add(McTheme.createFieldLabel(I18n.t("srv.console")), BorderLayout.WEST);

        JPanel topRight = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        topRight.setOpaque(false);
        topRight.add(statusLabel);

        McTheme.McButton clearBtn = new McTheme.McButton(I18n.t("srv.clear"));
        clearBtn.setFont(McTheme.FONT_SMALL);
        clearBtn.setPreferredSize(new Dimension(88, 24));
        clearBtn.addActionListener(e -> consoleArea.setText(""));
        topRight.add(clearBtn);
        top.add(topRight, BorderLayout.EAST);

        panel.add(top, BorderLayout.NORTH);

        consoleArea = new JTextArea();
        consoleArea.setEditable(false);
        consoleArea.setBackground(new Color(14, 14, 14));
        consoleArea.setForeground(new Color(185, 235, 170));
        consoleArea.setFont(new Font("Consolas", Font.PLAIN, 12));
        consoleArea.setLineWrap(true);
        consoleArea.setWrapStyleWord(true);
        consoleArea.setBorder(new EmptyBorder(6, 8, 6, 8));

        DefaultCaret caret = (DefaultCaret) consoleArea.getCaret();
        caret.setUpdatePolicy(DefaultCaret.ALWAYS_UPDATE);

        JScrollPane scroll = new JScrollPane(consoleArea);
        scroll.setBorder(McTheme.createRecessedBorder());
        McTheme.styleScrollPane(scroll);
        panel.add(scroll, BorderLayout.CENTER);

        if (I18n.isEn()) {
            appendLog("[Server] Ready. Select a version and click 'Start'.");
            appendLog("[Server] Set Auth Mode to Official Mojang or Offline / Ely.by.");
        } else {
            appendLog("[Сервер] Готов к запуску. Выберите версию и нажмите «Запустить».");
            appendLog("[Сервер] Режим входа можно переключить между Mojang и Офлайн / Ely.by.");
        }
        return panel;
    }

    private JPanel createCommandBar() {
        JPanel bottom = new JPanel(new BorderLayout(0, 6));
        bottom.setOpaque(false);

        JPanel quickRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 5, 0));
        quickRow.setOpaque(false);
        quickRow.add(McTheme.createMutedLabel(I18n.t("srv.cmds")));
        String[] cmds = {"help", "list", "save-all", "time set day", "stop"};
        for (String cmd : cmds) {
            McTheme.McButton b = new McTheme.McButton(cmd);
            b.setFont(McTheme.FONT_SMALL);
            b.setMargin(new Insets(3, 8, 3, 8));
            b.addActionListener(e -> processManager.sendCommand(cmd));
            quickRow.add(b);
        }
        bottom.add(quickRow, BorderLayout.NORTH);

        JPanel inputRow = new JPanel(new BorderLayout(8, 0));
        inputRow.setOpaque(false);

        JLabel prompt = new JLabel(">");
        prompt.setFont(new Font("Consolas", Font.BOLD, 15));
        prompt.setForeground(McTheme.ACCENT_GREEN_BRIGHT);
        inputRow.add(prompt, BorderLayout.WEST);

        commandField = McTheme.createTextField("", 30);
        commandField.setFont(new Font("Consolas", Font.PLAIN, 13));
        inputRow.add(commandField, BorderLayout.CENTER);

        sendBtn = new McTheme.McButton(I18n.t("srv.send"), McTheme.ACCENT_GREEN, McTheme.ACCENT_GREEN_HOVER);
        sendBtn.setPreferredSize(new Dimension(110, 32));
        inputRow.add(sendBtn, BorderLayout.EAST);

        bottom.add(inputRow, BorderLayout.SOUTH);
        return bottom;
    }

    private void populateVersionCombo() {
        Object prevSelected = versionCombo.getSelectedItem();
        String wantedId = config.selectedVersion;
        if (prevSelected instanceof ServerCatalog.ServerEntry) {
            wantedId = ((ServerCatalog.ServerEntry) prevSelected).id;
        }
        versionCombo.removeAllItems();
        List<ServerCatalog.ServerEntry> list = ServerCatalog.getFilteredEntries(showOldCheck.isSelected());
        ServerCatalog.ServerEntry toSelect = null;
        for (ServerCatalog.ServerEntry e : list) {
            versionCombo.addItem(e);
            if (e.id.equalsIgnoreCase(wantedId)) {
                toSelect = e;
            }
        }
        String customLbl = customJarLabel();
        versionCombo.addItem(customLbl);

        if (toSelect != null) {
            versionCombo.setSelectedItem(toSelect);
        } else if (customLbl.equals(prevSelected) || (config.customJarPath != null && !config.customJarPath.isEmpty() && ServerCatalog.findById(wantedId) == null)) {
            versionCombo.setSelectedItem(customLbl);
        } else if (versionCombo.getItemCount() > 0) {
            versionCombo.setSelectedIndex(0);
        }
    }

    private void setupListeners() {
        processManager.addLogListener(line -> SwingUtilities.invokeLater(() -> appendLog(line)));
        processManager.addStateListener(state -> SwingUtilities.invokeLater(() -> updateButtonStates(state)));

        showOldCheck.addActionListener(e -> {
            config.showOldVersions = showOldCheck.isSelected();
            config.save();
            populateVersionCombo();
        });

        versionCombo.addActionListener(e -> {
            Object sel = versionCombo.getSelectedItem();
            if (sel instanceof ServerCatalog.ServerEntry) {
                ServerCatalog.ServerEntry entry = (ServerCatalog.ServerEntry) sel;
                if (ServerProcessManager.isLegacyDeadAuth(entry)) {
                    authModeCombo.setSelectedIndex(0);
                }
            }
            syncForgeControls();
        });

        forgeCheck.addActionListener(e -> {
            config.useForge = forgeCheck.isSelected();
            config.save();
            syncForgeControls();
        });

        copyModsBtn.addActionListener(e -> copyClientModsToServer());
        syncForgeControls();

        startBtn.addActionListener(e -> {
            saveSettingsFromUI();
            Object sel = versionCombo.getSelectedItem();
            ServerCatalog.ServerEntry entry = null;
            if (sel instanceof ServerCatalog.ServerEntry) {
                entry = (ServerCatalog.ServerEntry) sel;
            } else {
                JFileChooser fc = new JFileChooser();
                fc.setDialogTitle("Выберите server.jar");
                if (fc.showOpenDialog(this) != JFileChooser.APPROVE_OPTION) {
                    return;
                }
                config.customJarPath = fc.getSelectedFile().getAbsolutePath();
                config.save();
            }
            processManager.startServer(entry, config);
        });

        stopBtn.addActionListener(e -> processManager.stopServer());
        killBtn.addActionListener(e -> processManager.killServer());
        openFolderBtn.addActionListener(e -> openCurrentServerFolder());
        editPropBtn.addActionListener(e -> openPropertiesEditor());

        if (openOnlineBtn != null && onOpenOnlinePort != null) {
            openOnlineBtn.addActionListener(e -> {
                int p = parsePortSafe();
                onOpenOnlinePort.accept(p);
            });
        }

        ActionListener sendAction = e -> sendCurrentCommand();
        sendBtn.addActionListener(sendAction);
        commandField.addActionListener(sendAction);

        commandField.addKeyListener(new KeyAdapter() {
            @Override
            public void keyPressed(KeyEvent e) {
                if (e.getKeyCode() == KeyEvent.VK_UP && !commandHistory.isEmpty()) {
                    if (historyIndex == -1) historyIndex = commandHistory.size() - 1;
                    else if (historyIndex > 0) historyIndex--;
                    commandField.setText(commandHistory.get(historyIndex));
                } else if (e.getKeyCode() == KeyEvent.VK_DOWN && !commandHistory.isEmpty()) {
                    if (historyIndex != -1 && historyIndex < commandHistory.size() - 1) {
                        historyIndex++;
                        commandField.setText(commandHistory.get(historyIndex));
                    } else {
                        historyIndex = -1;
                        commandField.setText("");
                    }
                }
            }
        });
    }

    private void sendCurrentCommand() {
        String cmd = commandField.getText().trim();
        if (cmd.isEmpty()) return;
        commandHistory.add(cmd);
        historyIndex = -1;
        commandField.setText("");
        processManager.sendCommand(cmd);
    }

    private void syncForgeControls() {
        Object sel = versionCombo.getSelectedItem();
        boolean supported = (sel instanceof ServerCatalog.ServerEntry)
                && ServerProcessManager.supportsForgeServer((ServerCatalog.ServerEntry) sel);
        boolean idle = processManager.getCurrentState() == ServerProcessManager.ServerState.STOPPED;
        forgeCheck.setEnabled(idle && supported);
        if (!supported) {
            forgeCheck.setSelected(false);
            forgeCheck.setForeground(McTheme.TEXT_DISABLED);
        } else {
            forgeCheck.setSelected(config.useForge);
            forgeCheck.setForeground(McTheme.GOLD_BADGE);
        }
        copyModsBtn.setEnabled(supported && forgeCheck.isSelected());
    }

    private void copyClientModsToServer() {
        File srcDir = null;
        if (clientModsDirSupplier != null) {
            srcDir = clientModsDirSupplier.get();
        } else {
            launcher.Config c = new launcher.Config();
            c.load();
            srcDir = new File(c.getActiveInstanceDir(), "mods");
        }
        if (srcDir == null || !srcDir.exists() || !srcDir.isDirectory()) {
            appendLog(I18n.isEn() ? "[Server] Client mods folder is empty." : "[Сервер] Папка модов клиента пуста.");
            return;
        }
        File dstDir = new File(resolveSelectedServerDir(), "mods");
        if (!dstDir.exists()) dstDir.mkdirs();

        int copied = 0;
        int skipped = 0;
        File[] files = srcDir.listFiles();
        if (files != null) {
            for (File f : files) {
                if (!f.isFile()) continue;
                String lower = f.getName().toLowerCase(Locale.ROOT);
                if (!lower.endsWith(".jar") && !lower.endsWith(".zip")) continue;
                // Skip client-only OptiFine jars
                if (lower.contains("optifine") || lower.startsWith("_launcher_optifine")) {
                    skipped++;
                    continue;
                }
                try {
                    Files.copy(f.toPath(), new File(dstDir, f.getName()).toPath(), StandardCopyOption.REPLACE_EXISTING);
                    copied++;
                } catch (Exception ex) {
                    appendLog("[Server] Copy failed (" + f.getName() + "): " + ex.getMessage());
                }
            }
        }
        appendLog(I18n.isEn()
                ? "[Server] Copied " + copied + " client mod(s) into " + dstDir.getAbsolutePath()
                  + (skipped > 0 ? " (skipped " + skipped + " client-only OptiFine)" : "")
                : "[Сервер] Скопировано модов клиента: " + copied + " -> " + dstDir.getAbsolutePath()
                  + (skipped > 0 ? " (пропущен клиентский OptiFine: " + skipped + ")" : ""));
    }

    private File resolveSelectedServerDir() {
        File dir = processManager.getCurrentServerDir();
        if (dir != null && dir.exists() && processManager.getCurrentState() != ServerProcessManager.ServerState.STOPPED) {
            return dir;
        }
        Object sel = versionCombo.getSelectedItem();
        String folder;
        if (sel instanceof ServerCatalog.ServerEntry) {
            ServerCatalog.ServerEntry entry = (ServerCatalog.ServerEntry) sel;
            boolean wantForge = forgeCheck != null && forgeCheck.isEnabled() && forgeCheck.isSelected()
                    && ServerProcessManager.supportsForgeServer(entry);
            folder = entry.id.replaceAll("[^a-zA-Z0-9._-]", "_") + (wantForge ? "-forge" : "");
        } else {
            folder = "custom";
        }
        File target = new File(config.serversBaseDir, folder);
        if (!target.exists()) target.mkdirs();
        return target;
    }

    private void openCurrentServerFolder() {
        File dir = resolveSelectedServerDir();
        try {
            Desktop.getDesktop().open(dir);
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, "Не удалось открыть папку:\n" + dir.getAbsolutePath(),
                    "Ошибка", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void openPropertiesEditor() {
        File dir = resolveSelectedServerDir();
        File propFile = new File(dir, "server.properties");
        if (!propFile.exists()) {
            JOptionPane.showMessageDialog(this,
                    "Файл server.properties еще не создан.\nЗапустите сервер хотя бы один раз.",
                    "Нет файла", JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        try {
            String content = new String(Files.readAllBytes(propFile.toPath()), StandardCharsets.UTF_8);
            JDialog dlg = new JDialog(this, "server.properties - " + dir.getName(), true);
            dlg.setSize(540, 440);
            dlg.setLocationRelativeTo(this);

            JPanel root = new JPanel(new BorderLayout(0, 8));
            root.setBackground(McTheme.PANEL_SOLID);
            root.setBorder(new EmptyBorder(10, 12, 10, 12));

            JTextArea area = new JTextArea(content);
            area.setFont(new Font("Consolas", Font.PLAIN, 12));
            area.setBackground(McTheme.SURFACE_RECESSED);
            area.setForeground(McTheme.TEXT_PRIMARY);
            area.setCaretColor(McTheme.TEXT_PRIMARY);
            area.setBorder(new EmptyBorder(6, 8, 6, 8));

            JScrollPane sp = new JScrollPane(area);
            sp.setBorder(McTheme.createRecessedBorder());
            McTheme.styleScrollPane(sp);
            root.add(sp, BorderLayout.CENTER);

            JPanel btns = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
            btns.setOpaque(false);
            McTheme.McButton save = new McTheme.McButton("Сохранить", McTheme.ACCENT_GREEN, McTheme.ACCENT_GREEN_HOVER);
            save.addActionListener(e -> {
                try {
                    Files.write(propFile.toPath(), area.getText().getBytes(StandardCharsets.UTF_8));
                    appendLog("[Сервер] server.properties сохранен.");
                    dlg.dispose();
                } catch (Exception ex) {
                    JOptionPane.showMessageDialog(dlg, "Ошибка сохранения: " + ex.getMessage(), "Ошибка", JOptionPane.ERROR_MESSAGE);
                }
            });
            McTheme.McButton cancel = new McTheme.McButton("Отмена");
            cancel.addActionListener(e -> dlg.dispose());
            btns.add(save);
            btns.add(cancel);
            root.add(btns, BorderLayout.SOUTH);

            dlg.setContentPane(root);
            dlg.setVisible(true);
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, "Не удалось прочитать server.properties:\n" + ex.getMessage(),
                    "Ошибка", JOptionPane.ERROR_MESSAGE);
        }
    }

    private int parsePortSafe() {
        try {
            int p = Integer.parseInt(portField.getText().trim());
            if (p > 0 && p <= 65535) return p;
        } catch (Exception ignored) {}
        return 25565;
    }

    private void saveSettingsFromUI() {
        Object sel = versionCombo.getSelectedItem();
        if (sel instanceof ServerCatalog.ServerEntry) {
            config.selectedVersion = ((ServerCatalog.ServerEntry) sel).id;
        }
        config.ramMb = parseRam((String) ramCombo.getSelectedItem());
        config.port = parsePortSafe();
        config.onlineMode = (authModeCombo.getSelectedIndex() == 1);
        config.maxPlayers = (Integer) maxPlayersSpinner.getValue();
        config.showOldVersions = showOldCheck.isSelected();
        config.useForge = forgeCheck.isEnabled() && forgeCheck.isSelected();
        config.save();
    }

    private void appendLog(String line) {
        consoleArea.append(line + "\n");
        if (consoleArea.getDocument().getLength() > 200_000) {
            consoleArea.setText(consoleArea.getText().substring(100_000));
        }
    }

    private void updateButtonStates(ServerProcessManager.ServerState state) {
        boolean idle = (state == ServerProcessManager.ServerState.STOPPED);
        versionCombo.setEnabled(idle);
        showOldCheck.setEnabled(idle);
        ramCombo.setEnabled(idle);
        portField.setEnabled(idle);
        authModeCombo.setEnabled(idle);
        maxPlayersSpinner.setEnabled(idle);
        syncForgeControls();

        switch (state) {
            case STOPPED:
                startBtn.setEnabled(true);
                stopBtn.setEnabled(false);
                killBtn.setEnabled(false);
                statusLabel.setText(I18n.t("srv.st_stopped"));
                statusLabel.setForeground(McTheme.TEXT_MUTED);
                break;
            case DOWNLOADING:
                startBtn.setEnabled(false);
                stopBtn.setEnabled(false);
                killBtn.setEnabled(false);
                statusLabel.setText(I18n.t("srv.st_dl"));
                statusLabel.setForeground(McTheme.GOLD_BADGE);
                break;
            case STARTING:
                startBtn.setEnabled(false);
                stopBtn.setEnabled(true);
                killBtn.setEnabled(true);
                statusLabel.setText(I18n.t("srv.st_starting"));
                statusLabel.setForeground(McTheme.GOLD_BADGE);
                break;
            case RUNNING:
                startBtn.setEnabled(false);
                stopBtn.setEnabled(true);
                killBtn.setEnabled(true);
                statusLabel.setText(I18n.tf("srv.st_running", config.port));
                statusLabel.setForeground(McTheme.ACCENT_GREEN_BRIGHT);
                break;
            case STOPPING:
                startBtn.setEnabled(false);
                stopBtn.setEnabled(false);
                killBtn.setEnabled(true);
                statusLabel.setText(I18n.t("srv.st_stopping"));
                statusLabel.setForeground(new Color(240, 145, 95));
                break;
        }
    }

    private void selectRam(int mb) {
        for (int i = 0; i < ramCombo.getItemCount(); i++) {
            if (ramCombo.getItemAt(i).startsWith(String.valueOf(mb) + " ")) {
                ramCombo.setSelectedIndex(i);
                return;
            }
        }
        ramCombo.setSelectedIndex(2);
    }

    private int parseRam(String text) {
        if (text == null) return 2048;
        try {
            return Integer.parseInt(text.split(" ")[0].trim());
        } catch (Exception e) {
            return 2048;
        }
    }

    private void handleExit() {
        if (processManager.getCurrentState() != ServerProcessManager.ServerState.STOPPED) {
            String[] opts = I18n.isEn()
                    ? new String[]{"Stop & Close", "Force Kill", "Cancel"}
                    : new String[]{"Остановить и закрыть", "Принудительно убить", "Отмена"};
            int opt = JOptionPane.showOptionDialog(
                    this,
                    I18n.isEn()
                            ? "Minecraft server is currently running!\nStop it before closing?"
                            : "Сервер Minecraft сейчас запущен!\nОстановить его перед закрытием окна?",
                    I18n.isEn() ? "Server Running" : "Сервер работает",
                    JOptionPane.YES_NO_CANCEL_OPTION,
                    JOptionPane.WARNING_MESSAGE,
                    null,
                    opts,
                    opts[0]
            );
            if (opt == 0) {
                processManager.stopServer();
            } else if (opt == 1) {
                processManager.killServer();
            } else {
                return;
            }
        }
        saveSettingsFromUI();
        dispose();
        if (standalone) {
            System.exit(0);
        }
    }
}
