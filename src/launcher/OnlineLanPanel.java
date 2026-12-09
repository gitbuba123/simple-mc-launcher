package launcher;

import javax.swing.*;
import javax.swing.border.*;
import java.awt.*;
import java.awt.datatransfer.StringSelection;
import java.io.File;

public class OnlineLanPanel extends JPanel {

    private final Config config;
    private final LanTunnelManager tunnelManager = new LanTunnelManager();

    private final JComboBox<LanTunnelManager.Mode> modeCombo;
    private final JTextField portField;
    private final McTheme.McButton detectPortBtn;
    private final JPanel customBoreRow;
    private final JTextField boreHostField;
    private final JTextField boreSecretField;

    private final JTextField addressField;
    private final McTheme.McButton copyBtn;
    private final McTheme.McButton toggleBtn;
    private final JLabel statusLabel;
    private final JTextArea logArea;

    private final Timer uiTimer;

    public OnlineLanPanel(Config config) {
        this.config = config;
        setOpaque(false);
        setLayout(new BorderLayout(0, 8));
        setBorder(new EmptyBorder(10, 14, 10, 14));

        // Top short hint
        JPanel topHeader = new JPanel(new GridLayout(2, 1, 0, 2));
        topHeader.setOpaque(false);
        JLabel title = new JLabel("Игра по сети (LAN) без Radmin, Hamachi и VPS");
        title.setFont(new Font("Segoe UI", Font.BOLD, 14));
        title.setForeground(McTheme.TEXT_PRIMARY);
        topHeader.add(title);

        JLabel hint = McTheme.createMutedLabel(
                "1) Откройте мир «Для сети» в игре (или сервер)  ->  2) Нажмите «Открыть доступ»  ->  3) Скиньте адрес другу.");
        topHeader.add(hint);
        add(topHeader, BorderLayout.NORTH);

        // Center controls
        JPanel center = new JPanel(new GridBagLayout());
        center.setOpaque(false);
        GridBagConstraints cg = new GridBagConstraints();
        cg.gridx = 0;
        cg.weightx = 1.0;
        cg.fill = GridBagConstraints.HORIZONTAL;
        cg.anchor = GridBagConstraints.NORTHWEST;

        // Config Box
        JPanel cfgBox = new JPanel(new GridBagLayout());
        cfgBox.setBackground(McTheme.SURFACE_RECESSED);
        cfgBox.setBorder(new CompoundBorder(
                McTheme.createRecessedBorder(),
                new EmptyBorder(7, 10, 7, 10)
        ));

        GridBagConstraints g = new GridBagConstraints();
        g.insets = new Insets(3, 4, 3, 4);
        g.fill = GridBagConstraints.HORIZONTAL;
        g.anchor = GridBagConstraints.WEST;

        // Row 0: Tunnel Mode
        g.gridx = 0; g.gridy = 0; g.weightx = 0.0;
        JLabel modeLbl = McTheme.createFieldLabel("Способ:");
        modeLbl.setPreferredSize(new Dimension(115, 28));
        cfgBox.add(modeLbl, g);

        g.gridx = 1; g.gridy = 0; g.weightx = 1.0; g.gridwidth = 2;
        modeCombo = new JComboBox<>(LanTunnelManager.Mode.values());
        McTheme.styleComboBox(modeCombo);
        modeCombo.setPreferredSize(new Dimension(280, 28));
        cfgBox.add(modeCombo, g);

        // Row 1: Local Port + Auto Detect
        g.gridwidth = 1;
        g.gridx = 0; g.gridy = 1; g.weightx = 0.0;
        JLabel portLbl = McTheme.createFieldLabel("Локальный порт:");
        portLbl.setPreferredSize(new Dimension(115, 28));
        cfgBox.add(portLbl, g);

        g.gridx = 1; g.gridy = 1; g.weightx = 1.0;
        portField = McTheme.createTextField("25565", 10);
        portField.setToolTipText("Порт, который написал Minecraft после «Открыть для сети», или 25565 для сервера");
        cfgBox.add(portField, g);

        g.gridx = 2; g.gridy = 1; g.weightx = 0.0;
        detectPortBtn = new McTheme.McButton("Найти LAN");
        detectPortBtn.setPreferredSize(new Dimension(106, 28));
        detectPortBtn.addActionListener(e -> detectLanPortNow(true));
        cfgBox.add(detectPortBtn, g);

        // Row 2: Custom Bore fields (shown only for CUSTOM_BORE mode)
        customBoreRow = new JPanel(new GridBagLayout());
        customBoreRow.setOpaque(false);
        GridBagConstraints bg = new GridBagConstraints();
        bg.insets = new Insets(2, 0, 0, 6);
        bg.fill = GridBagConstraints.HORIZONTAL;

        bg.gridx = 0; bg.weightx = 0.0;
        JLabel bhLbl = McTheme.createFieldLabel("Сервер Bore:");
        bhLbl.setPreferredSize(new Dimension(115, 26));
        customBoreRow.add(bhLbl, bg);

        bg.gridx = 1; bg.weightx = 0.6;
        boreHostField = McTheme.createTextField("bore.pub:7835", 14);
        customBoreRow.add(boreHostField, bg);

        bg.gridx = 2; bg.weightx = 0.0;
        customBoreRow.add(McTheme.createFieldLabel("Пароль:"), bg);

        bg.gridx = 3; bg.weightx = 0.4; bg.insets = new Insets(2, 0, 0, 0);
        boreSecretField = McTheme.createTextField("", 10);
        customBoreRow.add(boreSecretField, bg);
        customBoreRow.setVisible(false);

        g.gridx = 0; g.gridy = 2; g.gridwidth = 3; g.weightx = 1.0;
        cfgBox.add(customBoreRow, g);

        modeCombo.addActionListener(e -> {
            LanTunnelManager.Mode m = (LanTunnelManager.Mode) modeCombo.getSelectedItem();
            customBoreRow.setVisible(m == LanTunnelManager.Mode.CUSTOM_BORE);
            cfgBox.revalidate();
            cfgBox.repaint();
        });

        cg.gridy = 0;
        cg.insets = new Insets(0, 0, 8, 0);
        center.add(cfgBox, cg);

        // Address Output Box
        JPanel addrBox = new JPanel(new BorderLayout(8, 4));
        addrBox.setBackground(McTheme.SURFACE_RECESSED);
        addrBox.setBorder(new CompoundBorder(
                McTheme.createRecessedBorder(),
                new EmptyBorder(7, 10, 7, 10)
        ));

        JLabel addrTitle = McTheme.createFieldLabel("Адрес для друзей (вводить в «Сетевая игра -> Прямое подключение»):");
        addrTitle.setFont(McTheme.FONT_SMALL);
        addrTitle.setForeground(McTheme.TEXT_MUTED);
        addrBox.add(addrTitle, BorderLayout.NORTH);

        addressField = McTheme.createTextField("Нажмите «Открыть доступ», чтобы получить адрес...", 24);
        addressField.setEditable(false);
        addressField.setFont(new Font("Consolas", Font.BOLD, 13));
        addressField.setForeground(McTheme.TEXT_MUTED);
        addrBox.add(addressField, BorderLayout.CENTER);

        copyBtn = new McTheme.McButton("Скопировать");
        copyBtn.setPreferredSize(new Dimension(116, 30));
        copyBtn.setEnabled(false);
        copyBtn.addActionListener(e -> copyAddressToClipboard());
        addrBox.add(copyBtn, BorderLayout.EAST);

        cg.gridy = 1;
        cg.insets = new Insets(0, 0, 8, 0);
        center.add(addrBox, cg);

        // Compact Tunnel Log
        logArea = new JTextArea();
        logArea.setEditable(false);
        logArea.setLineWrap(true);
        logArea.setWrapStyleWord(true);
        logArea.setFont(new Font("Consolas", Font.PLAIN, 11));
        logArea.setBackground(McTheme.SURFACE_RECESSED);
        logArea.setForeground(McTheme.TEXT_MUTED);
        logArea.setBorder(new EmptyBorder(6, 8, 6, 8));
        logArea.setText("Готово. Бесплатный туннель Pinggy работает сразу без регистрации и пробивает серый IP (сессия 60 мин, перезапуск в 1 клик).\n");

        JScrollPane logScroll = new JScrollPane(logArea);
        logScroll.setBorder(McTheme.createRecessedBorder());
        logScroll.setPreferredSize(new Dimension(400, 88));
        McTheme.styleScrollPane(logScroll);

        cg.gridy = 2;
        cg.weighty = 1.0;
        cg.fill = GridBagConstraints.BOTH;
        cg.insets = new Insets(0, 0, 0, 0);
        center.add(logScroll, cg);

        add(center, BorderLayout.CENTER);

        // Bottom Action Bar
        JPanel footer = new JPanel(new BorderLayout(10, 0));
        footer.setOpaque(false);

        toggleBtn = new McTheme.McButton("Открыть доступ (LAN)", McTheme.ACCENT_GREEN, McTheme.ACCENT_GREEN_HOVER);
        toggleBtn.setPreferredSize(new Dimension(210, 36));
        toggleBtn.addActionListener(e -> onToggleClicked());
        footer.add(toggleBtn, BorderLayout.WEST);

        statusLabel = McTheme.createMutedLabel("Не запущено");
        statusLabel.setHorizontalAlignment(SwingConstants.RIGHT);
        footer.add(statusLabel, BorderLayout.CENTER);

        add(footer, BorderLayout.SOUTH);

        // Periodic UI timer: updates tunnel uptime and silently picks up active LAN port when idle
        uiTimer = new Timer(2000, e -> {
            if (tunnelManager.isRunning()) {
                long sec = tunnelManager.getUptimeSeconds();
                if (sec > 0 && !tunnelManager.getPublicAddress().isEmpty()) {
                    long min = sec / 60;
                    long rem = sec % 60;
                    String timeStr = String.format("%02d:%02d", min, rem);
                    LanTunnelManager.Mode m = (LanTunnelManager.Mode) modeCombo.getSelectedItem();
                    statusLabel.setText(m == LanTunnelManager.Mode.PINGGY_FREE
                            ? "Активен: " + timeStr + " / ~60 мин"
                            : "Активен: " + timeStr);
                }
            }
        });
        uiTimer.start();
    }

    public void onTabOpened() {
        if (!tunnelManager.isRunning()) {
            detectLanPortNow(false);
        }
    }

    public void setPortFromExternal(int port) {
        if (!tunnelManager.isRunning() && port > 0 && port <= 65535) {
            portField.setText(String.valueOf(port));
            appendLog("Установлен порт сервера: " + port + ". Нажмите «Открыть доступ (LAN)».");
        }
    }

    public void shutdown() {
        uiTimer.stop();
        tunnelManager.stop(null);
    }

    private void detectLanPortNow(boolean verbose) {
        detectPortBtn.setEnabled(false);
        new Thread(() -> {
            int found = LanTunnelManager.detectActiveMinecraftPort(new File(config.getGameDir()));
            SwingUtilities.invokeLater(() -> {
                detectPortBtn.setEnabled(!tunnelManager.isRunning());
                if (found > 0) {
                    portField.setText(String.valueOf(found));
                    appendLog("Обнаружен активный локальный порт Minecraft: " + found);
                    statusLabel.setText("Найден порт: " + found);
                } else if (verbose) {
                    appendLog("Активный LAN-мир не найден. Сначала нажмите «Открыть для сети» в игре или введите порт вручную.");
                    statusLabel.setText("LAN-порт не найден");
                }
            });
        }, "DetectLanPort").start();
    }

    private void onToggleClicked() {
        if (tunnelManager.isRunning()) {
            tunnelManager.stop(createListener());
            return;
        }

        int port;
        try {
            port = Integer.parseInt(portField.getText().trim());
        } catch (NumberFormatException ex) {
            JOptionPane.showMessageDialog(this, "Введите номер порта (например 54321 или 25565).",
                    "Неверный порт", JOptionPane.WARNING_MESSAGE);
            return;
        }

        LanTunnelManager.Mode mode = (LanTunnelManager.Mode) modeCombo.getSelectedItem();
        if (mode == null) mode = LanTunnelManager.Mode.PINGGY_FREE;

        if (!LanTunnelManager.isLocalPortOpen(port)) {
            appendLog("Подсказка: порт " + port + " сейчас еще не слушается. Не забудьте нажать «Открыть для сети» в Minecraft на этом порту.");
        }

        setControlsLocked(true);
        addressField.setText("Подключение...");
        addressField.setForeground(McTheme.GOLD_BADGE);
        copyBtn.setEnabled(false);

        tunnelManager.start(mode, port, boreHostField.getText(), boreSecretField.getText(), createListener());
    }

    private LanTunnelManager.TunnelListener createListener() {
        return new LanTunnelManager.TunnelListener() {
            @Override
            public void onStateChanged(boolean running, String statusText, String publicAddress) {
                SwingUtilities.invokeLater(() -> {
                    setControlsLocked(running);
                    statusLabel.setText(statusText != null ? statusText : "");
                    if (running && publicAddress != null && !publicAddress.isEmpty()) {
                        addressField.setText(publicAddress);
                        addressField.setForeground(McTheme.ACCENT_GREEN_BRIGHT);
                        copyBtn.setEnabled(true);
                    } else if (!running) {
                        addressField.setText("Нажмите «Открыть доступ», чтобы получить адрес...");
                        addressField.setForeground(McTheme.TEXT_MUTED);
                        copyBtn.setEnabled(false);
                    }
                });
            }

            @Override
            public void onLog(String line) {
                SwingUtilities.invokeLater(() -> appendLog(line));
            }

            @Override
            public void onError(String message) {
                SwingUtilities.invokeLater(() -> {
                    statusLabel.setText("Ошибка подключения");
                    JOptionPane.showMessageDialog(OnlineLanPanel.this,
                            "Не удалось открыть доступ по сети:\n" + message,
                            "Ошибка сети", JOptionPane.WARNING_MESSAGE);
                });
            }
        };
    }

    private void setControlsLocked(boolean running) {
        modeCombo.setEnabled(!running);
        portField.setEnabled(!running);
        detectPortBtn.setEnabled(!running);
        boreHostField.setEnabled(!running);
        boreSecretField.setEnabled(!running);
        if (running) {
            toggleBtn.setText("Закрыть доступ");
            toggleBtn.setColors(McTheme.DANGER_BTN, McTheme.DANGER_BTN_HOVER);
        } else {
            toggleBtn.setText("Открыть доступ (LAN)");
            toggleBtn.setColors(McTheme.ACCENT_GREEN, McTheme.ACCENT_GREEN_HOVER);
        }
    }

    private void copyAddressToClipboard() {
        String addr = tunnelManager.getPublicAddress();
        if (addr == null || addr.isEmpty()) return;
        Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new StringSelection(addr), null);
        copyBtn.setText("Скопировано!");
        Timer t = new Timer(1500, e -> copyBtn.setText("Скопировать"));
        t.setRepeats(false);
        t.start();
    }

    private void appendLog(String line) {
        logArea.append(line + "\n");
        logArea.setCaretPosition(logArea.getDocument().getLength());
    }
}
