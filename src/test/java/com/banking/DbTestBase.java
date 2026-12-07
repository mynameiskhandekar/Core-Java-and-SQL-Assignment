package com.banking;

import com.banking.config.Database;
import com.banking.model.TransactionRequest;
import com.banking.model.TransactionResult;
import com.banking.model.TransactionType;
import com.banking.service.TransactionService;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

abstract class DbTestBase {
    protected static TransactionService service;

    @BeforeAll
    static void createService() {
        service = new TransactionService(Database.dataSource());
    }

    /** Every test starts from the same known data. */
    @BeforeEach
    void resetData() throws SQLException {
        try (Connection c = Database.getConnection(); Statement s = c.createStatement()) {
            s.executeUpdate("DELETE FROM failed_transaction");
            s.executeUpdate("DELETE FROM transaction_audit");
            s.executeUpdate("DELETE FROM transactions");
            s.executeUpdate("DELETE FROM account");
            s.executeUpdate("DELETE FROM customer");
            s.executeUpdate("INSERT INTO customer (customer_id, name, email) VALUES (1, 'Test User', 't@example.com')");
            s.executeUpdate("INSERT INTO account (account_id, customer_id, balance, status) VALUES "
                    + "('ACC_A', 1, 10000.00, 'ACTIVE'), "
                    + "('ACC_B', 1, 10000.00, 'ACTIVE'), "
                    + "('ACC_INACTIVE', 1, 500.00, 'INACTIVE')");
        }
    }

    protected static TransactionResult deposit(String id, String account, String amount) {
        return service.process(new TransactionRequest(id, TransactionType.DEPOSIT, null, account,
                new BigDecimal(amount), "TEST"));
    }

    protected static TransactionResult withdraw(String id, String account, String amount) {
        return service.process(new TransactionRequest(id, TransactionType.WITHDRAWAL, account, null,
                new BigDecimal(amount), "TEST"));
    }

    protected static TransactionResult transfer(String id, String from, String to, String amount) {
        return service.process(new TransactionRequest(id, TransactionType.TRANSFER, from, to,
                new BigDecimal(amount), "TEST"));
    }

    protected static void setBalance(String account, String amount) throws SQLException {
        try (Connection c = Database.getConnection(); Statement s = c.createStatement()) {
            s.executeUpdate("UPDATE account SET balance = " + amount + " WHERE account_id = '" + account + "'");
        }
    }

    protected static BigDecimal balance(String account) throws SQLException {
        return new BigDecimal(scalar("SELECT balance FROM account WHERE account_id = '" + account + "'"));
    }

    protected static String scalar(String sql) throws SQLException {
        try (Connection c = Database.getConnection(); Statement s = c.createStatement();
             ResultSet rs = s.executeQuery(sql)) {
            return rs.next() ? rs.getString(1) : null;
        }
    }

    protected static boolean sameAmount(String expected, BigDecimal actual) {
        return new BigDecimal(expected).compareTo(actual) == 0;
    }
}