package com.example.data.remote

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.concurrent.TimeUnit

object TelegramService {

    private val client = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .build()

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    suspend fun sendMessage(
        botToken: String,
        chatId: String,
        title: String,
        body: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val cleanToken = botToken.trim()
        val cleanChatId = chatId.trim()
        if (cleanToken.isBlank() || cleanChatId.isBlank()) {
            return@withContext Result.failure(
                IllegalStateException("Telegram Bot Token va Chat ID sozlamalarda kiritilmagan.")
            )
        }
        return@withContext try {
            val payload = JSONObject().apply {
                put("chat_id", cleanChatId)
                put("text", "📚 TA'LIM NAZORATI\n\n$title\n$body")
            }.toString()

            val request = Request.Builder()
                .url("https://api.telegram.org/bot$cleanToken/sendMessage")
                .post(payload.toRequestBody(jsonMediaType))
                .build()

            client.newCall(request).execute().use { response ->
                if (response.isSuccessful) {
                    Result.success(Unit)
                } else {
                    Result.failure(
                        IllegalStateException("Telegram API xatosi (${response.code})")
                    )
                }
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
