package com.teacherassistant;

import java.sql.*;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/** In-app notifications (bell) and pop-up reminders for calendar events. */
public class NotificationService {
    public static final String EVENT = "EVENT", AUDIT = "AUDIT", SYSTEM = "SYSTEM";
    private static final DateTimeFormatter TS = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    public record Notification(int id, String kind, String title, String message, String refDate, String createdAt, boolean read) {}

    /** A reminder that is due now (before it is stored). */
    record Candidate(String key, String kind, String title, String message, String refDate) {}

    // ------------------------------------------------------- reminder rules

    /**
     * Which event reminders should be showing at {@code now}. A reminder is due from (start - reminder time) until the
     * event ends (or one hour after it starts when there is no end time). All-day events count as starting at 8:00 AM.
     * Pure function so it can be tested without a database.
     */
    static List<Candidate> dueReminders(List<EventService.Event> events, LocalDateTime now) {
        List<Candidate> out = new ArrayList<>();
        for (EventService.Event e : events) {
            if (e.remind() < 0) continue;
            LocalDate d;
            LocalDateTime startAt, endAt;
            boolean allDay = e.start().isEmpty();
            try {
                d = LocalDate.parse(e.date());
                startAt = allDay ? d.atTime(8, 0) : LocalDateTime.of(d, LocalTime.parse(e.start()));
                endAt = allDay ? d.plusDays(1).atStartOfDay()
                        : e.end().isEmpty() ? startAt.plusMinutes(60) : LocalDateTime.of(d, LocalTime.parse(e.end()));
            } catch (Exception bad) {
                continue;   // ignore rows with an invalid date or time
            }
            if (!endAt.isAfter(startAt)) endAt = startAt.plusMinutes(60);   // an end before the start would hide the reminder
            LocalDateTime remindAt = startAt.minusMinutes(e.remind());
            if (now.isBefore(remindAt) || !now.isBefore(endAt)) continue;

            String key = "event:" + e.id() + ":" + e.date() + ":" + e.start() + ":" + e.remind();
            String when;
            if (allDay) {
                when = (d.equals(now.toLocalDate()) ? "Today" : "Tomorrow") + " \u00B7 all day";
            } else {
                long mins = Duration.between(now, startAt).toMinutes();
                String at = TimeUtil.to12(e.start());
                if (mins > 0) when = "Starts in " + span(mins) + " (" + at + ")";
                else if (mins == 0) when = "Starting now (" + at + ")";
                else when = "Started " + span(-mins) + " ago (" + at + ")";
            }
            String extra = e.subject().isEmpty() ? "" : "  \u00B7  " + e.subject();
            out.add(new Candidate(key, EVENT, e.kind() + ": " + e.title(), when + extra, e.date()));
        }
        return out;
    }

    static String span(long mins) {
        if (mins < 60) return mins + " min";
        long h = mins / 60, m = mins % 60;
        if (h >= 24) return (h / 24) + (h / 24 == 1 ? " day" : " days");
        return h + (h == 1 ? " hour" : " hours") + (m == 0 ? "" : " " + m + " min");
    }

    // ----------------------------------------------------------- database

    /** Stores a notification once. Returns its id, or 0 if one with the same key already exists. */
    public int add(int userId, String key, String kind, String title, String message, String refDate) throws Exception {
        try (Connection c = Database.connect();
             PreparedStatement p = c.prepareStatement("INSERT OR IGNORE INTO notifications(user_id,notif_key,kind,title,message,ref_date,created_at) VALUES(?,?,?,?,?,?,?)")) {
            p.setInt(1, userId); p.setString(2, key); p.setString(3, kind); p.setString(4, title);
            p.setString(5, message); p.setString(6, refDate); p.setString(7, LocalDateTime.now().format(TS));
            if (p.executeUpdate() == 0) return 0;
            try (Statement s = c.createStatement(); ResultSet r = s.executeQuery("SELECT last_insert_rowid()")) {
                return r.next() ? r.getInt(1) : 0;
            }
        }
    }

    /** Checks events (today and tomorrow) and the audit review; returns only the notifications created just now. */
    public List<Notification> check(int userId, EventService events, AuditService audit, LocalDateTime now) throws Exception {
        List<Notification> created = new ArrayList<>();
        LocalDate today = now.toLocalDate();
        for (Candidate c : dueReminders(events.list(userId, today.toString(), today.plusDays(1).toString()), now)) {
            int id = add(userId, c.key(), c.kind(), c.title(), c.message(), c.refDate());
            if (id > 0) created.add(new Notification(id, c.kind(), c.title(), c.message(), c.refDate(), now.format(TS), false));
        }
        AuditService.Due due = audit.reviewStatus(userId);
        if (due.due()) {
            int id = add(userId, "audit-due:" + today, AUDIT, "Audit review is due", due.message(), "");
            if (id > 0) created.add(new Notification(id, AUDIT, "Audit review is due", due.message(), "", now.format(TS), false));
        }
        return created;
    }

    public List<Notification> recent(int userId, int limit) throws Exception {
        List<Notification> out = new ArrayList<>();
        try (Connection c = Database.connect();
             PreparedStatement p = c.prepareStatement("SELECT id,kind,title,message,ref_date,created_at,is_read FROM notifications WHERE user_id=? ORDER BY id DESC LIMIT ?")) {
            p.setInt(1, userId); p.setInt(2, limit);
            try (ResultSet r = p.executeQuery()) {
                while (r.next()) out.add(new Notification(r.getInt(1), r.getString(2), r.getString(3), nz(r.getString(4)),
                        nz(r.getString(5)), r.getString(6), r.getInt(7) == 1));
            }
        }
        return out;
    }

    public int unreadCount(int userId) {
        try (Connection c = Database.connect(); PreparedStatement p = c.prepareStatement("SELECT COUNT(*) FROM notifications WHERE user_id=? AND is_read=0")) {
            p.setInt(1, userId);
            try (ResultSet r = p.executeQuery()) { return r.next() ? r.getInt(1) : 0; }
        } catch (Exception e) {
            return 0;
        }
    }

    public void markRead(int userId, int id) throws Exception { exec("UPDATE notifications SET is_read=1 WHERE user_id=? AND id=?", userId, id); }
    public void markAllRead(int userId) throws Exception { exec("UPDATE notifications SET is_read=1 WHERE user_id=?", userId, null); }
    public void clearAll(int userId) throws Exception { exec("DELETE FROM notifications WHERE user_id=?", userId, null); }

    private void exec(String sql, int userId, Integer id) throws Exception {
        try (Connection c = Database.connect(); PreparedStatement p = c.prepareStatement(sql)) {
            p.setInt(1, userId);
            if (id != null) p.setInt(2, id);
            p.executeUpdate();
        }
    }

    // ------------------------------------------------------------- settings

    public boolean flag(int userId, String name, boolean def) {
        try (Connection c = Database.connect(); PreparedStatement p = c.prepareStatement("SELECT value FROM app_settings WHERE key=?")) {
            p.setString(1, name + ":" + userId);
            try (ResultSet r = p.executeQuery()) { if (r.next()) return "1".equals(r.getString(1)); }
        } catch (Exception ignored) { }
        return def;
    }

    public void setFlag(int userId, String name, boolean value) throws Exception {
        try (Connection c = Database.connect(); PreparedStatement p = c.prepareStatement("INSERT OR REPLACE INTO app_settings(key,value) VALUES(?,?)")) {
            p.setString(1, name + ":" + userId);
            p.setString(2, value ? "1" : "0");
            p.executeUpdate();
        }
    }

    private static String nz(String s) { return s == null ? "" : s; }
}
