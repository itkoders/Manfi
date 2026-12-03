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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.MarkEmailRead
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.data.local.AppThemeMode
import com.example.data.local.LocalBackupEntity
import com.example.data.local.SyncConflictEntity
import com.example.data.local.TelegramConfig
import com.example.domain.model.NotificationRecord
import com.example.domain.model.NotificationType
import com.example.domain.model.UserRole
import com.example.domain.update.AppUpdateChecker
import com.example.domain.update.AppUpdateInfo
import com.example.notifications.NotificationSettings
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
import com.example.ui.theme.adaptiveWarningColor
import com.example.ui.viewmodel.SessionData

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NotificationsScreen(
    data: SessionData,
    notificationSettings: NotificationSettings,
    hasSystemPermission: Boolean,
    onRequestPermission: () -> Unit,
    onMarkRead: (NotificationRecord) -> Unit,
    onMarkAllRead: () -> Unit,
    onSendTelegram: (NotificationRecord) -> Unit,
    onGenerateDebtAlerts: () -> Unit,
    onSendDailySummary: () -> Unit,
    onSendTestNotification: () -> Unit
) {
    var selectedFilterIndex by remember { mutableIntStateOf(0) }
    val filterLabels = listOf("Barchasi", "To'lovlar", "Uy vazifasi", "Davomat", "Testlar")

    val filteredNotifications = remember(data.notifications, selectedFilterIndex) {
        when (selectedFilterIndex) {
            1 -> data.notifications.filter {
                val t = it.typeEnum()
                t == NotificationType.TOLOV_MUDDAT || t == NotificationType.QARZDORLIK
            }
            2 -> data.notifications.filter { it.typeEnum() == NotificationType.VAZIFA }
            3 -> data.notifications.filter { it.typeEnum() == NotificationType.DAVOMAT }
            4 -> data.notifications.filter { it.typeEnum() == NotificationType.TEST }
            else -> data.notifications
        }
    }
    val unreadCount = remember(data.notifications) { data.notifications.count { !it.read } }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (!hasSystemPermission && notificationSettings.enabled) {
            item {
                CleanCard(
                    modifier = Modifier.fillMaxWidth(),
                    accentGlow = WarningAmber
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Android bildirishnomalari ruxsat kutmoqda",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = "To'lov, uy vazifasi va davomat xabarlari telefoningiz bildirishnoma paneliga ham kelishi uchun ruxsat bering.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Button(
                            onClick = onRequestPermission,
                            modifier = Modifier.testTag("grant_notifications_btn")
                        ) {
                            Icon(Icons.Default.NotificationsActive, contentDescription = null)
                            Spacer(Modifier.width(4.dp))
                            Text("Ruxsat")
                        }
                    }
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
                        Text("Xabarnomalar markazi", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "To'lov, uy vazifasi, davomat va test natijalari real vaqtda ilova hamda Android bildirishnomalariga yuboriladi.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    StatusPill(
                        text = if (unreadCount > 0) "$unreadCount yangi" else "Hammasi o'qilgan",
                        containerColor = if (unreadCount > 0) WarningContainer else SuccessContainer,
                        contentColor = if (unreadCount > 0) WarningAmber else SuccessGreen
                    )
                }
                Spacer(Modifier.height(10.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    OutlinedButton(onClick = onGenerateDebtAlerts) {
                        Text("Qarz eslatmasi")
                    }
                    OutlinedButton(onClick = onSendDailySummary) {
                        Icon(Icons.Default.AutoAwesome, contentDescription = null)
                        Spacer(Modifier.width(4.dp))
                        Text("Kunlik xulosa")
                    }
                    OutlinedButton(
                        onClick = onSendTestNotification,
                        modifier = Modifier.testTag("send_test_notification_btn")
                    ) {
                        Icon(Icons.Default.NotificationsActive, contentDescription = null)
                        Spacer(Modifier.width(4.dp))
                        Text("Sinov xabari")
                    }
                    if (unreadCount > 0) {
                        Button(onClick = onMarkAllRead) {
                            Icon(Icons.Default.DoneAll, contentDescription = null)
                            Spacer(Modifier.width(4.dp))
                            Text("Hammasini o'qildi")
                        }
                    }
                }
            }
        }

        item {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                filterLabels.forEachIndexed { idx, label ->
                    FilterChip(
                        selected = selectedFilterIndex == idx,
                        onClick = { selectedFilterIndex = idx },
                        label = { Text(label) },
                        modifier = Modifier.testTag("notif_filter_$idx")
                    )
                }
            }
        }

        if (filteredNotifications.isEmpty()) {
            item {
                EmptyStateCard(
                    title = if (data.notifications.isEmpty()) "Xabarlar yo'q" else "Bu bo'limda xabarlar yo'q",
                    subtitle = "Davomat, uy vazifasi, test yoki to'lov hodisalari sodir bo'lganda bu yerda hamda Android bildirishnomalarida paydo bo'ladi."
                )
            }
        } else {
            items(filteredNotifications, key = { it.id }) { notif ->
                CleanCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        StatusPill(
                            text = notif.typeEnum().labelUz,
                            containerColor = if (notif.read) PrimaryContainerBlue else WarningContainer,
                            contentColor = if (notif.read) PrimaryBlue else WarningAmber
                        )
                        StatusPill(
                            text = if (notif.sentTelegram) "Telegram + Android" else "Ilova + Android",
                            containerColor = if (notif.sentTelegram) SuccessContainer else PrimaryContainerBlue,
                            contentColor = if (notif.sentTelegram) SuccessGreen else PrimaryBlue
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(notif.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(2.dp))
                    Text(notif.message, style = MaterialTheme.typography.bodySmall)
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (!notif.read) {
                            OutlinedButton(onClick = { onMarkRead(notif) }) {
                                Icon(Icons.Default.MarkEmailRead, contentDescription = null)
                                Spacer(Modifier.width(4.dp))
                                Text("O'qildi")
                            }
                        }
                        Button(onClick = { onSendTelegram(notif) }) {
                            Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null)
                            Spacer(Modifier.width(4.dp))
                            Text("Telegramga yuborish")
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    data: SessionData,
    themeMode: AppThemeMode,
    telegramConfig: TelegramConfig,
    notificationSettings: NotificationSettings,
    hasSystemPermission: Boolean,
    conflicts: List<SyncConflictEntity>,
    latestBackup: LocalBackupEntity?,
    onSelectThemeMode: (AppThemeMode) -> Unit,
    onUpdateNotificationSettings: ((NotificationSettings) -> NotificationSettings) -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onSendTestNotification: () -> Unit,
    onSaveWeights: (String, Int, Int, Int, Boolean) -> Unit,
    onAddTeacher: (String, String, String, String, String) -> Unit,
    onSwitchCenter: (String) -> Unit,
    onSaveTelegram: (String, String) -> Unit,
    onCreateBackup: () -> Unit,
    onResolveConflict: (Int, String) -> Unit,
    onSyncAllPortals: () -> Unit,
    availableUpdate: AppUpdateInfo? = null,
    isCheckingUpdate: Boolean = false,
    onCheckForUpdates: (String) -> Unit = {},
    onSaveUpdateConfig: (Long, String, String, String, String) -> Unit = { _, _, _, _, _ -> },
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    val isAdmin = data.isAdmin

    var centerName by remember(data.center.name) { mutableStateOf(data.center.name) }
    var testW by remember(data.center.testWeight) { mutableStateOf(data.center.testWeight.toString()) }
    var attW by remember(data.center.attendanceWeight) { mutableStateOf(data.center.attendanceWeight.toString()) }
    var hwW by remember(data.center.homeworkWeight) { mutableStateOf(data.center.homeworkWeight.toString()) }
    var parentPortal by remember(data.center.parentPortalEnabled) { mutableStateOf(data.center.parentPortalEnabled) }

    var botToken by remember(telegramConfig.botToken) { mutableStateOf(telegramConfig.botToken) }
    var chatId by remember(telegramConfig.chatId) { mutableStateOf(telegramConfig.chatId) }
    var githubUpdateRepo by remember(data.center.githubUpdateRepo) { mutableStateOf(data.center.githubUpdateRepo) }
    var latestVerCode by remember(data.center.latestAppVersionCode) {
        mutableStateOf(if (data.center.latestAppVersionCode > 0L) data.center.latestAppVersionCode.toString() else "")
    }
    var latestVerName by remember(data.center.latestAppVersionName) { mutableStateOf(data.center.latestAppVersionName) }
    var updateDownloadUrl by remember(data.center.updateDownloadUrl) { mutableStateOf(data.center.updateDownloadUrl) }
    var updateNotes by remember(data.center.updateNotes) { mutableStateOf(data.center.updateNotes) }
    var joinCenterId by remember { mutableStateOf("") }
    var showAddTeacher by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // User & Center Info
        item {
            CleanCard(modifier = Modifier.fillMaxWidth()) {
                Text("Foydalanuvchi va markaz", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(6.dp))
                Text("${data.profile.displayName} (${data.profile.email})", style = MaterialTheme.typography.bodyMedium)
                Text("Rol: ${data.profile.roleEnum().labelUz}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                Text("Markaz ID: ${data.center.id}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = joinCenterId,
                        onValueChange = { joinCenterId = it },
                        label = { Text("Boshqa markaz ID (o'qituvchilar)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Button(onClick = { onSwitchCenter(joinCenterId) }) { Text("Ulash") }
                }
            }
        }

        // Light / Dark / System Theme Selector
        item {
            CleanCard(modifier = Modifier.fillMaxWidth()) {
                Text("Ilova mavzusi (Light / Dark rejim)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Qishki qorli yorug' yoki moviy yorug'likli tungi rejimni tanlang.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(8.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AppThemeMode.entries.forEach { mode ->
                        FilterChip(
                            selected = themeMode == mode,
                            onClick = { onSelectThemeMode(mode) },
                            label = { Text(mode.labelUz) },
                            modifier = Modifier.testTag("theme_${mode.name}")
                        )
                    }
                }
            }
        }

        // Android System Notifications Settings
        item {
            CleanCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Ilova bildirishnomalari (Android)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    StatusPill(
                        text = when {
                            !hasSystemPermission -> "Ruxsat kerak"
                            notificationSettings.enabled -> "Faol"
                            else -> "O'chirilgan"
                        },
                        containerColor = if (hasSystemPermission && notificationSettings.enabled) SuccessContainer else WarningContainer,
                        contentColor = if (hasSystemPermission && notificationSettings.enabled) SuccessGreen else WarningAmber
                    )
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "To'lov eslatmalari, uy vazifalari, davomat va test natijalari telefoningiz bildirishnoma paneliga ham yuboriladi.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (!hasSystemPermission) {
                    Spacer(Modifier.height(8.dp))
                    Button(
                        onClick = onRequestNotificationPermission,
                        modifier = Modifier.fillMaxWidth().testTag("settings_grant_notif_btn")
                    ) {
                        Icon(Icons.Default.NotificationsActive, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Bildirishnomalarga ruxsat berish")
                    }
                }
                Spacer(Modifier.height(8.dp))
                NotificationToggleRow(
                    label = "Tizim bildirishnomalarini yoqish",
                    checked = notificationSettings.enabled,
                    onCheckedChange = { checked ->
                        if (checked && !hasSystemPermission) onRequestNotificationPermission()
                        onUpdateNotificationSettings { it.copy(enabled = checked) }
                    }
                )
                NotificationToggleRow(
                    label = "To'lov va qarzdorlik eslatmalari",
                    checked = notificationSettings.paymentsEnabled,
                    enabled = notificationSettings.enabled,
                    onCheckedChange = { checked ->
                        onUpdateNotificationSettings { it.copy(paymentsEnabled = checked) }
                    }
                )
                NotificationToggleRow(
                    label = "Uy vazifasi va tayyorgarlik xabarlari",
                    checked = notificationSettings.homeworkEnabled,
                    enabled = notificationSettings.enabled,
                    onCheckedChange = { checked ->
                        onUpdateNotificationSettings { it.copy(homeworkEnabled = checked) }
                    }
                )
                NotificationToggleRow(
                    label = "Kunlik davomat ogohlantirishlari",
                    checked = notificationSettings.attendanceEnabled,
                    enabled = notificationSettings.enabled,
                    onCheckedChange = { checked ->
                        onUpdateNotificationSettings { it.copy(attendanceEnabled = checked) }
                    }
                )
                NotificationToggleRow(
                    label = "Test natijalari va Rasch tahlili",
                    checked = notificationSettings.testsEnabled,
                    enabled = notificationSettings.enabled,
                    onCheckedChange = { checked ->
                        onUpdateNotificationSettings { it.copy(testsEnabled = checked) }
                    }
                )
                NotificationToggleRow(
                    label = "Ota-ona kabineti jonli xabarlari",
                    checked = notificationSettings.portalLiveAlertsEnabled,
                    enabled = notificationSettings.enabled,
                    onCheckedChange = { checked ->
                        onUpdateNotificationSettings { it.copy(portalLiveAlertsEnabled = checked) }
                    }
                )
                Spacer(Modifier.height(8.dp))
                OutlinedButton(
                    onClick = onSendTestNotification,
                    modifier = Modifier.fillMaxWidth().testTag("settings_test_notif_btn")
                ) {
                    Icon(Icons.Default.NotificationsActive, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Sinov bildirishnomasini yuborish")
                }
            }
        }

        // Grading Weights & Parent Portal Flag
        item {
            CleanCard(modifier = Modifier.fillMaxWidth()) {
                Text("Umumiy baholash tizimi foizlari", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Boshlang'ich: Test 50%, Davomat 25%, Uy vazifasi 25%. Yig'indi 100% bo'lishi shart.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = centerName,
                    onValueChange = { centerName = it },
                    label = { Text("O'quv markazi nomi") },
                    enabled = isAdmin,
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = testW,
                        onValueChange = { testW = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Test %") },
                        enabled = isAdmin,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = attW,
                        onValueChange = { attW = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Davomat %") },
                        enabled = isAdmin,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = hwW,
                        onValueChange = { hwW = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Vazifa %") },
                        enabled = isAdmin,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Ota-ona va o'quvchi kabineti (Kirish kodi orqali faol)", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                    Switch(checked = parentPortal, onCheckedChange = { if (isAdmin) parentPortal = it })
                }
                if (isAdmin) {
                    Spacer(Modifier.height(8.dp))
                    Button(
                        onClick = {
                            onSaveWeights(
                                centerName,
                                testW.toIntOrNull() ?: 50,
                                attW.toIntOrNull() ?: 25,
                                hwW.toIntOrNull() ?: 25,
                                parentPortal
                            )
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Baholash sozlamalarini saqlash")
                    }
                }
                Spacer(Modifier.height(8.dp))
                OutlinedButton(
                    onClick = onSyncAllPortals,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.Sync, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Barcha o'quvchi kabinetlarini sinxronlash")
                }
            }
        }

        // Teachers Management (Admin)
        item {
            CleanCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("O'qituvchilar (${data.teachers.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    if (isAdmin) {
                        OutlinedButton(onClick = { showAddTeacher = true }) {
                            Icon(Icons.Default.PersonAdd, contentDescription = null)
                            Spacer(Modifier.width(4.dp))
                            Text("Qo'shish")
                        }
                    }
                }
                Spacer(Modifier.height(6.dp))
                if (data.teachers.isEmpty()) {
                    Text("Qo'shimcha o'qituvchilar hali qo'shilmagan.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    data.teachers.forEach { t ->
                        Text("• ${t.fullName} — ${t.subject} (${t.email})", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }

        // Telegram Integration
        item {
            CleanCard(modifier = Modifier.fillMaxWidth()) {
                Text("Telegram xabarnoma integratsiyasi", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Bot Token va Chat ID faqat qurilmangizda mahalliy xavfsiz saqlanadi.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(value = botToken, onValueChange = { botToken = it }, label = { Text("Telegram Bot Token") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(value = chatId, onValueChange = { chatId = it }, label = { Text("Telegram Chat ID") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                Button(onClick = { onSaveTelegram(botToken, chatId) }, modifier = Modifier.fillMaxWidth()) {
                    Text("Telegram sozlamalarini saqlash")
                }
            }
        }

        // Local Backup & Sync Conflicts
        item {
            CleanCard(modifier = Modifier.fillMaxWidth()) {
                Text("Zaxiralash va sinxronizatsiya nazorati", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(6.dp))
                Text(
                    text = if (latestBackup != null) "Oxirgi zaxira: ${latestBackup.itemCount} ta yozuv saqlangan." else "Lokal zaxira hali yaratilmagan.",
                    style = MaterialTheme.typography.bodySmall
                )
                Spacer(Modifier.height(8.dp))
                OutlinedButton(onClick = onCreateBackup, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Default.Backup, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Mahalliy zaxira nusxasini yaratish")
                }
                if (conflicts.isNotEmpty()) {
                    Spacer(Modifier.height(10.dp))
                    Text("Sinxronizatsiya ziddiyatlari (${conflicts.count { !it.resolved }} ta faol)", style = MaterialTheme.typography.labelLarge, color = adaptiveWarningColor())
                    conflicts.take(5).forEach { c ->
                        Spacer(Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("${c.collectionName}: ${c.localSummary}", style = MaterialTheme.typography.bodySmall)
                                Text(c.remoteSummary, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            if (!c.resolved) {
                                TextButton(onClick = { onResolveConflict(c.id, "Tasdiqlandi") }) { Text("Hal qilish") }
                            } else {
                                StatusPill("Hal qilindi", SuccessContainer, SuccessGreen)
                            }
                        }
                    }
                }
            }
        }

        // Auto-Update Settings & Check
        item {
            CleanCard(modifier = Modifier.fillMaxWidth()) {
                val hasUpdate = availableUpdate?.hasUpdate == true
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Default.SystemUpdate, contentDescription = null, tint = PrimaryBlue)
                        Spacer(Modifier.width(8.dp))
                        Text("Ilova yangilanishi", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                    StatusPill(
                        text = if (hasUpdate) "Yangi versiya bor" else "v${BuildConfig.VERSION_NAME}",
                        containerColor = if (hasUpdate) WarningContainer else SuccessContainer,
                        contentColor = if (hasUpdate) WarningAmber else SuccessGreen
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Joriy versiya: v${BuildConfig.VERSION_NAME} (kod: ${BuildConfig.VERSION_CODE}). Ilova ochilganda yangilanishlar avtomatik tekshiriladi.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (hasUpdate && availableUpdate != null) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "Yangi versiya: ${availableUpdate.latestVersionName}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = PrimaryBlue
                    )
                    Text(
                        text = availableUpdate.releaseNotes,
                        style = MaterialTheme.typography.bodySmall
                    )
                    Spacer(Modifier.height(8.dp))
                    Button(
                        onClick = { AppUpdateChecker.openUpdateInBrowser(context, availableUpdate.downloadUrl) },
                        modifier = Modifier.fillMaxWidth().testTag("settings_download_update_btn")
                    ) {
                        Icon(Icons.Default.SystemUpdate, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Yangi APK ni yuklab olish")
                    }
                }

                Spacer(Modifier.height(8.dp))
                OutlinedButton(
                    onClick = { onCheckForUpdates(githubUpdateRepo) },
                    enabled = !isCheckingUpdate,
                    modifier = Modifier.fillMaxWidth().testTag("settings_check_update_btn")
                ) {
                    if (isCheckingUpdate) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(8.dp))
                        Text("Tekshirilmoqda...")
                    } else {
                        Icon(Icons.Default.Refresh, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Yangilanishni tekshirish")
                    }
                }

                if (isAdmin) {
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = "Administrator uchun avto-yangilanish sozlamasi",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(
                        value = githubUpdateRepo,
                        onValueChange = { githubUpdateRepo = it },
                        label = { Text("GitHub ombori (Releases tekshiruvi)") },
                        placeholder = { Text("Masalan: username/talim-nazorati") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("settings_github_repo_input")
                    )
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = latestVerCode,
                            onValueChange = { latestVerCode = it.filter { ch -> ch.isDigit() } },
                            label = { Text("Versiya kodi") },
                            placeholder = { Text("2") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = latestVerName,
                            onValueChange = { latestVerName = it },
                            label = { Text("Versiya nomi") },
                            placeholder = { Text("1.1") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(
                        value = updateDownloadUrl,
                        onValueChange = { updateDownloadUrl = it },
                        label = { Text("Yangi APK havolasi (ixtiyoriy, https://...)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(
                        value = updateNotes,
                        onValueChange = { updateNotes = it },
                        label = { Text("Yangilanish izohi") },
                        minLines = 2,
                        maxLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    Button(
                        onClick = {
                            onSaveUpdateConfig(
                                latestVerCode.toLongOrNull() ?: 0L,
                                latestVerName,
                                updateDownloadUrl,
                                updateNotes,
                                githubUpdateRepo
                            )
                        },
                        modifier = Modifier.fillMaxWidth().testTag("settings_save_update_config_btn")
                    ) {
                        Text("Avto-yangilanish sozlamasini saqlash")
                    }
                }
            }
        }

        // User Guide (Foydalanish yo'riqnomasi)
        item {
            CleanCard(modifier = Modifier.fillMaxWidth()) {
                Text("Foydalanish yo'riqnomasi", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "1. Guruhlar va O'quvchilar: Avval Guruhlar bo'limida fan va dars jadvalini yarating, so'ng O'quvchilarni ro'yxatga oling.\n" +
                        "2. Davomat va Vazifa: Har kungi darsda davomat holatini va uy vazifasi tayyorgarlik ballini (0-100) belgilang.\n" +
                        "3. Testlar va OMR: Testni qo'lda yoki .xlsx/.docx dan yuklang. Qog'oz test uchun PDF javob varaqasini chiqaring va OMR skaner orqali tekshiring.\n" +
                        "4. Rasch va Reyting: Yetarli natijalar yig'ilgach Rasch tahlili (Theta, Difficulty, Infit/Outfit MNSQ) avtomatik hisoblanadi.\n" +
                        "5. To'lovlar va Hisobotlar: Oylik to'lovlar hamda qarzdorlikni kuzating va barcha 9 turdagi hisobotlarni Excel/PDF da eksport qiling.\n" +
                        "6. Ota-ona va o'quvchi kabineti: Yangi o'quvchi qo'shilganda ism-familiyasi asosida login va kirish kodi avtomatik yaratiladi. O'quvchi profilidan \"Ota-onaga yuborish\" tugmasi orqali login va kodni ulashing — ota-onalar kirish sahifasida \"Ota-ona kabineti\" bo'limi orqali barcha natijalarni real vaqtda ko'ra oladi.\n" +
                        "7. Android bildirishnomalari: To'lov eslatmalari, uy vazifasi baholari, davomat va test natijalari telefon bildirishnoma paneliga ham yuboriladi.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Sign Out
        item {
            Button(
                onClick = onSignOut,
                colors = ButtonDefaults.buttonColors(containerColor = ErrorContainer, contentColor = ErrorRed),
                modifier = Modifier.fillMaxWidth().height(50.dp).testTag("sign_out_button")
            ) {
                Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Tizimdan chiqish")
            }
        }
    }

    if (showAddTeacher) {
        AddTeacherDialog(
            onDismiss = { showAddTeacher = false },
            onSave = { name, email, phone, subj, uid ->
                onAddTeacher(name, email, phone, subj, uid)
                showAddTeacher = false
            }
        )
    }
}

@Composable
private fun NotificationToggleRow(
    label: String,
    checked: Boolean,
    enabled: Boolean = true,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f)
        )
        Switch(
            checked = checked,
            enabled = enabled,
            onCheckedChange = onCheckedChange
        )
    }
}

@Composable
private fun AddTeacherDialog(
    onDismiss: () -> Unit,
    onSave: (String, String, String, String, String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var subject by remember { mutableStateOf("") }
    var teacherUid by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Yangi o'qituvchi qo'shish") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Ism va familiya *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = email, onValueChange = { email = it }, label = { Text("Email (ixtiyoriy)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("Telefon") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = subject, onValueChange = { subject = it }, label = { Text("Fan") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = teacherUid, onValueChange = { teacherUid = it }, label = { Text("O'qituvchi UID (ixtiyoriy)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(name, email, phone, subject, teacherUid) }) { Text("Qo'shish") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Bekor qilish") } }
    )
}
