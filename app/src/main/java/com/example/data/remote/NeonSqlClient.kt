package com.example.data.remote

import android.util.Log
import com.example.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.URI
import java.util.concurrent.TimeUnit

class NeonSqlException(
    val httpCode: Int,
    val sqlState: String,
    override val message: String,
    cause: Throwable? = null
) : IOException(message, cause)

data class NeonQueryResult(
    val rows: List<JSONObject>,
    val rowCount: Int
)

class NeonSqlClient(
    private val connectionStringProvider: () -> String = { BuildConfig.NEON_DATABASE_URL }
) {
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .writeTimeout(25, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .build()

    private val schemaMutex = Mutex()
    @Volatile
    private var schemaInitialized = false

    fun isConfigured(): Boolean {
        val raw = normalizeConnectionString(connectionStringProvider())
        return raw.isNotBlank() &&
            raw != "NEON_DATABASE_URL_DEFAULT_VALUE" &&
            (raw.startsWith("postgres://", ignoreCase = true) ||
                raw.startsWith("postgresql://", ignoreCase = true))
    }

    private fun resolveEndpointAndConnString(): Pair<String, String> {
        val conn = normalizeConnectionString(connectionStringProvider())
        if (!isConfigured()) {
            throw NeonSqlException(
                httpCode = 0,
                sqlState = "CONFIG_MISSING",
                message = "Neon ma'lumotlar bazasi ulanmagan. AI Studio Secrets yoki GitHub Secrets bo'limiga NEON_DATABASE_URL ni kiriting."
            )
        }
        val host = extractHost(conn)
        if (host.isBlank()) {
            throw NeonSqlException(
                httpCode = 0,
                sqlState = "INVALID_URL",
                message = "NEON_DATABASE_URL manzili noto'g'ri formatda."
            )
        }
        return "https://$host/sql" to conn
    }

    suspend fun ensureSchema() {
        if (schemaInitialized) return
        schemaMutex.withLock {
            if (schemaInitialized) return
            for (ddl in SCHEMA_STATEMENTS) {
                executeRaw(ddl, emptyList())
            }
            schemaInitialized = true
        }
    }

    suspend fun query(sql: String, params: List<Any?> = emptyList()): NeonQueryResult {
        ensureSchema()
        return executeRaw(sql, params)
    }

    private suspend fun executeRaw(sql: String, params: List<Any?>): NeonQueryResult = withContext(Dispatchers.IO) {
        val (endpointUrl, connString) = resolveEndpointAndConnString()
        val paramsArray = JSONArray().apply {
            params.forEach { value ->
                when (value) {
                    null -> put(JSONObject.NULL)
                    is Double -> put(if (value.isFinite()) value else 0.0)
                    is Float -> put(if (value.isFinite()) value.toDouble() else 0.0)
                    is Boolean, is Int, is Long, is String -> put(value)
                    else -> put(value.toString())
                }
            }
        }
        val payload = JSONObject().apply {
            put("query", sql)
            put("params", paramsArray)
        }.toString()

        val request = Request.Builder()
            .url(endpointUrl)
            .post(payload.toRequestBody(JSON_MEDIA_TYPE))
            .header("Content-Type", "application/json; charset=utf-8")
            .header("Neon-Connection-String", connString)
            .build()

        val response = try {
            httpClient.newCall(request).execute()
        } catch (e: IOException) {
            throw NeonSqlException(
                httpCode = 0,
                sqlState = "NETWORK_ERROR",
                message = "Internet aloqasi yo'q yoki Neon serveriga ulanib bo'lmadi.",
                cause = e
            )
        }

        response.use { res ->
            val rawBody = res.body?.string().orEmpty()
            if (!res.isSuccessful) {
                val parsed = try {
                    JSONObject(rawBody)
                } catch (_: Exception) {
                    null
                }
                val pgMsg = parsed?.optString("message").orEmpty().ifBlank { rawBody.take(240) }
                val pgCode = parsed?.optString("code").orEmpty()
                Log.e(TAG, "Neon HTTP ${res.code} ($pgCode): $pgMsg")
                val friendly = when {
                    res.code == 401 || res.code == 403 || pgMsg.contains("password authentication failed", ignoreCase = true) ->
                        "Neon bazasi paroli yoki ulanish ruxsati noto'g'ri (NEON_DATABASE_URL ni tekshiring)."
                    pgCode == "23505" ->
                        "Bu ma'lumot allaqachon mavjud."
                    else ->
                        "Neon bazasi xatoligi (${res.code}): ${pgMsg.ifBlank { "so'rov bajarilmadi" }}"
                }
                throw NeonSqlException(res.code, pgCode, friendly)
            }

            if (rawBody.isBlank()) {
                return@withContext NeonQueryResult(emptyList(), 0)
            }
            val json = JSONObject(rawBody)
            val rowsJson = json.optJSONArray("rows") ?: JSONArray()
            val list = buildList(rowsJson.length()) {
                for (i in 0 until rowsJson.length()) {
                    val obj = rowsJson.optJSONObject(i)
                    if (obj != null) add(obj)
                }
            }
            val rowCount = json.optInt("rowCount", list.size)
            NeonQueryResult(rows = list, rowCount = rowCount)
        }
    }

    companion object {
        private const val TAG = "NeonSqlClient"
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()

        fun normalizeConnectionString(raw: String): String {
            var value = raw.trim()
            if (value.startsWith("psql ", ignoreCase = true)) {
                value = value.removeRange(0, 5).trim()
            }
            if ((value.startsWith("'") && value.endsWith("'")) ||
                (value.startsWith("\"") && value.endsWith("\""))
            ) {
                if (value.length >= 2) {
                    value = value.substring(1, value.length - 1).trim()
                }
            }
            return value
        }

        fun extractHost(connectionString: String): String {
            val clean = normalizeConnectionString(connectionString)
            if (clean.isBlank()) return ""
            val schemeIdx = clean.indexOf("://")
            val afterScheme = if (schemeIdx >= 0) clean.substring(schemeIdx + 3) else clean
            val authority = afterScheme.substringBefore('/').substringBefore('?').substringBefore('#')
            val hostPort = if ('@' in authority) authority.substringAfterLast('@') else authority
            val host = hostPort.substringBefore(':').trim()
            if (host.isNotBlank()) return host
            return try {
                URI(clean).host.orEmpty()
            } catch (_: Exception) {
                ""
            }
        }

        private val SCHEMA_STATEMENTS = listOf(
            """
            CREATE TABLE IF NOT EXISTS centers (
                id TEXT PRIMARY KEY,
                owner_uid TEXT NOT NULL DEFAULT '',
                name TEXT NOT NULL DEFAULT 'Ta''lim Nazorati Markazi',
                member_uids JSONB NOT NULL DEFAULT '[]'::jsonb,
                admin_uids JSONB NOT NULL DEFAULT '[]'::jsonb,
                admin_code_hash TEXT NOT NULL DEFAULT '',
                last_admin_key TEXT NOT NULL DEFAULT '',
                test_weight BIGINT NOT NULL DEFAULT 50,
                attendance_weight BIGINT NOT NULL DEFAULT 25,
                homework_weight BIGINT NOT NULL DEFAULT 25,
                parent_portal_enabled BOOLEAN NOT NULL DEFAULT TRUE,
                last_invite_key TEXT NOT NULL DEFAULT '',
                latest_app_version_code BIGINT NOT NULL DEFAULT 0,
                latest_app_version_name TEXT NOT NULL DEFAULT '',
                update_download_url TEXT NOT NULL DEFAULT '',
                update_notes TEXT NOT NULL DEFAULT '',
                github_update_repo TEXT NOT NULL DEFAULT '',
                version BIGINT NOT NULL DEFAULT 1,
                created_at_epoch BIGINT NOT NULL DEFAULT 0,
                updated_at_epoch BIGINT NOT NULL DEFAULT 0
            )
            """.trimIndent(),
            """
            CREATE TABLE IF NOT EXISTS admin_portals (
                admin_key TEXT PRIMARY KEY,
                center_id TEXT NOT NULL,
                center_name TEXT NOT NULL DEFAULT '',
                owner_uid TEXT NOT NULL DEFAULT '',
                active BOOLEAN NOT NULL DEFAULT TRUE,
                version BIGINT NOT NULL DEFAULT 1,
                created_at_epoch BIGINT NOT NULL DEFAULT 0,
                updated_at_epoch BIGINT NOT NULL DEFAULT 0
            )
            """.trimIndent(),
            """
            CREATE TABLE IF NOT EXISTS teachers (
                id TEXT PRIMARY KEY,
                center_id TEXT NOT NULL,
                owner_uid TEXT NOT NULL DEFAULT '',
                teacher_uid TEXT NOT NULL DEFAULT '',
                member_uids JSONB NOT NULL DEFAULT '[]'::jsonb,
                full_name TEXT NOT NULL DEFAULT '',
                email TEXT NOT NULL DEFAULT '',
                phone TEXT NOT NULL DEFAULT '',
                subject TEXT NOT NULL DEFAULT '',
                active BOOLEAN NOT NULL DEFAULT TRUE,
                portal_login TEXT NOT NULL DEFAULT '',
                portal_code TEXT NOT NULL DEFAULT '',
                invite_key TEXT NOT NULL DEFAULT '',
                last_invite_key TEXT NOT NULL DEFAULT '',
                assigned_group_ids JSONB NOT NULL DEFAULT '[]'::jsonb,
                can_manage_students BOOLEAN NOT NULL DEFAULT TRUE,
                can_manage_tests BOOLEAN NOT NULL DEFAULT TRUE,
                can_manage_payments BOOLEAN NOT NULL DEFAULT FALSE,
                salary_percent DOUBLE PRECISION NOT NULL DEFAULT 40.0,
                version BIGINT NOT NULL DEFAULT 1,
                created_at_epoch BIGINT NOT NULL DEFAULT 0,
                updated_at_epoch BIGINT NOT NULL DEFAULT 0
            )
            """.trimIndent(),
            """
            CREATE TABLE IF NOT EXISTS study_groups (
                id TEXT PRIMARY KEY,
                center_id TEXT NOT NULL,
                owner_uid TEXT NOT NULL DEFAULT '',
                teacher_uid TEXT NOT NULL DEFAULT '',
                member_uids JSONB NOT NULL DEFAULT '[]'::jsonb,
                name TEXT NOT NULL DEFAULT '',
                subject TEXT NOT NULL DEFAULT '',
                teacher_name TEXT NOT NULL DEFAULT '',
                schedule_days TEXT NOT NULL DEFAULT '',
                lesson_time TEXT NOT NULL DEFAULT '',
                assigned_teacher_id TEXT NOT NULL DEFAULT '',
                version BIGINT NOT NULL DEFAULT 1,
                created_at_epoch BIGINT NOT NULL DEFAULT 0,
                updated_at_epoch BIGINT NOT NULL DEFAULT 0
            )
            """.trimIndent(),
            """
            CREATE TABLE IF NOT EXISTS students (
                id TEXT PRIMARY KEY,
                center_id TEXT NOT NULL,
                owner_uid TEXT NOT NULL DEFAULT '',
                teacher_uid TEXT NOT NULL DEFAULT '',
                member_uids JSONB NOT NULL DEFAULT '[]'::jsonb,
                full_name TEXT NOT NULL DEFAULT '',
                phone TEXT NOT NULL DEFAULT '',
                parent_phone TEXT NOT NULL DEFAULT '',
                group_id TEXT NOT NULL DEFAULT '',
                group_name TEXT NOT NULL DEFAULT '',
                subject TEXT NOT NULL DEFAULT '',
                enrolled_date TEXT NOT NULL DEFAULT '',
                monthly_fee DOUBLE PRECISION NOT NULL DEFAULT 0.0,
                discount_percent DOUBLE PRECISION NOT NULL DEFAULT 0.0,
                portal_login TEXT NOT NULL DEFAULT '',
                portal_code TEXT NOT NULL DEFAULT '',
                portal_key TEXT NOT NULL DEFAULT '',
                version BIGINT NOT NULL DEFAULT 1,
                created_at_epoch BIGINT NOT NULL DEFAULT 0,
                updated_at_epoch BIGINT NOT NULL DEFAULT 0
            )
            """.trimIndent(),
            """
            CREATE TABLE IF NOT EXISTS attendance_records (
                id TEXT PRIMARY KEY,
                center_id TEXT NOT NULL,
                owner_uid TEXT NOT NULL DEFAULT '',
                teacher_uid TEXT NOT NULL DEFAULT '',
                member_uids JSONB NOT NULL DEFAULT '[]'::jsonb,
                student_id TEXT NOT NULL DEFAULT '',
                group_id TEXT NOT NULL DEFAULT '',
                date TEXT NOT NULL DEFAULT '',
                month_key TEXT NOT NULL DEFAULT '',
                status TEXT NOT NULL DEFAULT 'KELDI',
                note TEXT NOT NULL DEFAULT '',
                version BIGINT NOT NULL DEFAULT 1,
                created_at_epoch BIGINT NOT NULL DEFAULT 0,
                updated_at_epoch BIGINT NOT NULL DEFAULT 0
            )
            """.trimIndent(),
            """
            CREATE TABLE IF NOT EXISTS homework_records (
                id TEXT PRIMARY KEY,
                center_id TEXT NOT NULL,
                owner_uid TEXT NOT NULL DEFAULT '',
                teacher_uid TEXT NOT NULL DEFAULT '',
                member_uids JSONB NOT NULL DEFAULT '[]'::jsonb,
                student_id TEXT NOT NULL DEFAULT '',
                group_id TEXT NOT NULL DEFAULT '',
                assigned_date TEXT NOT NULL DEFAULT '',
                title TEXT NOT NULL DEFAULT '',
                content TEXT NOT NULL DEFAULT '',
                completion_status TEXT NOT NULL DEFAULT 'BAJARILDI',
                readiness_score BIGINT NOT NULL DEFAULT 100,
                teacher_comment TEXT NOT NULL DEFAULT '',
                version BIGINT NOT NULL DEFAULT 1,
                created_at_epoch BIGINT NOT NULL DEFAULT 0,
                updated_at_epoch BIGINT NOT NULL DEFAULT 0
            )
            """.trimIndent(),
            """
            CREATE TABLE IF NOT EXISTS assessment_tests (
                id TEXT PRIMARY KEY,
                center_id TEXT NOT NULL,
                owner_uid TEXT NOT NULL DEFAULT '',
                teacher_uid TEXT NOT NULL DEFAULT '',
                member_uids JSONB NOT NULL DEFAULT '[]'::jsonb,
                title TEXT NOT NULL DEFAULT '',
                subject TEXT NOT NULL DEFAULT '',
                group_id TEXT NOT NULL DEFAULT '',
                duration_minutes BIGINT NOT NULL DEFAULT 30,
                question_count BIGINT NOT NULL DEFAULT 0,
                questions_json JSONB NOT NULL DEFAULT '[]'::jsonb,
                anchor_calibrated BOOLEAN NOT NULL DEFAULT FALSE,
                version BIGINT NOT NULL DEFAULT 1,
                created_at_epoch BIGINT NOT NULL DEFAULT 0,
                updated_at_epoch BIGINT NOT NULL DEFAULT 0
            )
            """.trimIndent(),
            """
            CREATE TABLE IF NOT EXISTS test_attempts (
                id TEXT PRIMARY KEY,
                center_id TEXT NOT NULL,
                owner_uid TEXT NOT NULL DEFAULT '',
                teacher_uid TEXT NOT NULL DEFAULT '',
                member_uids JSONB NOT NULL DEFAULT '[]'::jsonb,
                attempt_key TEXT NOT NULL DEFAULT '',
                test_id TEXT NOT NULL DEFAULT '',
                test_title TEXT NOT NULL DEFAULT '',
                student_id TEXT NOT NULL DEFAULT '',
                group_id TEXT NOT NULL DEFAULT '',
                mode TEXT NOT NULL DEFAULT 'ONLAYN',
                answers_json JSONB NOT NULL DEFAULT '[]'::jsonb,
                correct_count BIGINT NOT NULL DEFAULT 0,
                wrong_count BIGINT NOT NULL DEFAULT 0,
                percentage DOUBLE PRECISION NOT NULL DEFAULT 0.0,
                wrong_questions_json JSONB NOT NULL DEFAULT '[]'::jsonb,
                uncertain_questions_json JSONB NOT NULL DEFAULT '[]'::jsonb,
                rasch_theta DOUBLE PRECISION NOT NULL DEFAULT 0.0,
                rasch_se DOUBLE PRECISION NOT NULL DEFAULT 0.0,
                submitted_at_epoch BIGINT NOT NULL DEFAULT 0,
                version BIGINT NOT NULL DEFAULT 1,
                created_at_epoch BIGINT NOT NULL DEFAULT 0,
                updated_at_epoch BIGINT NOT NULL DEFAULT 0
            )
            """.trimIndent(),
            """
            CREATE TABLE IF NOT EXISTS payment_records (
                id TEXT PRIMARY KEY,
                center_id TEXT NOT NULL,
                owner_uid TEXT NOT NULL DEFAULT '',
                teacher_uid TEXT NOT NULL DEFAULT '',
                member_uids JSONB NOT NULL DEFAULT '[]'::jsonb,
                student_id TEXT NOT NULL DEFAULT '',
                student_name TEXT NOT NULL DEFAULT '',
                month_key TEXT NOT NULL DEFAULT '',
                monthly_fee DOUBLE PRECISION NOT NULL DEFAULT 0.0,
                discount_amount DOUBLE PRECISION NOT NULL DEFAULT 0.0,
                paid_amount DOUBLE PRECISION NOT NULL DEFAULT 0.0,
                debt_amount DOUBLE PRECISION NOT NULL DEFAULT 0.0,
                payment_date TEXT NOT NULL DEFAULT '',
                payment_type TEXT NOT NULL DEFAULT 'TOLIQ',
                note TEXT NOT NULL DEFAULT '',
                version BIGINT NOT NULL DEFAULT 1,
                created_at_epoch BIGINT NOT NULL DEFAULT 0,
                updated_at_epoch BIGINT NOT NULL DEFAULT 0
            )
            """.trimIndent(),
            """
            CREATE TABLE IF NOT EXISTS notification_records (
                id TEXT PRIMARY KEY,
                center_id TEXT NOT NULL,
                owner_uid TEXT NOT NULL DEFAULT '',
                teacher_uid TEXT NOT NULL DEFAULT '',
                member_uids JSONB NOT NULL DEFAULT '[]'::jsonb,
                student_id TEXT NOT NULL DEFAULT '',
                student_name TEXT NOT NULL DEFAULT '',
                type TEXT NOT NULL DEFAULT 'TEST',
                title TEXT NOT NULL DEFAULT '',
                message TEXT NOT NULL DEFAULT '',
                read BOOLEAN NOT NULL DEFAULT FALSE,
                sent_telegram BOOLEAN NOT NULL DEFAULT FALSE,
                created_at_epoch BIGINT NOT NULL DEFAULT 0,
                version BIGINT NOT NULL DEFAULT 1,
                updated_at_epoch BIGINT NOT NULL DEFAULT 0
            )
            """.trimIndent(),
            """
            CREATE TABLE IF NOT EXISTS parent_portals (
                portal_key TEXT PRIMARY KEY,
                center_id TEXT NOT NULL DEFAULT '',
                center_name TEXT NOT NULL DEFAULT '',
                student_id TEXT NOT NULL DEFAULT '',
                student_name TEXT NOT NULL DEFAULT '',
                group_name TEXT NOT NULL DEFAULT '',
                subject TEXT NOT NULL DEFAULT '',
                teacher_name TEXT NOT NULL DEFAULT '',
                enrolled_date TEXT NOT NULL DEFAULT '',
                portal_login TEXT NOT NULL DEFAULT '',
                parent_portal_enabled BOOLEAN NOT NULL DEFAULT TRUE,
                overall_rating_score DOUBLE PRECISION NOT NULL DEFAULT 0.0,
                average_test_percent DOUBLE PRECISION NOT NULL DEFAULT 0.0,
                attendance_percent DOUBLE PRECISION NOT NULL DEFAULT 0.0,
                homework_completion_percent DOUBLE PRECISION NOT NULL DEFAULT 0.0,
                average_readiness_score DOUBLE PRECISION NOT NULL DEFAULT 0.0,
                rasch_theta DOUBLE PRECISION NOT NULL DEFAULT 0.0,
                has_rasch_theta BOOLEAN NOT NULL DEFAULT FALSE,
                rasch_level_uz TEXT NOT NULL DEFAULT '',
                present_count BIGINT NOT NULL DEFAULT 0,
                absent_count BIGINT NOT NULL DEFAULT 0,
                late_count BIGINT NOT NULL DEFAULT 0,
                excused_count BIGINT NOT NULL DEFAULT 0,
                current_month_due DOUBLE PRECISION NOT NULL DEFAULT 0.0,
                current_month_paid DOUBLE PRECISION NOT NULL DEFAULT 0.0,
                current_month_debt DOUBLE PRECISION NOT NULL DEFAULT 0.0,
                test_scores_history_json JSONB NOT NULL DEFAULT '[]'::jsonb,
                recent_tests_json TEXT NOT NULL DEFAULT '[]',
                recent_attendance_json TEXT NOT NULL DEFAULT '[]',
                recent_homework_json TEXT NOT NULL DEFAULT '[]',
                recent_payments_json TEXT NOT NULL DEFAULT '[]',
                recent_alerts_json TEXT NOT NULL DEFAULT '[]',
                version BIGINT NOT NULL DEFAULT 1,
                created_at_epoch BIGINT NOT NULL DEFAULT 0,
                updated_at_epoch BIGINT NOT NULL DEFAULT 0
            )
            """.trimIndent(),
            "CREATE INDEX IF NOT EXISTS idx_teachers_center ON teachers (center_id)",
            "CREATE INDEX IF NOT EXISTS idx_teachers_invite ON teachers (invite_key)",
            "CREATE INDEX IF NOT EXISTS idx_groups_center ON study_groups (center_id)",
            "CREATE INDEX IF NOT EXISTS idx_students_center ON students (center_id)",
            "CREATE INDEX IF NOT EXISTS idx_students_portal ON students (portal_key)",
            "CREATE INDEX IF NOT EXISTS idx_attendance_center ON attendance_records (center_id)",
            "CREATE INDEX IF NOT EXISTS idx_homework_center ON homework_records (center_id)",
            "CREATE INDEX IF NOT EXISTS idx_tests_center ON assessment_tests (center_id)",
            "CREATE INDEX IF NOT EXISTS idx_attempts_center ON test_attempts (center_id)",
            "CREATE INDEX IF NOT EXISTS idx_payments_center ON payment_records (center_id)",
            "CREATE INDEX IF NOT EXISTS idx_notifications_center ON notification_records (center_id)"
        )
    }
}

internal fun JSONObject.colStr(key: String, default: String = ""): String {
    if (!has(key) || isNull(key)) return default
    val v = opt(key) ?: return default
    return if (v == JSONObject.NULL) default else v.toString()
}

internal fun JSONObject.colLong(key: String, default: Long = 0L): Long {
    if (!has(key) || isNull(key)) return default
    return when (val v = opt(key)) {
        is Number -> v.toLong()
        is String -> v.toLongOrNull() ?: v.toDoubleOrNull()?.toLong() ?: default
        else -> default
    }
}

internal fun JSONObject.colDouble(key: String, default: Double = 0.0): Double {
    if (!has(key) || isNull(key)) return default
    return when (val v = opt(key)) {
        is Number -> v.toDouble()
        is String -> v.toDoubleOrNull() ?: default
        else -> default
    }
}

internal fun JSONObject.colBool(key: String, default: Boolean = false): Boolean {
    if (!has(key) || isNull(key)) return default
    return when (val v = opt(key)) {
        is Boolean -> v
        is Number -> v.toInt() != 0
        is String -> when (v.lowercase()) {
            "true", "t", "1", "yes" -> true
            "false", "f", "0", "no" -> false
            else -> default
        }
        else -> default
    }
}

internal fun JSONObject.colJsonArray(key: String): JSONArray {
    if (!has(key) || isNull(key)) return JSONArray()
    val direct = optJSONArray(key)
    if (direct != null) return direct
    val raw = optString(key, "").trim()
    if (raw.startsWith("[")) {
        return try {
            JSONArray(raw)
        } catch (_: Exception) {
            JSONArray()
        }
    }
    return JSONArray()
}

internal fun JSONObject.colStringList(key: String): List<String> {
    val arr = colJsonArray(key)
    return buildList(arr.length()) {
        for (i in 0 until arr.length()) {
            val item = arr.opt(i)
            if (item != null && item != JSONObject.NULL) {
                add(item.toString())
            }
        }
    }
}

internal fun JSONObject.colLongList(key: String): List<Long> {
    val arr = colJsonArray(key)
    return buildList(arr.length()) {
        for (i in 0 until arr.length()) {
            when (val item = arr.opt(i)) {
                is Number -> add(item.toLong())
                is String -> item.toLongOrNull()?.let(::add)
            }
        }
    }
}

internal fun JSONObject.colDoubleList(key: String): List<Double> {
    val arr = colJsonArray(key)
    return buildList(arr.length()) {
        for (i in 0 until arr.length()) {
            when (val item = arr.opt(i)) {
                is Number -> add(item.toDouble())
                is String -> item.toDoubleOrNull()?.let(::add)
            }
        }
    }
}
