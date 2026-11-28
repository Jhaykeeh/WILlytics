package com.wil.kpi_backend.notification;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Component
@ConfigurationProperties(prefix = "app.notifications")
@Getter
@Setter
public class NotificationProperties {

    /** Runs the daily check and the email sender on a schedule. */
    private boolean schedulerEnabled = true;

    /** Sends notification emails. Off by default so a new environment never emails people unexpectedly. */
    private boolean emailEnabled = false;

    private int maxEmailAttempts = 3;

    /** Notifications older than this are never emailed, so enabling email does not send a backlog. */
    private int emailMaxAgeHours = 48;

    private int emailBatchSize = 20;
}
