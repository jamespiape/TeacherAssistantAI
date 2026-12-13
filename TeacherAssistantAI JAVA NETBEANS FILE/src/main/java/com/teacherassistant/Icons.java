package com.teacherassistant;

import javax.swing.Icon;
import java.awt.*;
import java.awt.geom.*;

/** Small line icons drawn with Java2D (no image files needed). */
final class Icons {
    private Icons() {}

    static Icon get(String name, int size, Color color) {
        return new VIcon(name, size, color);
    }

    private static final class VIcon implements Icon {
        private final String name;
        private final int size;
        private final Color color;

        VIcon(String name, int size, Color color) {
            this.name = name;
            this.size = size;
            this.color = color;
        }

        @Override public int getIconWidth() { return size; }
        @Override public int getIconHeight() { return size; }

        @Override public void paintIcon(Component c, Graphics g, int x, int y) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
            g2.translate(x, y);
            g2.scale(size / 24.0, size / 24.0);
            g2.setColor(color);
            g2.setStroke(new BasicStroke(1.7f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            draw(g2, name);
            g2.dispose();
        }
    }

    private static void rr(Graphics2D g, float x, float y, float w, float h, float r) {
        g.draw(new RoundRectangle2D.Float(x, y, w, h, r * 2, r * 2));
    }

    private static void ln(Graphics2D g, float a, float b, float c, float d) {
        g.draw(new Line2D.Float(a, b, c, d));
    }

    private static void draw(Graphics2D g, String n) {
        switch (n) {
            case "dashboard":
                rr(g, 3.5f, 3.5f, 7, 7, 2); rr(g, 13.5f, 3.5f, 7, 7, 2);
                rr(g, 3.5f, 13.5f, 7, 7, 2); rr(g, 13.5f, 13.5f, 7, 7, 2);
                break;
            case "lesson":
                rr(g, 4.5f, 3.5f, 13, 17, 2.5f);
                ln(g, 8, 8.5f, 13.5f, 8.5f); ln(g, 8, 12.5f, 13.5f, 12.5f); ln(g, 8, 16.5f, 11, 16.5f);
                ln(g, 20.5f, 5, 14.5f, 11);
                break;
            case "book": {
                Path2D.Float p = new Path2D.Float();
                p.moveTo(12, 6.5f); p.curveTo(10, 4.8f, 6.5f, 4.3f, 3, 4.8f); p.lineTo(3, 18.8f);
                p.curveTo(6.5f, 18.3f, 10, 18.8f, 12, 20.5f); p.curveTo(14, 18.8f, 17.5f, 18.3f, 21, 18.8f);
                p.lineTo(21, 4.8f); p.curveTo(17.5f, 4.3f, 14, 4.8f, 12, 6.5f);
                g.draw(p); ln(g, 12, 6.5f, 12, 20.5f);
                break;
            }
            case "library":
                ln(g, 5.5f, 4, 5.5f, 20); ln(g, 10, 4, 10, 20); ln(g, 14.5f, 4, 14.5f, 20); ln(g, 18.2f, 5.5f, 21, 19);
                break;
            case "folder": {
                Path2D.Float p = new Path2D.Float();
                p.moveTo(3, 6.5f); p.quadTo(3, 5, 4.5f, 5); p.lineTo(9, 5); p.lineTo(11.5f, 7.5f); p.lineTo(19.5f, 7.5f);
                p.quadTo(21, 7.5f, 21, 9); p.lineTo(21, 17.5f); p.quadTo(21, 19, 19.5f, 19); p.lineTo(4.5f, 19);
                p.quadTo(3, 19, 3, 17.5f); p.closePath();
                g.draw(p);
                break;
            }
            case "calendar":
                rr(g, 3.5f, 5, 17, 15.5f, 3); ln(g, 3.5f, 10, 20.5f, 10); ln(g, 8, 3, 8, 7); ln(g, 16, 3, 16, 7);
                break;
            case "chat": {
                rr(g, 3.5f, 4, 17, 13, 4);
                Path2D.Float p = new Path2D.Float();
                p.moveTo(8, 17); p.lineTo(8, 21); p.lineTo(12.5f, 17);
                g.draw(p);
                break;
            }
            case "clipboard":
                rr(g, 5, 4.5f, 14, 16.5f, 3); rr(g, 9, 2.5f, 6, 4, 1.5f);
                ln(g, 8.5f, 11, 15.5f, 11); ln(g, 8.5f, 15, 13, 15);
                break;
            case "sliders":
                ln(g, 3, 8, 5.7f, 8); g.draw(new Ellipse2D.Float(5.7f, 5.7f, 4.6f, 4.6f)); ln(g, 10.3f, 8, 21, 8);
                ln(g, 3, 16, 13.7f, 16); g.draw(new Ellipse2D.Float(13.7f, 13.7f, 4.6f, 4.6f)); ln(g, 18.3f, 16, 21, 16);
                break;
            case "arrow":
                ln(g, 7, 17, 17, 7); ln(g, 9, 7, 17, 7); ln(g, 17, 7, 17, 15);
                break;
            case "plus":
                ln(g, 12, 5, 12, 19); ln(g, 5, 12, 19, 12);
                break;
            case "send":
                ln(g, 12, 19, 12, 5); ln(g, 6, 11, 12, 5); ln(g, 12, 5, 18, 11);
                break;
            case "copy": {
                rr(g, 8.5f, 8.5f, 11.5f, 11.5f, 2.5f);
                Path2D.Float p = new Path2D.Float();
                p.moveTo(8.5f, 16.5f); p.lineTo(6.5f, 16.5f); p.quadTo(4, 16.5f, 4, 14); p.lineTo(4, 6.5f);
                p.quadTo(4, 4, 6.5f, 4); p.lineTo(14, 4); p.quadTo(16.5f, 4, 16.5f, 6.5f); p.lineTo(16.5f, 8.5f);
                g.draw(p);
                break;
            }
            case "refresh":
                g.draw(new Arc2D.Float(4, 4, 16, 16, 30, 300, Arc2D.OPEN));
                ln(g, 18.93f, 3.8f, 18.93f, 8); ln(g, 18.93f, 8, 14.7f, 8);
                break;
            case "save":
                rr(g, 4, 4, 16, 16, 2.5f); g.draw(new Rectangle2D.Float(8, 4, 7, 5)); rr(g, 7.5f, 13, 9, 7, 1);
                break;
            case "pdf":
                ln(g, 12, 4, 12, 15); ln(g, 7.5f, 10.5f, 12, 15); ln(g, 12, 15, 16.5f, 10.5f); ln(g, 5, 20, 19, 20);
                break;
            case "info":
                g.draw(new Ellipse2D.Float(3, 3, 18, 18)); ln(g, 12, 11, 12, 16.5f);
                g.fill(new Ellipse2D.Float(11.1f, 6.9f, 1.8f, 1.8f));
                break;
            case "sparkle": {
                Path2D.Float p = new Path2D.Float();
                p.moveTo(12, 3); p.quadTo(13, 10, 21, 12); p.quadTo(13, 14, 12, 21);
                p.quadTo(11, 14, 3, 12); p.quadTo(11, 10, 12, 3); p.closePath();
                g.draw(p);
                break;
            }
            case "trash": {
                ln(g, 4.5f, 7, 19.5f, 7);
                Path2D.Float lid = new Path2D.Float();
                lid.moveTo(9.5f, 7); lid.lineTo(9.5f, 4.5f); lid.lineTo(14.5f, 4.5f); lid.lineTo(14.5f, 7);
                g.draw(lid);
                Path2D.Float body = new Path2D.Float();
                body.moveTo(6.5f, 7); body.lineTo(7.5f, 19.5f); body.lineTo(16.5f, 19.5f); body.lineTo(17.5f, 7);
                g.draw(body);
                ln(g, 10.5f, 11, 10.5f, 16); ln(g, 13.5f, 11, 13.5f, 16);
                break;
            }
            case "cap": {
                Path2D.Float d = new Path2D.Float();
                d.moveTo(12, 5); d.lineTo(22, 10); d.lineTo(12, 15); d.lineTo(2, 10); d.closePath();
                g.draw(d);
                Path2D.Float b = new Path2D.Float();
                b.moveTo(6, 12.5f); b.lineTo(6, 17); b.quadTo(12, 21, 18, 17); b.lineTo(18, 12.5f);
                g.draw(b);
                ln(g, 22, 10, 22, 15.5f);
                break;
            }
            case "stop":
                g.fill(new RoundRectangle2D.Float(7, 7, 10, 10, 3, 3));
                break;
            case "chip":
                rr(g, 7, 7, 10, 10, 2);
                ln(g, 10, 3.5f, 10, 7); ln(g, 14, 3.5f, 14, 7); ln(g, 10, 17, 10, 20.5f); ln(g, 14, 17, 14, 20.5f);
                ln(g, 3.5f, 10, 7, 10); ln(g, 3.5f, 14, 7, 14); ln(g, 17, 10, 20.5f, 10); ln(g, 17, 14, 20.5f, 14);
                break;
            case "search":
                g.draw(new Ellipse2D.Float(4, 4, 12, 12)); ln(g, 14.5f, 14.5f, 20, 20);
                break;
            case "close":
                ln(g, 6, 6, 18, 18); ln(g, 18, 6, 6, 18);
                break;
            case "chevron_left":
                ln(g, 15, 6, 9, 12); ln(g, 9, 12, 15, 18);
                break;
            case "chevron_right":
                ln(g, 9, 6, 15, 12); ln(g, 15, 12, 9, 18);
                break;
            case "edit":
                ln(g, 4.5f, 19.5f, 5.5f, 15); ln(g, 5.5f, 15, 15.5f, 5); ln(g, 15.5f, 5, 19, 8.5f);
                ln(g, 19, 8.5f, 9, 18.5f); ln(g, 9, 18.5f, 4.5f, 19.5f);
                break;
            case "shield": {
                Path2D.Float p = new Path2D.Float();
                p.moveTo(12, 3); p.lineTo(19.5f, 6); p.lineTo(19.5f, 12); p.quadTo(19.5f, 18, 12, 21);
                p.quadTo(4.5f, 18, 4.5f, 12); p.lineTo(4.5f, 6); p.closePath();
                g.draw(p);
                ln(g, 8.7f, 12, 11, 14.3f); ln(g, 11, 14.3f, 15.5f, 9.5f);
                break;
            }
            case "bell": {
                Path2D.Float p = new Path2D.Float();
                p.moveTo(5.5f, 17); p.lineTo(18.5f, 17); p.lineTo(17, 14.8f); p.lineTo(17, 10.5f);
                p.curveTo(17, 7.6f, 14.8f, 5.6f, 12, 5.6f); p.curveTo(9.2f, 5.6f, 7, 7.6f, 7, 10.5f);
                p.lineTo(7, 14.8f); p.closePath();
                g.draw(p); ln(g, 12, 3.6f, 12, 5.6f); ln(g, 10.2f, 19.8f, 13.8f, 19.8f);
                break;
            }
            case "check":
                ln(g, 5, 12.5f, 10, 17.5f); ln(g, 10, 17.5f, 19, 7);
                break;
            default:
                rr(g, 4, 4, 16, 16, 3);
        }
    }
}
