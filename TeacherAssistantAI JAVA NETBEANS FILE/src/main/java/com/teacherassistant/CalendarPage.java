package com.teacherassistant;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.RoundRectangle2D;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.List;

/** Academic calendar: month grid + agenda for the selected day. Events are stored in SQLite. */
final class CalendarPage extends JPanel implements DashboardFrame.Refreshable {

    static Color kindBg(String kind) {
        return switch (kind == null ? "" : kind) {
            case "Class" -> Theme.BLUE_BG;
            case "Exam" -> Theme.AMBER_BG;
            case "Deadline" -> new Color(0xFB, 0xE3, 0xE3);
            case "Holiday" -> Theme.GREEN_BG;
            case "Meeting" -> new Color(0xED, 0xE7, 0xF6);
            default -> Theme.INFO_BG;
        };
    }

    static Color kindFg(String kind) {
        return switch (kind == null ? "" : kind) {
            case "Class" -> Theme.BAR_DARK;
            case "Exam" -> Theme.AMBER_FG;
            case "Deadline" -> Theme.RED_FG;
            case "Holiday" -> Theme.GREEN_FG;
            case "Meeting" -> new Color(0x5B, 0x3F, 0xA0);
            default -> Theme.INK;
        };
    }

    static String timeText(EventService.Event e) {
        return TimeUtil.range(e.start(), e.end());
    }

    static String remindLabel(int minutes) {
        for (int i = 0; i < EventService.REMIND_MINUTES.length; i++) if (EventService.REMIND_MINUTES[i] == minutes) return EventService.REMIND_LABELS[i];
        return minutes < 0 ? "No reminder" : minutes + " minutes before";
    }

    private static String esc(String s) { return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;"); }

    private final DashboardFrame.Shell shell;
    private YearMonth month = YearMonth.now();
    private LocalDate selected = LocalDate.now();
    private final Map<LocalDate, List<EventService.Event>> byDate = new HashMap<>();
    private final DayCell[] cells = new DayCell[42];
    private final JLabel monthLabel = UI.label("", Font.PLAIN, 24, Theme.INK);
    private final JLabel dayTitle = UI.label("", Font.BOLD, 18, Theme.INK);
    private final JLabel dayCount = UI.muted("", 13);
    private final JPanel agenda = new JPanel();

    CalendarPage(DashboardFrame.Shell shell) {
        this.shell = shell;
        setLayout(new BorderLayout(0, 20));
        setBackground(Theme.BG);
        setBorder(new EmptyBorder(30, 36, 26, 36));

        UI.Btn add = new UI.Btn("Add event", "plus", UI.Btn.Style.PRIMARY);
        add.addActionListener(e -> showEventDialog(null, selected));
        add(UI.pageHeader("Workspace", "Academic calendar", "Plan classes, exams, and deadlines in one place.", add), BorderLayout.NORTH);

        JPanel main = new JPanel(new BorderLayout(18, 0));
        main.setOpaque(false);
        main.add(gridCard(), BorderLayout.CENTER);
        main.add(agendaCard(), BorderLayout.EAST);
        add(main, BorderLayout.CENTER);
        reload();
    }

    // ------------------------------------------------------------------ UI

    private JComponent gridCard() {
        UI.Card card = new UI.Card(new BorderLayout(0, 12));
        card.setBorder(new EmptyBorder(18, 20, 14, 20));

        JPanel bar = new JPanel(new BorderLayout());
        bar.setOpaque(false);
        bar.add(monthLabel, BorderLayout.WEST);
        JPanel nav = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        nav.setOpaque(false);
        UI.Btn today = new UI.Btn("Today", null, UI.Btn.Style.SECONDARY).compact();
        UI.Btn prev = new UI.Btn("", "chevron_left", UI.Btn.Style.SECONDARY).compact();
        UI.Btn next = new UI.Btn("", "chevron_right", UI.Btn.Style.SECONDARY).compact();
        prev.setToolTipText("Previous month");
        next.setToolTipText("Next month");
        today.addActionListener(e -> showDate(LocalDate.now()));
        prev.addActionListener(e -> { month = month.minusMonths(1); clampSelected(); reload(); });
        next.addActionListener(e -> { month = month.plusMonths(1); clampSelected(); reload(); });
        nav.add(today); nav.add(prev); nav.add(next);
        bar.add(nav, BorderLayout.EAST);
        card.add(bar, BorderLayout.NORTH);

        JPanel calendar = new JPanel(new BorderLayout());
        calendar.setOpaque(false);
        JPanel week = new JPanel(new GridLayout(1, 7));
        week.setOpaque(false);
        for (String d : new String[]{"SUN", "MON", "TUE", "WED", "THU", "FRI", "SAT"}) {
            JLabel l = UI.label(d, Font.BOLD, 11, Theme.MUTED);
            l.setHorizontalAlignment(SwingConstants.CENTER);
            l.setBorder(new EmptyBorder(6, 0, 8, 0));
            week.add(l);
        }
        calendar.add(week, BorderLayout.NORTH);
        JPanel grid = new JPanel(new GridLayout(6, 7));
        grid.setBorder(BorderFactory.createMatteBorder(1, 1, 0, 0, Theme.BORDER));
        for (int i = 0; i < 42; i++) { cells[i] = new DayCell(); grid.add(cells[i]); }
        calendar.add(grid, BorderLayout.CENTER);
        card.add(calendar, BorderLayout.CENTER);

        JPanel legend = new JPanel(new FlowLayout(FlowLayout.LEFT, 14, 0));
        legend.setOpaque(false);
        for (String k : EventService.KINDS) legend.add(legendDot(k));
        card.add(legend, BorderLayout.SOUTH);
        return card;
    }

    private static JComponent legendDot(String kind) {
        JLabel l = UI.label(kind, Font.PLAIN, 12, Theme.MUTED);
        Color c = kindFg(kind);
        l.setIcon(new Icon() {
            @Override public void paintIcon(Component cmp, Graphics g, int x, int y) {
                Graphics2D g2 = (Graphics2D) g.create();
                UI.aa(g2);
                g2.setColor(kindBg(kind));
                g2.fill(new RoundRectangle2D.Float(x, y, 10, 10, 4, 4));
                g2.setColor(c);
                g2.draw(new RoundRectangle2D.Float(x + 0.5f, y + 0.5f, 9, 9, 4, 4));
                g2.dispose();
            }
            @Override public int getIconWidth() { return 10; }
            @Override public int getIconHeight() { return 10; }
        });
        l.setIconTextGap(6);
        return l;
    }

    private JComponent agendaCard() {
        UI.Card card = new UI.Card(new BorderLayout(0, 12));
        card.setBorder(new EmptyBorder(20, 18, 16, 18));
        card.setPreferredSize(new Dimension(350, 10));
        JPanel head = new JPanel();
        head.setOpaque(false);
        head.setLayout(new BoxLayout(head, BoxLayout.Y_AXIS));
        dayTitle.setAlignmentX(LEFT_ALIGNMENT);
        dayCount.setAlignmentX(LEFT_ALIGNMENT);
        head.add(dayTitle);
        head.add(Box.createVerticalStrut(4));
        head.add(dayCount);
        head.add(Box.createVerticalStrut(14));
        UI.Btn add = new UI.Btn("Add event on this day", "plus", UI.Btn.Style.SECONDARY);
        add.addActionListener(e -> showEventDialog(null, selected));
        JPanel addWrap = new UI.Row(new BorderLayout());
        addWrap.add(add, BorderLayout.CENTER);
        head.add(addWrap);
        card.add(head, BorderLayout.NORTH);

        agenda.setOpaque(false);
        agenda.setLayout(new BoxLayout(agenda, BoxLayout.Y_AXIS));
        JPanel holder = new UI.ScrollPanel(new BorderLayout());
        holder.add(agenda, BorderLayout.NORTH);
        card.add(UI.scroll(holder), BorderLayout.CENTER);
        return card;
    }

    // ------------------------------------------------------------------ data

    @Override public void refresh() { reload(); }

    void showDate(LocalDate d) {
        month = YearMonth.from(d);
        selected = d;
        reload();
    }

    private void clampSelected() {
        if (!YearMonth.from(selected).equals(month)) selected = month.atDay(1);
    }

    private void reload() {
        LocalDate first = month.atDay(1);
        int offset = first.getDayOfWeek().getValue() % 7;      // Sunday first
        LocalDate start = first.minusDays(offset);
        byDate.clear();
        try {
            for (EventService.Event e : shell.events().list(shell.user().id(), start.toString(), start.plusDays(41).toString())) {
                try { byDate.computeIfAbsent(LocalDate.parse(e.date()), k -> new ArrayList<>()).add(e); }
                catch (Exception ignored) { /* skip rows with an invalid date */ }
            }
        } catch (Exception ex) {
            error(ex);
        }
        for (int i = 0; i < 42; i++) cells[i].date = start.plusDays(i);
        monthLabel.setText(month.format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH)));
        rebuildAgenda();
        repaint();
    }

    private void rebuildAgenda() {
        dayTitle.setText(selected.format(DateTimeFormatter.ofPattern("EEEE, d MMMM", Locale.ENGLISH)));
        List<EventService.Event> evs = byDate.getOrDefault(selected, List.of());
        dayCount.setText(evs.isEmpty() ? "No events" : evs.size() + " event" + (evs.size() == 1 ? "" : "s"));
        agenda.removeAll();
        if (evs.isEmpty()) {
            JPanel empty = new JPanel();
            empty.setOpaque(false);
            empty.setLayout(new BoxLayout(empty, BoxLayout.Y_AXIS));
            empty.setBorder(new EmptyBorder(28, 0, 10, 0));
            JLabel ic = new JLabel(Icons.get("calendar", 34, Theme.MUTED));
            ic.setAlignmentX(CENTER_ALIGNMENT);
            JLabel t = UI.muted("Nothing planned for this day.", 13);
            t.setAlignmentX(CENTER_ALIGNMENT);
            empty.add(ic); empty.add(Box.createVerticalStrut(10)); empty.add(t);
            empty.setAlignmentX(LEFT_ALIGNMENT);
            agenda.add(empty);
        }
        for (EventService.Event e : evs) {
            agenda.add(eventCard(e));
            agenda.add(Box.createVerticalStrut(10));
        }
        agenda.revalidate();
        agenda.repaint();
    }

    private JComponent eventCard(EventService.Event e) {
        UI.Card c = new UI.Card(new BorderLayout(0, 8));
        c.fill(Theme.HOVER).arc(12);
        c.setBorder(new EmptyBorder(12, 14, 12, 12));
        c.setAlignmentX(LEFT_ALIGNMENT);

        JPanel top = new JPanel(new BorderLayout());
        top.setOpaque(false);
        top.add(new UI.Badge(e.kind(), kindBg(e.kind()), kindFg(e.kind())), BorderLayout.WEST);
        top.add(UI.muted(timeText(e), 12), BorderLayout.EAST);
        c.add(top, BorderLayout.NORTH);

        JPanel mid = new JPanel();
        mid.setOpaque(false);
        mid.setLayout(new BoxLayout(mid, BoxLayout.Y_AXIS));
        JLabel title = UI.label("<html><body style='width:235px'>" + esc(e.title()) + "</body></html>", Font.BOLD, 14, Theme.INK);
        title.setAlignmentX(LEFT_ALIGNMENT);
        mid.add(title);
        if (!e.subject().isEmpty()) {
            JLabel s = UI.muted(esc(e.subject()), 12);
            s.setAlignmentX(LEFT_ALIGNMENT);
            mid.add(Box.createVerticalStrut(3));
            mid.add(s);
        }
        if (!e.notes().isEmpty()) {
            JLabel n = UI.muted("<html><body style='width:235px'>" + esc(e.notes()) + "</body></html>", 12);
            n.setAlignmentX(LEFT_ALIGNMENT);
            mid.add(Box.createVerticalStrut(4));
            mid.add(n);
        }
        if (e.remind() >= 0) {
            JLabel r = UI.muted(remindLabel(e.remind()), 12);
            r.setIcon(Icons.get("bell", 13, Theme.MUTED));
            r.setIconTextGap(5);
            r.setAlignmentX(LEFT_ALIGNMENT);
            mid.add(Box.createVerticalStrut(5));
            mid.add(r);
        }
        c.add(mid, BorderLayout.CENTER);

        JPanel btns = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        btns.setOpaque(false);
        if (e.documentId() != null) {
            UI.Btn open = new UI.Btn("Open lesson", "lesson", UI.Btn.Style.PRIMARY).compact();
            open.setToolTipText(e.documentTitle() == null ? "Open linked document" : e.documentTitle());
            open.addActionListener(ev -> openLinked(e));
            btns.add(open);
        }
        UI.Btn edit = new UI.Btn("", "edit", UI.Btn.Style.SECONDARY).compact();
        edit.setToolTipText("Edit event");
        edit.addActionListener(ev -> showEventDialog(e, LocalDate.parse(e.date())));
        UI.Btn del = new UI.Btn("", "trash", UI.Btn.Style.SECONDARY).compact();
        del.setToolTipText("Delete event");
        del.addActionListener(ev -> deleteEvent(e));
        btns.add(edit);
        btns.add(del);
        c.add(btns, BorderLayout.SOUTH);
        return c;
    }

    private void openLinked(EventService.Event e) {
        try {
            DocumentService.Document d = shell.docs().get(shell.user().id(), e.documentId());
            if (d != null) shell.open(d);
        } catch (Exception ex) { error(ex); }
    }

    private void deleteEvent(EventService.Event e) {
        if (JOptionPane.showConfirmDialog(this, "Delete \u201C" + e.title() + "\u201D?", "Confirm delete", JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) return;
        try {
            shell.events().delete(shell.user().id(), e.id());
            shell.audit().log(shell.user(), AuditService.DELETE, "Event deleted", "EVENT", e.id(), e.title(), e.kind() + " on " + e.date());
            shell.dataChanged();
        } catch (Exception ex) { error(ex); }
    }

    // ------------------------------------------------------------ add / edit

    private void showEventDialog(EventService.Event existing, LocalDate date) {
        List<DocumentService.Document> docs;
        try { docs = shell.docs().list(shell.user().id()); } catch (Exception e) { docs = List.of(); }
        boolean adding = existing == null;
        FormDialog dlg = new FormDialog(SwingUtilities.getWindowAncestor(this),
                adding ? "Add event" : "Edit event",
                adding ? "Schedule a class, exam, deadline, or holiday." : "Update the details of this event.",
                adding ? "Add event" : "Save changes");

        UI.Field title = new UI.Field(adding ? "" : existing.title());
        UI.Field day = new UI.Field(date.toString());
        UI.Combo kind = new UI.Combo(EventService.KINDS);
        if (!adding) kind.setSelectedItem(existing.kind());

        boolean allDayNow = !adding && existing.start().isEmpty();
        JCheckBox allDay = UI.check("All day (no specific time)", allDayNow);
        TimePicker start = new TimePicker(false);
        TimePicker end = new TimePicker(true);
        if (adding) {
            java.time.LocalTime nextHour = java.time.LocalTime.now().plusHours(1).withMinute(0).withSecond(0).withNano(0);
            if (nextHour.isBefore(java.time.LocalTime.now())) nextHour = java.time.LocalTime.of(23, 0);   // after 11 PM: do not wrap into the next day
            java.time.LocalTime defaultStart = date.equals(LocalDate.now()) ? nextHour : java.time.LocalTime.of(8, 0);
            start.setValue(defaultStart.toString());
        } else {
            start.setValue(existing.start().isEmpty() ? "08:00" : existing.start());
            end.setValue(existing.end());
        }
        start.setEnabled(!allDayNow);
        end.setEnabled(!allDayNow);
        allDay.addActionListener(e -> { start.setEnabled(!allDay.isSelected()); end.setEnabled(!allDay.isSelected()); });

        UI.Combo remind = new UI.Combo(EventService.REMIND_LABELS);
        remind.setSelectedIndex(4);   // 15 minutes before
        if (!adding) for (int i = 0; i < EventService.REMIND_MINUTES.length; i++)
            if (EventService.REMIND_MINUTES[i] == existing.remind()) remind.setSelectedIndex(i);

        UI.Field subject = new UI.Field(adding ? "" : existing.subject());
        JTextArea notes = new JTextArea(adding ? "" : existing.notes());

        String[] items = new String[docs.size() + 1];
        items[0] = "None";
        for (int i = 0; i < docs.size(); i++) items[i + 1] = DashboardPage.typeName(docs.get(i).type()) + " \u2013 " + docs.get(i).title();
        UI.Combo link = new UI.Combo(items);
        if (!adding && existing.documentId() != null)
            for (int i = 0; i < docs.size(); i++) if (docs.get(i).id() == existing.documentId()) link.setSelectedIndex(i + 1);

        dlg.add(UI.group("Title *", title));
        dlg.add(FormDialog.pair(UI.group("Date * (yyyy-mm-dd)", day), UI.group("Type", kind)));
        dlg.add(allDay);
        dlg.add(FormDialog.pair(UI.group("Start time", start), UI.group("End time (optional)", end)));
        dlg.add(UI.group("Remind me", remind));
        JLabel hint = UI.muted("<html><body style='width:520px'>A pop-up and a bell notification appear while the app is open. All-day events remind you at 8:00 AM.</body></html>", 12);
        hint.setAlignmentX(Component.LEFT_ALIGNMENT);
        dlg.add(hint);
        dlg.add(UI.group("Subject", subject));
        dlg.add(UI.group("Link to a lesson plan, syllabus, or assessment", link));
        dlg.add(UI.group("Notes", UI.areaBox(notes, 3)));

        final List<DocumentService.Document> docList = docs;
        final LocalDate[] saved = {null};
        dlg.onSave(() -> {
            if (title.getText().isBlank()) return "Enter a title.";
            LocalDate d;
            try { d = LocalDate.parse(day.getText().trim()); }
            catch (Exception ex) { return "Enter the date like 2026-11-18."; }
            String s = allDay.isSelected() ? "" : start.getValue();
            String e = allDay.isSelected() ? "" : end.getValue();
            if (!e.isEmpty() && e.compareTo(s) <= 0) return "The end time must be after the start time.";
            int remindMinutes = EventService.REMIND_MINUTES[remind.getSelectedIndex()];
            Integer docId = link.getSelectedIndex() <= 0 ? null : docList.get(link.getSelectedIndex() - 1).id();
            try {
                String newKind = kind.getSelectedItem().toString();
                int id = shell.events().save(shell.user().id(), new EventService.Event(adding ? 0 : existing.id(), title.getText().trim(),
                        d.toString(), s, e, newKind, subject.getText().trim(),
                        notes.getText().trim(), docId, null, remindMinutes));
                if (adding) {
                    shell.audit().log(shell.user(), AuditService.CREATE, "Event created", "EVENT", id, title.getText().trim(),
                            newKind + " on " + d + (s.isEmpty() ? " (all day)" : " at " + TimeUtil.to12(s))
                                    + "; reminder: " + remindLabel(remindMinutes).toLowerCase()
                                    + (docId == null ? "" : "; linked to document #" + docId));
                } else {
                    shell.audit().log(shell.user(), AuditService.MODIFY, "Event updated", "EVENT", id, title.getText().trim(),
                            AuditService.changes("title", existing.title(), title.getText().trim(),
                                    "date", existing.date(), d.toString(),
                                    "start", TimeUtil.to12(existing.start()), TimeUtil.to12(s),
                                    "end", TimeUtil.to12(existing.end()), TimeUtil.to12(e),
                                    "reminder", remindLabel(existing.remind()), remindLabel(remindMinutes),
                                    "type", existing.kind(), newKind, "subject", existing.subject(), subject.getText().trim(),
                                    "notes", existing.notes(), notes.getText().trim(),
                                    "linked document", existing.documentId() == null ? "" : "#" + existing.documentId(),
                                    docId == null ? "" : "#" + docId));
                }
                saved[0] = d;
                return null;
            } catch (Exception ex) {
                Throwable t = ex.getCause() != null ? ex.getCause() : ex;
                return t.getMessage() == null ? t.toString() : t.getMessage();
            }
        });
        if (dlg.open(660) && saved[0] != null) {
            month = YearMonth.from(saved[0]);
            selected = saved[0];
            shell.dataChanged();
        }
    }

    private void error(Exception ex) {
        Throwable t = ex.getCause() != null ? ex.getCause() : ex;
        JOptionPane.showMessageDialog(this, t.getMessage() == null ? t.toString() : t.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
    }

    // ------------------------------------------------------------- day cell

    private static String fit(FontMetrics fm, String s, int w) {
        if (fm.stringWidth(s) <= w) return s;
        String dots = "\u2026";
        int len = s.length();
        while (len > 0 && fm.stringWidth(s.substring(0, len) + dots) > w) len--;
        return s.substring(0, len) + dots;
    }

    private final class DayCell extends JComponent {
        LocalDate date = LocalDate.now();
        private final List<Rectangle> chipRects = new ArrayList<>();
        private final List<EventService.Event> chipEvents = new ArrayList<>();

        DayCell() {
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            setPreferredSize(new Dimension(90, 90));
            addMouseListener(new MouseAdapter() {
                @Override public void mouseClicked(MouseEvent e) {
                    for (int i = 0; i < chipRects.size(); i++) {
                        if (chipRects.get(i).contains(e.getPoint())) {
                            EventService.Event ev = chipEvents.get(i);
                            selected = date;
                            showEventDialog(ev, LocalDate.parse(ev.date()));
                            return;
                        }
                    }
                    if (!YearMonth.from(date).equals(month)) { showDate(date); }
                    else { selected = date; rebuildAgenda(); CalendarPage.this.repaint(); }
                    if (e.getClickCount() == 2) showEventDialog(null, date);
                }
            });
        }

        @Override protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            UI.aa(g2);
            int w = getWidth(), h = getHeight();
            boolean inMonth = YearMonth.from(date).equals(month);
            boolean sel = date.equals(selected);
            boolean today = date.equals(LocalDate.now());

            g2.setColor(sel ? Theme.INFO_BG : inMonth ? Color.WHITE : new Color(0xFA, 0xFB, 0xFD));
            g2.fillRect(0, 0, w, h);
            g2.setColor(Theme.BORDER);
            g2.drawLine(w - 1, 0, w - 1, h);
            g2.drawLine(0, h - 1, w, h - 1);
            if (sel) {
                g2.setColor(Theme.PRIMARY);
                g2.setStroke(new BasicStroke(1.6f));
                g2.drawRect(1, 1, w - 3, h - 3);
            }

            g2.setFont(Theme.font(Font.BOLD, 12));
            FontMetrics fm = g2.getFontMetrics();
            String num = String.valueOf(date.getDayOfMonth());
            if (today) {
                g2.setColor(Theme.PRIMARY);
                g2.fillOval(6, 6, 24, 24);
                g2.setColor(Color.WHITE);
                g2.drawString(num, 6 + (24 - fm.stringWidth(num)) / 2, 6 + (24 - fm.getHeight()) / 2 + fm.getAscent());
            } else {
                g2.setColor(inMonth ? Theme.INK : new Color(0xA9, 0xB4, 0xC4));
                g2.drawString(num, 12, 6 + (24 - fm.getHeight()) / 2 + fm.getAscent());
            }

            chipRects.clear();
            chipEvents.clear();
            List<EventService.Event> evs = byDate.getOrDefault(date, List.of());
            int top = 32, chipH = 18, gap = 2;
            int max = Math.max(0, (h - top - 2) / (chipH + gap));
            int n = evs.size();
            g2.setFont(Theme.font(Font.PLAIN, 11));
            FontMetrics cf = g2.getFontMetrics();
            if (max == 0 && n > 0) {
                // very low cell: one coloured dot per event next to the day number
                int x = w - 12;
                for (int i = Math.min(n, 4) - 1; i >= 0; i--) {
                    g2.setColor(kindFg(evs.get(i).kind()));
                    g2.fillOval(x - 6, 13, 7, 7);
                    x -= 10;
                }
            } else {
                int show = n <= max ? n : (max >= 2 ? max - 1 : max);
                for (int i = 0; i < show; i++) {
                    EventService.Event ev = evs.get(i);
                    Rectangle r = new Rectangle(5, top + i * (chipH + gap), w - 11, chipH);
                    chipRects.add(r);
                    chipEvents.add(ev);
                    g2.setColor(kindBg(ev.kind()));
                    g2.fill(new RoundRectangle2D.Float(r.x, r.y, r.width, r.height, 8, 8));
                    g2.setColor(kindFg(ev.kind()));
                    String text = (ev.start().isEmpty() ? "" : TimeUtil.to12(ev.start()) + " ") + ev.title();
                    g2.drawString(fit(cf, text, r.width - 10), r.x + 5, r.y + (chipH - cf.getHeight()) / 2 + cf.getAscent());
                }
                if (n > show) {
                    g2.setColor(Theme.MUTED);
                    if (max >= 2) {
                        g2.drawString("+" + (n - show) + " more", 10, top + show * (chipH + gap) + (chipH - cf.getHeight()) / 2 + cf.getAscent());
                    } else {
                        String more = "+" + (n - show);
                        g2.drawString(more, w - 8 - cf.stringWidth(more), 6 + (24 - cf.getHeight()) / 2 + cf.getAscent());
                    }
                }
            }
            g2.dispose();
        }
    }
}
