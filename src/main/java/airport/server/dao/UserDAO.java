package airport.server.dao;

import airport.common.model.User;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

// Доступ к таблице users. Соединением управляет вызывающий код.
public class UserDAO {

    public User findByUsername(Connection c, String username) throws SQLException {
        try (PreparedStatement st = c.prepareStatement("SELECT * FROM users WHERE username = ?")) {
            st.setString(1, username);
            try (ResultSet rs = st.executeQuery()) {
                return rs.next() ? mapUser(rs) : null;
            }
        }
    }

    public User findById(Connection c, int id) throws SQLException {
        try (PreparedStatement st = c.prepareStatement("SELECT * FROM users WHERE id = ?")) {
            st.setInt(1, id);
            try (ResultSet rs = st.executeQuery()) {
                return rs.next() ? mapUser(rs) : null;
            }
        }
    }

    // Возвращает id нового пользователя.
    public int insert(Connection c, User u) throws SQLException {
        String sql = "INSERT INTO users (username, display_name, password_hash, salt, role, passenger_id, blocked) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?)";
        try (PreparedStatement st = c.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            st.setString(1, u.getUsername());
            st.setString(2, u.getDisplayName());
            st.setString(3, u.getPasswordHash());
            st.setString(4, u.getSalt());
            st.setString(5, u.getRole());
            Rows.setInteger(st, 6, u.getPassengerId());
            st.setInt(7, u.isBlocked() ? 1 : 0);
            st.executeUpdate();
            try (ResultSet keys = st.getGeneratedKeys()) {
                keys.next();
                return keys.getInt(1);
            }
        }
    }

    // Список пользователей; query (может быть null или пустым) фильтрует по части логина.
    public List<User> list(Connection c, String query) throws SQLException {
        try (PreparedStatement st = c.prepareStatement(
                "SELECT * FROM users WHERE username LIKE ? ORDER BY username")) {
            st.setString(1, "%" + (query == null ? "" : query) + "%");
            try (ResultSet rs = st.executeQuery()) {
                List<User> users = new ArrayList<>();
                while (rs.next()) {
                    users.add(mapUser(rs));
                }
                return users;
            }
        }
    }

    static User mapUser(ResultSet rs) throws SQLException {
        User u = new User();
        u.setId(rs.getInt("id"));
        u.setUsername(rs.getString("username"));
        u.setDisplayName(rs.getString("display_name"));
        u.setPasswordHash(rs.getString("password_hash"));
        u.setSalt(rs.getString("salt"));
        u.setRole(rs.getString("role"));
        u.setPassengerId(Rows.getInteger(rs, "passenger_id"));
        u.setBlocked(rs.getInt("blocked") == 1);
        return u;
    }
}
