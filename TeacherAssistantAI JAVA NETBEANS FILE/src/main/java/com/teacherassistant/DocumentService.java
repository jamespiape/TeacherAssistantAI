package com.teacherassistant;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

public class DocumentService {
    public record Document(int id, String type, String title, String subject, String gradeLevel,
                           String topic, String content, String createdAt) {}

    /** Inserts (documentId == null) or updates a document. Returns the document id. */
    public int save(int userId, Integer documentId, String type, String title, String subject, String grade,
                    String topic, String content) throws Exception {
        if (title == null || title.isBlank() || content == null || content.isBlank())
            throw new IllegalArgumentException("Document title and content are required.");
        try (Connection c = Database.connect()) {
            if (documentId != null) {
                try (PreparedStatement p = c.prepareStatement("UPDATE documents SET doc_type=?,title=?,subject=?,grade_level=?,topic=?,content=?,updated_at=CURRENT_TIMESTAMP WHERE id=? AND user_id=?")) {
                    p.setString(1, type); p.setString(2, title.trim()); p.setString(3, subject); p.setString(4, grade);
                    p.setString(5, topic); p.setString(6, content); p.setInt(7, documentId); p.setInt(8, userId);
                    if (p.executeUpdate() > 0) return documentId;
                }
            }
            try (PreparedStatement p = c.prepareStatement("INSERT INTO documents(user_id,doc_type,title,subject,grade_level,topic,content) VALUES(?,?,?,?,?,?,?)")) {
                p.setInt(1, userId); p.setString(2, type); p.setString(3, title.trim()); p.setString(4, subject);
                p.setString(5, grade); p.setString(6, topic); p.setString(7, content);
                p.executeUpdate();
            }
            try (Statement s = c.createStatement(); ResultSet r = s.executeQuery("SELECT last_insert_rowid()")) {
                return r.next() ? r.getInt(1) : 0;
            }
        }
    }

    public List<Document> list(int userId) throws Exception {
        List<Document> out = new ArrayList<>();
        try (Connection c = Database.connect();
             PreparedStatement p = c.prepareStatement("SELECT id,doc_type,title,subject,grade_level,topic,content,created_at FROM documents WHERE user_id=? ORDER BY updated_at DESC,id DESC")) {
            p.setInt(1, userId);
            try (ResultSet r = p.executeQuery()) {
                while (r.next()) out.add(new Document(r.getInt("id"), r.getString("doc_type"), r.getString("title"),
                        r.getString("subject"), r.getString("grade_level"), r.getString("topic"),
                        r.getString("content"), r.getString("created_at")));
            }
        }
        return out;
    }

    /**
     * Searches this user's documents in the database. Every word typed must appear in the title, subject,
     * grade level, topic, document type, or content (case-insensitive).
     */
    public List<Document> search(int userId, String query) throws Exception {
        List<Document> out = new ArrayList<>();
        if (query == null || query.isBlank()) return out;
        StringBuilder sql = new StringBuilder("SELECT id,doc_type,title,subject,grade_level,topic,content,created_at FROM documents WHERE user_id=?");
        List<String> args = new ArrayList<>();
        for (String t : query.trim().toLowerCase().split("\\s+")) {
            if (t.isEmpty()) continue;
            sql.append(" AND (lower(title) LIKE ? ESCAPE '\\' OR lower(ifnull(subject,'')) LIKE ? ESCAPE '\\'"
                    + " OR lower(ifnull(grade_level,'')) LIKE ? ESCAPE '\\' OR lower(ifnull(topic,'')) LIKE ? ESCAPE '\\'"
                    + " OR lower(replace(doc_type,'_',' ')) LIKE ? ESCAPE '\\' OR lower(content) LIKE ? ESCAPE '\\')");
            String like = "%" + t.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%";
            for (int i = 0; i < 6; i++) args.add(like);
        }
        sql.append(" ORDER BY updated_at DESC,id DESC LIMIT 100");
        try (Connection c = Database.connect(); PreparedStatement p = c.prepareStatement(sql.toString())) {
            p.setInt(1, userId);
            for (int i = 0; i < args.size(); i++) p.setString(i + 2, args.get(i));
            try (ResultSet r = p.executeQuery()) {
                while (r.next()) out.add(new Document(r.getInt("id"), r.getString("doc_type"), r.getString("title"),
                        r.getString("subject"), r.getString("grade_level"), r.getString("topic"),
                        r.getString("content"), r.getString("created_at")));
            }
        }
        return out;
    }

    public Document get(int userId, int documentId) throws Exception {
        try (Connection c = Database.connect();
             PreparedStatement p = c.prepareStatement("SELECT id,doc_type,title,subject,grade_level,topic,content,created_at FROM documents WHERE id=? AND user_id=?")) {
            p.setInt(1, documentId); p.setInt(2, userId);
            try (ResultSet r = p.executeQuery()) {
                if (!r.next()) return null;
                return new Document(r.getInt("id"), r.getString("doc_type"), r.getString("title"), r.getString("subject"),
                        r.getString("grade_level"), r.getString("topic"), r.getString("content"), r.getString("created_at"));
            }
        }
    }

    public void delete(int userId, int documentId) throws Exception {
        try (Connection c = Database.connect(); PreparedStatement p = c.prepareStatement("DELETE FROM documents WHERE id=? AND user_id=?")) {
            p.setInt(1, documentId); p.setInt(2, userId); p.executeUpdate();
        }
    }

    /** Deletes several documents in one transaction: either all are deleted or none. Returns how many were removed. */
    public int deleteMany(int userId, List<Integer> ids) throws Exception {
        if (ids == null || ids.isEmpty()) return 0;
        int removed = 0;
        try (Connection c = Database.connect()) {
            c.setAutoCommit(false);
            try (PreparedStatement p = c.prepareStatement("DELETE FROM documents WHERE id=? AND user_id=?")) {
                for (int id : ids) {
                    p.setInt(1, id); p.setInt(2, userId);
                    removed += p.executeUpdate();
                }
                c.commit();
            } catch (Exception e) {
                c.rollback();
                throw e;
            }
        }
        return removed;
    }

    public int count(int userId, String type) throws Exception {
        try (Connection c = Database.connect(); PreparedStatement p = c.prepareStatement("SELECT COUNT(*) FROM documents WHERE user_id=? AND doc_type=?")) {
            p.setInt(1, userId); p.setString(2, type);
            try (ResultSet r = p.executeQuery()) { return r.next() ? r.getInt(1) : 0; }
        }
    }
}
