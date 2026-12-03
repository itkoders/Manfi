package com.example.ui.screens

import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.domain.model.StudentAnalytics
import com.example.domain.model.StudentRecord
import com.example.domain.model.StudyGroup
import com.example.domain.model.TeacherRecord
import com.example.domain.portal.PortalCredentialsGenerator
import com.example.ui.components.CleanCard
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ProgressSparklineChart
import com.example.ui.components.StatusPill
import com.example.ui.components.formatSoum
import com.example.ui.theme.ErrorContainer
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.PrimaryBlue
import com.example.ui.theme.PrimaryContainerBlue
import com.example.ui.theme.SuccessContainer
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.TabularNumberStyle
import com.example.ui.theme.WarningAmber
import com.example.ui.theme.WarningContainer
import com.example.ui.theme.adaptiveSuccessColor
import com.example.ui.viewmodel.MainViewModel
import com.example.ui.viewmodel.SessionData
import java.util.Locale

@Composable
fun StudentsScreen(
    data: SessionData,
    onOpenStudentDetail: (String) -> Unit,
    onSaveStudent: (
        existing: StudentRecord?,
        fullName: String,
        phone: String,
        parentPhone: String,
        group: StudyGroup?,
        subject: String,
        enrolledDate: String,
        monthlyFee: Double,
        discountPercent: Double,
        portalLogin: String,
        portalCode: String
    ) -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var showDialog by remember { mutableStateOf(false) }
    var editingStudent by remember { mutableStateOf<StudentRecord?>(null) }

    val filtered = remember(data.studentAnalytics, searchQuery) {
        if (searchQuery.isBlank()) data.studentAnalytics
        else data.studentAnalytics.filter {
            it.student.fullName.contains(searchQuery, ignoreCase = true) ||
                it.student.groupName.contains(searchQuery, ignoreCase = true) ||
                it.student.subject.contains(searchQuery, ignoreCase = true)
        }
    }

    Scaffold(
        containerColor = Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onBackground,
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    editingStudent = null
                    showDialog = true
                },
                containerColor = PrimaryBlue,
                contentColor = Color.White,
                modifier = Modifier.testTag("add_student_fab")
            ) {
                Icon(Icons.Default.Add, contentDescription = "O'quvchi qo'shish")
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp)
        ) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("O'quvchi, guruh yoki fan bo'yicha qidirish...") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 10.dp)
            )

            if (filtered.isEmpty()) {
                EmptyStateCard(
                    title = "O'quvchilar topilmadi",
                    subtitle = "Yangi o'quvchi qo'shish uchun pastki + tugmasini bosing."
                )
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 88.dp)
                ) {
                    items(filtered, key = { it.student.id }) { item ->
                        val st = item.student
                        CleanCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("student_card_${st.id}"),
                            onClick = { onOpenStudentDetail(st.id) }
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = st.fullName,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        text = "${st.groupName} • ${st.subject}" +
                                            if (st.portalCode.isNotBlank()) " • Kod: ${st.portalCode}" else "",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    StatusPill(
                                        text = String.format(Locale.US, "%.1f ball", item.overallRatingScore),
                                        containerColor = PrimaryContainerBlue,
                                        contentColor = PrimaryBlue
                                    )
                                    IconButton(
                                        onClick = {
                                            editingStudent = st
                                            showDialog = true
                                        }
                                    ) {
                                        Icon(Icons.Default.Edit, contentDescription = "Tahrirlash")
                                    }
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Test: ${String.format(Locale.US, "%.0f%%", item.averageTestPercent)}",
                                    style = MaterialTheme.typography.labelMedium.merge(TabularNumberStyle)
                                )
                                Text(
                                    text = "Davomat: ${String.format(Locale.US, "%.0f%%", item.attendancePercent)}",
                                    style = MaterialTheme.typography.labelMedium.merge(TabularNumberStyle)
                                )
                                Text(
                                    text = if (item.currentMonthDebt > 0) "Qarz: ${formatSoum(item.currentMonthDebt)}" else "To'langan",
                                    style = MaterialTheme.typography.labelMedium.merge(TabularNumberStyle),
                                    color = if (item.currentMonthDebt > 0) MaterialTheme.colorScheme.error else adaptiveSuccessColor()
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showDialog) {
        StudentEditorDialog(
            existing = editingStudent,
            groups = data.groups,
            onDismiss = { showDialog = false },
            onSave = { name, phone, parentPhone, group, subj, date, fee, disc, login, code ->
                onSaveStudent(editingStudent, name, phone, parentPhone, group, subj, date, fee, disc, login, code)
                showDialog = false
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun StudentEditorDialog(
    existing: StudentRecord?,
    groups: List<StudyGroup>,
    onDismiss: () -> Unit,
    onSave: (String, String, String, StudyGroup?, String, String, Double, Double, String, String) -> Unit
) {
    val initialCreds = remember(existing?.id) {
        if (existing != null && existing.portalLogin.isNotBlank() && existing.portalCode.isNotBlank()) {
            existing.portalLogin to existing.portalCode
        } else {
            val gen = PortalCredentialsGenerator.generateForStudent(existing?.fullName.orEmpty())
            gen.login to gen.code
        }
    }

    var fullName by remember { mutableStateOf(existing?.fullName.orEmpty()) }
    var phone by remember { mutableStateOf(existing?.phone.orEmpty()) }
    var parentPhone by remember { mutableStateOf(existing?.parentPhone.orEmpty()) }
    var selectedGroup by remember { mutableStateOf(groups.firstOrNull { it.id == existing?.groupId } ?: groups.firstOrNull()) }
    var subject by remember { mutableStateOf(existing?.subject ?: selectedGroup?.subject.orEmpty()) }
    var enrolledDate by remember { mutableStateOf(existing?.enrolledDate ?: MainViewModel.todayDate()) }
    var monthlyFeeStr by remember { mutableStateOf(existing?.monthlyFee?.toLong()?.toString() ?: "400000") }
    var discountStr by remember { mutableStateOf(existing?.discountPercent?.toInt()?.toString() ?: "0") }
    var groupMenuOpen by remember { mutableStateOf(false) }

    var loginSeed by remember { mutableStateOf((100..998).random()) }
    var portalLogin by remember { mutableStateOf(initialCreds.first) }
    var portalCode by remember { mutableStateOf(initialCreds.second) }
    var customCredsEdited by remember { mutableStateOf(existing != null && existing.portalLogin.isNotBlank()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "Yangi o'quvchi" else "O'quvchini tahrirlash") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = fullName,
                    onValueChange = { nextName ->
                        fullName = nextName
                        if (!customCredsEdited) {
                            val generated = PortalCredentialsGenerator.generateForStudent(nextName, loginSeed)
                            portalLogin = generated.login
                            portalCode = generated.code
                        }
                    },
                    label = { Text("Ism va familiya *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("student_name_input")
                )
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text("Telefon raqami") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = parentPhone,
                    onValueChange = { parentPhone = it },
                    label = { Text("Ota-onasining telefoni") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (groups.isNotEmpty()) {
                    ExposedDropdownMenuBox(
                        expanded = groupMenuOpen,
                        onExpandedChange = { groupMenuOpen = !groupMenuOpen }
                    ) {
                        OutlinedTextField(
                            value = selectedGroup?.name ?: "Guruh tanlang",
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Guruh") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = groupMenuOpen) },
                            modifier = Modifier
                                .menuAnchor(MenuAnchorType.PrimaryNotEditable, enabled = true)
                                .fillMaxWidth()
                        )
                        ExposedDropdownMenu(
                            expanded = groupMenuOpen,
                            onDismissRequest = { groupMenuOpen = false }
                        ) {
                            groups.forEach { g ->
                                DropdownMenuItem(
                                    text = { Text("${g.name} (${g.subject})") },
                                    onClick = {
                                        selectedGroup = g
                                        if (subject.isBlank()) subject = g.subject
                                        groupMenuOpen = false
                                    }
                                )
                            }
                        }
                    }
                }
                OutlinedTextField(
                    value = subject,
                    onValueChange = { subject = it },
                    label = { Text("Fan") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = enrolledDate,
                    onValueChange = { enrolledDate = it },
                    label = { Text("Qabul qilingan sana (YYYY-MM-DD)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = monthlyFeeStr,
                        onValueChange = { monthlyFeeStr = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Oylik to'lov (so'm)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1.4f)
                    )
                    OutlinedTextField(
                        value = discountStr,
                        onValueChange = { discountStr = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Chegirma %") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Ota-ona kabineti login va kodi",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                    IconButton(
                        onClick = {
                            loginSeed = (100..998).random()
                            val regenerated = PortalCredentialsGenerator.generateForStudent(fullName, loginSeed)
                            portalLogin = regenerated.login
                            portalCode = regenerated.code
                            customCredsEdited = true
                        }
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = "Login va kodni yangilash")
                    }
                }
                OutlinedTextField(
                    value = portalLogin,
                    onValueChange = {
                        portalLogin = it
                        customCredsEdited = true
                    },
                    label = { Text("Kabinet logini (ism-familiya asosida)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("student_portal_login_input")
                )
                OutlinedTextField(
                    value = portalCode,
                    onValueChange = {
                        portalCode = it
                        customCredsEdited = true
                    },
                    label = { Text("Kirish kodi (ota-ona uchun)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("student_portal_code_input")
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onSave(
                        fullName,
                        phone,
                        parentPhone,
                        selectedGroup,
                        subject,
                        enrolledDate,
                        monthlyFeeStr.toDoubleOrNull() ?: 0.0,
                        discountStr.toDoubleOrNull() ?: 0.0,
                        portalLogin,
                        portalCode
                    )
                },
                modifier = Modifier.testTag("student_save_button")
            ) {
                Text("Saqlash")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Bekor qilish") }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StudentDetailScreen(
    analytics: StudentAnalytics,
    data: SessionData,
    onDelete: (String) -> Unit,
    onRegeneratePortalCode: (StudentRecord) -> Unit,
    onPreviewParentPortal: (StudentAnalytics) -> Unit,
    onBuildInviteText: (StudentRecord) -> String,
    onShowMessage: (String) -> Unit
) {
    val st = analytics.student
    val stuAttempts = data.attempts.filter { it.studentId == st.id }
    val stuAttendance = data.attendance.filter { it.studentId == st.id }
    val stuHomework = data.homework.filter { it.studentId == st.id }
    val stuPayments = data.payments.filter { it.studentId == st.id }
    val clipboardManager = LocalClipboardManager.current
    val context = LocalContext.current

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Identity & Summary
        item {
            CleanCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(st.fullName, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                        Text("${st.groupName} • ${st.subject}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.height(4.dp))
                        Text("Qabul sanasi: ${st.enrolledDate}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    IconButton(onClick = { onDelete(st.id) }) {
                        Icon(Icons.Default.Delete, contentDescription = "O'chirish", tint = MaterialTheme.colorScheme.error)
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Phone, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(4.dp))
                        Text(st.phone.ifBlank { "—" }, style = MaterialTheme.typography.bodySmall)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Person, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(4.dp))
                        Text("Ota-ona: ${st.parentPhone.ifBlank { "—" }}", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }

        // Ota-ona kabineti kirish kodi va ulashish kartochkasi
        item {
            CleanCard(
                modifier = Modifier.fillMaxWidth(),
                accentGlow = PrimaryBlue
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Key, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Ota-ona kabineti kirishi", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                    StatusPill(
                        text = if (data.center.parentPortalEnabled) "Faol" else "O'chirilgan",
                        containerColor = if (data.center.parentPortalEnabled) SuccessContainer else WarningContainer,
                        contentColor = if (data.center.parentPortalEnabled) SuccessGreen else WarningAmber
                    )
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Login: ${st.portalLogin.ifBlank { "Yaratilmoqda..." }}",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "Kirish kodi: ${st.portalCode.ifBlank { "Yaratilmoqda..." }}",
                    style = MaterialTheme.typography.titleMedium.merge(TabularNumberStyle),
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(10.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            if (st.portalLogin.isNotBlank() && st.portalCode.isNotBlank()) {
                                clipboardManager.setText(
                                    AnnotatedString("Login: ${st.portalLogin}\nKirish kodi: ${st.portalCode}")
                                )
                                onShowMessage("Login va kirish kodi nusxalandi.")
                            }
                        },
                        modifier = Modifier.testTag("copy_portal_creds_button")
                    ) {
                        Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Nusxalash")
                    }
                    Button(
                        onClick = {
                            val inviteText = onBuildInviteText(st)
                            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_TEXT, inviteText)
                            }
                            context.startActivity(Intent.createChooser(sendIntent, "Ota-onaga yuborish"))
                        },
                        modifier = Modifier.testTag("share_portal_creds_button")
                    ) {
                        Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Ota-onaga yuborish")
                    }
                    OutlinedButton(
                        onClick = { onRegeneratePortalCode(st) },
                        modifier = Modifier.testTag("regenerate_portal_code_button")
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Yangi kod")
                    }
                    OutlinedButton(
                        onClick = { onPreviewParentPortal(analytics) },
                        modifier = Modifier.testTag("preview_parent_portal_button")
                    ) {
                        Icon(Icons.Default.Visibility, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Kabinetni ko'rish")
                    }
                }
            }
        }

        // Academic + Rasch + Rating Breakdown
        item {
            CleanCard(modifier = Modifier.fillMaxWidth()) {
                Text("Yagona baholash va Rasch ko'rsatkichlari", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(10.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    ProfileMetricBox("Umumiy reyting", String.format(Locale.US, "%.1f", analytics.overallRatingScore))
                    ProfileMetricBox("Test o'rtacha", String.format(Locale.US, "%.1f%%", analytics.averageTestPercent))
                    ProfileMetricBox(
                        "Rasch Theta",
                        analytics.raschTheta?.let { String.format(Locale.US, "%.2f", it) } ?: "—"
                    )
                }
                Spacer(Modifier.height(10.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    ProfileMetricBox("Davomat", String.format(Locale.US, "%.0f%%", analytics.attendancePercent))
                    ProfileMetricBox("Vazifa", String.format(Locale.US, "%.0f%%", analytics.homeworkCompletionPercent))
                    ProfileMetricBox("Tayyorgarlik", String.format(Locale.US, "%.0f/100", analytics.averageReadinessScore))
                }
                Spacer(Modifier.height(8.dp))
                StatusPill(
                    text = "Rasch bilim darajasi: ${analytics.raschLevelUz}",
                    containerColor = PrimaryContainerBlue,
                    contentColor = PrimaryBlue
                )
            }
        }

        // O'zlashtirish dinamikasi (Progress Chart)
        item {
            CleanCard(modifier = Modifier.fillMaxWidth()) {
                Text("O'zlashtirish dinamikasi (test natijalari)", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                val scores = stuAttempts.sortedBy { it.submittedAtEpoch }.map { it.percentage }
                if (scores.isEmpty()) {
                    Text("Hozircha test topshiriqlari mavjud emas.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    ProgressSparklineChart(values = scores)
                }
            }
        }

        // To'lov va Qarzdorlik
        item {
            CleanCard(modifier = Modifier.fillMaxWidth()) {
                Text("Oylik to'lovlar va qarzdorlik", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(6.dp))
                Text("Belgilangan oylik to'lov: ${formatSoum(analytics.currentMonthDue)}", style = MaterialTheme.typography.bodyMedium)
                Text("To'langan summa: ${formatSoum(analytics.currentMonthPaid)}", style = MaterialTheme.typography.bodyMedium, color = adaptiveSuccessColor())
                Text(
                    text = "Qolgan qarzdorlik: ${formatSoum(analytics.currentMonthDebt)}",
                    style = MaterialTheme.typography.titleSmall,
                    color = if (analytics.currentMonthDebt > 0) MaterialTheme.colorScheme.error else adaptiveSuccessColor()
                )
                if (stuPayments.isNotEmpty()) {
                    Spacer(Modifier.height(6.dp))
                    stuPayments.take(4).forEach { p ->
                        Text(
                            text = "• ${p.paymentDate}: ${formatSoum(p.paidAmount)} (${p.typeEnum().labelUz})",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Xatolar tahlili & Test natijalari
        item {
            CleanCard(modifier = Modifier.fillMaxWidth()) {
                Text("Test natijalari va xatolar tahlili", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(6.dp))
                if (stuAttempts.isEmpty()) {
                    Text("Test natijalari hali yo'q.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    stuAttempts.take(6).forEach { a ->
                        val wrongStr = if (a.wrongQuestions.isEmpty()) "Xato yo'q" else "Xato savollar: ${a.wrongQuestions.joinToString(", ")}"
                        Column(modifier = Modifier.padding(vertical = 4.dp)) {
                            Text(
                                text = "${a.testTitle} (${a.modeEnum().labelUz}) — ${a.correctCount}/${a.correctCount + a.wrongCount} (${String.format(Locale.US, "%.1f%%", a.percentage)})",
                                style = MaterialTheme.typography.labelMedium
                            )
                            Text(wrongStr, style = MaterialTheme.typography.bodySmall, color = if (a.wrongQuestions.isEmpty()) adaptiveSuccessColor() else MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        }

        // Davomat tarixi & Uy vazifalari
        item {
            CleanCard(modifier = Modifier.fillMaxWidth()) {
                Text("Davomat va uy vazifalari tarixi", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Keldi: ${analytics.presentCount} | Kechikdi: ${analytics.lateCount} | Kelmadi: ${analytics.absentCount} | Sababli: ${analytics.excusedCount}",
                    style = MaterialTheme.typography.bodySmall
                )
                Spacer(Modifier.height(6.dp))
                stuAttendance.take(5).forEach { att ->
                    Text("• ${att.date}: ${att.statusEnum().labelUz}", style = MaterialTheme.typography.bodySmall)
                }
                if (stuHomework.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    Text("Oxirgi uy vazifalari:", style = MaterialTheme.typography.labelMedium)
                    stuHomework.take(4).forEach { hw ->
                        Text(
                            text = "• ${hw.assignedDate} — ${hw.title}: ${hw.statusEnum().labelUz} (${hw.readinessScore}/100)",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ProfileMetricBox(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.titleMedium.merge(TabularNumberStyle), fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun GroupsScreen(
    data: SessionData,
    onSaveGroup: (StudyGroup?, String, String, String, String, String, TeacherRecord?) -> Unit
) {
    var showDialog by remember { mutableStateOf(false) }
    var editingGroup by remember { mutableStateOf<StudyGroup?>(null) }

    Scaffold(
        containerColor = Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onBackground,
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    editingGroup = null
                    showDialog = true
                },
                containerColor = PrimaryBlue,
                contentColor = Color.White,
                modifier = Modifier.testTag("add_group_fab")
            ) {
                Icon(Icons.Default.Add, contentDescription = "Guruh qo'shish")
            }
        }
    ) { padding ->
        if (data.groups.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize().padding(padding).padding(16.dp)) {
                EmptyStateCard(
                    title = "Guruhlar mavjud emas",
                    subtitle = "Yangi o'quv guruhini yaratish uchun + tugmasini bosing."
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentPadding = PaddingValues(16.dp, 16.dp, 16.dp, 88.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(data.groups, key = { it.id }) { group ->
                    val groupAnalytics = data.studentAnalytics.filter { it.student.groupId == group.id }
                    val avgScore = if (groupAnalytics.isNotEmpty()) groupAnalytics.map { it.overallRatingScore }.average() else 0.0
                    val avgTest = if (groupAnalytics.isNotEmpty()) groupAnalytics.map { it.averageTestPercent }.average() else 0.0

                    CleanCard(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(group.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text("Fan: ${group.subject} • O'qituvchi: ${group.teacherName}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                            }
                            IconButton(onClick = {
                                editingGroup = group
                                showDialog = true
                            }) {
                                Icon(Icons.Default.Edit, contentDescription = "Tahrirlash")
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Schedule, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(Modifier.width(4.dp))
                            Text("${group.scheduleDays} • ${group.lessonTime}", style = MaterialTheme.typography.bodySmall)
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            StatusPill(
                                text = "O'quvchilar: ${groupAnalytics.size} ta",
                                containerColor = PrimaryContainerBlue,
                                contentColor = PrimaryBlue
                            )
                            StatusPill(
                                text = "Test: ${String.format(Locale.US, "%.1f%%", avgTest)}",
                                containerColor = SuccessContainer,
                                contentColor = SuccessGreen
                            )
                            StatusPill(
                                text = "Reyting: ${String.format(Locale.US, "%.1f", avgScore)}",
                                containerColor = WarningContainer,
                                contentColor = WarningAmber
                            )
                        }
                        if (groupAnalytics.isNotEmpty()) {
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = "O'quvchilar: ${groupAnalytics.joinToString(", ") { it.student.fullName }}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }

    if (showDialog) {
        GroupEditorDialog(
            existing = editingGroup,
            defaultTeacher = data.profile.displayName,
            teachers = if (data.isAdmin) data.teachers else emptyList(),
            onDismiss = { showDialog = false },
            onSave = { name, subj, teacherName, days, time, assignedTeacher ->
                onSaveGroup(editingGroup, name, subj, teacherName, days, time, assignedTeacher)
                showDialog = false
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun GroupEditorDialog(
    existing: StudyGroup?,
    defaultTeacher: String,
    teachers: List<TeacherRecord>,
    onDismiss: () -> Unit,
    onSave: (String, String, String, String, String, TeacherRecord?) -> Unit
) {
    var name by remember { mutableStateOf(existing?.name.orEmpty()) }
    var subject by remember { mutableStateOf(existing?.subject.orEmpty()) }
    var selectedTeacher by remember {
        mutableStateOf(teachers.firstOrNull { it.id == existing?.assignedTeacherId })
    }
    var teacherName by remember { mutableStateOf(existing?.teacherName ?: selectedTeacher?.fullName ?: defaultTeacher) }
    var teacherMenuOpen by remember { mutableStateOf(false) }
    var scheduleDays by remember { mutableStateOf(existing?.scheduleDays ?: "Du-Chor-Ju") }
    var lessonTime by remember { mutableStateOf(existing?.lessonTime ?: "15:00") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "Yangi guruh" else "Guruhni tahrirlash") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Guruh nomi *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = subject, onValueChange = { subject = it }, label = { Text("Fan *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                if (teachers.isNotEmpty()) {
                    ExposedDropdownMenuBox(
                        expanded = teacherMenuOpen,
                        onExpandedChange = { teacherMenuOpen = !teacherMenuOpen }
                    ) {
                        OutlinedTextField(
                            value = selectedTeacher?.fullName ?: "O'qituvchi tanlash (ixtiyoriy)",
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Biriktirilgan o'qituvchi") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = teacherMenuOpen) },
                            modifier = Modifier
                                .menuAnchor(MenuAnchorType.PrimaryNotEditable, enabled = true)
                                .fillMaxWidth()
                        )
                        ExposedDropdownMenu(
                            expanded = teacherMenuOpen,
                            onDismissRequest = { teacherMenuOpen = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("Boshqaruvchi (Admin / Qo'lda)") },
                                onClick = {
                                    selectedTeacher = null
                                    teacherMenuOpen = false
                                }
                            )
                            teachers.forEach { t ->
                                DropdownMenuItem(
                                    text = { Text("${t.fullName} (${t.subject})") },
                                    onClick = {
                                        selectedTeacher = t
                                        teacherName = t.fullName
                                        if (subject.isBlank()) subject = t.subject
                                        teacherMenuOpen = false
                                    }
                                )
                            }
                        }
                    }
                }
                OutlinedTextField(value = teacherName, onValueChange = { teacherName = it }, label = { Text("O'qituvchi ismi") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = scheduleDays, onValueChange = { scheduleDays = it }, label = { Text("Dars kunlari") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = lessonTime, onValueChange = { lessonTime = it }, label = { Text("Dars vaqti") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(name, subject, teacherName, scheduleDays, lessonTime, selectedTeacher) }) {
                Text("Saqlash")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Bekor qilish") } }
    )
}
