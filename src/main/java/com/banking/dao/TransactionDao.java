package com.banking.dao;

import com.banking.model.TransactionRequest;
import com.banking.model.TransactionStatus;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

public class TransactionDao {

    public boolean exists(Connection conn, String transactionId) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(
                "SELECT 1 FROM transactions WHERE transaction_id = ?")) {
            ps.setString(1, transactionId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    public void insert(Connection conn, TransactionRequest r, TransactionStatus status) throws SQLException {
        String sql = "INSERT INTO transactions (transaction_id, txn_type, amount, source_account, "
                + "destination_account, status, channel) VALUES (?, ?, ?, ?, ?, ?, ?)";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, r.transactionId());
            ps.setString(2, r.type().name());
            ps.setBigDecimal(3, r.amount());
            ps.setString(4, r.sourceAccount());
            ps.setString(5, r.destinationAccount());
            ps.setString(6, status.name());
            ps.setString(7, r.channel());
            ps.executeUpdate();
        }
    }
}