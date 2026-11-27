INSERT INTO cycles (name, type, start_date, end_date) VALUES
    ('AY 2026-2027 First Semester', 'SEMESTER', DATE '2026-08-01', DATE '2026-12-31'),
    ('AY 2026-2027 Second Semester', 'SEMESTER', DATE '2027-01-01', DATE '2027-05-31'),
    ('Annual 2026', 'ANNUAL', DATE '2026-01-01', DATE '2026-12-31')
ON CONFLICT (name) DO NOTHING;
