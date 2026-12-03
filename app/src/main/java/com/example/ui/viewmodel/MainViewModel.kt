package com.example.ui.viewmodel

import android.content.Context
import android.graphics.Bitmap
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.BuildConfig
import com.example.data.documents.DocumentImportExportEngine
import com.example.data.local.ActiveAuthSession
import com.example.data.local.AppThemeMode
import com.example.data.local.LocalBackupEntity
import com.example.data.local.PreferencesStore
import com.example.data.local.SyncConflictEntity
import com.example.data.local.TelegramConfig
import com.example.data.remote.CenterRepository
import com.example.data.remote.TelegramService
import com.example.domain.model.AssessmentTest
import com.example.domain.model.AttendanceRecord
import com.example.domain.model.AttendanceStatus
import com.example.domain.model.DashboardSummary
import com.example.domain.model.HomeworkRecord
import com.example.domain.model.HomeworkStatus
import com.example.domain.model.NotificationRecord
import com.example.domain.model.NotificationType
import com.example.domain.model.OmrScanResult
import com.example.domain.model.PaymentRecord
import com.example.domain.model.PaymentType
import com.example.domain.model.RaschAnalysisResult
import com.example.domain.model.RaschPersonMetric
import com.example.domain.model.ReportKind
import com.example.domain.model.StudentAnalytics
import com.example.domain.model.StudentRecord
import com.example.domain.model.StudyGroup
import com.example.domain.model.TeacherKpiSummary
import com.example.domain.model.TeacherRecord
import com.example.domain.model.TestAttempt
import com.example.domain.model.TestMode
import com.example.domain.model.TestQuestion
import com.example.domain.model.TutoringCenter
import com.example.domain.model.UserProfile
import com.example.domain.model.UserRole
import com.example.domain.omr.OmrProcessor
import com.example.domain.portal.PortalCredentialsGenerator
import com.example.domain.rasch.RaschEngine
import com.example.domain.update.AppUpdateChecker
import com.example.domain.update.AppUpdateInfo
import com.example.notifications.NotificationSettings
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

data class SessionData(
    val profile: UserProfile,
    val center: TutoringCenter,
    val teachers: List<TeacherRecord>,
    val groups: List<StudyGroup>,
    val students: List<StudentRecord>,
    val attendance: List<AttendanceRecord>,
    val homework: List<HomeworkRecord>,
    val tests: List<AssessmentTest>,
    val attempts: List<TestAttempt>,
    val payments: List<PaymentRecord>,
    val notifications: List<NotificationRecord>,
    val studentAnalytics: List<StudentAnalytics>,
    val dashboard: DashboardSummary,
    val selectedRaschAnalysis: RaschAnalysisResult?,
    val isAdmin: Boolean = true,
    val myTeacherRecord: TeacherRecord? = null,
    val teacherKpis: List<TeacherKpiSummary> = emptyList()
)

class MainViewModel(
    private val repository: CenterRepository,
    private val preferencesStore: PreferencesStore,
    private val currentUserId: String
) : ViewModel() {

    private val _centerId = MutableStateFlow<String?>(null)
    private val _userProfile = MutableStateFlow<UserProfile?>(null)
    private val _sessionInitError = MutableStateFlow<String?>(null)
    private val _selectedRaschTestId = MutableStateFlow<String?>(null)
    private val _isOnline = MutableStateFlow(true)
    val isOnline: StateFlow<Boolean> = _isOnline.asStateFlow()

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    private val _omrScanResult = MutableStateFlow<OmrScanResult?>(null)
    val omrScanResult: StateFlow<OmrScanResult?> = _omrScanResult.asStateFlow()

    private val _lastAttemptResult = MutableStateFlow<TestAttempt?>(null)
    val lastAttemptResult: StateFlow<TestAttempt?> = _lastAttemptResult.asStateFlow()

    private val _availableUpdate = MutableStateFlow<AppUpdateInfo?>(null)
    val availableUpdate: StateFlow<AppUpdateInfo?> = _availableUpdate.asStateFlow()

    private val _isCheckingUpdate = MutableStateFlow(false)
    val isCheckingUpdate: StateFlow<Boolean> = _isCheckingUpdate.asStateFlow()

    val telegramConfig: StateFlow<TelegramConfig> = preferencesStore.telegramConfig
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), TelegramConfig())

    val themeMode: StateFlow<AppThemeMode> = preferencesStore.themeMode
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), AppThemeMode.SYSTEM)

    val notificationSettings: StateFlow<NotificationSettings> = preferencesStore.notificationSettings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), NotificationSettings())

    val conflicts: StateFlow<List<SyncConflictEntity>> = repository.observeConflicts()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val latestBackup: StateFlow<LocalBackupEntity?> = repository.observeLatestBackup()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    val activeAuthSession: StateFlow<ActiveAuthSession> = preferencesStore.activeAuthSession
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), ActiveAuthSession())

    fun updateNetworkStatus(online: Boolean) {
        _isOnline.value = online
    }

    fun clearSnackbar() {
        _snackbarMessage.value = null
    }

    fun showMessage(msg: String) {
        _snackbarMessage.value = msg
    }

    fun clearOmrScan() {
        _omrScanResult.value = null
    }

    fun clearLastAttempt() {
        _lastAttemptResult.value = null
    }

    fun selectRaschTest(testId: String) {
        _selectedRaschTestId.value = testId
    }

    fun saveThemeMode(mode: AppThemeMode) {
        viewModelScope.launch {
            preferencesStore.saveThemeMode(mode)
        }
    }

    fun updateNotificationSettings(transform: (NotificationSettings) -> NotificationSettings) {
        val updated = transform(notificationSettings.value)
        viewModelScope.launch {
            preferencesStore.saveNotificationSettings(updated)
        }
    }

    fun recordLastSeenNotificationEpoch(epoch: Long) {
        viewModelScope.launch {
            preferencesStore.updateLastSeenNotificationEpoch(epoch)
        }
    }

    fun initializeSession() {
        _sessionInitError.value = null
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                val authSession = preferencesStore.activeAuthSession.first()
                val preferredCenter = authSession.centerId.ifBlank { preferencesStore.activeCenterId.first().orEmpty() }
                repository.ensureSessionInitialized(
                    preferredCenterId = preferredCenter,
                    role = authSession.role.ifBlank { UserRole.ADMIN.name },
                    accessKey = authSession.accessKey
                )
            }
            result
                .onSuccess { (profile, center) ->
                    _sessionInitError.value = null
                    _userProfile.value = profile
                    _centerId.value = center.id
                }
                .onFailure { err ->
                    Log.e(TAG, "Session init failed", err)
                    val msg = err.localizedMessage ?: "Sessiyani yuklashda xatolik"
                    _sessionInitError.value = msg
                    _snackbarMessage.value = msg
                }
        }
    }

    fun switchCenter(newCenterId: String) {
        val clean = newCenterId.trim()
        if (clean.isBlank()) return
        viewModelScope.launch {
            preferencesStore.saveActiveCenterId(clean)
            initializeSession()
            _snackbarMessage.value = "Markaz ID yangilandi."
        }
    }

    private fun <T> Flow<T>.unwrapCloudErrors(fallbackError: String): Flow<UiState<T>> =
        map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                if (error is CancellationException) throw error
                Log.w(TAG, fallbackError, error)
                emit(UiState.Error(error.message ?: fallbackError))
            }

    @OptIn(ExperimentalCoroutinesApi::class)
    val sessionState: StateFlow<UiState<SessionData>> = combine(_centerId, _userProfile, _sessionInitError) { cid, prof, err ->
        Triple(cid, prof, err)
    }
        .flatMapLatest { (centerId, profile, initErr) ->
            if (!initErr.isNullOrBlank()) {
                flowOf(UiState.Error(initErr))
            } else if (centerId.isNullOrBlank() || profile == null) {
                flowOf(UiState.Loading)
            } else {
                val baseStreams = combine(
                    repository.observeCenter(centerId, currentUserId),
                    repository.observeTeachers(centerId, currentUserId),
                    repository.observeGroups(centerId, currentUserId),
                    repository.observeStudents(centerId, currentUserId),
                    repository.observeAttendance(centerId, currentUserId)
                ) { center, teachers, groups, students, attendance ->
                    BaseSlice(center, teachers, groups, students, attendance)
                }

                val secondaryStreams = combine(
                    repository.observeHomework(centerId, currentUserId),
                    repository.observeTests(centerId, currentUserId),
                    repository.observeTestAttempts(centerId, currentUserId),
                    repository.observePayments(centerId, currentUserId),
                    repository.observeNotifications(centerId, currentUserId)
                ) { homework, tests, attempts, payments, notifications ->
                    SecondarySlice(homework, tests, attempts, payments, notifications)
                }

                combine(
                    baseStreams,
                    secondaryStreams,
                    _selectedRaschTestId,
                    preferencesStore.activeAuthSession
                ) { base, sec, selectedTestId, authSession ->
                    val effectiveCenter = base.center ?: TutoringCenter(
                        id = centerId,
                        ownerUid = profile.userId,
                        memberUids = listOf(currentUserId)
                    )
                    val myTeacherRecord = base.teachers.firstOrNull { it.teacherUid == currentUserId }
                    val isAdminCapable = effectiveCenter.ownerUid == currentUserId ||
                        currentUserId in effectiveCenter.adminUids ||
                        (profile.roleEnum() == UserRole.ADMIN && myTeacherRecord == null)
                    val isAdmin = when (authSession.role) {
                        "TEACHER" -> false
                        "ADMIN" -> isAdminCapable || effectiveCenter.ownerUid == currentUserId
                        else -> isAdminCapable
                    }
                    val visibleGroups = if (isAdmin) base.groups else base.groups.filter {
                        it.teacherUid == currentUserId ||
                            it.ownerUid == currentUserId ||
                            (myTeacherRecord != null && (it.assignedTeacherId == myTeacherRecord.id || it.id in myTeacherRecord.assignedGroupIds))
                    }
                    val visibleStudents = if (isAdmin) base.students else base.students.filter {
                        it.teacherUid == currentUserId ||
                            currentUserId in it.memberUids ||
                            visibleGroups.any { g -> g.id == it.groupId }
                    }
                    val visibleStudentIds = visibleStudents.map { it.id }.toSet()
                    val visibleAttendance = if (isAdmin) base.attendance else base.attendance.filter { it.studentId in visibleStudentIds }
                    val visibleHomework = if (isAdmin) sec.homework else sec.homework.filter { it.studentId in visibleStudentIds }
                    val visibleTests = if (isAdmin) sec.tests else sec.tests.filter {
                        it.teacherUid == currentUserId || visibleGroups.any { g -> g.id == it.groupId }
                    }
                    val visibleAttempts = if (isAdmin) sec.attempts else sec.attempts.filter { it.studentId in visibleStudentIds }
                    val visiblePayments = if (isAdmin) sec.payments else sec.payments.filter { it.studentId in visibleStudentIds }

                    val targetTest = visibleTests.firstOrNull { it.id == selectedTestId }
                        ?: visibleTests.firstOrNull()
                    val studentsById = visibleStudents.associateBy { it.id }

                    val raschResult = targetTest?.let { test ->
                        val anchors = RaschEngine.buildAnchorDictionary(visibleTests, visibleAttempts, test.id)
                        RaschEngine.analyzeTest(
                            test = test,
                            attempts = visibleAttempts.filter { it.testId == test.id },
                            studentsById = studentsById,
                            externalAnchorDifficulties = anchors
                        )
                    }
                    val raschByStudent: Map<String, RaschPersonMetric> =
                        raschResult?.persons?.associateBy { it.studentId }.orEmpty()

                    val todayStr = todayDate()
                    val monthKey = currentMonthKey()

                    val analytics = visibleStudents.map { stu ->
                        RaschEngine.computeStudentAnalytics(
                            student = stu,
                            center = effectiveCenter,
                            attempts = visibleAttempts,
                            attendance = visibleAttendance,
                            homework = visibleHomework,
                            payments = visiblePayments,
                            raschByStudent = raschByStudent,
                            currentMonthKey = monthKey
                        )
                    }.sortedByDescending { it.overallRatingScore }

                    val todayAtt = visibleAttendance.filter { it.date == todayStr }
                    val todayAttPct = if (todayAtt.isNotEmpty()) {
                        (todayAtt.count {
                            it.statusEnum() == AttendanceStatus.KELDI || it.statusEnum() == AttendanceStatus.KECHIKDI
                        }.toDouble() / todayAtt.size.toDouble()) * 100.0
                    } else 0.0

                    val hwDonePct = if (visibleHomework.isNotEmpty()) {
                        (visibleHomework.count { it.statusEnum() == HomeworkStatus.BAJARILDI }.toDouble() / visibleHomework.size.toDouble()) * 100.0
                    } else 0.0

                    val avgTestPct = if (visibleAttempts.isNotEmpty()) visibleAttempts.map { it.percentage }.average() else 0.0
                    val avgRating = if (analytics.isNotEmpty()) analytics.map { it.overallRatingScore }.average() else 0.0
                    val totalDebt = analytics.sumOf { it.currentMonthDebt }
                    val unreadNotifs = sec.notifications.count { !it.read }

                    val dashboard = DashboardSummary(
                        totalStudents = visibleStudents.size,
                        totalTests = visibleTests.size,
                        averageTestScore = avgTestPct,
                        todayAttendancePercent = todayAttPct,
                        completedHomeworkPercent = hwDonePct,
                        averageOverallRating = avgRating,
                        totalDebtAmount = totalDebt,
                        unreadNotifications = unreadNotifs
                    )

                    val teacherKpis = if (isAdmin) {
                        computeTeacherKpis(
                            teachers = base.teachers,
                            groups = base.groups,
                            students = base.students,
                            attempts = sec.attempts,
                            attendance = base.attendance,
                            payments = sec.payments,
                            currentMonthKey = monthKey
                        )
                    } else {
                        emptyList()
                    }

                    SessionData(
                        profile = profile,
                        center = effectiveCenter,
                        teachers = base.teachers.sortedBy { it.fullName },
                        groups = visibleGroups.sortedBy { it.name },
                        students = visibleStudents.sortedBy { it.fullName },
                        attendance = visibleAttendance.sortedByDescending { it.date },
                        homework = visibleHomework.sortedByDescending { it.assignedDate },
                        tests = visibleTests.sortedByDescending { it.createdAtEpoch },
                        attempts = visibleAttempts.sortedByDescending { it.submittedAtEpoch },
                        payments = visiblePayments.sortedByDescending { it.paymentDate },
                        notifications = sec.notifications.sortedByDescending { it.createdAtEpoch },
                        studentAnalytics = analytics,
                        dashboard = dashboard,
                        selectedRaschAnalysis = raschResult,
                        isAdmin = isAdmin,
                        myTeacherRecord = myTeacherRecord,
                        teacherKpis = teacherKpis
                    )
                }.flowOn(Dispatchers.Default)
                    .unwrapCloudErrors("Ma'lumotlarni yuklashda xatolik yuz berdi")
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    private var didAutoBackfillPortals = false
    private var didAutoCheckUpdates = false
    private var lastSyncedTeacherStamp = ""

    init {
        initializeSession()
        viewModelScope.launch {
            sessionState.collect { state ->
                if (state is UiState.Success) {
                    if (!didAutoBackfillPortals) {
                        val needsBackfill = state.data.students.any { it.portalKey.isBlank() || it.portalCode.isBlank() }
                        if (needsBackfill) {
                            didAutoBackfillPortals = true
                            syncAllStudentPortalsInternal(state.data, silent = true)
                        } else if (state.data.students.isNotEmpty()) {
                            didAutoBackfillPortals = true
                        }
                    }
                    if (!didAutoCheckUpdates) {
                        didAutoCheckUpdates = true
                        checkForUpdatesInternal(state.data.center, manual = false)
                    } else {
                        val centerUpdate = AppUpdateChecker.resolveCenterUpdate(
                            center = state.data.center,
                            currentCode = BuildConfig.VERSION_CODE,
                            currentName = BuildConfig.VERSION_NAME
                        )
                        if (centerUpdate != null && _availableUpdate.value == null) {
                            _availableUpdate.value = centerUpdate
                        }
                    }
                    if (state.data.isAdmin) {
                        val stamp = state.data.teachers.joinToString("|") {
                            "${it.id}:${it.teacherUid}:${it.active}:${it.assignedGroupIds.joinToString(",")}"
                        } + "::" + state.data.groups.size + "::" + state.data.students.size
                        if (stamp != lastSyncedTeacherStamp) {
                            lastSyncedTeacherStamp = stamp
                            state.data.teachers.filter { it.isClaimedByTeacher() && it.active }.forEach { teacher ->
                                repository.syncTeacherMembershipToAssignedDocs(
                                    center = state.data.center,
                                    teacher = teacher,
                                    groups = state.data.groups,
                                    students = state.data.students
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    private data class BaseSlice(
        val center: TutoringCenter?,
        val teachers: List<TeacherRecord>,
        val groups: List<StudyGroup>,
        val students: List<StudentRecord>,
        val attendance: List<AttendanceRecord>
    )

    private data class SecondarySlice(
        val homework: List<HomeworkRecord>,
        val tests: List<AssessmentTest>,
        val attempts: List<TestAttempt>,
        val payments: List<PaymentRecord>,
        val notifications: List<NotificationRecord>
    )

    // --- ACTIONS ---

    private fun currentData(): SessionData? = (sessionState.value as? UiState.Success)?.data

    fun saveGroup(
        existing: StudyGroup?,
        name: String,
        subject: String,
        teacherName: String,
        scheduleDays: String,
        lessonTime: String,
        assignedTeacher: TeacherRecord? = null
    ) {
        val data = currentData() ?: return
        if (name.isBlank() || subject.isBlank()) {
            _snackbarMessage.value = "Guruh nomi va fan kiritilishi shart."
            return
        }
        viewModelScope.launch {
            repository.addOrUpdateGroup(
                center = data.center,
                existingGroup = existing,
                name = name,
                subject = subject,
                teacherName = teacherName.ifBlank { data.profile.displayName },
                scheduleDays = scheduleDays.ifBlank { "Du-Chor-Ju" },
                lessonTime = lessonTime.ifBlank { "15:00" },
                assignedTeacher = assignedTeacher,
                actingTeacherUid = if (data.isAdmin) "" else data.profile.userId
            ).onSuccess {
                _snackbarMessage.value = if (existing == null) "Guruh qo'shildi." else "Guruh yangilandi."
            }.onFailure {
                _snackbarMessage.value = it.localizedMessage ?: "Guruhni saqlashda xatolik"
            }
        }
    }

    fun saveStudent(
        existing: StudentRecord?,
        fullName: String,
        phone: String,
        parentPhone: String,
        group: StudyGroup?,
        subject: String,
        enrolledDate: String,
        monthlyFee: Double,
        discountPercent: Double,
        portalLogin: String = "",
        portalCode: String = ""
    ) {
        val data = currentData() ?: return
        if (!data.isAdmin && data.myTeacherRecord?.canManageStudents == false) {
            _snackbarMessage.value = "O'quvchi qo'shish/tahrirlash huquqi administrator tomonidan cheklangan."
            return
        }
        if (fullName.isBlank()) {
            _snackbarMessage.value = "O'quvchi ism-familiyasini kiriting."
            return
        }
        viewModelScope.launch {
            repository.addOrUpdateStudent(
                center = data.center,
                existingStudent = existing,
                fullName = fullName,
                phone = phone,
                parentPhone = parentPhone,
                group = group,
                subject = subject,
                enrolledDate = enrolledDate.ifBlank { todayDate() },
                monthlyFee = monthlyFee,
                discountPercent = discountPercent,
                portalLogin = portalLogin,
                portalCode = portalCode,
                actingTeacherUid = if (data.isAdmin) "" else data.profile.userId
            ).onSuccess { savedStudent ->
                syncStudentPortalSnapshot(data, savedStudent)
                _snackbarMessage.value = if (existing == null) {
                    "O'quvchi qo'shildi. Kabinet kodi: ${savedStudent.portalCode}"
                } else {
                    "O'quvchi ma'lumotlari yangilandi."
                }
            }.onFailure {
                _snackbarMessage.value = it.localizedMessage ?: "O'quvchini saqlashda xatolik"
            }
        }
    }

    fun regenerateStudentPortalCredentials(student: StudentRecord) {
        val data = currentData() ?: return
        val fresh = PortalCredentialsGenerator.generateForStudent(student.fullName)
        val group = data.groups.firstOrNull { it.id == student.groupId }
        viewModelScope.launch {
            repository.addOrUpdateStudent(
                center = data.center,
                existingStudent = student,
                fullName = student.fullName,
                phone = student.phone,
                parentPhone = student.parentPhone,
                group = group,
                subject = student.subject,
                enrolledDate = student.enrolledDate,
                monthlyFee = student.monthlyFee,
                discountPercent = student.discountPercent,
                portalLogin = student.portalLogin.ifBlank { fresh.login },
                portalCode = fresh.code,
                actingTeacherUid = if (data.isAdmin) "" else data.profile.userId
            ).onSuccess { savedStudent ->
                syncStudentPortalSnapshot(data, savedStudent)
                _snackbarMessage.value = "Yangi kirish kodi yaratildi: ${savedStudent.portalCode}"
            }.onFailure {
                _snackbarMessage.value = it.localizedMessage ?: "Kodni yangilashda xatolik"
            }
        }
    }

    fun syncAllStudentPortals() {
        val data = currentData() ?: return
        viewModelScope.launch {
            syncAllStudentPortalsInternal(data, silent = false)
        }
    }

    private suspend fun syncAllStudentPortalsInternal(data: SessionData, silent: Boolean) {
        var syncedCount = 0
        data.students.forEach { stu ->
            val resolvedStu = if (stu.portalKey.isBlank() || stu.portalCode.isBlank()) {
                val fresh = PortalCredentialsGenerator.generateForStudent(stu.fullName)
                val grp = data.groups.firstOrNull { it.id == stu.groupId }
                repository.addOrUpdateStudent(
                    center = data.center,
                    existingStudent = stu,
                    fullName = stu.fullName,
                    phone = stu.phone,
                    parentPhone = stu.parentPhone,
                    group = grp,
                    subject = stu.subject,
                    enrolledDate = stu.enrolledDate,
                    monthlyFee = stu.monthlyFee,
                    discountPercent = stu.discountPercent,
                    portalLogin = stu.portalLogin.ifBlank { fresh.login },
                    portalCode = stu.portalCode.ifBlank { fresh.code },
                    actingTeacherUid = if (data.isAdmin) "" else data.profile.userId
                ).getOrNull() ?: stu
            } else {
                stu
            }
            if (syncStudentPortalSnapshot(data, resolvedStu).isSuccess) {
                syncedCount++
            }
        }
        if (!silent) {
            _snackbarMessage.value = "$syncedCount ta o'quvchi kabineti sinxronlandi."
        }
    }

    fun deleteStudent(studentId: String) {
        val data = currentData() ?: return
        val existingKey = data.students.firstOrNull { it.id == studentId }?.portalKey.orEmpty()
        viewModelScope.launch {
            repository.deleteStudent(data.center, studentId, existingKey)
                .onSuccess { _snackbarMessage.value = "O'quvchi o'chirildi." }
                .onFailure { _snackbarMessage.value = it.localizedMessage ?: "O'chirishda xatolik" }
        }
    }

    fun markAttendance(
        student: StudentRecord,
        date: String,
        status: AttendanceStatus,
        note: String,
        existing: AttendanceRecord?
    ) {
        val data = currentData() ?: return
        viewModelScope.launch {
            repository.recordAttendance(
                data.center, student, date, status, note, existing,
                actingTeacherUid = if (data.isAdmin) "" else data.profile.userId
            )
                .onSuccess {
                    val syntheticAtt = AttendanceRecord(
                        id = existing?.id ?: "${student.id}_${date.replace("-", "")}",
                        studentId = student.id,
                        groupId = student.groupId,
                        date = date,
                        monthKey = date.take(7),
                        status = status.name,
                        note = note
                    )
                    val updatedAtt = data.attendance.filterNot {
                        it.id == syntheticAtt.id || (it.studentId == student.id && it.date == date)
                    } + syntheticAtt
                    var updatedNotifs = data.notifications
                    if (status == AttendanceStatus.KELMADI || status == AttendanceStatus.KECHIKDI) {
                        val isAbsent = status == AttendanceStatus.KELMADI
                        val title = if (isAbsent) {
                            "Davomat haqida xabar: ${student.fullName}"
                        } else {
                            "Kechikish haqida xabar: ${student.fullName}"
                        }
                        val msg = if (isAbsent) {
                            "Hurmatli ota-ona, farzandingiz ${student.fullName} $date kuni darsda qatnashmadi. Guruh: ${student.groupName}. Agar uzrli sabab bo'lsa, markaz ma'muriyatiga xabar berishingizni so'raymiz."
                        } else {
                            "Hurmatli ota-ona, farzandingiz ${student.fullName} $date kuni darsga belgilangan vaqtdan kechikib keldi. Guruh: ${student.groupName}. E'tiboringiz uchun rahmat."
                        }
                        sendAndRecordNotification(
                            data.center,
                            student.id,
                            student.fullName,
                            NotificationType.DAVOMAT,
                            title,
                            msg
                        )
                        updatedNotifs = updatedNotifs + NotificationRecord(
                            studentId = student.id,
                            studentName = student.fullName,
                            type = NotificationType.DAVOMAT.name,
                            title = title,
                            message = msg,
                            createdAtEpoch = System.currentTimeMillis() / 1000L
                        )
                    }
                    syncStudentPortalSnapshot(data, student, attendanceOverride = updatedAtt, notificationsOverride = updatedNotifs)
                    _snackbarMessage.value = "${student.fullName}: ${status.labelUz} saqlandi."
                }
                .onFailure {
                    _snackbarMessage.value = it.localizedMessage ?: "Davomatni saqlashda xatolik"
                }
        }
    }

    fun saveHomework(
        student: StudentRecord,
        assignedDate: String,
        title: String,
        content: String,
        status: HomeworkStatus,
        readinessScore: Int,
        comment: String
    ) {
        val data = currentData() ?: return
        if (title.isBlank()) {
            _snackbarMessage.value = "Vazifa sarlavhasini kiriting."
            return
        }
        viewModelScope.launch {
            repository.saveHomework(
                data.center, student, assignedDate, title, content, status, readinessScore, comment,
                actingTeacherUid = if (data.isAdmin) "" else data.profile.userId
            )
                .onSuccess {
                    val syntheticHw = HomeworkRecord(
                        id = UUID.randomUUID().toString().take(12),
                        studentId = student.id,
                        groupId = student.groupId,
                        assignedDate = assignedDate,
                        title = title,
                        content = content,
                        completionStatus = status.name,
                        readinessScore = readinessScore.toLong(),
                        teacherComment = comment
                    )
                    val updatedHw = data.homework + syntheticHw
                    val nTitle = when (status) {
                        HomeworkStatus.BAJARILMADI -> "Uy vazifasi bo'yicha eslatma: ${student.fullName}"
                        HomeworkStatus.QISMAN -> "Uy vazifasi qisman bajarildi: ${student.fullName}"
                        HomeworkStatus.BAJARILDI -> if (readinessScore >= 85) {
                            "Ajoyib natija! Uy vazifasi: ${student.fullName}"
                        } else {
                            "Uy vazifasi tekshirildi: ${student.fullName}"
                        }
                    }
                    val commentSuffix = if (comment.isNotBlank()) " O'qituvchi izohi: $comment." else ""
                    val nMsg = "Hurmatli ota-ona, farzandingiz ${student.fullName}ning \"$title\" nomli uy vazifasi tekshirildi. Natija: ${status.labelUz.lowercase()}. Tayyorlik darajasi: $readinessScore/100.$commentSuffix Batafsil ma'lumotni ota-ona kabinetida ko'rishingiz mumkin."
                    sendAndRecordNotification(
                        data.center,
                        student.id,
                        student.fullName,
                        NotificationType.VAZIFA,
                        nTitle,
                        nMsg
                    )
                    val updatedNotifs = data.notifications + NotificationRecord(
                        studentId = student.id,
                        studentName = student.fullName,
                        type = NotificationType.VAZIFA.name,
                        title = nTitle,
                        message = nMsg,
                        createdAtEpoch = System.currentTimeMillis() / 1000L
                    )
                    syncStudentPortalSnapshot(data, student, homeworkOverride = updatedHw, notificationsOverride = updatedNotifs)
                    _snackbarMessage.value = "Uy vazifasi baholandi."
                }
                .onFailure {
                    _snackbarMessage.value = it.localizedMessage ?: "Vazifani saqlashda xatolik"
                }
        }
    }

    fun createTest(
        title: String,
        subject: String,
        groupId: String,
        durationMinutes: Int,
        questions: List<TestQuestion>
    ) {
        val data = currentData() ?: return
        if (!data.isAdmin && data.myTeacherRecord?.canManageTests == false) {
            _snackbarMessage.value = "Test yaratish huquqi administrator tomonidan cheklangan."
            return
        }
        if (title.isBlank() || questions.isEmpty()) {
            _snackbarMessage.value = "Test nomi va kamida 1 ta savol kiriting."
            return
        }
        viewModelScope.launch {
            repository.saveTest(
                data.center, title, subject.ifBlank { "Umumiy" }, groupId, durationMinutes, questions,
                actingTeacherUid = if (data.isAdmin) "" else data.profile.userId
            )
                .onSuccess { _snackbarMessage.value = "Test saqlandi (${questions.size} ta savol)." }
                .onFailure { _snackbarMessage.value = it.localizedMessage ?: "Testni saqlashda xatolik" }
        }
    }

    fun importQuestionsFromFile(context: Context, uri: Uri, nameOrMime: String, onLoaded: (List<TestQuestion>) -> Unit) {
        viewModelScope.launch {
            try {
                val parsed = withContext(Dispatchers.IO) {
                    DocumentImportExportEngine.importQuestionsFromUri(context, uri, nameOrMime)
                }
                if (parsed.isEmpty()) {
                    _snackbarMessage.value = "Fayldan savollar topilmadi. Format: Savol | A | B | C | D | Javob."
                } else {
                    onLoaded(parsed)
                    _snackbarMessage.value = "${parsed.size} ta savol import qilindi."
                }
            } catch (e: Exception) {
                _snackbarMessage.value = "Import xatosi: ${e.localizedMessage}"
            }
        }
    }

    fun submitTestAttempt(
        attemptKey: String,
        test: AssessmentTest,
        student: StudentRecord,
        mode: TestMode,
        answers: List<String>,
        uncertainQuestions: List<Int> = emptyList()
    ) {
        val data = currentData() ?: return
        viewModelScope.launch {
            val sortedQuestions = test.questions.sortedBy { it.index }
            val correct = sortedQuestions.indices.count { i ->
                val given = answers.getOrNull(i)?.trim()?.uppercase() ?: ""
                given == sortedQuestions[i].correctOption.trim().uppercase()
            }
            val (theta, se) = RaschEngine.estimateSingleAttemptTheta(correct, sortedQuestions.size)

            repository.submitTestAttempt(
                center = data.center,
                attemptKey = attemptKey,
                test = test,
                student = student,
                mode = mode,
                answers = answers,
                uncertainQuestions = uncertainQuestions,
                raschTheta = theta,
                raschSe = se,
                actingTeacherUid = if (data.isAdmin) "" else data.profile.userId
            ).onSuccess { attempt ->
                _lastAttemptResult.value = attempt
                val nTitle = "Test natijasi: ${student.fullName}"
                val nMsg = "Hurmatli ota-ona, farzandingiz ${student.fullName} \"${test.title}\" testida ${sortedQuestions.size} ta savoldan ${attempt.correctCount} tasiga to'g'ri javob berdi. Natija: ${String.format(Locale.US, "%.1f%%", attempt.percentage)}. Batafsil natija va rivojlanish ko'rsatkichlari ota-ona kabinetida mavjud."
                sendAndRecordNotification(
                    data.center,
                    student.id,
                    student.fullName,
                    NotificationType.TEST,
                    nTitle,
                    nMsg
                )
                val updatedAttempts = data.attempts.filterNot { it.attemptKey == attempt.attemptKey } + attempt
                val updatedNotifs = data.notifications + NotificationRecord(
                    studentId = student.id,
                    studentName = student.fullName,
                    type = NotificationType.TEST.name,
                    title = nTitle,
                    message = nMsg,
                    createdAtEpoch = System.currentTimeMillis() / 1000L
                )
                syncStudentPortalSnapshot(data, student, attemptsOverride = updatedAttempts, notificationsOverride = updatedNotifs)
                _snackbarMessage.value = "Test natijasi saqlandi!"
            }.onFailure {
                _snackbarMessage.value = it.localizedMessage ?: "Natijani saqlashda xatolik"
            }
        }
    }

    fun scanOmrBitmap(bitmap: Bitmap, questionCount: Int) {
        viewModelScope.launch {
            val res = withContext(Dispatchers.Default) {
                OmrProcessor.processBitmap(bitmap, questionCount)
            }
            _omrScanResult.value = res
            _snackbarMessage.value = res.previewSummaryUz
        }
    }

    fun recordPayment(
        studentAnalytics: StudentAnalytics,
        monthKey: String,
        paidAmount: Double,
        paymentType: PaymentType,
        note: String
    ) {
        val data = currentData() ?: return
        if (!data.isAdmin && data.myTeacherRecord?.canManagePayments == false) {
            _snackbarMessage.value = "To'lov qabul qilish huquqi administrator tomonidan cheklangan."
            return
        }
        if (paidAmount <= 0.0) {
            _snackbarMessage.value = "To'lov summasi 0 dan katta bo'lishi kerak."
            return
        }
        viewModelScope.launch {
            repository.recordPayment(
                center = data.center,
                student = studentAnalytics.student,
                monthKey = monthKey,
                paidAmount = paidAmount,
                alreadyPaidThisMonth = studentAnalytics.currentMonthPaid,
                paymentDate = todayDate(),
                paymentType = paymentType,
                note = note,
                actingTeacherUid = if (data.isAdmin) "" else data.profile.userId
            ).onSuccess {
                val remaining = (studentAnalytics.currentMonthDue - (studentAnalytics.currentMonthPaid + paidAmount)).coerceAtLeast(0.0)
                val syntheticPayment = PaymentRecord(
                    id = UUID.randomUUID().toString().take(12),
                    studentId = studentAnalytics.student.id,
                    studentName = studentAnalytics.student.fullName,
                    monthKey = monthKey,
                    monthlyFee = studentAnalytics.student.monthlyFee,
                    paidAmount = paidAmount,
                    debtAmount = remaining,
                    paymentDate = todayDate(),
                    paymentType = paymentType.name,
                    note = note
                )
                val updatedPayments = data.payments + syntheticPayment
                val nTitle: String
                val nMsg: String
                val nType: NotificationType
                if (remaining > 0.0) {
                    nType = NotificationType.QARZDORLIK
                    nTitle = "To'lov qabul qilindi — qoldiq mavjud"
                    nMsg = "Hurmatli ota-ona, ${studentAnalytics.student.fullName} uchun $monthKey oyi bo'yicha ${paidAmount.toLong()} so'm to'lov qayd etildi. To'lovdan keyingi qoldiq: ${remaining.toLong()} so'm. To'lovingiz uchun rahmat."
                } else {
                    nType = NotificationType.TOLOV_MUDDAT
                    nTitle = "To'lov muvaffaqiyatli qayd etildi"
                    nMsg = "Hurmatli ota-ona, ${studentAnalytics.student.fullName} uchun $monthKey oyi bo'yicha ${paidAmount.toLong()} so'm to'lov qabul qilindi. Oylik to'lov to'liq yopildi. Ishonchingiz uchun rahmat!"
                }
                sendAndRecordNotification(
                    data.center,
                    studentAnalytics.student.id,
                    studentAnalytics.student.fullName,
                    nType,
                    nTitle,
                    nMsg
                )
                val updatedNotifs = data.notifications + NotificationRecord(
                    studentId = studentAnalytics.student.id,
                    studentName = studentAnalytics.student.fullName,
                    type = nType.name,
                    title = nTitle,
                    message = nMsg,
                    createdAtEpoch = System.currentTimeMillis() / 1000L
                )
                syncStudentPortalSnapshot(data, studentAnalytics.student, paymentsOverride = updatedPayments, notificationsOverride = updatedNotifs)
                _snackbarMessage.value = "To'lov qayd etildi."
            }.onFailure {
                _snackbarMessage.value = it.localizedMessage ?: "To'lovni saqlashda xatolik"
            }
        }
    }

    fun triggerDebtReminders() {
        val data = currentData() ?: return
        val debtors = data.studentAnalytics.filter { it.currentMonthDebt > 0.0 }
        if (debtors.isEmpty()) {
            _snackbarMessage.value = "Hozircha qarzdor o'quvchilar yo'q."
            return
        }
        viewModelScope.launch {
            debtors.take(10).forEach { item ->
                sendAndRecordNotification(
                    data.center,
                    item.student.id,
                    item.student.fullName,
                    NotificationType.TOLOV_MUDDAT,
                    "Oylik to'lov bo'yicha eslatma",
                    "Hurmatli ota-ona, ${item.student.fullName} uchun ${currentMonthKey()} oyi bo'yicha ${item.currentMonthDebt.toLong()} so'm to'lov qoldig'i mavjud. Agar to'lovni amalga oshirgan bo'lsangiz, ushbu eslatmani e'tiborsiz qoldirishingiz mumkin. Rahmat!"
                )
            }
            _snackbarMessage.value = "${debtors.size} ta qarzdor o'quvchi uchun eslatma yaratildi."
        }
    }

    fun triggerSmartDailySummary() {
        val data = currentData() ?: return
        val today = todayDate()
        val todayAtt = data.attendance.filter { it.date == today }
        val absentCount = todayAtt.count { it.statusEnum() == AttendanceStatus.KELMADI }
        val lateCount = todayAtt.count { it.statusEnum() == AttendanceStatus.KECHIKDI }
        val pendingHwCount = data.homework.count { it.statusEnum() != HomeworkStatus.BAJARILDI }
        val debtors = data.studentAnalytics.filter { it.currentMonthDebt > 0.0 }
        val totalDebt = debtors.sumOf { it.currentMonthDebt }.toLong()
        val topStudent = data.studentAnalytics.firstOrNull()

        val title = "Kun yakuni: ta'lim markazi hisoboti ($today)"
        val body = buildString {
            append("Bugungi faol o'quvchilar soni: ${data.students.size} nafar. ")
            append("Davomat: $absentCount nafar o'quvchi darsda qatnashmadi, $lateCount nafari kechikdi. ")
            append("Tekshiruv kutilayotgan uy vazifalari: $pendingHwCount ta. ")
            append("To'lov qoldig'i mavjud o'quvchilar: ${debtors.size} nafar; jami qoldiq: ${totalDebt} so'm.")
            if (topStudent != null) {
                append(" Hozirgi reyting yetakchisi: ${topStudent.student.fullName} — ${String.format(Locale.US, "%.1f", topStudent.overallRatingScore)} ball. ")
            }
        }
        val summaryType = if (debtors.isNotEmpty()) NotificationType.TOLOV_MUDDAT else NotificationType.DAVOMAT

        viewModelScope.launch {
            sendAndRecordNotification(
                center = data.center,
                studentId = "",
                studentName = data.center.name,
                type = summaryType,
                title = title,
                message = body
            )
            _snackbarMessage.value = "Kunlik aqlli xulosa yuborildi."
        }
    }

    private suspend fun sendAndRecordNotification(
        center: TutoringCenter,
        studentId: String,
        studentName: String,
        type: NotificationType,
        title: String,
        message: String
    ) {
        val tg = telegramConfig.value
        var sentTg = false
        if (tg.botToken.isNotBlank() && tg.chatId.isNotBlank()) {
            val tgRes = TelegramService.sendMessage(tg.botToken, tg.chatId, title, message)
            sentTg = tgRes.isSuccess
        }
        repository.createNotification(
            center, studentId, studentName, type, title, message, sentTg,
            actingTeacherUid = currentData()?.let { if (it.isAdmin) "" else it.profile.userId }.orEmpty()
        )
    }

    fun sendManualTelegramAlert(notification: NotificationRecord) {
        val data = currentData() ?: return
        val tg = telegramConfig.value
        viewModelScope.launch {
            TelegramService.sendMessage(tg.botToken, tg.chatId, notification.title, notification.message)
                .onSuccess {
                    _snackbarMessage.value = "Telegram orqali yuborildi."
                }
                .onFailure {
                    _snackbarMessage.value = it.localizedMessage ?: "Telegram sozlamalarini tekshiring."
                }
            repository.markNotificationRead(data.center, notification)
        }
    }

    fun markNotificationRead(notification: NotificationRecord) {
        val data = currentData() ?: return
        viewModelScope.launch {
            repository.markNotificationRead(data.center, notification)
        }
    }

    fun markAllNotificationsRead() {
        val data = currentData() ?: return
        val unread = data.notifications.filter { !it.read }
        if (unread.isEmpty()) return
        viewModelScope.launch {
            unread.forEach { repository.markNotificationRead(data.center, it) }
            _snackbarMessage.value = "Barcha xabarlar o'qilgan deb belgilandi."
        }
    }

    fun updateSettingsWeights(
        centerName: String,
        testW: Int,
        attW: Int,
        hwW: Int,
        parentPortal: Boolean
    ) {
        val data = currentData() ?: return
        if (testW + attW + hwW != 100) {
            _snackbarMessage.value = "Foizlar yig'indisi 100% bo'lishi shart (hozir: ${testW + attW + hwW}%)."
            return
        }
        viewModelScope.launch {
            repository.updateCenterWeights(data.center, centerName, testW, attW, hwW, parentPortal)
                .onSuccess {
                    val updatedCenter = data.center.copy(
                        name = centerName.trim().ifBlank { data.center.name },
                        testWeight = testW.toLong(),
                        attendanceWeight = attW.toLong(),
                        homeworkWeight = hwW.toLong(),
                        parentPortalEnabled = parentPortal
                    )
                    data.students.forEach { stu ->
                        syncStudentPortalSnapshot(data.copy(center = updatedCenter), stu)
                    }
                    _snackbarMessage.value = "Baholash tizimi va kabinet sozlamalari saqlandi."
                }
                .onFailure { _snackbarMessage.value = it.localizedMessage ?: "Faqat administrator o'zgartira oladi." }
        }
    }

    fun dismissUpdatePrompt() {
        _availableUpdate.value = null
    }

    fun checkForUpdates(manual: Boolean = true, overrideGithubRepo: String = "") {
        val center = currentData()?.center ?: TutoringCenter()
        viewModelScope.launch {
            checkForUpdatesInternal(center, manual = manual, overrideGithubRepo = overrideGithubRepo)
        }
    }

    private suspend fun checkForUpdatesInternal(
        center: TutoringCenter,
        manual: Boolean,
        overrideGithubRepo: String = ""
    ) {
        val repoToCheck = overrideGithubRepo.trim().ifBlank {
            center.githubUpdateRepo.trim().ifBlank { "itkoders/Manfi" }
        }
        val centerUpdate = AppUpdateChecker.resolveCenterUpdate(
            center = center,
            currentCode = BuildConfig.VERSION_CODE,
            currentName = BuildConfig.VERSION_NAME
        )
        if (centerUpdate != null) {
            _availableUpdate.value = centerUpdate
            if (manual) {
                _snackbarMessage.value = "Yangi versiya topildi: ${centerUpdate.latestVersionName}"
            }
            return
        }

        if (repoToCheck.isBlank()) {
            if (manual) {
                _snackbarMessage.value = "Sizda eng so'nggi versiya (v${BuildConfig.VERSION_NAME}) o'rnatilgan."
            }
            return
        }

        _isCheckingUpdate.value = true
        val res = AppUpdateChecker.checkGithubLatestRelease(
            repoInput = repoToCheck,
            currentCode = BuildConfig.VERSION_CODE,
            currentName = BuildConfig.VERSION_NAME
        )
        _isCheckingUpdate.value = false

        res.onSuccess { info ->
            if (info.hasUpdate) {
                _availableUpdate.value = info
                if (manual) {
                    _snackbarMessage.value = "GitHub'da yangi versiya topildi: ${info.latestVersionName}"
                }
            } else if (manual) {
                _snackbarMessage.value = info.releaseNotes.ifBlank {
                    "Sizda eng so'nggi versiya (v${BuildConfig.VERSION_NAME}) o'rnatilgan."
                }
            }
        }.onFailure { err ->
            if (manual) {
                _snackbarMessage.value = err.localizedMessage ?: "Yangilanishni tekshirib bo'lmadi."
            }
        }
    }

    fun saveUpdateConfig(
        latestVersionCode: Long,
        latestVersionName: String,
        downloadUrl: String,
        updateNotes: String,
        githubRepo: String
    ) {
        val data = currentData() ?: return
        viewModelScope.launch {
            repository.updateCenterUpdateConfig(
                center = data.center,
                latestVersionCode = latestVersionCode,
                latestVersionName = latestVersionName,
                downloadUrl = downloadUrl,
                updateNotes = updateNotes,
                githubRepo = githubRepo
            ).onSuccess {
                _snackbarMessage.value = "Avto-yangilanish sozlamalari saqlandi."
                checkForUpdates(manual = false, overrideGithubRepo = githubRepo)
            }.onFailure { err ->
                _snackbarMessage.value = err.localizedMessage ?: "Sozlamani saqlashda xatolik."
            }
        }
    }

    private suspend fun syncStudentPortalSnapshot(
        data: SessionData,
        student: StudentRecord,
        attemptsOverride: List<TestAttempt>? = null,
        attendanceOverride: List<AttendanceRecord>? = null,
        homeworkOverride: List<HomeworkRecord>? = null,
        paymentsOverride: List<PaymentRecord>? = null,
        notificationsOverride: List<NotificationRecord>? = null
    ): Result<Unit> {
        val attempts = attemptsOverride ?: data.attempts
        val attendance = attendanceOverride ?: data.attendance
        val homework = homeworkOverride ?: data.homework
        val payments = paymentsOverride ?: data.payments
        val notifications = notificationsOverride ?: data.notifications
        val raschByStudent = data.selectedRaschAnalysis?.persons?.associateBy { it.studentId }.orEmpty()
        val computedAnalytics = RaschEngine.computeStudentAnalytics(
            student = student,
            center = data.center,
            attempts = attempts,
            attendance = attendance,
            homework = homework,
            payments = payments,
            raschByStudent = raschByStudent,
            currentMonthKey = currentMonthKey()
        )
        val groupTeacher = data.groups.firstOrNull { it.id == student.groupId }?.teacherName.orEmpty()
            .ifBlank { data.profile.displayName }
        return repository.syncParentPortalSnapshot(
            center = data.center,
            student = student,
            analytics = computedAnalytics,
            teacherName = groupTeacher,
            attempts = attempts,
            attendance = attendance,
            homework = homework,
            payments = payments,
            notifications = notifications
        )
    }

    fun buildParentInviteText(student: StudentRecord, centerName: String): String {
        return buildString {
            appendLine("TA'LIM NAZORATI — Ota-ona va o'quvchi kabineti")
            appendLine("Markaz: $centerName")
            appendLine("O'quvchi: ${student.fullName}")
            appendLine("Guruh: ${student.groupName} (${student.subject})")
            appendLine()
            appendLine("Kabinetga kirish ma'lumotlari:")
            appendLine("Login: ${student.portalLogin}")
            appendLine("Kirish kodi: ${student.portalCode}")
            appendLine()
            append("Ilovaning kirish sahifasida \"Ota-ona kabineti\" tugmasini tanlab ushbu login va kirish kodi bilan natijalarni kuzatishingiz mumkin.")
        }
    }

    fun addTeacher(fullName: String, email: String, phone: String, subject: String, teacherUid: String) {
        val data = currentData() ?: return
        if (fullName.isBlank()) {
            _snackbarMessage.value = "O'qituvchi ismi kiritilishi shart."
            return
        }
        viewModelScope.launch {
            repository.addTeacher(data.center, fullName, email, phone, subject.ifBlank { "Umumiy" }, teacherUid)
                .onSuccess { _snackbarMessage.value = "O'qituvchi qo'shildi." }
                .onFailure { _snackbarMessage.value = it.localizedMessage ?: "O'qituvchi qo'shishda xatolik." }
        }
    }

    fun saveManagedTeacher(
        existing: TeacherRecord?,
        fullName: String,
        phone: String,
        subject: String,
        salaryPercent: Double,
        canManageStudents: Boolean,
        canManageTests: Boolean,
        canManagePayments: Boolean,
        assignedGroupIds: List<String>,
        customLogin: String = "",
        customCode: String = ""
    ) {
        val data = currentData() ?: return
        if (!data.isAdmin) {
            _snackbarMessage.value = "Faqat administrator o'qituvchilarni boshqara oladi."
            return
        }
        if (fullName.isBlank()) {
            _snackbarMessage.value = "O'qituvchi ism-familiyasini kiriting."
            return
        }
        viewModelScope.launch {
            repository.createOrUpdateTeacherWithCredentials(
                center = data.center,
                existingTeacher = existing,
                fullName = fullName,
                phone = phone,
                subject = subject,
                salaryPercent = salaryPercent,
                canManageStudents = canManageStudents,
                canManageTests = canManageTests,
                canManagePayments = canManagePayments,
                assignedGroupIds = assignedGroupIds,
                allGroups = data.groups,
                allStudents = data.students,
                customLogin = customLogin,
                customCode = customCode
            ).onSuccess { saved ->
                _snackbarMessage.value = if (existing == null) {
                    "${saved.fullName} qo'shildi. Login: ${saved.portalLogin} • Kod: ${saved.portalCode}"
                } else {
                    "${saved.fullName} ma'lumotlari saqlandi."
                }
            }.onFailure { err ->
                _snackbarMessage.value = err.localizedMessage ?: "O'qituvchini saqlashda xatolik."
            }
        }
    }

    fun regenerateTeacherCode(teacher: TeacherRecord) {
        val data = currentData() ?: return
        if (!data.isAdmin) return
        viewModelScope.launch {
            repository.createOrUpdateTeacherWithCredentials(
                center = data.center,
                existingTeacher = teacher,
                fullName = teacher.fullName,
                phone = teacher.phone,
                subject = teacher.subject,
                salaryPercent = teacher.salaryPercent,
                canManageStudents = teacher.canManageStudents,
                canManageTests = teacher.canManageTests,
                canManagePayments = teacher.canManagePayments,
                assignedGroupIds = teacher.assignedGroupIds,
                allGroups = data.groups,
                allStudents = data.students,
                regenerateCode = true
            ).onSuccess { updated ->
                _snackbarMessage.value = "Yangi kod yaratildi: ${updated.portalCode}"
            }.onFailure { err ->
                _snackbarMessage.value = err.localizedMessage ?: "Kodni yangilashda xatolik."
            }
        }
    }

    fun toggleTeacherActive(teacher: TeacherRecord, active: Boolean) {
        val data = currentData() ?: return
        if (!data.isAdmin) return
        viewModelScope.launch {
            repository.toggleTeacherActiveStatus(
                center = data.center,
                teacher = teacher,
                active = active,
                allGroups = data.groups,
                allStudents = data.students
            ).onSuccess {
                _snackbarMessage.value = if (active) {
                    "${teacher.fullName} faollashtirildi."
                } else {
                    "${teacher.fullName} kirishi bloklandi."
                }
            }.onFailure { err ->
                _snackbarMessage.value = err.localizedMessage ?: "Holatni o'zgartirishda xatolik."
            }
        }
    }

    fun deleteManagedTeacher(teacher: TeacherRecord) {
        val data = currentData() ?: return
        if (!data.isAdmin) return
        viewModelScope.launch {
            repository.deleteTeacherAndRevokeInvite(data.center, teacher)
                .onSuccess { _snackbarMessage.value = "${teacher.fullName} o'chirildi va kodi bekor qilindi." }
                .onFailure { err -> _snackbarMessage.value = err.localizedMessage ?: "O'chirishda xatolik." }
        }
    }

    fun sendAdminBroadcast(title: String, message: String) {
        val data = currentData() ?: return
        if (!data.isAdmin) return
        if (title.isBlank() || message.isBlank()) {
            _snackbarMessage.value = "E'lon sarlavhasi va matnini kiriting."
            return
        }
        viewModelScope.launch {
            sendAndRecordNotification(
                center = data.center,
                studentId = "",
                studentName = data.center.name,
                type = NotificationType.DAVOMAT,
                title = "E'lon: ${title.trim()}",
                message = message.trim()
            )
            _snackbarMessage.value = "Markaz bo'ylab e'lon yuborildi."
        }
    }

    fun updateAdminCode(newCode: String) {
        val data = currentData() ?: return
        if (!data.isAdmin) {
            _snackbarMessage.value = "Faqat administrator kirish kodini o'zgartira oladi."
            return
        }
        viewModelScope.launch {
            repository.updateAdminAccessCode(data.center, newCode)
                .onSuccess { newHash ->
                    preferencesStore.saveAdminSession(data.center.id, newHash)
                    _snackbarMessage.value = "Admin kirish kodi yangilandi!"
                }
                .onFailure { err ->
                    _snackbarMessage.value = err.localizedMessage ?: "Admin kodini yangilashda xatolik."
                }
        }
    }

    fun buildTeacherInviteText(teacher: TeacherRecord, centerName: String): String {
        return buildString {
            appendLine("TA'LIM NAZORATI — O'qituvchi paneli kirishi")
            appendLine("Markaz: $centerName")
            appendLine("O'qituvchi: ${teacher.fullName} (${teacher.subject})")
            appendLine()
            appendLine("Tizimga kirish ma'lumotlari:")
            appendLine("Login: ${teacher.portalLogin}")
            appendLine("Kirish kodi: ${teacher.portalCode}")
            appendLine()
            append("Ilovaning kirish sahifasida \"O'qituvchi\" bo'limini tanlab ushbu login va kirish kodini kiriting — guruhlaringiz darhol ochiladi.")
        }
    }

    fun saveTelegramSettings(botToken: String, chatId: String) {
        viewModelScope.launch {
            preferencesStore.saveTelegramConfig(botToken, chatId)
            _snackbarMessage.value = "Telegram bot sozlamalari saqlandi."
        }
    }

    fun createBackupNow() {
        val data = currentData() ?: return
        viewModelScope.launch {
            repository.saveLocalBackupSnapshot(
                data.center,
                data.groups,
                data.students,
                data.tests,
                data.attempts,
                data.payments
            )
            _snackbarMessage.value = "Lokal zaxira nusxasi yangilandi."
        }
    }

    fun resolveConflict(conflictId: Int, strategy: String) {
        viewModelScope.launch {
            repository.resolveLocalConflict(conflictId, strategy)
            _snackbarMessage.value = "Sinxronizatsiya ziddiyati hal qilindi."
        }
    }

    fun generateOmrSheetPdf(context: Context, test: AssessmentTest): File {
        return DocumentImportExportEngine.exportOmrAnswerSheetPdf(context, test)
    }

    fun exportReportFile(context: Context, kind: ReportKind, asExcel: Boolean): File? {
        val data = currentData() ?: return null
        val table = DocumentImportExportEngine.buildReportData(
            kind = kind,
            analyticsList = data.studentAnalytics,
            students = data.students,
            attendance = data.attendance,
            homework = data.homework,
            attempts = data.attempts,
            payments = data.payments,
            rasch = data.selectedRaschAnalysis,
            monthKey = currentMonthKey()
        )
        return if (asExcel) {
            DocumentImportExportEngine.exportReportXlsx(context, table)
        } else {
            DocumentImportExportEngine.exportReportPdf(context, table)
        }
    }

    companion object {
        private const val TAG = "MainViewModel"

        fun todayDate(): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        fun currentMonthKey(): String = SimpleDateFormat("yyyy-MM", Locale.US).format(Date())
        fun newAttemptKey(): String = "att_${UUID.randomUUID().toString().replace("-", "").take(16)}"

        fun isDeviceOnline(context: Context): Boolean {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return true
            val net = cm.activeNetwork ?: return false
            val caps = cm.getNetworkCapabilities(net) ?: return false
            return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        }

        fun computeTeacherKpis(
            teachers: List<TeacherRecord>,
            groups: List<StudyGroup>,
            students: List<StudentRecord>,
            attempts: List<TestAttempt>,
            attendance: List<AttendanceRecord>,
            payments: List<PaymentRecord>,
            currentMonthKey: String
        ): List<TeacherKpiSummary> {
            return teachers.map { teacher ->
                val isClaimed = teacher.isClaimedByTeacher()
                val tGroups = groups.filter { grp ->
                    grp.assignedTeacherId == teacher.id ||
                        grp.id in teacher.assignedGroupIds ||
                        (isClaimed && grp.teacherUid == teacher.teacherUid)
                }
                val tGroupIds = tGroups.map { it.id }.toSet()
                val tStudents = students.filter { st ->
                    st.groupId in tGroupIds || (isClaimed && st.teacherUid == teacher.teacherUid)
                }
                val tStudentIds = tStudents.map { it.id }.toSet()
                val tAttempts = attempts.filter { it.studentId in tStudentIds }
                val tAttendance = attendance.filter { it.studentId in tStudentIds }
                val tPayments = payments.filter { it.studentId in tStudentIds && it.monthKey == currentMonthKey }

                val avgTest = if (tAttempts.isNotEmpty()) tAttempts.map { it.percentage }.average() else 0.0
                val attPct = if (tAttendance.isNotEmpty()) {
                    tAttendance.count {
                        it.statusEnum() == AttendanceStatus.KELDI || it.statusEnum() == AttendanceStatus.KECHIKDI
                    }.toDouble() * 100.0 / tAttendance.size.toDouble()
                } else 0.0

                val paidByStudent = tPayments.groupBy { it.studentId }
                    .mapValues { (_, list) -> list.sumOf { it.paidAmount } }
                val collectedRevenue = tPayments.sumOf { it.paidAmount }
                val debtAmount = tStudents.sumOf { st ->
                    val paid = paidByStudent[st.id] ?: 0.0
                    (st.netMonthlyFee() - paid).coerceAtLeast(0.0)
                }
                val salary = collectedRevenue * (teacher.salaryPercent.coerceIn(0.0, 100.0) / 100.0)

                TeacherKpiSummary(
                    teacher = teacher,
                    groupCount = tGroups.size,
                    studentCount = tStudents.size,
                    averageTestPercent = avgTest,
                    attendancePercent = attPct,
                    collectedRevenue = collectedRevenue,
                    debtAmount = debtAmount,
                    calculatedSalary = salary,
                    isClaimed = isClaimed
                )
            }
        }

        fun registerNetworkMonitor(context: Context, onChanged: (Boolean) -> Unit): () -> Unit {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return {}
            val callback = object : ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: Network) = onChanged(true)
                override fun onLost(network: Network) = onChanged(false)
            }
            cm.registerDefaultNetworkCallback(callback)
            return {
                try { cm.unregisterNetworkCallback(callback) } catch (_: Exception) {}
            }
        }
    }
}
