package com.anjo.expensesplit.api;

import com.anjo.expensesplit.model.Models;
import com.anjo.expensesplit.service.AuthService;
import com.anjo.expensesplit.service.GroupService;
import io.micronaut.http.annotation.Body;
import io.micronaut.http.annotation.Controller;
import io.micronaut.http.annotation.Get;
import io.micronaut.http.annotation.Header;
import io.micronaut.http.annotation.PathVariable;
import io.micronaut.http.annotation.Post;
import java.util.List;

@Controller("/api/groups")
public class GroupController {
  private final AuthService authService;
  private final GroupService groupService;

  public GroupController(AuthService authService, GroupService groupService) {
    this.authService = authService;
    this.groupService = groupService;
  }

  @Get
  public List<Models.GroupSummary> myGroups(@Header("Authorization") String auth) {
    long userId = authService.requireUserId(auth);
    return groupService.listMyGroups(userId);
  }

  @Post
  public Models.Group create(
      @Header("Authorization") String auth,
      @Body Requests.CreateGroupRequest req) {
    long userId = authService.requireUserId(auth);
    return groupService.createGroup(userId, req.name());
  }

  @Post("/{groupId}/members")
  public void addMember(
      @Header("Authorization") String auth,
      @PathVariable long groupId,
      @Body Requests.AddMemberRequest req) {
    long userId = authService.requireUserId(auth);
    groupService.addMember(userId, groupId, req.email());
  }

  @Post("/{groupId}/expenses")
  public Models.Expense addExpense(
      @Header("Authorization") String auth,
      @PathVariable long groupId,
      @Body Requests.AddExpenseRequest req) {
    long userId = authService.requireUserId(auth);
    return groupService.addExpense(
        userId,
        groupId,
        req.title(),
        req.amount(),
        req.paidBy(),
        req.participantIds());
  }

  @Get("/{groupId}/expenses")
  public List<Models.ExpenseView> expenses(
      @Header("Authorization") String auth,
      @PathVariable long groupId) {
    long userId = authService.requireUserId(auth);
    return groupService.listExpenses(userId, groupId);
  }

  @Get("/{groupId}/balances")
  public List<Models.BalanceView> balances(
      @Header("Authorization") String auth,
      @PathVariable long groupId) {
    long userId = authService.requireUserId(auth);
    return groupService.balances(userId, groupId);
  }

  @Post("/{groupId}/settlements")
  public Models.Settlement settle(
      @Header("Authorization") String auth,
      @PathVariable long groupId,
      @Body Requests.SettleRequest req) {
    long userId = authService.requireUserId(auth);
    return groupService.settle(userId, groupId, req.toUserId(), req.amount());
  }
}
