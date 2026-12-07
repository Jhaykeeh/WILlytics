
package com.wil.kpi_backend.system;

import com.wil.kpi_backend.auth.AuthSupport;
import com.wil.kpi_backend.common.ApiException;
import com.wil.kpi_backend.common.AuditService;
import com.wil.kpi_backend.common.enums.AuditAction;
import com.wil.kpi_backend.common.enums.AuditOutcome;
import com.wil.kpi_backend.system.dto.SystemDtos;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.core.namedparam.SqlParameterSource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class SystemService {

    private static final BigDecimal HUNDRED = new BigDecimal("100");

    private final NamedParameterJdbcTemplate jdbc;
    private final AuditService auditService;

    public SystemService(NamedParameterJdbcTemplate jdbc, AuditService auditService) {
        this.jdbc = jdbc;
        this.auditService = auditService;
    }

    public List<SystemDtos.CycleDto> cycles() {
        return jdbc.query(
                "SELECT cycle_id, name, type, start_date, end_date FROM cycles ORDER BY start_date DESC, name",
                (rs, row) -> new SystemDtos.CycleDto(
                        uuid(rs, "cycle_id"),
                        rs.getString("name"),
                        rs.getString("type"),
                        localDate(rs, "start_date"),
                        localDate(rs, "end_date")
                )
        );
    }

    public List<SystemDtos.CategoryDto> categories() {
        return jdbc.query(
                "SELECT category_id, name, active FROM categories ORDER BY name",
                (rs, row) -> new SystemDtos.CategoryDto(
                        uuid(rs, "category_id"),
                        rs.getString("name"),
                        rs.getBoolean("active")
                )
        );
    }

    public List<SystemDtos.TagDto> rootCauseTags() {
        return jdbc.query(
                "SELECT tag_id, name, active FROM root_cause_tags ORDER BY name",
                (rs, row) -> new SystemDtos.TagDto(
                        uuid(rs, "tag_id"),
                        rs.getString("name"),
                        rs.getBoolean("active")
                )
        );
    }

    public List<SystemDtos.KpiDto> kpis(UUID cycleId, UUID categoryId, Boolean archived) {
        return findKpis(null, cycleId, categoryId, archived == null ? false : archived);
    }

    public SystemDtos.KpiDto kpi(UUID id) {
        List<SystemDtos.KpiDto> matches = findKpis(id, null, null, null);
        if (matches.isEmpty()) {
            throw notFound("KPI not found");
        }
        return matches.getFirst();
    }

    private List<SystemDtos.KpiDto> findKpis(UUID id, UUID cycleId, UUID categoryId, Boolean archived) {
        StringBuilder sql = new StringBuilder("""
                SELECT k.kpi_id, k.cycle_id, c.name AS cycle_name, k.category_id, cat.name AS category_name,
                       k.name, k.description, k.type, k.target, k.weight, k.unit, k.frequency,
                       k.archived, k.source_kpi_id
                FROM kpis k
                JOIN cycles c ON c.cycle_id = k.cycle_id
                JOIN categories cat ON cat.category_id = k.category_id
                WHERE 1 = 1
                """);

        MapSqlParameterSource params = new MapSqlParameterSource();

        if (id != null) {
            sql.append(" AND k.kpi_id = CAST(:id AS uuid)");
            params.addValue("id", id);
        }

        if (cycleId != null) {
            sql.append(" AND k.cycle_id = :cycleId");
            params.addValue("cycleId", cycleId);
        }

        if (categoryId != null) {
            sql.append(" AND k.category_id = :categoryId");
            params.addValue("categoryId", categoryId);
        }

        if (archived != null) {
            sql.append(" AND k.archived = :archived");
            params.addValue("archived", archived);
        }

        if (isOwnerRole()) {
            sql.append(" AND EXISTS (SELECT 1 FROM kpi_owners o WHERE o.kpi_id = k.kpi_id AND o.user_id = :actorId)");
            params.addValue("actorId", actorId());
        }

        sql.append(" ORDER BY c.start_date DESC, k.name");

        return jdbc.query(sql.toString(), params, (rs, row) -> mapKpi(rs));
    }

    @Transactional
    public SystemDtos.KpiDto createKpi(SystemDtos.KpiRequest request) {
        requireAdmin();
        validateKpiReferences(request);
        validateWeight(request.cycleId(), null, request.weight());

        UUID id = UUID.randomUUID();

        jdbc.update("""
                INSERT INTO kpis (kpi_id, cycle_id, category_id, name, description, type, target, weight, unit, frequency)
                VALUES (:kpiId, :cycleId, :categoryId, :name, :description, :type, :target, :weight, :unit, :frequency)
                """, new MapSqlParameterSource()
                .addValue("kpiId", id)
                .addValue("cycleId", request.cycleId())
                .addValue("categoryId", request.categoryId())
                .addValue("name", request.name())
                .addValue("description", request.description())
                .addValue("type", request.type())
                .addValue("target", request.target())
                .addValue("weight", request.weight())
                .addValue("unit", request.unit())
                .addValue("frequency", request.frequency()));

        replaceOwners(id, request.ownerIds());
        insertMilestones(id, request.milestones());
        insertSchedules(id, request.scheduleDates());

        auditService.record(AuditAction.KPI_CREATE, "KPI", id.toString(), AuditOutcome.SUCCESS);

        return kpi(id);
    }

    @Transactional
    public SystemDtos.KpiDto updateKpi(UUID id, SystemDtos.KpiRequest request) {
        requireAdmin();

        kpi(id);
        validateKpiReferences(request);
        validateWeight(request.cycleId(), id, request.weight());

        jdbc.update("""
                UPDATE kpis
                SET cycle_id = :cycleId, category_id = :categoryId, name = :name, description = :description,
                    type = :type, target = :target, weight = :weight, unit = :unit, frequency = :frequency,
                    updated_at = now()
                WHERE kpi_id = :kpiId
                """, new MapSqlParameterSource()
                .addValue("kpiId", id)
                .addValue("cycleId", request.cycleId())
                .addValue("categoryId", request.categoryId())
                .addValue("name", request.name())
                .addValue("description", request.description())
                .addValue("type", request.type())
                .addValue("target", request.target())
                .addValue("weight", request.weight())
                .addValue("unit", request.unit())
                .addValue("frequency", request.frequency()));

        replaceOwners(id, request.ownerIds());
        insertMilestones(id, request.milestones());
        insertSchedules(id, request.scheduleDates());

        auditService.record(AuditAction.KPI_UPDATE, "KPI", id.toString(), AuditOutcome.SUCCESS);

        return kpi(id);
    }

    @Transactional
    public SystemDtos.KpiDto archiveKpi(UUID id) {
        requireAdmin();

        kpi(id);

        jdbc.update(
                "UPDATE kpis SET archived = true, updated_at = now() WHERE kpi_id = :id",
                Map.of("id", id)
        );

        auditService.record(AuditAction.KPI_ARCHIVE, "KPI", id.toString(), AuditOutcome.SUCCESS);

        return kpi(id);
    }

    @Transactional
    public SystemDtos.KpiDto rollover(UUID id, SystemDtos.RolloverRequest request) {
        requireAdmin();

        SystemDtos.KpiDto source = kpi(id);

        if (!exists("SELECT 1 FROM cycles WHERE cycle_id = :id",
                Map.of("id", request.targetCycleId()))) {
            throw notFound("Target cycle not found");
        }

        LocalDate targetStart = cycles().stream()
                .filter(cycle -> cycle.id().equals(request.targetCycleId()))
                .map(SystemDtos.CycleDto::startDate)
                .findFirst()
                .orElseThrow(() -> notFound("Target cycle not found"));

        Integer shift = jdbc.queryForObject("""
                SELECT (:targetStart - start_date) FROM cycles WHERE cycle_id = :source
                """, new MapSqlParameterSource()
                .addValue("targetStart", targetStart)
                .addValue("source", source.cycleId()), Integer.class);

        int days = shift == null ? 0 : shift;
        UUID newId = UUID.randomUUID();

        jdbc.update("""
                INSERT INTO kpis (kpi_id, cycle_id, category_id, name, description, type, target, weight, unit, frequency, source_kpi_id)
                VALUES (:kpiId, :cycleId, :categoryId, :name, :description, :type, :target, :weight, :unit, :frequency, :sourceId)
                """, new MapSqlParameterSource()
                .addValue("kpiId", newId)
                .addValue("cycleId", request.targetCycleId())
                .addValue("categoryId", source.categoryId())
                .addValue("name", source.name())
                .addValue("description", source.description())
                .addValue("type", source.type())
                .addValue("target", source.target())
                .addValue("weight", source.weight())
                .addValue("unit", source.unit())
                .addValue("frequency", source.frequency())
                .addValue("sourceId", id));

        jdbc.update("""
                INSERT INTO kpi_owners (kpi_id, user_id)
                SELECT :newId, user_id FROM kpi_owners WHERE kpi_id = :oldId
                """, new MapSqlParameterSource()
                .addValue("newId", newId)
                .addValue("oldId", id));

        jdbc.update("""
                INSERT INTO milestones (kpi_id, name, due_date, weight)
                SELECT :newId, name, due_date + :days, weight FROM milestones WHERE kpi_id = :oldId
                """, new MapSqlParameterSource()
                .addValue("newId", newId)
                .addValue("days", days)
                .addValue("oldId", id));

        jdbc.update("""
                INSERT INTO checkin_schedules (kpi_id, due_date)
                SELECT :newId, due_date + :days FROM checkin_schedules WHERE kpi_id = :oldId
                """, new MapSqlParameterSource()
                .addValue("newId", newId)
                .addValue("days", days)
                .addValue("oldId", id));

        auditService.record(AuditAction.KPI_ROLLOVER, "KPI", newId.toString(), AuditOutcome.SUCCESS);

        return kpi(newId);
    }

    public List<SystemDtos.MyCheckinDto> myCheckins() {
        return jdbc.query("""
                SELECT s.schedule_id, s.kpi_id, k.name AS kpi_name, s.due_date,
                       ci.checkin_id, ci.current_value, ci.state, ci.completion_rate, ci.submitted_at
                FROM checkin_schedules s
                JOIN kpis k ON k.kpi_id = s.kpi_id
                JOIN kpi_owners o ON o.kpi_id = k.kpi_id AND o.user_id = :actorId
                LEFT JOIN LATERAL (
                    SELECT c.* FROM checkins c WHERE c.schedule_id = s.schedule_id ORDER BY c.submitted_at DESC LIMIT 1
                ) ci ON true
                ORDER BY s.due_date, k.name
                """, Map.of("actorId", actorId()), (rs, row) -> new SystemDtos.MyCheckinDto(
                uuid(rs, "schedule_id"),
                uuid(rs, "kpi_id"),
                rs.getString("kpi_name"),
                localDate(rs, "due_date"),
                nullableUuid(rs, "checkin_id"),
                rs.getBigDecimal("current_value"),
                rs.getString("state"),
                rs.getBigDecimal("completion_rate"),
                instant(rs, "submitted_at")
        ));
    }

    @Transactional
    public SystemDtos.CheckinDetailDto submitCheckin(SystemDtos.CheckinRequest request) {
        UUID actor = actorId();
        ScheduleInfo schedule = scheduleInfo(request.scheduleId());

        if (!exists("SELECT 1 FROM kpi_owners WHERE kpi_id = :kpiId AND user_id = :userId",
                Map.of("kpiId", schedule.kpiId(), "userId", actor))) {
            throw new ApiException(HttpStatus.FORBIDDEN, "FORBIDDEN", "You are not assigned to this KPI");
        }

        SystemDtos.StatusRuleDto rules = rules();
        BigDecimal expected = expectedRate(schedule.startDate(), schedule.endDate());
        BigDecimal actual = completionRate(schedule, request.currentValue(), request.completedMilestoneIds());

        if (actual.subtract(expected).compareTo(rules.atRiskGap()) < 0 && request.rootCauseId() == null) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "ROOT_CAUSE_REQUIRED",
                    "Select a root cause when the KPI is behind schedule");
        }

        if (request.rootCauseId() != null && !exists(
                "SELECT 1 FROM root_cause_tags WHERE tag_id = :id AND active = true",
                Map.of("id", request.rootCauseId()))) {
            throw badRequest("Root cause not found");
        }

        UUID supersedes = jdbc.query("""
                SELECT checkin_id FROM checkins WHERE schedule_id = :scheduleId ORDER BY submitted_at DESC LIMIT 1
                """, Map.of("scheduleId", request.scheduleId()),
                (rs, row) -> uuid(rs, "checkin_id"))
                .stream().findFirst().orElse(null);

        UUID id = UUID.randomUUID();

        jdbc.update("""
                INSERT INTO checkins (checkin_id, schedule_id, owner_id, current_value, notes, root_cause_id,
                                      completion_rate, state, supersedes_id)
                VALUES (:id, :scheduleId, :ownerId, :value, :notes, :rootCauseId, :completion, 'SUBMITTED', :supersedes)
                """, new MapSqlParameterSource()
                .addValue("id", id)
                .addValue("scheduleId", request.scheduleId())
                .addValue("ownerId", actor)
                .addValue("value", request.currentValue())
                .addValue("notes", request.notes())
                .addValue("rootCauseId", request.rootCauseId())
                .addValue("completion", actual)
                .addValue("supersedes", supersedes));

        jdbc.update("""
                INSERT INTO evidence (evidence_id, checkin_id, kind, storage_key_or_url, original_name)
                VALUES (:id, :checkinId, :kind, :ref, :name)
                """, new MapSqlParameterSource()
                .addValue("id", UUID.randomUUID())
                .addValue("checkinId", id)
                .addValue("kind", request.evidenceKind())
                .addValue("ref", request.evidenceRef())
                .addValue("name", request.originalName()));

        if (request.completedMilestoneIds() != null) {
            for (UUID milestoneId : request.completedMilestoneIds()) {
                if (!exists("SELECT 1 FROM milestones WHERE milestone_id = :id AND kpi_id = :kpiId",
                        Map.of("id", milestoneId, "kpiId", schedule.kpiId()))) {
                    throw badRequest("Milestone does not belong to this KPI");
                }

                jdbc.update("""
                        INSERT INTO checkin_milestones (checkin_id, milestone_id, completed)
                        VALUES (:checkinId, :milestoneId, true)
                        """, Map.of("checkinId", id, "milestoneId", milestoneId));
            }
        }

        auditService.record(AuditAction.CHECKIN_SUBMIT, "CHECKIN", id.toString(), AuditOutcome.SUCCESS);

        notifyAdmins("CHECKIN_SUBMITTED", "New check-in submitted for " + schedule.name(), id, schedule.kpiId());

        return checkin(id);
    }

    public SystemDtos.CheckinDetailDto checkin(UUID id) {
        SystemDtos.CheckinDetailDto detail = jdbc.query("""
                SELECT ci.checkin_id, s.schedule_id, s.kpi_id, k.name AS kpi_name, ci.owner_id, u.name AS owner_name,
                       ci.current_value, ci.notes, ci.root_cause_id, rt.name AS root_cause_name, ci.completion_rate,
                       ci.submitted_at, ci.state, ci.supersedes_id, cy.start_date, cy.end_date
                FROM checkins ci
                JOIN checkin_schedules s ON s.schedule_id = ci.schedule_id
                JOIN kpis k ON k.kpi_id = s.kpi_id
                JOIN users u ON u.user_id = ci.owner_id
                JOIN cycles cy ON cy.cycle_id = k.cycle_id
                LEFT JOIN root_cause_tags rt ON rt.tag_id = ci.root_cause_id
                WHERE ci.checkin_id = :id
                """, Map.of("id", id), (rs, row) -> new SystemDtos.CheckinDetailDto(
                uuid(rs, "checkin_id"),
                uuid(rs, "schedule_id"),
                uuid(rs, "kpi_id"),
                rs.getString("kpi_name"),
                uuid(rs, "owner_id"),
                rs.getString("owner_name"),
                rs.getBigDecimal("current_value"),
                rs.getString("notes"),
                nullableUuid(rs, "root_cause_id"),
                rs.getString("root_cause_name"),
                rs.getBigDecimal("completion_rate"),
                instant(rs, "submitted_at"),
                rs.getString("state"),
                nullableUuid(rs, "supersedes_id"),
                List.of(),
                List.of(),
                expectedRate(localDate(rs, "start_date"), localDate(rs, "end_date"))
        )).stream().findFirst().orElseThrow(() -> notFound("Check-in not found"));

        if (!AuthSupport.hasRole("ADMINISTRATOR") && !AuthSupport.hasRole("LEADERSHIP")
                && !detail.ownerId().equals(actorId())) {
            throw notFound("Check-in not found");
        }

        List<SystemDtos.EvidenceDto> evidence = jdbc.query("""
                SELECT evidence_id, kind, storage_key_or_url, original_name
                FROM evidence WHERE checkin_id = :id ORDER BY uploaded_at
                """, Map.of("id", id), (rs, row) -> new SystemDtos.EvidenceDto(
                uuid(rs, "evidence_id"),
                rs.getString("kind"),
                rs.getString("storage_key_or_url"),
                rs.getString("original_name")
        ));

        List<UUID> milestones = jdbc.query("""
                SELECT milestone_id FROM checkin_milestones
                WHERE checkin_id = :id AND completed = true
                """, Map.of("id", id), (rs, row) -> uuid(rs, "milestone_id"));

        return new SystemDtos.CheckinDetailDto(
                detail.id(), detail.scheduleId(), detail.kpiId(), detail.kpiName(),
                detail.ownerId(), detail.ownerName(), detail.currentValue(), detail.notes(),
                detail.rootCauseId(), detail.rootCauseName(), detail.completionRate(),
                detail.submittedAt(), detail.state(), detail.supersedesId(),
                evidence, milestones, detail.expectedRate()
        );
    }

    public List<SystemDtos.CheckinDetailDto> reviewQueue(String state) {
        requireAdmin();

        String target = state == null || state.isBlank() ? "SUBMITTED" : state;

        List<UUID> ids = jdbc.query(
                "SELECT checkin_id FROM checkins WHERE state = :state ORDER BY submitted_at",
                Map.of("state", target),
                (rs, row) -> uuid(rs, "checkin_id")
        );

        return ids.stream().map(this::checkin).toList();
    }

    @Transactional
    public SystemDtos.CheckinDetailDto review(UUID id, SystemDtos.ReviewRequest request) {
        requireAdmin();

        SystemDtos.CheckinDetailDto detail = checkin(id);

        if (!"SUBMITTED".equals(detail.state())) {
            throw badRequest("Only submitted check-ins can be reviewed");
        }

        jdbc.update("""
                INSERT INTO checkin_reviews (review_id, checkin_id, reviewer_id, decision, remarks)
                VALUES (:id, :checkinId, :reviewerId, :decision, :remarks)
                """, new MapSqlParameterSource()
                .addValue("id", UUID.randomUUID())
                .addValue("checkinId", id)
                .addValue("reviewerId", actorId())
                .addValue("decision", request.decision())
                .addValue("remarks", request.remarks()));

        jdbc.update(
                "UPDATE checkins SET state = :state WHERE checkin_id = :id",
                new MapSqlParameterSource()
                        .addValue("state", request.decision())
                        .addValue("id", id)
        );

        notifyUser(
                detail.ownerId(),
                "CHECKIN_" + request.decision(),
                "Check-in for " + detail.kpiName() + " was " + request.decision().toLowerCase(),
                id,
                detail.kpiId()
        );

        auditService.record(AuditAction.CHECKIN_REVIEW, "CHECKIN", id.toString(), AuditOutcome.SUCCESS);

        return checkin(id);
    }

    public SystemDtos.StatusRuleDto rules() {
        return jdbc.query("""
                SELECT rule_id, at_risk_gap, off_track_gap, reminder_lead, reminder_interval, max_alert_frequency
                FROM status_rules LIMIT 1
                """, (rs, row) -> new SystemDtos.StatusRuleDto(
                uuid(rs, "rule_id"),
                rs.getBigDecimal("at_risk_gap"),
                rs.getBigDecimal("off_track_gap"),
                rs.getInt("reminder_lead"),
                rs.getInt("reminder_interval"),
                rs.getInt("max_alert_frequency")
        )).getFirst();
    }

    @Transactional
    public SystemDtos.StatusRuleDto updateRules(SystemDtos.StatusRuleRequest request) {
        requireAdmin();

        if (request.offTrackGap().compareTo(request.atRiskGap()) >= 0) {
            throw badRequest("Off-track gap must be lower than at-risk gap");
        }

        if (request.reminderLead() < 0 || request.reminderInterval() <= 0 || request.maxAlertFrequency() <= 0) {
            throw badRequest("Reminder settings must be positive");
        }

        jdbc.update("""
                UPDATE status_rules
                SET at_risk_gap = :atRisk, off_track_gap = :offTrack, reminder_lead = :lead,
                    reminder_interval = :interval, max_alert_frequency = :maxAlerts,
                    updated_by = :actor, updated_at = now()
                """, new MapSqlParameterSource()
                .addValue("atRisk", request.atRiskGap())
                .addValue("offTrack", request.offTrackGap())
                .addValue("lead", request.reminderLead())
                .addValue("interval", request.reminderInterval())
                .addValue("maxAlerts", request.maxAlertFrequency())
                .addValue("actor", actorId()));

        auditService.record(AuditAction.CONFIG_CHANGE, "STATUS_RULES", "default", AuditOutcome.SUCCESS);

        return rules();
    }

    public List<SystemDtos.NotificationDto> notifications() {
        return jdbc.query("""
                SELECT n.notification_id, n.kpi_id, k.name AS kpi_name, n.checkin_id, n.kind, n.message, n.state, n.created_at
                FROM notifications n LEFT JOIN kpis k ON k.kpi_id = n.kpi_id
                WHERE n.recipient_id = :actorId ORDER BY n.created_at DESC LIMIT 100
                """, Map.of("actorId", actorId()), (rs, row) -> new SystemDtos.NotificationDto(
                uuid(rs, "notification_id"),
                nullableUuid(rs, "kpi_id"),
                rs.getString("kpi_name"),
                nullableUuid(rs, "checkin_id"),
                rs.getString("kind"),
                rs.getString("message"),
                rs.getString("state"),
                instant(rs, "created_at")
        ));
    }

    public void markNotificationRead(UUID id) {
        jdbc.update("""
                UPDATE notifications SET state = 'READ', read_at = now()
                WHERE notification_id = :id AND recipient_id = :actorId
                """, new MapSqlParameterSource()
                .addValue("id", id)
                .addValue("actorId", actorId()));
    }

    public List<SystemDtos.KpiStatusDto> monitoring(UUID cycleId, UUID categoryId, String status) {
        SystemDtos.StatusRuleDto rules = rules();

        List<SystemDtos.KpiStatusDto> result = new ArrayList<>();

        for (SystemDtos.KpiDto kpi : kpis(cycleId, categoryId, false)) {
            SystemDtos.KpiStatusDto item = evaluate(kpi, rules);

            if (status == null || status.isBlank() || status.equals(item.status())) {
                result.add(item);
            }
        }

        return result;
    }

    public SystemDtos.DashboardDto dashboard() {
        List<SystemDtos.KpiStatusDto> statuses = monitoring(null, null, null);

        long onTrack = statuses.stream().filter(s -> s.status().equals("ON_TRACK")).count();
        long atRisk = statuses.stream().filter(s -> s.status().equals("AT_RISK")).count();
        long offTrack = statuses.stream().filter(s -> s.status().equals("OFF_TRACK")).count();
        long noData = statuses.stream().filter(SystemSql -> SystemSql.noData()).count();
        long overdue = statuses.stream().filter(SystemSql -> SystemSql.overdue()).count();

        BigDecimal weightedSum = BigDecimal.ZERO;
        BigDecimal weightSum = BigDecimal.ZERO;

        for (SystemDtos.KpiStatusDto status : statuses) {
            if (status.weight() != null && status.actualRate() != null) {
                weightedSum = weightedSum.add(status.actualRate().multiply(status.weight()));
                weightSum = weightSum.add(status.weight());
            }
        }

        BigDecimal weighted = weightSum.compareTo(BigDecimal.ZERO) == 0
                ? BigDecimal.ZERO
                : weightedSum.divide(weightSum, 1, RoundingMode.HALF_UP);

        Map<String, long[]> groups = new HashMap<>();

        for (SystemDtos.KpiStatusDto status : statuses) {
            long[] values = groups.computeIfAbsent(status.categoryName(), key -> new long[2]);
            values[0]++;

            if (!status.status().equals("ON_TRACK")) {
                values[1]++;
            }
        }

        List<SystemDtos.CategoryStatDto> categories = groups.entrySet().stream()
                .sorted(Map.Entry.comparingByKey())
                .map(entry -> new SystemDtos.CategoryStatDto(
                        entry.getKey(),
                        entry.getValue()[0],
                        entry.getValue()[1]
                ))
                .toList();

        return new SystemDtos.DashboardDto(
                statuses.size(), onTrack, atRisk, offTrack, noData, overdue,
                weighted, categories, recentCheckins()
        );
    }

    public SystemDtos.ReportPreviewDto report(UUID cycleId, UUID categoryId, String status) {
        List<SystemDtos.ReportRowDto> rows = monitoring(cycleId, categoryId, status).stream()
                .map(this::reportRow)
                .toList();

        return new SystemDtos.ReportPreviewDto(rows, rows.size());
    }

    public byte[] exportCsv(UUID cycleId, UUID categoryId, String status) {
        StringBuilder csv = new StringBuilder("\uFEFF");

        csv.append(csvLine(
                "KPI", "Cycle", "Category", "Type", "Target",
                "Weight", "Actual %", "Expected %", "Status", "Owners"
        ));

        for (SystemDtos.ReportRowDto row : report(cycleId, categoryId, status).rows()) {
            csv.append(csvLine(
                    row.kpiName(), row.cycleName(), row.categoryName(), row.type(),
                    row.target(), row.weight(), row.actualRate(), row.expectedRate(),
                    row.status(), row.owners()
            ));
        }

        auditService.record(AuditAction.REPORT_EXPORT, "REPORT", "csv", AuditOutcome.SUCCESS);

        return csv.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8);
    }

    // PDF REPORT EXPORT

    public byte[] exportPdf(UUID cycleId, UUID categoryId, String status) {
        List<SystemDtos.KpiStatusDto> statuses = monitoring(cycleId, categoryId, status);

        if (statuses.isEmpty()) {
            throw new ApiException(
                    HttpStatus.NOT_FOUND,
                    "NO_DATA",
                    "No KPIs match the selected filters."
            );
        }

        List<UUID> kpiIds = statuses.stream()
                .map(SystemDtos.KpiStatusDto::kpiId)
                .toList();

        Map<UUID, String> types = new HashMap<>();

        for (SystemDtos.KpiDto kpi : kpis(cycleId, categoryId, false)) {
            types.put(kpi.id(), kpi.type());
        }

        Map<UUID, List<String>> evidence = verifiedEvidenceRefs(kpiIds);
        Map<UUID, String> rootCauses = verifiedRootCauseSummaries(kpiIds);

        List<SystemDtos.ReportPdfRowDto> rows = statuses.stream()
                .map(item -> new SystemDtos.ReportPdfRowDto(
                        item.kpiName(),
                        item.cycleName(),
                        item.categoryName(),
                        types.getOrDefault(item.kpiId(), ""),
                        plain(item.target()),
                        plain(item.weight()),
                        plain(item.actualRate()),
                        plain(item.expectedRate()),
                        item.status(),
                        String.join(", ", item.ownerNames()),
                        evidence.getOrDefault(item.kpiId(), List.of()),
                        rootCauses.getOrDefault(item.kpiId(), "")
                ))
                .toList();

        SystemDtos.ReportPdfDto report = new SystemDtos.ReportPdfDto(
                Instant.now(),

                cycleId == null
                        ? "All cycles"
                        : cycles().stream()
                                .filter(c -> c.id().equals(cycleId))
                                .map(SystemDtos.CycleDto::name)
                                .findFirst()
                                .orElse("Unknown cycle"),

                categoryId == null
                        ? "All categories"
                        : categories().stream()
                                .filter(c -> c.id().equals(categoryId))
                                .map(SystemDtos.CategoryDto::name)
                                .findFirst()
                                .orElse("Unknown category"),

                status == null || status.isBlank()
                        ? "All statuses"
                        : status.replace('_', ' '),

                rows
        );

        byte[] pdf = PdfReportExporter.render(report);

        auditService.record(
                AuditAction.REPORT_EXPORT,
                "REPORT",
                "pdf",
                AuditOutcome.SUCCESS
        );

        return pdf;
    }

    // Verified check-ins only (FR-4.10).
    // Never exposes storage keys: files show their original name.
    private Map<UUID, List<String>> verifiedEvidenceRefs(List<UUID> kpiIds) {
        Map<UUID, List<String>> result = new HashMap<>();

        jdbc.query("""
                SELECT s.kpi_id, e.kind, e.storage_key_or_url, e.original_name
                FROM evidence e
                JOIN checkins ci ON ci.checkin_id = e.checkin_id
                JOIN checkin_schedules s ON s.schedule_id = ci.schedule_id
                WHERE ci.state = 'VERIFIED'
                  AND s.kpi_id IN (:kpiIds)
                ORDER BY ci.submitted_at DESC, e.uploaded_at
                """,
                new MapSqlParameterSource().addValue("kpiIds", kpiIds),
                rs -> {
                    String kind = rs.getString("kind");
                    String name = rs.getString("original_name");
                    String ref = rs.getString("storage_key_or_url");

                    String shown = "FILE".equals(kind)
                            ? (name == null || name.isBlank() ? "file" : name)
                            : ref;

                    if (shown != null && shown.length() > 120) {
                        shown = shown.substring(0, 117) + "...";
                    }

                    if (shown != null && !shown.isBlank()) {
                        result.computeIfAbsent(
                                uuid(rs, "kpi_id"),
                                key -> new ArrayList<>()
                        ).add(kind + ": " + shown);
                    }
                });

        return result;
    }

    // Summarize root causes from verified check-ins only.
    private Map<UUID, String> verifiedRootCauseSummaries(List<UUID> kpiIds) {
        Map<UUID, List<String>> parts = new HashMap<>();

        jdbc.query("""
                SELECT s.kpi_id, t.name, count(*) AS n
                FROM checkins ci
                JOIN checkin_schedules s ON s.schedule_id = ci.schedule_id
                JOIN root_cause_tags t ON t.tag_id = ci.root_cause_id
                WHERE ci.state = 'VERIFIED'
                  AND s.kpi_id IN (:kpiIds)
                GROUP BY s.kpi_id, t.name
                ORDER BY s.kpi_id, n DESC, t.name
                """,
                new MapSqlParameterSource().addValue("kpiIds", kpiIds),
                rs -> {
                    parts.computeIfAbsent(
                            uuid(rs, "kpi_id"),
                            key -> new ArrayList<>()
                    ).add(
                            rs.getString("name") + " (" + rs.getLong("n") + ")"
                    );
                });

        Map<UUID, String> result = new HashMap<>();

        parts.forEach((id, list) ->
                result.put(id, String.join("; ", list))
        );

        return result;
    }

    public List<SystemDtos.StatusHistoryDto> statusHistory(
            UUID kpiId,
            UUID cycleId,
            UUID categoryId,
            Integer limit
    ) {
        int rowLimit = limit == null ? 200 : Math.min(Math.max(limit, 1), 500);

        StringBuilder sql = new StringBuilder("""
                SELECT h.status_id, h.kpi_id, k.name AS kpi_name, h.expected_rate, h.actual_rate,
                       h.status, h.no_data, h.overdue, h.evaluated_at
                FROM kpi_status_history h
                JOIN kpis k ON k.kpi_id = h.kpi_id
                JOIN cycles c ON c.cycle_id = k.cycle_id
                JOIN categories cat ON cat.category_id = k.category_id
                WHERE 1 = 1
                """);

        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("rowLimit", rowLimit);

        if (kpiId != null) {
            sql.append(" AND h.kpi_id = :kpiId");
            params.addValue("kpiId", kpiId);
        }

        if (cycleId != null) {
            sql.append(" AND k.cycle_id = :cycleId");
            params.addValue("cycleId", cycleId);
        }

        if (categoryId != null) {
            sql.append(" AND k.category_id = :categoryId");
            params.addValue("categoryId", categoryId);
        }

        if (isOwnerRole()) {
            sql.append(" AND EXISTS (SELECT 1 FROM kpi_owners o WHERE o.kpi_id = k.kpi_id AND o.user_id = :actorId)");
            params.addValue("actorId", actorId());
        }

        sql.append(" ORDER BY h.evaluated_at DESC LIMIT :rowLimit");

        return jdbc.query(sql.toString(), params, (rs, row) ->
                new SystemDtos.StatusHistoryDto(
                        uuid(rs, "status_id"),
                        uuid(rs, "kpi_id"),
                        rs.getString("kpi_name"),
                        rs.getBigDecimal("expected_rate"),
                        rs.getBigDecimal("actual_rate"),
                        rs.getBoolean("no_data") ? "NO_DATA" : rs.getString("status"),
                        rs.getBoolean("no_data"),
                        rs.getBoolean("overdue"),
                        instant(rs, "evaluated_at")
                )
        );
    }

    public List<SystemDtos.ActionPlanDto> actionPlans() {
        return findActionPlans(null);
    }

    @Transactional
    public SystemDtos.ActionPlanDto createActionPlan(SystemDtos.ActionPlanRequest request) {
        requireAdmin();

        if (!exists("SELECT 1 FROM kpis WHERE kpi_id = :id",
                Map.of("id", request.kpiId()))) {
            throw notFound("KPI not found");
        }

        UUID id = UUID.randomUUID();
        UUID actor = actorId();

        jdbc.update("""
                INSERT INTO action_plans (action_plan_id, kpi_id, title, issue, supporting_data,
                                          contributing_factors, suggested_action, priority, expected_outcome,
                                          timeline, created_by, decided_by, decided_at)
                VALUES (:id, :kpiId, :title, :issue, :supportingData, :contributingFactors, :suggestedAction,
                        :priority, :expectedOutcome, :timeline, :createdBy, :decidedBy, now())
                """, new MapSqlParameterSource()
                .addValue("id", id)
                .addValue("kpiId", request.kpiId())
                .addValue("title", request.title())
                .addValue("issue", request.issue())
                .addValue("supportingData", request.supportingData())
                .addValue("contributingFactors", request.contributingFactors())
                .addValue("suggestedAction", request.suggestedAction())
                .addValue("priority", request.priority())
                .addValue("expectedOutcome", request.expectedOutcome())
                .addValue("timeline", request.timeline())
                .addValue("createdBy", actor)
                .addValue("decidedBy", actor));

        auditService.record(AuditAction.RECOMMENDATION_APPROVE, "ACTION_PLAN", id.toString(), AuditOutcome.SUCCESS);

        return actionPlan(id);
    }

    @Transactional
    public SystemDtos.ActionPlanDto updateActionPlan(
            UUID id,
            SystemDtos.ActionPlanStatusRequest request
    ) {
        requireAdmin();
        actionPlan(id);

        int updated = jdbc.update("""
                UPDATE action_plans
                SET status = :status, decision_remarks = :remarks, decided_by = :decidedBy, decided_at = now()
                WHERE action_plan_id = :id
                """, new MapSqlParameterSource()
                .addValue("status", request.status())
                .addValue("remarks", request.remarks())
                .addValue("decidedBy", actorId())
                .addValue("id", id));

        if (updated == 0) {
            throw notFound("Action plan not found");
        }

        auditService.record(AuditAction.ACTION_PLAN_UPDATE, "ACTION_PLAN", id.toString(), AuditOutcome.SUCCESS);

        return actionPlan(id);
    }

    private List<SystemDtos.ActionPlanDto> findActionPlans(UUID id) {
        StringBuilder sql = new StringBuilder("""
                SELECT ap.action_plan_id, ap.kpi_id, k.name AS kpi_name, ap.title, ap.issue,
                       ap.supporting_data, ap.contributing_factors, ap.suggested_action, ap.priority,
                       ap.expected_outcome, ap.timeline, ap.status, ap.created_by, creator.name AS created_by_name,
                       ap.created_at, ap.decided_by, ap.decided_at, ap.decision_remarks
                FROM action_plans ap
                JOIN kpis k ON k.kpi_id = ap.kpi_id
                JOIN users creator ON creator.user_id = ap.created_by
                WHERE 1 = 1
                """);

        MapSqlParameterSource params = new MapSqlParameterSource();

        if (id != null) {
            sql.append(" AND ap.action_plan_id = :id");
            params.addValue("id", id);
        }

        if (isOwnerRole()) {
            sql.append(" AND EXISTS (SELECT 1 FROM kpi_owners o WHERE o.kpi_id = ap.kpi_id AND o.user_id = :actorId)");
            params.addValue("actorId", actorId());
        }

        sql.append(" ORDER BY ap.created_at DESC");

        return jdbc.query(sql.toString(), params, (rs, row) ->
                new SystemDtos.ActionPlanDto(
                        uuid(rs, "action_plan_id"),
                        uuid(rs, "kpi_id"),
                        rs.getString("kpi_name"),
                        rs.getString("title"),
                        rs.getString("issue"),
                        rs.getString("supporting_data"),
                        rs.getString("contributing_factors"),
                        rs.getString("suggested_action"),
                        rs.getString("priority"),
                        rs.getString("expected_outcome"),
                        rs.getString("timeline"),
                        rs.getString("status"),
                        uuid(rs, "created_by"),
                        rs.getString("created_by_name"),
                        instant(rs, "created_at"),
                        nullableUuid(rs, "decided_by"),
                        instant(rs, "decided_at"),
                        rs.getString("decision_remarks")
                )
        );
    }

    private SystemDtos.ActionPlanDto actionPlan(UUID id) {
        return findActionPlans(id).stream()
                .findFirst()
                .orElseThrow(() -> notFound("Action plan not found"));
    }

    // Pure calculation: it writes nothing.
    // History and alerts are recorded by AlertEngine.
    SystemDtos.KpiStatusDto evaluate(
            SystemDtos.KpiDto kpi,
            SystemDtos.StatusRuleDto rules
    ) {
        CycleDates dates = cycleDates(kpi.cycleId());

        BigDecimal expected = expectedRate(dates.startDate(), dates.endDate());

        BigDecimal actual = jdbc.query("""
                SELECT ci.completion_rate FROM checkins ci
                JOIN checkin_schedules s ON s.schedule_id = ci.schedule_id
                WHERE s.kpi_id = :kpiId AND ci.state = 'VERIFIED'
                ORDER BY ci.submitted_at DESC LIMIT 1
                """, Map.of("kpiId", kpi.id()),
                (rs, row) -> rs.getBigDecimal("completion_rate"))
                .stream().findFirst().orElse(null);

        boolean overdue = jdbc.queryForObject("""
                SELECT count(*) FROM checkin_schedules s
                WHERE s.kpi_id = :kpiId AND s.due_date < CURRENT_DATE
                  AND NOT EXISTS (
                      SELECT 1 FROM checkins ci
                      WHERE ci.schedule_id = s.schedule_id AND ci.state = 'VERIFIED'
                  )
                """, Map.of("kpiId", kpi.id()), Integer.class) > 0;

        boolean noData = actual == null;

        String status;

        if (noData) {
            status = "NO_DATA";
        } else {
            BigDecimal gap = actual.subtract(expected);

            status = gap.compareTo(rules.offTrackGap()) < 0 ? "OFF_TRACK"
                    : gap.compareTo(rules.atRiskGap()) < 0 ? "AT_RISK"
                    : "ON_TRACK";
        }

        boolean completed = actual != null && actual.compareTo(HUNDRED) >= 0;
        boolean missed = expected.compareTo(HUNDRED) >= 0
                && (actual == null || actual.compareTo(HUNDRED) < 0);

        return new SystemDtos.KpiStatusDto(
                kpi.id(), kpi.name(), kpi.cycleId(), kpi.cycleName(),
                kpi.categoryId(), kpi.categoryName(), kpi.target(), kpi.weight(),
                expected, actual, status, completed, missed, noData, overdue,
                Instant.now(), kpi.ownerNames()
        );
    }

    private List<SystemDtos.CheckinDetailDto> recentCheckins() {
        StringBuilder sql = new StringBuilder("""
                SELECT ci.checkin_id FROM checkins ci
                JOIN checkin_schedules s ON s.schedule_id = ci.schedule_id
                JOIN kpis k ON k.kpi_id = s.kpi_id
                WHERE 1 = 1
                """);

        MapSqlParameterSource params = new MapSqlParameterSource();

        if (isOwnerRole()) {
            sql.append(" AND EXISTS (SELECT 1 FROM kpi_owners o WHERE o.kpi_id = k.kpi_id AND o.user_id = :actorId)");
            params.addValue("actorId", actorId());
        }

        sql.append(" ORDER BY ci.submitted_at DESC LIMIT 5");

        return jdbc.query(sql.toString(), params, (rs, row) ->
                uuid(rs, "checkin_id")
        ).stream().map(this::checkin).toList();
    }

    private SystemDtos.ReportRowDto reportRow(SystemDtos.KpiStatusDto status) {
        return new SystemDtos.ReportRowDto(
                status.kpiName(),
                status.cycleName(),
                status.categoryName(),
                "KPI",
                plain(status.target()),
                plain(status.weight()),
                plain(status.actualRate()),
                plain(status.expectedRate()),
                status.status(),
                String.join(", ", status.ownerNames())
        );
    }

    private SystemDtos.KpiDto mapKpi(ResultSet rs) throws SQLException {
        UUID id = uuid(rs, "kpi_id");

        List<UUID> ownerIds = jdbc.query(
                "SELECT user_id FROM kpi_owners WHERE kpi_id = :id ORDER BY user_id",
                Map.of("id", id),
                (ownerRs, row) -> uuid(ownerRs, "user_id")
        );

        List<String> ownerNames = jdbc.query("""
                SELECT u.name FROM kpi_owners o JOIN users u ON u.user_id = o.user_id
                WHERE o.kpi_id = :id ORDER BY u.name
                """, Map.of("id", id),
                (ownerRs, row) -> ownerRs.getString("name"));

        List<SystemDtos.MilestoneDto> milestones = jdbc.query("""
                SELECT milestone_id, name, due_date, weight
                FROM milestones WHERE kpi_id = :id ORDER BY due_date
                """, Map.of("id", id), (mRs, row) ->
                new SystemDtos.MilestoneDto(
                        uuid(mRs, "milestone_id"),
                        mRs.getString("name"),
                        localDate(mRs, "due_date"),
                        mRs.getBigDecimal("weight")
                )
        );

        List<LocalDate> schedules = jdbc.query(
                "SELECT due_date FROM checkin_schedules WHERE kpi_id = :id ORDER BY due_date",
                Map.of("id", id),
                (sRs, row) -> localDate(sRs, "due_date")
        );

        return new SystemDtos.KpiDto(
                id,
                uuid(rs, "cycle_id"),
                rs.getString("cycle_name"),
                uuid(rs, "category_id"),
                rs.getString("category_name"),
                rs.getString("name"),
                rs.getString("description"),
                rs.getString("type"),
                rs.getBigDecimal("target"),
                rs.getBigDecimal("weight"),
                rs.getString("unit"),
                rs.getString("frequency"),
                rs.getBoolean("archived"),
                nullableUuid(rs, "source_kpi_id"),
                ownerIds,
                ownerNames,
                milestones,
                schedules
        );
    }

    private void validateKpiReferences(SystemDtos.KpiRequest request) {
        if (request.ownerIds() == null || request.ownerIds().isEmpty()) {
            throw badRequest("At least one KPI owner is required");
        }

        if (!exists("SELECT 1 FROM cycles WHERE cycle_id = :id",
                Map.of("id", request.cycleId()))) {
            throw notFound("Cycle not found");
        }

        if (!exists("SELECT 1 FROM categories WHERE category_id = :id AND active = true",
                Map.of("id", request.categoryId()))) {
            throw notFound("Category not found");
        }

        for (UUID ownerId : request.ownerIds()) {
            String role = jdbc.query(
                    "SELECT role FROM users WHERE user_id = :id AND active = true",
                    Map.of("id", ownerId),
                    (rs, row) -> rs.getString("role")
            ).stream().findFirst().orElse(null);

            if (!"KPI_OWNER".equals(role)) {
                throw badRequest("All owners must be active KPI owners");
            }
        }

        if (request.target() == null || request.target().compareTo(BigDecimal.ZERO) < 0) {
            throw badRequest("Target must be zero or greater");
        }
    }

    private void validateWeight(UUID cycleId, UUID excludeKpiId, BigDecimal weight) {
        if (weight == null) {
            return;
        }

        BigDecimal total;

        if (excludeKpiId == null) {
            total = jdbc.queryForObject("""
                    SELECT COALESCE(SUM(weight), 0)
                    FROM kpis
                    WHERE cycle_id = :cycleId AND archived = false
                    """, Map.of("cycleId", cycleId), BigDecimal.class);
        } else {
            total = jdbc.queryForObject("""
                    SELECT COALESCE(SUM(weight), 0) FROM kpis
                    WHERE cycle_id = :cycleId AND archived = false AND kpi_id <> :excludeId
                    """, new MapSqlParameterSource()
                    .addValue("cycleId", cycleId)
                    .addValue("excludeId", excludeKpiId), BigDecimal.class);
        }

        if (total.add(weight).compareTo(HUNDRED) > 0) {
            throw new ApiException(
                    HttpStatus.CONFLICT,
                    "WEIGHT_EXCEEDED",
                    "Total KPI weight in this cycle cannot exceed 100%"
            );
        }
    }

    private void replaceOwners(UUID kpiId, List<UUID> ownerIds) {
        jdbc.update(
                "DELETE FROM kpi_owners WHERE kpi_id = :id",
                Map.of("id", kpiId)
        );

        SqlParameterSource[] batch = ownerIds.stream()
                .map(owner -> (SqlParameterSource) new MapSqlParameterSource()
                        .addValue("kpiId", kpiId)
                        .addValue("userId", owner))
                .toArray(SqlParameterSource[]::new);

        jdbc.batchUpdate(
                "INSERT INTO kpi_owners (kpi_id, user_id) VALUES (:kpiId, :userId)",
                batch
        );
    }

    private void insertMilestones(UUID kpiId, List<SystemDtos.MilestoneRequest> milestones) {
        if (milestones == null || milestones.isEmpty()) {
            return;
        }

        SqlParameterSource[] batch = milestones.stream()
                .map(milestone -> (SqlParameterSource) new MapSqlParameterSource()
                        .addValue("id", UUID.randomUUID())
                        .addValue("kpiId", kpiId)
                        .addValue("name", milestone.name())
                        .addValue("dueDate", milestone.dueDate())
                        .addValue("weight", milestone.weight()))
                .toArray(SqlParameterSource[]::new);

        jdbc.batchUpdate("""
                INSERT INTO milestones (milestone_id, kpi_id, name, due_date, weight)
                VALUES (:id, :kpiId, :name, :dueDate, :weight)
                """, batch);
    }

    private void insertSchedules(UUID kpiId, List<LocalDate> dates) {
        if (dates == null || dates.isEmpty()) {
            return;
        }

        for (LocalDate date : dates) {
            if (!exists("""
                    SELECT 1 FROM checkin_schedules
                    WHERE kpi_id = :kpiId AND due_date = :dueDate
                    """, Map.of("kpiId", kpiId, "dueDate", date))) {

                jdbc.update("""
                        INSERT INTO checkin_schedules (schedule_id, kpi_id, due_date)
                        VALUES (:id, :kpiId, :dueDate)
                        """, new MapSqlParameterSource()
                        .addValue("id", UUID.randomUUID())
                        .addValue("kpiId", kpiId)
                        .addValue("dueDate", date));
            }
        }
    }

    private ScheduleInfo scheduleInfo(UUID scheduleId) {
        return jdbc.query("""
                SELECT s.kpi_id, k.name, cy.start_date, cy.end_date, k.type, k.target
                FROM checkin_schedules s
                JOIN kpis k ON k.kpi_id = s.kpi_id
                JOIN cycles cy ON cy.cycle_id = k.cycle_id
                WHERE s.schedule_id = :id
                """, Map.of("id", scheduleId), (rs, row) ->
                new ScheduleInfo(
                        uuid(rs, "kpi_id"),
                        rs.getString("name"),
                        localDate(rs, "start_date"),
                        localDate(rs, "end_date"),
                        rs.getString("type"),
                        rs.getBigDecimal("target")
                )
        ).stream().findFirst().orElseThrow(() -> notFound("Check-in schedule not found"));
    }

    private BigDecimal completionRate(
            ScheduleInfo schedule,
            BigDecimal value,
            List<UUID> completedMilestoneIds
    ) {
        if ("MILESTONE".equals(schedule.type())) {
            Integer total = jdbc.queryForObject(
                    "SELECT count(*) FROM milestones WHERE kpi_id = :kpiId",
                    Map.of("kpiId", schedule.kpiId()),
                    Integer.class
            );

            int done = completedMilestoneIds == null ? 0 : completedMilestoneIds.size();

            return total == null || total == 0
                    ? BigDecimal.ZERO
                    : BigDecimal.valueOf(done).multiply(HUNDRED)
                            .divide(BigDecimal.valueOf(total), 1, RoundingMode.HALF_UP);
        }

        if (schedule.target().compareTo(BigDecimal.ZERO) == 0) {
            return value.compareTo(BigDecimal.ZERO) >= 0 ? HUNDRED : BigDecimal.ZERO;
        }

        BigDecimal rate = value.multiply(HUNDRED)
                .divide(schedule.target(), 1, RoundingMode.HALF_UP);

        return clamp(rate);
    }

    private BigDecimal expectedRate(LocalDate start, LocalDate end) {
        long totalDays = ChronoUnit.DAYS.between(start, end);

        if (totalDays <= 0) {
            return HUNDRED;
        }

        long elapsed = ChronoUnit.DAYS.between(start, LocalDate.now());

        return clamp(
                BigDecimal.valueOf(elapsed)
                        .multiply(HUNDRED)
                        .divide(BigDecimal.valueOf(totalDays), 1, RoundingMode.HALF_UP)
        );
    }

    private CycleDates cycleDates(UUID cycleId) {
        return jdbc.query(
                "SELECT start_date, end_date FROM cycles WHERE cycle_id = :id",
                Map.of("id", cycleId),
                (rs, row) -> new CycleDates(
                        localDate(rs, "start_date"),
                        localDate(rs, "end_date")
                )
        ).getFirst();
    }

    private void notifyAdmins(String kind, String message, UUID checkinId, UUID kpiId) {
        List<UUID> admins = jdbc.query(
                "SELECT user_id FROM users WHERE role = 'ADMINISTRATOR' AND active = true",
                (rs, row) -> uuid(rs, "user_id")
        );

        for (UUID admin : admins) {
            notifyUser(admin, kind, message, checkinId, kpiId);
        }
    }

    private void notifyUser(
            UUID recipient,
            String kind,
            String message,
            UUID checkinId,
            UUID kpiId
    ) {
        jdbc.update("""
                INSERT INTO notifications (notification_id, recipient_id, kpi_id, checkin_id, kind, message, dedup_key)
                VALUES (:id, :recipient, :kpiId, :checkinId, :kind, :message, :dedup)
                ON CONFLICT (dedup_key) DO NOTHING
                """, new MapSqlParameterSource()
                .addValue("id", UUID.randomUUID())
                .addValue("recipient", recipient)
                .addValue("kpiId", kpiId)
                .addValue("checkinId", checkinId)
                .addValue("kind", kind)
                .addValue("message", message)
                .addValue("dedup", kind + ":" + checkinId + ":" + recipient));
    }

    private boolean exists(String sql, Map<String, ?> params) {
        Integer count = jdbc.queryForObject(
                "SELECT count(*) FROM (" + sql + ") AS q",
                new MapSqlParameterSource(params),
                Integer.class
        );

        return count != null && count > 0;
    }

    private boolean isOwnerRole() {
        return AuthSupport.hasRole("KPI_OWNER");
    }

    private UUID actorId() {
        UUID id = AuthSupport.currentUserId();

        if (id == null) {
            throw new ApiException(
                    HttpStatus.UNAUTHORIZED,
                    "UNAUTHORIZED",
                    "Authentication required"
            );
        }

        return id;
    }

    private void requireAdmin() {
        if (!AuthSupport.hasRole("ADMINISTRATOR")) {
            throw new ApiException(
                    HttpStatus.FORBIDDEN,
                    "FORBIDDEN",
                    "Administrator access required"
            );
        }
    }

    private static ApiException badRequest(String message) {
        return new ApiException(
                HttpStatus.BAD_REQUEST,
                "VALIDATION_FAILED",
                message
        );
    }

    private static ApiException notFound(String message) {
        return new ApiException(
                HttpStatus.NOT_FOUND,
                "NOT_FOUND",
                message
        );
    }

    private static BigDecimal clamp(BigDecimal value) {
        if (value.compareTo(BigDecimal.ZERO) < 0) {
            return BigDecimal.ZERO;
        }

        return value.compareTo(HUNDRED) > 0 ? HUNDRED : value;
    }

    private static String plain(BigDecimal value) {
        return value == null ? "" : value.stripTrailingZeros().toPlainString();
    }

    private static String csvLine(String... values) {
        StringBuilder line = new StringBuilder();

        for (int i = 0; i < values.length; i++) {
            if (i > 0) {
                line.append(',');
            }

            String value = values[i] == null ? "" : values[i].replace("\"", "\"\"");

            if (value.matches("^[=+\\-@].*")) {
                value = "'" + value;
            }

            line.append('"').append(value).append('"');
        }

        return line.append('\n').toString();
    }

    private static UUID uuid(ResultSet rs, String column) throws SQLException {
        return UUID.fromString(rs.getString(column));
    }

    private static UUID nullableUuid(ResultSet rs, String column) throws SQLException {
        String value = rs.getString(column);
        return value == null ? null : UUID.fromString(value);
    }

    private static LocalDate localDate(ResultSet rs, String column) throws SQLException {
        java.sql.Date date = rs.getDate(column);
        return date == null ? null : date.toLocalDate();
    }

    private static Instant instant(ResultSet rs, String column) throws SQLException {
        Timestamp timestamp = rs.getTimestamp(column);
        return timestamp == null ? null : timestamp.toInstant();
    }

    private record ScheduleInfo(
            UUID kpiId,
            String name,
            LocalDate startDate,
            LocalDate endDate,
            String type,
            BigDecimal target
    ) {
    }

    private record CycleDates(LocalDate startDate, LocalDate endDate) {
    }
}
