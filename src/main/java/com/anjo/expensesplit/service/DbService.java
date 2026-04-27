package com.anjo.expensesplit.service;

import io.micronaut.context.event.StartupEvent;
import io.micronaut.runtime.event.annotation.EventListener;
import jakarta.inject.Singleton;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import javax.sql.DataSource;

@Singleton
public class DbService {
  private final DataSource dataSource;

  public DbService(DataSource dataSource) {
    this.dataSource = dataSource;
  }

  public Connection connection() throws SQLException {
    return dataSource.getConnection();
  }

  @EventListener
  void init(StartupEvent event) throws SQLException {
    try (Connection conn = connection(); Statement st = conn.createStatement()) {
      st.execute("""
        CREATE TABLE IF NOT EXISTS users (
          id BIGINT PRIMARY KEY AUTO_INCREMENT,
          name VARCHAR(120) NOT NULL,
          email VARCHAR(180) NOT NULL UNIQUE,
          password_hash VARCHAR(256) NOT NULL,
          created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
        )
      """);

      st.execute("""
        CREATE TABLE IF NOT EXISTS groups_tbl (
          id BIGINT PRIMARY KEY AUTO_INCREMENT,
          name VARCHAR(160) NOT NULL,
          created_by BIGINT NOT NULL,
          created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
        )
      """);

      st.execute("""
        CREATE TABLE IF NOT EXISTS group_members (
          group_id BIGINT NOT NULL,
          user_id BIGINT NOT NULL,
          role_name VARCHAR(40) DEFAULT 'member',
          created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
          PRIMARY KEY (group_id, user_id)
        )
      """);

      st.execute("""
        CREATE TABLE IF NOT EXISTS expenses (
          id BIGINT PRIMARY KEY AUTO_INCREMENT,
          group_id BIGINT NOT NULL,
          title VARCHAR(255) NOT NULL,
          amount DECIMAL(12,2) NOT NULL,
          paid_by BIGINT NOT NULL,
          created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
        )
      """);

      st.execute("""
        CREATE TABLE IF NOT EXISTS expense_splits (
          id BIGINT PRIMARY KEY AUTO_INCREMENT,
          expense_id BIGINT NOT NULL,
          user_id BIGINT NOT NULL,
          amount_owed DECIMAL(12,2) NOT NULL
        )
      """);

      st.execute("""
        CREATE TABLE IF NOT EXISTS settlements (
          id BIGINT PRIMARY KEY AUTO_INCREMENT,
          group_id BIGINT NOT NULL,
          from_user BIGINT NOT NULL,
          to_user BIGINT NOT NULL,
          amount DECIMAL(12,2) NOT NULL,
          created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
        )
      """);
    }
  }
}
