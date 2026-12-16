package airport.server.dao;

import airport.common.model.CheckIn;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;

// Доступ к таблице check_ins. Соединением управляет вызывающий код.
public class CheckInDAO {

    public void insert(Connection c, CheckIn ci) throws SQLException {
        String sql = "INSERT INTO check_ins (booking_id, channel, checked_in_at, agent_id, document_checked, "
                + "boarding_pass_code) VALUES (?, ?, ?, ?, ?, ?)";
        try (PreparedStatement st = c.prepareStatement(sql)) {
            st.setInt(1, ci.getBookingId());
            st.setString(2, ci.getChannel());
            st.setString(3, ci.getCheckedInAt());
            if (ci.getAgentId() == null) {
                st.setNull(4, Types.INTEGER);
            } else {
                st.setInt(4, ci.getAgentId());
            }
            st.setInt(5, ci.isDocumentChecked() ? 1 : 0);
            st.setString(6, ci.getBoardingPassCode());
            st.executeUpdate();
        }
    }

    public CheckIn findByBooking(Connection c, int bookingId) throws SQLException {
        return findOne(c, "SELECT * FROM check_ins WHERE booking_id = ?", String.valueOf(bookingId));
    }

    public CheckIn findByCode(Connection c, String code) throws SQLException {
        return findOne(c, "SELECT * FROM check_ins WHERE boarding_pass_code = ?", code);
    }

    public void setBoarded(Connection c, int bookingId, String boardedAt) throws SQLException {
        try (PreparedStatement st = c.prepareStatement("UPDATE check_ins SET boarded_at = ? WHERE booking_id = ?")) {
            st.setString(1, boardedAt);
            st.setInt(2, bookingId);
            st.executeUpdate();
        }
    }

    private CheckIn findOne(Connection c, String sql, String param) throws SQLException {
        try (PreparedStatement st = c.prepareStatement(sql)) {
            st.setString(1, param);
            try (ResultSet rs = st.executeQuery()) {
                if (!rs.next()) {
                    return null;
                }
                CheckIn ci = new CheckIn();
                ci.setBookingId(rs.getInt("booking_id"));
                ci.setChannel(rs.getString("channel"));
                ci.setCheckedInAt(rs.getString("checked_in_at"));
                ci.setAgentId(Rows.getInteger(rs, "agent_id"));
                ci.setDocumentChecked(rs.getInt("document_checked") == 1);
                ci.setBoardingPassCode(rs.getString("boarding_pass_code"));
                ci.setBoardedAt(rs.getString("boarded_at"));
                return ci;
            }
        }
    }
}
