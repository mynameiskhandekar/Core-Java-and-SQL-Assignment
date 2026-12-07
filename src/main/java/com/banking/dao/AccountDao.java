package com.banking.dao;

import com.banking.exception.InsufficientBalanceException;
import com.banking.model.Account;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Optional;

public class AccountDao {

    /** Pessimistic lock: the row stays locked until the surrounding DB transaction ends. */
    public Optional<Account> findForUpdate(Connection conn, String accountId) throws SQLException {
        String sql = "SELECT account_id, balance, status FROM account WHERE account_id = ? FOR UPDATE";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, accountId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) return Optional.empty();
                return Optional.of(new Account(rs.getString("account_id"),
                        rs.getBigDecimal("balance"), rs.getString("status")));
            }
        }
    }

    public void credit(Connection conn, String accountId, BigDecimal amount) throws SQLException {
        String sql = "UPDATE account SET balance = balance + ? WHERE account_id = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setBigDecimal(1, amount);
            ps.setString(2, accountId);
            ps.executeUpdate();
        }
    }

    /** Defence in depth: the WHERE clause refuses to go below zero even if the Java check had a bug. */
    public void debit(Connection conn, String accountId, BigDecimal amount) throws SQLException {
        String sql = "UPDATE account SET balance = balance - ? WHERE account_id = ? AND balance >= ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setBigDecimal(1, amount);
            ps.setString(2, accountId);
            ps.setBigDecimal(3, amount);
            if (ps.executeUpdate() != 1) {
                throw new InsufficientBalanceException(accountId);
            }
        }
    }
}