package com.teacherassistant;

import javax.swing.*;
import java.awt.*;
import java.util.LinkedHashMap;
import java.util.Map;

/** Editor for the institution/program details that appear in every syllabus (vision, mission, outcomes, policies, signatories...). */
final class SyllabusProfileDialog {
    private SyllabusProfileDialog() {}

    static Map<String, String> load(SettingsService settings, int userId) {
        Map<String, String> m = SyllabusDefaults.profile();
        for (Map.Entry<String, String> e : m.entrySet()) e.setValue(settings.get(userId, "profile_" + e.getKey(), e.getValue()));
        return m;
    }

    /** Shows the editor. Returns true if the profile was saved. */
    static boolean open(Window owner, DashboardFrame.Shell shell) {
        int uid = shell.user().id();
        Map<String, String> cur = load(shell.settings(), uid);
        Map<String, JTextComponent_> boxes = new LinkedHashMap<>();
        FormDialog dlg = new FormDialog(owner, "Institution profile",
                "These details are printed in every syllabus. Save them once and reuse them.", "Save profile");

        UI.Btn reset = new UI.Btn("Reset all fields to the sample", "refresh", UI.Btn.Style.SECONDARY).compact();
        JPanel resetRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        resetRow.setOpaque(false);
        resetRow.add(reset);
        dlg.add(resetRow);

        field(dlg, boxes, cur, "institution", "Institution name");
        field(dlg, boxes, cur, "address", "Address");
        field(dlg, boxes, cur, "college", "College / department");
        logo(dlg, boxes, cur, "logo_left", "Left logo (optional image: PNG or JPG)");
        logo(dlg, boxes, cur, "logo_right", "Right logo (optional image: PNG or JPG)");
        area(dlg, boxes, cur, "vision", "Vision", 3, null);
        area(dlg, boxes, cur, "mission", "Mission", 4, null);
        area(dlg, boxes, cur, "values", "Core values (one per line)", 4, null);
        area(dlg, boxes, cur, "peo", "Program educational objectives / institutional outcomes", 6, null);
        area(dlg, boxes, cur, "program_outcomes", "Program outcomes and indicators", 10,
                "Write each outcome on its own line. The lines that start with \u2022 under it are its indicators.");
        area(dlg, boxes, cur, "policies", "Course policies and inclusivity", 7, "One policy per line, written like \"Attendance: ...\".");
        area(dlg, boxes, cur, "grading", "Grading system", 4,
                "A table: | Heading | Heading | on the first line, |---|---| on the second, then rows. Use // for a new line inside a cell.");
        area(dlg, boxes, cur, "measures", "Course assessment measures", 4, null);
        area(dlg, boxes, cur, "cqi", "Continuous quality improvement measures", 4, null);
        dlg.add(FormDialog.pair(UI.group("Prepared by", box(boxes, cur, "prep_name")), UI.group("Position", box(boxes, cur, "prep_title"))));
        dlg.add(FormDialog.pair(UI.group("Reviewed by", box(boxes, cur, "rev_name")), UI.group("Position", box(boxes, cur, "rev_title"))));
        dlg.add(FormDialog.pair(UI.group("Noted by", box(boxes, cur, "noted_name")), UI.group("Position", box(boxes, cur, "noted_title"))));

        reset.addActionListener(e -> {
            if (JOptionPane.showConfirmDialog(dlg, "Replace everything in this window with the sample profile?\nNothing is saved until you press Save profile.",
                    "Reset to sample", JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) return;
            Map<String, String> d = SyllabusDefaults.profile();
            for (Map.Entry<String, JTextComponent_> en : boxes.entrySet()) en.getValue().c.setText(d.get(en.getKey()));
        });

        dlg.onSave(() -> {
            try {
                StringBuilder changed = new StringBuilder();
                for (Map.Entry<String, JTextComponent_> en : boxes.entrySet()) {
                    String now = en.getValue().c.getText().strip();
                    if (!now.equals(cur.get(en.getKey()).strip())) { if (changed.length() > 0) changed.append(", "); changed.append(en.getKey()); }
                    shell.settings().set(uid, "profile_" + en.getKey(), now);
                }
                shell.audit().log(shell.user(), AuditService.ADMIN, "Syllabus profile updated", "SETTING", null, "Institution profile",
                        changed.length() == 0 ? "saved without changes" : "changed: " + changed);
                return null;
            } catch (Exception ex) {
                return ex.getMessage() == null ? ex.toString() : ex.getMessage();
            }
        });
        return dlg.open(720);
    }

    /** Small holder so the map can hold fields and text areas alike. */
    private static final class JTextComponent_ {
        final javax.swing.text.JTextComponent c;
        JTextComponent_(javax.swing.text.JTextComponent c) { this.c = c; }
    }

    private static JComponent box(Map<String, JTextComponent_> boxes, Map<String, String> cur, String key) {
        UI.Field f = new UI.Field(cur.get(key));
        boxes.put(key, new JTextComponent_(f));
        return f;
    }

    private static void field(FormDialog d, Map<String, JTextComponent_> boxes, Map<String, String> cur, String key, String label) {
        d.add(UI.group(label, box(boxes, cur, key)));
    }

    private static void area(FormDialog d, Map<String, JTextComponent_> boxes, Map<String, String> cur, String key, String label, int rows, String hint) {
        JTextArea a = new JTextArea(cur.get(key));
        boxes.put(key, new JTextComponent_(a));
        JComponent body = UI.areaBox(a, rows);
        if (hint != null) {
            JPanel w = new JPanel(new BorderLayout(0, 4));
            w.setOpaque(false);
            w.add(body, BorderLayout.CENTER);
            w.add(UI.muted("<html><body style='width:560px'>" + hint + "</body></html>", 12), BorderLayout.SOUTH);
            body = w;
        }
        d.add(UI.group(label, body));
    }

    private static void logo(FormDialog d, Map<String, JTextComponent_> boxes, Map<String, String> cur, String key, String label) {
        UI.Field path = new UI.Field(cur.get(key));
        boxes.put(key, new JTextComponent_(path));
        UI.Btn browse = new UI.Btn("Browse\u2026", "folder", UI.Btn.Style.SECONDARY);
        UI.Btn clear = new UI.Btn("", "close", UI.Btn.Style.SECONDARY);
        browse.addActionListener(e -> {
            JFileChooser fc = new JFileChooser();
            fc.setFileFilter(new javax.swing.filechooser.FileNameExtensionFilter("Images (PNG, JPG)", "png", "jpg", "jpeg"));
            if (fc.showOpenDialog(d) == JFileChooser.APPROVE_OPTION) path.setText(fc.getSelectedFile().getPath());
        });
        clear.addActionListener(e -> path.setText(""));
        JPanel row = new JPanel(new BorderLayout(8, 0));
        row.setOpaque(false);
        JPanel btns = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        btns.setOpaque(false);
        btns.add(browse);
        btns.add(clear);
        row.add(path, BorderLayout.CENTER);
        row.add(btns, BorderLayout.EAST);
        d.add(UI.group(label, row));
    }
}
