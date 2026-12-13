package com.teacherassistant;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;

/** Per-user text settings kept in the app_settings table (no size limit on the value). */
public class SettingsService {
    public String get(int userId, String key, String def) {
        try (Connection c = Database.connect(); PreparedStatement p = c.prepareStatement("SELECT value FROM app_settings WHERE key=?")) {
            p.setString(1, key + ":" + userId);
            try (ResultSet r = p.executeQuery()) { if (r.next() && r.getString(1) != null) return r.getString(1); }
        } catch (Exception ignored) { }
        return def;
    }

    public void set(int userId, String key, String value) throws Exception {
        try (Connection c = Database.connect(); PreparedStatement p = c.prepareStatement("INSERT OR REPLACE INTO app_settings(key,value) VALUES(?,?)")) {
            p.setString(1, key + ":" + userId);
            p.setString(2, value == null ? "" : value);
            p.executeUpdate();
        }
    }
}
