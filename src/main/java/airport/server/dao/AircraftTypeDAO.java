package airport.server.dao;

import airport.common.model.AircraftType;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

// Доступ к таблице aircraft_types. Соединением управляет вызывающий код.
public class AircraftTypeDAO {

    public List<AircraftType> findAll(Connection c) throws SQLException {
        try (PreparedStatement st = c.prepareStatement("SELECT * FROM aircraft_types ORDER BY id");
             ResultSet rs = st.executeQuery()) {
            List<AircraftType> list = new ArrayList<>();
            while (rs.next()) {
                list.add(map(rs));
            }
            return list;
        }
    }

    public AircraftType findById(Connection c, int id) throws SQLException {
        try (PreparedStatement st = c.prepareStatement("SELECT * FROM aircraft_types WHERE id = ?")) {
            st.setInt(1, id);
            try (ResultSet rs = st.executeQuery()) {
                return rs.next() ? map(rs) : null;
            }
        }
    }

    // Возвращает id нового типа ВС.
    public int insert(Connection c, AircraftType t) throws SQLException {
        String sql = "INSERT INTO aircraft_types (code, name, business_rows, business_layout, economy_rows, "
                + "economy_layout, exit_rows, checkin_desks) VALUES (?, ?, ?, ?, ?, ?, ?, ?)";
        try (PreparedStatement st = c.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            st.setString(1, t.getCode());
            st.setString(2, t.getName());
            st.setInt(3, t.getBusinessRows());
            st.setString(4, t.getBusinessLayout());
            st.setInt(5, t.getEconomyRows());
            st.setString(6, t.getEconomyLayout());
            st.setString(7, t.getExitRows());
            st.setInt(8, t.getCheckinDesks());
            st.executeUpdate();
            try (ResultSet keys = st.getGeneratedKeys()) {
                keys.next();
                return keys.getInt(1);
            }
        }
    }

    private static AircraftType map(ResultSet rs) throws SQLException {
        AircraftType t = new AircraftType();
        t.setId(rs.getInt("id"));
        t.setCode(rs.getString("code"));
        t.setName(rs.getString("name"));
        t.setBusinessRows(rs.getInt("business_rows"));
        t.setBusinessLayout(rs.getString("business_layout"));
        t.setEconomyRows(rs.getInt("economy_rows"));
        t.setEconomyLayout(rs.getString("economy_layout"));
        t.setExitRows(rs.getString("exit_rows"));
        t.setCheckinDesks(rs.getInt("checkin_desks"));
        return t;
    }
}
