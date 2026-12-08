package morsel.view;

import javax.swing.*;
import java.awt.*;
import java.awt.geom.Arc2D;

/**
 * Crisp 16x16 vector icons matching the Stitch Material-style iconography without external icon fonts.
 */
public final class UiIcons {

    public enum Kind {
        DASHBOARD,
        PROFILE,
        LOGOUT,
        MOON,
        SUN,
        REFRESH,
        SEARCH
    }

    private UiIcons() {
    }

    public static Icon of(Kind kind) {
        return of(kind, 15);
    }

    public static Icon of(Kind kind, int size) {
        return new VectorIcon(kind, size);
    }

    private static final class VectorIcon implements Icon {
        private final Kind kind;
        private final int size;

        VectorIcon(Kind kind, int size) {
            this.kind = kind;
            this.size = size;
        }

        @Override
        public void paintIcon(Component c, Graphics g, int x, int y) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setColor(c != null ? c.getForeground() : Color.DARK_GRAY);
            g2.setStroke(new BasicStroke(1.5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g2.translate(x, y);

            switch (kind) {
                case DASHBOARD -> {
                    int h = (size - 4) / 2;
                    g2.drawRoundRect(1, 1, h, h, 2, 2);
                    g2.drawRoundRect(h + 4, 1, h, h - 2, 2, 2);
                    g2.drawRoundRect(1, h + 4, h, h - 2, 2, 2);
                    g2.drawRoundRect(h + 4, h + 2, h, h, 2, 2);
                }
                case PROFILE -> {
                    int cx = size / 2;
                    g2.drawOval(cx - 3, 2, 6, 6);
                    g2.draw(new Arc2D.Float(3, 9, size - 6, 7, 0, 180, Arc2D.OPEN));
                }
                case LOGOUT -> {
                    g2.drawLine(2, 2, 7, 2);
                    g2.drawLine(2, 2, 2, size - 2);
                    g2.drawLine(2, size - 2, 7, size - 2);
                    int mid = size / 2;
                    g2.drawLine(6, mid, size - 2, mid);
                    g2.drawLine(size - 5, mid - 3, size - 2, mid);
                    g2.drawLine(size - 5, mid + 3, size - 2, mid);
                }
                case MOON -> {
                    g2.draw(new Arc2D.Float(3, 2, size - 5, size - 4, 55, 235, Arc2D.OPEN));
                    g2.draw(new Arc2D.Float(6, 3, size - 7, size - 7, 90, 165, Arc2D.OPEN));
                }
                case SUN -> {
                    int r = 4;
                    int cx = size / 2;
                    int cy = size / 2;
                    g2.drawOval(cx - r / 2, cy - r / 2, r, r);
                    for (int i = 0; i < 8; i++) {
                        double a = i * Math.PI / 4.0;
                        int x1 = cx + (int) Math.round(Math.cos(a) * 4.5);
                        int y1 = cy + (int) Math.round(Math.sin(a) * 4.5);
                        int x2 = cx + (int) Math.round(Math.cos(a) * 6.5);
                        int y2 = cy + (int) Math.round(Math.sin(a) * 6.5);
                        g2.drawLine(x1, y1, x2, y2);
                    }
                }
                case REFRESH -> {
                    g2.draw(new Arc2D.Float(2, 2, size - 4, size - 4, 35, 275, Arc2D.OPEN));
                    g2.drawLine(size - 4, 2, size - 2, 6);
                    g2.drawLine(size - 6, 6, size - 2, 6);
                }
                case SEARCH -> {
                    g2.drawOval(2, 2, size - 7, size - 7);
                    g2.drawLine(size - 6, size - 6, size - 2, size - 2);
                }
            }
            g2.dispose();
        }

        @Override
        public int getIconWidth() {
            return size;
        }

        @Override
        public int getIconHeight() {
            return size;
        }
    }
}
