package launcher;

import javax.imageio.ImageIO;
import javax.swing.*;
import javax.swing.border.*;
import javax.swing.plaf.basic.BasicComboBoxUI;
import javax.swing.plaf.basic.BasicComboPopup;
import javax.swing.plaf.basic.BasicScrollBarUI;
import javax.swing.plaf.basic.ComboPopup;
import java.awt.*;
import java.awt.event.*;
import java.awt.image.BufferedImage;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

public class McTheme {

    public static final Color PANEL_BG = new Color(36, 36, 36, 238);
    public static final Color PANEL_SOLID = new Color(38, 38, 38);
    public static final Color SURFACE_DARK = new Color(26, 26, 26);
    public static final Color SURFACE_RECESSED = new Color(22, 22, 22);
    public static final Color BORDER_OUTER = new Color(14, 14, 14);
    public static final Color BORDER_LIGHT = new Color(78, 78, 78);
    public static final Color BORDER_SUBTLE = new Color(56, 56, 56);

    public static final Color TEXT_PRIMARY = new Color(242, 242, 242);
    public static final Color TEXT_MUTED = new Color(172, 172, 172);
    public static final Color TEXT_DISABLED = new Color(112, 112, 112);

    public static final Color ACCENT_GREEN = new Color(60, 133, 39);
    public static final Color ACCENT_GREEN_HOVER = new Color(76, 158, 51);
    public static final Color ACCENT_GREEN_BRIGHT = new Color(92, 196, 62);

    public static final Color STONE_BTN = new Color(92, 92, 92);
    public static final Color STONE_BTN_HOVER = new Color(112, 112, 112);
    public static final Color DANGER_BTN = new Color(145, 46, 46);
    public static final Color DANGER_BTN_HOVER = new Color(172, 58, 58);

    public static final Color GOLD_BADGE = new Color(240, 195, 65);
    public static final Color BLUE_BADGE = new Color(102, 184, 245);

    public static final Font FONT_REGULAR = new Font("Segoe UI", Font.PLAIN, 13);
    public static final Font FONT_BOLD = new Font("Segoe UI", Font.BOLD, 13);
    public static final Font FONT_SMALL = new Font("Segoe UI", Font.PLAIN, 11);
    public static final Font FONT_SECTION = new Font("Segoe UI", Font.BOLD, 12);
    public static final Font FONT_PLAY = new Font("Segoe UI", Font.BOLD, 15);

    public static void applyAppIcon(Window window) {
        try (InputStream in = McTheme.class.getResourceAsStream("/resources/icon.png")) {
            if (in == null) return;
            BufferedImage base = ImageIO.read(in);
            if (base == null) return;
            int[] sizes = {16, 24, 32, 48, 64, 128, 256};
            List<Image> icons = new ArrayList<>();
            for (int s : sizes) {
                if (s == base.getWidth() && s == base.getHeight()) {
                    icons.add(base);
                } else {
                    BufferedImage scaled = new BufferedImage(s, s, BufferedImage.TYPE_INT_ARGB);
                    Graphics2D g2 = scaled.createGraphics();
                    g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
                    g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                    g2.drawImage(base, 0, 0, s, s, null);
                    g2.dispose();
                    icons.add(scaled);
                }
            }
            window.setIconImages(icons);
        } catch (Exception ignored) {}
    }

    public static Border createStonePanelBorder() {
        return new CompoundBorder(
                new LineBorder(BORDER_OUTER, 2),
                new BevelBorder(BevelBorder.RAISED, BORDER_LIGHT, BORDER_SUBTLE, BORDER_OUTER, BORDER_OUTER)
        );
    }

    public static Border createRecessedBorder() {
        return new CompoundBorder(
                new LineBorder(BORDER_OUTER, 1),
                new LineBorder(BORDER_SUBTLE, 1)
        );
    }

    public static JLabel createFieldLabel(String text) {
        JLabel l = new JLabel(text);
        l.setFont(FONT_BOLD);
        l.setForeground(TEXT_PRIMARY);
        return l;
    }

    public static JLabel createMutedLabel(String text) {
        JLabel l = new JLabel(text);
        l.setFont(FONT_SMALL);
        l.setForeground(TEXT_MUTED);
        return l;
    }

    public static JTextField createTextField(String text, int cols) {
        JTextField tf = new JTextField(text, cols);
        tf.setFont(FONT_REGULAR);
        tf.setBackground(SURFACE_RECESSED);
        tf.setForeground(TEXT_PRIMARY);
        tf.setCaretColor(TEXT_PRIMARY);
        tf.setSelectionColor(ACCENT_GREEN);
        tf.setSelectedTextColor(Color.WHITE);
        tf.setBorder(new CompoundBorder(
                new LineBorder(BORDER_LIGHT, 1),
                new EmptyBorder(5, 8, 5, 8)
        ));
        return tf;
    }

    public static JCheckBox createCheckBox(String text, boolean selected) {
        JCheckBox cb = new JCheckBox(text, selected);
        cb.setOpaque(false);
        cb.setFont(FONT_REGULAR);
        cb.setForeground(TEXT_PRIMARY);
        cb.setFocusPainted(false);
        cb.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        return cb;
    }

    public static void styleScrollPane(JScrollPane sp) {
        if (sp.getVerticalScrollBar() != null) {
            styleScrollBar(sp.getVerticalScrollBar());
        }
        if (sp.getHorizontalScrollBar() != null) {
            styleScrollBar(sp.getHorizontalScrollBar());
        }
    }

    public static void styleScrollBar(JScrollBar sb) {
        sb.setPreferredSize(new Dimension(10, 10));
        sb.setUI(new BasicScrollBarUI() {
            @Override
            protected void configureScrollBarColors() {
                this.trackColor = SURFACE_DARK;
                this.thumbColor = new Color(82, 82, 82);
            }

            @Override
            protected JButton createDecreaseButton(int orientation) {
                return createZeroButton();
            }

            @Override
            protected JButton createIncreaseButton(int orientation) {
                return createZeroButton();
            }

            private JButton createZeroButton() {
                JButton b = new JButton();
                b.setPreferredSize(new Dimension(0, 0));
                b.setMinimumSize(new Dimension(0, 0));
                b.setMaximumSize(new Dimension(0, 0));
                return b;
            }

            @Override
            protected void paintThumb(Graphics g, JComponent c, Rectangle thumbBounds) {
                if (thumbBounds.isEmpty() || !scrollbar.isEnabled()) return;
                g.setColor(isThumbRollover() ? new Color(108, 108, 108) : new Color(78, 78, 78));
                g.fillRect(thumbBounds.x + 1, thumbBounds.y + 1, thumbBounds.width - 2, thumbBounds.height - 2);
            }

            @Override
            protected void paintTrack(Graphics g, JComponent c, Rectangle trackBounds) {
                g.setColor(SURFACE_DARK);
                g.fillRect(trackBounds.x, trackBounds.y, trackBounds.width, trackBounds.height);
            }
        });
    }

    public static void styleComboBox(JComboBox<?> combo) {
        combo.setFont(FONT_REGULAR);
        combo.setBackground(SURFACE_RECESSED);
        combo.setForeground(TEXT_PRIMARY);
        combo.setFocusable(false);
        combo.setBorder(new LineBorder(BORDER_LIGHT, 1));
        combo.setUI(new BasicComboBoxUI() {
            @Override
            protected JButton createArrowButton() {
                JButton btn = new JButton() {
                    @Override
                    protected void paintComponent(Graphics g) {
                        Graphics2D g2 = (Graphics2D) g.create();
                        int w = getWidth();
                        int h = getHeight();
                        g2.setColor(getModel().isRollover() ? new Color(68, 68, 68) : new Color(50, 50, 50));
                        g2.fillRect(0, 0, w, h);
                        g2.setColor(BORDER_SUBTLE);
                        g2.drawLine(0, 0, 0, h);
                        int cx = w / 2;
                        int cy = h / 2;
                        int[] xs = {cx - 4, cx + 4, cx};
                        int[] ys = {cy - 2, cy - 2, cy + 3};
                        g2.setColor(isEnabled() ? TEXT_PRIMARY : TEXT_DISABLED);
                        g2.fillPolygon(xs, ys, 3);
                        g2.dispose();
                    }
                };
                btn.setBorder(BorderFactory.createEmptyBorder());
                btn.setContentAreaFilled(false);
                btn.setFocusPainted(false);
                btn.setPreferredSize(new Dimension(26, 26));
                return btn;
            }

            @Override
            public void paintCurrentValueBackground(Graphics g, Rectangle bounds, boolean hasFocus) {
                g.setColor(SURFACE_RECESSED);
                g.fillRect(bounds.x, bounds.y, bounds.width, bounds.height);
            }

            @Override
            protected ComboPopup createPopup() {
                BasicComboPopup popup = new BasicComboPopup(comboBox) {
                    @Override
                    protected JScrollPane createScroller() {
                        JScrollPane sp = super.createScroller();
                        sp.setBorder(new LineBorder(BORDER_LIGHT, 1));
                        sp.getViewport().setBackground(SURFACE_RECESSED);
                        return sp;
                    }
                };
                popup.setBorder(new LineBorder(BORDER_OUTER, 1));
                return popup;
            }
        });
        combo.setRenderer(new DefaultListCellRenderer() {
            @Override
            public Component getListCellRendererComponent(JList<?> list, Object value, int index,
                                                          boolean isSelected, boolean cellHasFocus) {
                JLabel lbl = (JLabel) super.getListCellRendererComponent(list, value, index, isSelected, cellHasFocus);
                lbl.setBorder(new EmptyBorder(4, 8, 4, 8));
                lbl.setFont(FONT_REGULAR);
                lbl.setOpaque(true);
                lbl.setBackground(isSelected ? ACCENT_GREEN : SURFACE_RECESSED);
                lbl.setForeground(isSelected ? Color.WHITE : TEXT_PRIMARY);
                return lbl;
            }
        });
    }

    public static class McButton extends JButton {
        private Color baseColor;
        private Color hoverColor;
        private boolean hovered = false;

        public McButton(String text) {
            this(text, STONE_BTN, STONE_BTN_HOVER);
        }

        public McButton(String text, Color baseColor, Color hoverColor) {
            super(text);
            this.baseColor = baseColor;
            this.hoverColor = hoverColor;
            setFont(FONT_BOLD);
            setForeground(Color.WHITE);
            setFocusPainted(false);
            setBorderPainted(false);
            setContentAreaFilled(false);
            setOpaque(false);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            setMargin(new Insets(6, 14, 6, 14));

            addMouseListener(new MouseAdapter() {
                @Override
                public void mouseEntered(MouseEvent e) {
                    hovered = true;
                    repaint();
                }

                @Override
                public void mouseExited(MouseEvent e) {
                    hovered = false;
                    repaint();
                }
            });
        }

        public void setColors(Color base, Color hover) {
            this.baseColor = base;
            this.hoverColor = hover;
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

            int w = getWidth();
            int h = getHeight();
            boolean enabled = isEnabled();
            boolean pressed = getModel().isPressed() && enabled;

            Color fill;
            if (!enabled) {
                fill = new Color(56, 56, 56);
            } else if (pressed) {
                fill = baseColor.darker();
            } else if (hovered) {
                fill = hoverColor;
            } else {
                fill = baseColor;
            }

            // Outer dark outline
            g2.setColor(BORDER_OUTER);
            g2.fillRect(0, 0, w, h);

            // Inner fill
            g2.setColor(fill);
            g2.fillRect(1, 1, w - 2, h - 2);

            // Pixel-crisp Minecraft 3D bevel
            Color topHighlight = enabled ? brighten(fill, 42) : new Color(72, 72, 72);
            Color bottomShadow = enabled ? darken(fill, 44) : new Color(42, 42, 42);

            if (!pressed) {
                g2.setColor(topHighlight);
                g2.fillRect(1, 1, w - 2, 2);
                g2.fillRect(1, 1, 2, h - 2);

                g2.setColor(bottomShadow);
                g2.fillRect(1, h - 3, w - 2, 2);
                g2.fillRect(w - 3, 1, 2, h - 2);
            } else {
                g2.setColor(bottomShadow);
                g2.fillRect(1, 1, w - 2, 2);
                g2.fillRect(1, 1, 2, h - 2);
            }

            // Text with 1px classic Minecraft drop shadow
            FontMetrics fm = g2.getFontMetrics(getFont());
            String text = getText();
            if (text != null) {
                int tx = (w - fm.stringWidth(text)) / 2;
                int ty = (h - fm.getHeight()) / 2 + fm.getAscent() + (pressed ? 1 : 0);

                g2.setFont(getFont());
                g2.setColor(new Color(0, 0, 0, enabled ? 180 : 100));
                g2.drawString(text, tx + 1, ty + 1);

                g2.setColor(enabled ? getForeground() : TEXT_DISABLED);
                g2.drawString(text, tx, ty);
            }

            g2.dispose();
        }
    }

    public static class McTabButton extends JButton {
        private boolean active = false;
        private boolean hovered = false;

        public McTabButton(String text) {
            super(text);
            setFont(FONT_BOLD);
            setForeground(TEXT_MUTED);
            setFocusPainted(false);
            setBorderPainted(false);
            setContentAreaFilled(false);
            setOpaque(false);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            setPreferredSize(new Dimension(140, 36));

            addMouseListener(new MouseAdapter() {
                @Override
                public void mouseEntered(MouseEvent e) {
                    hovered = true;
                    repaint();
                }

                @Override
                public void mouseExited(MouseEvent e) {
                    hovered = false;
                    repaint();
                }
            });
        }

        public void setActive(boolean active) {
            this.active = active;
            setForeground(active ? Color.WHITE : TEXT_MUTED);
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

            int w = getWidth();
            int h = getHeight();

            if (active) {
                g2.setColor(PANEL_SOLID);
                g2.fillRect(0, 0, w, h);
                g2.setColor(ACCENT_GREEN_BRIGHT);
                g2.fillRect(0, h - 3, w, 3);
                g2.setColor(BORDER_LIGHT);
                g2.drawLine(0, 0, w - 1, 0);
            } else {
                g2.setColor(hovered ? new Color(46, 46, 46) : SURFACE_DARK);
                g2.fillRect(0, 0, w, h);
                g2.setColor(BORDER_OUTER);
                g2.drawLine(0, h - 1, w - 1, h - 1);
            }

            g2.setColor(BORDER_OUTER);
            g2.drawLine(w - 1, 0, w - 1, h - 1);

            FontMetrics fm = g2.getFontMetrics(getFont());
            String text = getText();
            if (text != null) {
                int tx = (w - fm.stringWidth(text)) / 2;
                int ty = (h - fm.getHeight()) / 2 + fm.getAscent() - 1;
                g2.setFont(getFont());
                g2.setColor(new Color(0, 0, 0, 160));
                g2.drawString(text, tx + 1, ty + 1);
                g2.setColor(active ? Color.WHITE : (hovered ? TEXT_PRIMARY : TEXT_MUTED));
                g2.drawString(text, tx, ty);
            }

            g2.dispose();
        }
    }

    public static class McProgressBar extends JComponent {
        private int value = 0;
        private String text = "Готов к запуску";

        public McProgressBar() {
            setPreferredSize(new Dimension(200, 26));
            setFont(FONT_BOLD);
        }

        public void setProgress(int percent, String statusText) {
            this.value = Math.max(0, Math.min(100, percent));
            if (statusText != null) {
                this.text = statusText;
            }
            repaint();
        }

        public void setStatusText(String statusText) {
            this.text = statusText != null ? statusText : "";
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

            int w = getWidth();
            int h = getHeight();

            // Dark recessed bar
            g2.setColor(BORDER_OUTER);
            g2.fillRect(0, 0, w, h);
            g2.setColor(SURFACE_RECESSED);
            g2.fillRect(1, 1, w - 2, h - 2);
            g2.setColor(BORDER_SUBTLE);
            g2.drawRect(1, 1, w - 3, h - 3);

            // Fill bar
            if (value > 0) {
                int fillW = (int) ((w - 4) * (value / 100.0));
                if (fillW > 0) {
                    g2.setColor(ACCENT_GREEN);
                    g2.fillRect(2, 2, fillW, h - 4);
                    g2.setColor(ACCENT_GREEN_BRIGHT);
                    g2.fillRect(2, 2, fillW, 3);
                }
            }

            // Centered status text with drop shadow
            if (text != null && !text.isEmpty()) {
                g2.setFont(getFont());
                FontMetrics fm = g2.getFontMetrics();
                String drawText = text;
                int maxW = w - 16;
                if (fm.stringWidth(drawText) > maxW && drawText.length() > 12) {
                    while (drawText.length() > 8 && fm.stringWidth(drawText + "...") > maxW) {
                        drawText = drawText.substring(0, drawText.length() - 1);
                    }
                    drawText += "...";
                }
                int tx = (w - fm.stringWidth(drawText)) / 2;
                int ty = (h - fm.getHeight()) / 2 + fm.getAscent();
                g2.setColor(new Color(0, 0, 0, 200));
                g2.drawString(drawText, tx + 1, ty + 1);
                g2.setColor(Color.WHITE);
                g2.drawString(drawText, tx, ty);
            }

            g2.dispose();
        }
    }

    private static Color brighten(Color c, int delta) {
        return new Color(
                Math.min(255, c.getRed() + delta),
                Math.min(255, c.getGreen() + delta),
                Math.min(255, c.getBlue() + delta)
        );
    }

    private static Color darken(Color c, int delta) {
        return new Color(
                Math.max(0, c.getRed() - delta),
                Math.max(0, c.getGreen() - delta),
                Math.max(0, c.getBlue() - delta)
        );
    }
}
