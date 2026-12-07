package com.wil.kpi_backend.system.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public final class SystemDtos {

    private SystemDtos() {
    }

    public record CycleDto(UUID id, String name, String type, LocalDate startDate, LocalDate endDate) {
    }

    public record CategoryDto(UUID id, String name, boolean active) {
    }

    public record TagDto(UUID id, String name, boolean active) {
    }

    public record MilestoneRequest(
            @NotBlank String name,
            @NotNull LocalDate dueDate,
            BigDecimal weight
    ) {
    }

    public record KpiRequest(
            @NotNull UUID cycleId,
            @NotNull UUID categoryId,
            @NotBlank String name,
            String description,
            @NotBlank @Pattern(regexp = "COUNT|PERCENTAGE|CURRENCY|MILESTONE") String type,
            @NotNull BigDecimal target,
            BigDecimal weight,
            String unit,
            @NotBlank String frequency,
            List<UUID> ownerIds,
            List<MilestoneRequest> milestones,
            List<LocalDate> scheduleDates
    ) {
    }

    public record MilestoneDto(UUID id, String name, LocalDate dueDate, BigDecimal weight) {
    }

    public record KpiDto(
            UUID id,
            UUID cycleId,
            String cycleName,
            UUID categoryId,
            String categoryName,
            String name,
            String description,
            String type,
            BigDecimal target,
            BigDecimal weight,
            String unit,
            String frequency,
            boolean archived,
            UUID sourceKpiId,
            List<UUID> ownerIds,
            List<String> ownerNames,
            List<MilestoneDto> milestones,
            List<LocalDate> scheduleDates
    ) {
    }

    public record RolloverRequest(@NotNull UUID targetCycleId) {
    }

    public record CheckinRequest(
            @NotNull UUID scheduleId,
            @NotNull BigDecimal currentValue,
            String notes,
            @NotBlank @Pattern(regexp = "FILE|LINK|ATTENDANCE") String evidenceKind,
            @NotBlank String evidenceRef,
            String originalName,
            UUID rootCauseId,
            List<UUID> completedMilestoneIds
    ) {
    }

    public record MyCheckinDto(
            UUID scheduleId,
            UUID kpiId,
            String kpiName,
            LocalDate dueDate,
            UUID checkinId,
            BigDecimal currentValue,
            String state,
            BigDecimal completionRate,
            Instant submittedAt
    ) {
    }

    public record EvidenceDto(UUID id, String kind, String ref, String originalName) {
    }

    public record CheckinDetailDto(
            UUID id,
            UUID scheduleId,
            UUID kpiId,
            String kpiName,
            UUID ownerId,
            String ownerName,
            BigDecimal currentValue,
            String notes,
            UUID rootCauseId,
            String rootCauseName,
            BigDecimal completionRate,
            Instant submittedAt,
            String state,
            UUID supersedesId,
            List<EvidenceDto> evidence,
            List<UUID> completedMilestoneIds,
            BigDecimal expectedRate
    ) {
    }

    public record ReviewRequest(
            @NotBlank @Pattern(regexp = "VERIFIED|RETURNED") String decision,
            String remarks
    ) {
    }

    public record StatusRuleDto(
            UUID id,
            BigDecimal atRiskGap,
            BigDecimal offTrackGap,
            Integer reminderLead,
            Integer reminderInterval,
            Integer maxAlertFrequency
    ) {
    }

    public record StatusRuleRequest(
            @NotNull BigDecimal atRiskGap,
            @NotNull BigDecimal offTrackGap,
            @NotNull Integer reminderLead,
            @NotNull Integer reminderInterval,
            @NotNull Integer maxAlertFrequency
    ) {
    }

    public record NotificationDto(
            UUID id,
            UUID kpiId,
            String kpiName,
            UUID checkinId,
            String kind,
            String message,
            String state,
            Instant createdAt
    ) {
    }

    public record KpiStatusDto(
            UUID kpiId,
            String kpiName,
            UUID cycleId,
            String cycleName,
            UUID categoryId,
            String categoryName,
            BigDecimal target,
            BigDecimal weight,
            BigDecimal expectedRate,
            BigDecimal actualRate,
            String status,
            boolean completed,
            boolean missed,
            boolean noData,
            boolean overdue,
            Instant evaluatedAt,
            List<String> ownerNames
    ) {
    }

    public record CategoryStatDto(String categoryName, long total, long atRisk) {
    }

    public record DashboardDto(
            long totalKpis,
            long onTrack,
            long atRisk,
            long offTrack,
            long noData,
            long overdue,
            BigDecimal weightedAchievement,
            List<CategoryStatDto> categories,
            List<CheckinDetailDto> recentCheckins
    ) {
    }

    public record ReportRowDto(
            String kpiName,
            String cycleName,
            String categoryName,
            String type,
            String target,
            String weight,
            String actualRate,
            String expectedRate,
            String status,
            String owners
    ) {
    }

    public record ReportPreviewDto(List<ReportRowDto> rows, int total) {
    }

    public record ReportPdfRowDto(
        String kpiName,
        String cycleName,
        String categoryName,
        String type,
        String target,
        String weight,
        String actualRate,
        String expectedRate,
        String status,
        String owners,
        List<String> evidenceRefs,
        String rootCauseSummary
        ) {
        }

        public record ReportPdfDto(
                Instant generatedAt,
                String cycleLabel,
                String categoryLabel,
                String statusLabel,
                List<ReportPdfRowDto> rows
        ) {
        }

    public record StatusHistoryDto(
            UUID id,
            UUID kpiId,
            String kpiName,
            BigDecimal expectedRate,
            BigDecimal actualRate,
            String status,
            boolean noData,
            boolean overdue,
            Instant evaluatedAt
    ) {
    }

    public record ActionPlanRequest(
            @NotNull UUID kpiId,
            @NotBlank String title,
            @NotBlank String issue,
            String supportingData,
            String contributingFactors,
            @NotBlank String suggestedAction,
            @NotBlank @Pattern(regexp = "HIGH|MEDIUM|LOW") String priority,
            @NotBlank String expectedOutcome,
            String timeline
    ) {
    }

    public record ActionPlanStatusRequest(
            @NotBlank @Pattern(regexp = "APPROVED|IN_PROGRESS|COMPLETED|CANCELLED") String status,
            String remarks
    ) {
    }

    public record ActionPlanDto(
            UUID id,
            UUID kpiId,
            String kpiName,
            String title,
            String issue,
            String supportingData,
            String contributingFactors,
            String suggestedAction,
            String priority,
            String expectedOutcome,
            String timeline,
            String status,
            UUID createdBy,
            String createdByName,
            Instant createdAt,
            UUID decidedBy,
            Instant decidedAt,
            String decisionRemarks
    ) {
    }
}
