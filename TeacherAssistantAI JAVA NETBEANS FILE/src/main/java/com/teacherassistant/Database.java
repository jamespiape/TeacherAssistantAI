package com.teacherassistant;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.*;

public final class Database {
    // Data now lives in the user's own folder (works on every computer, no admin rights needed):
    //   C:\Users\<name>\TeacherAssistantAI\
    // If the older location below has data and the new one does not, it is copied over once (the old copy is left untouched).
    private static final Path LEGACY_DIR = Path.of("C:/FILES/SCHOOL");
    private static final Path APP_DIR = Path.of(System.getProperty("user.home"), "TeacherAssistantAI");
    private static final String URL = "jdbc:sqlite:" + APP_DIR.resolve("teacher_assistant.db");

    private static final String DOCUMENTS_DDL =
            "CREATE TABLE IF NOT EXISTS documents (id INTEGER PRIMARY KEY AUTOINCREMENT, user_id INTEGER NOT NULL, "
            + "doc_type TEXT NOT NULL CHECK(doc_type IN ('LESSON_PLAN','SYLLABUS','ASSESSMENT')), title TEXT NOT NULL, "
            + "subject TEXT, grade_level TEXT, topic TEXT, content TEXT NOT NULL, "
            + "created_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP, updated_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP, "
            + "FOREIGN KEY(user_id) REFERENCES users(id) ON DELETE CASCADE)";
    private static final String INDEX_DDL =
            "CREATE INDEX IF NOT EXISTS idx_documents_user ON documents(user_id, updated_at DESC)";

    private static final String MATERIALS_DDL =
            "CREATE TABLE IF NOT EXISTS materials (id INTEGER PRIMARY KEY AUTOINCREMENT, user_id INTEGER NOT NULL, "
            + "title TEXT NOT NULL, subject TEXT, grade_level TEXT, kind TEXT NOT NULL DEFAULT 'Other', "
            + "file_name TEXT NOT NULL, stored_path TEXT NOT NULL, document_id INTEGER, "
            + "created_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP, "
            + "FOREIGN KEY(user_id) REFERENCES users(id) ON DELETE CASCADE, "
            + "FOREIGN KEY(document_id) REFERENCES documents(id) ON DELETE SET NULL)";
    private static final String EVENTS_DDL =
            "CREATE TABLE IF NOT EXISTS events (id INTEGER PRIMARY KEY AUTOINCREMENT, user_id INTEGER NOT NULL, "
            + "title TEXT NOT NULL, event_date TEXT NOT NULL, start_time TEXT, end_time TEXT, "
            + "kind TEXT NOT NULL DEFAULT 'Class', subject TEXT, notes TEXT, document_id INTEGER, "
            + "remind_minutes INTEGER NOT NULL DEFAULT -1, "
            + "created_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP, "
            + "FOREIGN KEY(user_id) REFERENCES users(id) ON DELETE CASCADE, "
            + "FOREIGN KEY(document_id) REFERENCES documents(id) ON DELETE SET NULL)";

    private static final String AUDIT_DDL =
            "CREATE TABLE IF NOT EXISTS audit_logs (id INTEGER PRIMARY KEY AUTOINCREMENT, ts TEXT NOT NULL, user_id INTEGER, "
            + "user_name TEXT, category TEXT NOT NULL, action TEXT NOT NULL, entity_type TEXT, entity_id INTEGER, entity_title TEXT, "
            + "details TEXT, status TEXT NOT NULL DEFAULT 'SUCCESS', prev_hash TEXT NOT NULL DEFAULT '', hash TEXT NOT NULL DEFAULT '')";
    private static final String REVIEWS_DDL =
            "CREATE TABLE IF NOT EXISTS audit_reviews (id INTEGER PRIMARY KEY AUTOINCREMENT, user_id INTEGER NOT NULL, reviewer TEXT NOT NULL, "
            + "period_label TEXT, period_from TEXT, period_to TEXT, entries INTEGER NOT NULL DEFAULT 0, flagged INTEGER NOT NULL DEFAULT 0, "
            + "integrity_ok INTEGER NOT NULL DEFAULT 1, notes TEXT, reviewed_at TEXT NOT NULL)";
    private static final String NOTIFICATIONS_DDL =
            "CREATE TABLE IF NOT EXISTS notifications (id INTEGER PRIMARY KEY AUTOINCREMENT, user_id INTEGER NOT NULL, "
            + "notif_key TEXT NOT NULL, kind TEXT NOT NULL, title TEXT NOT NULL, message TEXT, ref_date TEXT, "
            + "created_at TEXT NOT NULL, is_read INTEGER NOT NULL DEFAULT 0, UNIQUE(user_id, notif_key))";
    private static final String SETTINGS_DDL =
            "CREATE TABLE IF NOT EXISTS app_settings (key TEXT PRIMARY KEY, value TEXT)";

    /** Set when the database was upgraded during start-up, so Main can record it in the system log. */
    public static volatile String lastMigration = null;

    private Database() {}

    public static Connection connect() throws SQLException {
        Connection c = DriverManager.getConnection(URL);
        try (Statement s = c.createStatement()) { s.execute("PRAGMA foreign_keys = ON"); }
        return c;
    }

    public static void initialize() throws Exception {
        Files.createDirectories(APP_DIR);
        boolean copied = false;
        try {
            copied = copyLegacyData(LEGACY_DIR, APP_DIR);
        } catch (Exception e) {
            System.err.println("Could not copy data from the old folder: " + e);
        }
        try (Connection c = connect(); Statement s = c.createStatement()) {
            s.execute("CREATE TABLE IF NOT EXISTS users (id INTEGER PRIMARY KEY AUTOINCREMENT, full_name TEXT NOT NULL, "
                    + "email TEXT NOT NULL UNIQUE, password_hash TEXT NOT NULL, created_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP)");
            s.execute(DOCUMENTS_DDL);
            s.execute(INDEX_DDL);
            migrateAssessmentType(c);
            // teaching materials + academic calendar (safe to run on old databases: only creates what is missing)
            s.execute(MATERIALS_DDL);
            s.execute(EVENTS_DDL);
            s.execute(AUDIT_DDL);
            s.execute(REVIEWS_DDL);
            s.execute(SETTINGS_DDL);
            s.execute(NOTIFICATIONS_DDL);
            ensureColumn(c, "events", "remind_minutes", "INTEGER NOT NULL DEFAULT -1");   // older databases
            s.execute("CREATE INDEX IF NOT EXISTS idx_notifications_user ON notifications(user_id, id DESC)");
            s.execute("CREATE INDEX IF NOT EXISTS idx_audit_ts ON audit_logs(ts)");
            s.execute("CREATE INDEX IF NOT EXISTS idx_audit_user ON audit_logs(user_id, ts)");
            if (copied) {
                // uploaded materials moved with the database, so point their stored paths at the new folder
                String oldPrefix = LEGACY_DIR.resolve("materials").toString();
                String newPrefix = APP_DIR.resolve("materials").toString();
                try (PreparedStatement p = c.prepareStatement("UPDATE materials SET stored_path = ? || substr(stored_path, length(?) + 1) WHERE substr(stored_path, 1, length(?)) = ?")) {
                    p.setString(1, newPrefix); p.setString(2, oldPrefix); p.setString(3, oldPrefix); p.setString(4, oldPrefix);
                    p.executeUpdate();
                }
                lastMigration = "Data copied from " + LEGACY_DIR + " to " + APP_DIR;
            }
            s.execute("CREATE INDEX IF NOT EXISTS idx_materials_user ON materials(user_id, created_at DESC)");
            s.execute("CREATE INDEX IF NOT EXISTS idx_events_user_date ON events(user_id, event_date)");
        }
    }

    /** Old databases only allowed LESSON_PLAN and SYLLABUS. Rebuild the table once so ASSESSMENT is allowed too. */
    private static void migrateAssessmentType(Connection c) throws SQLException {
        String sql = null;
        try (Statement s = c.createStatement();
             ResultSet r = s.executeQuery("SELECT sql FROM sqlite_master WHERE type='table' AND name='documents'")) {
            if (r.next()) sql = r.getString(1);
        }
        if (sql == null || sql.contains("ASSESSMENT")) return;
        lastMigration = "Documents table upgraded to support assessments";
        boolean auto = c.getAutoCommit();
        c.setAutoCommit(false);
        try (Statement s = c.createStatement()) {
            s.execute("DROP INDEX IF EXISTS idx_documents_user");
            s.execute("ALTER TABLE documents RENAME TO documents_old");
            s.execute(DOCUMENTS_DDL);
            s.execute("INSERT INTO documents(id,user_id,doc_type,title,subject,grade_level,topic,content,created_at,updated_at) "
                    + "SELECT id,user_id,doc_type,title,subject,grade_level,topic,content,created_at,updated_at FROM documents_old");
            s.execute("DROP TABLE documents_old");
            s.execute(INDEX_DDL);
            c.commit();
        } catch (SQLException e) {
            c.rollback();
            throw e;
        } finally {
            c.setAutoCommit(auto);
        }
    }

    /** Folder where uploaded teaching material files are copied. */
    public static Path materialsDir() { return APP_DIR.resolve("materials"); }

    /** Adds a column to an existing table when it is missing (for databases made by an older version). */
    private static void ensureColumn(Connection c, String table, String column, String definition) throws SQLException {
        try (Statement s = c.createStatement(); ResultSet r = s.executeQuery("PRAGMA table_info(" + table + ")")) {
            while (r.next()) if (column.equalsIgnoreCase(r.getString("name"))) return;
        }
        try (Statement s = c.createStatement()) {
            s.execute("ALTER TABLE " + table + " ADD COLUMN " + column + " " + definition);
        }
    }

    /** Copies the database and uploaded materials from the old folder, only if the new folder has no database yet. */
    static boolean copyLegacyData(Path legacy, Path target) throws java.io.IOException {
        Path oldDb = legacy.resolve("teacher_assistant.db");
        Path newDb = target.resolve("teacher_assistant.db");
        if (!Files.isRegularFile(oldDb) || Files.exists(newDb)) return false;
        if (legacy.toAbsolutePath().normalize().equals(target.toAbsolutePath().normalize())) return false;
        Files.createDirectories(target);
        Files.copy(oldDb, newDb);
        Path oldMaterials = legacy.resolve("materials");
        if (Files.isDirectory(oldMaterials)) {
            try (java.util.stream.Stream<Path> walk = Files.walk(oldMaterials)) {
                for (Path src : (Iterable<Path>) walk::iterator) {
                    Path dest = target.resolve("materials").resolve(oldMaterials.relativize(src).toString());
                    if (Files.isDirectory(src)) Files.createDirectories(dest);
                    else { Files.createDirectories(dest.getParent()); Files.copy(src, dest); }
                }
            }
        }
        return true;
    }

    public static String databasePath() { return APP_DIR.resolve("teacher_assistant.db").toString(); }
}
