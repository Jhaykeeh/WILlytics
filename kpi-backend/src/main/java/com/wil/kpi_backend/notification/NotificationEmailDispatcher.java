package com.wil.kpi_backend.notification;

import com.wil.kpi_backend.auth.PasswordResetProperties;
import com.wil.kpi_backend.common.EmailService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

/**
 * Emails notifications that have not been sent yet. Only reminders and status alerts are emailed; check-in review
 * messages stay in the application. Rows are locked while they are processed, so two running instances never send
 * the same email twice.
 */
@Service
public class NotificationEmailDispatcher {

    private static final Logger log = LoggerFactory.getLogger(NotificationEmailDispatcher.class);

    private record Pending(UUID id, String kind, String message, String email, String name) {
    }

    private final NamedParameterJdbcTemplate jdbc;
    private final EmailService emailService;
    private final NotificationProperties properties;
    private final PasswordResetProperties appProperties;

    public NotificationEmailDispatcher(NamedParameterJdbcTemplate jdbc,
                                       EmailService emailService,
                                       NotificationProperties properties,
                                       PasswordResetProperties appProperties) {
        this.jdbc = jdbc;
        this.emailService = emailService;
        this.properties = properties;
        this.appProperties = appProperties;
    }

    /** Returns the number of emails sent. */
    @Transactional
    public int dispatch() {
        if (!properties.isEmailEnabled()) {
            return 0;
        }

        List<Pending> batch = jdbc.query("""
                SELECT n.notification_id, n.kind, n.message, u.email, u.name
                FROM notifications n
                JOIN users u ON u.user_id = n.recipient_id
                WHERE n.sent_at IS NULL
                  AND n.attempts < :maxAttempts
                  AND n.kind IN ('REMINDER', 'AT_RISK', 'OFF_TRACK')
                  AND u.active = true
                  AND n.created_at > now() - make_interval(hours => :ageHours)
                ORDER BY n.created_at
                LIMIT :batchSize
                FOR UPDATE OF n SKIP LOCKED
                """, new MapSqlParameterSource()
                .addValue("maxAttempts", properties.getMaxEmailAttempts())
                .addValue("ageHours", properties.getEmailMaxAgeHours())
                .addValue("batchSize", properties.getEmailBatchSize()), (rs, row) -> new Pending(
                rs.getObject("notification_id", UUID.class),
                rs.getString("kind"),
                rs.getString("message"),
                rs.getString("email"),
                rs.getString("name")));

        int sent = 0;
        for (Pending item : batch) {
            boolean delivered = emailService.sendNow(
                    item.email(),
                    NotificationEmailContent.subject(item.kind()),
                    NotificationEmailContent.body(item.name(), item.message(), appProperties.getFrontendBaseUrl()));
            if (delivered) {
                jdbc.update("""
                        UPDATE notifications SET sent_at = now(), attempts = attempts + 1
                        WHERE notification_id = :id
                        """, new MapSqlParameterSource().addValue("id", item.id()));
                sent++;
            } else {
                jdbc.update("""
                        UPDATE notifications SET attempts = attempts + 1
                        WHERE notification_id = :id
                        """, new MapSqlParameterSource().addValue("id", item.id()));
            }
        }
        if (!batch.isEmpty()) {
            log.info("Notification emails: {} of {} sent", sent, batch.size());
        }
        return sent;
    }
}
