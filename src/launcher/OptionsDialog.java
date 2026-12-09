package launcher;

import javax.swing.*;
import java.awt.*;
import java.io.File;

public class OptionsDialog extends JDialog {
    private final Config config;
    private final Runnable onSavedCallback;

    private JTextField gameDirField;
    private JTextField javaPathField;
    private JSpinner ramSpinner;
    private JCheckBox showOldVersionsCheck;
    private JCheckBox showAprilFoolsCheck;
    private JCheckBox showLogoCheck;

    public OptionsDialog(Frame owner, Config config, Runnable onSavedCallback) {
        super(owner, "Настройки лаунчера", true);
        this.config = config;
        this.onSavedCallback = onSavedCallback;

        setSize(490, 310);
        setLocationRelativeTo(owner);
        setResizable(false);
        initUI();
    }

    private void initUI() {
        JPanel main = new JPanel(new GridBagLayout());
        main.setBorder(BorderFactory.createEmptyBorder(14, 14, 14, 14));
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(5, 5, 5, 5);
        gbc.fill = GridBagConstraints.HORIZONTAL;

        gbc.gridx = 0; gbc.gridy = 0; gbc.weightx = 0.0;
        main.add(new JLabel("Папка игры:"), gbc);

        gameDirField = new JTextField(config.getGameDir(), 22);
        gbc.gridx = 1; gbc.weightx = 1.0;
        main.add(gameDirField, gbc);

        JButton browseDirBtn = new JButton("Обзор...");
        browseDirBtn.addActionListener(e -> {
            JFileChooser fc = new JFileChooser(new File(gameDirField.getText()));
            fc.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
            if (fc.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
                gameDirField.setText(fc.getSelectedFile().getAbsolutePath());
            }
        });
        gbc.gridx = 2; gbc.weightx = 0.0;
        main.add(browseDirBtn, gbc);

        gbc.gridx = 0; gbc.gridy = 1; gbc.weightx = 0.0;
        main.add(new JLabel("Путь к Java:"), gbc);

        javaPathField = new JTextField(config.getJavaPath(), 22);
        gbc.gridx = 1; gbc.weightx = 1.0;
        main.add(javaPathField, gbc);

        JButton browseJavaBtn = new JButton("Обзор...");
        browseJavaBtn.addActionListener(e -> {
            JFileChooser fc = new JFileChooser();
            fc.setFileSelectionMode(JFileChooser.FILES_ONLY);
            if (fc.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
                javaPathField.setText(fc.getSelectedFile().getAbsolutePath());
            }
        });
        gbc.gridx = 2; gbc.weightx = 0.0;
        main.add(browseJavaBtn, gbc);

        gbc.gridx = 0; gbc.gridy = 2; gbc.weightx = 0.0;
        main.add(new JLabel("Память (МБ):"), gbc);

        int initialRam = config.getRamMb() > 0 ? Math.max(512, Math.min(16384, config.getRamMb())) : 2048;
        ramSpinner = new JSpinner(new SpinnerNumberModel(initialRam, 512, 16384, 256));
        gbc.gridx = 1; gbc.gridwidth = 2; gbc.weightx = 1.0;
        main.add(ramSpinner, gbc);

        showOldVersionsCheck = new JCheckBox("Показывать старые версии (Beta, Alpha, Indev, Infdev, Classic)", config.isShowOldVersions());
        gbc.gridx = 0; gbc.gridy = 3; gbc.gridwidth = 3;
        main.add(showOldVersionsCheck, gbc);

        showAprilFoolsCheck = new JCheckBox("Показывать первоапрельские версии (2.0, 15w14a)", config.isShowAprilFools());
        gbc.gridx = 0; gbc.gridy = 4; gbc.gridwidth = 3;
        main.add(showAprilFoolsCheck, gbc);

        showLogoCheck = new JCheckBox("Показывать каменный логотип MINECRAFT", config.isShowLogo());
        gbc.gridx = 0; gbc.gridy = 5; gbc.gridwidth = 3;
        main.add(showLogoCheck, gbc);

        JPanel btnPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        JButton saveBtn = new JButton("Сохранить");
        saveBtn.addActionListener(e -> {
            config.setGameDir(gameDirField.getText().trim());
            config.setJavaPath(javaPathField.getText().trim());
            config.setRamMb((Integer) ramSpinner.getValue());
            config.setShowOldVersions(showOldVersionsCheck.isSelected());
            config.setShowAprilFools(showAprilFoolsCheck.isSelected());
            config.setShowLogo(showLogoCheck.isSelected());
            config.save();
            if (onSavedCallback != null) onSavedCallback.run();
            dispose();
        });
        JButton cancelBtn = new JButton("Отмена");
        cancelBtn.addActionListener(e -> dispose());

        btnPanel.add(saveBtn);
        btnPanel.add(cancelBtn);

        gbc.gridx = 0; gbc.gridy = 6; gbc.gridwidth = 3;
        main.add(btnPanel, gbc);

        setContentPane(main);
    }
}
