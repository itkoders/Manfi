package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.model.AttendanceRecord
import com.example.domain.model.AttendanceStatus
import com.example.domain.model.HomeworkStatus
import com.example.domain.model.StudentRecord
import com.example.ui.components.CleanCard
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.StatusPill
import com.example.ui.theme.ErrorContainer
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.PrimaryBlue
import com.example.ui.theme.PrimaryContainerBlue
import com.example.ui.theme.SuccessContainer
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.WarningAmber
import com.example.ui.theme.WarningContainer
import com.example.ui.viewmodel.MainViewModel
import com.example.ui.viewmodel.SessionData
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AttendanceScreen(
    data: SessionData,
    onMarkAttendance: (StudentRecord, String, AttendanceStatus, String, AttendanceRecord?) -> Unit
) {
    var selectedDate by remember { mutableStateOf(MainViewModel.todayDate()) }
    var selectedGroupFilter by remember { mutableStateOf<String?>(null) }

    val students = remember(data.students, selectedGroupFilter) {
        if (selectedGroupFilter == null) data.students
        else data.students.filter { it.groupId == selectedGroupFilter }
    }
    val monthKey = selectedDate.take(7)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            CleanCard(modifier = Modifier.fillMaxWidth()) {
                Text("Kunlik davomat nazorati", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = selectedDate,
                    onValueChange = { selectedDate = it },
                    label = { Text("Sana (YYYY-MM-DD)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (data.groups.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(
                            selected = selectedGroupFilter == null,
                            onClick = { selectedGroupFilter = null },
                            label = { Text("Barcha guruhlar") }
                        )
                        data.groups.forEach { g ->
                            FilterChip(
                                selected = selectedGroupFilter == g.id,
                                onClick = { selectedGroupFilter = g.id },
                                label = { Text(g.name) }
                            )
                        }
                    }
                }
            }
        }

        // Monthly automatic attendance summary
        item {
            val monthAtt = data.attendance.filter { it.monthKey == monthKey }
            val keldi = monthAtt.count { it.statusEnum() == AttendanceStatus.KELDI }
            val kechikdi = monthAtt.count { it.statusEnum() == AttendanceStatus.KECHIKDI }
            val kelmadi = monthAtt.count { it.statusEnum() == AttendanceStatus.KELMADI }
            val sababli = monthAtt.count { it.statusEnum() == AttendanceStatus.SABABLI }
            CleanCard(modifier = Modifier.fillMaxWidth()) {
                Text("Avtomatik oylik davomat hisoboti ($monthKey)", style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Keldi: $keldi • Kechikdi: $kechikdi • Kelmadi: $kelmadi • Sababli: $sababli",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        if (students.isEmpty()) {
            item {
                EmptyStateCard(
                    title = "O'quvchilar mavjud emas",
                    subtitle = "Avval O'quvchilar bo'limidan o'quvchi qo'shing."
                )
            }
        } else {
            items(students, key = { it.id }) { stu ->
                val existingToday = data.attendance.firstOrNull { it.studentId == stu.id && it.date == selectedDate }
                val analytics = data.studentAnalytics.firstOrNull { it.student.id == stu.id }

                val statusAccent by animateColorAsState(
                    targetValue = when (existingToday?.statusEnum()) {
                        AttendanceStatus.KELDI -> SuccessGreen
                        AttendanceStatus.KECHIKDI -> WarningAmber
                        AttendanceStatus.KELMADI -> ErrorRed
                        AttendanceStatus.SABABLI -> PrimaryBlue
                        null -> MaterialTheme.colorScheme.primary
                    },
                    animationSpec = tween(220),
                    label = "att_accent"
                )

                CleanCard(modifier = Modifier.fillMaxWidth(), accentGlow = statusAccent) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(stu.fullName, style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = "${stu.groupName} • Oylik: ${String.format(Locale.US, "%.0f%%", analytics?.attendancePercent ?: 100.0)} (Qoldirdi: ${analytics?.absentCount ?: 0}, Kech: ${analytics?.lateCount ?: 0})",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (existingToday != null) {
                            val (bg, fg) = when (existingToday.statusEnum()) {
                                AttendanceStatus.KELDI -> SuccessContainer to SuccessGreen
                                AttendanceStatus.KECHIKDI -> WarningContainer to WarningAmber
                                AttendanceStatus.KELMADI -> ErrorContainer to ErrorRed
                                AttendanceStatus.SABABLI -> PrimaryContainerBlue to PrimaryBlue
                            }
                            StatusPill(existingToday.statusEnum().shortUz, bg, fg)
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        AttendanceStatus.entries.forEach { status ->
                            FilterChip(
                                selected = existingToday?.statusEnum() == status,
                                onClick = {
                                    onMarkAttendance(stu, selectedDate, status, "", existingToday)
                                },
                                label = { Text(status.labelUz) },
                                modifier = Modifier.testTag("att_${stu.id}_${status.name}")
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun HomeworkScreen(
    data: SessionData,
    onSaveHomework: (StudentRecord, String, String, String, HomeworkStatus, Int, String) -> Unit
) {
    var showDialog by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onBackground,
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showDialog = true },
                containerColor = PrimaryBlue,
                contentColor = Color.White,
                modifier = Modifier.testTag("add_homework_fab")
            ) {
                Icon(Icons.Default.Add, contentDescription = "Vazifa berish/baholash")
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(16.dp, 16.dp, 16.dp, 88.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                CleanCard(modifier = Modifier.fillMaxWidth()) {
                    Text("Uy vazifalari va tayyorgarlik", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Tayyorgarlik 0–100 ball oralig'ida baholanadi. Bajarish foizi o'quvchi profiliga avtomatik qo'shiladi.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (data.homework.isEmpty()) {
                item {
                    EmptyStateCard(
                        title = "Vazifalar hali biriktirilmagan",
                        subtitle = "O'quvchiga vazifa biriktirish va baholash uchun + tugmasini bosing."
                    )
                }
            } else {
                items(data.homework, key = { it.id }) { hw ->
                    val studentName = data.students.firstOrNull { it.id == hw.studentId }?.fullName ?: "O'quvchi"
                    val (bg, fg) = when (hw.statusEnum()) {
                        HomeworkStatus.BAJARILDI -> SuccessContainer to SuccessGreen
                        HomeworkStatus.QISMAN -> WarningContainer to WarningAmber
                        HomeworkStatus.BAJARILMADI -> ErrorContainer to ErrorRed
                    }
                    CleanCard(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(hw.title, style = MaterialTheme.typography.titleMedium)
                                Text("$studentName • ${hw.assignedDate}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                            }
                            StatusPill(hw.statusEnum().labelUz, bg, fg)
                        }
                        if (hw.content.isNotBlank()) {
                            Spacer(Modifier.height(4.dp))
                            Text(hw.content, style = MaterialTheme.typography.bodySmall)
                        }
                        Spacer(Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Tayyorgarlik: ${hw.readinessScore}/100 ball", style = MaterialTheme.typography.labelMedium)
                            if (hw.teacherComment.isNotBlank()) {
                                Text("Izoh: ${hw.teacherComment}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showDialog && data.students.isNotEmpty()) {
        HomeworkAssignDialog(
            students = data.students,
            onDismiss = { showDialog = false },
            onSave = { stu, date, title, content, status, score, comment ->
                onSaveHomework(stu, date, title, content, status, score, comment)
                showDialog = false
            }
        )
    } else if (showDialog) {
        AlertDialog(
            onDismissRequest = { showDialog = false },
            title = { Text("O'quvchi yo'q") },
            text = { Text("Avval kamida bitta o'quvchi qo'shing.") },
            confirmButton = { TextButton(onClick = { showDialog = false }) { Text("Yopish") } }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun HomeworkAssignDialog(
    students: List<StudentRecord>,
    onDismiss: () -> Unit,
    onSave: (StudentRecord, String, String, String, HomeworkStatus, Int, String) -> Unit
) {
    var selectedStudent by remember { mutableStateOf(students.first()) }
    var studentMenuOpen by remember { mutableStateOf(false) }
    var assignedDate by remember { mutableStateOf(MainViewModel.todayDate()) }
    var title by remember { mutableStateOf("") }
    var content by remember { mutableStateOf("") }
    var status by remember { mutableStateOf(HomeworkStatus.BAJARILDI) }
    var scoreFloat by remember { mutableFloatStateOf(90f) }
    var comment by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Vazifa biriktirish va baholash") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ExposedDropdownMenuBox(
                    expanded = studentMenuOpen,
                    onExpandedChange = { studentMenuOpen = !studentMenuOpen }
                ) {
                    OutlinedTextField(
                        value = selectedStudent.fullName,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("O'quvchi") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = studentMenuOpen) },
                        modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable, enabled = true).fillMaxWidth()
                    )
                    ExposedDropdownMenu(expanded = studentMenuOpen, onDismissRequest = { studentMenuOpen = false }) {
                        students.forEach { st ->
                            DropdownMenuItem(
                                text = { Text("${st.fullName} (${st.groupName})") },
                                onClick = { selectedStudent = st; studentMenuOpen = false }
                            )
                        }
                    }
                }
                OutlinedTextField(value = assignedDate, onValueChange = { assignedDate = it }, label = { Text("Berilgan sana") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Vazifa mavzusi *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = content, onValueChange = { content = it }, label = { Text("Vazifa mazmuni") }, modifier = Modifier.fillMaxWidth())

                Text("Holati:", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    HomeworkStatus.entries.forEach { st ->
                        FilterChip(
                            selected = status == st,
                            onClick = {
                                status = st
                                scoreFloat = when (st) {
                                    HomeworkStatus.BAJARILDI -> 90f
                                    HomeworkStatus.QISMAN -> 55f
                                    HomeworkStatus.BAJARILMADI -> 10f
                                }
                            },
                            label = { Text(st.labelUz) }
                        )
                    }
                }
                Text("Tayyorgarlik bahosi: ${scoreFloat.toInt()} / 100 ball", style = MaterialTheme.typography.labelMedium)
                Slider(
                    value = scoreFloat,
                    onValueChange = { scoreFloat = it },
                    valueRange = 0f..100f
                )
                OutlinedTextField(value = comment, onValueChange = { comment = it }, label = { Text("O'qituvchi izohi") }, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            TextButton(onClick = {
                onSave(selectedStudent, assignedDate, title, content, status, scoreFloat.toInt(), comment)
            }) { Text("Saqlash") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Bekor qilish") } }
    )
}
