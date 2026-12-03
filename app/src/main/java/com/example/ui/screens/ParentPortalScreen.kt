package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.AssignmentTurnedIn
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.filled.School
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.model.ParentPortalSnapshot
import com.example.ui.components.CleanCard
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.KpiTile
import com.example.ui.components.ProgressSparklineChart
import com.example.ui.components.StatusPill
import com.example.ui.components.TalimTopBar
import com.example.ui.components.WinterFrostBackdrop
import com.example.ui.components.formatSoum
import com.example.ui.theme.ErrorContainer
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.PrimaryBlue
import com.example.ui.theme.PrimaryContainerBlue
import com.example.ui.theme.SuccessContainer
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.TabularNumberStyle
import com.example.ui.theme.TertiaryIndigo
import com.example.ui.theme.WarningAmber
import com.example.ui.theme.WarningContainer
import com.example.ui.theme.adaptiveSuccessColor
import com.example.ui.theme.adaptiveWarningColor
import org.json.JSONArray
import java.util.Locale

private data class PortalTestEntry(
    val title: String,
    val mode: String,
    val correct: Long,
    val total: Long,
    val pct: Double,
    val theta: Double,
    val wrong: String
)

private data class PortalAttendanceEntry(
    val date: String,
    val status: String,
    val statusKey: String,
    val note: String
)

private data class PortalHomeworkEntry(
    val date: String,
    val title: String,
    val status: String,
    val statusKey: String,
    val score: Long,
    val comment: String
)

private data class PortalPaymentEntry(
    val date: String,
    val month: String,
    val amount: Double,
    val debt: Double,
    val type: String,
    val note: String
)

private data class PortalAlertEntry(
    val type: String,
    val title: String,
    val message: String
)

@Composable
fun ParentPortalHostScreen(
    snapshot: ParentPortalSnapshot?,
    isLoading: Boolean,
    errorMessage: String?,
    isOnline: Boolean,
    hasNotificationPermission: Boolean = true,
    portalLiveAlertsEnabled: Boolean = true,
    initialTab: Int = 0,
    onRequestNotificationPermission: () -> Unit = {},
    onTogglePortalLiveAlerts: (Boolean) -> Unit = {},
    onSendTestPortalNotification: () -> Unit = {},
    onExitPortal: () -> Unit,
    onRetry: () -> Unit
) {
    WinterFrostBackdrop(showSnow = true) {
        Scaffold(
            containerColor = Color.Transparent,
            contentColor = MaterialTheme.colorScheme.onBackground,
            contentWindowInsets = WindowInsets.safeDrawing,
            topBar = {
                TalimTopBar(
                    title = "Ota-ona kabineti",
                    isOnline = isOnline,
                    actions = {
                        IconButton(
                            onClick = onExitPortal,
                            modifier = Modifier.testTag("portal_exit_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Logout,
                                contentDescription = "Kabinetdan chiqish"
                            )
                        }
                    }
                )
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                when {
                    isLoading && snapshot == null -> {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                CircularProgressIndicator()
                                Spacer(Modifier.height(10.dp))
                                Text("O'quvchi kabineti yuklanmoqda...", style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }

                    snapshot == null -> {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(20.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CleanCard(modifier = Modifier.fillMaxWidth()) {
                                Text(
                                    text = "Kabinet ma'lumotlari topilmadi",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = errorMessage ?: "Kirish kodi yangilangan yoki markaz tomonidan vaqtincha yopilgan bo'lishi mumkin.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(Modifier.height(14.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(onClick = onRetry, modifier = Modifier.weight(1f)) {
                                        Text("Qayta yuklash")
                                    }
                                    Button(
                                        onClick = onExitPortal,
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = ErrorContainer,
                                            contentColor = ErrorRed
                                        ),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text("Chiqish")
                                    }
                                }
                            }
                        }
                    }

                    !snapshot.parentPortalEnabled -> {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(20.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CleanCard(modifier = Modifier.fillMaxWidth()) {
                                Text(
                                    text = "Kabinet vaqtincha o'chirilgan",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = "${snapshot.centerName} ma'muriyati tomonidan ota-ona kabineti vaqtincha to'xtatilgan.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(Modifier.height(14.dp))
                                Button(onClick = onExitPortal, modifier = Modifier.fillMaxWidth()) {
                                    Text("Kirish sahifasiga qaytish")
                                }
                            }
                        }
                    }

                    else -> {
                        ParentPortalContent(
                            snapshot = snapshot,
                            isPreviewMode = false,
                            hasNotificationPermission = hasNotificationPermission,
                            portalLiveAlertsEnabled = portalLiveAlertsEnabled,
                            initialTab = initialTab,
                            onRequestNotificationPermission = onRequestNotificationPermission,
                            onTogglePortalLiveAlerts = onTogglePortalLiveAlerts,
                            onSendTestPortalNotification = onSendTestPortalNotification,
                            onExitPortal = onExitPortal
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ParentPortalContent(
    snapshot: ParentPortalSnapshot,
    isPreviewMode: Boolean = false,
    hasNotificationPermission: Boolean = true,
    portalLiveAlertsEnabled: Boolean = true,
    initialTab: Int = 0,
    onRequestNotificationPermission: () -> Unit = {},
    onTogglePortalLiveAlerts: (Boolean) -> Unit = {},
    onSendTestPortalNotification: () -> Unit = {},
    onExitPortal: (() -> Unit)? = null
) {
    var selectedTab by remember(initialTab) { mutableIntStateOf(initialTab.coerceIn(0, 3)) }
    val tabs = listOf("Testlar & Rasch", "Davomat & Vazifa", "To'lovlar", "Xabarlar")

    val testEntries = remember(snapshot.recentTestsJson) { parsePortalTests(snapshot.recentTestsJson) }
    // Use completed test results as a fallback if the stored history array is empty.
    val progressValues = remember(snapshot.testScoresHistory, testEntries) {
        snapshot.testScoresHistory.ifEmpty { testEntries.asReversed().map { it.pct } }
    }
    val attendanceEntries = remember(snapshot.recentAttendanceJson) { parsePortalAttendance(snapshot.recentAttendanceJson) }
    val homeworkEntries = remember(snapshot.recentHomeworkJson) { parsePortalHomework(snapshot.recentHomeworkJson) }
    val paymentEntries = remember(snapshot.recentPaymentsJson) { parsePortalPayments(snapshot.recentPaymentsJson) }
    val alertEntries = remember(snapshot.recentAlertsJson) { parsePortalAlerts(snapshot.recentAlertsJson) }
    val recommendations = remember(snapshot) { buildParentRecommendations(snapshot) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("parent_portal_list"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Hero Student Card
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
                    StatusPill(
                        text = if (isPreviewMode) "Kabinet ko'rinishi (Ustoz)" else snapshot.centerName,
                        containerColor = PrimaryContainerBlue,
                        contentColor = PrimaryBlue
                    )
                    StatusPill(
                        text = String.format(Locale.US, "%.1f ball", snapshot.overallRatingScore),
                        containerColor = SuccessContainer,
                        contentColor = SuccessGreen
                    )
                }
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = PrimaryContainerBlue,
                        modifier = Modifier.size(48.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Default.Person, contentDescription = null, tint = PrimaryBlue)
                        }
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = snapshot.studentName,
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${snapshot.groupName} • ${snapshot.subject}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Default.School,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "Ustoz: ${snapshot.teacherName.ifBlank { "Belgilanmagan" }}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        text = "@${snapshot.portalLogin}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                if (snapshot.enrolledDate.isNotBlank()) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Qabul sanasi: ${snapshot.enrolledDate}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // 2. 4 KPI Cards
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                KpiTile(
                    label = "O'rtacha test",
                    value = String.format(Locale.US, "%.1f%%", snapshot.averageTestPercent),
                    icon = Icons.Default.Quiz,
                    accentColor = PrimaryBlue,
                    modifier = Modifier.weight(1f)
                )
                KpiTile(
                    label = "Oylik davomat",
                    value = String.format(Locale.US, "%.0f%%", snapshot.attendancePercent),
                    icon = Icons.Default.EventAvailable,
                    accentColor = SuccessGreen,
                    modifier = Modifier.weight(1f)
                )
            }
        }
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                KpiTile(
                    label = "Uy vazifalari",
                    value = String.format(Locale.US, "%.0f%%", snapshot.homeworkCompletionPercent),
                    icon = Icons.Default.AssignmentTurnedIn,
                    accentColor = TertiaryIndigo,
                    modifier = Modifier.weight(1f)
                )
                KpiTile(
                    label = if (snapshot.currentMonthDebt > 0) "Joriy qarzdorlik" else "To'lov holati",
                    value = if (snapshot.currentMonthDebt > 0) formatSoum(snapshot.currentMonthDebt) else "To'langan",
                    icon = Icons.Default.Payments,
                    accentColor = if (snapshot.currentMonthDebt > 0) ErrorRed else SuccessGreen,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // 3. Aqlli tavsiyalar (Smart Parent Insights)
        item {
            CleanCard(modifier = Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Default.AutoAwesome,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Ota-ona uchun aqlli tavsiyalar",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
                Spacer(Modifier.height(8.dp))
                recommendations.forEach { (title, isAlert) ->
                    Row(
                        modifier = Modifier.padding(vertical = 3.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Text(
                            text = if (isAlert) "• " else "✓ ",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (isAlert) adaptiveWarningColor() else adaptiveSuccessColor(),
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = title,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }

        // 4. Progress Chart
        item {
            CleanCard(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "O'zlashtirish dinamikasi",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(8.dp))
                if (progressValues.isNotEmpty()) {
                    Text(
                        text = "So'nggi ${progressValues.size} ta test natijasi • O'rtacha: ${String.format(Locale.US, "%.1f%%", progressValues.average())}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(8.dp))
                    ProgressSparklineChart(values = progressValues)
                } else {
                    Text(
                        text = "Hozircha bajarilgan test natijasi yo'q. O'quvchi test topshirgach, o'zlashtirish grafigi shu yerda avtomatik yangilanadi.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // 5. Category Tabs
        item {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                tabs.forEachIndexed { idx, label ->
                    FilterChip(
                        selected = selectedTab == idx,
                        onClick = { selectedTab = idx },
                        label = { Text(label) },
                        modifier = Modifier.testTag("portal_tab_$idx")
                    )
                }
            }
        }

        // 6. Selected Tab Content
        when (selectedTab) {
            0 -> {
                item {
                    CleanCard(modifier = Modifier.fillMaxWidth()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Analytics, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(8.dp))
                            Text("Rasch 1PL IRT bilim ko'rsatkichi", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = if (snapshot.hasRaschTheta) String.format(Locale.US, "Theta: %.2f logit", snapshot.raschTheta) else "Theta: Hali hisoblanmagan",
                                    style = MaterialTheme.typography.titleSmall.merge(TabularNumberStyle),
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Tayyorgarlik darajasi: ${String.format(Locale.US, "%.0f/100", snapshot.averageReadinessScore)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            StatusPill(
                                text = snapshot.raschLevelUz.ifBlank { "Baholanmoqda" },
                                containerColor = PrimaryContainerBlue,
                                contentColor = PrimaryBlue
                            )
                        }
                    }
                }
                if (testEntries.isEmpty()) {
                    item {
                        EmptyStateCard(
                            title = "Test natijalari hali yo'q",
                            subtitle = "Farzandingiz test topshirganda natijalar bu yerda avtomatik ko'rinadi."
                        )
                    }
                } else {
                    items(testEntries) { item ->
                        CleanCard(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = item.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.weight(1f)
                                )
                                StatusPill(
                                    text = String.format(Locale.US, "%.1f%%", item.pct),
                                    containerColor = if (item.pct >= 70.0) SuccessContainer else WarningContainer,
                                    contentColor = if (item.pct >= 70.0) SuccessGreen else WarningAmber
                                )
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "${item.mode} • To'g'ri: ${item.correct}/${item.total} • Rasch Theta: ${String.format(Locale.US, "%.2f", item.theta)}",
                                style = MaterialTheme.typography.bodySmall.merge(TabularNumberStyle),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (item.wrong.isNotBlank()) {
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = "Xato qilingan savollar: ${item.wrong}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error
                                )
                            } else {
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = "Barcha savollar to'g'ri ishlangan!",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = adaptiveSuccessColor()
                                )
                            }
                        }
                    }
                }
            }

            1 -> {
                item {
                    CleanCard(modifier = Modifier.fillMaxWidth()) {
                        Text("Davomat statistikasi", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "Keldi: ${snapshot.presentCount}  •  Kechikdi: ${snapshot.lateCount}  •  Kelmadi: ${snapshot.absentCount}  •  Sababli: ${snapshot.excusedCount}",
                            style = MaterialTheme.typography.bodyMedium.merge(TabularNumberStyle)
                        )
                        if (attendanceEntries.isNotEmpty()) {
                            Spacer(Modifier.height(8.dp))
                            attendanceEntries.take(8).forEach { att ->
                                val statusColor = when (att.statusKey) {
                                    "KELDI" -> adaptiveSuccessColor()
                                    "KELMADI" -> MaterialTheme.colorScheme.error
                                    "KECHIKDI" -> adaptiveWarningColor()
                                    else -> MaterialTheme.colorScheme.primary
                                }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 3.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(att.date, style = MaterialTheme.typography.bodySmall)
                                    Text(
                                        text = if (att.note.isNotBlank()) "${att.status} (${att.note})" else att.status,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = statusColor
                                    )
                                }
                            }
                        }
                    }
                }
                if (homeworkEntries.isEmpty()) {
                    item {
                        EmptyStateCard(
                            title = "Uy vazifalari yozuvi yo'q",
                            subtitle = "O'qituvchi vazifa baholaganda bu yerda ko'rinadi."
                        )
                    }
                } else {
                    items(homeworkEntries) { hw ->
                        CleanCard(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(hw.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    Text(hw.date, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                StatusPill(
                                    text = "${hw.status} (${hw.score}/100)",
                                    containerColor = if (hw.statusKey == "BAJARILDI") SuccessContainer else WarningContainer,
                                    contentColor = if (hw.statusKey == "BAJARILDI") SuccessGreen else WarningAmber
                                )
                            }
                            if (hw.comment.isNotBlank()) {
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = "O'qituvchi izohi: ${hw.comment}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            2 -> {
                item {
                    CleanCard(modifier = Modifier.fillMaxWidth()) {
                        Text("Joriy oylik hisob-kitob", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(8.dp))
                        Text("Belgilangan oylik to'lov: ${formatSoum(snapshot.currentMonthDue)}", style = MaterialTheme.typography.bodyMedium)
                        Text("To'langan summa: ${formatSoum(snapshot.currentMonthPaid)}", style = MaterialTheme.typography.bodyMedium, color = adaptiveSuccessColor())
                        Text(
                            text = "Qolgan qarzdorlik: ${formatSoum(snapshot.currentMonthDebt)}",
                            style = MaterialTheme.typography.titleSmall,
                            color = if (snapshot.currentMonthDebt > 0) MaterialTheme.colorScheme.error else adaptiveSuccessColor()
                        )
                    }
                }
                if (paymentEntries.isEmpty()) {
                    item {
                        EmptyStateCard(
                            title = "To'lovlar tarixi bo'sh",
                            subtitle = "To'lov qabul qilinganda kvitansiya tafsilotlari bu yerda chiqadi."
                        )
                    }
                } else {
                    items(paymentEntries) { p ->
                        CleanCard(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(formatSoum(p.amount), style = MaterialTheme.typography.titleSmall.merge(TabularNumberStyle), fontWeight = FontWeight.Bold, color = adaptiveSuccessColor())
                                    Text("${p.date} • Oy: ${p.month}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                StatusPill(p.type, PrimaryContainerBlue, PrimaryBlue)
                            }
                            if (p.note.isNotBlank()) {
                                Spacer(Modifier.height(4.dp))
                                Text(p.note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }

            else -> {
                if (!isPreviewMode) {
                    item {
                        CleanCard(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Telefon bildirishnomalari",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "To'lov, uy vazifasi, davomat va test natijalari ilova bildirishnomalariga ham keladi.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Switch(
                                    checked = portalLiveAlertsEnabled,
                                    onCheckedChange = { checked ->
                                        if (checked && !hasNotificationPermission) {
                                            onRequestNotificationPermission()
                                        }
                                        onTogglePortalLiveAlerts(checked)
                                    }
                                )
                            }
                            Spacer(Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (!hasNotificationPermission) {
                                    Button(
                                        onClick = onRequestNotificationPermission,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.Default.NotificationsActive, contentDescription = null)
                                        Spacer(Modifier.width(4.dp))
                                        Text("Ruxsat berish")
                                    }
                                }
                                OutlinedButton(
                                    onClick = onSendTestPortalNotification,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Default.NotificationsActive, contentDescription = null)
                                    Spacer(Modifier.width(4.dp))
                                    Text("Sinov xabari")
                                }
                            }
                        }
                    }
                }
                if (alertEntries.isEmpty()) {
                    item {
                        EmptyStateCard(
                            title = "Yangi xabarlar yo'q",
                            subtitle = "Davomat, test natijasi va to'lov eslatmalari shu yerda ko'rinadi."
                        )
                    }
                } else {
                    items(alertEntries) { alert ->
                        CleanCard(modifier = Modifier.fillMaxWidth()) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Notifications, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                StatusPill(alert.type, PrimaryContainerBlue, PrimaryBlue)
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(alert.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(2.dp))
                            Text(alert.message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }

        if (onExitPortal != null && !isPreviewMode) {
            item {
                Spacer(Modifier.height(4.dp))
                OutlinedButton(
                    onClick = onExitPortal,
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Kabinetdan chiqish")
                }
            }
        }
    }
}

private fun buildParentRecommendations(s: ParentPortalSnapshot): List<Pair<String, Boolean>> {
    val list = mutableListOf<Pair<String, Boolean>>()
    if (s.absentCount >= 2 || (s.attendancePercent in 0.1..79.9)) {
        list += "Davomatga alohida e'tibor bering: ${s.absentCount} marta dars qoldirilgan, ${s.lateCount} marta kechikilgan." to true
    }
    if (s.averageTestPercent >= 85.0) {
        list += "A'lo ko'rsatkich! Test natijasi ${String.format(Locale.US, "%.0f%%", s.averageTestPercent)} — murakkabroq bosqichga tayyor." to false
    } else if (s.averageTestPercent in 1.0..69.9) {
        list += "Test ko'rsatkichi ${String.format(Locale.US, "%.0f%%", s.averageTestPercent)} — xato qilingan savollarni takrorlash tavsiya etiladi." to true
    }
    if (s.homeworkCompletionPercent in 0.1..74.9) {
        list += "Uy vazifalari bajarilishi ${String.format(Locale.US, "%.0f%%", s.homeworkCompletionPercent)} — uy nazoratini kuchaytirish foydali bo'ladi." to true
    } else if (s.homeworkCompletionPercent >= 85.0) {
        list += "Uy vazifalariga mas'uliyati yuqori (${String.format(Locale.US, "%.0f%%", s.homeworkCompletionPercent)})." to false
    }
    if (s.currentMonthDebt > 0.0) {
        list += "Joriy oy uchun ${formatSoum(s.currentMonthDebt)} to'lov qarzdorligi mavjud." to true
    } else if (s.currentMonthDue > 0.0) {
        list += "Oylik to'lov to'liq amalga oshirilgan." to false
    }
    if (list.isEmpty()) {
        list += "Barcha ko'rsatkichlar barqaror! Farzandingiz darslarga faol qatnashmoqda." to false
    }
    return list
}

private fun parsePortalTests(json: String): List<PortalTestEntry> {
    return try {
        val arr = JSONArray(json.ifBlank { "[]" })
        List(arr.length()) { i ->
            val o = arr.getJSONObject(i)
            PortalTestEntry(
                title = o.optString("title", "Test"),
                mode = o.optString("mode", "Onlayn"),
                correct = o.optLong("correct", 0L),
                total = o.optLong("total", 0L),
                pct = o.optDouble("pct", 0.0),
                theta = o.optDouble("theta", 0.0),
                wrong = o.optString("wrong", "")
            )
        }
    } catch (_: Exception) {
        emptyList()
    }
}

private fun parsePortalAttendance(json: String): List<PortalAttendanceEntry> {
    return try {
        val arr = JSONArray(json.ifBlank { "[]" })
        List(arr.length()) { i ->
            val o = arr.getJSONObject(i)
            PortalAttendanceEntry(
                date = o.optString("date", ""),
                status = o.optString("status", ""),
                statusKey = o.optString("statusKey", ""),
                note = o.optString("note", "")
            )
        }
    } catch (_: Exception) {
        emptyList()
    }
}

private fun parsePortalHomework(json: String): List<PortalHomeworkEntry> {
    return try {
        val arr = JSONArray(json.ifBlank { "[]" })
        List(arr.length()) { i ->
            val o = arr.getJSONObject(i)
            PortalHomeworkEntry(
                date = o.optString("date", ""),
                title = o.optString("title", ""),
                status = o.optString("status", ""),
                statusKey = o.optString("statusKey", ""),
                score = o.optLong("score", 0L),
                comment = o.optString("comment", "")
            )
        }
    } catch (_: Exception) {
        emptyList()
    }
}

private fun parsePortalPayments(json: String): List<PortalPaymentEntry> {
    return try {
        val arr = JSONArray(json.ifBlank { "[]" })
        List(arr.length()) { i ->
            val o = arr.getJSONObject(i)
            PortalPaymentEntry(
                date = o.optString("date", ""),
                month = o.optString("month", ""),
                amount = o.optDouble("amount", 0.0),
                debt = o.optDouble("debt", 0.0),
                type = o.optString("type", ""),
                note = o.optString("note", "")
            )
        }
    } catch (_: Exception) {
        emptyList()
    }
}

private fun parsePortalAlerts(json: String): List<PortalAlertEntry> {
    return try {
        val arr = JSONArray(json.ifBlank { "[]" })
        List(arr.length()) { i ->
            val o = arr.getJSONObject(i)
            PortalAlertEntry(
                type = o.optString("type", "Xabar"),
                title = o.optString("title", ""),
                message = o.optString("message", "")
            )
        }
    } catch (_: Exception) {
        emptyList()
    }
}
