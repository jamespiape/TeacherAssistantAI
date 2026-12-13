package com.teacherassistant;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.sql.*;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Audit trail. Every entry is appended (never edited or deleted by the app) and chained to the previous one with a
 * SHA-256 hash, so a changed or removed entry is detected during the periodic review.
 */
public class AuditService {
    // categories
    public static final String CREATE = "CREATE", MODIFY = "MODIFY", DELETE = "DELETE",
            TRANSACTION = "TRANSACTION", ADMIN = "ADMIN", SYSTEM = "SYSTEM";
    // statuses
    public static final String OK = "SUCCESS", FAILED = "FAILED", INFO = "INFO";

    private static final Object LOCK = new Object();
    private static final DateTimeFormatter TS = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    public record Entry(int id, String ts, Integer userId, String userName, String category, String action,
                        String entityType, Integer entityId, String entityTitle, String details, String status) {}

    /** An entry with its stored hashes (used by the integrity check). */
    record Row(Entry entry, String prevHash, String hash) {}

    public record Review(int id, String reviewer, String periodLabel, String from, String to, int entries,
                         int flagged, boolean integrityOk, String notes, String reviewedAt) {}

    public record Due(boolean due, String message) {}

    public record Summary(int total, int created, int modified, int deleted, int transactions, int admin, int system, int failed) {}

    public record Integrity(boolean ok, int checked, int brokenAtId) {}

    public static String label(String category) {
        return switch (category == null ? "" : category) {
            case CREATE -> "Creation";
            case MODIFY -> "Modification";
            case DELETE -> "Deletion";
            case TRANSACTION -> "Transaction";
            case ADMIN -> "Administrative";
            case SYSTEM -> "System";
            default -> category == null ? "" : category;
        };
    }

    // ------------------------------------------------------------- writing

    public void log(AuthService.User u, String category, String action, String entityType, Integer entityId,
                    String title, String details) {
        log(u, category, action, entityType, entityId, title, details, OK);
    }

    public void log(AuthService.User u, String category, String action, String entityType, Integer entityId,
                    String title, String details, String status) {
        log(u == null ? null : u.id(), u == null ? "" : u.fullName(), category, action, entityType, entityId, title, details, status);
    }

    /** Appends one entry. Never throws: a logging problem must not break the feature that was being used. */
    public void log(Integer userId, String userName, String category, String action, String entityType,
                    Integer entityId, String title, String details, String status) {
        synchronized (LOCK) {
            try (Connection c = Database.connect()) {
                String prev = "";
                try (Statement s = c.createStatement(); ResultSet r = s.executeQuery("SELECT hash FROM audit_logs ORDER BY id DESC LIMIT 1")) {
                    if (r.next() && r.getString(1) != null) prev = r.getString(1);
                }
                String ts = LocalDateTime.now().format(TS);
                String name = nz(userName), et = nz(entityType), ti = cut(nz(title), 300), de = cut(nz(details), 1000);
                String st = status == null ? OK : status;
                String hash = hash(prev, ts, userId == null ? 0 : userId, name, category, action, et,
                        entityId == null ? 0 : entityId, ti, de, st);
                try (PreparedStatement p = c.prepareStatement("INSERT INTO audit_logs(ts,user_id,user_name,category,action,entity_type,entity_id,entity_title,details,status,prev_hash,hash) VALUES(?,?,?,?,?,?,?,?,?,?,?,?)")) {
                    p.setString(1, ts);
                    if (userId == null) p.setNull(2, Types.INTEGER); else p.setInt(2, userId);
                    p.setString(3, name); p.setString(4, category); p.setString(5, action); p.setString(6, et);
                    if (entityId == null) p.setNull(7, Types.INTEGER); else p.setInt(7, entityId);
                    p.setString(8, ti); p.setString(9, de); p.setString(10, st); p.setString(11, prev); p.setString(12, hash);
                    p.executeUpdate();
                }
            } catch (Exception e) {
                System.err.println("AUDIT LOG ERROR: " + e);
            }
        }
    }

    /** Describes what changed, from triples of (label, old, new). Equal pairs are skipped. */
    public static String changes(String... t) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i + 2 < t.length; i += 3) {
            String o = nz(t[i + 1]), n = nz(t[i + 2]);
            if (o.equals(n)) continue;
            if (sb.length() > 0) sb.append("; ");
            sb.append(t[i]).append(": '").append(cut(o, 60)).append("' -> '").append(cut(n, 60)).append("'");
        }
        return sb.length() == 0 ? "saved without changes" : sb.toString();
    }

    // ------------------------------------------------------------- reading

    private static Entry map(ResultSet r) throws SQLException {
        int uid = r.getInt("user_id");
        Integer userId = r.wasNull() ? null : uid;
        int eid = r.getInt("entity_id");
        Integer entityId = r.wasNull() ? null : eid;
        return new Entry(r.getInt("id"), r.getString("ts"), userId, nz(r.getString("user_name")), r.getString("category"),
                r.getString("action"), nz(r.getString("entity_type")), entityId, nz(r.getString("entity_title")),
                nz(r.getString("details")), r.getString("status"));
    }

    private static final String COLS = "id,ts,user_id,user_name,category,action,entity_type,entity_id,entity_title,details,status";

    /**
     * Entries visible to this user: their own and the system-wide ones (no user).
     * category/status may be null; fromTs is "yyyy-MM-dd HH:mm:ss" or empty; every word of q must match.
     */
    public List<Entry> query(int userId, String category, String status, String fromTs, String q) throws Exception {
        StringBuilder sql = new StringBuilder("SELECT " + COLS + " FROM audit_logs WHERE (user_id=? OR user_id IS NULL)");
        List<String> args = new ArrayList<>();
        if (category != null) { sql.append(" AND category=?"); args.add(category); }
        if (status != null) { sql.append(" AND status=?"); args.add(status); }
        if (fromTs != null && !fromTs.isEmpty()) { sql.append(" AND ts>=?"); args.add(fromTs); }
        if (q != null && !q.isBlank()) {
            for (String t : q.trim().toLowerCase().split("\\s+")) {
                if (t.isEmpty()) continue;
                sql.append(" AND (lower(action) LIKE ? ESCAPE '\\' OR lower(ifnull(entity_title,'')) LIKE ? ESCAPE '\\'"
                        + " OR lower(ifnull(details,'')) LIKE ? ESCAPE '\\' OR lower(ifnull(user_name,'')) LIKE ? ESCAPE '\\'"
                        + " OR lower(ifnull(entity_type,'')) LIKE ? ESCAPE '\\' OR lower(category) LIKE ? ESCAPE '\\' OR ts LIKE ? ESCAPE '\\')");
                String like = "%" + t.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%";
                for (int i = 0; i < 7; i++) args.add(like);
            }
        }
        sql.append(" ORDER BY id DESC LIMIT 2000");
        List<Entry> out = new ArrayList<>();
        try (Connection c = Database.connect(); PreparedStatement p = c.prepareStatement(sql.toString())) {
            p.setInt(1, userId);
            for (int i = 0; i < args.size(); i++) p.setString(i + 2, args.get(i));
            try (ResultSet r = p.executeQuery()) { while (r.next()) out.add(map(r)); }
        }
        return out;
    }

    public Summary summary(int userId, String fromTs) throws Exception {
        Map<String, Integer> byCat = new LinkedHashMap<>();
        int failed = 0, total = 0;
        try (Connection c = Database.connect();
             PreparedStatement p = c.prepareStatement("SELECT category,status,COUNT(*) FROM audit_logs WHERE (user_id=? OR user_id IS NULL) AND ts>=? GROUP BY category,status")) {
            p.setInt(1, userId);
            p.setString(2, fromTs == null ? "" : fromTs);
            try (ResultSet r = p.executeQuery()) {
                while (r.next()) {
                    int n = r.getInt(3);
                    total += n;
                    byCat.merge(r.getString(1), n, Integer::sum);
                    if (FAILED.equals(r.getString(2))) failed += n;
                }
            }
        }
        return new Summary(total, byCat.getOrDefault(CREATE, 0), byCat.getOrDefault(MODIFY, 0), byCat.getOrDefault(DELETE, 0),
                byCat.getOrDefault(TRANSACTION, 0), byCat.getOrDefault(ADMIN, 0), byCat.getOrDefault(SYSTEM, 0), failed);
    }

    // ------------------------------------------------------------ integrity

    static String hash(String prev, String ts, int uid, String name, String cat, String action, String et,
                       int eid, String title, String details, String status) {
        String s = String.join("\u001f", prev, ts, String.valueOf(uid), name, cat, action, et, String.valueOf(eid), title, details, status);
        try {
            byte[] d = MessageDigest.getInstance("SHA-256").digest(s.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (byte b : d) sb.append(String.format("%02x", b));
            return sb.toString();
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    /** Returns the id of the first entry that does not fit the chain, or 0 if all are intact. Pure function (testable). */
    static int firstBroken(List<Row> rows) {
        String expectedPrev = "";
        for (Row r : rows) {
            Entry e = r.entry();
            String h = hash(r.prevHash(), e.ts(), e.userId() == null ? 0 : e.userId(), nz(e.userName()), e.category(), e.action(),
                    nz(e.entityType()), e.entityId() == null ? 0 : e.entityId(), nz(e.entityTitle()), nz(e.details()), e.status());
            if (!r.prevHash().equals(expectedPrev) || !h.equals(r.hash())) return e.id();
            expectedPrev = r.hash();
        }
        return 0;
    }

    /** Checks the whole log (all users) for edited or missing entries. */
    public Integrity verify() {
        List<Row> rows = new ArrayList<>();
        try (Connection c = Database.connect(); Statement s = c.createStatement();
             ResultSet r = s.executeQuery("SELECT " + COLS + ",prev_hash,hash FROM audit_logs ORDER BY id")) {
            while (r.next()) rows.add(new Row(map(r), nz(r.getString("prev_hash")), nz(r.getString("hash"))));
        } catch (Exception e) {
            return new Integrity(false, 0, -1);
        }
        int bad = firstBroken(rows);
        return new Integrity(bad == 0, rows.size(), bad);
    }

    // -------------------------------------------------------------- reviews

    public int saveReview(int userId, String reviewer, String periodLabel, String from, String to, int entries,
                          int flagged, boolean integrityOk, String notes) throws Exception {
        try (Connection c = Database.connect();
             PreparedStatement p = c.prepareStatement("INSERT INTO audit_reviews(user_id,reviewer,period_label,period_from,period_to,entries,flagged,integrity_ok,notes,reviewed_at) VALUES(?,?,?,?,?,?,?,?,?,?)")) {
            p.setInt(1, userId); p.setString(2, reviewer); p.setString(3, periodLabel); p.setString(4, from); p.setString(5, to);
            p.setInt(6, entries); p.setInt(7, flagged); p.setInt(8, integrityOk ? 1 : 0); p.setString(9, notes);
            p.setString(10, LocalDateTime.now().format(TS));
            p.executeUpdate();
            try (Statement s = c.createStatement(); ResultSet r = s.executeQuery("SELECT last_insert_rowid()")) {
                return r.next() ? r.getInt(1) : 0;
            }
        }
    }

    public List<Review> reviews(int userId) throws Exception {
        List<Review> out = new ArrayList<>();
        try (Connection c = Database.connect();
             PreparedStatement p = c.prepareStatement("SELECT id,reviewer,period_label,period_from,period_to,entries,flagged,integrity_ok,notes,reviewed_at FROM audit_reviews WHERE user_id=? ORDER BY id DESC")) {
            p.setInt(1, userId);
            try (ResultSet r = p.executeQuery()) {
                while (r.next()) out.add(new Review(r.getInt(1), r.getString(2), nz(r.getString(3)), nz(r.getString(4)), nz(r.getString(5)),
                        r.getInt(6), r.getInt(7), r.getInt(8) == 1, nz(r.getString(9)), r.getString(10)));
            }
        }
        return out;
    }

    public int reviewDays(int userId) {
        try (Connection c = Database.connect(); PreparedStatement p = c.prepareStatement("SELECT value FROM app_settings WHERE key=?")) {
            p.setString(1, "audit_review_days:" + userId);
            try (ResultSet r = p.executeQuery()) { if (r.next()) return Integer.parseInt(r.getString(1)); }
        } catch (Exception ignored) { }
        return 30;
    }

    public void setReviewDays(int userId, int days) throws Exception {
        try (Connection c = Database.connect(); PreparedStatement p = c.prepareStatement("INSERT OR REPLACE INTO app_settings(key,value) VALUES(?,?)")) {
            p.setString(1, "audit_review_days:" + userId);
            p.setString(2, String.valueOf(days));
            p.executeUpdate();
        }
    }

    /** Whether the periodic review is overdue (based on the chosen frequency). */
    public Due reviewStatus(int userId) {
        int days = reviewDays(userId);
        try {
            LocalDate last = null, oldest = null;
            try (Connection c = Database.connect()) {
                try (PreparedStatement p = c.prepareStatement("SELECT MAX(reviewed_at) FROM audit_reviews WHERE user_id=?")) {
                    p.setInt(1, userId);
                    try (ResultSet r = p.executeQuery()) { if (r.next() && r.getString(1) != null) last = LocalDate.parse(r.getString(1).substring(0, 10)); }
                }
                try (PreparedStatement p = c.prepareStatement("SELECT MIN(ts) FROM audit_logs WHERE user_id=? OR user_id IS NULL")) {
                    p.setInt(1, userId);
                    try (ResultSet r = p.executeQuery()) { if (r.next() && r.getString(1) != null) oldest = LocalDate.parse(r.getString(1).substring(0, 10)); }
                }
            }
            LocalDate today = LocalDate.now();
            if (last == null) {
                if (oldest == null) return new Due(false, "No activity recorded yet.");
                long age = java.time.temporal.ChronoUnit.DAYS.between(oldest, today);
                return age >= days
                        ? new Due(true, "No audit review has been completed yet. Activity has been recorded for " + age + " days.")
                        : new Due(false, "First review due in " + (days - age) + " day" + (days - age == 1 ? "" : "s") + ".");
            }
            long since = java.time.temporal.ChronoUnit.DAYS.between(last, today);
            return since >= days
                    ? new Due(true, "Last audit review was " + since + " day" + (since == 1 ? "" : "s") + " ago (every " + days + " days).")
                    : new Due(false, "Last audit review: " + last + ". Next due in " + (days - since) + " day" + (days - since == 1 ? "" : "s") + ".");
        } catch (Exception e) {
            return new Due(false, "Review status unavailable.");
        }
    }

    /** Looks up a user id by e-mail (used to attach failed sign-ins to the right account). */
    public Integer userIdByEmail(String email) {
        try (Connection c = Database.connect(); PreparedStatement p = c.prepareStatement("SELECT id FROM users WHERE email=?")) {
            p.setString(1, email == null ? "" : email.trim().toLowerCase());
            try (ResultSet r = p.executeQuery()) { if (r.next()) return r.getInt(1); }
        } catch (Exception ignored) { }
        return null;
    }

    private static String nz(String s) { return s == null ? "" : s; }
    private static String cut(String s, int n) { return s.length() > n ? s.substring(0, n - 1) + "\u2026" : s; }
}
