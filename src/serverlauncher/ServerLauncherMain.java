package serverlauncher;

import launcher.Config;

import javax.swing.*;

public class ServerLauncherMain {

    public static void main(String[] args) {
        try {
            UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
        } catch (Exception ignored) {}

        SwingUtilities.invokeLater(() -> {
            Config cfg = new Config();
            cfg.load();
            ServerLauncherWindow window = new ServerLauncherWindow();
            window.setVisible(true);
        });
    }
}
