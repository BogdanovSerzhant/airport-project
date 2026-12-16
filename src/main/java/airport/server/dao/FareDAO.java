package airport.server.dao;

import airport.common.model.FareType;
import airport.common.model.FlightFare;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

// Доступ к таблицам fare_types и flight_fares. Соединением управляет вызывающий код.
public class FareDAO {

    public List<FareType> fareTypes(Connection c) throws SQLException {
        try (PreparedStatement st = c.prepareStatement("SELECT * FROM fare_types ORDER BY rowid");
             ResultSet rs = st.executeQuery()) {
            List<FareType> list = new ArrayList<>();
            while (rs.next()) {
                list.add(mapFareType(rs));
            }
            return list;
        }
    }

    public FareType fareType(Connection c, String code) throws SQLException {
        try (PreparedStatement st = c.prepareStatement("SELECT * FROM fare_types WHERE code = ?")) {
            st.setString(1, code);
            try (ResultSet rs = st.executeQuery()) {
                return rs.next() ? mapFareType(rs) : null;
            }
        }
    }

    public void insertFareType(Connection c, FareType f) throws SQLException {
        String sql = "INSERT INTO fare_types (code, name, cabin_class, checked_bags, bag_max_kg, carry_on_kg, "
                + "free_seat_choice, refundable) VALUES (?, ?, ?, ?, ?, ?, ?, ?)";
        try (PreparedStatement st = c.prepareStatement(sql)) {
            st.setString(1, f.getCode());
            st.setString(2, f.getName());
            st.setString(3, f.getCabinClass());
            st.setInt(4, f.getCheckedBags());
            st.setInt(5, f.getBagMaxKg());
            st.setInt(6, f.getCarryOnKg());
            st.setInt(7, f.isFreeSeatChoice() ? 1 : 0);
            st.setInt(8, f.isRefundable() ? 1 : 0);
            st.executeUpdate();
        }
    }

    public List<FlightFare> flightFares(Connection c, int flightId) throws SQLException {
        try (PreparedStatement st = c.prepareStatement(
                "SELECT * FROM flight_fares WHERE flight_id = ? ORDER BY price")) {
            st.setInt(1, flightId);
            try (ResultSet rs = st.executeQuery()) {
                List<FlightFare> list = new ArrayList<>();
                while (rs.next()) {
                    FlightFare f = new FlightFare();
                    f.setFlightId(rs.getInt("flight_id"));
                    f.setFareCode(rs.getString("fare_code"));
                    f.setPrice(rs.getDouble("price"));
                    list.add(f);
                }
                return list;
            }
        }
    }

    public void deleteFlightFare(Connection c, int flightId, String fareCode) throws SQLException {
        try (PreparedStatement st = c.prepareStatement(
                "DELETE FROM flight_fares WHERE flight_id = ? AND fare_code = ?")) {
            st.setInt(1, flightId);
            st.setString(2, fareCode);
            st.executeUpdate();
        }
    }

    public void upsertFlightFare(Connection c, int flightId, String fareCode, double price) throws SQLException {
        String sql = "INSERT INTO flight_fares (flight_id, fare_code, price) VALUES (?, ?, ?) "
                + "ON CONFLICT (flight_id, fare_code) DO UPDATE SET price = excluded.price";
        try (PreparedStatement st = c.prepareStatement(sql)) {
            st.setInt(1, flightId);
            st.setString(2, fareCode);
            st.setDouble(3, price);
            st.executeUpdate();
        }
    }

    private static FareType mapFareType(ResultSet rs) throws SQLException {
        FareType f = new FareType();
        f.setCode(rs.getString("code"));
        f.setName(rs.getString("name"));
        f.setCabinClass(rs.getString("cabin_class"));
        f.setCheckedBags(rs.getInt("checked_bags"));
        f.setBagMaxKg(rs.getInt("bag_max_kg"));
        f.setCarryOnKg(rs.getInt("carry_on_kg"));
        f.setFreeSeatChoice(rs.getInt("free_seat_choice") == 1);
        f.setRefundable(rs.getInt("refundable") == 1);
        return f;
    }
}
