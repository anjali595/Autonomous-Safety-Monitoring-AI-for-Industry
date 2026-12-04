package com.industrialguard.service;

import com.industrialguard.dto.AuthResponse;
import com.industrialguard.dto.AuthUserResponse;
import com.industrialguard.dto.LoginRequest;
import com.industrialguard.dto.RegisterRequest;
import com.industrialguard.entity.AuthUser;
import com.industrialguard.repository.AuthUserRepository;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@Profile("!production & !presentation & !test")
public class AccountAuthService {
    private static final String ROLE = "SAFETY_OPERATOR";

    private final AuthUserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final JwtEncoder jwtEncoder;
    private final Duration tokenLifetime;
    private final String expectedStaffCode;

    public AccountAuthService(
            AuthUserRepository users,
            PasswordEncoder passwordEncoder,
            JwtEncoder jwtEncoder,
            @Value("${industrialguard.auth.token-ttl-minutes:720}") long tokenTtlMinutes,
            @Value("${industrialguard.auth.staff-code:FUTURE2026}") String expectedStaffCode) {
        if (tokenTtlMinutes < 5 || tokenTtlMinutes > 1440) {
            throw new IllegalArgumentException("AUTH_TOKEN_TTL_MINUTES must be between 5 and 1440.");
        }
        if (expectedStaffCode == null || expectedStaffCode.isBlank()) {
            throw new IllegalArgumentException("AUTH_STAFF_CODE must not be blank.");
        }
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.jwtEncoder = jwtEncoder;
        this.tokenLifetime = Duration.ofMinutes(tokenTtlMinutes);
        this.expectedStaffCode = expectedStaffCode;
    }

    @Transactional
    public AuthResponse register(RegisterRequest request) {
        if (!expectedStaffCode.equals(request.staffCode().trim())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The staff code is invalid.");
        }
        String email = normalizeEmail(request.email());
        String name = request.name().trim();
        if (request.password().getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new IllegalArgumentException("Password must be no more than 72 UTF-8 bytes.");
        }
        if (users.existsById(email)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "An account with this email already exists.");
        }

        AuthUser user = new AuthUser(email, name, passwordEncoder.encode(request.password()), Instant.now());
        try {
            users.saveAndFlush(user);
        } catch (DataIntegrityViolationException exception) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "An account with this email already exists.", exception);
        }
        return createToken(user);
    }

    @Transactional(readOnly = true)
    public AuthResponse login(LoginRequest request) {
        String email = normalizeEmail(request.email());
        AuthUser user = users.findById(email)
                .filter(account -> passwordEncoder.matches(request.password(), account.getPasswordHash()))
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.UNAUTHORIZED, "Email or password is incorrect."));
        return createToken(user);
    }

    @Transactional(readOnly = true)
    public AuthUserResponse findUser(String email) {
        return users.findById(normalizeEmail(email))
                .map(this::profile)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Account no longer exists."));
    }

    private AuthResponse createToken(AuthUser user) {
        Instant now = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer("industrialguard")
                .subject(user.getEmail())
                .issuedAt(now)
                .expiresAt(now.plus(tokenLifetime))
                .claim("name", user.getName())
                .claim("email", user.getEmail())
                .claim("realm_access", Map.of("roles", List.of(ROLE)))
                .build();
        String token = jwtEncoder.encode(JwtEncoderParameters.from(
                JwsHeader.with(MacAlgorithm.HS256).build(), claims)).getTokenValue();
        return new AuthResponse(token, tokenLifetime.toSeconds(), profile(user));
    }

    private AuthUserResponse profile(AuthUser user) {
        return new AuthUserResponse(user.getEmail(), user.getName(), ROLE);
    }

    private String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }
}
