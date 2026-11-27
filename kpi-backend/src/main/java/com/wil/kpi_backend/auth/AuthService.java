package com.wil.kpi_backend.auth;

import com.wil.kpi_backend.auth.dto.AuthResponse;
import com.wil.kpi_backend.auth.dto.ChangePasswordRequest;
import com.wil.kpi_backend.auth.dto.LoginRequest;
import com.wil.kpi_backend.common.ApiException;
import com.wil.kpi_backend.common.AuditService;
import com.wil.kpi_backend.common.enums.AuditAction;
import com.wil.kpi_backend.common.enums.AuditOutcome;
import com.wil.kpi_backend.user.UserRepository;
import com.wil.kpi_backend.user.SessionRepository;
import com.wil.kpi_backend.user.entities.Session;
import com.wil.kpi_backend.user.entities.User;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final SessionRepository sessionRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final CookieBearerTokenResolver tokenResolver;
    private final AuditService auditService;
    private final AuthProperties properties;

    public AuthService(UserRepository userRepository,
                       SessionRepository sessionRepository,
                       PasswordEncoder passwordEncoder,
                       JwtService jwtService,
                       CookieBearerTokenResolver tokenResolver,
                       AuditService auditService,
                       AuthProperties properties) {
        this.userRepository = userRepository;
        this.sessionRepository = sessionRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.tokenResolver = tokenResolver;
        this.auditService = auditService;
        this.properties = properties;
    }

    @Transactional
    public AuthResponse login(LoginRequest request, HttpServletResponse response) {
        User user = userRepository.findByUsername(request.getUsername()).orElse(null);
        if (user == null) {
            auditService.record(null, AuditAction.LOGIN_FAILED, "users", null, AuditOutcome.FAILURE);
            throw new ApiException(HttpStatus.UNAUTHORIZED, "INVALID_CREDENTIALS", "Invalid username or password.");
        }

        Instant now = Instant.now();
        if (!user.isActive()) {
            auditService.record(user.getId(), AuditAction.LOGIN_FAILED, "users",
                    user.getId().toString(), AuditOutcome.FAILURE);
            throw new ApiException(HttpStatus.FORBIDDEN, "ACCOUNT_INACTIVE", "This account is inactive.");
        }
        if (user.getLockedUntil() != null && user.getLockedUntil().isAfter(now)) {
            auditService.record(user.getId(), AuditAction.LOGIN_FAILED, "users",
                    user.getId().toString(), AuditOutcome.FAILURE);
            throw new ApiException(HttpStatus.LOCKED, "ACCOUNT_LOCKED",
                    "This account is temporarily locked. Try again later.");
        }

        if (!passwordEncoder.matches(request.getPassword(), user.getPasswordHash())) {
            recordFailedAttempt(user, now);
            throw new ApiException(HttpStatus.UNAUTHORIZED, "INVALID_CREDENTIALS", "Invalid username or password.");
        }

        user.setFailedAttempts(0);
        user.setLockedUntil(null);
        user.setUpdatedAt(now);
        userRepository.save(user);

        JwtService.IssuedToken issued = jwtService.issue(user);
        Session session = new Session();
        session.setId(issued.sessionId());
        session.setUser(user);
        session.setExpiresAt(issued.expiresAt());
        session.setLastActivity(now);
        sessionRepository.save(session);

        writeCookie(response, issued.token(), properties.getSessionTtl());
        auditService.record(user.getId(), AuditAction.LOGIN, "users", user.getId().toString(), AuditOutcome.SUCCESS);
        return toResponse(user);
    }

    @Transactional
    public void changePassword(ChangePasswordRequest request) {
        UUID userId = AuthSupport.currentUserId();
        if (userId == null) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "UNAUTHENTICATED", "Authentication is required.");
        }

        User user = userRepository.findById(userId).orElseThrow(() ->
                new ApiException(HttpStatus.UNAUTHORIZED, "UNAUTHENTICATED", "Authentication is required."));

        if (!passwordEncoder.matches(request.getCurrentPassword(), user.getPasswordHash())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_CURRENT_PASSWORD",
                    "Current password is incorrect.");
        }

        Instant now = Instant.now();
        user.setPasswordHash(passwordEncoder.encode(request.getNewPassword()));
        user.setMustChangePassword(false);
        user.setFailedAttempts(0);
        user.setLockedUntil(null);
        user.setUpdatedAt(now);
        userRepository.save(user);

        UUID currentSessionId = AuthSupport.currentSessionId();
        for (Session session : sessionRepository.findByUserId(userId)) {
            if (!session.getId().equals(currentSessionId) && session.getRevokedAt() == null) {
                session.setRevokedAt(now);
                sessionRepository.save(session);
            }
        }

        auditService.record(userId, AuditAction.PASSWORD_CHANGE, "users", userId.toString(), AuditOutcome.SUCCESS);
    }

    @Transactional
    public void logout(HttpServletRequest request, HttpServletResponse response) {
        String token = tokenResolver.resolve(request);
        if (token != null) {
            try {
                Jwt jwt = jwtService.decode(token);
                if (jwt.getId() != null) {
                    UUID sessionId = UUID.fromString(jwt.getId());
                    sessionRepository.findById(sessionId).ifPresent(session -> {
                        session.setRevokedAt(Instant.now());
                        sessionRepository.save(session);
                    });
                }
            } catch (JwtException | IllegalArgumentException ignored) {
            }
        }
        auditService.record(currentActorId(), AuditAction.LOGOUT, "sessions", null, AuditOutcome.SUCCESS);
        writeCookie(response, "", Duration.ZERO);
    }

    @Transactional(readOnly = true)
    public AuthResponse me() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !(authentication.getPrincipal() instanceof Jwt jwt)) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "UNAUTHENTICATED", "Authentication is required.");
        }
        UUID userId;
        try {
            userId = UUID.fromString(jwt.getSubject());
        } catch (IllegalArgumentException ex) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "UNAUTHENTICATED", "Authentication is required.");
        }
        Optional<User> found = userRepository.findById(userId);
        if (found.isEmpty() || !found.get().isActive()) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "UNAUTHENTICATED", "Authentication is required.");
        }
        return toResponse(found.get());
    }

    private void recordFailedAttempt(User user, Instant now) {
        int attempts = user.getFailedAttempts() + 1;
        if (attempts >= properties.getMaxFailedAttempts()) {
            user.setFailedAttempts(0);
            user.setLockedUntil(now.plus(properties.getLockDuration()));
        } else {
            user.setFailedAttempts(attempts);
        }
        user.setUpdatedAt(now);
        userRepository.save(user);
        auditService.record(user.getId(), AuditAction.LOGIN_FAILED, "users",
                user.getId().toString(), AuditOutcome.FAILURE);
    }

    private void writeCookie(HttpServletResponse response, String value, Duration maxAge) {
        ResponseCookie cookie = ResponseCookie.from(properties.getJwtCookieName(), value)
                .httpOnly(true)
                .secure(properties.isCookieSecure())
                .sameSite(properties.getCookieSameSite())
                .path("/")
                .maxAge(maxAge)
                .build();
        response.addHeader(HttpHeaders.SET_COOKIE, cookie.toString());
    }

    private UUID currentActorId() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.getPrincipal() instanceof Jwt jwt) {
            try {
                return UUID.fromString(jwt.getSubject());
            } catch (IllegalArgumentException ignored) {
                return null;
            }
        }
        return null;
    }

    private AuthResponse toResponse(User user) {
        return new AuthResponse(
                user.getId(),
                user.getUsername(),
                user.getName(),
                user.getEmail(),
                user.getRole(),
                user.isMustChangePassword()
        );
    }
}
