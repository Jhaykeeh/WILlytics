package com.wil.kpi_backend.notification;

import com.wil.kpi_backend.system.AlertEngine;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class NotificationScheduler {

    private static final Logger log = LoggerFactory.getLogger(NotificationScheduler.class);

    private final AlertEngine alertEngine;
    private final NotificationEmailDispatcher dispatcher;
    private final NotificationProperties properties;

    public NotificationScheduler(AlertEngine alertEngine,
                                 NotificationEmailDispatcher dispatcher,
                                 NotificationProperties properties) {
        this.alertEngine = alertEngine;
        this.dispatcher = dispatcher;
        this.properties = properties;
    }

    @Scheduled(cron = "${app.notifications.daily-cron:0 0 7 * * *}", zone = "${app.notifications.zone:Asia/Manila}")
    public void dailyCheck() {
        if (!properties.isSchedulerEnabled()) {
            return;
        }
        try {
            alertEngine.runDaily();
        } catch (RuntimeException ex) {
            log.error("Daily check failed: {}", ex.getMessage());
        }
    }

    @Scheduled(fixedDelayString = "${app.notifications.email-poll-ms:60000}",
            initialDelayString = "${app.notifications.email-poll-ms:60000}")
    public void sendPendingEmails() {
        if (!properties.isSchedulerEnabled()) {
            return;
        }
        try {
            dispatcher.dispatch();
        } catch (RuntimeException ex) {
            log.error("Sending notification emails failed: {}", ex.getMessage());
        }
    }
}
