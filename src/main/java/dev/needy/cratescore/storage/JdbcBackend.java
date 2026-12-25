package dev.needy.cratescore.storage;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.HashMap;
import java.util.Map;

/** SQLite / MySQL backend using a single key-value table. Drivers are bundled with Paper. */
final class JdbcBackend implements Storage.Backend {
    private final String url;
    private final String user;
    private final String pass;
    private final String table;
    private Connection conn;

    JdbcBackend(String driver, String url, String user, String pass, String table) throws Exception {
        Class.forName(driver);
        this.url = url;
        this.user = user;
        this.pass = pass;
        this.table = table;
        try (Statement st = connection().createStatement()) {
            st.executeUpdate("CREATE TABLE IF NOT EXISTS " + table + " (k VARCHAR(190) NOT NULL PRIMARY KEY, v TEXT NOT NULL)");
        }
    }

    private synchronized Connection connection() throws SQLException {
        if (conn == null || conn.isClosed() || !conn.isValid(2)) {
            conn = user == null ? DriverManager.getConnection(url) : DriverManager.getConnection(url, user, pass);
        }
        return conn;
    }

    @Override
    public synchronized Map<String, String> loadAll() throws Exception {
        Map<String, String> out = new HashMap<>();
        try (Statement st = connection().createStatement(); ResultSet rs = st.executeQuery("SELECT k, v FROM " + table)) {
            while (rs.next()) out.put(rs.getString(1), rs.getString(2));
        }
        return out;
    }

    @Override
    public synchronized void put(String k, String v) throws Exception {
        try (PreparedStatement ps = connection().prepareStatement("REPLACE INTO " + table + " (k, v) VALUES (?, ?)")) {
            ps.setString(1, k);
            ps.setString(2, v);
            ps.executeUpdate();
        }
    }

    @Override
    public synchronized void delete(String k) throws Exception {
        try (PreparedStatement ps = connection().prepareStatement("DELETE FROM " + table + " WHERE k = ?")) {
            ps.setString(1, k);
            ps.executeUpdate();
        }
    }

    @Override
    public synchronized void close() {
        try {
            if (conn != null) conn.close();
        } catch (SQLException ignored) {
        }
    }
}
