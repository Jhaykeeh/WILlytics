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
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

@Service
@Transactional(readOnly = true)
public class UserService {

    private final UserRepository userRepository;
    private final SessionRepository sessionRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuditService auditService;

    public UserService(UserRepository userRepository,
                       SessionRepository sessionRepository,
                       PasswordEncoder passwordEncoder,
                       AuditService auditService) {
        this.userRepository = userRepository;
        this.sessionRepository = sessionRepository;
        this.passwordEncoder = passwordEncoder;
        this.auditService = auditService;
    }

    @Transactional
    public UserResponse create(UserCreateRequest request, UUID actorId) {
        String username = normalizeUsername(request.getUsername());
        String email = normalizeEmail(request.getEmail());

        ensureUsernameAvailable(username, null);
        ensureEmailAvailable(email, null);

        User user = new User();
        user.setUsername(username);
        user.setName(request.getName().trim());
        user.setEmail(email);
        user.setRole(request.getRole());
        user.setPasswordHash(passwordEncoder.encode(request.getPassword()));
        user.setActive(true);
        user.setMustChangePassword(true);
        user.setFailedAttempts(0);
        user.setLockedUntil(null);
        userRepository.save(user);

        auditService.record(actorId, AuditAction.USER_CREATE, "users", user.getId().toString(),
                AuditOutcome.SUCCESS);
        return toResponse(user);
    }

    public Page<UserResponse> list(String query, Role role, Boolean active, Pageable pageable) {
        Specification<User> specification = (root, criteriaQuery, criteriaBuilder) ->
                criteriaBuilder.conjunction();

        if (query != null && !query.isBlank()) {
            String term = '%' + query.trim().toLowerCase(Locale.ROOT) + '%';
            specification = specification.and((root, criteriaQuery, criteriaBuilder) -> criteriaBuilder.or(
                    criteriaBuilder.like(criteriaBuilder.lower(root.<String>get("username")), term),
                    criteriaBuilder.like(criteriaBuilder.lower(root.<String>get("name")), term),
                    criteriaBuilder.like(criteriaBuilder.lower(root.<String>get("email")), term)));
        }

        if (role != null) {
            specification = specification.and((root, criteriaQuery, criteriaBuilder) ->
                    criteriaBuilder.equal(root.get("role"), role));
        }

        if (active != null) {
            specification = specification.and((root, criteriaQuery, criteriaBuilder) ->
                    criteriaBuilder.equal(root.get("active"), active));
        }

        return userRepository.findAll(specification, pageable).map(this::toResponse);
    }

    public UserResponse get(UUID id) {
        return toResponse(findById(id));
    }

    @Transactional
    public UserResponse update(UUID id, UserUpdateRequest request, UUID actorId) {
        User user = findById(id);
        String email = normalizeEmail(request.getEmail());

        ensureEmailAvailable(email, id);

        if (actorId != null && actorId.equals(id)
                && user.getRole() == Role.ADMINISTRATOR
                && request.getRole() != Role.ADMINISTRATOR) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "SELF_DEMOTION",
                    "You cannot remove your own administrator role.");
        }

        if (user.getRole() == Role.ADMINISTRATOR
                && request.getRole() != Role.ADMINISTRATOR
                && user.isActive()
                && userRepository.countByRoleAndActiveTrue(Role.ADMINISTRATOR) <= 1) {
            throw new ApiException(HttpStatus.CONFLICT, "LAST_ADMINISTRATOR",
                    "At least one active administrator must remain.");
        }

        user.setName(request.getName().trim());
        user.setEmail(email);
        user.setRole(request.getRole());
        userRepository.save(user);

        auditService.record(actorId, AuditAction.USER_UPDATE, "users", id.toString(), AuditOutcome.SUCCESS);
        return toResponse(user);
    }

    @Transactional
    public void deactivate(UUID id, UUID actorId) {
        User user = findById(id);

        if (actorId != null && actorId.equals(id)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "SELF_DEACTIVATE",
                    "You cannot deactivate your own account.");
        }

        if (user.getRole() == Role.ADMINISTRATOR && user.isActive()
                && userRepository.countByRoleAndActiveTrue(Role.ADMINISTRATOR) <= 1) {
            throw new ApiException(HttpStatus.CONFLICT, "LAST_ADMINISTRATOR",
                    "At least one active administrator must remain.");
        }

        if (user.isActive()) {
            user.setActive(false);
            user.setLockedUntil(null);
            userRepository.save(user);
            revokeSessions(id);
        }

        auditService.record(actorId, AuditAction.USER_DEACTIVATE, "users", id.toString(), AuditOutcome.SUCCESS);
    }

    @Transactional
    public void activate(UUID id, UUID actorId) {
        User user = findById(id);

        if (!user.isActive()) {
            user.setActive(true);
            user.setFailedAttempts(0);
            user.setLockedUntil(null);
            userRepository.save(user);
        }

        auditService.record(actorId, AuditAction.USER_ACTIVATE, "users", id.toString(), AuditOutcome.SUCCESS);
    }

    private User findById(UUID id) {
        return userRepository.findById(id).orElseThrow(() ->
                new ApiException(HttpStatus.NOT_FOUND, "USER_NOT_FOUND", "User not found."));
    }

    private void ensureUsernameAvailable(String username, UUID excludeId) {
        userRepository.findByUsername(username)
                .filter(existing -> !existing.getId().equals(excludeId))
                .ifPresent(existing -> {
                    throw new ApiException(HttpStatus.CONFLICT, "VALIDATION_FAILED",
                            "Username is already in use.", Map.of("username", "Username is already in use."));
                });
    }

    private void ensureEmailAvailable(String email, UUID excludeId) {
        userRepository.findByEmail(email)
                .filter(existing -> !existing.getId().equals(excludeId))
                .ifPresent(existing -> {
                    throw new ApiException(HttpStatus.CONFLICT, "VALIDATION_FAILED",
                            "Email is already in use.", Map.of("email", "Email is already in use."));
                });
    }

    private void revokeSessions(UUID userId) {
        Instant now = Instant.now();
        for (Session session : sessionRepository.findByUserId(userId)) {
            if (session.getRevokedAt() == null) {
                session.setRevokedAt(now);
                sessionRepository.save(session);
            }
        }
    }

    private String normalizeUsername(String value) {
        return value.trim().toLowerCase(Locale.ROOT);
    }

    private String normalizeEmail(String value) {
        return value.trim().toLowerCase(Locale.ROOT);
    }

    private UserResponse toResponse(User user) {
        return new UserResponse(
                user.getId(),
                user.getUsername(),
                user.getName(),
                user.getEmail(),
                user.getRole(),
                user.isActive(),
                user.isMustChangePassword(),
                user.getCreatedAt(),
                user.getUpdatedAt());
    }
}
