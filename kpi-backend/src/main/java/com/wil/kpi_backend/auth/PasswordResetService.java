package com.wil.kpi_backend.auth;

import com.wil.kpi_backend.common.ApiException;
import com.wil.kpi_backend.common.AuditService;
import com.wil.kpi_backend.common.EmailService;
import com.wil.kpi_backend.common.enums.AuditAction;
import com.wil.kpi_backend.common.enums.AuditOutcome;
import com.wil.kpi_backend.user.PasswordResetTokenRepository;
import com.wil.kpi_backend.user.SessionRepository;
import com.wil.kpi_backend.user.UserRepository;
import com.wil.kpi_backend.user.entities.PasswordResetToken;
import com.wil.kpi_backend.user.entities.Session;
import com.wil.kpi_backend.user.entities.User;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.UUID;

@Service
public class PasswordResetService {

    private static final int RESET_ATTEMPTS_PER_WINDOW = 10;

    private final UserRepository userRepository;
    private final PasswordResetTokenRepository tokenRepository;
    private final SessionRepository sessionRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuditService auditService;
    private final EmailService emailService;
    private final PasswordResetProperties properties;
    private final PasswordResetRateLimiter rateLimiter;
    private final SecureRandom secureRandom = new SecureRandom();

    public PasswordResetService(UserRepository userRepository,
                                PasswordResetTokenRepository tokenRepository,
                                SessionRepository sessionRepository,
                                PasswordEncoder passwordEncoder,
                                AuditService auditService,
                                EmailService emailService,
                                PasswordResetProperties properties,
                                PasswordResetRateLimiter rateLimiter) {
        this.userRepository = userRepository;
        this.tokenRepository = tokenRepository;
        this.sessionRepository = sessionRepository;
        this.passwordEncoder = passwordEncoder;
        this.auditService = auditService;
        this.emailService = emailService;
        this.properties = properties;
        this.rateLimiter = rateLimiter;
    }

    /**
     * Always completes silently, whether or not the email belongs to an account,
     * so callers cannot use it to discover which emails are registered.
     */
    public void requestReset(String rawEmail, String clientIp) {
        if (!rateLimiter.tryAcquire("forgot:" + clientIp, properties.getMaxRequestsPerIp(),
                properties.getRateLimitWindow())) {
            throw tooManyRequests();
        }

        User user = userRepository.findFirstByEmailIgnoreCase(rawEmail.trim()).orElse(null);
        if (user == null || !user.isActive()) {
            auditService.record(null, AuditAction.PASSWORD_RESET_REQUEST, "users", null, AuditOutcome.FAILURE);
            return;
        }

        Instant now = Instant.now();
        if (tokenRepository.existsByUserIdAndCreatedAtAfter(user.getId(), now.minus(properties.getCooldown()))) {
            return;
        }

        tokenRepository.invalidateOutstanding(user.getId(), now);

        String token = generateToken();
        PasswordResetToken entry = new PasswordResetToken();
        entry.setUserId(user.getId());
        entry.setTokenHash(hash(token));
        entry.setExpiresAt(now.plus(properties.getTokenTtl()));
        tokenRepository.save(entry);

        auditService.record(user.getId(), AuditAction.PASSWORD_RESET_REQUEST, "users",
                user.getId().toString(), AuditOutcome.SUCCESS);

        emailService.send(user.getEmail(), "Reset your WILlytics password", buildBody(user.getName(), token));
    }

    @Transactional
    public void resetPassword(String token, String newPassword, String clientIp) {
        if (!rateLimiter.tryAcquire("reset:" + clientIp, RESET_ATTEMPTS_PER_WINDOW,
                properties.getRateLimitWindow())) {
            throw tooManyRequests();
        }

        Instant now = Instant.now();
        PasswordResetToken entry = tokenRepository.findByTokenHash(hash(token.trim()))
                .orElseThrow(PasswordResetService::invalidToken);
        if (entry.getUsedAt() != null || entry.getExpiresAt().isBefore(now)) {
            throw invalidToken();
        }

        UUID userId = entry.getUserId();
        User user = userRepository.findById(userId)
                .filter(User::isActive)
                .orElseThrow(PasswordResetService::invalidToken);

        user.setPasswordHash(passwordEncoder.encode(newPassword));
        user.setMustChangePassword(false);
        user.setFailedAttempts(0);
        user.setLockedUntil(null);
        user.setUpdatedAt(now);
        userRepository.save(user);

        entry.setUsedAt(now);
        tokenRepository.save(entry);
        tokenRepository.invalidateOutstanding(userId, now);

        for (Session session : sessionRepository.findByUserId(userId)) {
            if (session.getRevokedAt() == null) {
                session.setRevokedAt(now);
                sessionRepository.save(session);
            }
        }

        auditService.record(userId, AuditAction.PASSWORD_RESET_COMPLETE, "users",
                userId.toString(), AuditOutcome.SUCCESS);
    }

    private String buildBody(String name, String token) {
        String base = properties.getFrontendBaseUrl().replaceAll("/+$", "");
        String link = base + "/reset-password?token=" + token;
        long minutes = properties.getTokenTtl().toMinutes();
        return "Hello " + name + ",\n\n"
                + "We received a request to reset the password for your WILlytics account.\n\n"
                + "Reset your password: " + link + "\n\n"
                + "This link expires in " + minutes + " minutes and can be used only once. "
                + "If you did not request a reset, you can ignore this email and your password will not change.\n\n"
                + "WILlytics";
    }

    private String generateToken() {
        byte[] bytes = new byte[32];
        secureRandom.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    static String hash(String token) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(token.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 is not available", ex);
        }
    }

    private static ApiException invalidToken() {
        return new ApiException(HttpStatus.BAD_REQUEST, "INVALID_RESET_TOKEN",
                "This reset link is invalid or has expired.");
    }

    private static ApiException tooManyRequests() {
        return new ApiException(HttpStatus.TOO_MANY_REQUESTS, "RATE_LIMITED",
                "Too many requests. Please try again later.");
    }
}
