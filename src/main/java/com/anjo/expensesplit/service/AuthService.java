package com.anjo.expensesplit.service;

import com.anjo.expensesplit.model.Models;
import io.micronaut.http.HttpStatus;
import io.micronaut.http.exceptions.HttpStatusException;
import jakarta.inject.Singleton;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.Base64;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@Singleton
public class AuthService {
  private final DbService dbService;
  private final Map<String, Long> sessions = new ConcurrentHashMap<>();

  public AuthService(DbService dbService) {
    this.dbService = dbService;
  }

  public Models.User register(String name, String email, String password) {
    if (isBlank(name) || isBlank(email) || isBlank(password)) {
      throw new HttpStatusException(HttpStatus.BAD_REQUEST, "name, email, password are required");
    }
    String cleanEmail = email.trim().toLowerCase();
    if (findUserByEmail(cleanEmail) != null) {
      throw new HttpStatusException(HttpStatus.CONFLICT, "Email already registered");
    }

    try (Connection conn = dbService.connection();
         PreparedStatement ps = conn.prepareStatement(
             "INSERT INTO users(name, email, password_hash) VALUES(?,?,?)",
             PreparedStatement.RETURN_GENERATED_KEYS)) {
      ps.setString(1, name.trim());
      ps.setString(2, cleanEmail);
      ps.setString(3, hash(password));
      ps.executeUpdate();

      try (ResultSet rs = ps.getGeneratedKeys()) {
        rs.next();
        return new Models.User(rs.getLong(1), name.trim(), cleanEmail);
      }
    } catch (Exception e) {
      throw new HttpStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Failed to register user");
    }
  }

  public Models.LoginResponse login(String email, String password) {
    if (isBlank(email) || isBlank(password)) {
      throw new HttpStatusException(HttpStatus.BAD_REQUEST, "email and password are required");
    }
    String cleanEmail = email.trim().toLowerCase();
    try (Connection conn = dbService.connection();
         PreparedStatement ps = conn.prepareStatement(
             "SELECT id, name, email, password_hash FROM users WHERE email = ?")) {
      ps.setString(1, cleanEmail);
      try (ResultSet rs = ps.executeQuery()) {
        if (!rs.next()) {
          throw new HttpStatusException(HttpStatus.UNAUTHORIZED, "Invalid credentials");
        }
        if (!hash(password).equals(rs.getString("password_hash"))) {
          throw new HttpStatusException(HttpStatus.UNAUTHORIZED, "Invalid credentials");
        }
        long userId = rs.getLong("id");
        String token = UUID.randomUUID().toString();
        sessions.put(token, userId);
        Models.User user = new Models.User(userId, rs.getString("name"), rs.getString("email"));
        return new Models.LoginResponse(token, user);
      }
    } catch (HttpStatusException e) {
      throw e;
    } catch (Exception e) {
      throw new HttpStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Failed to login");
    }
  }

  public long requireUserId(String authorization) {
    if (isBlank(authorization) || !authorization.startsWith("Bearer ")) {
      throw new HttpStatusException(HttpStatus.UNAUTHORIZED, "Missing Bearer token");
    }
    String token = authorization.substring("Bearer ".length()).trim();
    Long userId = sessions.get(token);
    if (userId == null) {
      throw new HttpStatusException(HttpStatus.UNAUTHORIZED, "Invalid token");
    }
    return userId;
  }

  public Models.User findUserByEmail(String email) {
    try (Connection conn = dbService.connection();
         PreparedStatement ps =
             conn.prepareStatement("SELECT id, name, email FROM users WHERE email = ?")) {
      ps.setString(1, email.trim().toLowerCase());
      try (ResultSet rs = ps.executeQuery()) {
        if (!rs.next()) {
          return null;
        }
        return new Models.User(rs.getLong("id"), rs.getString("name"), rs.getString("email"));
      }
    } catch (Exception e) {
      throw new HttpStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Failed to load user");
    }
  }

  public Models.User findUserById(long id) {
    try (Connection conn = dbService.connection();
         PreparedStatement ps =
             conn.prepareStatement("SELECT id, name, email FROM users WHERE id = ?")) {
      ps.setLong(1, id);
      try (ResultSet rs = ps.executeQuery()) {
        if (!rs.next()) {
          return null;
        }
        return new Models.User(rs.getLong("id"), rs.getString("name"), rs.getString("email"));
      }
    } catch (Exception e) {
      throw new HttpStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Failed to load user");
    }
  }

  private static boolean isBlank(String value) {
    return value == null || value.trim().isEmpty();
  }

  private static String hash(String raw) {
    try {
      MessageDigest md = MessageDigest.getInstance("SHA-256");
      byte[] bytes = md.digest(raw.getBytes(StandardCharsets.UTF_8));
      return Base64.getEncoder().encodeToString(bytes);
    } catch (Exception e) {
      throw new IllegalStateException("Hash error", e);
    }
  }
}
