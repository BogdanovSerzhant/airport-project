package airport.server.dao;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;

// Вспомогательные методы для чтения и записи NULL-able числовых колонок.
final class Rows {

    private Rows() {
    }

    static Integer getInteger(ResultSet rs, String column) throws SQLException {
        int v = rs.getInt(column);
        return rs.wasNull() ? null : v;
    }

    static Double getDouble(ResultSet rs, String column) throws SQLException {
        double v = rs.getDouble(column);
        return rs.wasNull() ? null : v;
    }

    static void setInteger(PreparedStatement st, int index, Integer v) throws SQLException {
        if (v == null) {
            st.setNull(index, Types.INTEGER);
        } else {
            st.setInt(index, v);
        }
    }

    static void setDouble(PreparedStatement st, int index, Double v) throws SQLException {
        if (v == null) {
            st.setNull(index, Types.REAL);
        } else {
            st.setDouble(index, v);
        }
    }
}
