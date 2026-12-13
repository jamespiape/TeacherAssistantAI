package com.teacherassistant;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.border.LineBorder;
import javax.swing.plaf.basic.BasicComboBoxUI;
import javax.swing.plaf.basic.BasicComboPopup;
import javax.swing.plaf.basic.BasicScrollBarUI;
import javax.swing.plaf.basic.ComboPopup;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.JTableHeader;
import java.awt.*;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.util.Map;
import java.util.function.Consumer;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;

/** Reusable modern-looking Swing components. */
final class UI {
    private UI() {}

    static void aa(Graphics2D g) {
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        Object hints = Toolkit.getDefaultToolkit().getDesktopProperty("awt.font.desktophints");
        if (hints instanceof Map<?, ?> m) g.addRenderingHints(m);
        else g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
    }

    static JLabel label(String text, int style, int size, Color color) {
        JLabel l = new JLabel(text);
        l.setFont(Theme.font(style, size));
        l.setForeground(color);
        return l;
    }

    static JLabel muted(String text, int size) {
        return label(text, Font.PLAIN, size, Theme.MUTED);
    }

    /** Label stacked above a component (form field group). */
    static JPanel group(String label, JComponent c) {
        JPanel g = new JPanel(new BorderLayout(0, 6));
        g.setOpaque(false);
        g.add(label(label, Font.BOLD, 13, Theme.INK), BorderLayout.NORTH);
        g.add(c, BorderLayout.CENTER);
        g.setAlignmentX(Component.LEFT_ALIGNMENT);
        return g;
    }

    static BufferedImage appIcon() {
        BufferedImage img = new BufferedImage(64, 64, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        aa(g);
        g.setColor(Theme.NAVY);
        g.fill(new RoundRectangle2D.Float(2, 2, 60, 60, 16, 16));
        Icons.get("cap", 36, Color.WHITE).paintIcon(null, g, 14, 14);
        g.dispose();
        return img;
    }

    // ---------------------------------------------------------------- panels

    static class Card extends JPanel {
        private Color fill = Theme.CARD;
        private Color line = Theme.BORDER;
        private int arc = 16;

        Card() { this(new BorderLayout()); }
        Card(LayoutManager lm) { super(lm); setOpaque(false); }

        Card fill(Color c) { fill = c; repaint(); return this; }
        Card line(Color c) { line = c; repaint(); return this; }
        Card arc(int a) { arc = a; return this; }

        @Override protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            aa(g2);
            RoundRectangle2D.Float r = new RoundRectangle2D.Float(0.5f, 0.5f, getWidth() - 1, getHeight() - 1, arc, arc);
            if (fill != null) { g2.setColor(fill); g2.fill(r); }
            if (line != null) { g2.setColor(line); g2.setStroke(new BasicStroke(1f)); g2.draw(r); }
            g2.dispose();
            super.paintComponent(g);
        }
    }

    /** Panel for vertical BoxLayouts: left aligned, never taller than its preferred height. */
    static class Row extends JPanel {
        Row(LayoutManager lm) { super(lm); setOpaque(false); setAlignmentX(Component.LEFT_ALIGNMENT); }
        @Override public Dimension getMaximumSize() { return new Dimension(Integer.MAX_VALUE, getPreferredSize().height); }
    }

    static class ScrollPanel extends JPanel implements Scrollable {
        ScrollPanel(LayoutManager lm) { super(lm); setOpaque(false); }
        @Override public Dimension getPreferredScrollableViewportSize() { return getPreferredSize(); }
        @Override public int getScrollableUnitIncrement(Rectangle r, int o, int d) { return 18; }
        @Override public int getScrollableBlockIncrement(Rectangle r, int o, int d) { return Math.max(40, r.height - 40); }
        @Override public boolean getScrollableTracksViewportWidth() { return true; }
        @Override public boolean getScrollableTracksViewportHeight() { return false; }
    }

    static JComponent pageHeader(String crumb, String title, String sub, JComponent right) {
        JPanel p = new JPanel(new BorderLayout(16, 0));
        p.setOpaque(false);
        JPanel left = new JPanel();
        left.setOpaque(false);
        left.setLayout(new BoxLayout(left, BoxLayout.Y_AXIS));
        JLabel c = label(crumb.toUpperCase(), Font.PLAIN, 11, Theme.MUTED);
        JLabel t = label(title, Font.PLAIN, 30, Theme.INK);
        JLabel s = label(sub, Font.PLAIN, 14, Theme.MUTED);
        left.add(c); left.add(Box.createVerticalStrut(8)); left.add(t); left.add(Box.createVerticalStrut(6)); left.add(s);
        p.add(left, BorderLayout.WEST);
        if (right != null) {
            JPanel r = new JPanel(new GridBagLayout());
            r.setOpaque(false);
            r.add(right);
            p.add(r, BorderLayout.EAST);
        }
        return p;
    }

    // --------------------------------------------------------------- buttons

    static class Btn extends JButton {
        enum Style { PRIMARY, SECONDARY, GHOST }

        private final Style style;
        private boolean active;
        private String iconName;
        private boolean compact;

        Btn(String text, String icon, Style style) {
            super(text);
            this.style = style;
            this.iconName = icon;
            setFont(Theme.font(Font.BOLD, 13));
            setFocusPainted(false);
            setBorderPainted(false);
            setContentAreaFilled(false);
            setOpaque(false);
            setRolloverEnabled(true);
            setMargin(new Insets(0, 0, 0, 0));
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        }

        /** Draws the button as selected (used for tab-like toggles). */
        void setActive(boolean a) { active = a; repaint(); }

        Btn compact() { compact = true; setFont(Theme.font(Font.BOLD, 12)); return this; }
        void setIconName(String n) { iconName = n; repaint(); }

        private int iconSize() { return compact ? 14 : 16; }

        @Override public Dimension getPreferredSize() {
            FontMetrics fm = getFontMetrics(getFont());
            String t = getText();
            int tw = (t == null || t.isEmpty()) ? 0 : fm.stringWidth(t);
            int iw = iconName == null ? 0 : iconSize();
            int gap = (tw > 0 && iw > 0) ? 8 : 0;
            int pad = compact ? 12 : 18;
            return new Dimension(tw + iw + gap + 2 * pad, compact ? 32 : 40);
        }

        @Override public Dimension getMaximumSize() { return getPreferredSize(); }
        @Override public Dimension getMinimumSize() { return getPreferredSize(); }

        @Override protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            aa(g2);
            boolean en = isEnabled();
            ButtonModel m = getModel();
            boolean hot = en && (m.isRollover() || m.isArmed());
            Color bg, fg, bd = null;
            switch (active ? Style.PRIMARY : style) {
                case PRIMARY:
                    bg = !en ? Theme.PRIMARY_DISABLED : m.isPressed() ? Theme.PRIMARY.darker() : hot ? Theme.PRIMARY_HOVER : Theme.PRIMARY;
                    fg = Color.WHITE;
                    break;
                case SECONDARY:
                    bg = !en ? new Color(0xF4F6FA) : hot ? Theme.HOVER : Color.WHITE;
                    bd = Theme.BORDER_STRONG;
                    fg = en ? Theme.INK : Theme.MUTED;
                    break;
                default:
                    bg = hot ? new Color(0, 0, 0, 14) : null;
                    fg = en ? Theme.INK : Theme.MUTED;
            }
            RoundRectangle2D.Float r = new RoundRectangle2D.Float(0.5f, 0.5f, getWidth() - 1, getHeight() - 1, 20, 20);
            if (bg != null) { g2.setColor(bg); g2.fill(r); }
            if (bd != null) { g2.setColor(bd); g2.draw(r); }
            FontMetrics fm = g2.getFontMetrics(getFont());
            String t = getText() == null ? "" : getText();
            int tw = fm.stringWidth(t);
            int iw = iconName == null ? 0 : iconSize();
            int gap = (tw > 0 && iw > 0) ? 8 : 0;
            int x = (getWidth() - (tw + iw + gap)) / 2;
            if (iw > 0) {
                Icons.get(iconName, iw, fg).paintIcon(this, g2, x, (getHeight() - iw) / 2);
                x += iw + gap;
            }
            if (tw > 0) {
                g2.setFont(getFont());
                g2.setColor(fg);
                g2.drawString(t, x, (getHeight() - fm.getHeight()) / 2 + fm.getAscent());
            }
            g2.dispose();
        }
    }

    static class Badge extends JLabel {
        private Color bg;

        Badge(String text, Color bg, Color fg) {
            super(text);
            setFont(Theme.font(Font.BOLD, 11));
            setBorder(new EmptyBorder(4, 10, 4, 10));
            setOpaque(false);
            tone(bg, fg);
        }

        void tone(Color bg, Color fg) { this.bg = bg; setForeground(fg); repaint(); }

        @Override protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            aa(g2);
            g2.setColor(bg);
            g2.fill(new RoundRectangle2D.Float(0, 0, getWidth(), getHeight(), getHeight(), getHeight()));
            g2.dispose();
            super.paintComponent(g);
        }
    }

    // ------------------------------------------------------------ text input

    static void paintBox(JComponent c, Graphics g, boolean focus, int arc) {
        Graphics2D g2 = (Graphics2D) g.create();
        aa(g2);
        RoundRectangle2D.Float r = new RoundRectangle2D.Float(0.5f, 0.5f, c.getWidth() - 1, c.getHeight() - 1, arc * 2, arc * 2);
        g2.setColor(Color.WHITE);
        g2.fill(r);
        g2.setColor(focus ? Theme.PRIMARY : Theme.BORDER_STRONG);
        g2.setStroke(new BasicStroke(focus ? 1.6f : 1f));
        g2.draw(r);
        g2.dispose();
    }

    private static void styleText(javax.swing.text.JTextComponent t) {
        t.setOpaque(false);
        t.setBorder(new EmptyBorder(9, 12, 9, 12));
        t.setFont(Theme.font(Font.PLAIN, 14));
        t.setForeground(Theme.INK);
        t.setCaretColor(Theme.INK);
        t.setSelectionColor(Theme.SELECTION);
        t.setSelectedTextColor(Theme.INK);
        t.addFocusListener(new FocusAdapter() {
            @Override public void focusGained(FocusEvent e) { t.repaint(); }
            @Override public void focusLost(FocusEvent e) { t.repaint(); }
        });
    }

    static class Field extends JTextField {
        Field(String text) { super(text); styleText(this); }
        @Override protected void paintComponent(Graphics g) { paintBox(this, g, isFocusOwner(), 10); super.paintComponent(g); }
        @Override public Dimension getPreferredSize() { Dimension d = super.getPreferredSize(); d.height = 40; return d; }
    }

    static class PField extends JPasswordField {
        PField() { super(); styleText(this); }
        @Override protected void paintComponent(Graphics g) { paintBox(this, g, isFocusOwner(), 10); super.paintComponent(g); }
        @Override public Dimension getPreferredSize() { Dimension d = super.getPreferredSize(); d.height = 40; return d; }
    }

    static class HintArea extends JTextArea {
        private final String hint;
        HintArea(String hint) { this.hint = hint; }
        @Override protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            if (hint != null && getText().isEmpty()) {
                Graphics2D g2 = (Graphics2D) g.create();
                aa(g2);
                g2.setColor(Theme.MUTED);
                g2.setFont(getFont());
                Insets in = getInsets();
                g2.drawString(hint, in.left, in.top + g2.getFontMetrics().getAscent());
                g2.dispose();
            }
        }
    }

    /** Rounded white box wrapping a text area (with scrolling). */
    static Card areaBox(JTextArea a, int rows) {
        a.setLineWrap(true);
        a.setWrapStyleWord(true);
        styleText(a);
        a.setBorder(new EmptyBorder(10, 12, 10, 12));
        if (rows > 0) a.setRows(rows);
        Card box = new Card(new BorderLayout());
        box.arc(10).fill(Color.WHITE).line(Theme.BORDER_STRONG);
        box.setBorder(new EmptyBorder(1, 1, 1, 1));
        box.add(scroll(a), BorderLayout.CENTER);
        a.addFocusListener(new FocusAdapter() {
            @Override public void focusGained(FocusEvent e) { box.line(Theme.PRIMARY); }
            @Override public void focusLost(FocusEvent e) { box.line(Theme.BORDER_STRONG); }
        });
        return box;
    }

    // -------------------------------------------------------------- combo box

    static class Combo extends JComboBox<String> {
        Combo(String... items) {
            super(items);
            setUI(new ComboUI());
            setOpaque(false);
            setBackground(Color.WHITE);
            setForeground(Theme.INK);
            setFont(Theme.font(Font.PLAIN, 14));
            setBorder(new EmptyBorder(0, 0, 0, 0));
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            setMaximumRowCount(8);
            setRenderer(new DefaultListCellRenderer() {
                @Override public Component getListCellRendererComponent(JList<?> l, Object v, int i, boolean sel, boolean foc) {
                    JLabel c = (JLabel) super.getListCellRendererComponent(l, v, i, sel, false);
                    c.setBorder(new EmptyBorder(9, 12, 9, 12));
                    c.setFont(Theme.font(Font.PLAIN, 14));
                    c.setForeground(Theme.INK);
                    c.setOpaque(i >= 0);
                    c.setBackground(sel ? Theme.INFO_BG : Color.WHITE);
                    return c;
                }
            });
        }
        @Override public Dimension getPreferredSize() { Dimension d = super.getPreferredSize(); d.height = 40; return d; }
        @Override protected void paintComponent(Graphics g) {
            paintBox(this, g, hasFocus() || isPopupVisible(), 10);
            super.paintComponent(g);
        }
    }

    static class ComboUI extends BasicComboBoxUI {
        @Override protected JButton createArrowButton() {
            JButton b = new JButton() {
                @Override protected void paintComponent(Graphics g) {
                    Graphics2D g2 = (Graphics2D) g.create();
                    aa(g2);
                    g2.setColor(Theme.MUTED);
                    g2.setStroke(new BasicStroke(1.7f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                    int cx = getWidth() / 2, cy = getHeight() / 2;
                    g2.drawLine(cx - 4, cy - 2, cx, cy + 2);
                    g2.drawLine(cx, cy + 2, cx + 4, cy - 2);
                    g2.dispose();
                }
            };
            b.setBorder(BorderFactory.createEmptyBorder());
            b.setContentAreaFilled(false);
            b.setFocusPainted(false);
            b.setOpaque(false);
            b.setPreferredSize(new Dimension(34, 34));
            return b;
        }
        @Override public void paintCurrentValueBackground(Graphics g, Rectangle bounds, boolean hasFocus) { }
        @Override protected ComboPopup createPopup() {
            BasicComboPopup p = new BasicComboPopup(comboBox);
            p.setBorder(new LineBorder(Theme.BORDER_STRONG));
            return p;
        }
    }

    // --------------------------------------------------------------- checkbox

    private static final class BoxIcon implements Icon {
        @Override public int getIconWidth() { return 18; }
        @Override public int getIconHeight() { return 18; }
        @Override public void paintIcon(Component c, Graphics g, int x, int y) {
            boolean on = c instanceof AbstractButton b && b.isSelected();
            Graphics2D g2 = (Graphics2D) g.create();
            aa(g2);
            g2.translate(x, y);
            RoundRectangle2D.Float box = new RoundRectangle2D.Float(0.5f, 0.5f, 17, 17, 8, 8);
            if (on) {
                g2.setColor(Theme.PRIMARY);
                g2.fill(box);
                g2.setColor(Color.WHITE);
                g2.setStroke(new BasicStroke(2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g2.drawPolyline(new int[]{4, 8, 14}, new int[]{9, 13, 5}, 3);
            } else {
                g2.setColor(Color.WHITE);
                g2.fill(box);
                g2.setColor(Theme.BORDER_STRONG);
                g2.draw(box);
            }
            g2.dispose();
        }
    }

    static JCheckBox check(String text, boolean selected) {
        JCheckBox c = new JCheckBox(text, selected);
        c.setOpaque(false);
        c.setFocusPainted(false);
        c.setFont(Theme.font(Font.PLAIN, 14));
        c.setForeground(Theme.INK);
        c.setIcon(new BoxIcon());
        c.setSelectedIcon(new BoxIcon());
        c.setIconTextGap(10);
        c.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        c.setAlignmentX(Component.LEFT_ALIGNMENT);
        return c;
    }

    // ----------------------------------------------------------- scroll / table

    static class SlimBar extends BasicScrollBarUI {
        @Override protected JButton createDecreaseButton(int o) { return zero(); }
        @Override protected JButton createIncreaseButton(int o) { return zero(); }
        private static JButton zero() {
            JButton b = new JButton();
            Dimension d = new Dimension(0, 0);
            b.setPreferredSize(d); b.setMinimumSize(d); b.setMaximumSize(d);
            return b;
        }
        @Override protected void paintTrack(Graphics g, JComponent c, Rectangle r) { }
        @Override protected void paintThumb(Graphics g, JComponent c, Rectangle r) {
            if (r.isEmpty() || !scrollbar.isEnabled()) return;
            Graphics2D g2 = (Graphics2D) g.create();
            aa(g2);
            g2.setColor(isThumbRollover() || isDragging ? new Color(0x9FADC2) : new Color(0xC5CEDB));
            g2.fill(new RoundRectangle2D.Float(r.x + 3, r.y + 2, r.width - 6, r.height - 4, 8, 8));
            g2.dispose();
        }
    }

    static JScrollPane scroll(Component c) {
        JScrollPane sp = new JScrollPane(c, ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED, ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        sp.setBorder(BorderFactory.createEmptyBorder());
        sp.setViewportBorder(BorderFactory.createEmptyBorder());
        sp.setOpaque(false);
        sp.getViewport().setOpaque(false);
        sp.getViewport().setScrollMode(JViewport.SIMPLE_SCROLL_MODE);
        JScrollBar bar = sp.getVerticalScrollBar();
        bar.setUI(new SlimBar());
        bar.setPreferredSize(new Dimension(12, 0));
        bar.setUnitIncrement(18);
        bar.setOpaque(false);
        return sp;
    }

    static void table(JTable t) {
        t.setRowHeight(46);
        t.setShowGrid(false);
        t.setIntercellSpacing(new Dimension(0, 0));
        t.setFont(Theme.font(Font.PLAIN, 14));
        t.setForeground(Theme.INK);
        t.setBackground(Color.WHITE);
        t.setSelectionBackground(Theme.INFO_BG);
        t.setSelectionForeground(Theme.INK);
        t.setFillsViewportHeight(true);
        t.setBorder(null);
        t.setFocusable(true);
        t.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        JTableHeader h = t.getTableHeader();
        h.setReorderingAllowed(false);
        h.setPreferredSize(new Dimension(0, 38));
        h.setDefaultRenderer(new DefaultTableCellRenderer() {
            @Override public Component getTableCellRendererComponent(JTable tb, Object v, boolean s, boolean f, int r, int c) {
                JLabel l = (JLabel) super.getTableCellRendererComponent(tb, v, false, false, r, c);
                l.setFont(Theme.font(Font.BOLD, 12));
                l.setForeground(Theme.MUTED);
                l.setBackground(Color.WHITE);
                l.setOpaque(true);
                l.setBorder(BorderFactory.createCompoundBorder(
                        BorderFactory.createMatteBorder(0, 0, 1, 0, Theme.BORDER), new EmptyBorder(0, 12, 0, 12)));
                return l;
            }
        });
        DefaultTableCellRenderer cell = new DefaultTableCellRenderer() {
            @Override public Component getTableCellRendererComponent(JTable tb, Object v, boolean s, boolean f, int r, int c) {
                JLabel l = (JLabel) super.getTableCellRendererComponent(tb, v, s, false, r, c);
                l.setHorizontalAlignment(SwingConstants.LEFT);
                l.setBorder(BorderFactory.createCompoundBorder(
                        BorderFactory.createMatteBorder(0, 0, 1, 0, Theme.BORDER), new EmptyBorder(0, 12, 0, 12)));
                return l;
            }
        };
        t.setDefaultRenderer(Object.class, cell);
        t.setDefaultRenderer(Number.class, cell);
    }

    // ------------------------------------------------------------ search bar

    private static final class HintField extends JTextField {
        private final String hint;
        HintField(String hint) {
            this.hint = hint;
            setOpaque(false);
            setBorder(new EmptyBorder(0, 0, 0, 0));
            setFont(Theme.font(Font.PLAIN, 14));
            setForeground(Theme.INK);
            setCaretColor(Theme.INK);
            setSelectionColor(Theme.SELECTION);
        }
        @Override protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            if (getText().isEmpty()) {
                Graphics2D g2 = (Graphics2D) g.create();
                aa(g2);
                g2.setColor(Theme.MUTED);
                g2.setFont(getFont());
                FontMetrics fm = g2.getFontMetrics();
                g2.drawString(hint, 0, (getHeight() - fm.getHeight()) / 2 + fm.getAscent());
                g2.dispose();
            }
        }
    }

    /** Rounded search box with a search icon, live typing callback (debounced) and a clear (X) button. */
    static class SearchBar extends JPanel {
        private final HintField field;
        private final JButton clear;
        private final javax.swing.Timer debounce;
        private final Consumer<String> onChange;

        SearchBar(String hint, Consumer<String> onChange) {
            super(new BorderLayout(10, 0));
            this.onChange = onChange;
            setOpaque(false);
            setBorder(new EmptyBorder(0, 14, 0, 8));
            field = new HintField(hint);

            JLabel icon = new JLabel(Icons.get("search", 18, Theme.MUTED));
            add(icon, BorderLayout.WEST);
            add(field, BorderLayout.CENTER);

            clear = new JButton() {
                @Override protected void paintComponent(Graphics g) {
                    Graphics2D g2 = (Graphics2D) g.create();
                    aa(g2);
                    if (getModel().isRollover()) {
                        g2.setColor(new Color(0xE9EDF3));
                        g2.fillOval(0, 0, getWidth() - 1, getHeight() - 1);
                    }
                    Icons.get("close", 14, Theme.MUTED).paintIcon(this, g2, (getWidth() - 14) / 2, (getHeight() - 14) / 2);
                    g2.dispose();
                }
            };
            clear.setPreferredSize(new Dimension(28, 28));
            clear.setBorderPainted(false);
            clear.setContentAreaFilled(false);
            clear.setFocusPainted(false);
            clear.setOpaque(false);
            clear.setRolloverEnabled(true);
            clear.setToolTipText("Clear search");
            clear.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            clear.setVisible(false);
            JPanel east = new JPanel(new GridBagLayout());
            east.setOpaque(false);
            east.add(clear);
            add(east, BorderLayout.EAST);

            debounce = new javax.swing.Timer(150, e -> fire());
            debounce.setRepeats(false);
            field.getDocument().addDocumentListener(new DocumentListener() {
                @Override public void insertUpdate(DocumentEvent e) { changed(); }
                @Override public void removeUpdate(DocumentEvent e) { changed(); }
                @Override public void changedUpdate(DocumentEvent e) { changed(); }
            });
            field.addFocusListener(new FocusAdapter() {
                @Override public void focusGained(FocusEvent e) { repaint(); }
                @Override public void focusLost(FocusEvent e) { repaint(); }
            });
            clear.addActionListener(e -> reset());
            field.registerKeyboardAction(e -> reset(), KeyStroke.getKeyStroke("ESCAPE"), JComponent.WHEN_FOCUSED);
        }

        private void changed() {
            clear.setVisible(!field.getText().isEmpty());
            debounce.restart();
        }

        private void fire() {
            debounce.stop();
            onChange.accept(getText());
        }

        /** Clears the box, shows everything again and keeps the cursor in the box. */
        void reset() {
            field.setText("");
            field.requestFocusInWindow();
            fire();
        }

        String getText() { return field.getText().trim(); }

        @Override public Dimension getPreferredSize() {
            Dimension d = super.getPreferredSize();
            d.height = 46;
            return d;
        }

        @Override protected void paintComponent(Graphics g) {
            paintBox(this, g, field.isFocusOwner(), 12);
            super.paintComponent(g);
        }
    }
}
