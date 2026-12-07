package com.banking.config;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;

import java.io.IOException;
import java.io.InputStream;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.Properties;
import javax.sql.DataSource;

public final class Database {
    private static final HikariDataSource DS = create();

    private Database() {}

    private static HikariDataSource create() {
        Properties p = new Properties();
        try (InputStream in = Database.class.getResourceAsStream("/application.properties")) {
            if (in == null) {
                throw new IllegalStateException("application.properties not found; copy the .example file");
            }
            p.load(in);
        } catch (IOException e) {
            throw new IllegalStateException("Cannot read application.properties", e);
        }
        HikariConfig cfg = new HikariConfig();
        cfg.setJdbcUrl(p.getProperty("db.url"));
        cfg.setUsername(p.getProperty("db.user"));
        cfg.setPassword(p.getProperty("db.password"));
        cfg.setMaximumPoolSize(Integer.getInteger("db.pool.size", Integer.parseInt(p.getProperty("db.pool.size", "20"))));
        return new HikariDataSource(cfg);
    }

    public static DataSource dataSource() { return DS; }

    public static Connection getConnection() throws SQLException { return DS.getConnection(); }
}