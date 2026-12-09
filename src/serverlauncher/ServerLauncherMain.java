package serverlauncher;

import javax.imageio.ImageIO;
import javax.swing.*;
import java.awt.image.BufferedImage;

public class ServerLauncherMain {

    public static void main(String[] args) {
        try {
            UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
        } catch (Exception ignored) {}

        SwingUtilities.invokeLater(() -> {
            ServerLauncherWindow window = new ServerLauncherWindow();

            // Set window icon
            try {
                BufferedImage terrain = ImageIO.read(ServerLauncherMain.class.getResourceAsStream("/resources/terrain.png"));
                if (terrain != null) {
                    BufferedImage grassIcon = terrain.getSubimage(0, 0, 16, 16);
                    window.setIconImage(grassIcon);
                }
            } catch (Exception ignored) {}

            window.setVisible(true);
        });
    }
}
