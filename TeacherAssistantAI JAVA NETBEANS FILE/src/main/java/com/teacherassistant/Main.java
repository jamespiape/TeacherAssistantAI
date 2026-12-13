package com.teacherassistant;

import javax.swing.*;
import java.awt.Font;

public class Main {
    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            try { UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName()); }
            catch (Exception ignored) { }
            // dialogs (messages, file chooser) use the same font family
            Font f = Theme.font(Font.PLAIN, 13);
            for (String k : new String[]{"OptionPane.messageFont", "OptionPane.buttonFont", "Label.font", "Button.font"})
                UIManager.put(k, f);
            try {
                Database.initialize();
                AuditService audit = new AuditService();
                if (Database.lastMigration != null)
                    audit.log(null, "", AuditService.SYSTEM, "Database upgraded", "DATABASE", null, Database.databasePath(), Database.lastMigration, AuditService.OK);
                audit.log(null, "", AuditService.SYSTEM, "Application started", "APPLICATION", null, "Teacher Assistant AI",
                        "Java " + System.getProperty("java.version") + " on " + System.getProperty("os.name"), AuditService.OK);
                Runtime.getRuntime().addShutdownHook(new Thread(() ->
                        audit.log(null, "", AuditService.SYSTEM, "Application closed", "APPLICATION", null, "Teacher Assistant AI", "Normal shutdown", AuditService.OK)));
                new LoginFrame().setVisible(true);
            } catch (Exception e) {
                e.printStackTrace();
                JOptionPane.showMessageDialog(null, "Could not start application:\n" + e.getMessage(), "Startup Error", JOptionPane.ERROR_MESSAGE);
            }
        });
    }
}
