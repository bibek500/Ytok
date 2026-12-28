package com.example.live

import android.util.Log
import com.example.BuildConfig
import com.example.payments.NepalPaymentConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL

private const val AGORA_TAG = "YtokAgora"

data class AgoraChannelSession(
    val channelName: String,
    val appIdConfigured: Boolean,
    val tokenServerConfigured: Boolean,
    val rtcToken: String = "",
    val statusMessage: String,
)

object AgoraLiveConfig {
    val appId: String
        get() = runCatching { BuildConfig.AGORA_APP_ID }.getOrDefault("").trim()

    fun isAppIdConfigured(): Boolean {
        return appId.isNotBlank() && !appId.startsWith("MY_", ignoreCase = true)
    }

    fun channelNameForStream(streamId: String): String {
        val safe = streamId.filter { it.isLetterOrDigit() || it == '_' }.take(28)
        return "ytok_live_${safe.ifBlank { "room" }}"
    }

    /**
     * Fetches a short-lived Agora RTC token from your secure backend ({PAYMENT_BACKEND_BASE_URL}/agora/token).
     * Never stores Agora App Certificate inside the Android APK.
     */
    suspend fun prepareSession(
        streamId: String,
        userId: String,
        isHost: Boolean,
    ): AgoraChannelSession {
        val channel = channelNameForStream(streamId)
        val hasAppId = isAppIdConfigured()
        val hasBackend = NepalPaymentConfig.isBackendConfigured()

        if (!hasAppId) {
            return AgoraChannelSession(
                channelName = channel,
                appIdConfigured = false,
                tokenServerConfigured = hasBackend,
                statusMessage = "Set AGORA_APP_ID in AI Studio Secrets & deploy /agora/token to stream live video/audio. Chat, hearts, and gifts are live now on Firestore.",
            )
        }
        if (!hasBackend) {
            return AgoraChannelSession(
                channelName = channel,
                appIdConfigured = true,
                tokenServerConfigured = false,
                statusMessage = "AGORA_APP_ID detected for channel $channel. Connect PAYMENT_BACKEND_BASE_URL (/agora/token) for secure RTC tokens.",
            )
        }

        val tokenResult = withContext(Dispatchers.IO) {
            runCatching {
                val url = URL("${NepalPaymentConfig.backendBaseUrl}/agora/token")
                val conn = (url.openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    connectTimeout = 10_000
                    readTimeout = 10_000
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json")
                }
                val body = JSONObject().apply {
                    put("channelName", channel)
                    put("uid", userId)
                    put("role", if (isHost) "publisher" else "subscriber")
                }.toString()
                OutputStreamWriter(conn.outputStream).use { it.write(body) }
                val code = conn.responseCode
                val text = (if (code in 200..299) conn.inputStream else conn.errorStream)
                    ?.bufferedReader()?.use { it.readText() }.orEmpty()
                conn.disconnect()
                if (code !in 200..299) error("Token server HTTP $code")
                JSONObject(text).optString("token").ifBlank { error("Missing token in response") }
            }
        }

        return tokenResult.fold(
            onSuccess = { token ->
                AgoraChannelSession(
                    channelName = channel,
                    appIdConfigured = true,
                    tokenServerConfigured = true,
                    rtcToken = token,
                    statusMessage = "Agora RTC token ready for $channel",
                )
            },
            onFailure = { err ->
                Log.w(AGORA_TAG, "Agora token fetch failed: ${err.message}")
                AgoraChannelSession(
                    channelName = channel,
                    appIdConfigured = true,
                    tokenServerConfigured = true,
                    statusMessage = "Could not reach /agora/token (${err.localizedMessage ?: "error"}). Real-time chat & gifts remain active.",
                )
            },
        )
    }
}
