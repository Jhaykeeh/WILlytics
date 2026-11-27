package com.wil.kpi_backend.auth;

import com.wil.kpi_backend.user.SessionRepository;
import com.wil.kpi_backend.user.entities.Session;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.authentication.InsufficientAuthenticationException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

@Component
public class SessionActivityFilter extends OncePerRequestFilter {

    private final SessionRepository sessionRepository;
    private final AuthProperties properties;
    private final RestAuthenticationEntryPoint entryPoint;

    public SessionActivityFilter(SessionRepository sessionRepository, AuthProperties properties,
                                 RestAuthenticationEntryPoint entryPoint) {
        this.sessionRepository = sessionRepository;
        this.properties = properties;
        this.entryPoint = entryPoint;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.isAuthenticated()
                && authentication.getPrincipal() instanceof Jwt jwt) {
            if (!isActiveSession(jwt)) {
                SecurityContextHolder.clearContext();
                entryPoint.commence(request, response,
                        new InsufficientAuthenticationException("Session expired or revoked."));
                return;
            }
        }
        filterChain.doFilter(request, response);
    }

    private boolean isActiveSession(Jwt jwt) {
        String jti = jwt.getId();
        if (jti == null) {
            return false;
        }
        UUID sessionId;
        try {
            sessionId = UUID.fromString(jti);
        } catch (IllegalArgumentException ex) {
            return false;
        }

        Optional<Session> found = sessionRepository.findById(sessionId);
        if (found.isEmpty()) {
            return false;
        }

        Session session = found.get();
        Instant now = Instant.now();
        if (session.getRevokedAt() != null
                || session.getExpiresAt().isBefore(now)
                || session.getLastActivity().plus(properties.getInactivityTimeout()).isBefore(now)) {
            return false;
        }

        session.setLastActivity(now);
        sessionRepository.save(session);
        return true;
    }
}
