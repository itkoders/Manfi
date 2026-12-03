-- Manfi API row-level security migration.
-- Rebuilds the verified tenant policies; safe to re-run.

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

DROP POLICY IF EXISTS admin_portals_scope ON manfi.admin_portals;
CREATE POLICY admin_portals_scope ON manfi.admin_portals
USING ((((current_setting('app.role'::text, true) = 'admin'::text) AND (center_id = current_setting('app.center_id'::text, true))) OR (current_setting('app.role'::text, true) = ANY (ARRAY['login'::text, 'bootstrap'::text]))))
WITH CHECK ((((current_setting('app.role'::text, true) = 'admin'::text) AND (center_id = current_setting('app.center_id'::text, true))) OR ((current_setting('app.role'::text, true) = 'bootstrap'::text) AND (EXISTS ( SELECT 1
   FROM manfi.centers c
  WHERE ((c.id = admin_portals.center_id) AND (c.owner_uid = admin_portals.owner_uid)))))));

DROP POLICY IF EXISTS tests_scope ON manfi.assessment_tests;
CREATE POLICY tests_scope ON manfi.assessment_tests
USING ((((current_setting('app.role'::text, true) = 'admin'::text) AND (center_id = current_setting('app.center_id'::text, true))) OR ((current_setting('app.role'::text, true) = 'teacher'::text) AND (center_id = current_setting('app.center_id'::text, true)) AND (((current_setting('app.teacher_uid'::text, true) <> ''::text) AND (teacher_uid = current_setting('app.teacher_uid'::text, true))) OR ((current_setting('app.teacher_uid'::text, true) <> ''::text) AND (member_uids ? current_setting('app.teacher_uid'::text, true)))))))
WITH CHECK ((((current_setting('app.role'::text, true) = 'admin'::text) AND (center_id = current_setting('app.center_id'::text, true))) OR ((current_setting('app.role'::text, true) = 'teacher'::text) AND (center_id = current_setting('app.center_id'::text, true)) AND (((current_setting('app.teacher_uid'::text, true) <> ''::text) AND (teacher_uid = current_setting('app.teacher_uid'::text, true))) OR ((current_setting('app.teacher_uid'::text, true) <> ''::text) AND (member_uids ? current_setting('app.teacher_uid'::text, true)))))));

DROP POLICY IF EXISTS attendance_scope ON manfi.attendance_records;
CREATE POLICY attendance_scope ON manfi.attendance_records
USING ((((current_setting('app.role'::text, true) = 'admin'::text) AND (center_id = current_setting('app.center_id'::text, true))) OR ((current_setting('app.role'::text, true) = 'teacher'::text) AND (center_id = current_setting('app.center_id'::text, true)) AND (((current_setting('app.teacher_uid'::text, true) <> ''::text) AND (teacher_uid = current_setting('app.teacher_uid'::text, true))) OR ((current_setting('app.teacher_uid'::text, true) <> ''::text) AND (member_uids ? current_setting('app.teacher_uid'::text, true))) OR (group_id IN ( SELECT g.id
   FROM manfi.study_groups g
  WHERE ((g.center_id = current_setting('app.center_id'::text, true)) AND ((g.teacher_uid = current_setting('app.teacher_uid'::text, true)) OR (g.assigned_teacher_id = current_setting('app.teacher_id'::text, true)))))))) OR ((current_setting('app.role'::text, true) = 'parent'::text) AND (student_id = current_setting('app.student_id'::text, true)))))
WITH CHECK ((((current_setting('app.role'::text, true) = 'admin'::text) AND (center_id = current_setting('app.center_id'::text, true))) OR ((current_setting('app.role'::text, true) = 'teacher'::text) AND (center_id = current_setting('app.center_id'::text, true)) AND (((current_setting('app.teacher_uid'::text, true) <> ''::text) AND (teacher_uid = current_setting('app.teacher_uid'::text, true))) OR ((current_setting('app.teacher_uid'::text, true) <> ''::text) AND (member_uids ? current_setting('app.teacher_uid'::text, true))) OR (group_id IN ( SELECT g.id
   FROM manfi.study_groups g
  WHERE ((g.center_id = current_setting('app.center_id'::text, true)) AND ((g.teacher_uid = current_setting('app.teacher_uid'::text, true)) OR (g.assigned_teacher_id = current_setting('app.teacher_id'::text, true))))))))));

DROP POLICY IF EXISTS centers_scope ON manfi.centers;
CREATE POLICY centers_scope ON manfi.centers
USING ((((current_setting('app.role'::text, true) = ANY (ARRAY['admin'::text, 'teacher'::text, 'parent'::text])) AND (id = current_setting('app.center_id'::text, true))) OR (current_setting('app.role'::text, true) = 'bootstrap'::text)))
WITH CHECK (((current_setting('app.role'::text, true) = 'bootstrap'::text) OR ((current_setting('app.role'::text, true) = 'admin'::text) AND (id = current_setting('app.center_id'::text, true)))));

DROP POLICY IF EXISTS homework_scope ON manfi.homework_records;
CREATE POLICY homework_scope ON manfi.homework_records
USING ((((current_setting('app.role'::text, true) = 'admin'::text) AND (center_id = current_setting('app.center_id'::text, true))) OR ((current_setting('app.role'::text, true) = 'teacher'::text) AND (center_id = current_setting('app.center_id'::text, true)) AND (((current_setting('app.teacher_uid'::text, true) <> ''::text) AND (teacher_uid = current_setting('app.teacher_uid'::text, true))) OR ((current_setting('app.teacher_uid'::text, true) <> ''::text) AND (member_uids ? current_setting('app.teacher_uid'::text, true))))) OR ((current_setting('app.role'::text, true) = 'parent'::text) AND (student_id = current_setting('app.student_id'::text, true)))))
WITH CHECK ((((current_setting('app.role'::text, true) = 'admin'::text) AND (center_id = current_setting('app.center_id'::text, true))) OR ((current_setting('app.role'::text, true) = 'teacher'::text) AND (center_id = current_setting('app.center_id'::text, true)) AND (((current_setting('app.teacher_uid'::text, true) <> ''::text) AND (teacher_uid = current_setting('app.teacher_uid'::text, true))) OR ((current_setting('app.teacher_uid'::text, true) <> ''::text) AND (member_uids ? current_setting('app.teacher_uid'::text, true)))))));

DROP POLICY IF EXISTS notifications_scope ON manfi.notification_records;
CREATE POLICY notifications_scope ON manfi.notification_records
USING ((((current_setting('app.role'::text, true) = 'admin'::text) AND (center_id = current_setting('app.center_id'::text, true))) OR ((current_setting('app.role'::text, true) = 'teacher'::text) AND (center_id = current_setting('app.center_id'::text, true)) AND (((current_setting('app.teacher_uid'::text, true) <> ''::text) AND (teacher_uid = current_setting('app.teacher_uid'::text, true))) OR ((current_setting('app.teacher_uid'::text, true) <> ''::text) AND (member_uids ? current_setting('app.teacher_uid'::text, true))))) OR ((current_setting('app.role'::text, true) = 'parent'::text) AND (student_id = current_setting('app.student_id'::text, true)))))
WITH CHECK ((((current_setting('app.role'::text, true) = 'admin'::text) AND (center_id = current_setting('app.center_id'::text, true))) OR ((current_setting('app.role'::text, true) = 'teacher'::text) AND (center_id = current_setting('app.center_id'::text, true)) AND (((current_setting('app.teacher_uid'::text, true) <> ''::text) AND (teacher_uid = current_setting('app.teacher_uid'::text, true))) OR ((current_setting('app.teacher_uid'::text, true) <> ''::text) AND (member_uids ? current_setting('app.teacher_uid'::text, true)))))));

DROP POLICY IF EXISTS parent_portals_scope ON manfi.parent_portals;
CREATE POLICY parent_portals_scope ON manfi.parent_portals
USING ((((current_setting('app.role'::text, true) = 'admin'::text) AND (center_id = current_setting('app.center_id'::text, true))) OR ((current_setting('app.role'::text, true) = 'teacher'::text) AND (center_id = current_setting('app.center_id'::text, true)) AND (EXISTS ( SELECT 1
   FROM manfi.students s
  WHERE ((s.id = parent_portals.student_id) AND (s.center_id = current_setting('app.center_id'::text, true)) AND (((current_setting('app.teacher_uid'::text, true) <> ''::text) AND (s.teacher_uid = current_setting('app.teacher_uid'::text, true))) OR (s.group_id IN ( SELECT g.id
           FROM manfi.study_groups g
          WHERE ((g.center_id = current_setting('app.center_id'::text, true)) AND (((current_setting('app.teacher_uid'::text, true) <> ''::text) AND (g.teacher_uid = current_setting('app.teacher_uid'::text, true))) OR (g.assigned_teacher_id = current_setting('app.teacher_id'::text, true))))))))))) OR ((current_setting('app.role'::text, true) = 'parent'::text) AND (portal_key = current_setting('app.portal_key'::text, true))) OR (current_setting('app.role'::text, true) = 'login'::text)))
WITH CHECK ((((current_setting('app.role'::text, true) = 'admin'::text) AND (center_id = current_setting('app.center_id'::text, true))) OR ((current_setting('app.role'::text, true) = 'teacher'::text) AND (center_id = current_setting('app.center_id'::text, true)) AND (EXISTS ( SELECT 1
   FROM manfi.students s
  WHERE ((s.id = parent_portals.student_id) AND (s.center_id = current_setting('app.center_id'::text, true)) AND (((current_setting('app.teacher_uid'::text, true) <> ''::text) AND (s.teacher_uid = current_setting('app.teacher_uid'::text, true))) OR (s.group_id IN ( SELECT g.id
           FROM manfi.study_groups g
          WHERE ((g.center_id = current_setting('app.center_id'::text, true)) AND (((current_setting('app.teacher_uid'::text, true) <> ''::text) AND (g.teacher_uid = current_setting('app.teacher_uid'::text, true))) OR (g.assigned_teacher_id = current_setting('app.teacher_id'::text, true)))))))))))));

DROP POLICY IF EXISTS payments_scope ON manfi.payment_records;
CREATE POLICY payments_scope ON manfi.payment_records
USING ((((current_setting('app.role'::text, true) = 'admin'::text) AND (center_id = current_setting('app.center_id'::text, true))) OR ((current_setting('app.role'::text, true) = 'teacher'::text) AND (center_id = current_setting('app.center_id'::text, true)) AND (((current_setting('app.teacher_uid'::text, true) <> ''::text) AND (teacher_uid = current_setting('app.teacher_uid'::text, true))) OR ((current_setting('app.teacher_uid'::text, true) <> ''::text) AND (member_uids ? current_setting('app.teacher_uid'::text, true)))) AND (EXISTS ( SELECT 1
   FROM manfi.teachers t
  WHERE ((t.id = current_setting('app.teacher_id'::text, true)) AND t.can_manage_payments)))) OR ((current_setting('app.role'::text, true) = 'parent'::text) AND (student_id = current_setting('app.student_id'::text, true)))))
WITH CHECK ((((current_setting('app.role'::text, true) = 'admin'::text) AND (center_id = current_setting('app.center_id'::text, true))) OR ((current_setting('app.role'::text, true) = 'teacher'::text) AND (center_id = current_setting('app.center_id'::text, true)) AND (((current_setting('app.teacher_uid'::text, true) <> ''::text) AND (teacher_uid = current_setting('app.teacher_uid'::text, true))) OR ((current_setting('app.teacher_uid'::text, true) <> ''::text) AND (member_uids ? current_setting('app.teacher_uid'::text, true)))) AND (EXISTS ( SELECT 1
   FROM manfi.teachers t
  WHERE ((t.id = current_setting('app.teacher_id'::text, true)) AND t.can_manage_payments))))));

DROP POLICY IF EXISTS students_scope ON manfi.students;
CREATE POLICY students_scope ON manfi.students
USING ((((current_setting('app.role'::text, true) = 'admin'::text) AND (center_id = current_setting('app.center_id'::text, true))) OR ((current_setting('app.role'::text, true) = 'teacher'::text) AND (center_id = current_setting('app.center_id'::text, true)) AND (((current_setting('app.teacher_uid'::text, true) <> ''::text) AND (teacher_uid = current_setting('app.teacher_uid'::text, true))) OR ((current_setting('app.teacher_uid'::text, true) <> ''::text) AND (member_uids ? current_setting('app.teacher_uid'::text, true))) OR (group_id IN ( SELECT g.id
   FROM manfi.study_groups g
  WHERE ((g.center_id = current_setting('app.center_id'::text, true)) AND (((current_setting('app.teacher_uid'::text, true) <> ''::text) AND (g.teacher_uid = current_setting('app.teacher_uid'::text, true))) OR (g.assigned_teacher_id = current_setting('app.teacher_id'::text, true)))))))) OR ((current_setting('app.role'::text, true) = 'parent'::text) AND (id = current_setting('app.student_id'::text, true))) OR (current_setting('app.role'::text, true) = 'login'::text)))
WITH CHECK ((((current_setting('app.role'::text, true) = 'admin'::text) AND (center_id = current_setting('app.center_id'::text, true))) OR ((current_setting('app.role'::text, true) = 'teacher'::text) AND (center_id = current_setting('app.center_id'::text, true)) AND (((current_setting('app.teacher_uid'::text, true) <> ''::text) AND (teacher_uid = current_setting('app.teacher_uid'::text, true))) OR ((current_setting('app.teacher_uid'::text, true) <> ''::text) AND (member_uids ? current_setting('app.teacher_uid'::text, true))) OR (group_id IN ( SELECT g.id
   FROM manfi.study_groups g
  WHERE ((g.center_id = current_setting('app.center_id'::text, true)) AND (((current_setting('app.teacher_uid'::text, true) <> ''::text) AND (g.teacher_uid = current_setting('app.teacher_uid'::text, true))) OR (g.assigned_teacher_id = current_setting('app.teacher_id'::text, true))))))))));

DROP POLICY IF EXISTS study_groups_scope ON manfi.study_groups;
CREATE POLICY study_groups_scope ON manfi.study_groups
USING ((((current_setting('app.role'::text, true) = 'admin'::text) AND (center_id = current_setting('app.center_id'::text, true))) OR ((current_setting('app.role'::text, true) = 'teacher'::text) AND (center_id = current_setting('app.center_id'::text, true)) AND (((current_setting('app.teacher_uid'::text, true) <> ''::text) AND (teacher_uid = current_setting('app.teacher_uid'::text, true))) OR (assigned_teacher_id = current_setting('app.teacher_id'::text, true))))))
WITH CHECK ((((current_setting('app.role'::text, true) = 'admin'::text) AND (center_id = current_setting('app.center_id'::text, true))) OR ((current_setting('app.role'::text, true) = 'teacher'::text) AND (center_id = current_setting('app.center_id'::text, true)) AND (((current_setting('app.teacher_uid'::text, true) <> ''::text) AND (teacher_uid = current_setting('app.teacher_uid'::text, true))) OR (assigned_teacher_id = current_setting('app.teacher_id'::text, true))))));

DROP POLICY IF EXISTS teachers_scope ON manfi.teachers;
CREATE POLICY teachers_scope ON manfi.teachers
USING ((((current_setting('app.role'::text, true) = 'admin'::text) AND (center_id = current_setting('app.center_id'::text, true))) OR ((current_setting('app.role'::text, true) = 'teacher'::text) AND (center_id = current_setting('app.center_id'::text, true)) AND ((id = current_setting('app.teacher_id'::text, true)) OR ((current_setting('app.teacher_uid'::text, true) <> ''::text) AND (teacher_uid = current_setting('app.teacher_uid'::text, true))))) OR (current_setting('app.role'::text, true) = 'login'::text)))
WITH CHECK ((((current_setting('app.role'::text, true) = 'admin'::text) AND (center_id = current_setting('app.center_id'::text, true))) OR ((current_setting('app.role'::text, true) = 'teacher'::text) AND (center_id = current_setting('app.center_id'::text, true)) AND (id = current_setting('app.teacher_id'::text, true)))));

DROP POLICY IF EXISTS attempts_scope ON manfi.test_attempts;
CREATE POLICY attempts_scope ON manfi.test_attempts
USING ((((current_setting('app.role'::text, true) = 'admin'::text) AND (center_id = current_setting('app.center_id'::text, true))) OR ((current_setting('app.role'::text, true) = 'teacher'::text) AND (center_id = current_setting('app.center_id'::text, true)) AND (((current_setting('app.teacher_uid'::text, true) <> ''::text) AND (teacher_uid = current_setting('app.teacher_uid'::text, true))) OR ((current_setting('app.teacher_uid'::text, true) <> ''::text) AND (member_uids ? current_setting('app.teacher_uid'::text, true))))) OR ((current_setting('app.role'::text, true) = 'parent'::text) AND (student_id = current_setting('app.student_id'::text, true)))))
WITH CHECK ((((current_setting('app.role'::text, true) = 'admin'::text) AND (center_id = current_setting('app.center_id'::text, true))) OR ((current_setting('app.role'::text, true) = 'teacher'::text) AND (center_id = current_setting('app.center_id'::text, true)) AND (((current_setting('app.teacher_uid'::text, true) <> ''::text) AND (teacher_uid = current_setting('app.teacher_uid'::text, true))) OR ((current_setting('app.teacher_uid'::text, true) <> ''::text) AND (member_uids ? current_setting('app.teacher_uid'::text, true)))))));

