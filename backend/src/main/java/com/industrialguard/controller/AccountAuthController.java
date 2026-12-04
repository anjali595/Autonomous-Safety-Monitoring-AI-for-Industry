package com.industrialguard.controller;

import com.industrialguard.dto.AuthResponse;
import com.industrialguard.dto.AuthUserResponse;
import com.industrialguard.dto.LoginRequest;
import com.industrialguard.dto.RegisterRequest;
import com.industrialguard.service.AccountAuthService;
import jakarta.validation.Valid;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Profile("!production & !presentation & !test")
@RequestMapping("/api/v1/auth")
public class AccountAuthController {
    private final AccountAuthService auth;

    public AccountAuthController(AccountAuthService auth) {
        this.auth = auth;
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public AuthResponse register(@Valid @RequestBody RegisterRequest request) {
        return auth.register(request);
    }

    @PostMapping("/login")
    public AuthResponse login(@Valid @RequestBody LoginRequest request) {
        return auth.login(request);
    }

    @GetMapping("/me")
    public AuthUserResponse me(@AuthenticationPrincipal Jwt jwt) {
        return auth.findUser(jwt.getSubject());
    }
}
