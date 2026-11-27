INSERT INTO users (
    user_id, username, name, email, password_hash, role, active, failed_attempts, must_change_password
) VALUES (
    '11111111-1111-4111-8111-111111111111',
    'admin',
    'System Administrator',
    'admin@wil.cit-u.edu.ph',
    '$2b$10$OA97A5K3SRlDq2Cny0kIIuMlSX5YzSntdFpfYhjFfaQeJcqWRbUyO',
    'ADMINISTRATOR',
    true,
    0,
    true
)
ON CONFLICT (username) DO NOTHING;

INSERT INTO status_rules (
    rule_id, at_risk_gap, off_track_gap, reminder_lead, reminder_interval, max_alert_frequency, updated_by
) VALUES (
    '22222222-2222-4222-8222-222222222222',
    -10,
    -25,
    3,
    2,
    7,
    '11111111-1111-4111-8111-111111111111'
)
ON CONFLICT (rule_id) DO NOTHING;

INSERT INTO categories (category_id, name, active) VALUES
    ('33333333-3333-4333-8333-333333333331', 'Startup Incubation', true),
    ('33333333-3333-4333-8333-333333333332', 'Workshops and Training', true),
    ('33333333-3333-4333-8333-333333333333', 'Partnerships', true),
    ('33333333-3333-4333-8333-333333333334', 'Intellectual Property', true)
ON CONFLICT (name) DO NOTHING;

INSERT INTO root_cause_tags (tag_id, name, active) VALUES
    ('44444444-4444-4444-8444-444444444441', 'Budget constraint', true),
    ('44444444-4444-4444-8444-444444444442', 'Staff availability', true),
    ('44444444-4444-4444-8444-444444444443', 'Vendor or partner delay', true),
    ('44444444-4444-4444-8444-444444444444', 'Scope change', true),
    ('44444444-4444-4444-8444-444444444445', 'Data unavailable', true),
    ('44444444-4444-4444-8444-444444444446', 'Other', true)
ON CONFLICT (name) DO NOTHING;
