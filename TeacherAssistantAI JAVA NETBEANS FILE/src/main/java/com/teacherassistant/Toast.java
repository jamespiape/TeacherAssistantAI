package com.teacherassistant;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Ellipse2D;
import java.util.ArrayList;
import java.util.List;

/** Small pop-up reminder in the bottom-right corner of the screen. Stays on top, never steals focus, hides itself. */
final class Toast extends JWindow {
    private static final List<Toast> ACTIVE = new ArrayList<>();
    private static final int WIDTH = 390, MARGIN = 18, GAP = 10;
    private javax.swing.Timer life;

    static void show(String title, String message, Runnable onClick) {
        Toast t = new Toast(title, message, onClick);
        ACTIVE.add(t);
        layoutAll();
        t.setVisible(true);
        t.life = new javax.swing.Timer(10_000, e -> t.close());
        t.life.setRepeats(false);
        t.life.start();
    }

    private Toast(String title, String message, Runnable onClick) {
        super((Window) null);
        setAlwaysOnTop(true);
        setFocusableWindowState(false);
        try { setBackground(new Color(0, 0, 0, 0)); } catch (Exception ignored) { /* no transparency: square corners */ }

        UI.Card card = new UI.Card(new BorderLayout(12, 0));
        card.arc(18).line(Theme.BORDER_STRONG);
        card.setBorder(new EmptyBorder(14, 14, 14, 12));
        card.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));

        JLabel icon = new JLabel(Icons.get("bell", 20, Color.WHITE)) {
            @Override protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                UI.aa(g2);
                g2.setColor(Theme.PRIMARY);
                g2.fill(new Ellipse2D.Float(0, 0, getWidth() - 1, getHeight() - 1));
                g2.dispose();
                super.paintComponent(g);
            }
        };
        icon.setHorizontalAlignment(SwingConstants.CENTER);
        icon.setPreferredSize(new Dimension(38, 38));
        JPanel iconWrap = new JPanel(new BorderLayout());
        iconWrap.setOpaque(false);
        iconWrap.add(icon, BorderLayout.NORTH);
        card.add(iconWrap, BorderLayout.WEST);

        JPanel text = new JPanel();
        text.setOpaque(false);
        text.setLayout(new BoxLayout(text, BoxLayout.Y_AXIS));
        JLabel t = UI.label("<html><body style='width:255px'>" + esc(title) + "</body></html>", Font.BOLD, 14, Theme.INK);
        JLabel m = UI.muted("<html><body style='width:255px'>" + esc(message) + "</body></html>", 13);
        t.setAlignmentX(LEFT_ALIGNMENT);
        m.setAlignmentX(LEFT_ALIGNMENT);
        text.add(t);
        text.add(Box.createVerticalStrut(3));
        text.add(m);
        card.add(text, BorderLayout.CENTER);

        JLabel x = new JLabel(Icons.get("close", 12, Theme.MUTED));
        x.setVerticalAlignment(SwingConstants.TOP);
        x.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        x.setBorder(new EmptyBorder(2, 4, 0, 0));
        x.addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) { e.consume(); close(); }
        });
        card.add(x, BorderLayout.EAST);

        card.addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) {
                close();
                if (onClick != null) onClick.run();
            }
        });
        text.addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) { close(); if (onClick != null) onClick.run(); }
        });
        ((JComponent) getContentPane()).setOpaque(false);
        setContentPane(card);
        pack();
        setSize(WIDTH, getHeight());
    }

    private static String esc(String s) { return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;"); }

    private void close() {
        if (life != null) life.stop();
        ACTIVE.remove(this);
        dispose();
        layoutAll();
    }

    /** Stacks the open toasts upward from the bottom-right corner. */
    private static void layoutAll() {
        GraphicsConfiguration gc = GraphicsEnvironment.getLocalGraphicsEnvironment().getDefaultScreenDevice().getDefaultConfiguration();
        Rectangle b = gc.getBounds();
        Insets in = Toolkit.getDefaultToolkit().getScreenInsets(gc);
        int y = b.y + b.height - in.bottom - MARGIN;
        for (int i = ACTIVE.size() - 1; i >= 0; i--) {
            Toast t = ACTIVE.get(i);
            y -= t.getHeight();
            t.setLocation(b.x + b.width - in.right - MARGIN - t.getWidth(), y);
            y -= GAP;
        }
    }
}
