package com.wil.kpi_backend.notification;

import com.wil.kpi_backend.auth.AuthSupport;
import com.wil.kpi_backend.common.ApiException;
import com.wil.kpi_backend.system.AlertEngine;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/alerts")
public class AlertRunController {

    public record RunResult(int kpisEvaluated, int statusAlerts, int reminders, int emailsSent) {
    }

    private final AlertEngine alertEngine;
    private final NotificationEmailDispatcher dispatcher;

    public AlertRunController(AlertEngine alertEngine, NotificationEmailDispatcher dispatcher) {
        this.alertEngine = alertEngine;
        this.dispatcher = dispatcher;
    }

    /** Runs the daily check immediately, for administrators (useful for testing and demos). */
    @PostMapping("/run")
    public RunResult run() {
        if (!AuthSupport.hasRole("ADMINISTRATOR")) {
            throw new ApiException(HttpStatus.FORBIDDEN, "FORBIDDEN", "Administrator access required");
        }
        AlertEngine.RunSummary summary = alertEngine.runDaily();
        int sent = dispatcher.dispatch();
        return new RunResult(summary.kpisEvaluated(), summary.statusAlerts(), summary.reminders(), sent);
    }
}
