package launcher;

import javax.swing.*;

public class Main {
    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            try {
                // Use system or classic look and feel
                UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
            } catch (Exception ignored) {}

            Config config = new Config();
            config.load();

            LauncherWindow window = new LauncherWindow(config);
            window.setVisible(true);
        });
    }
}
