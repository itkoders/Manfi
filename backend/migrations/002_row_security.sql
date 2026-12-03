-- Enable tenant and role isolation for the Manfi API.
-- API sessions set app.role, app.center_id and role-specific IDs transaction-locally.

ALTER TABLE manfi.centers ENABLE ROW LEVEL SECURITY;
ALTER TABLE manfi.centers FORCE ROW LEVEL SECURITY;
ALTER TABLE manfi.admin_portals ENABLE ROW LEVEL SECURITY;
ALTER TABLE manfi.admin_portals FORCE ROW LEVEL SECURITY;
ALTER TABLE manfi.teachers ENABLE ROW LEVEL SECURITY;
ALTER TABLE manfi.teachers FORCE ROW LEVEL SECURITY;
ALTER TABLE manfi.study_groups ENABLE ROW LEVEL SECURITY;
ALTER TABLE manfi.study_groups FORCE ROW LEVEL SECURITY;
ALTER TABLE manfi.students ENABLE ROW LEVEL SECURITY;
ALTER TABLE manfi.students FORCE ROW LEVEL SECURITY;
ALTER TABLE manfi.attendance_records ENABLE ROW LEVEL SECURITY;
ALTER TABLE manfi.attendance_records FORCE ROW LEVEL SECURITY;
ALTER TABLE manfi.homework_records ENABLE ROW LEVEL SECURITY;
ALTER TABLE manfi.homework_records FORCE ROW LEVEL SECURITY;
ALTER TABLE manfi.assessment_tests ENABLE ROW LEVEL SECURITY;
ALTER TABLE manfi.assessment_tests FORCE ROW LEVEL SECURITY;
ALTER TABLE manfi.test_attempts ENABLE ROW LEVEL SECURITY;
ALTER TABLE manfi.test_attempts FORCE ROW LEVEL SECURITY;
ALTER TABLE manfi.payment_records ENABLE ROW LEVEL SECURITY;
ALTER TABLE manfi.payment_records FORCE ROW LEVEL SECURITY;
ALTER TABLE manfi.notification_records ENABLE ROW LEVEL SECURITY;
ALTER TABLE manfi.notification_records FORCE ROW LEVEL SECURITY;
ALTER TABLE manfi.parent_portals ENABLE ROW LEVEL SECURITY;
ALTER TABLE manfi.parent_portals FORCE ROW LEVEL SECURITY;

CREATE POLICY centers_scope ON manfi.centers
USING (
  (current_setting('app.role', true) = 'admin' AND id = current_setting('app.center_id', true))
  OR (current_setting('app.role', true) = 'teacher' AND id = current_setting('app.center_id', true))
  OR (current_setting('app.role', true) = 'bootstrap')
)
WITH CHECK (
  current_setting('app.role', true) = 'bootstrap'
  OR (current_setting('app.role', true) = 'admin' AND id = current_setting('app.center_id', true))
);

CREATE POLICY admin_portals_scope ON manfi.admin_portals
USING (
  (current_setting('app.role', true) = 'admin' AND center_id = current_setting('app.center_id', true))
  OR current_setting('app.role', true) IN ('login', 'bootstrap')
)
WITH CHECK (
  (current_setting('app.role', true) = 'admin' AND center_id = current_setting('app.center_id', true))
  OR (current_setting('app.role', true) = 'bootstrap'
      AND EXISTS (
        SELECT 1 FROM manfi.centers c
        WHERE c.id = center_id AND c.owner_uid = owner_uid
      ))
);

CREATE POLICY teachers_scope ON manfi.teachers
USING (
  (current_setting('app.role', true) = 'admin' AND center_id = current_setting('app.center_id', true))
  OR (current_setting('app.role', true) = 'teacher'
      AND center_id = current_setting('app.center_id', true)
      AND id = current_setting('app.teacher_id', true))
  OR current_setting('app.role', true) = 'login'
)
WITH CHECK (
  (current_setting('app.role', true) = 'admin' AND center_id = current_setting('app.center_id', true))
  OR (current_setting('app.role', true) = 'teacher'
      AND center_id = current_setting('app.center_id', true)
      AND id = current_setting('app.teacher_id', true))
);

CREATE POLICY study_groups_scope ON manfi.study_groups
USING (
  (current_setting('app.role', true) = 'admin' AND center_id = current_setting('app.center_id', true))
  OR (current_setting('app.role', true) = 'teacher' AND center_id = current_setting('app.center_id', true)
      AND (teacher_uid = current_setting('app.teacher_uid', true)
           OR assigned_teacher_id = current_setting('app.teacher_id', true)))
)
WITH CHECK (
  (current_setting('app.role', true) = 'admin' AND center_id = current_setting('app.center_id', true))
  OR (current_setting('app.role', true) = 'teacher' AND center_id = current_setting('app.center_id', true)
      AND (teacher_uid = current_setting('app.teacher_uid', true)
           OR assigned_teacher_id = current_setting('app.teacher_id', true)))
);

CREATE POLICY students_scope ON manfi.students
USING (
  (current_setting('app.role', true) IN ('admin','teacher') AND center_id = current_setting('app.center_id', true)
    AND (current_setting('app.role', true) = 'admin'
         OR teacher_uid = current_setting('app.teacher_uid', true)
         OR group_id IN (SELECT g.id FROM manfi.study_groups g
                         WHERE g.center_id = current_setting('app.center_id', true)
                           AND (g.teacher_uid = current_setting('app.teacher_uid', true)
                                OR g.assigned_teacher_id = current_setting('app.teacher_id', true))))
  OR (current_setting('app.role', true) = 'parent' AND id = current_setting('app.student_id', true))
  OR (current_setting('app.role', true) = 'login')
)
WITH CHECK (
  (current_setting('app.role', true) = 'admin' AND center_id = current_setting('app.center_id', true))
  OR (current_setting('app.role', true) = 'teacher' AND center_id = current_setting('app.center_id', true)
      AND (teacher_uid = current_setting('app.teacher_uid', true)
           OR group_id IN (SELECT g.id FROM manfi.study_groups g
                           WHERE g.center_id = current_setting('app.center_id', true)
                             AND (g.teacher_uid = current_setting('app.teacher_uid', true)
                                  OR g.assigned_teacher_id = current_setting('app.teacher_id', true)))))
);

CREATE POLICY attendance_scope ON manfi.attendance_records
USING (
  (current_setting('app.role', true) IN ('admin','teacher') AND center_id = current_setting('app.center_id', true)
    AND (current_setting('app.role', true) = 'admin' OR teacher_uid = current_setting('app.teacher_uid', true)
         OR student_id IN (SELECT s.id FROM manfi.students s WHERE s.center_id = current_setting('app.center_id', true)
                           AND s.teacher_uid = current_setting('app.teacher_uid', true))))
  OR (current_setting('app.role', true) = 'parent' AND student_id = current_setting('app.student_id', true))
)
WITH CHECK (
  (current_setting('app.role', true) = 'admin' AND center_id = current_setting('app.center_id', true))
  OR (current_setting('app.role', true) = 'teacher' AND center_id = current_setting('app.center_id', true)
      AND teacher_uid = current_setting('app.teacher_uid', true))
);

CREATE POLICY homework_scope ON manfi.homework_records
USING (
  (current_setting('app.role', true) IN ('admin','teacher') AND center_id = current_setting('app.center_id', true)
    AND (current_setting('app.role', true) = 'admin' OR teacher_uid = current_setting('app.teacher_uid', true)))
  OR (current_setting('app.role', true) = 'parent' AND student_id = current_setting('app.student_id', true))
)
WITH CHECK (
  (current_setting('app.role', true) = 'admin' AND center_id = current_setting('app.center_id', true))
  OR (current_setting('app.role', true) = 'teacher' AND center_id = current_setting('app.center_id', true)
      AND teacher_uid = current_setting('app.teacher_uid', true))
);

CREATE POLICY tests_scope ON manfi.assessment_tests
USING (
  (current_setting('app.role', true) IN ('admin','teacher') AND center_id = current_setting('app.center_id', true)
    AND (current_setting('app.role', true) = 'admin' OR teacher_uid = current_setting('app.teacher_uid', true)))
)
WITH CHECK (
  (current_setting('app.role', true) = 'admin' AND center_id = current_setting('app.center_id', true))
  OR (current_setting('app.role', true) = 'teacher' AND center_id = current_setting('app.center_id', true)
      AND teacher_uid = current_setting('app.teacher_uid', true))
);

CREATE POLICY attempts_scope ON manfi.test_attempts
USING (
  (current_setting('app.role', true) IN ('admin','teacher') AND center_id = current_setting('app.center_id', true)
    AND (current_setting('app.role', true) = 'admin' OR teacher_uid = current_setting('app.teacher_uid', true)))
  OR (current_setting('app.role', true) = 'parent' AND student_id = current_setting('app.student_id', true))
)
WITH CHECK (
  (current_setting('app.role', true) = 'admin' AND center_id = current_setting('app.center_id', true))
  OR (current_setting('app.role', true) = 'teacher' AND center_id = current_setting('app.center_id', true)
      AND teacher_uid = current_setting('app.teacher_uid', true))
);

CREATE POLICY payments_scope ON manfi.payment_records
USING (
  (current_setting('app.role', true) IN ('admin','teacher') AND center_id = current_setting('app.center_id', true)
    AND (current_setting('app.role', true) = 'admin' OR teacher_uid = current_setting('app.teacher_uid', true)))
  OR (current_setting('app.role', true) = 'parent' AND student_id = current_setting('app.student_id', true))
)
WITH CHECK (
  (current_setting('app.role', true) = 'admin' AND center_id = current_setting('app.center_id', true))
  OR (current_setting('app.role', true) = 'teacher' AND center_id = current_setting('app.center_id', true)
      AND teacher_uid = current_setting('app.teacher_uid', true))
);

CREATE POLICY notifications_scope ON manfi.notification_records
USING (
  (current_setting('app.role', true) IN ('admin','teacher') AND center_id = current_setting('app.center_id', true)
    AND (current_setting('app.role', true) = 'admin' OR teacher_uid = current_setting('app.teacher_uid', true)))
  OR (current_setting('app.role', true) = 'parent' AND student_id = current_setting('app.student_id', true))
)
WITH CHECK (
  (current_setting('app.role', true) = 'admin' AND center_id = current_setting('app.center_id', true))
  OR (current_setting('app.role', true) = 'teacher' AND center_id = current_setting('app.center_id', true)
      AND teacher_uid = current_setting('app.teacher_uid', true))
);

CREATE POLICY parent_portals_scope ON manfi.parent_portals
USING (
  (current_setting('app.role', true) = 'admin' AND center_id = current_setting('app.center_id', true))
  OR (current_setting('app.role', true) = 'parent' AND portal_key = current_setting('app.portal_key', true))
  OR current_setting('app.role', true) = 'login'
)
WITH CHECK (
  current_setting('app.role', true) = 'admin' AND center_id = current_setting('app.center_id', true)
);
