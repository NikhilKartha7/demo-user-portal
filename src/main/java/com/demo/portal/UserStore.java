package com.demo.portal;

import java.sql.Timestamp;
import java.util.List;
import java.util.Optional;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/**
 * DELIBERATELY INSECURE (v1.0.0): passwords are stored and compared in plain text. This is the vulnerability the
 * VM Patcher demo fixes in v1.1.0. Never copy this into a real application.
 */
@Repository
public class UserStore {

    public record User(long id, String username, String password, boolean admin, Timestamp createdAt) {}

    private final JdbcTemplate jdbc;

    public UserStore(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** @return false if the username is already taken */
    public boolean create(String username, String password, boolean admin) {
        try {
            jdbc.update("INSERT INTO users (username, password, is_admin) VALUES (?, ?, ?)", username, password, admin);
            return true;
        } catch (DuplicateKeyException e) {
            return false;
        }
    }

    public boolean exists(String username) {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM users WHERE username = ?", Integer.class, username);
        return n != null && n > 0;
    }

    public Optional<User> login(String username, String password) {
        return jdbc.query("SELECT * FROM users WHERE username = ?", (rs, i) -> map(rs), username).stream()
                .filter(u -> u.password().equals(password)) // plain-text comparison, on purpose
                .findFirst();
    }

    public List<User> all() {
        return jdbc.query("SELECT * FROM users ORDER BY id", (rs, i) -> map(rs));
    }

    private static User map(java.sql.ResultSet rs) throws java.sql.SQLException {
        return new User(rs.getLong("id"), rs.getString("username"), rs.getString("password"),
                rs.getBoolean("is_admin"), rs.getTimestamp("created_at"));
    }
}
