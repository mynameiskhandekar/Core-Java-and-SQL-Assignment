package com.banking.dao;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;

public class AuditDao {

    public void insertAudit(Connection conn, String transactionId, String thread, String operation,
                            String result, long durationMs, String message) throws SQLException {
        String sql = "INSERT INTO transaction_audit (transaction_id, thread_name, operation, result, "
                + "duration_ms, message) VALUES (?, ?, ?, ?, ?, ?)";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, transactionId);
            ps.setString(2, thread);
            ps.setString(3, operation);
            ps.setString(4, result);
            ps.setLong(5, durationMs);
            ps.setString(6, truncate(message));
            ps.executeUpdate();
        }
    }

    public void insertFailure(Connection conn, String transactionId, String category, String reason)
            throws SQLException {
        String sql = "INSERT INTO failed_transaction (transaction_id, error_category, reason) VALUES (?, ?, ?)";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, transactionId);
            ps.setString(2, category);
            ps.setString(3, truncate(reason));
            ps.executeUpdate();
        }
    }

    private String truncate(String s) {
        return s == null ? null : (s.length() > 255 ? s.substring(0, 255) : s);
    }
}