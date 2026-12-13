package com.teacherassistant;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

/** Academic calendar events stored in SQLite. Dates are ISO text (yyyy-MM-dd), times are HH:mm or empty. */
public class EventService {
    public static final String[] KINDS = {"Class", "Exam", "Deadline", "Holiday", "Meeting", "Other"};
    /** Reminder choices shown in the event window, and the minutes before the start each one means (-1 = none). */
    public static final String[] REMIND_LABELS = {"No reminder", "At start time", "5 minutes before", "10 minutes before",
            "15 minutes before", "30 minutes before", "1 hour before", "1 day before"};
    public static final int[] REMIND_MINUTES = {-1, 0, 5, 10, 15, 30, 60, 1440};

    public record Event(int id, String title, String date, String start, String end, String kind,
                        String subject, String notes, Integer documentId, String documentTitle, int remind) {}

    private static final String SELECT =
            "SELECT e.id,e.title,e.event_date,e.start_time,e.end_time,e.kind,e.subject,e.notes,e.document_id,d.title AS doc_title,e.remind_minutes "
            + "FROM events e LEFT JOIN documents d ON d.id=e.document_id";

    private static Event map(ResultSet r) throws SQLException {
        int doc = r.getInt("document_id");
        Integer docId = r.wasNull() ? null : doc;
        return new Event(r.getInt("id"), r.getString("title"), r.getString("event_date"),
                nz(r.getString("start_time")), nz(r.getString("end_time")), r.getString("kind"),
                nz(r.getString("subject")), nz(r.getString("notes")), docId, r.getString("doc_title"), r.getInt("remind_minutes"));
    }

    private static String nz(String s) { return s == null ? "" : s; }

    /** Events from {@code from} to {@code to} (inclusive, ISO dates). */
    public List<Event> list(int userId, String from, String to) throws Exception {
        String sql = SELECT + " WHERE e.user_id=? AND e.event_date>=? AND e.event_date<=? ORDER BY e.event_date, ifnull(e.start_time,''), e.id";
        List<Event> out = new ArrayList<>();
        try (Connection c = Database.connect(); PreparedStatement p = c.prepareStatement(sql)) {
            p.setInt(1, userId); p.setString(2, from); p.setString(3, to);
            try (ResultSet r = p.executeQuery()) { while (r.next()) out.add(map(r)); }
        }
        return out;
    }

    public List<Event> upcoming(int userId, String from, int limit) throws Exception {
        String sql = SELECT + " WHERE e.user_id=? AND e.event_date>=? ORDER BY e.event_date, ifnull(e.start_time,''), e.id LIMIT ?";
        List<Event> out = new ArrayList<>();
        try (Connection c = Database.connect(); PreparedStatement p = c.prepareStatement(sql)) {
            p.setInt(1, userId); p.setString(2, from); p.setInt(3, limit);
            try (ResultSet r = p.executeQuery()) { while (r.next()) out.add(map(r)); }
        }
        return out;
    }

    /** Inserts (id == 0) or updates an event. Returns its id. */
    public int save(int userId, Event e) throws Exception {
        if (e.title() == null || e.title().isBlank()) throw new IllegalArgumentException("Event title is required.");
        try (Connection c = Database.connect()) {
            if (e.id() != 0) {
                try (PreparedStatement p = c.prepareStatement("UPDATE events SET title=?,event_date=?,start_time=?,end_time=?,kind=?,subject=?,notes=?,document_id=?,remind_minutes=? WHERE id=? AND user_id=?")) {
                    bind(p, e);
                    p.setInt(10, e.id()); p.setInt(11, userId);
                    if (p.executeUpdate() > 0) return e.id();
                }
            }
            try (PreparedStatement p = c.prepareStatement("INSERT INTO events(title,event_date,start_time,end_time,kind,subject,notes,document_id,remind_minutes,user_id) VALUES(?,?,?,?,?,?,?,?,?,?)")) {
                bind(p, e);
                p.setInt(10, userId);
                p.executeUpdate();
            }
            try (Statement s = c.createStatement(); ResultSet r = s.executeQuery("SELECT last_insert_rowid()")) {
                return r.next() ? r.getInt(1) : 0;
            }
        }
    }

    private static void bind(PreparedStatement p, Event e) throws SQLException {
        p.setString(1, e.title().trim());
        p.setString(2, e.date());
        p.setString(3, e.start());
        p.setString(4, e.end());
        p.setString(5, e.kind());
        p.setString(6, e.subject());
        p.setString(7, e.notes());
        if (e.documentId() == null) p.setNull(8, Types.INTEGER); else p.setInt(8, e.documentId());
        p.setInt(9, e.remind());
    }

    public void delete(int userId, int id) throws Exception {
        try (Connection c = Database.connect(); PreparedStatement p = c.prepareStatement("DELETE FROM events WHERE id=? AND user_id=?")) {
            p.setInt(1, id); p.setInt(2, userId); p.executeUpdate();
        }
    }

    /** Every word must appear in the title, subject, notes, type, or linked document title. */
    public List<Event> search(int userId, String query) throws Exception {
        List<Event> out = new ArrayList<>();
        if (query == null || query.isBlank()) return out;
        StringBuilder sql = new StringBuilder(SELECT + " WHERE e.user_id=?");
        List<String> args = new ArrayList<>();
        for (String t : query.trim().toLowerCase().split("\\s+")) {
            if (t.isEmpty()) continue;
            sql.append(" AND (lower(e.title) LIKE ? ESCAPE '\\' OR lower(ifnull(e.subject,'')) LIKE ? ESCAPE '\\'"
                    + " OR lower(ifnull(e.notes,'')) LIKE ? ESCAPE '\\' OR lower(e.kind) LIKE ? ESCAPE '\\'"
                    + " OR lower(ifnull(d.title,'')) LIKE ? ESCAPE '\\' OR e.event_date LIKE ? ESCAPE '\\')");
            String like = "%" + t.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%";
            for (int i = 0; i < 6; i++) args.add(like);
        }
        sql.append(" ORDER BY e.event_date DESC, ifnull(e.start_time,''), e.id LIMIT 100");
        try (Connection c = Database.connect(); PreparedStatement p = c.prepareStatement(sql.toString())) {
            p.setInt(1, userId);
            for (int i = 0; i < args.size(); i++) p.setString(i + 2, args.get(i));
            try (ResultSet r = p.executeQuery()) { while (r.next()) out.add(map(r)); }
        }
        return out;
    }

    public int count(int userId) throws Exception {
        try (Connection c = Database.connect(); PreparedStatement p = c.prepareStatement("SELECT COUNT(*) FROM events WHERE user_id=?")) {
            p.setInt(1, userId);
            try (ResultSet r = p.executeQuery()) { return r.next() ? r.getInt(1) : 0; }
        }
    }
}
