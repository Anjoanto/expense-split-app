package com.anjo.expensesplit.model;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public final class Models {
  private Models() {}

  public record User(long id, String name, String email) {}

  public record Group(long id, String name, long createdBy) {}

  public record Expense(long id, long groupId, String title, BigDecimal amount, long paidBy, Instant createdAt) {}

  public record ExpenseSplit(long id, long expenseId, long userId, BigDecimal amountOwed) {}

  public record Settlement(long id, long groupId, long fromUser, long toUser, BigDecimal amount, Instant createdAt) {}

  public record LoginResponse(String token, User user) {}

  public record GroupSummary(long id, String name, int members, int expenses) {}

  public record ExpenseView(
      long expenseId,
      String title,
      BigDecimal amount,
      String paidByName,
      Instant createdAt,
      List<SplitView> splits) {}

  public record SplitView(String userName, BigDecimal amountOwed) {}

  public record BalanceView(String fromUser, String toUser, BigDecimal amount) {}
}
