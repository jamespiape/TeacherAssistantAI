package com.teacherassistant;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.geom.RoundRectangle2D;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Consumer;

/** Dark navigation sidebar. */
final class Sidebar extends JPanel {
    private final Map<String, NavItem> items = new LinkedHashMap<>();
    private final Consumer<String> onSelect;

    Sidebar(AuthService.User user, Consumer<String> onSelect) {
        this.onSelect = onSelect;
        setOpaque(true);
        setBackground(Theme.NAVY);
        setLayout(new BorderLayout());
        setPreferredSize(new Dimension(240, 0));
        setBorder(new EmptyBorder(18, 18, 16, 18));

        JPanel top = new JPanel();
        top.setOpaque(false);
        top.setLayout(new BoxLayout(top, BoxLayout.Y_AXIS));
        top.add(brand());
        top.add(Box.createVerticalStrut(18));
        top.add(academicCard());
        top.add(Box.createVerticalStrut(18));
        add(top, BorderLayout.NORTH);

        JPanel nav = new JPanel();
        nav.setOpaque(false);
        nav.setLayout(new BoxLayout(nav, BoxLayout.Y_AXIS));
        addItem(nav, "dashboard", "Dashboard", "dashboard");
        addItem(nav, "lesson", "Lesson plans", "lesson");
        addItem(nav, "syllabus", "Syllabi", "book");
        addItem(nav, "subjects", "Subjects", "library");
        addItem(nav, "materials", "Teaching materials", "folder");
        addItem(nav, "calendar", "Academic calendar", "calendar");
        addItem(nav, "assistant", "AI assistant", "chat");
        addItem(nav, "assessment", "Assessments", "clipboard");
        addItem(nav, "audit", "Audit logs", "shield");
        add(nav, BorderLayout.CENTER);

        JPanel bottom = new JPanel();
        bottom.setOpaque(false);
        bottom.setLayout(new BoxLayout(bottom, BoxLayout.Y_AXIS));
        JSeparator sep = new JSeparator();
        sep.setForeground(new Color(0x2A, 0x3F, 0x63));
        sep.setMaximumSize(new Dimension(Integer.MAX_VALUE, 2));
        bottom.add(sep);
        bottom.add(Box.createVerticalStrut(8));
        addItem(bottom, "settings", "Settings & profile", "sliders");
        bottom.add(Box.createVerticalStrut(10));
        JLabel cap = UI.label("LOCAL WORKSPACE", Font.PLAIN, 10, Theme.NAV_MUTED);
        cap.setAlignmentX(LEFT_ALIGNMENT);
        bottom.add(cap);
        bottom.add(Box.createVerticalStrut(4));
        JLabel note = UI.label("<html><body style='width:170px'>Your teaching files stay on this computer.</body></html>", Font.PLAIN, 12, Theme.NAV_TEXT);
        note.setAlignmentX(LEFT_ALIGNMENT);
        bottom.add(note);
        bottom.add(Box.createVerticalStrut(12));
        JLabel name = UI.label(user.fullName(), Font.BOLD, 13, Color.WHITE);
        name.setAlignmentX(LEFT_ALIGNMENT);
        JLabel mail = UI.label(user.email(), Font.PLAIN, 11, Theme.NAV_MUTED);
        mail.setAlignmentX(LEFT_ALIGNMENT);
        bottom.add(name);
        bottom.add(mail);
        add(bottom, BorderLayout.SOUTH);
    }

    private JComponent brand() {
        JPanel p = new JPanel(new BorderLayout(12, 0));
        p.setOpaque(false);
        p.setAlignmentX(LEFT_ALIGNMENT);
        JLabel logo = new JLabel(Icons.get("cap", 22, Color.WHITE)) {
            @Override protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                UI.aa(g2);
                g2.setColor(Theme.NAVY_ACTIVE);
                g2.fill(new RoundRectangle2D.Float(0, 0, getWidth(), getHeight(), 14, 14));
                g2.dispose();
                super.paintComponent(g);
            }
        };
        logo.setHorizontalAlignment(SwingConstants.CENTER);
        logo.setPreferredSize(new Dimension(40, 40));
        JPanel text = new JPanel(new GridLayout(2, 1, 0, 0));
        text.setOpaque(false);
        text.add(UI.label("Teacher Assistant", Font.BOLD, 15, Color.WHITE));
        text.add(UI.label("AI-BASED WORKSPACE", Font.PLAIN, 10, Theme.NAV_MUTED));
        p.add(logo, BorderLayout.WEST);
        p.add(text, BorderLayout.CENTER);
        p.setMaximumSize(new Dimension(Integer.MAX_VALUE, 44));
        return p;
    }

    private JComponent academicCard() {
        LocalDate d = LocalDate.now();
        int y = d.getYear(), m = d.getMonthValue();
        String years, term;
        if (m >= 8) { years = y + "\u2013" + (y + 1); term = "First semester"; }
        else if (m <= 5) { years = (y - 1) + "\u2013" + y; term = "Second semester"; }
        else { years = (y - 1) + "\u2013" + y; term = "Summer term"; }
        UI.Card c = new UI.Card(new GridLayout(3, 1, 0, 2));
        c.fill(Theme.NAVY_CARD).line(null).arc(14);
        c.setBorder(new EmptyBorder(12, 14, 12, 14));
        c.add(UI.label("ACADEMIC YEAR", Font.PLAIN, 10, Theme.NAV_TEXT));
        c.add(UI.label(years, Font.BOLD, 16, Color.WHITE));
        c.add(UI.label(term, Font.PLAIN, 12, Theme.NAV_TEXT));
        c.setAlignmentX(LEFT_ALIGNMENT);
        c.setMaximumSize(new Dimension(Integer.MAX_VALUE, 84));
        return c;
    }

    private void addItem(JPanel parent, String key, String text, String icon) {
        NavItem it = new NavItem(key, text, icon);
        it.addActionListener(e -> onSelect.accept(key));
        items.put(key, it);
        parent.add(it);
        parent.add(Box.createVerticalStrut(2));
    }

    void select(String key) {
        items.forEach((k, v) -> v.setActive(k.equals(key)));
    }

    private static final class NavItem extends JButton {
        private final String icon;
        private boolean active;

        NavItem(String key, String text, String icon) {
            super(text);
            this.icon = icon;
            setFont(Theme.font(Font.PLAIN, 13));
            setFocusPainted(false);
            setBorderPainted(false);
            setContentAreaFilled(false);
            setOpaque(false);
            setRolloverEnabled(true);
            setHorizontalAlignment(SwingConstants.LEFT);
            setAlignmentX(LEFT_ALIGNMENT);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            setPreferredSize(new Dimension(100, 38));
            setMaximumSize(new Dimension(Integer.MAX_VALUE, 38));
        }

        void setActive(boolean a) {
            active = a;
            setFont(Theme.font(a ? Font.BOLD : Font.PLAIN, 13));
            repaint();
        }

        @Override protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            UI.aa(g2);
            if (active) { g2.setColor(Theme.NAVY_ACTIVE); g2.fill(new RoundRectangle2D.Float(0, 0, getWidth(), getHeight(), 20, 20)); }
            else if (getModel().isRollover()) { g2.setColor(Theme.NAVY_HOVER); g2.fill(new RoundRectangle2D.Float(0, 0, getWidth(), getHeight(), 20, 20)); }
            Color fg = active ? Color.WHITE : Theme.NAV_TEXT;
            Icons.get(icon, 18, fg).paintIcon(this, g2, 14, (getHeight() - 18) / 2);
            g2.setFont(getFont());
            g2.setColor(fg);
            FontMetrics fm = g2.getFontMetrics();
            g2.drawString(getText(), 44, (getHeight() - fm.getHeight()) / 2 + fm.getAscent());
            g2.dispose();
        }
    }
}
