package airport.server.dao;

import airport.common.model.Passenger;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

// Доступ к таблице passengers. Соединением управляет вызывающий код.
public class PassengerDAO {

    public Passenger findById(Connection c, int id) throws SQLException {
        try (PreparedStatement st = c.prepareStatement("SELECT * FROM passengers WHERE id = ?")) {
            st.setInt(1, id);
            try (ResultSet rs = st.executeQuery()) {
                return rs.next() ? mapPassenger(rs) : null;
            }
        }
    }

    public Passenger findByPassport(Connection c, String passportNumber) throws SQLException {
        try (PreparedStatement st = c.prepareStatement("SELECT * FROM passengers WHERE passport_number = ?")) {
            st.setString(1, passportNumber);
            try (ResultSet rs = st.executeQuery()) {
                return rs.next() ? mapPassenger(rs) : null;
            }
        }
    }

    // Поиск по фамилии, имени или номеру паспорта.
    public List<Passenger> search(Connection c, String query) throws SQLException {
        String sql = "SELECT * FROM passengers WHERE last_name LIKE ? OR first_name LIKE ? "
                + "OR passport_number LIKE ? ORDER BY last_name, first_name";
        try (PreparedStatement st = c.prepareStatement(sql)) {
            String value = "%" + query + "%";
            for (int i = 1; i <= 3; i++) {
                st.setString(i, value);
            }
            try (ResultSet rs = st.executeQuery()) {
                List<Passenger> list = new ArrayList<>();
                while (rs.next()) {
                    list.add(mapPassenger(rs));
                }
                return list;
            }
        }
    }

    // Возвращает id нового пассажира.
    public int insert(Connection c, Passenger p) throws SQLException {
        String sql = "INSERT INTO passengers (first_name, last_name, passport_number, phone, email, anonymized) "
                + "VALUES (?, ?, ?, ?, ?, ?)";
        try (PreparedStatement st = c.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            fill(st, p);
            st.executeUpdate();
            try (ResultSet keys = st.getGeneratedKeys()) {
                keys.next();
                return keys.getInt(1);
            }
        }
    }

    public void update(Connection c, Passenger p) throws SQLException {
        String sql = "UPDATE passengers SET first_name = ?, last_name = ?, passport_number = ?, "
                + "phone = ?, email = ?, anonymized = ? WHERE id = ?";
        try (PreparedStatement st = c.prepareStatement(sql)) {
            fill(st, p);
            st.setInt(7, p.getId());
            st.executeUpdate();
        }
    }

    public void delete(Connection c, int id) throws SQLException {
        try (PreparedStatement st = c.prepareStatement("DELETE FROM passengers WHERE id = ?")) {
            st.setInt(1, id);
            st.executeUpdate();
        }
    }

    static Passenger mapPassenger(ResultSet rs) throws SQLException {
        Passenger p = new Passenger();
        p.setId(rs.getInt("id"));
        p.setFirstName(rs.getString("first_name"));
        p.setLastName(rs.getString("last_name"));
        p.setPassportNumber(rs.getString("passport_number"));
        p.setPhone(rs.getString("phone"));
        p.setEmail(rs.getString("email"));
        p.setAnonymized(rs.getInt("anonymized") == 1);
        return p;
    }

    private static void fill(PreparedStatement st, Passenger p) throws SQLException {
        st.setString(1, p.getFirstName());
        st.setString(2, p.getLastName());
        st.setString(3, p.getPassportNumber());
        st.setString(4, p.getPhone());
        st.setString(5, p.getEmail());
        st.setInt(6, p.isAnonymized() ? 1 : 0);
    }
}
