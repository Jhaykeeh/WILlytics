package com.wil.kpi_backend.system;

import com.wil.kpi_backend.system.dto.SystemDtos;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1")
public class SystemController {

    private final SystemService service;

    public SystemController(SystemService service) {
        this.service = service;
    }

    @GetMapping("/cycles")
    public List<SystemDtos.CycleDto> cycles() {
        return service.cycles();
    }

    @GetMapping("/categories")
    public List<SystemDtos.CategoryDto> categories() {
        return service.categories();
    }

    @GetMapping("/root-cause-tags")
    public List<SystemDtos.TagDto> rootCauseTags() {
        return service.rootCauseTags();
    }

    @GetMapping("/kpis")
    public List<SystemDtos.KpiDto> kpis(
            @RequestParam(required = false) UUID cycleId,
            @RequestParam(required = false) UUID categoryId,
            @RequestParam(required = false) Boolean archived
    ) {
        return service.kpis(cycleId, categoryId, archived);
    }

    @GetMapping("/kpis/{id}")
    public SystemDtos.KpiDto kpi(@PathVariable UUID id) {
        return service.kpi(id);
    }

    @PostMapping("/kpis")
    @PreAuthorize("hasRole('ADMINISTRATOR')")
    public SystemDtos.KpiDto createKpi(@Valid @RequestBody SystemDtos.KpiRequest request) {
        return service.createKpi(request);
    }

    @PutMapping("/kpis/{id}")
    @PreAuthorize("hasRole('ADMINISTRATOR')")
    public SystemDtos.KpiDto updateKpi(@PathVariable UUID id, @Valid @RequestBody SystemDtos.KpiRequest request) {
        return service.updateKpi(id, request);
    }

    @PostMapping("/kpis/{id}/archive")
    @PreAuthorize("hasRole('ADMINISTRATOR')")
    public SystemDtos.KpiDto archiveKpi(@PathVariable UUID id) {
        return service.archiveKpi(id);
    }

    @PostMapping("/kpis/{id}/rollover")
    @PreAuthorize("hasRole('ADMINISTRATOR')")
    public SystemDtos.KpiDto rollover(@PathVariable UUID id, @Valid @RequestBody SystemDtos.RolloverRequest request) {
        return service.rollover(id, request);
    }

    @GetMapping("/checkins/my")
    public List<SystemDtos.MyCheckinDto> myCheckins() {
        return service.myCheckins();
    }

    @PostMapping("/checkins")
    public SystemDtos.CheckinDetailDto submitCheckin(@Valid @RequestBody SystemDtos.CheckinRequest request) {
        return service.submitCheckin(request);
    }

    @GetMapping("/checkins/review")
    @PreAuthorize("hasRole('ADMINISTRATOR')")
    public List<SystemDtos.CheckinDetailDto> reviewQueue(@RequestParam(required = false) String state) {
        return service.reviewQueue(state);
    }

    @GetMapping("/checkins/{id}")
    public SystemDtos.CheckinDetailDto checkin(@PathVariable UUID id) {
        return service.checkin(id);
    }

    @PostMapping("/checkins/{id}/review")
    @PreAuthorize("hasRole('ADMINISTRATOR')")
    public SystemDtos.CheckinDetailDto review(@PathVariable UUID id, @Valid @RequestBody SystemDtos.ReviewRequest request) {
        return service.review(id, request);
    }

    @GetMapping("/monitoring")
    public List<SystemDtos.KpiStatusDto> monitoring(
            @RequestParam(required = false) UUID cycleId,
            @RequestParam(required = false) UUID categoryId,
            @RequestParam(required = false) String status
    ) {
        return service.monitoring(cycleId, categoryId, status);
    }

    @GetMapping("/monitoring/history")
    public List<SystemDtos.StatusHistoryDto> statusHistory(
            @RequestParam(required = false) UUID kpiId,
            @RequestParam(required = false) UUID cycleId,
            @RequestParam(required = false) UUID categoryId,
            @RequestParam(required = false) Integer limit
    ) {
        return service.statusHistory(kpiId, cycleId, categoryId, limit);
    }

    @GetMapping("/alerts/rules")
    public SystemDtos.StatusRuleDto rules() {
        return service.rules();
    }

    @PutMapping("/alerts/rules")
    @PreAuthorize("hasRole('ADMINISTRATOR')")
    public SystemDtos.StatusRuleDto updateRules(@Valid @RequestBody SystemDtos.StatusRuleRequest request) {
        return service.updateRules(request);
    }

    @GetMapping("/alerts/notifications")
    public List<SystemDtos.NotificationDto> notifications() {
        return service.notifications();
    }

    @PostMapping("/alerts/notifications/{id}/read")
    public void markNotificationRead(@PathVariable UUID id) {
        service.markNotificationRead(id);
    }

    @GetMapping("/dashboard")
    public SystemDtos.DashboardDto dashboard() {
        return service.dashboard();
    }

    @GetMapping("/reports")
    public SystemDtos.ReportPreviewDto report(
            @RequestParam(required = false) UUID cycleId,
            @RequestParam(required = false) UUID categoryId,
            @RequestParam(required = false) String status
    ) {
        return service.report(cycleId, categoryId, status);
    }

    @GetMapping("/reports/export")
    public ResponseEntity<byte[]> export(
            @RequestParam(required = false) UUID cycleId,
            @RequestParam(required = false) UUID categoryId,
            @RequestParam(required = false) String status
    ) {
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"wil-kpi-report.csv\"")
                .contentType(MediaType.parseMediaType("text/csv; charset=UTF-8"))
                .body(service.exportCsv(cycleId, categoryId, status));
    }

    @GetMapping("/action-plans")
    public List<SystemDtos.ActionPlanDto> actionPlans() {
        return service.actionPlans();
    }

    @PostMapping("/action-plans")
    @PreAuthorize("hasRole('ADMINISTRATOR')")
    public SystemDtos.ActionPlanDto createActionPlan(@Valid @RequestBody SystemDtos.ActionPlanRequest request) {
        return service.createActionPlan(request);
    }

    @PutMapping("/action-plans/{id}")
    @PreAuthorize("hasRole('ADMINISTRATOR')")
    public SystemDtos.ActionPlanDto updateActionPlan(@PathVariable UUID id,
                                                      @Valid @RequestBody SystemDtos.ActionPlanStatusRequest request) {
        return service.updateActionPlan(id, request);
    }
    
    @GetMapping("/reports/export/pdf")
    public ResponseEntity<byte[]> exportPdf(
            @RequestParam(required = false) UUID cycleId,
            @RequestParam(required = false) UUID categoryId,
            @RequestParam(required = false) String status
    ) {
        byte[] pdf = service.exportPdf(cycleId, categoryId, status);
        String filename = "wil-kpi-report-" + LocalDate.now(PdfReportExporter.REPORT_ZONE) + ".pdf";
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + filename + "\"")
                .contentType(MediaType.APPLICATION_PDF)
                .body(pdf);
    }
}
