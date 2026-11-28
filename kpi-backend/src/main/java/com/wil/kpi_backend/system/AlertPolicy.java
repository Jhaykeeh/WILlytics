package com.wil.kpi_backend.system;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;

/** Pure rules and wording for alerts and reminders, kept free of database access so they are easy to test. */
final class AlertPolicy {

    private AlertPolicy() {
    }

    static int severity(String status) {
        if (status == null) {
            return 0;
        }
        return switch (status) {
            case "AT_RISK" -> 1;
            case "OFF_TRACK" -> 2;
            default -> 0;
        };
    }

    /** An alert is due only when a KPI gets worse and ends up At Risk or Off Track (FR-4.4). */
    static boolean isEscalation(String previousStatus, String currentStatus) {
        return severity(currentStatus) > 0 && severity(currentStatus) > severity(previousStatus);
    }

    static String statusMessage(String kpiName, String status, BigDecimal actual, BigDecimal expected) {
        String base = kpiName + " is " + status.replace('_', ' ').toLowerCase();
        if (actual == null || expected == null) {
            return base;
        }
        return base + " (completion " + percent(actual) + ", expected " + percent(expected) + ")";
    }

    static String reminderMessage(String kpiName, int overdue, LocalDate earliestDue) {
        if (overdue > 0) {
            return kpiName + ": " + overdue + (overdue == 1 ? " check-in is" : " check-ins are")
                    + " overdue (oldest due " + earliestDue + "). Please submit your check-in with evidence.";
        }
        return kpiName + ": check-in due " + earliestDue + ". Please submit it with evidence.";
    }

    private static String percent(BigDecimal value) {
        return value.setScale(1, RoundingMode.HALF_UP) + "%";
    }
}
