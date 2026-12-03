package com.example.ui.screens

import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.domain.model.StudyGroup
import com.example.domain.model.TeacherKpiSummary
import com.example.domain.model.TeacherRecord
import com.example.domain.portal.PortalCredentialsGenerator
import com.example.ui.components.CleanCard
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.StatusPill
import com.example.ui.components.formatSoum
import com.example.ui.components.softNeumorphic
import com.example.ui.theme.ErrorContainer
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.FrostCyanGlow
import com.example.ui.theme.PrimaryBlue
import com.example.ui.theme.PrimaryBlueDark
import com.example.ui.theme.PrimaryContainerBlue
import com.example.ui.theme.SecondarySky
import com.example.ui.theme.SuccessContainer
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.TabularNumberStyle
import com.example.ui.theme.WarningAmber
import com.example.ui.theme.WarningContainer
import com.example.ui.viewmodel.SessionData
import java.util.Locale

private enum class AdminSectionTab(val labelUz: String) {
    TEACHERS("O'qituvchilar"),
    KPI_PAYROLL("KPI va Oylik"),
    SUPERVISION("Nazorat va E'lon")
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdminPanelScreen(
    data: SessionData,
    onSaveTeacher: (
        existing: TeacherRecord?,
        fullName: String,
        phone: String,
        subject: String,
        salaryPercent: Double,
        canManageStudents: Boolean,
        canManageTests: Boolean,
        canManagePayments: Boolean,
        assignedGroupIds: List<String>,
        customLogin: String,
        customCode: String
    ) -> Unit,
    onRegenerateTeacherCode: (TeacherRecord) -> Unit,
    onToggleTeacherActive: (TeacherRecord, Boolean) -> Unit,
    onDeleteTeacher: (TeacherRecord) -> Unit,
    onSendBroadcast: (title: String, message: String) -> Unit,
    onBuildInviteText: (TeacherRecord) -> String,
    onUpdateAdminCode: (String) -> Unit = {},
    onShowMessage: (String) -> Unit
) {
    if (!data.isAdmin) {
        Box(modifier = Modifier.fillMaxSize().padding(16.dp), contentAlignment = Alignment.Center) {
            EmptyStateCard(
                title = "Faqat administrator uchun",
                subtitle = "Ushbu bo'lim faqat markaz rahbari (administrator) tomonidan boshqariladi."
            )
        }
        return
    }

    var selectedTab by remember { mutableStateOf(AdminSectionTab.TEACHERS) }
    var showEditorDialog by remember { mutableStateOf(false) }
    var editingTeacher by remember { mutableStateOf<TeacherRecord?>(null) }
    var deleteConfirmTeacher by remember { mutableStateOf<TeacherRecord?>(null) }
    var selectedFilterTeacherId by remember { mutableStateOf<String?>(null) }
    var broadcastTitle by remember { mutableStateOf("") }
    var broadcastMessage by remember { mutableStateOf("") }
    var newAdminCode by remember { mutableStateOf("") }
    var showAdminCode by remember { mutableStateOf(false) }

    val clipboardManager = LocalClipboardManager.current
    val context = LocalContext.current

    val activeClaimedCount = data.teachers.count { it.active && it.isClaimedByTeacher() }
    val pendingCount = data.teachers.count { it.active && !it.isClaimedByTeacher() }
    val totalPayroll = data.teacherKpis.sumOf { it.calculatedSalary }
    val totalRevenue = data.payments.sumOf { it.paidAmount }

    Scaffold(
        containerColor = Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onBackground,
        floatingActionButton = {
            if (selectedTab == AdminSectionTab.TEACHERS) {
                FloatingActionButton(
                    onClick = {
                        editingTeacher = null
                        showEditorDialog = true
                    },
                    containerColor = PrimaryBlue,
                    contentColor = Color.White,
                    modifier = Modifier.testTag("admin_add_teacher_fab")
                ) {
                    Icon(Icons.Default.PersonAdd, contentDescription = "O'qituvchi qo'shish")
                }
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(16.dp, 12.dp, 16.dp, 88.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Admin Hero Summary
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .softNeumorphic(cornerRadius = 22.dp, accentGlow = FrostCyanGlow)
                        .clip(RoundedCornerShape(22.dp))
                        .background(
                            Brush.linearGradient(
                                listOf(PrimaryBlueDark, PrimaryBlue, SecondarySky)
                            )
                        )
                        .padding(18.dp)
                ) {
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Default.AdminPanelSettings,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(26.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Administrator Boshqaruv Paneli",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "${data.center.name} • O'qituvchilarga login va kirish kodi berish",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White.copy(alpha = 0.88f)
                                )
                            }
                        }
                        Spacer(Modifier.height(14.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            AdminHeroMetric("O'qituvchilar", "${data.teachers.size} ta")
                            AdminHeroMetric("Ulangan / Kutish", "$activeClaimedCount / $pendingCount")
                            AdminHeroMetric("Guruh / O'quvchi", "${data.groups.size} / ${data.students.size}")
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            AdminHeroMetric("Jami tushum", formatSoum(totalRevenue))
                            AdminHeroMetric("Ustozlar oyligi", formatSoum(totalPayroll))
                        }
                    }
                }
            }

            // Section Filter Chips
            item {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    AdminSectionTab.entries.forEach { tab ->
                        FilterChip(
                            selected = selectedTab == tab,
                            onClick = { selectedTab = tab },
                            label = { Text(tab.labelUz) },
                            modifier = Modifier.testTag("admin_tab_${tab.name}")
                        )
                    }
                }
            }

            when (selectedTab) {
                AdminSectionTab.TEACHERS -> {
                    item {
                        CleanCard(modifier = Modifier.fillMaxWidth(), accentGlow = PrimaryBlue) {
                            val hasAdminCode = data.center.adminCodeHash.isNotBlank()
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                    Icon(Icons.Default.Key, contentDescription = null, tint = PrimaryBlue)
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = "Admin kirish kodi",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                StatusPill(
                                    text = if (hasAdminCode) "Faol (himoyalangan)" else "O'rnatilmagan",
                                    containerColor = if (hasAdminCode) SuccessContainer else WarningContainer,
                                    contentColor = if (hasAdminCode) SuccessGreen else WarningAmber
                                )
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = "Administrator paneliga kod orqali kirish kalitini shu yerdan istalgan vaqt o'zgartira olasiz (kamida 4 ta belgi).",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.height(10.dp))
                            OutlinedTextField(
                                value = newAdminCode,
                                onValueChange = { newAdminCode = it },
                                label = { Text("Yangi Admin kodi") },
                                placeholder = { Text("Masalan: quvonchbek2011") },
                                leadingIcon = { Icon(Icons.Default.Key, contentDescription = null) },
                                trailingIcon = {
                                    IconButton(onClick = { showAdminCode = !showAdminCode }) {
                                        Icon(
                                            imageVector = if (showAdminCode) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                            contentDescription = if (showAdminCode) "Kodni yashirish" else "Kodni ko'rsatish"
                                        )
                                    }
                                },
                                visualTransformation = if (showAdminCode) VisualTransformation.None else PasswordVisualTransformation(),
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("admin_new_code_input")
                            )
                            Spacer(Modifier.height(10.dp))
                            Button(
                                onClick = {
                                    val clean = newAdminCode.trim()
                                    if (clean.length < 4) {
                                        onShowMessage("Admin kodi kamida 4 ta belgidan iborat bo'lishi kerak.")
                                    } else {
                                        onUpdateAdminCode(clean)
                                        newAdminCode = ""
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("admin_save_code_button")
                            ) {
                                Text("Yangi kodni saqlash")
                            }
                        }
                    }

                    item {
                        CleanCard(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "O'qituvchilar va kirish kodlari",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "Har bir o'qituvchiga alohida login, kirish kodi, guruhlar va huquqlar bering.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Button(
                                    onClick = {
                                        editingTeacher = null
                                        showEditorDialog = true
                                    },
                                    modifier = Modifier.testTag("admin_add_teacher_btn")
                                ) {
                                    Icon(Icons.Default.PersonAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Qo'shish")
                                }
                            }
                        }
                    }

                    if (data.teachers.isEmpty()) {
                        item {
                            EmptyStateCard(
                                title = "O'qituvchilar hali qo'shilmagan",
                                subtitle = "\"Qo'shish\" tugmasini bosing — avtomatik login va kirish kodi yaratiladi. O'qituvchi kirish oynasida shu kod bilan o'z paneliga kiradi."
                            )
                        }
                    } else {
                        items(data.teachers, key = { it.id }) { teacher ->
                            val assignedGroups = data.groups.filter {
                                it.assignedTeacherId == teacher.id || it.id in teacher.assignedGroupIds
                            }
                            TeacherAdminCard(
                                teacher = teacher,
                                assignedGroups = assignedGroups,
                                onCopyCreds = {
                                    clipboardManager.setText(
                                        AnnotatedString("Login: ${teacher.portalLogin}\nKirish kodi: ${teacher.portalCode}")
                                    )
                                    onShowMessage("Login va kirish kodi nusxalandi.")
                                },
                                onShareInvite = {
                                    val text = onBuildInviteText(teacher)
                                    val intent = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_TEXT, text)
                                    }
                                    context.startActivity(Intent.createChooser(intent, "O'qituvchiga yuborish"))
                                },
                                onRegenerateCode = { onRegenerateTeacherCode(teacher) },
                                onEdit = {
                                    editingTeacher = teacher
                                    showEditorDialog = true
                                },
                                onToggleActive = { active -> onToggleTeacherActive(teacher, active) },
                                onDelete = { deleteConfirmTeacher = teacher }
                            )
                        }
                    }
                }

                AdminSectionTab.KPI_PAYROLL -> {
                    item {
                        CleanCard(modifier = Modifier.fillMaxWidth()) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Payments, contentDescription = null, tint = PrimaryBlue)
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = "Oylik ish haqi va KPI hisob-kitobi",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = "Har bir o'qituvchining biriktirilgan guruhlaridan yig'ilgan oylik tushum asosida belgilangan foiz (%) bo'yicha ish haqi avtomatik hisoblanadi.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.height(10.dp))
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Column {
                                    Text("Jami tushum", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(formatSoum(totalRevenue), style = MaterialTheme.typography.titleMedium.merge(TabularNumberStyle), fontWeight = FontWeight.Bold)
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text("Ustozlar oyligi", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(formatSoum(totalPayroll), style = MaterialTheme.typography.titleMedium.merge(TabularNumberStyle), fontWeight = FontWeight.Bold, color = SuccessGreen)
                                }
                            }
                        }
                    }

                    if (data.teacherKpis.isEmpty()) {
                        item {
                            EmptyStateCard(
                                title = "KPI ma'lumotlari mavjud emas",
                                subtitle = "Avval o'qituvchi qo'shing va unga guruhlarni biriktiring."
                            )
                        }
                    } else {
                        items(data.teacherKpis, key = { it.teacher.id }) { kpi ->
                            TeacherKpiCard(kpi = kpi)
                        }
                    }
                }

                AdminSectionTab.SUPERVISION -> {
                    item {
                        CleanCard(modifier = Modifier.fillMaxWidth(), accentGlow = PrimaryBlue) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Campaign, contentDescription = null, tint = PrimaryBlue)
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = "Markaz bo'ylab e'lon yuborish",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = "Yuborilgan e'lon barcha o'qituvchilarning xabarlar bo'limi va Android bildirishnomalariga boradi.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.height(10.dp))
                            OutlinedTextField(
                                value = broadcastTitle,
                                onValueChange = { broadcastTitle = it },
                                label = { Text("E'lon sarlavhasi") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth().testTag("admin_broadcast_title")
                            )
                            Spacer(Modifier.height(8.dp))
                            OutlinedTextField(
                                value = broadcastMessage,
                                onValueChange = { broadcastMessage = it },
                                label = { Text("E'lon matni") },
                                minLines = 2,
                                maxLines = 4,
                                modifier = Modifier.fillMaxWidth().testTag("admin_broadcast_message")
                            )
                            Spacer(Modifier.height(10.dp))
                            Button(
                                onClick = {
                                    onSendBroadcast(broadcastTitle, broadcastMessage)
                                    broadcastTitle = ""
                                    broadcastMessage = ""
                                },
                                modifier = Modifier.fillMaxWidth().testTag("admin_send_broadcast_btn")
                            ) {
                                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text("Barchaga e'lon yuborish")
                            }
                        }
                    }

                    item {
                        CleanCard(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = "O'qituvchilar bo'yicha nazorat",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(Modifier.height(8.dp))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                FilterChip(
                                    selected = selectedFilterTeacherId == null,
                                    onClick = { selectedFilterTeacherId = null },
                                    label = { Text("Barchasi (${data.groups.size})") }
                                )
                                data.teachers.forEach { t ->
                                    FilterChip(
                                        selected = selectedFilterTeacherId == t.id,
                                        onClick = { selectedFilterTeacherId = t.id },
                                        label = { Text(t.fullName) }
                                    )
                                }
                            }
                        }
                    }

                    val filteredGroups = if (selectedFilterTeacherId == null) {
                        data.groups
                    } else {
                        val target = data.teachers.firstOrNull { it.id == selectedFilterTeacherId }
                        data.groups.filter { grp ->
                            grp.assignedTeacherId == selectedFilterTeacherId ||
                                (target != null && (grp.id in target.assignedGroupIds || (target.isClaimedByTeacher() && grp.teacherUid == target.teacherUid)))
                        }
                    }

                    items(filteredGroups, key = { it.id }) { grp ->
                        val grpStudents = data.studentAnalytics.filter { it.student.groupId == grp.id }
                        val grpDebt = grpStudents.sumOf { it.currentMonthDebt }
                        val grpAvg = if (grpStudents.isNotEmpty()) grpStudents.map { it.overallRatingScore }.average() else 0.0
                        CleanCard(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(grp.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    Text(
                                        text = "Ustoz: ${grp.teacherName} • ${grp.subject}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                StatusPill(
                                    text = "${grpStudents.size} o'quvchi",
                                    containerColor = PrimaryContainerBlue,
                                    contentColor = PrimaryBlue
                                )
                            }
                            Spacer(Modifier.height(6.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "O'rtacha reyting: ${String.format(Locale.US, "%.1f ball", grpAvg)}",
                                    style = MaterialTheme.typography.bodySmall
                                )
                                Text(
                                    text = if (grpDebt > 0) "Qarz: ${formatSoum(grpDebt)}" else "Qarzdorlik yo'q",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (grpDebt > 0) ErrorRed else SuccessGreen
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showEditorDialog) {
        ManagedTeacherEditorDialog(
            existing = editingTeacher,
            allGroups = data.groups,
            onDismiss = { showEditorDialog = false },
            onSave = { name, phone, subject, salary, canStu, canTest, canPay, groupIds, login, code ->
                onSaveTeacher(
                    editingTeacher,
                    name,
                    phone,
                    subject,
                    salary,
                    canStu,
                    canTest,
                    canPay,
                    groupIds,
                    login,
                    code
                )
                showEditorDialog = false
            }
        )
    }

    deleteConfirmTeacher?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteConfirmTeacher = null },
            title = { Text("O'qituvchini o'chirish") },
            text = {
                Text("${target.fullName} ro'yxatdan o'chiriladi va uning kirish kodi (${target.portalCode}) darhol bekor qilinadi. Davom etasizmi?")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteTeacher(target)
                        deleteConfirmTeacher = null
                    }
                ) {
                    Text("O'chirish", color = ErrorRed)
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteConfirmTeacher = null }) {
                    Text("Bekor qilish")
                }
            }
        )
    }
}

@Composable
private fun AdminHeroMetric(label: String, value: String) {
    Column {
        Text(label, style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.82f))
        Text(value, style = MaterialTheme.typography.titleSmall.merge(TabularNumberStyle), color = Color.White, fontWeight = FontWeight.Bold)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TeacherAdminCard(
    teacher: TeacherRecord,
    assignedGroups: List<StudyGroup>,
    onCopyCreds: () -> Unit,
    onShareInvite: () -> Unit,
    onRegenerateCode: () -> Unit,
    onEdit: () -> Unit,
    onToggleActive: (Boolean) -> Unit,
    onDelete: () -> Unit
) {
    val isClaimed = teacher.isClaimedByTeacher()
    val statusText = when {
        !teacher.active -> "Bloklangan"
        isClaimed -> "Ulangan"
        else -> "Kod kutilmoqda"
    }
    val statusBg = when {
        !teacher.active -> ErrorContainer
        isClaimed -> SuccessContainer
        else -> WarningContainer
    }
    val statusFg = when {
        !teacher.active -> ErrorRed
        isClaimed -> SuccessGreen
        else -> WarningAmber
    }

    CleanCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("admin_teacher_card_${teacher.id}"),
        accentGlow = if (teacher.active) PrimaryBlue else ErrorRed
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(teacher.fullName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(
                    text = "${teacher.subject} • Ulush: ${teacher.salaryPercent.toInt()}%" +
                        if (teacher.phone.isNotBlank()) " • ${teacher.phone}" else "",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (teacher.email.isNotBlank()) {
                    Text(
                        text = "Email: ${teacher.email}",
                        style = MaterialTheme.typography.labelSmall,
                        color = PrimaryBlue
                    )
                }
            }
            StatusPill(text = statusText, containerColor = statusBg, contentColor = statusFg)
        }

        Spacer(Modifier.height(10.dp))

        // Login & Access Code Box
        Surface(
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.Key, contentDescription = null, tint = PrimaryBlue, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Login: ${teacher.portalLogin.ifBlank { "—" }}",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Kirish kodi: ${teacher.portalCode.ifBlank { "—" }}",
                        style = MaterialTheme.typography.titleMedium.merge(TabularNumberStyle),
                        color = PrimaryBlue,
                        fontWeight = FontWeight.Bold
                    )
                }
                IconButton(onClick = onCopyCreds) {
                    Icon(Icons.Default.ContentCopy, contentDescription = "Nusxalash", tint = PrimaryBlue)
                }
                IconButton(onClick = onShareInvite) {
                    Icon(Icons.Default.Share, contentDescription = "Ulashish", tint = PrimaryBlue)
                }
            }
        }

        Spacer(Modifier.height(8.dp))

        // Assigned groups & permissions pills
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            StatusPill(
                text = if (teacher.canManageStudents) "O'quvchi: Ha" else "O'quvchi: Yo'q",
                containerColor = if (teacher.canManageStudents) SuccessContainer else WarningContainer,
                contentColor = if (teacher.canManageStudents) SuccessGreen else WarningAmber
            )
            StatusPill(
                text = if (teacher.canManageTests) "Test: Ha" else "Test: Yo'q",
                containerColor = if (teacher.canManageTests) SuccessContainer else WarningContainer,
                contentColor = if (teacher.canManageTests) SuccessGreen else WarningAmber
            )
            StatusPill(
                text = if (teacher.canManagePayments) "To'lov: Ha" else "To'lov: Faqat Admin",
                containerColor = if (teacher.canManagePayments) SuccessContainer else PrimaryContainerBlue,
                contentColor = if (teacher.canManagePayments) SuccessGreen else PrimaryBlue
            )
            assignedGroups.forEach { grp ->
                StatusPill(
                    text = grp.name,
                    containerColor = PrimaryContainerBlue,
                    contentColor = PrimaryBlue
                )
            }
        }

        Spacer(Modifier.height(10.dp))
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
        Spacer(Modifier.height(6.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Faol kirish", style = MaterialTheme.typography.labelMedium)
                Spacer(Modifier.width(6.dp))
                Switch(checked = teacher.active, onCheckedChange = onToggleActive)
            }
            Row {
                OutlinedButton(onClick = onRegenerateCode) {
                    Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Yangi kod")
                }
                IconButton(onClick = onEdit) {
                    Icon(Icons.Default.Edit, contentDescription = "Tahrirlash")
                }
                IconButton(onClick = onDelete) {
                    Icon(Icons.Default.Delete, contentDescription = "O'chirish", tint = ErrorRed)
                }
            }
        }
    }
}

@Composable
private fun TeacherKpiCard(kpi: TeacherKpiSummary) {
    val t = kpi.teacher
    CleanCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(t.fullName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text("${t.subject} • ${kpi.groupCount} guruh • ${kpi.studentCount} o'quvchi", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            StatusPill(
                text = "Ulush ${t.salaryPercent.toInt()}%",
                containerColor = PrimaryContainerBlue,
                contentColor = PrimaryBlue
            )
        }
        Spacer(Modifier.height(10.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Column {
                Text("Test o'rtacha", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(String.format(Locale.US, "%.1f%%", kpi.averageTestPercent), style = MaterialTheme.typography.titleSmall.merge(TabularNumberStyle), fontWeight = FontWeight.Bold)
            }
            Column {
                Text("Davomat", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(String.format(Locale.US, "%.0f%%", kpi.attendancePercent), style = MaterialTheme.typography.titleSmall.merge(TabularNumberStyle), fontWeight = FontWeight.Bold)
            }
            Column(horizontalAlignment = Alignment.End) {
                Text("Yig'ilgan tushum", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(formatSoum(kpi.collectedRevenue), style = MaterialTheme.typography.titleSmall.merge(TabularNumberStyle), fontWeight = FontWeight.Bold)
            }
        }
        Spacer(Modifier.height(10.dp))
        Surface(
            color = SuccessContainer.copy(alpha = 0.7f),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.TrendingUp, contentDescription = null, tint = SuccessGreen, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Hisoblangan oylik ish haqi", style = MaterialTheme.typography.labelLarge, color = SuccessGreen)
                }
                Text(
                    text = formatSoum(kpi.calculatedSalary),
                    style = MaterialTheme.typography.titleMedium.merge(TabularNumberStyle),
                    color = SuccessGreen,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun ManagedTeacherEditorDialog(
    existing: TeacherRecord?,
    allGroups: List<StudyGroup>,
    onDismiss: () -> Unit,
    onSave: (
        fullName: String,
        phone: String,
        subject: String,
        salaryPercent: Double,
        canManageStudents: Boolean,
        canManageTests: Boolean,
        canManagePayments: Boolean,
        assignedGroupIds: List<String>,
        customLogin: String,
        customCode: String
    ) -> Unit
) {
    val initialCreds = remember(existing?.id) {
        if (existing != null && existing.portalLogin.isNotBlank() && existing.portalCode.isNotBlank()) {
            existing.portalLogin to existing.portalCode
        } else {
            val gen = PortalCredentialsGenerator.generateForTeacher(existing?.fullName.orEmpty())
            gen.login to gen.code
        }
    }

    var fullName by remember { mutableStateOf(existing?.fullName.orEmpty()) }
    var phone by remember { mutableStateOf(existing?.phone.orEmpty()) }
    var subject by remember { mutableStateOf(existing?.subject.orEmpty()) }
    var salaryStr by remember { mutableStateOf((existing?.salaryPercent ?: 40.0).toInt().toString()) }
    var canManageStudents by remember { mutableStateOf(existing?.canManageStudents ?: true) }
    var canManageTests by remember { mutableStateOf(existing?.canManageTests ?: true) }
    var canManagePayments by remember { mutableStateOf(existing?.canManagePayments ?: false) }

    val initialGroupIds = remember(existing?.id, allGroups) {
        val fromTeacher = existing?.assignedGroupIds.orEmpty().toSet()
        val fromGroups = allGroups.filter { existing != null && it.assignedTeacherId == existing.id }.map { it.id }.toSet()
        (fromTeacher + fromGroups).toList()
    }
    var selectedGroupIds by remember { mutableStateOf(initialGroupIds) }

    var seed by remember { mutableStateOf((100..998).random()) }
    var login by remember { mutableStateOf(initialCreds.first) }
    var code by remember { mutableStateOf(initialCreds.second) }
    var manualCreds by remember { mutableStateOf(existing != null && existing.portalLogin.isNotBlank()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "Yangi o'qituvchi yaratish" else "O'qituvchini tahrirlash") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = fullName,
                    onValueChange = { next ->
                        fullName = next
                        if (!manualCreds) {
                            val gen = PortalCredentialsGenerator.generateForTeacher(next, seed)
                            login = gen.login
                            code = gen.code
                        }
                    },
                    label = { Text("Ism va familiya *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("admin_teacher_name_input")
                )
                OutlinedTextField(
                    value = subject,
                    onValueChange = { subject = it },
                    label = { Text("Fan (masalan: Matematika)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = phone,
                        onValueChange = { phone = it },
                        label = { Text("Telefon") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        singleLine = true,
                        modifier = Modifier.weight(1.4f)
                    )
                    OutlinedTextField(
                        value = salaryStr,
                        onValueChange = { salaryStr = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Ulush %") },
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
                    Text("Login va kirish kodi", style = MaterialTheme.typography.labelLarge, color = PrimaryBlue)
                    IconButton(
                        onClick = {
                            seed = (100..998).random()
                            val gen = PortalCredentialsGenerator.generateForTeacher(fullName, seed)
                            login = gen.login
                            code = gen.code
                            manualCreds = true
                        }
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = "Kodni yangilash")
                    }
                }
                OutlinedTextField(
                    value = login,
                    onValueChange = {
                        login = it
                        manualCreds = true
                    },
                    label = { Text("O'qituvchi logini") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("admin_teacher_login_input")
                )
                OutlinedTextField(
                    value = code,
                    onValueChange = {
                        code = it
                        manualCreds = true
                    },
                    label = { Text("Maxsus kirish kodi") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("admin_teacher_code_input")
                )

                Spacer(Modifier.height(4.dp))
                Text("O'qituvchi huquqlari", style = MaterialTheme.typography.labelLarge, color = PrimaryBlue)
                PermissionSwitchRow("O'quvchi qo'shish va tahrirlash", canManageStudents) { canManageStudents = it }
                PermissionSwitchRow("Test yaratish va OMR tekshirish", canManageTests) { canManageTests = it }
                PermissionSwitchRow("To'lov qabul qilish", canManagePayments) { canManagePayments = it }

                if (allGroups.isNotEmpty()) {
                    Spacer(Modifier.height(4.dp))
                    Text("Biriktirilgan guruhlar", style = MaterialTheme.typography.labelLarge, color = PrimaryBlue)
                    allGroups.forEach { grp ->
                        val checked = grp.id in selectedGroupIds
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    selectedGroupIds = if (checked) {
                                        selectedGroupIds - grp.id
                                    } else {
                                        selectedGroupIds + grp.id
                                    }
                                },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = checked,
                                onCheckedChange = { isChecked ->
                                    selectedGroupIds = if (isChecked) {
                                        selectedGroupIds + grp.id
                                    } else {
                                        selectedGroupIds - grp.id
                                    }
                                }
                            )
                            Text("${grp.name} (${grp.subject})", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onSave(
                        fullName,
                        phone,
                        subject,
                        salaryStr.toDoubleOrNull()?.coerceIn(0.0, 100.0) ?: 40.0,
                        canManageStudents,
                        canManageTests,
                        canManagePayments,
                        selectedGroupIds,
                        login,
                        code
                    )
                },
                modifier = Modifier.testTag("admin_teacher_save_btn")
            ) {
                Text("Saqlash")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Bekor qilish") }
        }
    )
}

@Composable
private fun PermissionSwitchRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
