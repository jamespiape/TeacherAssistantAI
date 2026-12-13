package com.teacherassistant;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableRowSorter;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Teaching materials: upload files, link them to lesson plans, search, open, delete. */
final class MaterialsPage extends JPanel implements DashboardFrame.Refreshable {
    private static final String[] COLUMNS = {"Title", "Subject", "Grade / level", "Type", "File", "Linked to", "Added"};

    private final DashboardFrame.Shell shell;
    private final List<MaterialService.Material> all = new ArrayList<>();
    private final List<MaterialService.Material> shown = new ArrayList<>();
    private final UI.SearchBar searchBar;
    private final JLabel countLabel = UI.muted("", 13);
    private final JTable table = new JTable();
    private final CardLayout switcher = new CardLayout();
    private final JPanel switchHost = new JPanel(switcher);
    private final JLabel emptyTitle = UI.label("", Font.BOLD, 18, Theme.INK);
    private final JLabel emptyHint = UI.muted("", 13);
    private final UI.Btn emptyBtn = new UI.Btn("", null, UI.Btn.Style.SECONDARY);
    private final UI.Btn openBtn = new UI.Btn("Open file", "folder", UI.Btn.Style.PRIMARY).compact();
    private final UI.Btn linkBtn = new UI.Btn("Linked document", "lesson", UI.Btn.Style.SECONDARY).compact();
    private final UI.Btn editBtn = new UI.Btn("Edit", "edit", UI.Btn.Style.SECONDARY).compact();
    private final UI.Btn delBtn = new UI.Btn("Delete", "trash", UI.Btn.Style.SECONDARY).compact();
    private String query = "";

    MaterialsPage(DashboardFrame.Shell shell) {
        this.shell = shell;
        setLayout(new BorderLayout(0, 20));
        setBackground(Theme.BG);
        setBorder(new EmptyBorder(30, 36, 26, 36));

        UI.Btn add = new UI.Btn("Add material", "plus", UI.Btn.Style.PRIMARY);
        add.addActionListener(e -> showDialog(null));
        add(UI.pageHeader("Workspace", "Teaching materials",
                "Keep slides, worksheets, and handouts together with the lessons that use them.", add), BorderLayout.NORTH);

        JPanel center = new JPanel(new BorderLayout(0, 16));
        center.setOpaque(false);
        searchBar = new UI.SearchBar("Search by title, subject, grade level, type, or file name\u2026", q -> { query = q; applyFilter(); });
        searchBar.setPreferredSize(new Dimension(520, 46));
        JPanel toolbar = new JPanel(new BorderLayout());
        toolbar.setOpaque(false);
        toolbar.add(searchBar, BorderLayout.WEST);
        toolbar.add(countLabel, BorderLayout.EAST);
        center.add(toolbar, BorderLayout.NORTH);

        UI.Card card = new UI.Card(new BorderLayout(0, 8));
        card.setBorder(new EmptyBorder(14, 14, 8, 14));
        JPanel actions = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        actions.setOpaque(false);
        actions.add(openBtn); actions.add(linkBtn); actions.add(editBtn); actions.add(delBtn);
        card.add(actions, BorderLayout.NORTH);

        UI.table(table);
        switchHost.setOpaque(false);
        switchHost.add(UI.scroll(table), "table");
        switchHost.add(emptyPanel(), "empty");
        card.add(switchHost, BorderLayout.CENTER);
        center.add(card, BorderLayout.CENTER);
        add(center, BorderLayout.CENTER);

        openBtn.addActionListener(e -> openFile());
        linkBtn.addActionListener(e -> openLinked());
        editBtn.addActionListener(e -> { MaterialService.Material m = selected(); if (m != null) showDialog(m); });
        delBtn.addActionListener(e -> deleteSelected());
        emptyBtn.addActionListener(e -> { if (all.isEmpty()) showDialog(null); else searchBar.reset(); });
        table.addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) { if (e.getClickCount() == 2) openFile(); }
        });
        refresh();
    }

    private JComponent emptyPanel() {
        JPanel p = new JPanel(new GridBagLayout());
        p.setOpaque(false);
        JPanel col = new JPanel();
        col.setOpaque(false);
        col.setLayout(new BoxLayout(col, BoxLayout.Y_AXIS));
        JLabel ic = new JLabel(Icons.get("folder", 40, Theme.MUTED));
        ic.setAlignmentX(CENTER_ALIGNMENT);
        emptyTitle.setAlignmentX(CENTER_ALIGNMENT);
        emptyHint.setAlignmentX(CENTER_ALIGNMENT);
        emptyBtn.setAlignmentX(CENTER_ALIGNMENT);
        col.add(ic); col.add(Box.createVerticalStrut(14)); col.add(emptyTitle);
        col.add(Box.createVerticalStrut(6)); col.add(emptyHint);
        col.add(Box.createVerticalStrut(18)); col.add(emptyBtn);
        p.add(col);
        return p;
    }

    @Override public void refresh() {
        all.clear();
        try { all.addAll(shell.materials().list(shell.user().id())); } catch (Exception e) { error(e); }
        applyFilter();
    }

    private void applyFilter() {
        String[] tokens = query.isBlank() ? new String[0] : query.toLowerCase().split("\\s+");
        DateTimeFormatter f = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH);
        DefaultTableModel m = new DefaultTableModel(COLUMNS, 0) {
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };
        shown.clear();
        for (MaterialService.Material x : all) {
            String hay = (x.title() + " " + x.subject() + " " + x.gradeLevel() + " " + x.kind() + " " + x.fileName() + " "
                    + (x.documentTitle() == null ? "" : x.documentTitle())).toLowerCase();
            boolean ok = true;
            for (String t : tokens) if (!hay.contains(t)) { ok = false; break; }
            if (!ok) continue;
            shown.add(x);
            m.addRow(new Object[]{x.title(), x.subject(), x.gradeLevel(), x.kind(), x.fileName(),
                    x.documentTitle() == null ? "" : x.documentTitle(), DashboardPage.dateOf(x.createdAt()).format(f)});
        }
        table.setModel(m);
        TableRowSorter<DefaultTableModel> sorter = new TableRowSorter<>(m);
        sorter.setSortable(6, false);
        table.setRowSorter(sorter);
        if (table.getColumnModel().getColumnCount() == COLUMNS.length) {
            int[] w = {230, 140, 110, 130, 190, 190, 115};
            for (int i = 0; i < w.length; i++) table.getColumnModel().getColumn(i).setPreferredWidth(w[i]);
        }
        int total = all.size();
        countLabel.setText(tokens.length == 0 ? total + " material" + (total == 1 ? "" : "s")
                : shown.size() + " of " + total + " material" + (total == 1 ? "" : "s"));
        boolean has = !shown.isEmpty();
        for (UI.Btn b : new UI.Btn[]{openBtn, linkBtn, editBtn, delBtn}) b.setEnabled(has);

        if (has) {
            switcher.show(switchHost, "table");
        } else if (total == 0) {
            emptyTitle.setText("No teaching materials yet");
            emptyHint.setText("Add slides, worksheets, or handouts and link them to your lesson plans.");
            emptyBtn.setText("Add material");
            emptyBtn.setIconName("plus");
            switcher.show(switchHost, "empty");
        } else {
            String q = query.length() > 50 ? query.substring(0, 50) + "\u2026" : query;
            emptyTitle.setText("No materials found");
            emptyHint.setText("Nothing matches \u201C" + q + "\u201D. Try a different keyword or check the spelling.");
            emptyBtn.setText("Clear search");
            emptyBtn.setIconName("close");
            switcher.show(switchHost, "empty");
        }
    }

    private MaterialService.Material selected() {
        int row = table.getSelectedRow();
        if (row < 0) { JOptionPane.showMessageDialog(this, "Select a material first."); return null; }
        int idx = table.convertRowIndexToModel(row);
        return idx >= 0 && idx < shown.size() ? shown.get(idx) : null;
    }

    private void openFile() {
        MaterialService.Material m = selected();
        if (m == null) return;
        File f = new File(m.storedPath());
        if (!f.isFile()) {
            JOptionPane.showMessageDialog(this, "The file could not be found:\n" + m.storedPath() + "\nIt may have been moved or deleted.", "File missing", JOptionPane.WARNING_MESSAGE);
            return;
        }
        try {
            if (!Desktop.isDesktopSupported() || !Desktop.getDesktop().isSupported(Desktop.Action.OPEN)) {
                JOptionPane.showMessageDialog(this, "Opening files is not supported here. The file is saved at:\n" + m.storedPath());
                return;
            }
            Desktop.getDesktop().open(f);
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, "No program is set up to open this file type.\n" + m.storedPath(), "Cannot open", JOptionPane.INFORMATION_MESSAGE);
        }
    }

    private void openLinked() {
        MaterialService.Material m = selected();
        if (m == null) return;
        if (m.documentId() == null) {
            JOptionPane.showMessageDialog(this, "This material is not linked to a lesson plan, syllabus, or assessment.\nUse Edit to link one.");
            return;
        }
        try {
            DocumentService.Document d = shell.docs().get(shell.user().id(), m.documentId());
            if (d != null) shell.open(d);
        } catch (Exception ex) { error(ex); }
    }

    private void deleteSelected() {
        MaterialService.Material m = selected();
        if (m == null) return;
        if (JOptionPane.showConfirmDialog(this, "Delete \u201C" + m.title() + "\u201D and its stored file permanently?", "Confirm delete", JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) return;
        try {
            shell.materials().delete(shell.user().id(), m.id());
            shell.audit().log(shell.user(), AuditService.DELETE, "Material deleted", "MATERIAL", m.id(), m.title(),
                    "file removed: " + m.fileName() + "; type: " + m.kind());
            shell.dataChanged();
        } catch (Exception ex) { error(ex); }
    }

    // ------------------------------------------------------------ add / edit

    private void showDialog(MaterialService.Material existing) {
        List<DocumentService.Document> docs;
        try { docs = shell.docs().list(shell.user().id()); } catch (Exception e) { docs = List.of(); }
        boolean adding = existing == null;
        FormDialog dlg = new FormDialog(SwingUtilities.getWindowAncestor(this),
                adding ? "Add teaching material" : "Edit material",
                adding ? "Choose a file. A copy is kept in your workspace." : "Update the details or change the linked document.",
                adding ? "Add material" : "Save changes");

        final Path[] chosen = {null};
        UI.Field title = new UI.Field(adding ? "" : existing.title());
        UI.Field subject = new UI.Field(adding ? "" : existing.subject());
        UI.Field grade = new UI.Field(adding ? "" : existing.gradeLevel());
        UI.Combo kind = new UI.Combo(MaterialService.KINDS);
        if (!adding) kind.setSelectedItem(existing.kind());

        String[] items = new String[docs.size() + 1];
        items[0] = "None";
        for (int i = 0; i < docs.size(); i++) items[i + 1] = DashboardPage.typeName(docs.get(i).type()) + " \u2013 " + docs.get(i).title();
        UI.Combo link = new UI.Combo(items);
        if (!adding && existing.documentId() != null)
            for (int i = 0; i < docs.size(); i++) if (docs.get(i).id() == existing.documentId()) link.setSelectedIndex(i + 1);

        if (adding) {
            UI.Field path = new UI.Field("");
            path.setEditable(false);
            UI.Btn browse = new UI.Btn("Browse\u2026", "folder", UI.Btn.Style.SECONDARY);
            browse.addActionListener(e -> {
                JFileChooser fc = new JFileChooser();
                if (fc.showOpenDialog(dlg) != JFileChooser.APPROVE_OPTION) return;
                chosen[0] = fc.getSelectedFile().toPath();
                path.setText(chosen[0].toString());
                if (title.getText().isBlank()) {
                    String n = chosen[0].getFileName().toString();
                    int dot = n.lastIndexOf('.');
                    title.setText(dot > 0 ? n.substring(0, dot) : n);
                }
            });
            JPanel fileRow = new JPanel(new BorderLayout(8, 0));
            fileRow.setOpaque(false);
            fileRow.add(path, BorderLayout.CENTER);
            fileRow.add(browse, BorderLayout.EAST);
            dlg.add(UI.group("File *", fileRow));
        } else {
            dlg.add(UI.group("File", UI.label(existing.fileName(), Font.PLAIN, 14, Theme.MUTED)));
        }
        dlg.add(UI.group("Title *", title));
        dlg.add(FormDialog.pair(UI.group("Subject", subject), UI.group("Grade / level", grade)));
        dlg.add(UI.group("Type", kind));
        dlg.add(UI.group("Link to a lesson plan, syllabus, or assessment", link));

        final List<DocumentService.Document> docList = docs;
        dlg.onSave(() -> {
            if (adding && chosen[0] == null) return "Choose a file first.";
            if (title.getText().isBlank()) return "Enter a title.";
            Integer docId = link.getSelectedIndex() <= 0 ? null : docList.get(link.getSelectedIndex() - 1).id();
            try {
                String newKind = kind.getSelectedItem().toString();
                if (adding) {
                    int id = shell.materials().add(shell.user().id(), chosen[0], title.getText(), subject.getText().trim(),
                            grade.getText().trim(), newKind, docId);
                    long kb = Math.max(1, Files.size(chosen[0]) / 1024);
                    shell.audit().log(shell.user(), AuditService.CREATE, "Material added", "MATERIAL", id, title.getText().trim(),
                            "file: " + chosen[0].getFileName() + " (" + kb + " KB); type: " + newKind
                                    + (subject.getText().isBlank() ? "" : "; subject: " + subject.getText().trim())
                                    + (docId == null ? "" : "; linked to document #" + docId));
                } else {
                    shell.materials().update(shell.user().id(), existing.id(), title.getText(), subject.getText().trim(),
                            grade.getText().trim(), newKind, docId);
                    shell.audit().log(shell.user(), AuditService.MODIFY, "Material updated", "MATERIAL", existing.id(), title.getText().trim(),
                            AuditService.changes("title", existing.title(), title.getText().trim(),
                                    "subject", existing.subject(), subject.getText().trim(),
                                    "grade", existing.gradeLevel(), grade.getText().trim(),
                                    "type", existing.kind(), newKind,
                                    "linked document", existing.documentId() == null ? "" : "#" + existing.documentId(),
                                    docId == null ? "" : "#" + docId));
                }
                return null;
            } catch (Exception ex) {
                Throwable t = ex.getCause() != null ? ex.getCause() : ex;
                return t.getMessage() == null ? t.toString() : t.getMessage();
            }
        });
        if (dlg.open()) shell.dataChanged();
    }

    private void error(Exception ex) {
        Throwable t = ex.getCause() != null ? ex.getCause() : ex;
        JOptionPane.showMessageDialog(this, t.getMessage() == null ? t.toString() : t.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
    }
}
