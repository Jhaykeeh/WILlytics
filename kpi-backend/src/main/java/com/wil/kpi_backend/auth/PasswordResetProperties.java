package com.wil.kpi_backend.auth;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.time.Duration;

@Component
@ConfigurationProperties(prefix = "app.password-reset")
@Getter
@Setter
public class PasswordResetProperties {

    private Duration tokenTtl = Duration.ofMinutes(30);
    private Duration cooldown = Duration.ofSeconds(60);
    private String frontendBaseUrl = "http://localhost:5173";
    private int maxRequestsPerIp = 5;
    private Duration rateLimitWindow = Duration.ofMinutes(15);
}
