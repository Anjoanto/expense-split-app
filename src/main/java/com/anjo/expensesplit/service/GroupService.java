package com.anjo.expensesplit.service;

import com.anjo.expensesplit.model.Models;
import io.micronaut.http.HttpStatus;
import io.micronaut.http.exceptions.HttpStatusException;
import jakarta.inject.Singleton;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Singleton
public class GroupService {
  private final DbService dbService;
  private final AuthService authService;

  public GroupService(DbService dbService, AuthService authService) {
    this.dbService = dbService;
    this.authService = authService;
  }

  public Models.Group createGroup(long userId, String name) {
    if (name == null || name.trim().isEmpty()) {
      throw new HttpStatusException(HttpStatus.BAD_REQUEST, "Group name is required");
    }
    try (Connection conn = dbService.connection()) {
      long groupId;
      try (PreparedStatement ps = conn.prepareStatement(
          "INSERT INTO groups_tbl(name, created_by) VALUES(?,?)",
          PreparedStatement.RETURN_GENERATED_KEYS)) {
        ps.setString(1, name.trim());
        ps.setLong(2, userId);
        ps.executeUpdate();
        try (ResultSet rs = ps.getGeneratedKeys()) {
          rs.next();
          groupId = rs.getLong(1);
        }
      }
      addMemberById(conn, groupId, userId, "owner");
      return new Models.Group(groupId, name.trim(), userId);
    } catch (Exception e) {
      throw new HttpStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Failed to create group");
    }
  }

  public void addMember(long requesterId, long groupId, String email) {
    ensureMember(requesterId, groupId);
    Models.User user = authService.findUserByEmail(email);
    if (user == null) {
      throw new HttpStatusException(HttpStatus.NOT_FOUND, "User not found for email");
    }
    try (Connection conn = dbService.connection()) {
      addMemberById(conn, groupId, user.id(), "member");
    } catch (Exception e) {
      throw new HttpStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Failed to add member");
    }
  }

  public List<Models.GroupSummary> listMyGroups(long userId) {
    List<Models.GroupSummary> list = new ArrayList<>();
    try (Connection conn = dbService.connection();
         PreparedStatement ps = conn.prepareStatement("""
           SELECT g.id, g.name,
                  (SELECT COUNT(*) FROM group_members gm2 WHERE gm2.group_id = g.id) AS members,
                  (SELECT COUNT(*) FROM expenses e WHERE e.group_id = g.id) AS expenses
           FROM groups_tbl g
           JOIN group_members gm ON gm.group_id = g.id
           WHERE gm.user_id = ?
           ORDER BY g.id DESC
         """)) {
      ps.setLong(1, userId);
      try (ResultSet rs = ps.executeQuery()) {
        while (rs.next()) {
          list.add(new Models.GroupSummary(
              rs.getLong("id"),
              rs.getString("name"),
              rs.getInt("members"),
              rs.getInt("expenses")));
        }
      }
      return list;
    } catch (Exception e) {
      throw new HttpStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Failed to list groups");
    }
  }

  public Models.Expense addExpense(
      long requesterId,
      long groupId,
      String title,
      BigDecimal amount,
      Long paidBy,
      List<Long> participantIds) {
    ensureMember(requesterId, groupId);
    if (title == null || title.trim().isEmpty() || amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
      throw new HttpStatusException(HttpStatus.BAD_REQUEST, "title and positive amount are required");
    }

    long payer = paidBy != null ? paidBy : requesterId;
    if (!isMember(groupId, payer)) {
      throw new HttpStatusException(HttpStatus.BAD_REQUEST, "paidBy user is not a group member");
    }

    List<Long> participants = participantIds != null && !participantIds.isEmpty()
        ? participantIds
        : groupMembers(groupId);
    for (Long participant : participants) {
      if (!isMember(groupId, participant)) {
        throw new HttpStatusException(HttpStatus.BAD_REQUEST, "participant is not in group");
      }
    }

    BigDecimal each = amount.divide(BigDecimal.valueOf(participants.size()), 2, RoundingMode.HALF_UP);
    try (Connection conn = dbService.connection()) {
      long expenseId;
      try (PreparedStatement ps = conn.prepareStatement(
          "INSERT INTO expenses(group_id, title, amount, paid_by) VALUES(?,?,?,?)",
          PreparedStatement.RETURN_GENERATED_KEYS)) {
        ps.setLong(1, groupId);
        ps.setString(2, title.trim());
        ps.setBigDecimal(3, amount.setScale(2, RoundingMode.HALF_UP));
        ps.setLong(4, payer);
        ps.executeUpdate();
        try (ResultSet rs = ps.getGeneratedKeys()) {
          rs.next();
          expenseId = rs.getLong(1);
        }
      }

      try (PreparedStatement ps = conn.prepareStatement(
          "INSERT INTO expense_splits(expense_id, user_id, amount_owed) VALUES(?,?,?)")) {
        for (Long participant : participants) {
          ps.setLong(1, expenseId);
          ps.setLong(2, participant);
          ps.setBigDecimal(3, each);
          ps.addBatch();
        }
        ps.executeBatch();
      }

      return new Models.Expense(expenseId, groupId, title.trim(), amount.setScale(2, RoundingMode.HALF_UP), payer, Instant.now());
    } catch (Exception e) {
      throw new HttpStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Failed to add expense");
    }
  }

  public List<Models.ExpenseView> listExpenses(long requesterId, long groupId) {
    ensureMember(requesterId, groupId);
    List<Models.ExpenseView> out = new ArrayList<>();
    try (Connection conn = dbService.connection();
         PreparedStatement ps = conn.prepareStatement("""
           SELECT e.id, e.title, e.amount, e.created_at, u.name AS paid_by_name
           FROM expenses e
           JOIN users u ON u.id = e.paid_by
           WHERE e.group_id = ?
           ORDER BY e.id DESC
         """)) {
      ps.setLong(1, groupId);
      try (ResultSet rs = ps.executeQuery()) {
        while (rs.next()) {
          long expenseId = rs.getLong("id");
          out.add(new Models.ExpenseView(
              expenseId,
              rs.getString("title"),
              rs.getBigDecimal("amount"),
              rs.getString("paid_by_name"),
              rs.getTimestamp("created_at").toInstant(),
              expenseSplits(conn, expenseId)));
        }
      }
      return out;
    } catch (Exception e) {
      throw new HttpStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Failed to list expenses");
    }
  }

  public List<Models.BalanceView> balances(long requesterId, long groupId) {
    ensureMember(requesterId, groupId);
    Map<String, BigDecimal> ledger = new HashMap<>();
    try (Connection conn = dbService.connection();
         PreparedStatement ps = conn.prepareStatement("""
           SELECT e.paid_by, es.user_id, es.amount_owed
           FROM expenses e
           JOIN expense_splits es ON es.expense_id = e.id
           WHERE e.group_id = ?
         """)) {
      ps.setLong(1, groupId);
      try (ResultSet rs = ps.executeQuery()) {
        while (rs.next()) {
          long toUser = rs.getLong("paid_by");
          long fromUser = rs.getLong("user_id");
          if (fromUser == toUser) {
            continue;
          }
          String key = fromUser + "->" + toUser;
          ledger.put(key, ledger.getOrDefault(key, BigDecimal.ZERO).add(rs.getBigDecimal("amount_owed")));
        }
      }

      try (PreparedStatement sp = conn.prepareStatement(
          "SELECT from_user, to_user, amount FROM settlements WHERE group_id = ?")) {
        sp.setLong(1, groupId);
        try (ResultSet rs = sp.executeQuery()) {
          while (rs.next()) {
            String key = rs.getLong("from_user") + "->" + rs.getLong("to_user");
            ledger.put(key, ledger.getOrDefault(key, BigDecimal.ZERO).subtract(rs.getBigDecimal("amount")));
          }
        }
      }

      List<Models.BalanceView> balances = new ArrayList<>();
      for (Map.Entry<String, BigDecimal> entry : ledger.entrySet()) {
        BigDecimal amount = entry.getValue().setScale(2, RoundingMode.HALF_UP);
        if (amount.compareTo(BigDecimal.ZERO) <= 0) {
          continue;
        }
        String[] sides = entry.getKey().split("->");
        long from = Long.parseLong(sides[0]);
        long to = Long.parseLong(sides[1]);
        Models.User fromUser = authService.findUserById(from);
        Models.User toUser = authService.findUserById(to);
        balances.add(new Models.BalanceView(
            fromUser != null ? fromUser.name() : ("User " + from),
            toUser != null ? toUser.name() : ("User " + to),
            amount));
      }
      return balances;
    } catch (Exception e) {
      throw new HttpStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Failed to compute balances");
    }
  }

  public Models.Settlement settle(long requesterId, long groupId, long toUserId, BigDecimal amount) {
    ensureMember(requesterId, groupId);
    if (!isMember(groupId, toUserId)) {
      throw new HttpStatusException(HttpStatus.BAD_REQUEST, "Recipient is not in the group");
    }
    if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
      throw new HttpStatusException(HttpStatus.BAD_REQUEST, "Settlement amount must be positive");
    }
    try (Connection conn = dbService.connection();
         PreparedStatement ps = conn.prepareStatement(
             "INSERT INTO settlements(group_id, from_user, to_user, amount) VALUES(?,?,?,?)",
             PreparedStatement.RETURN_GENERATED_KEYS)) {
      ps.setLong(1, groupId);
      ps.setLong(2, requesterId);
      ps.setLong(3, toUserId);
      ps.setBigDecimal(4, amount.setScale(2, RoundingMode.HALF_UP));
      ps.executeUpdate();
      try (ResultSet rs = ps.getGeneratedKeys()) {
        rs.next();
        return new Models.Settlement(
            rs.getLong(1),
            groupId,
            requesterId,
            toUserId,
            amount.setScale(2, RoundingMode.HALF_UP),
            Instant.now());
      }
    } catch (Exception e) {
      throw new HttpStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Failed to add settlement");
    }
  }

  private void ensureMember(long userId, long groupId) {
    if (!isMember(groupId, userId)) {
      throw new HttpStatusException(HttpStatus.FORBIDDEN, "User is not a member of this group");
    }
  }

  private boolean isMember(long groupId, long userId) {
    try (Connection conn = dbService.connection();
         PreparedStatement ps = conn.prepareStatement(
             "SELECT 1 FROM group_members WHERE group_id = ? AND user_id = ?")) {
      ps.setLong(1, groupId);
      ps.setLong(2, userId);
      try (ResultSet rs = ps.executeQuery()) {
        return rs.next();
      }
    } catch (Exception e) {
      throw new HttpStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Membership lookup failed");
    }
  }

  private List<Long> groupMembers(long groupId) {
    List<Long> members = new ArrayList<>();
    try (Connection conn = dbService.connection();
         PreparedStatement ps = conn.prepareStatement(
             "SELECT user_id FROM group_members WHERE group_id = ?")) {
      ps.setLong(1, groupId);
      try (ResultSet rs = ps.executeQuery()) {
        while (rs.next()) {
          members.add(rs.getLong("user_id"));
        }
      }
      return members;
    } catch (Exception e) {
      throw new HttpStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Failed to load members");
    }
  }

  private void addMemberById(Connection conn, long groupId, long userId, String role) throws Exception {
    try (PreparedStatement ps = conn.prepareStatement(
        "INSERT IGNORE INTO group_members(group_id, user_id, role_name) VALUES(?,?,?)")) {
      ps.setLong(1, groupId);
      ps.setLong(2, userId);
      ps.setString(3, role);
      ps.executeUpdate();
    }
  }

  private List<Models.SplitView> expenseSplits(Connection conn, long expenseId) throws Exception {
    List<Models.SplitView> out = new ArrayList<>();
    try (PreparedStatement ps = conn.prepareStatement("""
      SELECT u.name, es.amount_owed
      FROM expense_splits es
      JOIN users u ON u.id = es.user_id
      WHERE es.expense_id = ?
      ORDER BY u.name
    """)) {
      ps.setLong(1, expenseId);
      try (ResultSet rs = ps.executeQuery()) {
        while (rs.next()) {
          out.add(new Models.SplitView(rs.getString("name"), rs.getBigDecimal("amount_owed")));
        }
      }
    }
    return out;
  }
}
