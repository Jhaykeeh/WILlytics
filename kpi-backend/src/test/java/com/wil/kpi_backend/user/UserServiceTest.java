package com.wil.kpi_backend.user;

import com.wil.kpi_backend.common.ApiException;
import com.wil.kpi_backend.common.AuditService;
import com.wil.kpi_backend.common.enums.AuditAction;
import com.wil.kpi_backend.common.enums.AuditOutcome;
import com.wil.kpi_backend.common.enums.Role;
import com.wil.kpi_backend.user.dto.UserCreateRequest;
import com.wil.kpi_backend.user.dto.UserResponse;
import com.wil.kpi_backend.user.dto.UserUpdateRequest;
import com.wil.kpi_backend.user.entities.Session;
import com.wil.kpi_backend.user.entities.User;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UserServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private SessionRepository sessionRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private AuditService auditService;

    @InjectMocks
    private UserService userService;

    @Test
    void createNormalizesAndHashesCredentials() {
        UUID actorId = UUID.randomUUID();
        when(userRepository.findByUsername("owner1")).thenReturn(Optional.empty());
        when(userRepository.findByEmail("owner1@wil.cit-u.edu.ph")).thenReturn(Optional.empty());
        when(passwordEncoder.encode("Password123!")).thenReturn("hashed-password");
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> {
            User saved = invocation.getArgument(0);
            saved.setId(UUID.randomUUID());
            saved.setCreatedAt(Instant.now());
            saved.setUpdatedAt(Instant.now());
            return saved;
        });

        UserCreateRequest request = new UserCreateRequest();
        request.setUsername("  Owner1  ");
        request.setName("  Owner One  ");
        request.setEmail("  Owner1@WIL.cit-u.edu.ph  ");
        request.setRole(Role.KPI_OWNER);
        request.setPassword("Password123!");

        UserResponse response = userService.create(request, actorId);

        assertEquals("owner1", response.username());
        assertEquals("Owner One", response.name());
        assertEquals("owner1@wil.cit-u.edu.ph", response.email());
        assertEquals(Role.KPI_OWNER, response.role());
        assertTrue(response.mustChangePassword());
        verify(userRepository).save(any(User.class));
        verify(auditService).record(any(), eq(AuditAction.USER_CREATE), eq("users"), anyString(),
                eq(AuditOutcome.SUCCESS));
    }

    @Test
    void createRejectsDuplicateUsername() {
        User existing = new User();
        existing.setId(UUID.randomUUID());
        when(userRepository.findByUsername("admin")).thenReturn(Optional.of(existing));

        UserCreateRequest request = new UserCreateRequest();
        request.setUsername("admin");
        request.setName("Admin");
        request.setEmail("admin2@wil.cit-u.edu.ph");
        request.setRole(Role.ADMINISTRATOR);
        request.setPassword("Password123!");

        ApiException exception = assertThrows(ApiException.class,
                () -> userService.create(request, UUID.randomUUID()));

        assertEquals("VALIDATION_FAILED", exception.code());
        assertTrue(exception.fieldErrors().containsKey("username"));
        verify(userRepository, never()).save(any(User.class));
    }

    @Test
    void deactivateRevokesSessions() {
        UUID userId = UUID.randomUUID();
        UUID actorId = UUID.randomUUID();
        User user = user(userId, Role.LEADERSHIP, true);
        Session activeSession = session(userId, user);
        Instant earlier = Instant.now().minusSeconds(60);
        Session revokedSession = session(userId, user);
        revokedSession.setRevokedAt(earlier);

        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        when(sessionRepository.findByUserId(userId)).thenReturn(List.of(activeSession, revokedSession));

        userService.deactivate(userId, actorId);

        assertFalse(user.isActive());
        assertNotNull(activeSession.getRevokedAt());
        assertEquals(earlier, revokedSession.getRevokedAt());
        verify(auditService).record(eq(actorId), eq(AuditAction.USER_DEACTIVATE), eq("users"),
                eq(userId.toString()), eq(AuditOutcome.SUCCESS));
    }

    @Test
    void deactivateRejectsSelf() {
        UUID userId = UUID.randomUUID();
        when(userRepository.findById(userId)).thenReturn(Optional.of(user(userId, Role.ADMINISTRATOR, true)));

        ApiException exception = assertThrows(ApiException.class,
                () -> userService.deactivate(userId, userId));

        assertEquals("SELF_DEACTIVATE", exception.code());
        verify(userRepository, never()).save(any(User.class));
    }

    @Test
    void updateRejectsDemotionOfLastAdministrator() {
        UUID userId = UUID.randomUUID();
        when(userRepository.findById(userId)).thenReturn(Optional.of(user(userId, Role.ADMINISTRATOR, true)));
        when(userRepository.countByRoleAndActiveTrue(Role.ADMINISTRATOR)).thenReturn(1L);

        UserUpdateRequest request = new UserUpdateRequest();
        request.setName("Admin");
        request.setEmail("admin@wil.cit-u.edu.ph");
        request.setRole(Role.LEADERSHIP);

        ApiException exception = assertThrows(ApiException.class,
                () -> userService.update(userId, request, UUID.randomUUID()));

        assertEquals("LAST_ADMINISTRATOR", exception.code());
        verify(userRepository, never()).save(any(User.class));
    }

    private User user(UUID id, Role role, boolean active) {
        User user = new User();
        user.setId(id);
        user.setUsername("user-" + id);
        user.setName("User");
        user.setEmail("user-" + id + "@wil.cit-u.edu.ph");
        user.setRole(role);
        user.setActive(active);
        user.setCreatedAt(Instant.now());
        user.setUpdatedAt(Instant.now());
        return user;
    }

    private Session session(UUID userId, User user) {
        Session session = new Session();
        session.setId(UUID.randomUUID());
        session.setUser(user);
        session.setExpiresAt(Instant.now().plusSeconds(3600));
        session.setLastActivity(Instant.now());
        return session;
    }
}
