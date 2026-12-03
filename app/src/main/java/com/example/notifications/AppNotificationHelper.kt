package com.example.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.domain.model.NotificationRecord
import com.example.domain.model.NotificationType
import com.example.domain.model.ParentPortalSnapshot
import org.json.JSONArray
import java.util.Locale
import kotlin.math.abs

data class NotificationSettings(
    val enabled: Boolean = true,
    val paymentsEnabled: Boolean = true,
    val homeworkEnabled: Boolean = true,
    val attendanceEnabled: Boolean = true,
    val testsEnabled: Boolean = true,
    val portalLiveAlertsEnabled: Boolean = true,
    val lastSeenNotificationEpoch: Long = 0L,
    val lastPortalDigest: String = ""
)

object AppNotificationHelper {
    const val CHANNEL_PAYMENTS = "talim_tolov"
    const val CHANNEL_HOMEWORK_ATTENDANCE = "talim_vazifa_davomat"
    const val CHANNEL_TESTS_RASCH = "talim_test_rasch"
    const val CHANNEL_PORTAL_SUMMARY = "talim_kabinet_xulosa"

    const val EXTRA_OPEN_TAB = "extra_open_tab"
    const val TAB_MESSAGES = "tab_messages"
    const val TAB_PORTAL_ALERTS = "portal_alerts"

    private const val GROUP_KEY_TALIM = "com.example.talim_nazorati.ALERTS"
    private const val SUMMARY_NOTIFICATION_ID = 900001
    private const val ACCENT_COLOR_BLUE = 0xFF0A66C2.toInt()

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return

        val channels = listOf(
            NotificationChannel(
                CHANNEL_PAYMENTS,
                "To'lov va qarzdorlik",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Oylik to'lovlar, cheklar va qarzdorlik eslatmalari"
                enableVibration(true)
            },
            NotificationChannel(
                CHANNEL_HOMEWORK_ATTENDANCE,
                "Uy vazifasi va davomat",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Darsga kelmaslik, kechikish va uy vazifasi nazorati"
                enableVibration(true)
            },
            NotificationChannel(
                CHANNEL_TESTS_RASCH,
                "Test natijalari va Rasch",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Onlayn/OMR test ballari va Rasch Theta tahlili"
            },
            NotificationChannel(
                CHANNEL_PORTAL_SUMMARY,
                "Ota-ona kabineti va kunlik xulosa",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Kunlik markaz xulosasi va ota-ona kabineti yangilanishlari"
            }
        )
        manager.createNotificationChannels(channels)
    }

    fun channelIdForType(type: NotificationType): String = when (type) {
        NotificationType.TOLOV_MUDDAT,
        NotificationType.QARZDORLIK -> CHANNEL_PAYMENTS
        NotificationType.DAVOMAT,
        NotificationType.VAZIFA -> CHANNEL_HOMEWORK_ATTENDANCE
        NotificationType.TEST -> CHANNEL_TESTS_RASCH
    }

    fun isCategoryEnabled(type: NotificationType, settings: NotificationSettings): Boolean {
        if (!settings.enabled) return false
        return when (type) {
            NotificationType.TOLOV_MUDDAT,
            NotificationType.QARZDORLIK -> settings.paymentsEnabled
            NotificationType.VAZIFA -> settings.homeworkEnabled
            NotificationType.DAVOMAT -> settings.attendanceEnabled
            NotificationType.TEST -> settings.testsEnabled
        }
    }

    fun filterNewUnreadNotifications(
        notifications: List<NotificationRecord>,
        lastSeenEpoch: Long,
        alreadyDispatchedIds: Set<String>,
        settings: NotificationSettings
    ): List<NotificationRecord> {
        if (!settings.enabled) return emptyList()
        return notifications
            .filter { record ->
                !record.read &&
                    record.id.isNotBlank() &&
                    record.id !in alreadyDispatchedIds &&
                    record.createdAtEpoch > lastSeenEpoch &&
                    isCategoryEnabled(record.typeEnum(), settings)
            }
            .sortedBy { it.createdAtEpoch }
    }

    fun computePortalDigest(snapshot: ParentPortalSnapshot): String {
        val topAlert = firstAlertPair(snapshot.recentAlertsJson)
        val topTest = firstTestSummary(snapshot.recentTestsJson)
        val topHw = firstHomeworkSummary(snapshot.recentHomeworkJson)
        return listOf(
            snapshot.id,
            snapshot.currentMonthDebt.toLong().toString(),
            snapshot.currentMonthPaid.toLong().toString(),
            snapshot.absentCount.toString(),
            snapshot.lateCount.toString(),
            topAlert?.let { "${it.first}|${it.second}" }.orEmpty(),
            topTest.orEmpty(),
            topHw.orEmpty()
        ).joinToString("::")
    }

    fun extractPortalChangeNotification(
        oldDigest: String,
        snapshot: ParentPortalSnapshot
    ): Triple<String, String, NotificationType>? {
        val newDigest = computePortalDigest(snapshot)
        if (oldDigest.isBlank() || oldDigest == newDigest) return null

        val oldParts = oldDigest.split("::")
        val oldDebt = oldParts.getOrNull(1)?.toLongOrNull() ?: 0L
        val oldPaid = oldParts.getOrNull(2)?.toLongOrNull() ?: 0L
        val oldAbsent = oldParts.getOrNull(3)?.toLongOrNull() ?: 0L
        val oldLate = oldParts.getOrNull(4)?.toLongOrNull() ?: 0L
        val oldAlert = oldParts.getOrNull(5).orEmpty()
        val oldTest = oldParts.getOrNull(6).orEmpty()
        val oldHw = oldParts.getOrNull(7).orEmpty()

        val newAlert = firstAlertPair(snapshot.recentAlertsJson)
        val newAlertStr = newAlert?.let { "${it.first}|${it.second}" }.orEmpty()
        if (newAlert != null && newAlertStr != oldAlert && newAlert.first.isNotBlank()) {
            val type = guessTypeFromText("${newAlert.first} ${newAlert.second}")
            return Triple(newAlert.first, newAlert.second, type)
        }

        val newTest = firstTestSummary(snapshot.recentTestsJson).orEmpty()
        if (newTest.isNotBlank() && newTest != oldTest) {
            return Triple(
                "Test natijasi yangilandi",
                "Hurmatli ota-ona, farzandingiz ${snapshot.studentName}ning test natijasi tayyor. $newTest. Batafsil natija va tahlilni ota-ona kabinetida ko'rishingiz mumkin.",
                NotificationType.TEST
            )
        }

        val newHw = firstHomeworkSummary(snapshot.recentHomeworkJson).orEmpty()
        if (newHw.isNotBlank() && newHw != oldHw) {
            return Triple(
                "Uy vazifasi tekshirildi",
                "Hurmatli ota-ona, farzandingiz ${snapshot.studentName}ning uy vazifasi tekshirildi. $newHw. O'qituvchi izohlarini ota-ona kabinetida ko'rishingiz mumkin.",
                NotificationType.VAZIFA
            )
        }

        val newDebt = snapshot.currentMonthDebt.toLong()
        val newPaid = snapshot.currentMonthPaid.toLong()
        if (newPaid > oldPaid) {
            return Triple(
                "To'lov muvaffaqiyatli qayd etildi",
                if (newDebt > 0L) "Rahmat! ${snapshot.studentName} uchun to'lov qabul qilindi. Qolgan to'lov: $newDebt so'm." else "Rahmat! ${snapshot.studentName} uchun joriy oy to'lovi to'liq yopildi.",
                NotificationType.TOLOV_MUDDAT
            )
        }
        if (newDebt > oldDebt && newDebt > 0L) {
            return Triple(
                "Oylik to'lov bo'yicha eslatma",
                "Hurmatli ota-ona, ${snapshot.studentName} uchun joriy oy bo'yicha $newDebt so'm to'lov qoldig'i mavjud. Agar to'lovni amalga oshirgan bo'lsangiz, ushbu eslatmani e'tiborsiz qoldirishingiz mumkin.",
                NotificationType.QARZDORLIK
            )
        }

        if (snapshot.absentCount > oldAbsent || snapshot.lateCount > oldLate) {
            return Triple(
                "Davomat bo'yicha yangilanish",
                "Hurmatli ota-ona, ${snapshot.studentName}ning davomat ma'lumotlari yangilandi. Jami qatnashmagan darslar: ${snapshot.absentCount}, kechikishlar: ${snapshot.lateCount}. Batafsil ma'lumot ota-ona kabinetida.",
                NotificationType.DAVOMAT
            )
        }

        return null
    }

    fun showRecordNotification(
        context: Context,
        record: NotificationRecord,
        settings: NotificationSettings
    ) {
        val type = record.typeEnum()
        if (!isCategoryEnabled(type, settings)) return
        val notifId = stableNotificationId(record.id.ifBlank { "${record.title}_${record.createdAtEpoch}" })
        showCustomNotification(
            context = context,
            notificationId = notifId,
            channelId = channelIdForType(type),
            title = record.title,
            body = record.message,
            categoryLabel = type.labelUz,
            openTabRoute = TAB_MESSAGES,
            postSummary = true
        )
    }

    fun showCustomNotification(
        context: Context,
        notificationId: Int,
        channelId: String,
        title: String,
        body: String,
        categoryLabel: String = "Ta'lim Nazorati",
        openTabRoute: String = TAB_MESSAGES,
        postSummary: Boolean = false
    ) {
        if (!hasNotificationPermission(context)) return
        ensureChannels(context)

        val launchIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_OPEN_TAB, openTabRoute)
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            notificationId,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_stat_talim)
            .setColor(ACCENT_COLOR_BLUE)
            .setContentTitle(title)
            .setContentText(body)
            .setSubText(categoryLabel)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body).setBigContentTitle(title))
            .setPriority(
                if (channelId == CHANNEL_PAYMENTS || channelId == CHANNEL_HOMEWORK_ATTENDANCE) {
                    NotificationCompat.PRIORITY_HIGH
                } else {
                    NotificationCompat.PRIORITY_DEFAULT
                }
            )
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .setGroup(GROUP_KEY_TALIM)

        try {
            val manager = NotificationManagerCompat.from(context)
            manager.notify(notificationId, builder.build())

            if (postSummary) {
                val summary = NotificationCompat.Builder(context, channelId)
                    .setSmallIcon(R.drawable.ic_stat_talim)
                    .setColor(ACCENT_COLOR_BLUE)
                    .setContentTitle("Ta'lim Nazorati")
                    .setContentText("Yangi bildirishnomalar mavjud")
                    .setStyle(
                        NotificationCompat.InboxStyle()
                            .setSummaryText("Ta'lim Nazorati xabarnomalari")
                    )
                    .setGroup(GROUP_KEY_TALIM)
                    .setGroupSummary(true)
                    .setAutoCancel(true)
                    .setContentIntent(pendingIntent)
                    .build()
                manager.notify(SUMMARY_NOTIFICATION_ID, summary)
            }
        } catch (_: SecurityException) {
            // Permission revoked mid-flight
        }
    }

    fun showTestNotification(context: Context) {
        showCustomNotification(
            context = context,
            notificationId = 900105,
            channelId = CHANNEL_PAYMENTS,
            title = "Bildirishnoma tizimi faol!",
            body = "To'lov eslatmalari, uy vazifasi nazorati, davomat va test natijalari endi Android bildirishnomalariga ham keladi.",
            categoryLabel = "Sinov xabari",
            openTabRoute = TAB_MESSAGES,
            postSummary = false
        )
    }

    fun cancelAll(context: Context) {
        try {
            NotificationManagerCompat.from(context).cancelAll()
        } catch (_: Exception) {
        }
    }

    private fun stableNotificationId(key: String): Int {
        val hash = abs(key.hashCode())
        return if (hash == SUMMARY_NOTIFICATION_ID || hash == 0) 900201 else (hash % 800000) + 1000
    }

    private fun guessTypeFromText(text: String): NotificationType {
        val lower = text.lowercase(Locale.ROOT)
        return when {
            "qarz" in lower -> NotificationType.QARZDORLIK
            "to'lov" in lower || "tolov" in lower -> NotificationType.TOLOV_MUDDAT
            "vazifa" in lower || "tayyorgarlik" in lower -> NotificationType.VAZIFA
            "kelmadi" in lower || "kechik" in lower || "davomat" in lower -> NotificationType.DAVOMAT
            else -> NotificationType.TEST
        }
    }

    private fun firstAlertPair(json: String): Pair<String, String>? {
        return try {
            val arr = JSONArray(json.ifBlank { "[]" })
            if (arr.length() == 0) null else {
                val obj = arr.getJSONObject(0)
                obj.optString("title", "") to obj.optString("message", "")
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun firstTestSummary(json: String): String? {
        return try {
            val arr = JSONArray(json.ifBlank { "[]" })
            if (arr.length() == 0) null else {
                val obj = arr.getJSONObject(0)
                val title = obj.optString("title", "Test")
                val correct = obj.optLong("correct", 0L)
                val total = obj.optLong("total", 0L)
                val pct = obj.optDouble("pct", 0.0)
                "$title: $correct/$total (${String.format(Locale.US, "%.1f%%", pct)})"
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun firstHomeworkSummary(json: String): String? {
        return try {
            val arr = JSONArray(json.ifBlank { "[]" })
            if (arr.length() == 0) null else {
                val obj = arr.getJSONObject(0)
                val title = obj.optString("title", "Uy vazifasi")
                val status = obj.optString("status", "")
                val score = obj.optLong("score", 0L)
                "$title — $status ($score/100)"
            }
        } catch (_: Exception) {
            null
        }
    }
}
