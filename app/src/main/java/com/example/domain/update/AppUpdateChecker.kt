package com.example.domain.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.example.domain.model.TutoringCenter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.concurrent.TimeUnit

data class AppUpdateInfo(
    val hasUpdate: Boolean,
    val currentVersionCode: Int,
    val currentVersionName: String,
    val latestVersionCode: Int,
    val latestVersionName: String,
    val downloadUrl: String,
    val releaseNotes: String,
    val sourceLabel: String = ""
)

object AppUpdateChecker {

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(10, TimeUnit.SECONDS)
            .build()
    }

    private val repoRegex = Regex("^[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+$")

    fun isSafeHttpsUrl(raw: String): Boolean {
        val trimmed = raw.trim()
        if (trimmed.isEmpty() || trimmed.any { it.isWhitespace() || it.isISOControl() }) return false
        return trimmed.startsWith("https://", ignoreCase = true) && trimmed.length > 10
    }

    fun normalizeGithubRepo(raw: String): String {
        val trimmed = raw.trim()
            .removePrefix("https://github.com/")
            .removePrefix("http://github.com/")
            .removePrefix("github.com/")
            .trim('/')
            .removeSuffix(".git")
        return if (repoRegex.matches(trimmed)) trimmed else ""
    }

    fun compareSemanticVersions(candidate: String, current: String): Int {
        val a = parseVersionNumbers(candidate)
        val b = parseVersionNumbers(current)
        if (a.isEmpty() && b.isEmpty()) return 0
        val maxLen = maxOf(a.size, b.size)
        for (i in 0 until maxLen) {
            val av = a.getOrElse(i) { 0 }
            val bv = b.getOrElse(i) { 0 }
            if (av != bv) return av.compareTo(bv)
        }
        return 0
    }

    fun estimateVersionCode(versionLabel: String): Int {
        val nums = parseVersionNumbers(versionLabel)
        if (nums.isEmpty()) return 0
        val major = nums.getOrElse(0) { 0 }
        val minor = nums.getOrElse(1) { 0 }
        val patch = nums.getOrElse(2) { 0 }
        return (major * 10000 + minor * 100 + patch).coerceAtLeast(1)
    }

    private fun parseVersionNumbers(raw: String): List<Int> {
        val clean = raw.trim().removePrefix("v").removePrefix("V")
        if (clean.isBlank()) return emptyList()
        return Regex("\\d+").findAll(clean).mapNotNull { it.value.toIntOrNull() }.take(4).toList()
    }

    fun resolveCenterUpdate(
        center: TutoringCenter,
        currentCode: Int,
        currentName: String
    ): AppUpdateInfo? {
        val url = center.updateDownloadUrl.trim()
        if (!isSafeHttpsUrl(url)) return null

        val remoteCode = center.latestAppVersionCode.toInt().coerceAtLeast(0)
        val remoteName = center.latestAppVersionName.trim()
        val codeNewer = remoteCode > currentCode
        val nameNewer = remoteName.isNotBlank() && compareSemanticVersions(remoteName, currentName) > 0
        if (!codeNewer && !nameNewer) return null

        val displayVersion = remoteName.ifBlank { "v$remoteCode" }
        return AppUpdateInfo(
            hasUpdate = true,
            currentVersionCode = currentCode,
            currentVersionName = currentName,
            latestVersionCode = maxOf(remoteCode, currentCode),
            latestVersionName = displayVersion,
            downloadUrl = url,
            releaseNotes = center.updateNotes.trim().ifBlank {
                "Ilovaning yangi versiyasi ($displayVersion) tayyor. Yuklab olib o‘rnatishingiz mumkin."
            },
            sourceLabel = "Markaz yangilanishi"
        )
    }

    suspend fun checkGithubLatestRelease(
        repoInput: String,
        currentCode: Int,
        currentName: String
    ): Result<AppUpdateInfo> = withContext(Dispatchers.IO) {
        val slug = normalizeGithubRepo(repoInput)
        if (slug.isBlank()) {
            return@withContext Result.failure(
                IllegalArgumentException("GitHub ombori formati noto'g'ri (masalan: username/talim-nazorati).")
            )
        }
        try {
            val request = Request.Builder()
                .url("https://api.github.com/repos/$slug/releases/latest")
                .header("Accept", "application/vnd.github+json")
                .header("User-Agent", "TalimNazorati-Android")
                .build()

            client.newCall(request).execute().use { response ->
                if (response.code == 404) {
                    return@withContext Result.success(
                        AppUpdateInfo(
                            hasUpdate = false,
                            currentVersionCode = currentCode,
                            currentVersionName = currentName,
                            latestVersionCode = currentCode,
                            latestVersionName = currentName,
                            downloadUrl = "",
                            releaseNotes = "Hozircha GitHub Releases bo'limida yangi reliz topilmadi.",
                            sourceLabel = "GitHub Releases"
                        )
                    )
                }
                if (!response.isSuccessful) {
                    return@withContext Result.failure(
                        IllegalStateException("GitHub serveridan javob olinmadi (kod: ${response.code}).")
                    )
                }
                val bodyStr = response.body?.string().orEmpty()
                val json = JSONObject(bodyStr)
                val tagName = json.optString("tag_name", "").trim()
                val releaseTitle = json.optString("name", tagName).trim()
                val releaseBody = json.optString("body", "").trim()
                val htmlUrl = json.optString("html_url", "").trim()

                var apkDownloadUrl = ""
                val assets = json.optJSONArray("assets")
                if (assets != null) {
                    for (i in 0 until assets.length()) {
                        val asset = assets.optJSONObject(i) ?: continue
                        val name = asset.optString("name", "")
                        val browserUrl = asset.optString("browser_download_url", "").trim()
                        if (name.endsWith(".apk", ignoreCase = true) && isSafeHttpsUrl(browserUrl)) {
                            apkDownloadUrl = browserUrl
                            break
                        }
                    }
                }
                val targetUrl = when {
                    isSafeHttpsUrl(apkDownloadUrl) -> apkDownloadUrl
                    isSafeHttpsUrl(htmlUrl) -> htmlUrl
                    else -> ""
                }

                val cleanTag = tagName.removePrefix("v").removePrefix("V").ifBlank { releaseTitle }
                val estimatedCode = estimateVersionCode(cleanTag)
                val isNewer = (cleanTag.isNotBlank() && compareSemanticVersions(cleanTag, currentName) > 0) ||
                    (estimatedCode > currentCode && compareSemanticVersions(cleanTag, currentName) >= 0 && cleanTag != currentName)

                Result.success(
                    AppUpdateInfo(
                        hasUpdate = isNewer && isSafeHttpsUrl(targetUrl),
                        currentVersionCode = currentCode,
                        currentVersionName = currentName,
                        latestVersionCode = maxOf(estimatedCode, currentCode),
                        latestVersionName = tagName.ifBlank { releaseTitle.ifBlank { currentName } },
                        downloadUrl = targetUrl,
                        releaseNotes = releaseBody.ifBlank {
                            if (isNewer) "GitHub Releases orqali yangi versiya chiqarildi." else "Sizda eng so'nggi versiya o'rnatilgan."
                        },
                        sourceLabel = "GitHub Releases ($slug)"
                    )
                )
            }
        } catch (e: Exception) {
            Result.failure(IllegalStateException(e.localizedMessage ?: "Yangilanishni tekshirishda xatolik."))
        }
    }

    fun openUpdateInBrowser(context: Context, url: String): Boolean {
        if (!isSafeHttpsUrl(url)) return false
        return try {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url.trim())).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        } catch (_: Exception) {
            false
        }
    }
}
