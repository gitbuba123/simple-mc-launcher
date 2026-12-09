package launcher;

import javax.imageio.ImageIO;
import javax.swing.*;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.InputStream;

public class DirtBackgroundPanel extends JPanel {
    private BufferedImage dirtImage;
    private BufferedImage assembledLogo;
    private final Config config;

    public DirtBackgroundPanel(Config config) {
        this.config = config;
        setLayout(new BorderLayout(0, 0));
        loadAssets();
    }

    private void loadAssets() {
        try {
            InputStream dirtIn = getClass().getResourceAsStream("/resources/dirt.png");
            if (dirtIn != null) {
                dirtImage = ImageIO.read(dirtIn);
            }
        } catch (Exception e) {
            System.err.println("Could not load dirt.png: " + e.getMessage());
        }

        try {
            InputStream logoIn = getClass().getResourceAsStream("/resources/minecraft_assembled_logo.png");
            if (logoIn != null) {
                assembledLogo = ImageIO.read(logoIn);
            } else {
                InputStream mclogoIn = getClass().getResourceAsStream("/resources/mclogo.png");
                if (mclogoIn != null) {
                    BufferedImage raw = ImageIO.read(mclogoIn);
                    BufferedImage p1 = raw.getSubimage(0, 0, 155, 44);
                    BufferedImage p2 = raw.getSubimage(0, 45, 155, 44);
                    assembledLogo = new BufferedImage(310, 44, BufferedImage.TYPE_INT_ARGB);
                    Graphics2D g = assembledLogo.createGraphics();
                    g.drawImage(p1, 0, 0, null);
                    g.drawImage(p2, 155, 0, null);
                    g.dispose();
                }
            }
        } catch (Exception e) {
            System.err.println("Could not load logo: " + e.getMessage());
        }
    }

    public BufferedImage getAssembledLogo() {
        return assembledLogo;
    }

    public Config getConfig() {
        return config;
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        Graphics2D g2 = (Graphics2D) g.create();

        int width = getWidth();
        int height = getHeight();

        // Tile Dirt Background (16x16 scaled 2x to 32x32 with crisp pixel edges)
        if (dirtImage != null) {
            int tileSize = 32;
            g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
            for (int x = 0; x < width; x += tileSize) {
                for (int y = 0; y < height; y += tileSize) {
                    g2.drawImage(dirtImage, x, y, tileSize, tileSize, null);
                }
            }
            // Classic darkening overlay so foreground panels read cleanly
            g2.setColor(new Color(0, 0, 0, 150));
            g2.fillRect(0, 0, width, height);
        } else {
            g2.setColor(new Color(35, 23, 16));
            g2.fillRect(0, 0, width, height);
        }

        g2.dispose();
    }
}
