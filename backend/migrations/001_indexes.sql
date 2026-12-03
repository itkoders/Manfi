-- Manfi query indexes (safe to run repeatedly).
-- The base tables are provisioned in the isolated "manfi" schema.

CREATE INDEX IF NOT EXISTS idx_teachers_center_full_name
    ON manfi.teachers (center_id, full_name);
CREATE INDEX IF NOT EXISTS idx_teachers_center_teacher_uid
    ON manfi.teachers (center_id, teacher_uid);
CREATE INDEX IF NOT EXISTS idx_teachers_invite_key
    ON manfi.teachers (invite_key);
CREATE INDEX IF NOT EXISTS idx_groups_center_name
    ON manfi.study_groups (center_id, name);
CREATE INDEX IF NOT EXISTS idx_students_center_full_name
    ON manfi.students (center_id, full_name);
CREATE INDEX IF NOT EXISTS idx_students_portal_key
    ON manfi.students (portal_key);
CREATE INDEX IF NOT EXISTS idx_attendance_center_date
    ON manfi.attendance_records (center_id, date DESC);
CREATE INDEX IF NOT EXISTS idx_homework_center_assigned_date
    ON manfi.homework_records (center_id, assigned_date DESC);
CREATE INDEX IF NOT EXISTS idx_tests_center_created_epoch
    ON manfi.assessment_tests (center_id, created_at_epoch DESC);
CREATE INDEX IF NOT EXISTS idx_attempts_center_submitted_epoch
    ON manfi.test_attempts (center_id, submitted_at_epoch DESC);
CREATE INDEX IF NOT EXISTS idx_payments_center_payment_date
    ON manfi.payment_records (center_id, payment_date DESC);
CREATE INDEX IF NOT EXISTS idx_notifications_center_created_epoch
    ON manfi.notification_records (center_id, created_at_epoch DESC);
