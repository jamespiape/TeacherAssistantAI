package com.teacherassistant;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.sql.*;
import java.util.Base64;

public class AuthService {
    public record User(int id, String fullName, String email) {}
    private static String hashPassword(char[] password, byte[] salt) throws Exception {
        MessageDigest md = MessageDigest.getInstance("SHA-256");
        md.update(salt);
        byte[] result = md.digest(new String(password).getBytes(StandardCharsets.UTF_8));
        for (int i = 0; i < 120_000; i++) result = md.digest(result);
        return Base64.getEncoder().encodeToString(salt) + ":" + Base64.getEncoder().encodeToString(result);
    }
    private static boolean verify(char[] password, String stored) throws Exception {
        String[] parts = stored.split(":", 2);
        byte[] salt = Base64.getDecoder().decode(parts[0]);
        return MessageDigest.isEqual(hashPassword(password, salt).split(":", 2)[1].getBytes(StandardCharsets.UTF_8), parts[1].getBytes(StandardCharsets.UTF_8));
    }
    public void register(String name, String email, char[] password) throws Exception {
        if (name.isBlank() || email.isBlank() || password.length < 6) throw new IllegalArgumentException("Enter your name, email, and a password with at least 6 characters.");
        byte[] salt = new byte[16]; new SecureRandom().nextBytes(salt);
        String hash = hashPassword(password, salt);
        try (Connection c = Database.connect(); PreparedStatement p = c.prepareStatement("INSERT INTO users(full_name,email,password_hash) VALUES(?,?,?)")) {
            p.setString(1, name.trim()); p.setString(2, email.trim().toLowerCase()); p.setString(3, hash); p.executeUpdate();
        } catch (SQLException e) { if (e.getMessage().toLowerCase().contains("unique")) throw new IllegalArgumentException("That email is already registered."); throw e; }
    }
    public User login(String email, char[] password) throws Exception {
        try (Connection c = Database.connect(); PreparedStatement p = c.prepareStatement("SELECT id,full_name,email,password_hash FROM users WHERE email=?")) {
            p.setString(1, email.trim().toLowerCase());
            try (ResultSet r = p.executeQuery()) { if (r.next() && verify(password, r.getString("password_hash"))) return new User(r.getInt("id"), r.getString("full_name"), r.getString("email")); }
        }
        return null;
    }
}
