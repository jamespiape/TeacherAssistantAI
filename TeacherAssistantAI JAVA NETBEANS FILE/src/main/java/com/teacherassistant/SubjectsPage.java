package com.teacherassistant;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableRowSorter;
import java.awt.*;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.List;

/** Subjects table built from the saved records, with live search. */
final class SubjectsPage extends JPanel implements DashboardFrame.Refreshable {

    private record Row(String name, String grades, int lessons, int syllabi, int assessments, String last, String haystack) {}

    private static final String[] COLUMNS = {"Subject", "Grade / level", "Lesson plans", "Syllabi", "Assessments", "Last activity"};

    private final DashboardFrame.Shell shell;
    private final List<Row> rows = new ArrayList<>();
    private final UI.SearchBar searchBar;
    private final JLabel countLabel = UI.muted("", 13);
    private final JTable table = new JTable();
    private final CardLayout switcher = new CardLayout();
    private final JPanel switchHost = new JPanel(switcher);
    private final JLabel emptyTitle = UI.label("", Font.BOLD, 18, Theme.INK);
    private final JLabel emptyHint = UI.muted("", 13);
    private final UI.Btn clearBtn = new UI.Btn("Clear search", "close", UI.Btn.Style.SECONDARY);
    private final UI.Btn deleteBtn = new UI.Btn("Delete subject", "trash", UI.Btn.Style.SECONDARY);
    private final List<Row> shownRows = new ArrayList<>();
    private List<DocumentService.Document> allDocs = List.of();
    private String query = "";

    SubjectsPage(DashboardFrame.Shell shell) {
        this.shell = shell;
        setLayout(new BorderLayout(0, 20));
        setBackground(Theme.BG);
        setBorder(new EmptyBorder(30, 36, 26, 36));
        add(UI.pageHeader("Workspace", "Your subjects", "Everything you have prepared, grouped by subject.", null), BorderLayout.NORTH);

        JPanel center = new JPanel(new BorderLayout(0, 16));
        center.setOpaque(false);

        searchBar = new UI.SearchBar("Search by subject, grade level, topic, or document\u2026", q -> {
            query = q;
            applyFilter();
        });
        searchBar.setPreferredSize(new Dimension(520, 46));
        JPanel toolbar = new JPanel(new BorderLayout());
        toolbar.setOpaque(false);
        toolbar.add(searchBar, BorderLayout.WEST);
        JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 14, 3));
        right.setOpaque(false);
        right.add(countLabel);
        right.add(deleteBtn);
        toolbar.add(right, BorderLayout.EAST);
        center.add(toolbar, BorderLayout.NORTH);

        UI.Card card = new UI.Card(new BorderLayout());
        card.setBorder(new EmptyBorder(8, 14, 8, 14));
        UI.table(table);
        switchHost.setOpaque(false);
        switchHost.add(UI.scroll(table), "table");
        switchHost.add(emptyPanel(), "empty");
        card.add(switchHost, BorderLayout.CENTER);
        center.add(card, BorderLayout.CENTER);
        add(center, BorderLayout.CENTER);

        clearBtn.addActionListener(e -> searchBar.reset());
        deleteBtn.addActionListener(e -> deleteSelectedSubject());
        JPopupMenu menu = new JPopupMenu();
        JMenuItem miDel = new JMenuItem("Delete subject");
        miDel.addActionListener(e -> deleteSelectedSubject());
        menu.add(miDel);
        table.addMouseListener(new java.awt.event.MouseAdapter() {
            @Override public void mousePressed(java.awt.event.MouseEvent e) { popup(e); }
            @Override public void mouseReleased(java.awt.event.MouseEvent e) { popup(e); }
            private void popup(java.awt.event.MouseEvent e) {
                if (!e.isPopupTrigger()) return;
                int row = table.rowAtPoint(e.getPoint());
                if (row < 0) return;
                table.setRowSelectionInterval(row, row);
                menu.show(table, e.getX(), e.getY());
            }
        });
        table.getInputMap(JComponent.WHEN_FOCUSED).put(KeyStroke.getKeyStroke("DELETE"), "deleteSubject");
        table.getActionMap().put("deleteSubject", new AbstractAction() {
            @Override public void actionPerformed(java.awt.event.ActionEvent e) { deleteSelectedSubject(); }
        });
        refresh();
    }

    private JComponent emptyPanel() {
        JPanel p = new JPanel(new GridBagLayout());
        p.setOpaque(false);
        JPanel col = new JPanel();
        col.setOpaque(false);
        col.setLayout(new BoxLayout(col, BoxLayout.Y_AXIS));
        JLabel ic = new JLabel(Icons.get("search", 40, Theme.MUTED));
        ic.setAlignmentX(CENTER_ALIGNMENT);
        emptyTitle.setAlignmentX(CENTER_ALIGNMENT);
        emptyHint.setAlignmentX(CENTER_ALIGNMENT);
        clearBtn.setAlignmentX(CENTER_ALIGNMENT);
        col.add(ic); col.add(Box.createVerticalStrut(14)); col.add(emptyTitle);
        col.add(Box.createVerticalStrut(6)); col.add(emptyHint);
        col.add(Box.createVerticalStrut(18)); col.add(clearBtn);
        p.add(col);
        return p;
    }

    @Override public void refresh() {
        List<DocumentService.Document> all;
        try { all = shell.docs().list(shell.user().id()); } catch (Exception e) { all = List.of(); }
        allDocs = all;

        class Acc {
            String name; int l, s, a; String last = "";
            final TreeSet<String> grades = new TreeSet<>();
            final StringBuilder extra = new StringBuilder();
        }
        Map<String, Acc> map = new TreeMap<>();
        for (DocumentService.Document d : all) {
            if (d.subject() == null || d.subject().isBlank()) continue;
            Acc a = map.computeIfAbsent(d.subject().trim().toLowerCase(), k -> new Acc());
            if (a.name == null) a.name = d.subject().trim();
            switch (d.type()) { case "SYLLABUS" -> a.s++; case "ASSESSMENT" -> a.a++; default -> a.l++; }
            if (d.gradeLevel() != null && !d.gradeLevel().isBlank()) a.grades.add(d.gradeLevel().trim());
            String day = d.createdAt() == null ? "" : d.createdAt().substring(0, Math.min(10, d.createdAt().length()));
            if (day.compareTo(a.last) > 0) a.last = day;
            a.extra.append(' ').append(d.title()).append(' ').append(d.topic() == null ? "" : d.topic());
        }
        DateTimeFormatter f = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH);
        rows.clear();
        for (Acc a : map.values()) {
            String grades = String.join(", ", a.grades);
            String types = (a.l > 0 ? " lesson plan" : "") + (a.s > 0 ? " syllabus syllabi" : "") + (a.a > 0 ? " assessment" : "");
            String last = a.last.isEmpty() ? "" : DashboardPage.dateOf(a.last).format(f);
            rows.add(new Row(a.name, grades, a.l, a.s, a.a, last, (a.name + " " + grades + types + a.extra).toLowerCase()));
        }
        applyFilter();
    }

    /** Re-filters the table from the current search text (called on every keystroke and after refresh). */
    private void applyFilter() {
        String[] tokens = query.isBlank() ? new String[0] : query.toLowerCase().split("\\s+");
        DefaultTableModel m = new DefaultTableModel(COLUMNS, 0) {
            @Override public boolean isCellEditable(int r, int c) { return false; }
            @Override public Class<?> getColumnClass(int c) { return c >= 2 && c <= 4 ? Integer.class : String.class; }
        };
        shownRows.clear();
        for (Row r : rows) {
            boolean ok = true;
            for (String t : tokens) if (!r.haystack().contains(t)) { ok = false; break; }
            if (ok) {
                m.addRow(new Object[]{r.name(), r.grades(), r.lessons(), r.syllabi(), r.assessments(), r.last()});
                shownRows.add(r);
            }
        }
        table.setModel(m);
        TableRowSorter<DefaultTableModel> sorter = new TableRowSorter<>(m);
        sorter.setSortable(5, false);
        table.setRowSorter(sorter);
        if (table.getColumnModel().getColumnCount() == COLUMNS.length) {
            table.getColumnModel().getColumn(0).setPreferredWidth(260);
            table.getColumnModel().getColumn(1).setPreferredWidth(200);
            for (int c = 2; c <= 4; c++) table.getColumnModel().getColumn(c).setPreferredWidth(110);
            table.getColumnModel().getColumn(5).setPreferredWidth(140);
        }

        int shown = m.getRowCount(), total = rows.size();
        deleteBtn.setEnabled(shown > 0);
        if (tokens.length == 0) countLabel.setText(total + " subject" + (total == 1 ? "" : "s"));
        else countLabel.setText(shown + " of " + total + " subject" + (total == 1 ? "" : "s"));

        if (shown > 0) {
            switcher.show(switchHost, "table");
        } else if (total == 0) {
            emptyTitle.setText("No subjects yet");
            emptyHint.setText("Subjects appear here after you save a lesson plan, syllabus, or assessment.");
            clearBtn.setVisible(false);
            switcher.show(switchHost, "empty");
        } else {
            String shownQ = query.length() > 50 ? query.substring(0, 50) + "\u2026" : query;
            emptyTitle.setText("No subjects found");
            emptyHint.setText("Nothing matches \u201C" + shownQ + "\u201D. Try a different keyword or check the spelling.");
            clearBtn.setVisible(true);
            switcher.show(switchHost, "empty");
        }
    }

    /** Deletes the selected subject by deleting every document saved under it (after a clear warning). */
    private void deleteSelectedSubject() {
        int row = table.getSelectedRow();
        if (row < 0) { JOptionPane.showMessageDialog(this, "Select a subject first."); return; }
        int idx = table.convertRowIndexToModel(row);
        if (idx < 0 || idx >= shownRows.size()) return;
        Row r = shownRows.get(idx);

        List<DocumentService.Document> targets = new ArrayList<>();
        for (DocumentService.Document d : allDocs)
            if (d.subject() != null && d.subject().trim().equalsIgnoreCase(r.name())) targets.add(d);
        if (targets.isEmpty()) { refresh(); return; }

        List<String> parts = new ArrayList<>();
        if (r.lessons() > 0) parts.add(r.lessons() + " lesson plan" + (r.lessons() > 1 ? "s" : ""));
        if (r.syllabi() > 0) parts.add(r.syllabi() + " syllab" + (r.syllabi() > 1 ? "i" : "us"));
        if (r.assessments() > 0) parts.add(r.assessments() + " assessment" + (r.assessments() > 1 ? "s" : ""));
        String msg = "Delete the subject \u201C" + r.name() + "\u201D?\n\n"
                + "This permanently deletes all " + targets.size() + " document" + (targets.size() > 1 ? "s" : "")
                + " saved under it (" + String.join(", ", parts) + ").\n"
                + "Teaching materials and calendar events are kept, but their links to these documents are removed.\n\n"
                + "This cannot be undone.";
        Object[] options = {"Delete subject", "Cancel"};
        int choice = JOptionPane.showOptionDialog(this, msg, "Delete subject", JOptionPane.DEFAULT_OPTION,
                JOptionPane.WARNING_MESSAGE, null, options, options[1]);
        if (choice != 0) return;

        try {
            List<Integer> ids = new ArrayList<>();
            for (DocumentService.Document d : targets) ids.add(d.id());
            shell.docs().deleteMany(shell.user().id(), ids);
            for (DocumentService.Document d : targets)
                shell.audit().log(shell.user(), AuditService.DELETE, DashboardPage.typeName(d.type()) + " deleted", d.type(), d.id(), d.title(),
                        "deleted together with the subject \u2018" + r.name() + "\u2019");
            shell.audit().log(shell.user(), AuditService.DELETE, "Subject deleted", "SUBJECT", null, r.name(),
                    targets.size() + " document" + (targets.size() > 1 ? "s" : "") + " deleted (" + String.join(", ", parts) + ")");
            shell.dataChanged();
        } catch (Exception ex) {
            Throwable t = ex.getCause() != null ? ex.getCause() : ex;
            JOptionPane.showMessageDialog(this, t.getMessage() == null ? t.toString() : t.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
        }
    }
}
