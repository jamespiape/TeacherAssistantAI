package com.teacherassistant;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;

/** Friendly "coming soon" page for sections that are not built yet. */
final class PlaceholderPage extends JPanel {
    PlaceholderPage(DashboardFrame.Shell shell, String icon, String title, String sub, String message) {
        setLayout(new BorderLayout(0, 24));
        setBackground(Theme.BG);
        setBorder(new EmptyBorder(30, 36, 30, 36));
        add(UI.pageHeader("Workspace", title, sub, null), BorderLayout.NORTH);

        UI.Card card = new UI.Card(new GridBagLayout());
        JPanel col = new JPanel();
        col.setOpaque(false);
        col.setLayout(new BoxLayout(col, BoxLayout.Y_AXIS));
        JLabel ic = new JLabel(Icons.get(icon, 40, Theme.MUTED));
        ic.setAlignmentX(CENTER_ALIGNMENT);
        JLabel msg = UI.label(message, Font.BOLD, 16, Theme.INK);
        msg.setAlignmentX(CENTER_ALIGNMENT);
        JLabel hint = UI.muted("In the meantime, you can create lesson plans, syllabi, and assessments.", 13);
        hint.setAlignmentX(CENTER_ALIGNMENT);
        UI.Btn back = new UI.Btn("Go to dashboard", "dashboard", UI.Btn.Style.PRIMARY);
        back.setAlignmentX(CENTER_ALIGNMENT);
        back.addActionListener(e -> shell.go("dashboard"));
        col.add(ic); col.add(Box.createVerticalStrut(14)); col.add(msg);
        col.add(Box.createVerticalStrut(6)); col.add(hint);
        col.add(Box.createVerticalStrut(18)); col.add(back);
        card.add(col);
        add(card, BorderLayout.CENTER);
    }
}
