package com.example.domain.rasch

import com.example.domain.model.AssessmentTest
import com.example.domain.model.AttendanceRecord
import com.example.domain.model.AttendanceStatus
import com.example.domain.model.HomeworkRecord
import com.example.domain.model.HomeworkStatus
import com.example.domain.model.PaymentRecord
import com.example.domain.model.RaschAnalysisResult
import com.example.domain.model.RaschItemMetric
import com.example.domain.model.RaschPersonMetric
import com.example.domain.model.StudentAnalytics
import com.example.domain.model.StudentRecord
import com.example.domain.model.TestAttempt
import com.example.domain.model.TutoringCenter
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.sqrt

/**
 * 1PL IRT Rasch statistical engine using Joint Maximum Likelihood Estimation (JMLE)
 * with common-item (anchor) equating support and Infit/Outfit MNSQ diagnostics.
 */
object RaschEngine {

    private const val MIN_RELIABLE_PERSONS = 5
    private const val MIN_RELIABLE_ITEMS = 4
    private const val MAX_ITERATIONS = 45
    private const val CONVERGENCE_EPS = 1e-4

    private fun logistic(x: Double): Double {
        val clamped = x.coerceIn(-20.0, 20.0)
        return 1.0 / (1.0 + exp(-clamped))
    }

    /**
     * Builds an anchor difficulty dictionary from previously calibrated tests
     * using shared anchorId tags on questions.
     */
    fun buildAnchorDictionary(
        allTests: List<AssessmentTest>,
        allAttempts: List<TestAttempt>,
        excludeTestId: String
    ): Map<String, Double> {
        val anchorDiffs = mutableMapOf<String, MutableList<Double>>()
        for (otherTest in allTests) {
            if (otherTest.id == excludeTestId) continue
            val attempts = allAttempts.filter { it.testId == otherTest.id }
            if (attempts.size < 2 || otherTest.questions.isEmpty()) continue
            val hasAnchors = otherTest.questions.any { it.anchorId.isNotBlank() }
            if (!hasAnchors) continue

            val analysis = analyzeTest(
                test = otherTest,
                attempts = attempts,
                studentsById = emptyMap(),
                externalAnchorDifficulties = emptyMap()
            )
            for (item in analysis.items) {
                if (item.anchorId.isNotBlank()) {
                    anchorDiffs.getOrPut(item.anchorId) { mutableListOf() }.add(item.difficulty)
                }
            }
        }
        return anchorDiffs.mapValues { (_, values) -> values.average() }
    }

    fun analyzeTest(
        test: AssessmentTest,
        attempts: List<TestAttempt>,
        studentsById: Map<String, StudentRecord>,
        externalAnchorDifficulties: Map<String, Double> = emptyMap()
    ): RaschAnalysisResult {
        val questions = test.questions.sortedBy { it.index }
        val numItems = questions.size
        val warnings = mutableListOf<String>()

        if (numItems == 0 || attempts.isEmpty()) {
            warnings += "Rasch tahlili uchun kamida 1 ta test topshirig'i va savollar kerak."
            return RaschAnalysisResult(
                testId = test.id,
                testTitle = test.title,
                isReliable = false,
                isCalibratedOnCommonScale = false,
                warnings = warnings,
                persons = emptyList(),
                items = emptyList(),
                iterationsUsed = 0
            )
        }

        // Deduplicate by studentId (latest attempt per student for item calibration, keeping unique attemptKey)
        val latestAttempts = attempts
            .sortedByDescending { it.submittedAtEpoch }
            .distinctBy { it.studentId }

        val numPersons = latestAttempts.size
        if (numPersons < MIN_RELIABLE_PERSONS) {
            warnings += "Ma'lumotlar yetarli emas: kamida $MIN_RELIABLE_PERSONS ta o'quvchi topshirishi tavsiya etiladi (hozir: $numPersons ta). Natijalar dastlabki baho sifatida ko'rsatilmoqda."
        }
        if (numItems < MIN_RELIABLE_ITEMS) {
            warnings += "Savollar soni kam ($numItems ta). Ishonchli Rasch tahlili uchun kamida $MIN_RELIABLE_ITEMS ta savol kerak."
        }

        // Build binary response matrix X[n][i] in {0.0, 1.0}
        val matrix = Array(numPersons) { n ->
            val attempt = latestAttempts[n]
            DoubleArray(numItems) { i ->
                val q = questions[i]
                val ans = attempt.answers.getOrNull(i)?.trim()?.uppercase() ?: ""
                if (ans.isNotEmpty() && ans == q.correctOption.trim().uppercase()) 1.0 else 0.0
            }
        }

        // Identify anchored items present in external dictionary
        val fixedAnchorMask = BooleanArray(numItems) { i ->
            val aId = questions[i].anchorId.trim()
            aId.isNotEmpty() && externalAnchorDifficulties.containsKey(aId)
        }
        val isCalibratedOnCommonScale = fixedAnchorMask.any { it } || test.anchorCalibrated

        if (!isCalibratedOnCommonScale) {
            warnings += "Ushbu test umumiy kalibrlash shkalasiga (Anchor savollarga) ulanmagan. Boshqa testlarning Theta ko'rsatkichlari bilan to'g'ridan-to'g'ri solishtirmang."
        }

        // Initialize item difficulties b_i (logit of proportion incorrect with Jeffreys continuity)
        val b = DoubleArray(numItems) { i ->
            if (fixedAnchorMask[i]) {
                externalAnchorDifficulties[questions[i].anchorId.trim()] ?: 0.0
            } else {
                var sum = 0.0
                for (n in 0 until numPersons) sum += matrix[n][i]
                val p = ((sum + 0.5) / (numPersons + 1.0)).coerceIn(0.02, 0.98)
                ln((1.0 - p) / p)
            }
        }

        // Center unanchored difficulties initially if no fixed anchors
        if (!fixedAnchorMask.any { it }) {
            val meanB = b.average()
            for (i in 0 until numItems) b[i] -= meanB
        }

        // Initialize person abilities theta_n
        val theta = DoubleArray(numPersons) { n ->
            val sum = matrix[n].sum()
            val p = ((sum + 0.5) / (numItems + 1.0)).coerceIn(0.02, 0.98)
            ln(p / (1.0 - p))
        }

        var iterations = 0
        for (iter in 1..MAX_ITERATIONS) {
            iterations = iter
            var maxChange = 0.0

            // 1. Update unanchored item difficulties b_i
            for (i in 0 until numItems) {
                if (fixedAnchorMask[i]) continue
                var residSum = 0.0
                var infoSum = 0.0
                for (n in 0 until numPersons) {
                    val p = logistic(theta[n] - b[i])
                    residSum += (p - matrix[n][i])
                    infoSum += p * (1.0 - p)
                }
                if (infoSum > 1e-6) {
                    val delta = (residSum / infoSum).coerceIn(-0.75, 0.75)
                    val newB = (b[i] + delta).coerceIn(-4.5, 4.5)
                    maxChange = maxOf(maxChange, abs(newB - b[i]))
                    b[i] = newB
                }
            }

            // Re-center item difficulties around 0 only when not anchored to an external scale
            if (!fixedAnchorMask.any { it }) {
                val meanB = b.average()
                for (i in 0 until numItems) b[i] -= meanB
            }

            // 2. Update person abilities theta_n
            for (n in 0 until numPersons) {
                var residSum = 0.0
                var infoSum = 0.0
                for (i in 0 until numItems) {
                    val p = logistic(theta[n] - b[i])
                    residSum += (matrix[n][i] - p)
                    infoSum += p * (1.0 - p)
                }
                if (infoSum > 1e-6) {
                    val delta = (residSum / infoSum).coerceIn(-0.75, 0.75)
                    val newTheta = (theta[n] + delta).coerceIn(-4.5, 4.5)
                    maxChange = maxOf(maxChange, abs(newTheta - theta[n]))
                    theta[n] = newTheta
                }
            }

            if (maxChange < CONVERGENCE_EPS) break
        }

        // Compute Person Metrics (SE, Infit MNSQ, Outfit MNSQ)
        val personMetrics = (0 until numPersons).map { n ->
            val attempt = latestAttempts[n]
            val rawScore = matrix[n].sum().toInt()
            var infoSum = 0.0
            var sqResidSum = 0.0
            var stdSqResidSum = 0.0

            for (i in 0 until numItems) {
                val p = logistic(theta[n] - b[i])
                val w = (p * (1.0 - p)).coerceAtLeast(1e-5)
                val resid = matrix[n][i] - p
                infoSum += w
                sqResidSum += resid * resid
                stdSqResidSum += (resid * resid) / w
            }

            val se = if (infoSum > 1e-5) (1.0 / sqrt(infoSum)).coerceAtMost(3.5) else 3.5
            val infit = if (infoSum > 1e-5) sqResidSum / infoSum else 1.0
            val outfit = stdSqResidSum / numItems.toDouble()
            val studentName = studentsById[attempt.studentId]?.fullName ?: "O'quvchi (${attempt.studentId.take(6)})"

            RaschPersonMetric(
                studentId = attempt.studentId,
                studentName = studentName,
                rawScore = rawScore,
                totalItems = numItems,
                theta = theta[n],
                standardError = se,
                infitMnsq = infit,
                outfitMnsq = outfit,
                abilityLevelUz = classifyTheta(theta[n]),
                extremeScore = rawScore == 0 || rawScore == numItems
            )
        }.sortedByDescending { it.theta }

        // Compute Item Metrics (Difficulty, SE, Infit MNSQ, Outfit MNSQ, Fit Status)
        val itemMetrics = (0 until numItems).map { i ->
            val q = questions[i]
            var correctSum = 0.0
            var infoSum = 0.0
            var sqResidSum = 0.0
            var stdSqResidSum = 0.0

            for (n in 0 until numPersons) {
                correctSum += matrix[n][i]
                val p = logistic(theta[n] - b[i])
                val w = (p * (1.0 - p)).coerceAtLeast(1e-5)
                val resid = matrix[n][i] - p
                infoSum += w
                sqResidSum += resid * resid
                stdSqResidSum += (resid * resid) / w
            }

            val se = if (infoSum > 1e-5) (1.0 / sqrt(infoSum)).coerceAtMost(3.5) else 3.5
            val infit = if (infoSum > 1e-5) sqResidSum / infoSum else 1.0
            val outfit = stdSqResidSum / numPersons.toDouble()
            val fitStatus = when {
                infit in 0.5..1.5 && outfit in 0.5..1.5 -> "Mos (Optimal)"
                infit < 0.5 || outfit < 0.5 -> "Haddan tashqari bashoratli"
                else -> "Mos emas (Qayta ko'ring)"
            }

            RaschItemMetric(
                questionIndex = q.index.toInt(),
                questionText = q.text,
                anchorId = q.anchorId,
                correctRatio = correctSum / numPersons.toDouble(),
                difficulty = b[i],
                standardError = se,
                infitMnsq = infit,
                outfitMnsq = outfit,
                fitStatusUz = fitStatus,
                isAnchored = fixedAnchorMask[i]
            )
        }.sortedByDescending { it.difficulty }

        val isReliable = numPersons >= MIN_RELIABLE_PERSONS && numItems >= MIN_RELIABLE_ITEMS

        return RaschAnalysisResult(
            testId = test.id,
            testTitle = test.title,
            isReliable = isReliable,
            isCalibratedOnCommonScale = isCalibratedOnCommonScale,
            warnings = warnings,
            persons = personMetrics,
            items = itemMetrics,
            iterationsUsed = iterations
        )
    }

    fun estimateSingleAttemptTheta(
        correctCount: Int,
        totalItems: Int
    ): Pair<Double, Double> {
        if (totalItems <= 0) return 0.0 to 1.8
        val p = ((correctCount + 0.5) / (totalItems + 1.0)).coerceIn(0.02, 0.98)
        val theta = ln(p / (1.0 - p)).coerceIn(-4.0, 4.0)
        val se = (1.0 / sqrt((totalItems * p * (1.0 - p)).coerceAtLeast(0.2))).coerceAtMost(3.0)
        return theta to se
    }

    fun classifyTheta(theta: Double?): String {
        if (theta == null) return "Baholanmagan"
        return when {
            theta >= 2.0 -> "Oliy daraja (A+)"
            theta >= 1.0 -> "Yuqori daraja (A)"
            theta >= 0.0 -> "O'rta-yuqori (B)"
            theta >= -1.0 -> "O'rta-quyi (C)"
            else -> "Boshlang'ich / Ko'mak zarur (D)"
        }
    }

    fun computeStudentAnalytics(
        student: StudentRecord,
        center: TutoringCenter,
        attempts: List<TestAttempt>,
        attendance: List<AttendanceRecord>,
        homework: List<HomeworkRecord>,
        payments: List<PaymentRecord>,
        raschByStudent: Map<String, RaschPersonMetric>,
        currentMonthKey: String
    ): StudentAnalytics {
        val stuAttempts = attempts.filter { it.studentId == student.id }
        val avgTest = if (stuAttempts.isNotEmpty()) stuAttempts.map { it.percentage }.average() else 0.0

        val stuAtt = attendance.filter { it.studentId == student.id }
        val present = stuAtt.count { it.statusEnum() == AttendanceStatus.KELDI }
        val late = stuAtt.count { it.statusEnum() == AttendanceStatus.KECHIKDI }
        val absent = stuAtt.count { it.statusEnum() == AttendanceStatus.KELMADI }
        val excused = stuAtt.count { it.statusEnum() == AttendanceStatus.SABABLI }
        val attPercent = if (stuAtt.isNotEmpty()) {
            val weighted = present * 1.0 + late * 0.75 + excused * 0.85
            (weighted / stuAtt.size.toDouble()) * 100.0
        } else 100.0

        val stuHw = homework.filter { it.studentId == student.id }
        val hwCompletion = if (stuHw.isNotEmpty()) {
            val pts = stuHw.sumOf {
                when (it.statusEnum()) {
                    HomeworkStatus.BAJARILDI -> 1.0
                    HomeworkStatus.QISMAN -> 0.5
                    HomeworkStatus.BAJARILMADI -> 0.0
                }
            }
            (pts / stuHw.size.toDouble()) * 100.0
        } else 0.0
        val avgReadiness = if (stuHw.isNotEmpty()) stuHw.map { it.readinessScore.toDouble() }.average() else 0.0

        val wTest = center.testWeight / 100.0
        val wAtt = center.attendanceWeight / 100.0
        val wHw = center.homeworkWeight / 100.0
        val hwScoreForRating = if (stuHw.isNotEmpty()) (hwCompletion * 0.5 + avgReadiness * 0.5) else 0.0
        val overallRating = (avgTest * wTest) + (attPercent * wAtt) + (hwScoreForRating * wHw)

        val raschMetric = raschByStudent[student.id]
        val latestAttemptTheta = stuAttempts.maxByOrNull { it.submittedAtEpoch }?.raschTheta
        val effectiveTheta = raschMetric?.theta ?: latestAttemptTheta
        val effectiveSe = raschMetric?.standardError ?: stuAttempts.maxByOrNull { it.submittedAtEpoch }?.raschSe

        // Academic knowledge keeps Rasch Theta separate from raw percentages
        val academicScore = avgTest

        val monthPayments = payments.filter { it.studentId == student.id && it.monthKey == currentMonthKey }
        val netFee = student.netMonthlyFee()
        val paid = monthPayments.sumOf { it.paidAmount }
        val debt = (netFee - paid).coerceAtLeast(0.0)

        val missedSummary = stuAttempts.mapNotNull { attempt ->
            if (attempt.wrongQuestions.isEmpty()) null
            else attempt.testTitle to attempt.wrongQuestions.size
        }

        return StudentAnalytics(
            student = student,
            averageTestPercent = avgTest,
            academicKnowledgeScore = academicScore,
            attendancePercent = attPercent,
            presentCount = present,
            absentCount = absent,
            lateCount = late,
            excusedCount = excused,
            homeworkCompletionPercent = hwCompletion,
            averageReadinessScore = avgReadiness,
            raschTheta = effectiveTheta,
            raschSe = effectiveSe,
            raschLevelUz = classifyTheta(effectiveTheta),
            overallRatingScore = overallRating,
            currentMonthPaid = paid,
            currentMonthDue = netFee,
            currentMonthDebt = debt,
            missedQuestionsSummary = missedSummary
        )
    }
}
