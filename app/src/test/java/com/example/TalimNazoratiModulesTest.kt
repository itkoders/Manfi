package com.example

import com.example.data.documents.DocumentImportExportEngine
import com.example.data.remote.NeonSqlClient
import com.example.domain.model.AssessmentTest
import com.example.domain.model.AttendanceRecord
import com.example.domain.model.AttendanceStatus
import com.example.domain.model.HomeworkRecord
import com.example.domain.model.HomeworkStatus
import com.example.domain.model.NotificationRecord
import com.example.domain.model.NotificationType
import com.example.domain.model.PaymentRecord
import com.example.domain.model.PaymentType
import com.example.domain.model.ReportKind
import com.example.domain.model.StudentRecord
import com.example.domain.model.StudyGroup
import com.example.domain.model.TeacherRecord
import com.example.domain.model.TestAttempt
import com.example.domain.model.TestQuestion
import com.example.domain.model.TutoringCenter
import com.example.domain.omr.OmrProcessor
import com.example.domain.portal.PortalCredentialsGenerator
import com.example.domain.rasch.RaschEngine
import com.example.domain.update.AppUpdateChecker
import com.example.notifications.AppNotificationHelper
import com.example.notifications.NotificationSettings
import com.example.ui.viewmodel.MainViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TalimNazoratiModulesTest {

    @Test
    fun `rasch jmle computes monotonic abilities and item difficulties with fit stats`() {
        val questions = (1..5).map { idx ->
            TestQuestion(
                index = idx.toLong(),
                text = "Savol $idx",
                optionA = "1",
                optionB = "2",
                optionC = "3",
                optionD = "4",
                correctOption = "A",
                anchorId = if (idx == 1) "ANC_01" else ""
            )
        }
        val test = AssessmentTest(
            id = "t1",
            title = "Matematika 1",
            subject = "Matematika",
            questionCount = 5,
            questions = questions,
            anchorCalibrated = false
        )

        val responsePatterns = listOf(
            "s1" to listOf("A", "A", "A", "A", "B"), // 4/5
            "s2" to listOf("A", "A", "A", "B", "B"), // 3/5
            "s3" to listOf("A", "A", "B", "B", "B"), // 2/5
            "s4" to listOf("A", "B", "B", "B", "B"), // 1/5
            "s5" to listOf("A", "A", "A", "A", "A"), // 5/5
            "s6" to listOf("A", "A", "B", "A", "B")  // 3/5
        )
        val attempts = responsePatterns.mapIndexed { idx, (sid, ans) ->
            TestAttempt(
                id = "att_$idx",
                attemptKey = "att_$idx",
                testId = "t1",
                studentId = sid,
                answers = ans,
                submittedAtEpoch = 1000L + idx
            )
        }
        val students = responsePatterns.associate { (sid, _) ->
            sid to StudentRecord(id = sid, fullName = "O'quvchi $sid")
        }

        val result = RaschEngine.analyzeTest(test, attempts, students)
        assertTrue(result.isReliable)
        assertFalse(result.isCalibratedOnCommonScale)
        assertTrue(result.warnings.any { it.contains("Anchor", ignoreCase = true) })
        assertTrue(result.iterationsUsed in 1..45)

        val s5Theta = result.persons.first { it.studentId == "s5" }.theta
        val s1Theta = result.persons.first { it.studentId == "s1" }.theta
        val s4Theta = result.persons.first { it.studentId == "s4" }.theta
        assertTrue(s5Theta > s1Theta)
        assertTrue(s1Theta > s4Theta)

        val item1 = result.items.first { it.questionIndex == 1 } // easiest
        val item5 = result.items.first { it.questionIndex == 5 } // hardest
        assertTrue(item5.difficulty > item1.difficulty)
        assertTrue(item1.standardError > 0.0)
        assertTrue(item1.infitMnsq.isFinite() && item1.infitMnsq >= 0.0)
        assertTrue(item1.outfitMnsq.isFinite() && item1.outfitMnsq >= 0.0)

        // Anchor calibration locks anchored item difficulty onto common scale
        val anchoredResult = RaschEngine.analyzeTest(
            test = test,
            attempts = attempts,
            studentsById = students,
            externalAnchorDifficulties = mapOf("ANC_01" to -0.85)
        )
        assertTrue(anchoredResult.isCalibratedOnCommonScale)
        val anchoredItem1 = anchoredResult.items.first { it.questionIndex == 1 }
        assertTrue(anchoredItem1.isAnchored)
        assertEquals(-0.85, anchoredItem1.difficulty, 1e-6)
    }

    @Test
    fun `rasch warns when insufficient persons`() {
        val test = AssessmentTest(
            id = "t_small",
            title = "Kichik test",
            questionCount = 2,
            questions = listOf(
                TestQuestion(1, "Q1", "A", "B", "C", "D", "A"),
                TestQuestion(2, "Q2", "A", "B", "C", "D", "B")
            )
        )
        val attempts = listOf(
            TestAttempt(id = "a1", attemptKey = "a1", testId = "t_small", studentId = "s1", answers = listOf("A", "B"))
        )
        val res = RaschEngine.analyzeTest(test, attempts, emptyMap())
        assertFalse(res.isReliable)
        assertTrue(res.warnings.any { it.contains("Ma'lumotlar yetarli emas") })
    }

    @Test
    fun `omr processor detects marked bubbles and flags blank or double marks`() {
        val w = 640
        val h = 905
        val gray = FloatArray(w * h) { 255f }

        fun fillRect(x0: Float, y0: Float, x1: Float, y1: Float, valLuma: Float = 10f) {
            for (y in y0.toInt().coerceIn(0, h - 1)..y1.toInt().coerceIn(0, h - 1)) {
                for (x in x0.toInt().coerceIn(0, w - 1)..x1.toInt().coerceIn(0, w - 1)) {
                    gray[y * w + x] = valLuma
                }
            }
        }

        fun fillCircle(cx: Float, cy: Float, r: Float, valLuma: Float = 15f) {
            val rSq = r * r
            for (y in (cy - r).toInt().coerceIn(0, h - 1)..(cy + r).toInt().coerceIn(0, h - 1)) {
                val dy = y - cy
                for (x in (cx - r).toInt().coerceIn(0, w - 1)..(cx + r).toInt().coerceIn(0, w - 1)) {
                    val dx = x - cx
                    if (dx * dx + dy * dy <= rSq) gray[y * w + x] = valLuma
                }
            }
        }

        // Draw 4 corner fiducials (centered around 30px from edges so sheet bounds align cleanly)
        val margin = 24f
        val marker = 22f
        fillRect(margin, margin, margin + marker, margin + marker)
        fillRect(w - margin - marker, margin, w - margin, margin + marker)
        fillRect(margin, h - margin - marker, margin + marker, h - margin)
        fillRect(w - margin - marker, h - margin - marker, w - margin, h - margin)

        // Approximate bounds centroid: left = 35, right = 605 -> sheetW = 570
        val left = margin + marker / 2f
        val right = w - margin - marker / 2f
        val top = margin + marker / 2f
        val bottom = h - margin - marker / 2f
        val sheetW = right - left
        val sheetH = bottom - top

        val gridTop = top + sheetH * 0.22f
        val gridHeight = sheetH * 0.70f
        val rowStep = gridHeight / 4f
        val colStartX = left + sheetW * 0.24f
        val colSpanX = sheetW * 0.56f

        fun shadeBubble(qIdx: Int, optIdx: Int) {
            val cy = gridTop + (qIdx + 0.5f) * rowStep
            val cx = colStartX + (optIdx + 0.5f) * (colSpanX / 4f)
            fillCircle(cx, cy, 16f)
        }

        // Q1 -> B (index 1)
        shadeBubble(0, 1)
        // Q2 -> C (index 2)
        shadeBubble(1, 2)
        // Q3 -> blank (uncertain)
        // Q4 -> A and D double-marked (uncertain)
        shadeBubble(3, 0)
        shadeBubble(3, 3)

        val scan = OmrProcessor.processLuminance(gray, w, h, 4)
        assertEquals(4, scan.detections.size)
        assertEquals("B", scan.detections[0].detectedOption)
        assertFalse(scan.detections[0].uncertain)

        assertEquals("C", scan.detections[1].detectedOption)
        assertFalse(scan.detections[1].uncertain)

        assertEquals(null, scan.detections[2].detectedOption)
        assertTrue(scan.detections[2].uncertain)

        assertTrue(scan.detections[3].uncertain)
        assertEquals(2, scan.uncertainCount)
    }

    @Test
    fun `analytics computes discount debt and weighted rating accurately`() {
        val center = TutoringCenter(id = "c1", testWeight = 50, attendanceWeight = 25, homeworkWeight = 25)
        val student = StudentRecord(
            id = "st1",
            fullName = "Ali Valiyev",
            monthlyFee = 500_000.0,
            discountPercent = 10.0 // net due = 450,000
        )
        val attempts = listOf(
            TestAttempt(id = "a1", testId = "t1", studentId = "st1", percentage = 80.0, raschTheta = 1.1, raschSe = 0.4, submittedAtEpoch = 100L)
        )
        val attendance = listOf(
            AttendanceRecord(id = "att1", studentId = "st1", status = AttendanceStatus.KELDI.name),
            AttendanceRecord(id = "att2", studentId = "st1", status = AttendanceStatus.KELDI.name)
        ) // 100%
        val homework = listOf(
            HomeworkRecord(id = "h1", studentId = "st1", completionStatus = HomeworkStatus.BAJARILDI.name, readinessScore = 80L)
        ) // completion=100, readiness=80 -> avg=90
        val payments = listOf(
            PaymentRecord(id = "p1", studentId = "st1", monthKey = "2026-11", paidAmount = 300_000.0, paymentType = PaymentType.QISMAN.name)
        )

        val analytics = RaschEngine.computeStudentAnalytics(
            student = student,
            center = center,
            attempts = attempts,
            attendance = attendance,
            homework = homework,
            payments = payments,
            raschByStudent = emptyMap(),
            currentMonthKey = "2026-11"
        )

        assertEquals(450_000.0, analytics.currentMonthDue, 0.1)
        assertEquals(300_000.0, analytics.currentMonthPaid, 0.1)
        assertEquals(150_000.0, analytics.currentMonthDebt, 0.1)
        // Overall rating = 80*0.50 + 100*0.25 + 90*0.25 = 40 + 25 + 22.5 = 87.5
        assertEquals(87.5, analytics.overallRatingScore, 0.1)

        // All 9 report kinds build cleanly
        ReportKind.entries.forEach { kind ->
            val report = DocumentImportExportEngine.buildReportData(
                kind = kind,
                analyticsList = listOf(analytics),
                students = listOf(student),
                attendance = attendance,
                homework = homework,
                attempts = attempts,
                payments = payments,
                rasch = null,
                monthKey = "2026-11"
            )
            assertTrue(report.headers.isNotEmpty())
            assertEquals(kind.titleUz, report.title)
        }
    }

    @Test
    fun `portal credentials generator normalizes uzbek names and hashes deterministic sha256 key`() {
        val creds1 = PortalCredentialsGenerator.generateForStudent("O'ktam G'ulomov", saltSeed = 482)
        assertEquals("oktam.gulomov.482", creds1.login)
        assertTrue(creds1.code.matches(Regex("^OG-\\d{4}$")))
        assertTrue(creds1.portalKey.matches(Regex("^[a-f0-9]{64}$")))

        // Normalization should match case-insensitively and ignore extra whitespace
        val keySame = PortalCredentialsGenerator.computePortalKey("  OKTAM.GULOMOV.482 ", " og-1234 ".replace("1234", creds1.code.substringAfter("-")))
        assertEquals(creds1.portalKey, keySame)

        // Different codes produce completely distinct SHA-256 keys
        val keyOther = PortalCredentialsGenerator.computePortalKey(creds1.login, "OG-0000")
        assertNotEquals(creds1.portalKey, keyOther)

        // Single-word name fallback works safely
        val singleCreds = PortalCredentialsGenerator.generateForStudent("Aziza", saltSeed = 315)
        assertEquals("aziza.315", singleCreds.login)
        assertTrue(singleCreds.code.matches(Regex("^AZ-\\d{4}$")))
    }

    @Test
    fun `notification helper routes channels and filters unread items by category and watermark`() {
        assertEquals(
            AppNotificationHelper.CHANNEL_PAYMENTS,
            AppNotificationHelper.channelIdForType(NotificationType.TOLOV_MUDDAT)
        )
        assertEquals(
            AppNotificationHelper.CHANNEL_PAYMENTS,
            AppNotificationHelper.channelIdForType(NotificationType.QARZDORLIK)
        )
        assertEquals(
            AppNotificationHelper.CHANNEL_HOMEWORK_ATTENDANCE,
            AppNotificationHelper.channelIdForType(NotificationType.VAZIFA)
        )
        assertEquals(
            AppNotificationHelper.CHANNEL_HOMEWORK_ATTENDANCE,
            AppNotificationHelper.channelIdForType(NotificationType.DAVOMAT)
        )
        assertEquals(
            AppNotificationHelper.CHANNEL_TESTS_RASCH,
            AppNotificationHelper.channelIdForType(NotificationType.TEST)
        )

        val records = listOf(
            NotificationRecord(
                id = "n1",
                type = NotificationType.TOLOV_MUDDAT.name,
                title = "To'lov",
                message = "Qarz eslatmasi",
                read = false,
                createdAtEpoch = 100L
            ),
            NotificationRecord(
                id = "n2",
                type = NotificationType.VAZIFA.name,
                title = "Vazifa",
                message = "Bajarilmadi",
                read = false,
                createdAtEpoch = 200L
            ),
            NotificationRecord(
                id = "n3",
                type = NotificationType.DAVOMAT.name,
                title = "Davomat",
                message = "Kelmadi",
                read = true,
                createdAtEpoch = 250L
            ),
            NotificationRecord(
                id = "n4",
                type = NotificationType.TEST.name,
                title = "Test",
                message = "Natija tayyor",
                read = false,
                createdAtEpoch = 300L
            )
        )

        val settings = NotificationSettings(
            enabled = true,
            paymentsEnabled = true,
            homeworkEnabled = false,
            attendanceEnabled = true,
            testsEnabled = true
        )

        val filtered = AppNotificationHelper.filterNewUnreadNotifications(
            notifications = records,
            lastSeenEpoch = 50L,
            alreadyDispatchedIds = setOf("n4"),
            settings = settings
        )

        // Only n1 matches: n2 disabled by homeworkEnabled=false, n3 is already read, n4 already dispatched
        assertEquals(listOf("n1"), filtered.map { it.id })

        // Master switch off suppresses all system notifications
        val disabledFiltered = AppNotificationHelper.filterNewUnreadNotifications(
            notifications = records,
            lastSeenEpoch = 0L,
            alreadyDispatchedIds = emptySet(),
            settings = settings.copy(enabled = false)
        )
        assertTrue(disabledFiltered.isEmpty())
    }

    @Test
    fun `teacher credentials generator formats ustoz login and deterministic invite key`() {
        val creds = PortalCredentialsGenerator.generateForTeacher("Karimjon Qodirov", saltSeed = 715)
        assertEquals("ustoz.karimjon.qodirov.715", creds.login)
        assertTrue(creds.code.matches(Regex("^KQ-\\d{4}$")))
        assertTrue(creds.portalKey.matches(Regex("^[a-f0-9]{64}$")))

        val recomputed = PortalCredentialsGenerator.computePortalKey(
            " USTOZ.KARIMJON.QODIROV.715 ",
            creds.code.lowercase()
        )
        assertEquals(creds.portalKey, recomputed)
        assertNotEquals(creds.portalKey, PortalCredentialsGenerator.computePortalKey(creds.login, "KQ-0000"))

        val singleName = PortalCredentialsGenerator.generateForTeacher("Malika", saltSeed = 204)
        assertEquals("ustoz.malika.204", singleName.login)
        assertTrue(singleName.code.matches(Regex("^MA-\\d{4}$")))
    }

    @Test
    fun `computeTeacherKpis aggregates assigned groups revenue debt and salary payout`() {
        val t1 = TeacherRecord(
            id = "t1",
            fullName = "Karimjon Ustoz",
            subject = "Matematika",
            teacherUid = "uid_t1",
            assignedGroupIds = listOf("g1"),
            salaryPercent = 40.0
        )
        val t2 = TeacherRecord(
            id = "t2",
            fullName = "Dilnoza Ustoz",
            subject = "Ingliz tili",
            teacherUid = "",
            assignedGroupIds = listOf("g2"),
            salaryPercent = 35.0
        )
        val g1 = StudyGroup(id = "g1", name = "Mat-A", subject = "Matematika", assignedTeacherId = "t1", teacherUid = "uid_t1")
        val g2 = StudyGroup(id = "g2", name = "Eng-B", subject = "Ingliz tili", assignedTeacherId = "t2")

        val s1 = StudentRecord(id = "s1", fullName = "S1", groupId = "g1", monthlyFee = 600_000.0, discountPercent = 0.0)
        val s2 = StudentRecord(id = "s2", fullName = "S2", groupId = "g1", monthlyFee = 500_000.0, discountPercent = 20.0) // net 400k
        val s3 = StudentRecord(id = "s3", fullName = "S3", groupId = "g2", monthlyFee = 450_000.0)

        val attempts = listOf(
            TestAttempt(id = "a1", testId = "tst1", studentId = "s1", percentage = 90.0),
            TestAttempt(id = "a2", testId = "tst1", studentId = "s2", percentage = 70.0)
        )
        val attendance = listOf(
            AttendanceRecord(id = "at1", studentId = "s1", status = AttendanceStatus.KELDI.name),
            AttendanceRecord(id = "at2", studentId = "s2", status = AttendanceStatus.KELMADI.name),
            AttendanceRecord(id = "at3", studentId = "s3", status = AttendanceStatus.KECHIKDI.name)
        )
        val payments = listOf(
            PaymentRecord(id = "p1", studentId = "s1", monthKey = "2026-12", paidAmount = 600_000.0),
            PaymentRecord(id = "p2", studentId = "s2", monthKey = "2026-12", paidAmount = 250_000.0),
            PaymentRecord(id = "p3", studentId = "s3", monthKey = "2026-12", paidAmount = 450_000.0),
            PaymentRecord(id = "p_old", studentId = "s1", monthKey = "2026-11", paidAmount = 999_000.0)
        )

        val kpis = MainViewModel.computeTeacherKpis(
            teachers = listOf(t1, t2),
            groups = listOf(g1, g2),
            students = listOf(s1, s2, s3),
            attempts = attempts,
            attendance = attendance,
            payments = payments,
            currentMonthKey = "2026-12"
        )

        assertEquals(2, kpis.size)
        val kpi1 = kpis.first { it.teacher.id == "t1" }
        assertTrue(kpi1.isClaimed)
        assertEquals(1, kpi1.groupCount)
        assertEquals(2, kpi1.studentCount)
        assertEquals(80.0, kpi1.averageTestPercent, 0.1)
        assertEquals(50.0, kpi1.attendancePercent, 0.1)
        assertEquals(850_000.0, kpi1.collectedRevenue, 0.1)
        assertEquals(150_000.0, kpi1.debtAmount, 0.1) // 400k - 250k
        assertEquals(340_000.0, kpi1.calculatedSalary, 0.1) // 850k * 40%

        val kpi2 = kpis.first { it.teacher.id == "t2" }
        assertFalse(kpi2.isClaimed)
        assertEquals(1, kpi2.groupCount)
        assertEquals(1, kpi2.studentCount)
        assertEquals(100.0, kpi2.attendancePercent, 0.1)
        assertEquals(450_000.0, kpi2.collectedRevenue, 0.1)
        assertEquals(0.0, kpi2.debtAmount, 0.1)
        assertEquals(157_500.0, kpi2.calculatedSalary, 0.1) // 450k * 35%
    }

    @Test
    fun `admin passcode validator and sha256 key derivation normalize cleanly`() {
        assertFalse(PortalCredentialsGenerator.isValidAdminCode(""))
        assertFalse(PortalCredentialsGenerator.isValidAdminCode("   "))
        assertFalse(PortalCredentialsGenerator.isValidAdminCode("abc"))
        assertTrue(PortalCredentialsGenerator.isValidAdminCode("  quvonchbek2011  "))

        val key1 = PortalCredentialsGenerator.computeAdminKey("quvonchbek2011")
        val key2 = PortalCredentialsGenerator.computeAdminKey("  quvonchbek2011 ")
        val keyDifferent = PortalCredentialsGenerator.computeAdminKey("quvonchbek2012")
        val keyCaseSensitive = PortalCredentialsGenerator.computeAdminKey("Quvonchbek2011")

        assertTrue(key1.matches(Regex("^[a-f0-9]{64}$")))
        assertEquals(key1, key2)
        assertNotEquals(key1, keyDifferent)
        assertNotEquals(key1, keyCaseSensitive)
    }

    @Test
    fun `app update checker validates https urls normalizes github repos and detects newer versions`() {
        assertTrue(AppUpdateChecker.isSafeHttpsUrl("https://github.com/user/app/releases/latest"))
        assertFalse(AppUpdateChecker.isSafeHttpsUrl("http://github.com/user/app"))
        assertFalse(AppUpdateChecker.isSafeHttpsUrl("javascript:alert(1)"))
        assertFalse(AppUpdateChecker.isSafeHttpsUrl("   "))

        assertEquals("quvonchbek/talim-nazorati", AppUpdateChecker.normalizeGithubRepo("https://github.com/quvonchbek/talim-nazorati/"))
        assertEquals("quvonchbek/talim-nazorati", AppUpdateChecker.normalizeGithubRepo("quvonchbek/talim-nazorati.git"))
        assertEquals("", AppUpdateChecker.normalizeGithubRepo("not valid repo"))

        assertTrue(AppUpdateChecker.compareSemanticVersions("v1.1", "1.0") > 0)
        assertTrue(AppUpdateChecker.compareSemanticVersions("v2.0.0", "1.9.9") > 0)
        assertEquals(0, AppUpdateChecker.compareSemanticVersions("v1.0.0", "1.0"))
        assertTrue(AppUpdateChecker.compareSemanticVersions("1.0", "1.2") < 0)

        val centerWithUpdate = TutoringCenter(
            id = "c1",
            latestAppVersionCode = 2L,
            latestAppVersionName = "1.1",
            updateDownloadUrl = "https://github.com/quvonchbek/talim-nazorati/releases/latest",
            updateNotes = "Yangi dizayn va tezkor OMR"
        )
        val info = AppUpdateChecker.resolveCenterUpdate(centerWithUpdate, currentCode = 1, currentName = "1.0")
        assertTrue(info != null && info.hasUpdate)
        assertEquals("1.1", info?.latestVersionName)

        val noUpdate = AppUpdateChecker.resolveCenterUpdate(
            centerWithUpdate.copy(latestAppVersionCode = 1L, latestAppVersionName = "1.0"),
            currentCode = 1,
            currentName = "1.0"
        )
        assertEquals(null, noUpdate)
    }

    @Test
    fun `neon sql client normalizes psql quotes extracts host and detects configuration`() {
        assertFalse(NeonSqlClient { "" }.isConfigured())
        assertFalse(NeonSqlClient { "NEON_DATABASE_URL_DEFAULT_VALUE" }.isConfigured())
        assertFalse(NeonSqlClient { "https://example.com" }.isConfigured())

        val directUrl = "postgresql://neondb_owner:secretPass123@ep-frost-1234.us-east-2.aws.neon.tech/neondb?sslmode=require"
        val poolerPsql = "psql 'postgres://user:p@ss@ep-frost-1234-pooler.eu-central-1.aws.neon.tech/neondb?sslmode=require'"

        assertTrue(NeonSqlClient { directUrl }.isConfigured())
        assertTrue(NeonSqlClient { poolerPsql }.isConfigured())

        assertEquals(
            "ep-frost-1234.us-east-2.aws.neon.tech",
            NeonSqlClient.extractHost(directUrl)
        )
        assertEquals(
            "ep-frost-1234-pooler.eu-central-1.aws.neon.tech",
            NeonSqlClient.extractHost(poolerPsql)
        )
        assertEquals(
            "postgres://user:p@ss@ep-frost-1234-pooler.eu-central-1.aws.neon.tech/neondb?sslmode=require",
            NeonSqlClient.normalizeConnectionString(poolerPsql)
        )
    }
}
