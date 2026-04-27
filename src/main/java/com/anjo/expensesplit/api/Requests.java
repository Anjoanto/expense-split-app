package com.anjo.expensesplit.api;

import java.math.BigDecimal;
import java.util.List;

public final class Requests {
  private Requests() {}

  public record RegisterRequest(String name, String email, String password) {}

  public record LoginRequest(String email, String password) {}

  public record CreateGroupRequest(String name) {}

  public record AddMemberRequest(String email) {}

  public record AddExpenseRequest(
      String title,
      BigDecimal amount,
      Long paidBy,
      List<Long> participantIds) {}

  public record SettleRequest(Long toUserId, BigDecimal amount) {}
}
