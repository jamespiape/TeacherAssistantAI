package com.teacherassistant;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.border.LineBorder;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Ellipse2D;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

/** Bell button for the top bar: shows the unread count and opens the notification list. */
final class NotificationBell extends JButton {
    private static final int PANEL_WIDTH = 410;
    private final DashboardFrame.Shell shell;
    private final Consumer<NotificationService.Notification> onOpen;
    private int unread = 0;

    NotificationBell(DashboardFrame.Shell shell, Consumer<NotificationService.Notification> onOpen) {
        this.shell = shell;
        this.onOpen = onOpen;
        setPreferredSize(new Dimension(38, 38));
        setBorderPainted(false);
        setContentAreaFilled(false);
        setFocusPainted(false);
        setOpaque(false);
        setRolloverEnabled(true);
        setToolTipText("Notifications");
        setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        addActionListener(e -> showPanel());
    }

    void refresh() {
        unread = shell.notifications().unreadCount(shell.user().id());
        setToolTipText(unread == 0 ? "No new notifications" : unread + " new notification" + (unread == 1 ? "" : "s"));
        repaint();
    }

    @Override protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        UI.aa(g2);
        if (getModel().isRollover()) {
            g2.setColor(new Color(0xEEF1F6));
            g2.fillOval(0, 0, getWidth() - 1, getHeight() - 1);
        }
        Icons.get("bell", 22, Theme.INK).paintIcon(this, g2, (getWidth() - 22) / 2, (getHeight() - 22) / 2);
        if (unread > 0) {
            String s = unread > 9 ? "9+" : String.valueOf(unread);
            g2.setFont(Theme.font(Font.BOLD, 10));
            FontMetrics fm = g2.getFontMetrics();
            int w = Math.max(16, fm.stringWidth(s) + 8), h = 16;
            int x = getWidth() - w - 1, y = 1;
            g2.setColor(Color.WHITE);
            g2.fill(new java.awt.geom.RoundRectangle2D.Float(x - 2, y - 2, w + 4, h + 4, h + 4, h + 4));
            g2.setColor(new Color(0xD6, 0x3B, 0x3B));
            g2.fill(new java.awt.geom.RoundRectangle2D.Float(x, y, w, h, h, h));
            g2.setColor(Color.WHITE);
            g2.drawString(s, x + (w - fm.stringWidth(s)) / 2, y + (h - fm.getHeight()) / 2 + fm.getAscent());
        }
        g2.dispose();
    }

    // ---------------------------------------------------------------- panel

    private void showPanel() {
        int uid = shell.user().id();
        List<NotificationService.Notification> items;
        try { items = shell.notifications().recent(uid, 30); } catch (Exception e) { items = List.of(); }

        JPopupMenu pm = new JPopupMenu();
        pm.setBorder(new LineBorder(Theme.BORDER_STRONG));
        pm.setBackground(Color.WHITE);

        JPanel root = new JPanel(new BorderLayout(0, 8));
        root.setBackground(Color.WHITE);
        root.setBorder(new EmptyBorder(14, 14, 10, 14));

        JPanel head = new JPanel(new BorderLayout());
        head.setOpaque(false);
        head.add(UI.label("Notifications", Font.BOLD, 16, Theme.INK), BorderLayout.WEST);
        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 4, 0));
        actions.setOpaque(false);
        UI.Btn markAll = new UI.Btn("Mark all read", null, UI.Btn.Style.GHOST).compact();
        UI.Btn clear = new UI.Btn("Clear all", null, UI.Btn.Style.GHOST).compact();
        markAll.setEnabled(unread > 0);
        clear.setEnabled(!items.isEmpty());
        actions.add(markAll);
        actions.add(clear);
        head.add(actions, BorderLayout.EAST);
        root.add(head, BorderLayout.NORTH);

        JPanel list = new JPanel();
        list.setOpaque(false);
        list.setLayout(new BoxLayout(list, BoxLayout.Y_AXIS));
        if (items.isEmpty()) {
            JPanel empty = new JPanel();
            empty.setOpaque(false);
            empty.setLayout(new BoxLayout(empty, BoxLayout.Y_AXIS));
            empty.setBorder(new EmptyBorder(30, 0, 30, 0));
            JLabel ic = new JLabel(Icons.get("bell", 34, Theme.MUTED));
            ic.setAlignmentX(CENTER_ALIGNMENT);
            JLabel t = UI.muted("You\u2019re all caught up.", 13);
            t.setAlignmentX(CENTER_ALIGNMENT);
            empty.add(ic); empty.add(Box.createVerticalStrut(10)); empty.add(t);
            empty.setAlignmentX(LEFT_ALIGNMENT);
            list.add(empty);
        }
        for (NotificationService.Notification n : items) list.add(row(n, pm));
        JPanel holder = new UI.ScrollPanel(new BorderLayout());
        holder.add(list, BorderLayout.NORTH);
        JScrollPane sp = UI.scroll(holder);
        sp.setPreferredSize(new Dimension(PANEL_WIDTH - 28, Math.min(380, Math.max(110, items.size() * 76))));
        root.add(sp, BorderLayout.CENTER);

        markAll.addActionListener(e -> {
            try { shell.notifications().markAllRead(uid); } catch (Exception ignored) { }
            pm.setVisible(false);
            refresh();
        });
        clear.addActionListener(e -> {
            try { shell.notifications().clearAll(uid); } catch (Exception ignored) { }
            pm.setVisible(false);
            refresh();
        });

        pm.add(root);
        pm.show(this, getWidth() - PANEL_WIDTH, getHeight() + 6);
    }

    private JComponent row(NotificationService.Notification n, JPopupMenu pm) {
        UI.Card row = new UI.Card(new BorderLayout(10, 0));
        row.fill(n.read() ? null : new Color(0xF1, 0xF5, 0xFB)).line(null).arc(10);
        row.setBorder(new EmptyBorder(10, 10, 10, 10));
        row.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        row.setAlignmentX(LEFT_ALIGNMENT);

        JLabel dot = new JLabel(new Icon() {
            @Override public void paintIcon(Component c, Graphics g, int x, int y) {
                Graphics2D g2 = (Graphics2D) g.create();
                UI.aa(g2);
                g2.setColor(n.read() ? new Color(0xD5DBE5) : new Color(0xD6, 0x3B, 0x3B));
                g2.fill(new Ellipse2D.Float(x, y, 9, 9));
                g2.dispose();
            }
            @Override public int getIconWidth() { return 9; }
            @Override public int getIconHeight() { return 9; }
        });
        dot.setVerticalAlignment(SwingConstants.TOP);
        dot.setBorder(new EmptyBorder(5, 0, 0, 0));
        row.add(dot, BorderLayout.WEST);

        JPanel text = new JPanel();
        text.setOpaque(false);
        text.setLayout(new BoxLayout(text, BoxLayout.Y_AXIS));
        JLabel title = UI.label("<html><body style='width:300px'>" + esc(n.title()) + "</body></html>", n.read() ? Font.PLAIN : Font.BOLD, 13, Theme.INK);
        JLabel msg = UI.muted("<html><body style='width:300px'>" + esc(n.message()) + "</body></html>", 12);
        JLabel when = UI.muted(ago(n.createdAt()), 11);
        for (JLabel l : new JLabel[]{title, msg, when}) l.setAlignmentX(LEFT_ALIGNMENT);
        text.add(title); text.add(Box.createVerticalStrut(2)); text.add(msg); text.add(Box.createVerticalStrut(3)); text.add(when);
        row.add(text, BorderLayout.CENTER);

        MouseAdapter click = new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) {
                try { shell.notifications().markRead(shell.user().id(), n.id()); } catch (Exception ignored) { }
                pm.setVisible(false);
                refresh();
                onOpen.accept(n);
            }
            @Override public void mouseEntered(MouseEvent e) { row.fill(new Color(0xE8, 0xEE, 0xF6)); }
            @Override public void mouseExited(MouseEvent e) { row.fill(n.read() ? null : new Color(0xF1, 0xF5, 0xFB)); }
        };
        row.addMouseListener(click);
        text.addMouseListener(click);
        return row;
    }

    private static String esc(String s) { return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;"); }

    /** "just now", "12 min ago", "3 h ago", or the date. */
    static String ago(String createdAt) {
        try {
            LocalDateTime t = LocalDateTime.parse(createdAt.replace(' ', 'T'));
            long m = Duration.between(t, LocalDateTime.now()).toMinutes();
            if (m < 1) return "just now";
            if (m < 60) return m + " min ago";
            if (m < 60 * 24) return (m / 60) + " h ago";
            return t.format(DateTimeFormatter.ofPattern("d MMM, h:mm a", Locale.ENGLISH));
        } catch (Exception e) {
            return createdAt;
        }
    }
}
