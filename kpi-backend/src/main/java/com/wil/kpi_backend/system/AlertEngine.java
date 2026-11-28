package com.wil.kpi_backend.system;

import com.wil.kpi_backend.system.dto.SystemDtos;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Daily evaluation of every KPI in an active cycle. Records a status history row, raises an alert only when a KPI
 * gets worse (FR-4.4), and creates check-in reminders (FR-4.3). Notifications are stored here; emails are sent
 * separately by the notification dispatcher.
 */
@Service
public class AlertEngine {

    private static final Logger log = LoggerFactory.getLogger(AlertEngine.class);

    private final NamedParameterJdbcTemplate jdbc;
    private final SystemService systemService;

    public AlertEngine(NamedParameterJdbcTemplate jdbc, SystemService systemService) {
        this.jdbc = jdbc;
        this.systemService = systemService;
    }

    public record RunSummary(int kpisEvaluated, int statusAlerts, int reminders) {
    }

    private record Reminder(UUID kpiId, String kpiName, UUID userId, LocalDate earliestDue, int overdue) {
    }

    public RunSummary runDaily() {
        SystemDtos.StatusRuleDto rules = systemService.rules();
        Set<UUID> activeCycles = new HashSet<>(jdbc.query(
                "SELECT cycle_id FROM cycles WHERE CURRENT_DATE BETWEEN start_date AND end_date",
                (rs, row) -> rs.getObject("cycle_id", UUID.class)));
        List<UUID> admins = jdbc.query(
                "SELECT user_id FROM users WHERE role = 'ADMINISTRATOR' AND active = true",
                (rs, row) -> rs.getObject("user_id", UUID.class));

        int evaluated = 0;
        int alerts = 0;
        for (SystemDtos.KpiDto kpi : systemService.kpis(null, null, false)) {
            if (!activeCycles.contains(kpi.cycleId())) {
                continue;
            }
            try {
                alerts += evaluateKpi(kpi, rules, admins);
                evaluated++;
            } catch (RuntimeException ex) {
                log.error("Evaluation failed for KPI {}: {}", kpi.id(), ex.getMessage());
            }
        }

        int reminders = 0;
        try {
            reminders = createReminders(rules);
        } catch (RuntimeException ex) {
            log.error("Creating reminders failed: {}", ex.getMessage());
        }
        log.info("Daily check finished: {} KPIs evaluated, {} status alerts, {} reminders", evaluated, alerts, reminders);
        return new RunSummary(evaluated, alerts, reminders);
    }

    private int evaluateKpi(SystemDtos.KpiDto kpi, SystemDtos.StatusRuleDto rules, List<UUID> admins) {
        SystemDtos.KpiStatusDto result = systemService.evaluate(kpi, rules);
        String stored = "NO_DATA".equals(result.status()) ? "ON_TRACK" : result.status();

        String previous = jdbc.query("""
                        SELECT status FROM kpi_status_history
                        WHERE kpi_id = :kpiId
                        ORDER BY evaluated_at DESC LIMIT 1
                        """, Map.of("kpiId", kpi.id()), (rs, row) -> rs.getString("status"))
                .stream().findFirst().orElse(null);

        jdbc.update("""
                INSERT INTO kpi_status_history (kpi_id, expected_rate, actual_rate, status, completed, missed, no_data, overdue)
                VALUES (:kpiId, :expected, :actual, :status, :completed, :missed, :noData, :overdue)
                """, new MapSqlParameterSource()
                .addValue("kpiId", kpi.id())
                .addValue("expected", result.expectedRate())
                .addValue("actual", result.actualRate())
                .addValue("status", stored)
                .addValue("completed", result.completed())
                .addValue("missed", result.missed())
                .addValue("noData", result.noData())
                .addValue("overdue", result.overdue()));

        if (!AlertPolicy.isEscalation(previous, stored)) {
            return 0;
        }

        // Limit repeats of the same alert for the same KPI to the configured number of days.
        Integer recent = jdbc.queryForObject("""
                SELECT count(*) FROM notifications
                WHERE kpi_id = :kpiId AND kind = :kind
                  AND created_at > now() - make_interval(days => :days)
                """, new MapSqlParameterSource()
                .addValue("kpiId", kpi.id())
                .addValue("kind", stored)
                .addValue("days", rules.maxAlertFrequency()), Integer.class);
        if (recent != null && recent > 0) {
            return 0;
        }

        Set<UUID> recipients = new LinkedHashSet<>(kpi.ownerIds());
        recipients.addAll(admins);
        String message = AlertPolicy.statusMessage(kpi.name(), stored, result.actualRate(), result.expectedRate());
        String dedup = "STATUS:" + kpi.id() + ":" + stored + ":" + LocalDate.now();
        for (UUID recipient : recipients) {
            insertNotification(recipient, kpi.id(), stored, message, dedup + ":" + recipient);
        }
        return 1;
    }

    private int createReminders(SystemDtos.StatusRuleDto rules) {
        List<Reminder> due = jdbc.query("""
                SELECT k.kpi_id, k.name, o.user_id,
                       min(s.due_date) AS earliest_due,
                       count(*) FILTER (WHERE s.due_date < CURRENT_DATE) AS overdue
                FROM checkin_schedules s
                JOIN kpis k ON k.kpi_id = s.kpi_id AND k.archived = false
                JOIN cycles c ON c.cycle_id = k.cycle_id
                JOIN kpi_owners o ON o.kpi_id = k.kpi_id
                JOIN users u ON u.user_id = o.user_id AND u.active = true
                WHERE CURRENT_DATE BETWEEN c.start_date AND c.end_date
                  AND s.due_date <= CURRENT_DATE + :lead
                  AND NOT EXISTS (
                        SELECT 1 FROM checkins ci
                        WHERE ci.schedule_id = s.schedule_id AND ci.state IN ('SUBMITTED', 'VERIFIED'))
                GROUP BY k.kpi_id, k.name, o.user_id
                HAVING NOT EXISTS (
                        SELECT 1 FROM notifications n
                        WHERE n.kpi_id = k.kpi_id AND n.recipient_id = o.user_id AND n.kind = 'REMINDER'
                          AND n.created_at > now() - make_interval(days => :interval))
                """, new MapSqlParameterSource()
                .addValue("lead", rules.reminderLead())
                .addValue("interval", rules.reminderInterval()), (rs, row) -> new Reminder(
                rs.getObject("kpi_id", UUID.class),
                rs.getString("name"),
                rs.getObject("user_id", UUID.class),
                rs.getDate("earliest_due").toLocalDate(),
                rs.getInt("overdue")));

        for (Reminder reminder : due) {
            insertNotification(reminder.userId(), reminder.kpiId(), "REMINDER",
                    AlertPolicy.reminderMessage(reminder.kpiName(), reminder.overdue(), reminder.earliestDue()),
                    "REMINDER:" + reminder.kpiId() + ":" + reminder.userId() + ":" + LocalDate.now());
        }
        return due.size();
    }

    private void insertNotification(UUID recipient, UUID kpiId, String kind, String message, String dedupKey) {
        jdbc.update("""
                INSERT INTO notifications (notification_id, recipient_id, kpi_id, kind, message, dedup_key)
                VALUES (:id, :recipient, :kpiId, :kind, :message, :dedup)
                ON CONFLICT (dedup_key) DO NOTHING
                """, new MapSqlParameterSource()
                .addValue("id", UUID.randomUUID())
                .addValue("recipient", recipient)
                .addValue("kpiId", kpiId)
                .addValue("kind", kind)
                .addValue("message", message)
                .addValue("dedup", dedupKey));
    }
}
