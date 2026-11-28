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
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PasswordResetServiceTest {

    private static final String EMAIL = "owner@wil.cit-u.edu.ph";

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordResetTokenRepository tokenRepository;

    @Mock
    private SessionRepository sessionRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private AuditService auditService;

    @Mock
    private EmailService emailService;

    private PasswordResetProperties properties;
    private PasswordResetService service;

    @BeforeEach
    void setUp() {
        properties = new PasswordResetProperties();
        service = new PasswordResetService(userRepository, tokenRepository, sessionRepository, passwordEncoder,
                auditService, emailService, properties, new PasswordResetRateLimiter());
    }

    @Test
    void unknownEmailSendsNothingAndStoresNothing() {
        service.requestReset("nobody@example.com", "127.0.0.1");

        verify(tokenRepository, never()).save(any());
        verify(emailService, never()).send(anyString(), anyString(), anyString());
        verify(auditService).record(null, AuditAction.PASSWORD_RESET_REQUEST, "users", null, AuditOutcome.FAILURE);
    }

    @Test
    void knownEmailStoresOnlyTheTokenHashAndSendsTheLink() {
        User user = activeUser(UUID.randomUUID());
        when(userRepository.findFirstByEmailIgnoreCase(EMAIL)).thenReturn(Optional.of(user));
        when(tokenRepository.existsByUserIdAndCreatedAtAfter(eq(user.getId()), any(Instant.class))).thenReturn(false);

        service.requestReset("  " + EMAIL + " ", "127.0.0.1");

        ArgumentCaptor<PasswordResetToken> saved = ArgumentCaptor.forClass(PasswordResetToken.class);
        verify(tokenRepository).save(saved.capture());
        ArgumentCaptor<String> body = ArgumentCaptor.forClass(String.class);
        verify(emailService).send(eq(EMAIL), anyString(), body.capture());
        verify(tokenRepository).invalidateOutstanding(eq(user.getId()), any(Instant.class));

        String rawToken = body.getValue().split("token=")[1].split("\\s")[0];
        assertEquals(PasswordResetService.hash(rawToken), saved.getValue().getTokenHash());
        assertNotEquals(rawToken, saved.getValue().getTokenHash());
        assertEquals(user.getId(), saved.getValue().getUserId());
        assertNotNull(saved.getValue().getExpiresAt());
    }

    @Test
    void requestInsideCooldownIsIgnored() {
        User user = activeUser(UUID.randomUUID());
        when(userRepository.findFirstByEmailIgnoreCase(EMAIL)).thenReturn(Optional.of(user));
        when(tokenRepository.existsByUserIdAndCreatedAtAfter(eq(user.getId()), any(Instant.class))).thenReturn(true);

        service.requestReset(EMAIL, "127.0.0.1");

        verify(tokenRepository, never()).save(any());
        verify(emailService, never()).send(anyString(), anyString(), anyString());
    }

    @Test
    void repeatedRequestsFromOneAddressAreRateLimited() {
        properties.setMaxRequestsPerIp(1);

        service.requestReset("nobody@example.com", "10.0.0.1");
        ApiException thrown = assertThrows(ApiException.class,
                () -> service.requestReset("nobody@example.com", "10.0.0.1"));

        assertEquals(HttpStatus.TOO_MANY_REQUESTS, thrown.status());
        assertEquals("RATE_LIMITED", thrown.code());
    }

    @Test
    void resetWithValidTokenChangesPasswordAndRevokesSessions() {
        UUID userId = UUID.randomUUID();
        User user = activeUser(userId);
        user.setMustChangePassword(true);
        user.setFailedAttempts(3);
        user.setLockedUntil(Instant.now().plusSeconds(600));
        PasswordResetToken entry = tokenFor(userId, "raw-token", Instant.now().plusSeconds(600), null);
        Session live = new Session();
        live.setId(UUID.randomUUID());

        when(tokenRepository.findByTokenHash(PasswordResetService.hash("raw-token"))).thenReturn(Optional.of(entry));
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        when(passwordEncoder.encode("a-new-password-123")).thenReturn("new-hash");
        when(sessionRepository.findByUserId(userId)).thenReturn(List.of(live));

        service.resetPassword("raw-token", "a-new-password-123", "127.0.0.1");

        assertEquals("new-hash", user.getPasswordHash());
        assertFalse(user.isMustChangePassword());
        assertEquals(0, user.getFailedAttempts());
        assertNull(user.getLockedUntil());
        assertNotNull(entry.getUsedAt());
        assertNotNull(live.getRevokedAt());
        verify(tokenRepository).invalidateOutstanding(eq(userId), any(Instant.class));
        verify(auditService).record(userId, AuditAction.PASSWORD_RESET_COMPLETE, "users",
                userId.toString(), AuditOutcome.SUCCESS);
    }

    @Test
    void expiredTokenIsRejected() {
        UUID userId = UUID.randomUUID();
        PasswordResetToken entry = tokenFor(userId, "old-token", Instant.now().minusSeconds(5), null);
        when(tokenRepository.findByTokenHash(PasswordResetService.hash("old-token"))).thenReturn(Optional.of(entry));

        ApiException thrown = assertThrows(ApiException.class,
                () -> service.resetPassword("old-token", "a-new-password-123", "127.0.0.1"));

        assertEquals("INVALID_RESET_TOKEN", thrown.code());
        verify(passwordEncoder, never()).encode(anyString());
    }

    @Test
    void alreadyUsedTokenIsRejected() {
        UUID userId = UUID.randomUUID();
        PasswordResetToken entry = tokenFor(userId, "used-token", Instant.now().plusSeconds(600), Instant.now());
        when(tokenRepository.findByTokenHash(PasswordResetService.hash("used-token"))).thenReturn(Optional.of(entry));

        ApiException thrown = assertThrows(ApiException.class,
                () -> service.resetPassword("used-token", "a-new-password-123", "127.0.0.1"));

        assertEquals("INVALID_RESET_TOKEN", thrown.code());
        verify(passwordEncoder, never()).encode(anyString());
    }

    @Test
    void unknownTokenIsRejected() {
        ApiException thrown = assertThrows(ApiException.class,
                () -> service.resetPassword("made-up", "a-new-password-123", "127.0.0.1"));

        assertEquals("INVALID_RESET_TOKEN", thrown.code());
    }

    private static User activeUser(UUID id) {
        User user = new User();
        user.setId(id);
        user.setName("Test Owner");
        user.setEmail(EMAIL);
        user.setActive(true);
        user.setPasswordHash("old-hash");
        return user;
    }

    private static PasswordResetToken tokenFor(UUID userId, String rawToken, Instant expiresAt, Instant usedAt) {
        PasswordResetToken entry = new PasswordResetToken();
        entry.setId(UUID.randomUUID());
        entry.setUserId(userId);
        entry.setTokenHash(PasswordResetService.hash(rawToken));
        entry.setExpiresAt(expiresAt);
        entry.setUsedAt(usedAt);
        return entry;
    }
}
