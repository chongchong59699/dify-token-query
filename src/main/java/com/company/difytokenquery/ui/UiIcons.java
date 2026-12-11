package com.company.difytokenquery.ui;

import javax.swing.Icon;
import javax.swing.UIManager;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Component;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.geom.RoundRectangle2D;

/** Crisp anti-aliased Java2D vector icons that automatically adapt to light/dark themes and HiDPI scaling. */
public final class UiIcons {
    public enum Kind {
        LOGO,
        SEARCH,
        SWAP,
        DATABASE,
        SETTINGS,
        SUN,
        MOON,
        REFRESH,
        PLUG,
        PLUS,
        CLOSE,
        CHEVRON_DOWN
    }

    private UiIcons() {
    }

    public static Icon of(Kind kind, int size) {
        return new VectorIcon(kind, size, null);
    }

    public static Icon of(Kind kind, int size, Color fixedColor) {
        return new VectorIcon(kind, size, fixedColor);
    }

    public static Icon statusDot(final Color color, final int size) {
        return new Icon() {
            @Override
            public void paintIcon(Component c, Graphics g, int x, int y) {
                Graphics2D g2 = (Graphics2D) g.create();
                try {
                    g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                    g2.setColor(color);
                    int pad = 2;
                    g2.fill(new Ellipse2D.Double(x + pad, y + pad, size - pad * 2, size - pad * 2));
                } finally {
                    g2.dispose();
                }
            }

            @Override public int getIconWidth() { return size; }
            @Override public int getIconHeight() { return size; }
        };
    }

    private static class VectorIcon implements Icon {
        private final Kind kind;
        private final int size;
        private final Color fixedColor;

        VectorIcon(Kind kind, int size, Color fixedColor) {
            this.kind = kind;
            this.size = size;
            this.fixedColor = fixedColor;
        }

        @Override
        public void paintIcon(Component c, Graphics g, int x, int y) {
            Graphics2D g2 = (Graphics2D) g.create();
            try {
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
                g2.translate(x, y);

                Color fg = fixedColor;
                if (fg == null) {
                    fg = (c != null && c.getForeground() != null)
                            ? c.getForeground()
                            : UIManager.getColor("Label.foreground");
                    if (fg == null) {
                        fg = new Color(60, 70, 85);
                    }
                }
                g2.setColor(fg);
                float strokeW = Math.max(1.4f, size / 11.5f);
                g2.setStroke(new BasicStroke(strokeW, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));

                double s = size;
                switch (kind) {
                    case LOGO:
                        paintLogo(g2, s);
                        break;
                    case SEARCH:
                        double r = s * 0.52;
                        g2.draw(new Ellipse2D.Double(s * 0.14, s * 0.14, r, r));
                        g2.draw(new Line2D.Double(s * 0.58, s * 0.58, s * 0.86, s * 0.86));
                        break;
                    case SWAP:
                        // Top arrow ->
                        g2.draw(new Line2D.Double(s * 0.16, s * 0.34, s * 0.82, s * 0.34));
                        g2.draw(new Line2D.Double(s * 0.64, s * 0.18, s * 0.82, s * 0.34));
                        g2.draw(new Line2D.Double(s * 0.64, s * 0.50, s * 0.82, s * 0.34));
                        // Bottom arrow <-
                        g2.draw(new Line2D.Double(s * 0.84, s * 0.68, s * 0.18, s * 0.68));
                        g2.draw(new Line2D.Double(s * 0.36, s * 0.52, s * 0.18, s * 0.68));
                        g2.draw(new Line2D.Double(s * 0.36, s * 0.84, s * 0.18, s * 0.68));
                        break;
                    case DATABASE:
                        double rx = s * 0.18;
                        double rw = s * 0.64;
                        double eh = s * 0.22;
                        g2.draw(new Ellipse2D.Double(rx, s * 0.14, rw, eh));
                        g2.draw(new Line2D.Double(rx, s * 0.25, rx, s * 0.76));
                        g2.draw(new Line2D.Double(rx + rw, s * 0.25, rx + rw, s * 0.76));
                        Path2D mid = new Path2D.Double();
                        mid.moveTo(rx, s * 0.50);
                        mid.curveTo(rx, s * 0.64, rx + rw, s * 0.64, rx + rw, s * 0.50);
                        g2.draw(mid);
                        Path2D bot = new Path2D.Double();
                        bot.moveTo(rx, s * 0.76);
                        bot.curveTo(rx, s * 0.90, rx + rw, s * 0.90, rx + rw, s * 0.76);
                        g2.draw(bot);
                        break;
                    case SETTINGS:
                        g2.draw(new Ellipse2D.Double(s * 0.34, s * 0.34, s * 0.32, s * 0.32));
                        double cx = s * 0.5, cy = s * 0.5;
                        for (int i = 0; i < 8; i++) {
                            double a = i * Math.PI / 4.0;
                            g2.draw(new Line2D.Double(
                                    cx + Math.cos(a) * s * 0.26,
                                    cy + Math.sin(a) * s * 0.26,
                                    cx + Math.cos(a) * s * 0.40,
                                    cy + Math.sin(a) * s * 0.40
                            ));
                        }
                        break;
                    case SUN:
                        g2.draw(new Ellipse2D.Double(s * 0.30, s * 0.30, s * 0.40, s * 0.40));
                        double sx = s * 0.5, sy = s * 0.5;
                        for (int i = 0; i < 8; i++) {
                            double a = i * Math.PI / 4.0;
                            g2.draw(new Line2D.Double(
                                    sx + Math.cos(a) * s * 0.30,
                                    sy + Math.sin(a) * s * 0.30,
                                    sx + Math.cos(a) * s * 0.42,
                                    sy + Math.sin(a) * s * 0.42
                            ));
                        }
                        break;
                    case MOON:
                        Path2D moon = new Path2D.Double();
                        moon.moveTo(s * 0.68, s * 0.18);
                        moon.curveTo(s * 0.26, s * 0.20, s * 0.18, s * 0.64, s * 0.56, s * 0.82);
                        moon.curveTo(s * 0.70, s * 0.88, s * 0.82, s * 0.78, s * 0.84, s * 0.66);
                        moon.curveTo(s * 0.56, s * 0.68, s * 0.46, s * 0.40, s * 0.68, s * 0.18);
                        moon.closePath();
                        g2.draw(moon);
                        break;
                    case REFRESH:
                        g2.drawArc((int) (s * 0.18), (int) (s * 0.18), (int) (s * 0.64), (int) (s * 0.64), 35, 290);
                        g2.draw(new Line2D.Double(s * 0.66, s * 0.16, s * 0.82, s * 0.26));
                        g2.draw(new Line2D.Double(s * 0.82, s * 0.12, s * 0.82, s * 0.26));
                        break;
                    case PLUG:
                        g2.draw(new Line2D.Double(s * 0.36, s * 0.16, s * 0.36, s * 0.38));
                        g2.draw(new Line2D.Double(s * 0.64, s * 0.16, s * 0.64, s * 0.38));
                        g2.draw(new RoundRectangle2D.Double(s * 0.26, s * 0.38, s * 0.48, s * 0.26, s * 0.14, s * 0.14));
                        g2.draw(new Line2D.Double(s * 0.50, s * 0.64, s * 0.50, s * 0.86));
                        break;
                    case PLUS:
                        g2.draw(new Line2D.Double(s * 0.50, s * 0.20, s * 0.50, s * 0.80));
                        g2.draw(new Line2D.Double(s * 0.20, s * 0.50, s * 0.80, s * 0.50));
                        break;
                    case CLOSE:
                        g2.draw(new Line2D.Double(s * 0.26, s * 0.26, s * 0.74, s * 0.74));
                        g2.draw(new Line2D.Double(s * 0.74, s * 0.26, s * 0.26, s * 0.74));
                        break;
                    case CHEVRON_DOWN:
                        g2.draw(new Line2D.Double(s * 0.22, s * 0.36, s * 0.50, s * 0.66));
                        g2.draw(new Line2D.Double(s * 0.50, s * 0.66, s * 0.78, s * 0.36));
                        break;
                    default:
                        break;
                }
            } finally {
                g2.dispose();
            }
        }

        private void paintLogo(Graphics2D g2, double s) {
            g2.setColor(new Color(37, 99, 235));
            g2.fill(new RoundRectangle2D.Double(s * 0.06, s * 0.06, s * 0.88, s * 0.88, s * 0.28, s * 0.28));
            g2.setColor(Color.WHITE);
            g2.setStroke(new BasicStroke(Math.max(1.8f, (float) (s / 9.5)), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            Path2D d = new Path2D.Double();
            d.moveTo(s * 0.33, s * 0.28);
            d.lineTo(s * 0.33, s * 0.72);
            d.lineTo(s * 0.52, s * 0.72);
            d.curveTo(s * 0.74, s * 0.72, s * 0.74, s * 0.28, s * 0.52, s * 0.28);
            d.closePath();
            g2.draw(d);
        }

        @Override public int getIconWidth() { return size; }
        @Override public int getIconHeight() { return size; }
    }
}
