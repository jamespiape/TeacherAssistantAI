package com.teacherassistant;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.io.File;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/** Audit logs: searchable activity log, plus the periodic review with integrity check and sign-off. */
final class AuditPage extends JPanel implements DashboardFrame.Refreshable {
    private static final String[] CATS = {"All categories", "Creation", "Modification", "Deletion", "Transactions", "Administrative", "System"};
    private static final String[] CAT_CODES = {null, AuditService.CREATE, AuditService.MODIFY, AuditService.DELETE, AuditService.TRANSACTION, AuditService.ADMIN, AuditService.SYSTEM};
    private static final String[] STATUSES = {"Any status", "Success", "Failed"};
    private static final String[] STATUS_CODES = {null, AuditService.OK, AuditService.FAILED};
    private static final String[] PERIODS = {"Today", "Last 7 days", "Last 30 days", "Last 90 days", "All time"};
    private static final int[] PERIOD_DAYS = {0, 7, 30, 90, -1};
    private static final String[] REVIEW_PERIODS = {"Last 7 days", "Last 30 days", "Last 90 days", "All time"};
    private static final int[] REVIEW_DAYS = {7, 30, 90, -1};
    private static final String[] FREQUENCIES = {"Weekly", "Monthly", "Quarterly"};
    private static final int[] FREQUENCY_DAYS = {7, 30, 90};
    private static final DateTimeFormatter TS = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final DashboardFrame.Shell shell;
    private final AuditService audit;
    private final CardLayout views = new CardLayout();
    private final JPanel viewHost = new JPanel(views);
    private final UI.Btn activityBtn = new UI.Btn("Activity log", "clipboard", UI.Btn.Style.SECONDARY);
    private final UI.Btn reviewBtn = new UI.Btn("Periodic review", "shield", UI.Btn.Style.SECONDARY);

    // activity view
    private final UI.SearchBar searchBar;
    private final UI.Combo catCombo = new UI.Combo(CATS);
    private final UI.Combo periodCombo = new UI.Combo(PERIODS);
    private final UI.Combo statusCombo = new UI.Combo(STATUSES);
    private final JTable table = new JTable();
    private final JLabel countLabel = UI.muted("", 13);
    private final CardLayout switcher = new CardLayout();
    private final JPanel switchHost = new JPanel(switcher);
    private final JLabel emptyTitle = UI.label("No activity found", Font.BOLD, 18, Theme.INK);
    private final JLabel emptyHint = UI.muted("", 13);
    private final List<AuditService.Entry> shown = new ArrayList<>();
    private String query = "";

    // review view
    private final UI.Combo reviewPeriod = new UI.Combo(REVIEW_PERIODS);
    private final UI.Combo frequency = new UI.Combo(FREQUENCIES);
    private final UI.Card banner = new UI.Card(new BorderLayout(12, 0));
    private final JLabel bannerIcon = new JLabel();
    private final JLabel bannerTitle = UI.label("", Font.BOLD, 14, Theme.INK);
    private final JLabel bannerText = UI.muted("", 13);
    private final JPanel statRow = new JPanel(new GridLayout(1, 6, 14, 0));
    private final JLabel integrityTitle = UI.label("", Font.BOLD, 15, Theme.INK);
    private final JLabel integrityText = UI.muted("", 13);
    private final JLabel integrityIcon = new JLabel();
    private final JTable flaggedTable = new JTable();
    private final JScrollPane flaggedScroll;
    private final JLabel flaggedCount = UI.muted("", 13);
    private final JTable historyTable = new JTable();
    private final JScrollPane historyScroll;
    private final JTextArea notes = new JTextArea();
    private final JLabel reviewStatus = UI.muted("", 13);
    private boolean loadingReviewControls = false;
    private AuditService.Integrity lastIntegrity = new AuditService.Integrity(true, 0, 0);
    private AuditService.Summary lastSummary = new AuditService.Summary(0, 0, 0, 0, 0, 0, 0, 0);
    private int lastFlagged = 0;

    AuditPage(DashboardFrame.Shell shell) {
        this.shell = shell;
        this.audit = shell.audit();
        setLayout(new BorderLayout(0, 20));
        setBackground(Theme.BG);
        setBorder(new EmptyBorder(30, 36, 26, 36));

        JPanel toggles = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        toggles.setOpaque(false);
        toggles.add(activityBtn);
        toggles.add(reviewBtn);
        add(UI.pageHeader("Workspace", "Audit logs",
                "A read-only record of who did what and when, with a periodic review.", toggles), BorderLayout.NORTH);

        searchBar = new UI.SearchBar("Search action, item, details, or user\u2026", q -> { query = q; loadActivity(); });
        flaggedScroll = UI.scroll(flaggedTable);
        historyScroll = UI.scroll(historyTable);
        UI.table(table);
        UI.table(flaggedTable);
        UI.table(historyTable);

        viewHost.setOpaque(false);
        viewHost.add(buildActivity(), "activity");
        viewHost.add(UI.scroll(buildReview()), "review");
        add(viewHost, BorderLayout.CENTER);

        activityBtn.addActionListener(e -> showView("activity"));
        reviewBtn.addActionListener(e -> showView("review"));
        showView("activity");
    }

    private void showView(String name) {
        views.show(viewHost, name);
        activityBtn.setActive(name.equals("activity"));
        reviewBtn.setActive(name.equals("review"));
        refresh();
    }

    @Override public void refresh() {
        loadActivity();
        loadReview();
    }

    // ------------------------------------------------------------ helpers

    private static String fromTs(int days) {
        if (days < 0) return "";
        return LocalDate.now().minusDays(days).atStartOfDay().format(TS);
    }

    private static DefaultTableModel model(String... cols) {
        return new DefaultTableModel(cols, 0) {
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };
    }

    private static Color tone(String value) {
        return switch (value == null ? "" : value) {
            case "Creation", "SUCCESS", "Success" -> Theme.GREEN_FG;
            case "Modification" -> Theme.BAR_DARK;
            case "Deletion", "FAILED", "Failed" -> Theme.RED_FG;
            case "Transaction" -> Theme.AMBER_FG;
            case "Administrative" -> new Color(0x5B, 0x3F, 0xA0);
            default -> Theme.MUTED;
        };
    }

    /** Bold, coloured text for category and status columns. */
    private static final class ToneRenderer extends DefaultTableCellRenderer {
        @Override public Component getTableCellRendererComponent(JTable t, Object v, boolean s, boolean f, int r, int c) {
            JLabel l = (JLabel) super.getTableCellRendererComponent(t, v, s, false, r, c);
            l.setHorizontalAlignment(SwingConstants.LEFT);
            l.setFont(Theme.font(Font.BOLD, 12));
            l.setForeground(tone(v == null ? "" : v.toString()));
            l.setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createMatteBorder(0, 0, 1, 0, Theme.BORDER), new EmptyBorder(0, 12, 0, 12)));
            return l;
        }
    }

    private static String itemText(AuditService.Entry e) {
        String t = e.entityType().replace('_', ' ').toLowerCase();
        String type = t.isEmpty() ? "" : Character.toUpperCase(t.charAt(0)) + t.substring(1) + ": ";
        return type + e.entityTitle();
    }

    /** widths[i] > 0 gives a fixed column; 0 means the column shares the leftover space. */
    private static void sizeColumns(JTable t, int... widths) {
        for (int i = 0; i < widths.length && i < t.getColumnModel().getColumnCount(); i++) {
            javax.swing.table.TableColumn c = t.getColumnModel().getColumn(i);
            if (widths[i] > 0) { c.setMinWidth(widths[i]); c.setMaxWidth(widths[i]); c.setPreferredWidth(widths[i]); }
            else { c.setMinWidth(90); c.setPreferredWidth(-widths[i]); }
        }
    }

    private static String statusText(String s) {
        return AuditService.OK.equals(s) ? "Success" : AuditService.FAILED.equals(s) ? "Failed" : "Info";
    }

    private JComponent statCard(String label, String value) {
        UI.Card c = new UI.Card(new GridLayout(2, 1, 0, 4));
        c.setBorder(new EmptyBorder(14, 16, 14, 16));
        c.add(UI.muted(label, 12));
        c.add(UI.label(value, Font.PLAIN, 28, Theme.INK));
        return c;
    }

    private static JComponent row(JComponent c) {
        JPanel p = new UI.Row(new BorderLayout());
        p.add(c, BorderLayout.CENTER);
        return p;
    }

    private void error(Exception ex) {
        Throwable t = ex.getCause() != null ? ex.getCause() : ex;
        JOptionPane.showMessageDialog(this, t.getMessage() == null ? t.toString() : t.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
    }

    // ---------------------------------------------------------- activity log

    private JComponent buildActivity() {
        JPanel p = new JPanel(new BorderLayout(0, 16));
        p.setOpaque(false);

        searchBar.setPreferredSize(new Dimension(400, 46));
        JPanel filters = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 3));
        filters.setOpaque(false);
        periodCombo.setSelectedIndex(2);
        for (UI.Combo c : new UI.Combo[]{catCombo, periodCombo, statusCombo}) {
            c.setPreferredSize(new Dimension(c == catCombo ? 170 : 150, 40));
            c.addActionListener(e -> loadActivity());
            filters.add(c);
        }
        JPanel toolbar = new JPanel(new BorderLayout());
        toolbar.setOpaque(false);
        toolbar.add(searchBar, BorderLayout.WEST);
        toolbar.add(filters, BorderLayout.CENTER);
        p.add(toolbar, BorderLayout.NORTH);

        UI.Card card = new UI.Card(new BorderLayout(0, 8));
        card.setBorder(new EmptyBorder(14, 14, 8, 14));
        JPanel top = new JPanel(new BorderLayout());
        top.setOpaque(false);
        top.setBorder(new EmptyBorder(0, 4, 0, 0));
        top.add(countLabel, BorderLayout.WEST);
        UI.Btn export = new UI.Btn("Export CSV", "pdf", UI.Btn.Style.SECONDARY).compact();
        export.addActionListener(e -> exportCsv());
        top.add(export, BorderLayout.EAST);
        card.add(top, BorderLayout.NORTH);

        switchHost.setOpaque(false);
        switchHost.add(UI.scroll(table), "table");
        JPanel empty = new JPanel(new GridBagLayout());
        empty.setOpaque(false);
        JPanel col = new JPanel();
        col.setOpaque(false);
        col.setLayout(new BoxLayout(col, BoxLayout.Y_AXIS));
        JLabel ic = new JLabel(Icons.get("search", 40, Theme.MUTED));
        ic.setAlignmentX(CENTER_ALIGNMENT);
        emptyTitle.setAlignmentX(CENTER_ALIGNMENT);
        emptyHint.setAlignmentX(CENTER_ALIGNMENT);
        col.add(ic); col.add(Box.createVerticalStrut(14)); col.add(emptyTitle);
        col.add(Box.createVerticalStrut(6)); col.add(emptyHint);
        empty.add(col);
        switchHost.add(empty, "empty");
        card.add(switchHost, BorderLayout.CENTER);
        p.add(card, BorderLayout.CENTER);

        table.addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) { if (e.getClickCount() == 2) showDetails(); }
        });
        return p;
    }

    private void loadActivity() {
        shown.clear();
        try {
            shown.addAll(audit.query(shell.user().id(), CAT_CODES[catCombo.getSelectedIndex()],
                    STATUS_CODES[statusCombo.getSelectedIndex()], fromTs(PERIOD_DAYS[periodCombo.getSelectedIndex()]), query));
        } catch (Exception ex) {
            error(ex);
        }
        DefaultTableModel m = model("Date & time", "Category", "Action", "Item", "Details", "User", "Status");
        for (AuditService.Entry e : shown)
            m.addRow(new Object[]{e.ts(), AuditService.label(e.category()), e.action(), itemText(e), e.details(), e.userName(), statusText(e.status())});
        table.setModel(m);
        sizeColumns(table, 160, 125, 175, -220, -380, 125, 85);
        table.getColumnModel().getColumn(1).setCellRenderer(new ToneRenderer());
        table.getColumnModel().getColumn(6).setCellRenderer(new ToneRenderer());

        countLabel.setText(shown.size() + (shown.size() == 2000 ? "+" : "") + " entr" + (shown.size() == 1 ? "y" : "ies") + "  \u00B7  read-only, double-click a row for details");
        if (shown.isEmpty()) {
            boolean filtered = !query.isBlank() || catCombo.getSelectedIndex() != 0 || statusCombo.getSelectedIndex() != 0;
            emptyTitle.setText(filtered ? "No matching activity" : "No activity recorded yet");
            emptyHint.setText(filtered ? "Try a different keyword, category, or period." : "Actions such as saving a document will appear here.");
            switcher.show(switchHost, "empty");
        } else {
            switcher.show(switchHost, "table");
        }
    }

    private void showDetails() {
        int row = table.getSelectedRow();
        if (row < 0 || row >= shown.size()) return;
        AuditService.Entry e = shown.get(row);
        String text = "Entry #" + e.id() + "\n\nTime: " + e.ts() + "\nUser: " + (e.userName().isEmpty() ? "(system)" : e.userName())
                + "\nCategory: " + AuditService.label(e.category()) + "\nAction: " + e.action()
                + "\nItem: " + (e.entityType().isEmpty() ? "-" : e.entityType() + (e.entityId() == null ? "" : " #" + e.entityId()) + " " + e.entityTitle())
                + "\nStatus: " + statusText(e.status()) + "\n\nDetails:\n" + (e.details().isEmpty() ? "-" : e.details());
        JTextArea a = new JTextArea(text, 14, 52);
        a.setEditable(false);
        a.setLineWrap(true);
        a.setWrapStyleWord(true);
        a.setFont(Theme.font(Font.PLAIN, 13));
        JOptionPane.showMessageDialog(this, new JScrollPane(a), "Audit entry", JOptionPane.PLAIN_MESSAGE);
    }

    private static String csv(String s) {
        String t = s == null ? "" : s;
        return "\"" + t.replace("\"", "\"\"") + "\"";
    }

    private void exportCsv() {
        if (shown.isEmpty()) { JOptionPane.showMessageDialog(this, "There is nothing to export for the current filters."); return; }
        JFileChooser fc = new JFileChooser();
        fc.setSelectedFile(new File("audit_log_" + LocalDate.now() + ".csv"));
        if (fc.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) return;
        File f = fc.getSelectedFile();
        if (!f.getName().toLowerCase().endsWith(".csv")) f = new File(f.getPath() + ".csv");
        try (Writer w = new OutputStreamWriter(Files.newOutputStream(f.toPath()), StandardCharsets.UTF_8)) {
            w.write('\uFEFF');   // so Excel reads accents correctly
            w.write("Entry,Time,User,Category,Action,Item type,Item id,Item,Status,Details\r\n");
            for (AuditService.Entry e : shown) {
                w.write(e.id() + "," + csv(e.ts()) + "," + csv(e.userName()) + "," + csv(AuditService.label(e.category())) + ","
                        + csv(e.action()) + "," + csv(e.entityType()) + "," + (e.entityId() == null ? "" : e.entityId()) + ","
                        + csv(e.entityTitle()) + "," + csv(statusText(e.status())) + "," + csv(e.details()) + "\r\n");
            }
        } catch (Exception ex) {
            audit.log(shell.user(), AuditService.TRANSACTION, "Audit log export", "FILE", null, f.getName(), "Export failed: " + ex.getMessage(), AuditService.FAILED);
            error(ex);
            return;
        }
        audit.log(shell.user(), AuditService.ADMIN, "Audit log exported", "FILE", null, f.getName(), shown.size() + " entries exported to " + f.getPath());
        JOptionPane.showMessageDialog(this, "Exported " + shown.size() + " entries to:\n" + f.getPath());
        loadActivity();
    }

    // -------------------------------------------------------- periodic review

    private JComponent buildReview() {
        JPanel col = new UI.ScrollPanel(null);
        col.setLayout(new BoxLayout(col, BoxLayout.Y_AXIS));
        col.setBorder(new EmptyBorder(0, 0, 8, 12));

        // reminder banner
        banner.arc(14);
        banner.setBorder(new EmptyBorder(14, 18, 14, 18));
        JPanel bt = new JPanel(new GridLayout(2, 1, 0, 3));
        bt.setOpaque(false);
        bt.add(bannerTitle);
        bt.add(bannerText);
        bannerIcon.setVerticalAlignment(SwingConstants.TOP);
        banner.add(bannerIcon, BorderLayout.WEST);
        banner.add(bt, BorderLayout.CENTER);
        col.add(row(banner));
        col.add(Box.createVerticalStrut(14));

        // controls
        UI.Card controls = new UI.Card(new BorderLayout());
        controls.setBorder(new EmptyBorder(14, 18, 14, 18));
        JPanel left = new JPanel(new FlowLayout(FlowLayout.LEFT, 12, 0));
        left.setOpaque(false);
        reviewPeriod.setSelectedIndex(1);
        reviewPeriod.setPreferredSize(new Dimension(160, 40));
        frequency.setPreferredSize(new Dimension(140, 40));
        left.add(UI.label("Review period", Font.BOLD, 13, Theme.INK));
        left.add(reviewPeriod);
        left.add(Box.createHorizontalStrut(18));
        left.add(UI.label("Review reminder", Font.BOLD, 13, Theme.INK));
        left.add(frequency);
        controls.add(left, BorderLayout.WEST);
        col.add(row(controls));
        col.add(Box.createVerticalStrut(14));
        reviewPeriod.addActionListener(e -> { if (!loadingReviewControls) loadReview(); });
        frequency.addActionListener(e -> {
            if (loadingReviewControls) return;
            try {
                int old = audit.reviewDays(shell.user().id());
                int now = FREQUENCY_DAYS[frequency.getSelectedIndex()];
                audit.setReviewDays(shell.user().id(), now);
                audit.log(shell.user(), AuditService.ADMIN, "Audit review schedule changed", "SETTING", null, "Review reminder",
                        AuditService.changes("frequency (days)", String.valueOf(old), String.valueOf(now)));
                shell.dataChanged();
            } catch (Exception ex) { error(ex); }
        });

        // summary
        statRow.setOpaque(false);
        col.add(row(statRow));
        col.add(Box.createVerticalStrut(14));

        // integrity
        UI.Card integrity = new UI.Card(new BorderLayout(12, 0));
        integrity.setBorder(new EmptyBorder(14, 18, 14, 18));
        JPanel it = new JPanel(new GridLayout(2, 1, 0, 3));
        it.setOpaque(false);
        it.add(integrityTitle);
        it.add(integrityText);
        integrityIcon.setVerticalAlignment(SwingConstants.TOP);
        integrity.add(integrityIcon, BorderLayout.WEST);
        integrity.add(it, BorderLayout.CENTER);
        UI.Btn verify = new UI.Btn("Verify now", "refresh", UI.Btn.Style.SECONDARY);
        verify.addActionListener(e -> { loadReview(); });
        JPanel vw = new JPanel(new GridBagLayout());
        vw.setOpaque(false);
        vw.add(verify);
        integrity.add(vw, BorderLayout.EAST);
        col.add(row(integrity));
        col.add(Box.createVerticalStrut(14));

        // needs attention
        UI.Card attention = new UI.Card(new BorderLayout(0, 10));
        attention.setBorder(new EmptyBorder(18, 18, 12, 18));
        JPanel ah = new JPanel(new GridLayout(2, 1, 0, 3));
        ah.setOpaque(false);
        ah.add(UI.label("Needs attention", Font.BOLD, 17, Theme.INK));
        ah.add(flaggedCount);
        attention.add(ah, BorderLayout.NORTH);
        attention.add(flaggedScroll, BorderLayout.CENTER);
        col.add(row(attention));
        col.add(Box.createVerticalStrut(14));

        // sign-off
        UI.Card sign = new UI.Card(new BorderLayout(0, 10));
        sign.setBorder(new EmptyBorder(18, 18, 18, 18));
        JPanel sh = new JPanel(new GridLayout(2, 1, 0, 3));
        sh.setOpaque(false);
        sh.add(UI.label("Complete this review", Font.BOLD, 17, Theme.INK));
        sh.add(UI.muted("Confirm that you checked the period above. The sign-off is saved and added to the log.", 13));
        sign.add(sh, BorderLayout.NORTH);
        sign.add(UI.areaBox(notes, 3), BorderLayout.CENTER);
        JPanel sb = new JPanel(new BorderLayout());
        sb.setOpaque(false);
        sb.add(reviewStatus, BorderLayout.WEST);
        UI.Btn complete = new UI.Btn("Mark review as complete", "check", UI.Btn.Style.PRIMARY);
        complete.addActionListener(e -> completeReview());
        sb.add(complete, BorderLayout.EAST);
        sign.add(sb, BorderLayout.SOUTH);
        col.add(row(sign));
        col.add(Box.createVerticalStrut(14));

        // history
        UI.Card history = new UI.Card(new BorderLayout(0, 10));
        history.setBorder(new EmptyBorder(18, 18, 12, 18));
        history.add(UI.label("Review history", Font.BOLD, 17, Theme.INK), BorderLayout.NORTH);
        history.add(historyScroll, BorderLayout.CENTER);
        col.add(row(history));
        return col;
    }

    private void loadReview() {
        int uid = shell.user().id();
        loadingReviewControls = true;
        int days = audit.reviewDays(uid);
        for (int i = 0; i < FREQUENCY_DAYS.length; i++) if (FREQUENCY_DAYS[i] == days) frequency.setSelectedIndex(i);
        loadingReviewControls = false;

        AuditService.Due due = audit.reviewStatus(uid);
        banner.fill(due.due() ? Theme.AMBER_BG : Theme.GREEN_BG).line(null);
        Color fg = due.due() ? Theme.AMBER_FG : Theme.GREEN_FG;
        bannerIcon.setIcon(Icons.get(due.due() ? "info" : "check", 20, fg));
        bannerTitle.setText(due.due() ? "Audit review is due" : "Audit review is up to date");
        bannerTitle.setForeground(fg);
        bannerText.setText(due.message());

        String from = fromTs(REVIEW_DAYS[reviewPeriod.getSelectedIndex()]);
        try {
            lastSummary = audit.summary(uid, from);
        } catch (Exception ex) {
            error(ex);
        }
        statRow.removeAll();
        statRow.add(statCard("Total entries", String.valueOf(lastSummary.total())));
        statRow.add(statCard("Creations", String.valueOf(lastSummary.created())));
        statRow.add(statCard("Modifications", String.valueOf(lastSummary.modified())));
        statRow.add(statCard("Deletions", String.valueOf(lastSummary.deleted())));
        statRow.add(statCard("Transactions", String.valueOf(lastSummary.transactions())));
        statRow.add(statCard("Admin & system", String.valueOf(lastSummary.admin() + lastSummary.system())));
        statRow.revalidate();
        statRow.repaint();

        lastIntegrity = audit.verify();
        if (lastIntegrity.ok()) {
            integrityIcon.setIcon(Icons.get("shield", 22, Theme.GREEN_FG));
            integrityTitle.setText("Log integrity verified");
            integrityTitle.setForeground(Theme.GREEN_FG);
            integrityText.setText(lastIntegrity.checked() + " entries checked across the whole log. No edited or missing entries were found.");
        } else {
            integrityIcon.setIcon(Icons.get("info", 22, Theme.RED_FG));
            integrityTitle.setText("Integrity problem detected");
            integrityTitle.setForeground(Theme.RED_FG);
            integrityText.setText(lastIntegrity.brokenAtId() < 0 ? "The log could not be read."
                    : "The log was changed outside the app. First broken entry: #" + lastIntegrity.brokenAtId() + ".");
        }

        // needs attention: deletions and failed actions in the period
        List<AuditService.Entry> flagged = new ArrayList<>();
        try {
            for (AuditService.Entry e : audit.query(uid, null, null, from, ""))
                if (AuditService.DELETE.equals(e.category()) || AuditService.FAILED.equals(e.status())) flagged.add(e);
        } catch (Exception ex) {
            error(ex);
        }
        lastFlagged = flagged.size();
        DefaultTableModel fm = model("Date & time", "Category", "Action", "Item", "Details", "Status");
        for (AuditService.Entry e : flagged)
            fm.addRow(new Object[]{e.ts(), AuditService.label(e.category()), e.action(), itemText(e), e.details(), statusText(e.status())});
        flaggedTable.setModel(fm);
        sizeColumns(flaggedTable, 160, 125, 175, -220, -380, 85);
        flaggedTable.getColumnModel().getColumn(1).setCellRenderer(new ToneRenderer());
        flaggedTable.getColumnModel().getColumn(5).setCellRenderer(new ToneRenderer());
        flaggedCount.setText(flagged.isEmpty() ? "Nothing needs attention in this period."
                : flagged.size() + " deletion" + (flagged.size() == 1 ? "" : "s") + " or failed action" + (flagged.size() == 1 ? "" : "s") + " to check");
        flaggedScroll.setPreferredSize(new Dimension(100, 44 + Math.max(1, Math.min(flagged.size(), 6)) * 46));

        // history
        DefaultTableModel hm = model("Reviewed on", "Reviewer", "Period", "Entries", "Flagged", "Integrity", "Notes");
        try {
            for (AuditService.Review r : audit.reviews(uid))
                hm.addRow(new Object[]{r.reviewedAt(), r.reviewer(), r.periodLabel(), r.entries(), r.flagged(),
                        r.integrityOk() ? "Verified" : "Problem", r.notes()});
        } catch (Exception ex) {
            error(ex);
        }
        historyTable.setModel(hm);
        sizeColumns(historyTable, 160, 150, 130, 80, 80, 100, -380);
        historyScroll.setPreferredSize(new Dimension(100, 44 + Math.max(2, Math.min(hm.getRowCount(), 5)) * 46));
        revalidate();
    }

    private void completeReview() {
        if (!lastIntegrity.ok()) {
            if (JOptionPane.showConfirmDialog(this, "The integrity check found a problem with the log.\nThe review will be saved with this problem recorded. Continue?",
                    "Integrity problem", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE) != JOptionPane.YES_OPTION) return;
        }
        int days = REVIEW_DAYS[reviewPeriod.getSelectedIndex()];
        String label = REVIEW_PERIODS[reviewPeriod.getSelectedIndex()];
        String from = days < 0 ? "" : LocalDate.now().minusDays(days).toString();
        String note = notes.getText().trim();
        try {
            int id = audit.saveReview(shell.user().id(), shell.user().fullName(), label, from, LocalDate.now().toString(),
                    lastSummary.total(), lastFlagged, lastIntegrity.ok(), note);
            audit.log(shell.user(), AuditService.ADMIN, "Audit review completed", "REVIEW", id, label,
                    lastSummary.total() + " entries reviewed; " + lastFlagged + " flagged; integrity "
                            + (lastIntegrity.ok() ? "verified" : "PROBLEM at #" + lastIntegrity.brokenAtId())
                            + (note.isEmpty() ? "" : "; notes: " + note));
            notes.setText("");
            reviewStatus.setForeground(Theme.GREEN_FG);
            reviewStatus.setText("Review saved at " + LocalDateTime.now().format(DateTimeFormatter.ofPattern("HH:mm:ss")));
            shell.dataChanged();
        } catch (Exception ex) {
            error(ex);
        }
    }
}
