CREATE TABLE action_plans (
    action_plan_id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    kpi_id uuid NOT NULL REFERENCES kpis(kpi_id) ON DELETE CASCADE,
    title varchar(200) NOT NULL,
    issue text NOT NULL,
    supporting_data text NULL,
    contributing_factors text NULL,
    suggested_action text NOT NULL,
    priority varchar(10) NOT NULL CHECK (priority IN ('HIGH', 'MEDIUM', 'LOW')),
    expected_outcome text NOT NULL,
    timeline varchar(120) NULL,
    status varchar(20) NOT NULL DEFAULT 'APPROVED' CHECK (status IN ('APPROVED', 'IN_PROGRESS', 'COMPLETED', 'CANCELLED')),
    created_by uuid NOT NULL REFERENCES users(user_id),
    created_at timestamptz NOT NULL DEFAULT now(),
    decided_by uuid NULL REFERENCES users(user_id),
    decided_at timestamptz NULL,
    decision_remarks text NULL
);

CREATE INDEX idx_action_plans_kpi ON action_plans(kpi_id);
CREATE INDEX idx_action_plans_status ON action_plans(status);
