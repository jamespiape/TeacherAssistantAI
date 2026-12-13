package com.teacherassistant;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;

final class SettingsPage extends JPanel {
    SettingsPage(DashboardFrame.Shell shell) {
        setLayout(new BorderLayout(0, 24));
        setBackground(Theme.BG);
        setBorder(new EmptyBorder(30, 36, 30, 36));
        add(UI.pageHeader("Workspace", "Settings & profile", "Your account, AI engine, and local data.", null), BorderLayout.NORTH);

        JPanel col = new UI.ScrollPanel(new BorderLayout());
        JPanel stack = new JPanel(new GridLayout(0, 1, 0, 16));
        stack.setOpaque(false);

        UI.Card profile = card("Profile");
        profile.add(kv("Name", shell.user().fullName()));
        profile.add(kv("Email", shell.user().email()));
        UI.Btn out = new UI.Btn("Sign out", null, UI.Btn.Style.SECONDARY);
        out.addActionListener(e -> shell.logout());
        profile.add(wrap(out));
        stack.add(profile);

        UI.Card ai = card("AI engine (Ollama)");
        ai.add(kv("Server", "http://localhost:11434"));
        ai.add(kv("Model", shell.ai().getModel() + "  (change it in the AI assistant page)"));
        UI.Btn check = new UI.Btn("Check connection", "refresh", UI.Btn.Style.SECONDARY);
        check.addActionListener(e -> shell.checkOllama());
        ai.add(wrap(check));
        stack.add(ai);

        UI.Card notif = card("Notifications");
        int uid = shell.user().id();
        JCheckBox popup = UI.check("Show pop-up reminders for calendar events", shell.notifications().flag(uid, "notify_popup", true));
        JCheckBox sound = UI.check("Play a sound with pop-ups", shell.notifications().flag(uid, "notify_sound", true));
        popup.addActionListener(e -> { try { shell.notifications().setFlag(uid, "notify_popup", popup.isSelected()); } catch (Exception ex) { ex.printStackTrace(); } sound.setEnabled(popup.isSelected()); });
        sound.addActionListener(e -> { try { shell.notifications().setFlag(uid, "notify_sound", sound.isSelected()); } catch (Exception ex) { ex.printStackTrace(); } });
        sound.setEnabled(popup.isSelected());
        notif.add(kv("Reminders", "Set a reminder on each event in the Academic calendar. They show here and in the bell."));
        notif.add(popup);
        notif.add(sound);
        UI.Btn test = new UI.Btn("Send test notification", "bell", UI.Btn.Style.SECONDARY);
        test.addActionListener(e -> {
            Toast.show("Test reminder", "This is how event reminders will look.", null);
            if (sound.isSelected() && popup.isSelected()) Toolkit.getDefaultToolkit().beep();
        });
        notif.add(wrap(test));
        stack.add(notif);

        UI.Card about = card("About & disclaimer");
        about.add(UI.label("<html><body style='width:760px'>" + Disclaimer.APP_TEXT.replace("\n\n", "<br><br>").replace("\n", "<br>") + "</body></html>", Font.PLAIN, 13, Theme.INK));
        stack.add(about);

        UI.Card data = card("Local data");
        data.add(kv("Database", Database.databasePath()));
        data.add(kv("Privacy", "Documents are stored only on this computer. Avoid entering personal student information."));
        stack.add(data);

        col.add(stack, BorderLayout.NORTH);
        add(UI.scroll(col), BorderLayout.CENTER);
    }

    private static UI.Card card(String title) {
        UI.Card c = new UI.Card(new GridLayout(0, 1, 0, 10));
        c.setBorder(new EmptyBorder(20, 24, 20, 24));
        c.add(UI.label(title, Font.BOLD, 17, Theme.INK));
        return c;
    }

    private static JComponent kv(String k, String v) {
        JPanel p = new JPanel(new BorderLayout(16, 0));
        p.setOpaque(false);
        JLabel l = UI.muted(k, 13);
        l.setPreferredSize(new Dimension(90, 20));
        p.add(l, BorderLayout.WEST);
        p.add(UI.label(v, Font.PLAIN, 13, Theme.INK), BorderLayout.CENTER);
        return p;
    }

    private static JComponent wrap(JComponent c) {
        JPanel p = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 4));
        p.setOpaque(false);
        p.add(c);
        return p;
    }
}
