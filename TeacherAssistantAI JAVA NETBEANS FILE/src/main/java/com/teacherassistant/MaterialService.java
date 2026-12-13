package com.teacherassistant;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.*;
import java.util.ArrayList;
import java.util.List;

/** Teaching materials: the file is copied into the app folder and recorded in SQLite. */
public class MaterialService {
    public static final String[] KINDS = {"Slides", "Worksheet", "Handout", "Reference", "Image", "Video", "Other"};

    public record Material(int id, String title, String subject, String gradeLevel, String kind, String fileName,
                           String storedPath, Integer documentId, String documentTitle, String createdAt) {}

    private static final String SELECT =
            "SELECT m.id,m.title,m.subject,m.grade_level,m.kind,m.file_name,m.stored_path,m.document_id,m.created_at,d.title AS doc_title "
            + "FROM materials m LEFT JOIN documents d ON d.id=m.document_id";

    private static Material map(ResultSet r) throws SQLException {
        int doc = r.getInt("document_id");
        Integer docId = r.wasNull() ? null : doc;
        return new Material(r.getInt("id"), r.getString("title"), nz(r.getString("subject")), nz(r.getString("grade_level")),
                r.getString("kind"), r.getString("file_name"), r.getString("stored_path"), docId,
                r.getString("doc_title"), r.getString("created_at"));
    }

    private static String nz(String s) { return s == null ? "" : s; }

    public List<Material> list(int userId) throws Exception {
        List<Material> out = new ArrayList<>();
        try (Connection c = Database.connect(); PreparedStatement p = c.prepareStatement(SELECT + " WHERE m.user_id=? ORDER BY m.created_at DESC, m.id DESC")) {
            p.setInt(1, userId);
            try (ResultSet r = p.executeQuery()) { while (r.next()) out.add(map(r)); }
        }
        return out;
    }

    /** Copies the file into the materials folder and records it. Returns the new id. */
    public int add(int userId, Path source, String title, String subject, String grade, String kind, Integer documentId) throws Exception {
        if (title == null || title.isBlank()) throw new IllegalArgumentException("Enter a title for the material.");
        if (source == null || !Files.isRegularFile(source)) throw new IllegalArgumentException("Choose a file first.");
        Path dir = Database.materialsDir().resolve(String.valueOf(userId));
        Files.createDirectories(dir);
        String original = source.getFileName().toString();
        Path dest = dir.resolve(System.currentTimeMillis() + "_" + original.replaceAll("[^A-Za-z0-9._-]", "_"));
        Files.copy(source, dest);
        try (Connection c = Database.connect();
             PreparedStatement p = c.prepareStatement("INSERT INTO materials(user_id,title,subject,grade_level,kind,file_name,stored_path,document_id) VALUES(?,?,?,?,?,?,?,?)")) {
            p.setInt(1, userId); p.setString(2, title.trim()); p.setString(3, subject); p.setString(4, grade);
            p.setString(5, kind); p.setString(6, original); p.setString(7, dest.toString());
            if (documentId == null) p.setNull(8, Types.INTEGER); else p.setInt(8, documentId);
            p.executeUpdate();
            try (Statement s = c.createStatement(); ResultSet r = s.executeQuery("SELECT last_insert_rowid()")) {
                return r.next() ? r.getInt(1) : 0;
            }
        } catch (Exception e) {
            Files.deleteIfExists(dest);   // do not leave an orphan file behind
            throw e;
        }
    }

    public void update(int userId, int id, String title, String subject, String grade, String kind, Integer documentId) throws Exception {
        if (title == null || title.isBlank()) throw new IllegalArgumentException("Enter a title for the material.");
        try (Connection c = Database.connect();
             PreparedStatement p = c.prepareStatement("UPDATE materials SET title=?,subject=?,grade_level=?,kind=?,document_id=? WHERE id=? AND user_id=?")) {
            p.setString(1, title.trim()); p.setString(2, subject); p.setString(3, grade); p.setString(4, kind);
            if (documentId == null) p.setNull(5, Types.INTEGER); else p.setInt(5, documentId);
            p.setInt(6, id); p.setInt(7, userId);
            p.executeUpdate();
        }
    }

    public void delete(int userId, int id) throws Exception {
        String stored = null;
        try (Connection c = Database.connect()) {
            try (PreparedStatement p = c.prepareStatement("SELECT stored_path FROM materials WHERE id=? AND user_id=?")) {
                p.setInt(1, id); p.setInt(2, userId);
                try (ResultSet r = p.executeQuery()) { if (r.next()) stored = r.getString(1); }
            }
            try (PreparedStatement p = c.prepareStatement("DELETE FROM materials WHERE id=? AND user_id=?")) {
                p.setInt(1, id); p.setInt(2, userId); p.executeUpdate();
            }
        }
        if (stored != null) {
            try { Files.deleteIfExists(Path.of(stored)); } catch (Exception ignored) { }
        }
    }

    /** Every word must appear in the title, subject, grade level, type, file name, or linked document title. */
    public List<Material> search(int userId, String query) throws Exception {
        List<Material> out = new ArrayList<>();
        if (query == null || query.isBlank()) return out;
        StringBuilder sql = new StringBuilder(SELECT + " WHERE m.user_id=?");
        List<String> args = new ArrayList<>();
        for (String t : query.trim().toLowerCase().split("\\s+")) {
            if (t.isEmpty()) continue;
            sql.append(" AND (lower(m.title) LIKE ? ESCAPE '\\' OR lower(ifnull(m.subject,'')) LIKE ? ESCAPE '\\'"
                    + " OR lower(ifnull(m.grade_level,'')) LIKE ? ESCAPE '\\' OR lower(m.kind) LIKE ? ESCAPE '\\'"
                    + " OR lower(m.file_name) LIKE ? ESCAPE '\\' OR lower(ifnull(d.title,'')) LIKE ? ESCAPE '\\')");
            String like = "%" + t.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%";
            for (int i = 0; i < 6; i++) args.add(like);
        }
        sql.append(" ORDER BY m.created_at DESC, m.id DESC LIMIT 100");
        try (Connection c = Database.connect(); PreparedStatement p = c.prepareStatement(sql.toString())) {
            p.setInt(1, userId);
            for (int i = 0; i < args.size(); i++) p.setString(i + 2, args.get(i));
            try (ResultSet r = p.executeQuery()) { while (r.next()) out.add(map(r)); }
        }
        return out;
    }

    public int count(int userId) throws Exception {
        try (Connection c = Database.connect(); PreparedStatement p = c.prepareStatement("SELECT COUNT(*) FROM materials WHERE user_id=?")) {
            p.setInt(1, userId);
            try (ResultSet r = p.executeQuery()) { return r.next() ? r.getInt(1) : 0; }
        }
    }
}
