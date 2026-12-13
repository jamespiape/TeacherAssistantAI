package com.teacherassistant;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Line2D;
import java.awt.geom.RoundRectangle2D;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.List;

final class DashboardPage extends JPanel implements DashboardFrame.Refreshable {
    private final DashboardFrame.Shell shell;
    private final JPanel content = new UI.ScrollPanel(null);
    private final JPanel body = new JPanel();            // everything below the search bar
    private final UI.SearchBar searchBar;
    private List<DocumentService.Document> all = List.of();
    private String query = "";

    DashboardPage(DashboardFrame.Shell shell) {
        this.shell = shell;
        setLayout(new BorderLayout());
        setBackground(Theme.BG);
        content.setLayout(new BoxLayout(content, BoxLayout.Y_AXIS));
        content.setBorder(new EmptyBorder(30, 36, 30, 36));
        add(UI.scroll(content), BorderLayout.CENTER);

        String first = shell.user().fullName().trim().split("\\s+")[0];
        int hour = java.time.LocalTime.now().getHour();
        String greet = hour < 12 ? "Good morning" : hour < 18 ? "Good afternoon" : "Good evening";
        content.add(row(UI.pageHeader("Your teaching workspace", greet + ", " + first + ".",
                "A clear plan for every class. Here\u2019s your week at a glance.", null)));
        content.add(Box.createVerticalStrut(20));

        searchBar = new UI.SearchBar("Search subjects, lesson plans, syllabi, and assessments\u2026", q -> {
            query = q;
            renderBody();
        });
        content.add(row(searchBar));
        content.add(Box.createVerticalStrut(24));

        body.setOpaque(false);
        body.setLayout(new BoxLayout(body, BoxLayout.Y_AXIS));
        content.add(row(body));
        refresh();
    }

    static LocalDate dateOf(String createdAt) {
        try { return LocalDate.parse(createdAt.substring(0, 10)); } catch (Exception e) { return LocalDate.now(); }
    }

    static String typeName(String type) {
        return switch (type) { case "SYLLABUS" -> "Syllabus"; case "ASSESSMENT" -> "Assessment"; default -> "Lesson plan"; };
    }

    static void tone(UI.Badge b, String type) {
        switch (type) {
            case "SYLLABUS" -> b.tone(Theme.GREEN_BG, Theme.GREEN_FG);
            case "ASSESSMENT" -> b.tone(Theme.AMBER_BG, Theme.AMBER_FG);
            default -> b.tone(Theme.BLUE_BG, Theme.BAR_DARK);
        }
    }

    @Override public void refresh() {
        try { all = shell.docs().list(shell.user().id()); } catch (Exception e) { all = List.of(); }
        renderBody();
    }

    private void renderBody() {
        body.removeAll();
        if (query.isBlank()) buildOverview(); else buildResults();
        body.revalidate();
        body.repaint();
        content.revalidate();
        content.repaint();
    }

    private void buildOverview() {
        AuditService.Due due = shell.audit().reviewStatus(shell.user().id());
        if (due.due()) {
            UI.Card note = new UI.Card(new BorderLayout(12, 0));
            note.fill(Theme.AMBER_BG).line(null).arc(14);
            note.setBorder(new EmptyBorder(12, 18, 12, 14));
            JLabel ic = new JLabel(Icons.get("shield", 20, Theme.AMBER_FG));
            JPanel t = new JPanel(new GridLayout(2, 1, 0, 2));
            t.setOpaque(false);
            t.add(UI.label("Audit review is due", Font.BOLD, 14, Theme.AMBER_FG));
            t.add(UI.muted(due.message(), 13));
            UI.Btn go = new UI.Btn("Review now", "arrow", UI.Btn.Style.PRIMARY).compact();
            go.addActionListener(e -> shell.go("audit"));
            JPanel gw = new JPanel(new GridBagLayout());
            gw.setOpaque(false);
            gw.add(go);
            note.add(ic, BorderLayout.WEST);
            note.add(t, BorderLayout.CENTER);
            note.add(gw, BorderLayout.EAST);
            body.add(row(note));
            body.add(Box.createVerticalStrut(20));
        }
        // stats
        LocalDate now = LocalDate.now();
        int lessons = 0, syllabi = 0, assessments = 0, lessonsMonth = 0, assessMonth = 0;
        Set<String> subjects = new HashSet<>(), grades = new HashSet<>();
        for (DocumentService.Document d : all) {
            boolean thisMonth = dateOf(d.createdAt()).getMonth() == now.getMonth() && dateOf(d.createdAt()).getYear() == now.getYear();
            switch (d.type()) {
                case "LESSON_PLAN" -> { lessons++; if (thisMonth) lessonsMonth++; }
                case "SYLLABUS" -> syllabi++;
                case "ASSESSMENT" -> { assessments++; if (thisMonth) assessMonth++; }
                default -> { }
            }
            if (d.subject() != null && !d.subject().isBlank()) subjects.add(d.subject().trim().toLowerCase());
            if (d.gradeLevel() != null && !d.gradeLevel().isBlank()) grades.add(d.gradeLevel().trim().toLowerCase());
        }
        JPanel stats = new JPanel(new GridLayout(1, 5, 16, 0));
        stats.setOpaque(false);
        stats.add(stat("lesson", "Total Lesson Plans", lessons, lessonsMonth + " added this month"));
        stats.add(stat("book", "Total Syllabi", syllabi, "Courses organized"));
        stats.add(stat("library", "Total Subjects", subjects.size(), grades.size() + " grade level" + (grades.size() == 1 ? "" : "s")));
        stats.add(stat("clipboard", "Total Assessments", assessments, assessMonth + " added this month"));
        int materialCount = 0, eventCount = 0;
        try { materialCount = shell.materials().count(shell.user().id()); } catch (Exception ignored) { }
        try { eventCount = shell.events().count(shell.user().id()); } catch (Exception ignored) { }
        stats.add(stat("folder", "Teaching Materials", materialCount, eventCount + " calendar event" + (eventCount == 1 ? "" : "s")));
        body.add(row(stats));
        body.add(Box.createVerticalStrut(28));

        body.add(row(UI.label("Start something new", Font.BOLD, 17, Theme.INK)));
        body.add(Box.createVerticalStrut(12));
        JPanel quick = new JPanel(new GridLayout(1, 4, 16, 0));
        quick.setOpaque(false);
        quick.add(quickAction("lesson", "Generate Lesson Plan", "lesson"));
        quick.add(quickAction("book", "Create Syllabus", "syllabus"));
        quick.add(quickAction("clipboard", "Generate Assessment", "assessment"));
        quick.add(quickAction("chat", "Open AI Assistant", "assistant"));
        body.add(row(quick));
        body.add(Box.createVerticalStrut(28));

        // chart + recent
        JPanel bottom = new JPanel(new GridBagLayout());
        bottom.setOpaque(false);
        GridBagConstraints g = new GridBagConstraints();
        g.fill = GridBagConstraints.BOTH;
        g.weighty = 1;
        g.gridy = 0;
        g.gridx = 0; g.weightx = 0.62; g.insets = new Insets(0, 0, 0, 16);
        bottom.add(chartCard(all), g);
        g.gridx = 1; g.weightx = 0.38; g.insets = new Insets(0, 0, 0, 0);
        bottom.add(recentCard(all), g);
        g.gridy = 1;
        g.gridx = 0; g.weightx = 0.62; g.insets = new Insets(16, 0, 0, 16);
        bottom.add(upcomingCard(), g);
        g.gridx = 1; g.weightx = 0.38; g.insets = new Insets(16, 0, 0, 0);
        bottom.add(materialsCard(), g);
        body.add(row(bottom));

    }

    private static JComponent row(JComponent c) {
        c.setAlignmentX(LEFT_ALIGNMENT);
        JPanel p = new UI.Row(new BorderLayout());
        p.add(c, BorderLayout.CENTER);
        return p;
    }

    private JComponent stat(String icon, String label, int value, String caption) {
        UI.Card c = new UI.Card(new BorderLayout(0, 10));
        c.setBorder(new EmptyBorder(18, 20, 18, 20));
        JLabel top = UI.label(label, Font.PLAIN, 13, Theme.MUTED);
        top.setIcon(Icons.get(icon, 18, Theme.MUTED));
        top.setIconTextGap(10);
        c.add(top, BorderLayout.NORTH);
        JPanel mid = new JPanel(new GridLayout(2, 1, 0, 6));
        mid.setOpaque(false);
        mid.add(UI.label(String.valueOf(value), Font.PLAIN, 36, Theme.INK));
        mid.add(UI.muted(caption, 12));
        c.add(mid, BorderLayout.CENTER);
        return c;
    }

    private JComponent quickAction(String icon, String text, String target) {
        class Quick extends UI.Card {
            boolean hover;
            Quick() {
                super(new BorderLayout(6, 0));
                setBorder(new EmptyBorder(16, 14, 16, 14));
                setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
                JLabel l = UI.label(text, Font.BOLD, 12, Theme.INK);
                l.setIcon(Icons.get(icon, 18, Theme.INK));
                l.setIconTextGap(10);
                add(l, BorderLayout.CENTER);
                add(new JLabel(Icons.get("arrow", 16, Theme.MUTED)), BorderLayout.EAST);
                addMouseListener(new MouseAdapter() {
                    @Override public void mouseEntered(MouseEvent e) { hover = true; fill(Theme.HOVER); }
                    @Override public void mouseExited(MouseEvent e) { hover = false; fill(Color.WHITE); }
                    @Override public void mouseClicked(MouseEvent e) { shell.go(target); }
                });
            }
        }
        return new Quick();
    }

    private JComponent chartCard(List<DocumentService.Document> all) {
        UI.Card c = new UI.Card(new BorderLayout(0, 8));
        c.setBorder(new EmptyBorder(22, 24, 20, 24));
        JPanel head = new JPanel(new GridLayout(2, 1, 0, 4));
        head.setOpaque(false);
        head.add(UI.label("Teaching preparation", Font.BOLD, 18, Theme.INK));
        head.add(UI.muted("Documents created per week \u00B7 last 6 weeks", 13));
        JPanel legend = new JPanel(new FlowLayout(FlowLayout.LEFT, 16, 0));
        legend.setOpaque(false);
        legend.add(dot("Lesson plans", Theme.BAR_DARK));
        legend.add(dot("Syllabi & assessments", Theme.BAR_LIGHT));
        JPanel north = new JPanel(new BorderLayout(0, 12));
        north.setOpaque(false);
        north.add(head, BorderLayout.NORTH);
        north.add(legend, BorderLayout.CENTER);
        c.add(north, BorderLayout.NORTH);

        int[] a = new int[6], b = new int[6];
        String[] labels = new String[6];
        LocalDate today = LocalDate.now();
        DateTimeFormatter f = DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH);
        for (int i = 0; i < 6; i++) labels[i] = today.minusDays(7L * (5 - i) + 6).format(f);
        for (DocumentService.Document d : all) {
            long ago = java.time.temporal.ChronoUnit.DAYS.between(dateOf(d.createdAt()), today);
            if (ago < 0 || ago >= 42) continue;
            int idx = 5 - (int) (ago / 7);
            if (d.type().equals("LESSON_PLAN")) a[idx]++; else b[idx]++;
        }
        c.add(new BarChart(a, b, labels), BorderLayout.CENTER);
        return c;
    }

    private static JComponent dot(String text, Color color) {
        JLabel l = UI.label(text, Font.PLAIN, 12, Theme.MUTED);
        l.setIcon(new Icon() {
            @Override public void paintIcon(Component cmp, Graphics g, int x, int y) {
                Graphics2D g2 = (Graphics2D) g.create();
                UI.aa(g2);
                g2.setColor(color);
                g2.fill(new RoundRectangle2D.Float(x, y, 9, 9, 3, 3));
                g2.dispose();
            }
            @Override public int getIconWidth() { return 9; }
            @Override public int getIconHeight() { return 9; }
        });
        l.setIconTextGap(8);
        return l;
    }

    private JComponent recentCard(List<DocumentService.Document> all) {
        UI.Card c = new UI.Card(new BorderLayout(0, 10));
        c.setBorder(new EmptyBorder(22, 24, 16, 24));
        JPanel head = new JPanel(new GridLayout(2, 1, 0, 4));
        head.setOpaque(false);
        head.add(UI.label("Recent documents", Font.BOLD, 18, Theme.INK));
        head.add(UI.muted("Your latest work \u00B7 click to open", 13));
        c.add(head, BorderLayout.NORTH);

        JPanel list = new JPanel();
        list.setOpaque(false);
        list.setLayout(new BoxLayout(list, BoxLayout.Y_AXIS));
        if (all.isEmpty()) {
            JLabel empty = UI.muted("<html><body style='width:230px'>No documents yet. Generate your first lesson plan to see it here.</body></html>", 13);
            empty.setBorder(new EmptyBorder(24, 0, 24, 0));
            list.add(empty);
        }
        DateTimeFormatter f = DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH);
        int n = 0;
        for (DocumentService.Document d : all) {
            if (n++ == 5) break;
            list.add(docRow(d, f));
        }
        c.add(list, BorderLayout.CENTER);
        return c;
    }

    private JComponent docRow(DocumentService.Document d, DateTimeFormatter f) { return docRow(d, f, 34); }

    private JComponent docRow(DocumentService.Document d, DateTimeFormatter f, int maxTitle) {
        UI.Card row = new UI.Card(new BorderLayout(10, 0));
        row.fill(null).line(null).arc(10);
        row.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, Theme.BORDER), new EmptyBorder(10, 6, 10, 6)));
        row.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        UI.Badge b = new UI.Badge(typeName(d.type()), Theme.BLUE_BG, Theme.BAR_DARK);
        tone(b, d.type());
        JPanel bw = new JPanel(new GridBagLayout());
        bw.setOpaque(false);
        bw.add(b);
        bw.setPreferredSize(new Dimension(112, 10));
        JPanel text = new JPanel(new GridLayout(2, 1, 0, 2));
        text.setOpaque(false);
        String title = d.title().length() > maxTitle ? d.title().substring(0, maxTitle - 1) + "\u2026" : d.title();
        text.add(UI.label(title, Font.BOLD, 13, Theme.INK));
        String sub = (d.subject() == null || d.subject().isBlank() ? "" : d.subject() + " \u00B7 ") + dateOf(d.createdAt()).format(f);
        text.add(UI.muted(sub, 12));
        row.add(bw, BorderLayout.WEST);
        row.add(text, BorderLayout.CENTER);
        row.setMaximumSize(new Dimension(Integer.MAX_VALUE, 64));
        row.setAlignmentX(LEFT_ALIGNMENT);
        row.addMouseListener(new MouseAdapter() {
            @Override public void mouseEntered(MouseEvent e) { row.fill(Theme.HOVER); }
            @Override public void mouseExited(MouseEvent e) { row.fill(null); }
            @Override public void mouseClicked(MouseEvent e) { shell.open(d); }
        });
        return row;
    }

    // ------------------------------------------------- upcoming / materials

    private JComponent upcomingCard() {
        UI.Card c = new UI.Card(new BorderLayout(0, 10));
        c.setBorder(new EmptyBorder(22, 24, 16, 24));
        JPanel head = new JPanel(new GridLayout(2, 1, 0, 4));
        head.setOpaque(false);
        head.add(UI.label("Upcoming events", Font.BOLD, 18, Theme.INK));
        head.add(UI.muted("From your academic calendar \u00B7 click to open", 13));
        c.add(head, BorderLayout.NORTH);

        JPanel list = new JPanel();
        list.setOpaque(false);
        list.setLayout(new BoxLayout(list, BoxLayout.Y_AXIS));
        List<EventService.Event> evs;
        try { evs = shell.events().upcoming(shell.user().id(), LocalDate.now().toString(), 5); } catch (Exception e) { evs = List.of(); }
        if (evs.isEmpty()) {
            JLabel empty = UI.muted("<html><body style='width:260px'>No upcoming events. Add classes, exams, or deadlines in the Academic calendar.</body></html>", 13);
            empty.setBorder(new EmptyBorder(24, 0, 24, 0));
            list.add(empty);
        }
        DateTimeFormatter f = DateTimeFormatter.ofPattern("EEE, d MMM", Locale.ENGLISH);
        for (EventService.Event e : evs) list.add(eventRow(e, f));
        c.add(list, BorderLayout.CENTER);
        return c;
    }

    private JComponent eventRow(EventService.Event e, DateTimeFormatter f) {
        LocalDate d = dateOf(e.date());
        String sub = f.format(d) + " \u00B7 " + CalendarPage.timeText(e) + (e.subject().isEmpty() ? "" : " \u00B7 " + e.subject());
        return linkRow(e.kind(), CalendarPage.kindBg(e.kind()), CalendarPage.kindFg(e.kind()), e.title(), sub, () -> shell.showCalendar(d));
    }

    private JComponent materialsCard() {
        UI.Card c = new UI.Card(new BorderLayout(0, 10));
        c.setBorder(new EmptyBorder(22, 24, 16, 24));
        JPanel head = new JPanel(new GridLayout(2, 1, 0, 4));
        head.setOpaque(false);
        head.add(UI.label("Recent materials", Font.BOLD, 18, Theme.INK));
        head.add(UI.muted("Latest files you added \u00B7 click to open", 13));
        c.add(head, BorderLayout.NORTH);

        JPanel list = new JPanel();
        list.setOpaque(false);
        list.setLayout(new BoxLayout(list, BoxLayout.Y_AXIS));
        List<MaterialService.Material> ms;
        try { ms = shell.materials().list(shell.user().id()); } catch (Exception e) { ms = List.of(); }
        if (ms.isEmpty()) {
            JLabel empty = UI.muted("<html><body style='width:230px'>No materials yet. Add slides or worksheets in Teaching materials.</body></html>", 13);
            empty.setBorder(new EmptyBorder(24, 0, 24, 0));
            list.add(empty);
        }
        int n = 0;
        for (MaterialService.Material m : ms) {
            if (n++ == 5) break;
            list.add(materialRow(m));
        }
        c.add(list, BorderLayout.CENTER);
        return c;
    }

    private JComponent materialRow(MaterialService.Material m) {
        String sub = (m.subject().isEmpty() ? "" : m.subject() + " \u00B7 ")
                + dateOf(m.createdAt()).format(DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH));
        return linkRow(m.kind(), Theme.BLUE_BG, Theme.BAR_DARK, m.title().length() > 34 ? m.title().substring(0, 33) + "\u2026" : m.title(), sub, () -> shell.go("materials"));
    }

    /** One clickable row: coloured badge, bold title, muted subtitle. */
    private JComponent linkRow(String badge, Color bg, Color fg, String title, String sub, Runnable onClick) {
        UI.Card row = new UI.Card(new BorderLayout(10, 0));
        row.fill(null).line(null).arc(10);
        row.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, Theme.BORDER), new EmptyBorder(10, 6, 10, 6)));
        row.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        JPanel bw = new JPanel(new GridBagLayout());
        bw.setOpaque(false);
        bw.add(new UI.Badge(badge, bg, fg));
        bw.setPreferredSize(new Dimension(112, 10));
        JPanel text = new JPanel(new GridLayout(2, 1, 0, 2));
        text.setOpaque(false);
        text.add(UI.label(title.length() > 90 ? title.substring(0, 89) + "\u2026" : title, Font.BOLD, 13, Theme.INK));
        text.add(UI.muted(sub, 12));
        row.add(bw, BorderLayout.WEST);
        row.add(text, BorderLayout.CENTER);
        row.setMaximumSize(new Dimension(Integer.MAX_VALUE, 64));
        row.setAlignmentX(LEFT_ALIGNMENT);
        row.addMouseListener(new MouseAdapter() {
            @Override public void mouseEntered(MouseEvent e) { row.fill(Theme.HOVER); }
            @Override public void mouseExited(MouseEvent e) { row.fill(null); }
            @Override public void mouseClicked(MouseEvent e) { onClick.run(); }
        });
        return row;
    }

    // ---------------------------------------------------------------- search

    private static String nz(String s) { return s == null ? "" : s; }

    private static boolean matches(String[] tokens, String text) {
        String t = text.toLowerCase();
        for (String k : tokens) if (!t.contains(k)) return false;
        return true;
    }

    /** Search results: matching subjects (from saved records) and matching documents (searched in the database). */
    private void buildResults() {
        List<DocumentService.Document> hits;
        try { hits = shell.docs().search(shell.user().id(), query); } catch (Exception e) { hits = List.of(); }
        List<MaterialService.Material> matHits;
        try { matHits = shell.materials().search(shell.user().id(), query); } catch (Exception e) { matHits = List.of(); }
        List<EventService.Event> evHits;
        try { evHits = shell.events().search(shell.user().id(), query); } catch (Exception e) { evHits = List.of(); }

        String[] tokens = query.toLowerCase().split("\\s+");
        Map<String, int[]> counts = new TreeMap<>();                  // lesson, syllabus, assessment
        Map<String, String> names = new HashMap<>();
        Map<String, Set<String>> grades = new HashMap<>();
        Map<String, StringBuilder> topics = new HashMap<>();
        for (DocumentService.Document d : all) {
            if (d.subject() == null || d.subject().isBlank()) continue;
            String key = d.subject().trim().toLowerCase();
            names.putIfAbsent(key, d.subject().trim());
            int[] c = counts.computeIfAbsent(key, k -> new int[3]);
            switch (d.type()) { case "SYLLABUS" -> c[1]++; case "ASSESSMENT" -> c[2]++; default -> c[0]++; }
            if (!nz(d.gradeLevel()).isBlank()) grades.computeIfAbsent(key, k -> new TreeSet<>()).add(d.gradeLevel().trim());
            topics.computeIfAbsent(key, k -> new StringBuilder()).append(' ').append(nz(d.topic()));
        }
        List<String> subjectKeys = new ArrayList<>();
        for (String key : counts.keySet()) {
            String hay = names.get(key) + " " + String.join(" ", grades.getOrDefault(key, Set.of())) + " " + topics.get(key);
            if (matches(tokens, hay)) subjectKeys.add(key);
        }

        int total = subjectKeys.size() + hits.size() + matHits.size() + evHits.size();
        UI.Card card = new UI.Card(new BorderLayout(0, 14));
        card.setBorder(new EmptyBorder(22, 24, 18, 24));

        if (total == 0) {
            JPanel col = new JPanel();
            col.setOpaque(false);
            col.setLayout(new BoxLayout(col, BoxLayout.Y_AXIS));
            col.setBorder(new EmptyBorder(36, 0, 36, 0));
            JLabel ic = new JLabel(Icons.get("search", 40, Theme.MUTED));
            ic.setAlignmentX(CENTER_ALIGNMENT);
            JLabel t = UI.label("No results found", Font.BOLD, 18, Theme.INK);
            t.setAlignmentX(CENTER_ALIGNMENT);
            String shown = query.length() > 60 ? query.substring(0, 60) + "\u2026" : query;
            JLabel h = UI.muted("We couldn\u2019t find anything for \u201C" + shown.replace("<", "&lt;") + "\u201D. Try a different keyword or check the spelling.", 13);
            h.setAlignmentX(CENTER_ALIGNMENT);
            UI.Btn clear = new UI.Btn("Clear search", "close", UI.Btn.Style.SECONDARY);
            clear.setAlignmentX(CENTER_ALIGNMENT);
            clear.addActionListener(e -> searchBar.reset());
            col.add(ic); col.add(Box.createVerticalStrut(14)); col.add(t);
            col.add(Box.createVerticalStrut(6)); col.add(h);
            col.add(Box.createVerticalStrut(18)); col.add(clear);
            card.add(col, BorderLayout.CENTER);
            body.add(row(card));
            return;
        }

        JPanel head = new JPanel(new GridLayout(2, 1, 0, 4));
        head.setOpaque(false);
        String shown = query.length() > 40 ? query.substring(0, 40) + "\u2026" : query;
        head.add(UI.label(total + " result" + (total == 1 ? "" : "s") + " for \u201C" + shown + "\u201D", Font.BOLD, 18, Theme.INK));
        head.add(UI.muted("Matching subjects, documents, materials, and events \u00B7 click to open", 13));
        card.add(head, BorderLayout.NORTH);

        JPanel list = new JPanel();
        list.setOpaque(false);
        list.setLayout(new BoxLayout(list, BoxLayout.Y_AXIS));
        DateTimeFormatter f = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH);

        if (!subjectKeys.isEmpty()) {
            list.add(sectionLabel("Subjects", subjectKeys.size()));
            for (String key : subjectKeys)
                list.add(subjectRow(names.get(key), counts.get(key), grades.getOrDefault(key, Set.of())));
        }
        String[][] groups = {{"LESSON_PLAN", "Lesson plans"}, {"SYLLABUS", "Syllabi"}, {"ASSESSMENT", "Assessments"}};
        for (String[] g : groups) {
            List<DocumentService.Document> part = new ArrayList<>();
            for (DocumentService.Document d : hits) if (d.type().equals(g[0])) part.add(d);
            if (part.isEmpty()) continue;
            list.add(sectionLabel(g[1], part.size()));
            for (DocumentService.Document d : part) list.add(docRow(d, f, 120));
        }
        if (!matHits.isEmpty()) {
            list.add(sectionLabel("Teaching materials", matHits.size()));
            for (MaterialService.Material m : matHits) list.add(materialRow(m));
        }
        if (!evHits.isEmpty()) {
            list.add(sectionLabel("Calendar events", evHits.size()));
            DateTimeFormatter ef = DateTimeFormatter.ofPattern("EEE, d MMM yyyy", Locale.ENGLISH);
            for (EventService.Event e : evHits) list.add(eventRow(e, ef));
        }
        card.add(list, BorderLayout.CENTER);
        body.add(row(card));
    }

    private static JComponent sectionLabel(String text, int n) {
        JLabel l = UI.label(text.toUpperCase() + "  \u00B7  " + n, Font.BOLD, 11, Theme.MUTED);
        l.setBorder(new EmptyBorder(14, 6, 4, 0));
        l.setAlignmentX(LEFT_ALIGNMENT);
        return l;
    }

    private JComponent subjectRow(String name, int[] c, Set<String> grades) {
        UI.Card row = new UI.Card(new BorderLayout(10, 0));
        row.fill(null).line(null).arc(10);
        row.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, Theme.BORDER), new EmptyBorder(10, 6, 10, 6)));
        row.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        JPanel iw = new JPanel(new GridBagLayout());
        iw.setOpaque(false);
        iw.add(new UI.Badge("Subject", Theme.INFO_BG, Theme.INK));
        iw.setPreferredSize(new Dimension(112, 10));
        JPanel text = new JPanel(new GridLayout(2, 1, 0, 2));
        text.setOpaque(false);
        text.add(UI.label(name, Font.BOLD, 13, Theme.INK));
        List<String> parts = new ArrayList<>();
        if (c[0] > 0) parts.add(c[0] + " lesson plan" + (c[0] > 1 ? "s" : ""));
        if (c[1] > 0) parts.add(c[1] + " syllab" + (c[1] > 1 ? "i" : "us"));
        if (c[2] > 0) parts.add(c[2] + " assessment" + (c[2] > 1 ? "s" : ""));
        String sub = String.join(" \u00B7 ", parts) + (grades.isEmpty() ? "" : "  |  " + String.join(", ", grades));
        text.add(UI.muted(sub, 12));
        row.add(iw, BorderLayout.WEST);
        row.add(text, BorderLayout.CENTER);
        row.add(new JLabel(Icons.get("arrow", 16, Theme.MUTED)), BorderLayout.EAST);
        row.setMaximumSize(new Dimension(Integer.MAX_VALUE, 64));
        row.setAlignmentX(LEFT_ALIGNMENT);
        row.addMouseListener(new MouseAdapter() {
            @Override public void mouseEntered(MouseEvent e) { row.fill(Theme.HOVER); }
            @Override public void mouseExited(MouseEvent e) { row.fill(null); }
            @Override public void mouseClicked(MouseEvent e) { shell.go("subjects"); }
        });
        return row;
    }

    /** Simple grouped bar chart. */
    private static final class BarChart extends JComponent {
        private final int[] a, b;
        private final String[] labels;

        BarChart(int[] a, int[] b, String[] labels) {
            this.a = a; this.b = b; this.labels = labels;
            setPreferredSize(new Dimension(300, 230));
        }

        @Override protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            UI.aa(g2);
            int max = 4;
            for (int i = 0; i < a.length; i++) max = Math.max(max, Math.max(a[i], b[i]));
            int step = (int) Math.ceil(max / 4.0);
            int top = step * 4;
            int padL = 34, padB = 28, padT = 10;
            int plotW = getWidth() - padL, plotH = getHeight() - padB - padT;
            g2.setFont(Theme.font(Font.PLAIN, 11));
            FontMetrics fm = g2.getFontMetrics();
            for (int i = 0; i <= 4; i++) {
                float y = padT + plotH - plotH * i / 4f;
                g2.setColor(new Color(0xE9EDF3));
                g2.draw(new Line2D.Float(padL, y, getWidth(), y));
                g2.setColor(Theme.MUTED);
                String s = String.valueOf(step * i);
                g2.drawString(s, padL - 8 - fm.stringWidth(s), y + fm.getAscent() / 2f - 1);
            }
            int n = a.length;
            float groupW = plotW / (float) n;
            float barW = Math.min(20f, groupW / 4f);
            for (int i = 0; i < n; i++) {
                float x0 = padL + groupW * i + (groupW - (2 * barW + 5)) / 2f;
                bar(g2, x0, padT + plotH, barW, plotH * a[i] / (float) top, Theme.BAR_DARK);
                bar(g2, x0 + barW + 5, padT + plotH, barW, plotH * b[i] / (float) top, Theme.BAR_LIGHT);
                g2.setColor(Theme.MUTED);
                int lw = fm.stringWidth(labels[i]);
                g2.drawString(labels[i], padL + groupW * i + (groupW - lw) / 2f, getHeight() - 8);
            }
            g2.dispose();
        }

        private static void bar(Graphics2D g2, float x, float baseY, float w, float h, Color c) {
            if (h <= 0) return;
            g2.setColor(c);
            g2.fill(new RoundRectangle2D.Float(x, baseY - h, w, h, 8, 8));
            if (h > 4) g2.fill(new Rectangle(Math.round(x), Math.round(baseY - 5), Math.round(w), 5));
        }
    }
}
