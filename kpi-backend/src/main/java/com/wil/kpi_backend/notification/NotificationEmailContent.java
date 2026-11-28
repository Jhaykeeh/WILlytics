package com.wil.kpi_backend.notification;

/** Subject and body text for notification emails. */
final class NotificationEmailContent {

    private NotificationEmailContent() {
    }

    static String subject(String kind) {
        return switch (kind) {
            case "REMINDER" -> "WILlytics reminder: check-in needed";
            case "AT_RISK" -> "WILlytics alert: KPI is at risk";
            case "OFF_TRACK" -> "WILlytics alert: KPI is off track";
            default -> "WILlytics notification";
        };
    }

    static String body(String name, String message, String frontendBaseUrl) {
        String base = frontendBaseUrl == null ? "" : frontendBaseUrl.replaceAll("/+$", "");
        return "Hello " + name + ",\n\n"
                + message + "\n\n"
                + "Open WILlytics: " + base + "/alerts\n\n"
                + "This is an automated message from WILlytics.";
    }
}
