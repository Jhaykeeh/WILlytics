package com.wil.kpi_backend.notification;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NotificationEmailContentTest {

    @Test
    void subjectDependsOnTheKindOfNotification() {
        assertEquals("WILlytics reminder: check-in needed", NotificationEmailContent.subject("REMINDER"));
        assertEquals("WILlytics alert: KPI is at risk", NotificationEmailContent.subject("AT_RISK"));
        assertEquals("WILlytics alert: KPI is off track", NotificationEmailContent.subject("OFF_TRACK"));
        assertEquals("WILlytics notification", NotificationEmailContent.subject("SOMETHING_ELSE"));
    }

    @Test
    void bodyGreetsTheUserAndLinksToTheAlertsPage() {
        String body = NotificationEmailContent.body("Test Owner", "Grants is off track", "http://localhost:5173/");

        assertTrue(body.startsWith("Hello Test Owner,"));
        assertTrue(body.contains("Grants is off track"));
        assertTrue(body.contains("Open WILlytics: http://localhost:5173/alerts"));
    }
}
