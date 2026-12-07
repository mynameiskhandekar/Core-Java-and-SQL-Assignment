package com.banking;

import com.banking.config.Database;
import com.banking.model.*;
import com.banking.service.TransactionService;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;

public class App {
    public static void main(String[] args) throws Exception {
        TransactionService svc = new TransactionService(Database.dataSource());

        run(svc, "T1", TransactionType.DEPOSIT,    null,      "ACC1001", "500.00");   // SUCCESS
        run(svc, "T2", TransactionType.WITHDRAWAL, "ACC1001", null,      "200.00");   // SUCCESS
        run(svc, "T3", TransactionType.TRANSFER,   "ACC1001", "ACC2001", "1000.00");  // SUCCESS
        run(svc, "T3", TransactionType.TRANSFER,   "ACC1001", "ACC2001", "1000.00");  // DUPLICATE
        run(svc, "T4", TransactionType.WITHDRAWAL, "ACC3002", null,      "100.00");   // REJECTED insufficient
        run(svc, "T5", TransactionType.WITHDRAWAL, "ACC3001", null,      "100.00");   // REJECTED inactive
        run(svc, "T6", TransactionType.DEPOSIT,    null,      "ACC9999", "100.00");   // REJECTED not found
        run(svc, "T7", TransactionType.DEPOSIT,    null,      "ACC1001", "-50.00");   // REJECTED invalid amount

        try (Connection c = Database.getConnection();
             Statement s = c.createStatement();
             ResultSet rs = s.executeQuery("SELECT account_id, balance FROM account ORDER BY account_id")) {
            System.out.println("--- Final balances ---");
            while (rs.next()) System.out.println(rs.getString(1) + " = " + rs.getBigDecimal(2));
        }
    }

    private static void run(TransactionService svc, String id, TransactionType type,
                            String src, String dst, String amount) {
        TransactionResult r = svc.process(
                new TransactionRequest(id, type, src, dst, new BigDecimal(amount), "ATM"));
        System.out.println(id + " -> " + r.status() + " | " + r.errorCategory() + " | " + r.message());
    }
}


//package com.banking;
//
//import com.banking.config.Database;
//import java.sql.Connection;
//import java.sql.ResultSet;
//import java.sql.Statement;
//
//public class App {
//    public static void main(String[] args) throws Exception {
//        try (Connection c = Database.getConnection();
//             Statement s = c.createStatement();
//             ResultSet rs = s.executeQuery("SELECT VERSION()")) {
//            rs.next();
//            System.out.println("Connected! MySQL version: " + rs.getString(1));
//        }
//    }
//}