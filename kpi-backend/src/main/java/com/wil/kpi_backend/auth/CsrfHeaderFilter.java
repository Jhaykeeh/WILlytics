package com.wil.kpi_backend.auth;

import tools.jackson.databind.ObjectMapper;
import com.wil.kpi_backend.common.ApiError;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Set;

@Component
public class CsrfHeaderFilter extends OncePerRequestFilter {

    private static final Set<String> SAFE_METHODS = Set.of("GET", "HEAD", "OPTIONS", "TRACE");

    private final AuthProperties properties;
    private final ObjectMapper objectMapper;

    public CsrfHeaderFilter(AuthProperties properties, ObjectMapper objectMapper) {
        this.properties = properties;
        this.objectMapper = objectMapper;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        if (!SAFE_METHODS.contains(request.getMethod())) {
            String header = request.getHeader(properties.getCsrfHeaderName());
            if (!"XMLHttpRequest".equalsIgnoreCase(header)) {
                response.setStatus(HttpStatus.FORBIDDEN.value());
                response.setContentType(MediaType.APPLICATION_JSON_VALUE);
                response.setCharacterEncoding(StandardCharsets.UTF_8.name());
                objectMapper.writeValue(response.getOutputStream(), ApiError.of(
                        HttpStatus.FORBIDDEN.value(), "CSRF_REQUIRED",
                        "State-changing requests must include the " + properties.getCsrfHeaderName() + " header."
                ));
                return;
            }
        }
        filterChain.doFilter(request, response);
    }
}
