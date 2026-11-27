CREATE TABLE users (
    user_id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    username varchar(80) NOT NULL UNIQUE,
    name varchar(120) NOT NULL,
    email varchar(255) NOT NULL UNIQUE,
    password_hash varchar(100) NOT NULL,
    role varchar(30) NOT NULL CHECK (role IN ('ADMINISTRATOR', 'KPI_OWNER', 'LEADERSHIP')),
    active boolean NOT NULL DEFAULT true,
    failed_attempts integer NOT NULL DEFAULT 0,
    locked_until timestamptz NULL,
    must_change_password boolean NOT NULL DEFAULT false,
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now()
);

CREATE TABLE sessions (
    session_id uuid PRIMARY KEY,
    user_id uuid NOT NULL REFERENCES users(user_id) ON DELETE CASCADE,
    expires_at timestamptz NOT NULL,
    last_activity timestamptz NOT NULL DEFAULT now(),
    revoked_at timestamptz NULL,
    created_at timestamptz NOT NULL DEFAULT now()
);

CREATE TABLE audit_logs (
    audit_id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    actor_id uuid NULL REFERENCES users(user_id),
    action varchar(80) NOT NULL,
    entity_type varchar(80) NOT NULL,
    entity_id varchar(100) NULL,
    occurred_at timestamptz NOT NULL DEFAULT now(),
    outcome varchar(20) NOT NULL CHECK (outcome IN ('SUCCESS', 'FAILURE'))
);

CREATE TABLE cycles (
    cycle_id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    name varchar(120) NOT NULL UNIQUE,
    type varchar(20) NOT NULL CHECK (type IN ('SEMESTER', 'ANNUAL')),
    start_date date NOT NULL,
    end_date date NOT NULL,
    CONSTRAINT cycles_date_order CHECK (end_date > start_date)
);

CREATE TABLE categories (
    category_id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    name varchar(120) NOT NULL UNIQUE,
    active boolean NOT NULL DEFAULT true
);

CREATE TABLE kpis (
    kpi_id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    cycle_id uuid NOT NULL REFERENCES cycles(cycle_id),
    category_id uuid NOT NULL REFERENCES categories(category_id),
    name varchar(200) NOT NULL,
    description text NULL,
    type varchar(20) NOT NULL CHECK (type IN ('COUNT', 'PERCENTAGE', 'CURRENCY', 'MILESTONE')),
    target numeric(18,4) NOT NULL,
    weight numeric(7,4) NULL CHECK (weight IS NULL OR (weight >= 0 AND weight <= 100)),
    unit varchar(40) NULL,
    frequency varchar(40) NOT NULL,
    archived boolean NOT NULL DEFAULT false,
    source_kpi_id uuid NULL REFERENCES kpis(kpi_id),
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now()
);

CREATE TABLE kpi_owners (
    kpi_id uuid NOT NULL REFERENCES kpis(kpi_id) ON DELETE CASCADE,
    user_id uuid NOT NULL REFERENCES users(user_id),
    PRIMARY KEY (kpi_id, user_id)
);

CREATE TABLE milestones (
    milestone_id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    kpi_id uuid NOT NULL REFERENCES kpis(kpi_id) ON DELETE CASCADE,
    name varchar(200) NOT NULL,
    due_date date NOT NULL,
    weight numeric(7,4) NULL CHECK (weight IS NULL OR weight >= 0)
);

CREATE TABLE checkin_schedules (
    schedule_id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    kpi_id uuid NOT NULL REFERENCES kpis(kpi_id) ON DELETE CASCADE,
    due_date date NOT NULL,
    created_at timestamptz NOT NULL DEFAULT now()
);

CREATE TABLE root_cause_tags (
    tag_id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    name varchar(120) NOT NULL UNIQUE,
    active boolean NOT NULL DEFAULT true
);

CREATE TABLE checkins (
    checkin_id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    schedule_id uuid NOT NULL REFERENCES checkin_schedules(schedule_id),
    owner_id uuid NOT NULL REFERENCES users(user_id),
    current_value numeric(18,4) NOT NULL,
    notes text NULL,
    root_cause_id uuid NULL REFERENCES root_cause_tags(tag_id),
    completion_rate numeric(7,4) NULL CHECK (completion_rate IS NULL OR (completion_rate >= 0 AND completion_rate <= 100)),
    submitted_at timestamptz NOT NULL DEFAULT now(),
    state varchar(20) NOT NULL CHECK (state IN ('SUBMITTED', 'VERIFIED', 'RETURNED')),
    supersedes_id uuid NULL REFERENCES checkins(checkin_id),
    created_at timestamptz NOT NULL DEFAULT now()
);

CREATE TABLE checkin_milestones (
    checkin_id uuid NOT NULL REFERENCES checkins(checkin_id) ON DELETE CASCADE,
    milestone_id uuid NOT NULL REFERENCES milestones(milestone_id),
    completed boolean NOT NULL DEFAULT false,
    PRIMARY KEY (checkin_id, milestone_id)
);

CREATE TABLE evidence (
    evidence_id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    checkin_id uuid NOT NULL REFERENCES checkins(checkin_id) ON DELETE CASCADE,
    kind varchar(20) NOT NULL CHECK (kind IN ('FILE', 'LINK', 'ATTENDANCE')),
    storage_key_or_url text NOT NULL,
    original_name varchar(255) NULL,
    content_type varchar(100) NULL,
    size_bytes bigint NULL CHECK (size_bytes IS NULL OR size_bytes >= 0),
    uploaded_at timestamptz NOT NULL DEFAULT now()
);

CREATE TABLE checkin_reviews (
    review_id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    checkin_id uuid NOT NULL REFERENCES checkins(checkin_id),
    reviewer_id uuid NOT NULL REFERENCES users(user_id),
    decision varchar(20) NOT NULL CHECK (decision IN ('VERIFIED', 'RETURNED')),
    remarks text NULL,
    reviewed_at timestamptz NOT NULL DEFAULT now()
);

CREATE TABLE kpi_status_history (
    status_id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    kpi_id uuid NOT NULL REFERENCES kpis(kpi_id) ON DELETE CASCADE,
    expected_rate numeric(7,4) NOT NULL CHECK (expected_rate >= 0 AND expected_rate <= 100),
    actual_rate numeric(7,4) NULL CHECK (actual_rate IS NULL OR (actual_rate >= 0 AND actual_rate <= 100)),
    status varchar(20) NOT NULL CHECK (status IN ('ON_TRACK', 'AT_RISK', 'OFF_TRACK')),
    completed boolean NOT NULL DEFAULT false,
    missed boolean NOT NULL DEFAULT false,
    no_data boolean NOT NULL DEFAULT false,
    overdue boolean NOT NULL DEFAULT false,
    evaluated_at timestamptz NOT NULL DEFAULT now()
);

CREATE TABLE status_rules (
    rule_id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    at_risk_gap numeric(7,4) NOT NULL DEFAULT -10,
    off_track_gap numeric(7,4) NOT NULL DEFAULT -25,
    reminder_lead integer NOT NULL DEFAULT 3,
    reminder_interval integer NOT NULL DEFAULT 2,
    max_alert_frequency integer NOT NULL DEFAULT 7,
    updated_by uuid NULL REFERENCES users(user_id),
    updated_at timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT status_rules_gap_order CHECK (off_track_gap < at_risk_gap),
    CONSTRAINT status_rules_nonnegative CHECK (reminder_lead >= 0 AND reminder_interval > 0 AND max_alert_frequency > 0)
);

CREATE TABLE notifications (
    notification_id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    recipient_id uuid NOT NULL REFERENCES users(user_id),
    kpi_id uuid NULL REFERENCES kpis(kpi_id),
    checkin_id uuid NULL REFERENCES checkins(checkin_id),
    kind varchar(40) NOT NULL,
    message text NOT NULL,
    state varchar(20) NOT NULL DEFAULT 'UNREAD' CHECK (state IN ('UNREAD', 'READ', 'SENT')),
    dedup_key varchar(255) NOT NULL UNIQUE,
    created_at timestamptz NOT NULL DEFAULT now(),
    sent_at timestamptz NULL,
    read_at timestamptz NULL,
    attempts integer NOT NULL DEFAULT 0 CHECK (attempts >= 0)
);

CREATE INDEX idx_sessions_user ON sessions(user_id);
CREATE INDEX idx_sessions_expires ON sessions(expires_at);
CREATE INDEX idx_sessions_last_activity ON sessions(last_activity);
CREATE INDEX idx_audit_logs_actor ON audit_logs(actor_id);
CREATE INDEX idx_audit_logs_occurred ON audit_logs(occurred_at);
CREATE INDEX idx_kpis_cycle ON kpis(cycle_id);
CREATE INDEX idx_kpis_category ON kpis(category_id);
CREATE INDEX idx_kpis_archived ON kpis(archived);
CREATE INDEX idx_kpi_owners_user ON kpi_owners(user_id);
CREATE INDEX idx_milestones_kpi ON milestones(kpi_id);
CREATE INDEX idx_schedules_kpi_due ON checkin_schedules(kpi_id, due_date);
CREATE INDEX idx_checkins_owner ON checkins(owner_id);
CREATE INDEX idx_checkins_state ON checkins(state);
CREATE INDEX idx_checkins_submitted ON checkins(submitted_at);
CREATE INDEX idx_checkins_supersedes ON checkins(supersedes_id);
CREATE INDEX idx_checkin_milestones_milestone ON checkin_milestones(milestone_id);
CREATE INDEX idx_evidence_checkin ON evidence(checkin_id);
CREATE INDEX idx_reviews_checkin ON checkin_reviews(checkin_id);
CREATE INDEX idx_reviews_reviewer ON checkin_reviews(reviewer_id);
CREATE INDEX idx_status_history_kpi_evaluated ON kpi_status_history(kpi_id, evaluated_at);
CREATE INDEX idx_notifications_recipient_state ON notifications(recipient_id, state);
CREATE INDEX idx_notifications_created ON notifications(created_at);

ALTER TABLE users ENABLE ROW LEVEL SECURITY;
ALTER TABLE sessions ENABLE ROW LEVEL SECURITY;
ALTER TABLE audit_logs ENABLE ROW LEVEL SECURITY;
ALTER TABLE cycles ENABLE ROW LEVEL SECURITY;
ALTER TABLE categories ENABLE ROW LEVEL SECURITY;
ALTER TABLE kpis ENABLE ROW LEVEL SECURITY;
ALTER TABLE kpi_owners ENABLE ROW LEVEL SECURITY;
ALTER TABLE milestones ENABLE ROW LEVEL SECURITY;
ALTER TABLE checkin_schedules ENABLE ROW LEVEL SECURITY;
ALTER TABLE root_cause_tags ENABLE ROW LEVEL SECURITY;
ALTER TABLE checkins ENABLE ROW LEVEL SECURITY;
ALTER TABLE checkin_milestones ENABLE ROW LEVEL SECURITY;
ALTER TABLE evidence ENABLE ROW LEVEL SECURITY;
ALTER TABLE checkin_reviews ENABLE ROW LEVEL SECURITY;
ALTER TABLE kpi_status_history ENABLE ROW LEVEL SECURITY;
ALTER TABLE status_rules ENABLE ROW LEVEL SECURITY;
ALTER TABLE notifications ENABLE ROW LEVEL SECURITY;
