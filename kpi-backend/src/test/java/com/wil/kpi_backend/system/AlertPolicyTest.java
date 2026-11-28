package com.wil.kpi_backend.system;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AlertPolicyTest {

    @Test
    void firstEvaluationThatIsAtRiskOrOffTrackRaisesAnAlert() {
        assertTrue(AlertPolicy.isEscalation(null, "AT_RISK"));
        assertTrue(AlertPolicy.isEscalation(null, "OFF_TRACK"));
    }

    @Test
    void movingFromOnTrackToAtRiskOrOffTrackRaisesAnAlert() {
        assertTrue(AlertPolicy.isEscalation("ON_TRACK", "AT_RISK"));
        assertTrue(AlertPolicy.isEscalation("ON_TRACK", "OFF_TRACK"));
    }

    @Test
    void gettingWorseFromAtRiskToOffTrackRaisesAnAlert() {
        assertTrue(AlertPolicy.isEscalation("AT_RISK", "OFF_TRACK"));
    }

    @Test
    void staying_in_the_same_status_raises_no_alert() {
        assertFalse(AlertPolicy.isEscalation("AT_RISK", "AT_RISK"));
        assertFalse(AlertPolicy.isEscalation("OFF_TRACK", "OFF_TRACK"));
    }

    @Test
    void improvingRaisesNoAlert() {
        assertFalse(AlertPolicy.isEscalation("OFF_TRACK", "AT_RISK"));
        assertFalse(AlertPolicy.isEscalation("OFF_TRACK", "ON_TRACK"));
        assertFalse(AlertPolicy.isEscalation("AT_RISK", "ON_TRACK"));
    }

    @Test
    void onTrackNeverRaisesAnAlert() {
        assertFalse(AlertPolicy.isEscalation(null, "ON_TRACK"));
        assertFalse(AlertPolicy.isEscalation("ON_TRACK", "ON_TRACK"));
    }

    @Test
    void statusMessageIncludesCompletionAndExpectedWhenKnown() {
        String message = AlertPolicy.statusMessage("Workshops hosted", "OFF_TRACK",
                new BigDecimal("10.04"), new BigDecimal("78.26"));

        assertEquals("Workshops hosted is off track (completion 10.0%, expected 78.3%)", message);
    }

    @Test
    void statusMessageWithoutRatesIsShort() {
        assertEquals("Workshops hosted is at risk",
                AlertPolicy.statusMessage("Workshops hosted", "AT_RISK", null, null));
    }

    @Test
    void reminderMessageForOverdueCheckins() {
        LocalDate due = LocalDate.of(2026, 11, 20);

        assertEquals("Grants: 1 check-in is overdue (oldest due 2026-11-20). Please submit your check-in with evidence.",
                AlertPolicy.reminderMessage("Grants", 1, due));
        assertEquals("Grants: 3 check-ins are overdue (oldest due 2026-11-20). Please submit your check-in with evidence.",
                AlertPolicy.reminderMessage("Grants", 3, due));
    }

    @Test
    void reminderMessageForUpcomingCheckin() {
        assertEquals("Grants: check-in due 2026-12-02. Please submit it with evidence.",
                AlertPolicy.reminderMessage("Grants", 0, LocalDate.of(2026, 12, 2)));
    }
}
