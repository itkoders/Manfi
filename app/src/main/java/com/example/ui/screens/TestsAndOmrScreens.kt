package com.example.ui.screens

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.view.ViewGroup
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.domain.model.AssessmentTest
import com.example.domain.model.OmrScanResult
import com.example.domain.model.StudentRecord
import com.example.domain.model.TestAttempt
import com.example.domain.model.TestMode
import com.example.domain.model.TestQuestion
import com.example.ui.components.CleanCard
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.StatusPill
import com.example.ui.components.shareFileWithProvider
import com.example.ui.theme.ErrorContainer
import com.example.ui.theme.ErrorRed
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import com.example.ui.theme.FrostCyanGlow
import com.example.ui.theme.OnPrimaryContainerBlue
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
import kotlinx.coroutines.delay
import java.io.File
import java.util.Locale

@Composable
fun TestsScreen(
    data: SessionData,
    lastAttempt: TestAttempt?,
    onClearLastAttempt: () -> Unit,
    onCreateTest: (String, String, String, Int, List<TestQuestion>) -> Unit,
    onImportFromFile: (Uri, String, (List<TestQuestion>) -> Unit) -> Unit,
    onStartOnlineTest: (AssessmentTest, StudentRecord) -> Unit,
    onOpenOmrScanner: (AssessmentTest) -> Unit,
    onPrintOmrPdf: (AssessmentTest) -> File
) {
    val context = LocalContext.current
    var showCreateDialog by remember { mutableStateOf(false) }
    var selectStudentTest by remember { mutableStateOf<AssessmentTest?>(null) }

    Scaffold(
        containerColor = Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onBackground,
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showCreateDialog = true },
                containerColor = PrimaryBlue,
                contentColor = Color.White,
                modifier = Modifier.testTag("add_test_fab")
            ) {
                Icon(Icons.Default.Add, contentDescription = "Yangi test")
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
            if (lastAttempt != null) {
                item {
                    CleanCard(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Oxirgi topshirilgan test natijasi", style = MaterialTheme.typography.titleMedium, color = adaptiveSuccessColor())
                            TextButton(onClick = onClearLastAttempt) { Text("Yopish") }
                        }
                        Text("${lastAttempt.testTitle} (${lastAttempt.modeEnum().labelUz})", style = MaterialTheme.typography.labelLarge)
                        Text(
                            text = "To'g'ri: ${lastAttempt.correctCount} | Xato: ${lastAttempt.wrongCount} | Foiz: ${String.format(Locale.US, "%.1f%%", lastAttempt.percentage)}",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Text(
                            text = "Rasch Theta: ${String.format(Locale.US, "%.2f", lastAttempt.raschTheta)} (SE: ${String.format(Locale.US, "%.2f", lastAttempt.raschSe)})",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        if (lastAttempt.wrongQuestions.isNotEmpty()) {
                            Text(
                                text = "Xato qilingan savollar: ${lastAttempt.wrongQuestions.joinToString(", ")}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }

            if (data.tests.isEmpty()) {
                item {
                    EmptyStateCard(
                        title = "Testlar hali yaratilmagan",
                        subtitle = "Qo'lda yarating yoki Excel (.xlsx/.csv) / Word (.docx) faylidan yuklang."
                    )
                }
            } else {
                items(data.tests, key = { it.id }) { test ->
                    val attemptsCount = data.attempts.count { it.testId == test.id }
                    CleanCard(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(test.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text(
                                    text = "${test.subject} • ${test.questionCount} savol • ${test.durationMinutes} daqiqa",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            StatusPill(
                                text = "$attemptsCount topshiriq",
                                containerColor = PrimaryContainerBlue,
                                contentColor = PrimaryBlue
                            )
                        }
                        if (test.anchorCalibrated) {
                            Spacer(Modifier.height(6.dp))
                            StatusPill(
                                text = "Anchor kalibrlangan (umumiy Rasch shkalasi)",
                                containerColor = SuccessContainer,
                                contentColor = SuccessGreen
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = { selectStudentTest = test },
                                modifier = Modifier.weight(1f).testTag("start_online_${test.id}")
                            ) {
                                Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Onlayn")
                            }
                            OutlinedButton(
                                onClick = {
                                    val pdf = onPrintOmrPdf(test)
                                    shareFileWithProvider(context, pdf, "application/pdf")
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Varaqa PDF")
                            }
                            OutlinedButton(
                                onClick = { onOpenOmrScanner(test) },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("OMR")
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        CreateTestDialog(
            data = data,
            onDismiss = { showCreateDialog = false },
            onImportFromFile = onImportFromFile,
            onSave = { title, subj, groupId, dur, questions ->
                onCreateTest(title, subj, groupId, dur, questions)
                showCreateDialog = false
            }
        )
    }

    selectStudentTest?.let { chosenTest ->
        if (data.students.isEmpty()) {
            AlertDialog(
                onDismissRequest = { selectStudentTest = null },
                title = { Text("O'quvchi kerak") },
                text = { Text("Test topshirish uchun avval O'quvchilar bo'limidan o'quvchi qo'shing.") },
                confirmButton = { TextButton(onClick = { selectStudentTest = null }) { Text("Yopish") } }
            )
        } else {
            StudentPickerForTestDialog(
                test = chosenTest,
                students = data.students,
                onDismiss = { selectStudentTest = null },
                onStart = { student ->
                    selectStudentTest = null
                    onStartOnlineTest(chosenTest, student)
                }
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun StudentPickerForTestDialog(
    test: AssessmentTest,
    students: List<StudentRecord>,
    onDismiss: () -> Unit,
    onStart: (StudentRecord) -> Unit
) {
    var selected by remember { mutableStateOf(students.first()) }
    var open by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Test topshiruvchi o'quvchi") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("${test.title} (${test.durationMinutes} daqiqa)", style = MaterialTheme.typography.bodyMedium)
                ExposedDropdownMenuBox(expanded = open, onExpandedChange = { open = !open }) {
                    OutlinedTextField(
                        value = selected.fullName,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("O'quvchini tanlang") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = open) },
                        modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable, enabled = true).fillMaxWidth()
                    )
                    ExposedDropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                        students.forEach { st ->
                            DropdownMenuItem(
                                text = { Text("${st.fullName} (${st.groupName})") },
                                onClick = { selected = st; open = false }
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onStart(selected) }) { Text("Boshlash") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Bekor qilish") } }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CreateTestDialog(
    data: SessionData,
    onDismiss: () -> Unit,
    onImportFromFile: (Uri, String, (List<TestQuestion>) -> Unit) -> Unit,
    onSave: (String, String, String, Int, List<TestQuestion>) -> Unit
) {
    val context = LocalContext.current
    var title by remember { mutableStateOf("") }
    var subject by remember { mutableStateOf("") }
    var durationStr by remember { mutableStateOf("30") }
    var selectedGroupId by remember { mutableStateOf(data.groups.firstOrNull()?.id.orEmpty()) }
    var questions by remember { mutableStateOf(listOf<TestQuestion>()) }

    // Manual question builder state
    var qText by remember { mutableStateOf("") }
    var optA by remember { mutableStateOf("") }
    var optB by remember { mutableStateOf("") }
    var optC by remember { mutableStateOf("") }
    var optD by remember { mutableStateOf("") }
    var correct by remember { mutableStateOf("A") }
    var anchorId by remember { mutableStateOf("") }

    val filePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val mime = context.contentResolver.getType(uri) ?: uri.toString()
            onImportFromFile(uri, mime) { imported ->
                questions = questions + imported.mapIndexed { idx, q ->
                    q.copy(index = (questions.size + idx + 1).toLong())
                }
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Yangi test yaratish") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Test nomi *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = subject, onValueChange = { subject = it }, label = { Text("Fan") }, singleLine = true, modifier = Modifier.weight(1.3f))
                    OutlinedTextField(
                        value = durationStr,
                        onValueChange = { durationStr = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Daqiqa") },
                        singleLine = true,
                        modifier = Modifier.weight(0.8f)
                    )
                }

                OutlinedButton(
                    onClick = {
                        filePicker.launch(
                            arrayOf(
                                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                                "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                                "text/csv",
                                "text/plain"
                            )
                        )
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.UploadFile, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Excel (.xlsx/.csv) yoki Word (.docx) import")
                }

                Text("Qo'lda savol qo'shish (Jami: ${questions.size} ta)", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                OutlinedTextField(value = qText, onValueChange = { qText = it }, label = { Text("Savol matni") }, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(value = optA, onValueChange = { optA = it }, label = { Text("A") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = optB, onValueChange = { optB = it }, label = { Text("B") }, singleLine = true, modifier = Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(value = optC, onValueChange = { optC = it }, label = { Text("C") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = optD, onValueChange = { optD = it }, label = { Text("D") }, singleLine = true, modifier = Modifier.weight(1f))
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    listOf("A", "B", "C", "D").forEach { opt ->
                        FilterChip(
                            selected = correct == opt,
                            onClick = { correct = opt },
                            label = { Text(opt) }
                        )
                    }
                }
                OutlinedTextField(
                    value = anchorId,
                    onValueChange = { anchorId = it },
                    label = { Text("Anchor ID (ixtiyoriy, Rasch kalibrlash)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Button(
                    onClick = {
                        if (qText.isNotBlank()) {
                            questions = questions + TestQuestion(
                                index = (questions.size + 1).toLong(),
                                text = qText,
                                optionA = optA.ifBlank { "A" },
                                optionB = optB.ifBlank { "B" },
                                optionC = optC.ifBlank { "C" },
                                optionD = optD.ifBlank { "D" },
                                correctOption = correct,
                                anchorId = anchorId
                            )
                            qText = ""; optA = ""; optB = ""; optC = ""; optD = ""; anchorId = ""
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Savolni ro'yxatga qo'shish")
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                onSave(title, subject, selectedGroupId, durationStr.toIntOrNull() ?: 30, questions)
            }) { Text("Testni saqlash") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Bekor qilish") } }
    )
}

@Composable
fun OnlineTestRunnerScreen(
    test: AssessmentTest,
    student: StudentRecord,
    onSubmit: (attemptKey: String, answers: List<String>) -> Unit
) {
    val questions = remember(test) { test.questions.sortedBy { it.index } }
    val attemptKey = remember(test.id, student.id) { MainViewModel.newAttemptKey() }
    val selectedAnswers = remember(test.id, student.id) { mutableStateMapOf<Int, String>() }
    var remainingSeconds by remember(test.id) { mutableIntStateOf(test.durationMinutes.toInt().coerceAtLeast(1) * 60) }
    var submitted by remember { mutableStateOf(false) }

    LaunchedEffect(test.id, submitted) {
        while (remainingSeconds > 0 && !submitted) {
            delay(1000L)
            remainingSeconds--
        }
        if (remainingSeconds <= 0 && !submitted) {
            submitted = true
            val ans = questions.indices.map { idx -> selectedAnswers[idx].orEmpty() }
            onSubmit(attemptKey, ans)
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Surface(
            color = PrimaryContainerBlue,
            contentColor = OnPrimaryContainerBlue,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(test.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text("O'quvchi: ${student.fullName} • Avto-saqlash faol", style = MaterialTheme.typography.bodySmall)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Timer, contentDescription = null, tint = PrimaryBlue)
                    Spacer(Modifier.width(4.dp))
                    val mins = remainingSeconds / 60
                    val secs = remainingSeconds % 60
                    Text(
                        text = String.format(Locale.US, "%02d:%02d", mins, secs),
                        style = MaterialTheme.typography.titleMedium.merge(TabularNumberStyle),
                        fontWeight = FontWeight.Bold,
                        color = if (remainingSeconds < 60) ErrorRed else PrimaryBlue
                    )
                }
            }
        }
        LinearProgressIndicator(
            progress = {
                if (questions.isEmpty()) 0f else selectedAnswers.size.toFloat() / questions.size.toFloat()
            },
            modifier = Modifier.fillMaxWidth()
        )

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            itemsIndexed(questions) { idx, q ->
                CleanCard(modifier = Modifier.fillMaxWidth()) {
                    Text("${q.index}. ${q.text}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(8.dp))
                    val opts = listOf("A" to q.optionA, "B" to q.optionB, "C" to q.optionC, "D" to q.optionD)
                    opts.forEach { (key, label) ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            RadioButton(
                                selected = selectedAnswers[idx] == key,
                                onClick = { selectedAnswers[idx] = key }
                            )
                            Text("$key) $label", style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
        }

        Surface(shadowElevation = 6.dp, modifier = Modifier.fillMaxWidth()) {
            Button(
                onClick = {
                    if (!submitted) {
                        submitted = true
                        val ans = questions.indices.map { idx -> selectedAnswers[idx].orEmpty() }
                        onSubmit(attemptKey, ans)
                    }
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = PrimaryBlue,
                    contentColor = Color.White
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
                    .height(50.dp)
                    .testTag("submit_online_test_button")
            ) {
                Icon(Icons.Default.CheckCircle, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Testni yakunlash va tekshirish")
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun OmrScannerScreen(
    data: SessionData,
    initialTestId: String?,
    scanResult: OmrScanResult?,
    onScanBitmap: (Bitmap, Int) -> Unit,
    onClearScan: () -> Unit,
    onConfirmSubmit: (attemptKey: String, test: AssessmentTest, student: StudentRecord, answers: List<String>, uncertain: List<Int>) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var selectedTest by remember(data.tests, initialTestId) {
        mutableStateOf(data.tests.firstOrNull { it.id == initialTestId } ?: data.tests.firstOrNull())
    }
    var selectedStudent by remember(data.students) { mutableStateOf(data.students.firstOrNull()) }
    var testMenuOpen by remember { mutableStateOf(false) }
    var studentMenuOpen by remember { mutableStateOf(false) }

    var showCamera by remember { mutableStateOf(false) }
    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        )
    }
    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
        if (granted) showCamera = true
    }

    val photoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        val test = selectedTest
        if (uri != null && test != null) {
            decodeBitmapFromUri(context, uri)?.let { bmp ->
                onScanBitmap(bmp, test.questionCount.toInt().coerceAtLeast(1))
            }
        }
    }

    // Teacher editable corrections for uncertain/detected answers
    val editedAnswers = remember(scanResult) {
        mutableStateMapOf<Int, String>().apply {
            scanResult?.detections?.forEach { d ->
                if (!d.detectedOption.isNullOrBlank()) put(d.questionIndex, d.detectedOption)
            }
        }
    }

    var imageCapture by remember { mutableStateOf<ImageCapture?>(null) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            CleanCard(modifier = Modifier.fillMaxWidth()) {
                Text("OMR qog'oz test skaneri", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Qog'oz javob varaqasini kamera orqali skanerlang yoki galereyadan yuklang. Noaniq belgilar tasdiqlash uchun alohida ko'rsatiladi.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(10.dp))

                if (data.tests.isEmpty() || data.students.isEmpty()) {
                    Text(
                        text = "OMR tekshirish uchun kamida 1 ta test va 1 ta o'quvchi bo'lishi kerak.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                } else {
                    ExposedDropdownMenuBox(expanded = testMenuOpen, onExpandedChange = { testMenuOpen = !testMenuOpen }) {
                        OutlinedTextField(
                            value = selectedTest?.title ?: "Test tanlang",
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Test") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = testMenuOpen) },
                            modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable, enabled = true).fillMaxWidth()
                        )
                        ExposedDropdownMenu(expanded = testMenuOpen, onDismissRequest = { testMenuOpen = false }) {
                            data.tests.forEach { t ->
                                DropdownMenuItem(
                                    text = { Text("${t.title} (${t.questionCount} savol)") },
                                    onClick = { selectedTest = t; testMenuOpen = false; onClearScan() }
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    ExposedDropdownMenuBox(expanded = studentMenuOpen, onExpandedChange = { studentMenuOpen = !studentMenuOpen }) {
                        OutlinedTextField(
                            value = selectedStudent?.fullName ?: "O'quvchi tanlang",
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("O'quvchi") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = studentMenuOpen) },
                            modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable, enabled = true).fillMaxWidth()
                        )
                        ExposedDropdownMenu(expanded = studentMenuOpen, onDismissRequest = { studentMenuOpen = false }) {
                            data.students.forEach { st ->
                                DropdownMenuItem(
                                    text = { Text("${st.fullName} (${st.groupName})") },
                                    onClick = { selectedStudent = st; studentMenuOpen = false }
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                if (hasCameraPermission) showCamera = !showCamera
                                else cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                            },
                            modifier = Modifier.weight(1f).testTag("omr_camera_button")
                        ) {
                            Icon(Icons.Default.CameraAlt, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text(if (showCamera) "Kamerani yopish" else "Kamera bilan skanerlash")
                        }
                        OutlinedButton(
                            onClick = {
                                photoPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            modifier = Modifier.weight(1f).testTag("omr_gallery_button")
                        ) {
                            Icon(Icons.Default.PhotoLibrary, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Rasm tanlash")
                        }
                    }
                }
            }
        }

        if (showCamera && hasCameraPermission && selectedTest != null) {
            item {
                CleanCard(modifier = Modifier.fillMaxWidth()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(290.dp)
                            .clip(RoundedCornerShape(14.dp))
                    ) {
                        AndroidView(
                            factory = { ctx ->
                                val previewView = PreviewView(ctx).apply {
                                    layoutParams = ViewGroup.LayoutParams(
                                        ViewGroup.LayoutParams.MATCH_PARENT,
                                        ViewGroup.LayoutParams.MATCH_PARENT
                                    )
                                }
                                val providerFuture = ProcessCameraProvider.getInstance(ctx)
                                providerFuture.addListener({
                                    val provider = providerFuture.get()
                                    val preview = Preview.Builder().build().also {
                                        it.surfaceProvider = previewView.surfaceProvider
                                    }
                                    val capture = ImageCapture.Builder()
                                        .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                                        .build()
                                    imageCapture = capture
                                    try {
                                        provider.unbindAll()
                                        provider.bindToLifecycle(
                                            lifecycleOwner,
                                            CameraSelector.DEFAULT_BACK_CAMERA,
                                            preview,
                                            capture
                                        )
                                    } catch (_: Exception) {}
                                }, ContextCompat.getMainExecutor(ctx))
                                previewView
                            },
                            modifier = Modifier.fillMaxSize()
                        )
                        // Translucent OMR Corner Guide Frame Overlay
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val pad = 22.dp.toPx()
                            val bracket = 26.dp.toPx()
                            val strokeW = 3.5.dp.toPx()
                            val glowColor = FrostCyanGlow
                            // Top-left
                            drawLine(glowColor, Offset(pad, pad), Offset(pad + bracket, pad), strokeW, StrokeCap.Round)
                            drawLine(glowColor, Offset(pad, pad), Offset(pad, pad + bracket), strokeW, StrokeCap.Round)
                            // Top-right
                            drawLine(glowColor, Offset(size.width - pad, pad), Offset(size.width - pad - bracket, pad), strokeW, StrokeCap.Round)
                            drawLine(glowColor, Offset(size.width - pad, pad), Offset(size.width - pad, pad + bracket), strokeW, StrokeCap.Round)
                            // Bottom-left
                            drawLine(glowColor, Offset(pad, size.height - pad), Offset(pad + bracket, size.height - pad), strokeW, StrokeCap.Round)
                            drawLine(glowColor, Offset(pad, size.height - pad), Offset(pad, size.height - pad - bracket), strokeW, StrokeCap.Round)
                            // Bottom-right
                            drawLine(glowColor, Offset(size.width - pad, size.height - pad), Offset(size.width - pad - bracket, size.height - pad), strokeW, StrokeCap.Round)
                            drawLine(glowColor, Offset(size.width - pad, size.height - pad), Offset(size.width - pad, size.height - pad - bracket), strokeW, StrokeCap.Round)
                        }
                        Surface(
                            color = Color.Black.copy(alpha = 0.55f),
                            shape = RoundedCornerShape(50),
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(bottom = 10.dp)
                        ) {
                            Text(
                                text = "4 ta qora burchak belgisini ramkaga moslang",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Button(
                        onClick = {
                            val capture = imageCapture ?: return@Button
                            val test = selectedTest ?: return@Button
                            capture.takePicture(
                                ContextCompat.getMainExecutor(context),
                                object : ImageCapture.OnImageCapturedCallback() {
                                    override fun onCaptureSuccess(image: ImageProxy) {
                                        val bmp = image.toBitmap()
                                        image.close()
                                        showCamera = false
                                        onScanBitmap(bmp, test.questionCount.toInt().coerceAtLeast(1))
                                    }
                                    override fun onError(exception: ImageCaptureException) {}
                                }
                            )
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Varaqani suratga olish va aniqlash")
                    }
                }
            }
        }

        if (scanResult != null && selectedTest != null && selectedStudent != null) {
            item {
                CleanCard(modifier = Modifier.fillMaxWidth()) {
                    Text(scanResult.previewSummaryUz, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                    if (scanResult.uncertainCount > 0) {
                        Spacer(Modifier.height(6.dp))
                        StatusPill(
                            text = "${scanResult.uncertainCount} ta noaniq javobni tasdiqlang",
                            containerColor = WarningContainer,
                            contentColor = WarningAmber
                        )
                    }
                }
            }

            items(scanResult.detections, key = { it.questionIndex }) { d ->
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (d.uncertain) WarningContainer.copy(alpha = 0.45f) else MaterialTheme.colorScheme.surface
                    ),
                    border = BorderStroke(
                        1.dp,
                        if (d.uncertain) WarningAmber else MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("${d.questionIndex}-savol", style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = d.reasonUz,
                                style = MaterialTheme.typography.bodySmall,
                                color = if (d.uncertain) WarningAmber else SuccessGreen
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("A", "B", "C", "D").forEach { opt ->
                                FilterChip(
                                    selected = editedAnswers[d.questionIndex] == opt,
                                    onClick = { editedAnswers[d.questionIndex] = opt },
                                    label = { Text(opt) }
                                )
                            }
                        }
                    }
                }
            }

            item {
                val test = selectedTest!!
                val student = selectedStudent!!
                Button(
                    onClick = {
                        val finalAnswers = (1..test.questionCount.toInt()).map { qIdx ->
                            editedAnswers[qIdx].orEmpty()
                        }
                        val uncertainIndices = scanResult.detections.filter { it.uncertain }.map { it.questionIndex }
                        onConfirmSubmit(MainViewModel.newAttemptKey(), test, student, finalAnswers, uncertainIndices)
                        onClearScan()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = PrimaryBlue,
                        contentColor = Color.White
                    ),
                    modifier = Modifier.fillMaxWidth().height(50.dp).testTag("omr_confirm_save_button")
                ) {
                    Icon(Icons.Default.CheckCircle, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Tasdiqlash va profilga saqlash")
                }
            }
        }
    }
}

private fun decodeBitmapFromUri(context: Context, uri: Uri): Bitmap? {
    return try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val source = ImageDecoder.createSource(context.contentResolver, uri)
            ImageDecoder.decodeBitmap(source) { decoder, _, _ ->
                decoder.isMutableRequired = true
            }
        } else {
            context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) }
        }
    } catch (_: Exception) {
        null
    }
}
