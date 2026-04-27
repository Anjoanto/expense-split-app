package com.anjo.expensesplit.api;

import com.anjo.expensesplit.model.Models;
import com.anjo.expensesplit.service.AuthService;
import io.micronaut.http.annotation.Body;
import io.micronaut.http.annotation.Controller;
import io.micronaut.http.annotation.Post;

@Controller("/api/auth")
public class AuthController {
  private final AuthService authService;

  public AuthController(AuthService authService) {
    this.authService = authService;
  }

  @Post("/register")
  public Models.User register(@Body Requests.RegisterRequest req) {
    return authService.register(req.name(), req.email(), req.password());
  }

  @Post("/login")
  public Models.LoginResponse login(@Body Requests.LoginRequest req) {
    return authService.login(req.email(), req.password());
  }
}
