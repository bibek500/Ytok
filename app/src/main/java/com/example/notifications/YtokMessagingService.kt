package com.example.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.YtokPreferences
import com.google.firebase.messaging.FirebaseMessaging
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

private const val FCM_TAG = "YtokFCM"
const val YTOK_NOTIFICATION_CHANNEL_ID = "ytok_social_alerts"

class YtokMessagingService : FirebaseMessagingService() {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onNewToken(token: String) {
        super.onNewToken(token)
        Log.i(FCM_TAG, "FCM token refreshed")
        val prefs = YtokPreferences(applicationContext)
        serviceScope.launch {
            runCatching { prefs.setFcmToken(token) }
        }
    }

    override fun onMessageReceived(message: RemoteMessage) {
        super.onMessageReceived(message)
        val title = message.notification?.title
            ?: message.data["title"]
            ?: getString(R.string.app_name)
        val body = message.notification?.body
            ?: message.data["body"]
            ?: "New activity on Ytok"

        showNotification(applicationContext, title, body)
    }

    companion object {
        fun ensureChannel(context: Context) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val manager = context.getSystemService(NotificationManager::class.java) ?: return
                val channel = NotificationChannel(
                    YTOK_NOTIFICATION_CHANNEL_ID,
                    "Ytok Alerts",
                    NotificationManager.IMPORTANCE_HIGH,
                ).apply {
                    description = "Likes, comments, followers, gifts, messages, and LIVE alerts."
                    enableVibration(true)
                }
                manager.createNotificationChannel(channel)
            }
        }

        fun subscribeUserTopics(context: Context, userId: String) {
            ensureChannel(context)
            runCatching {
                FirebaseMessaging.getInstance().subscribeToTopic("ytok_global")
                val safeTopic = "ytok_user_${userId.filter { it.isLetterOrDigit() || it == '_' }.take(40)}"
                FirebaseMessaging.getInstance().subscribeToTopic(safeTopic)
                FirebaseMessaging.getInstance().token.addOnSuccessListener { token ->
                    CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
                        runCatching { YtokPreferences(context.applicationContext).setFcmToken(token) }
                    }
                }
            }.onFailure {
                Log.w(FCM_TAG, "Topic subscription skipped: ${it.message}")
            }
        }

        private fun showNotification(context: Context, title: String, body: String) {
            ensureChannel(context)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val granted = ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS,
                ) == PackageManager.PERMISSION_GRANTED
                if (!granted) return
            }

            val intent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val pendingIntent = PendingIntent.getActivity(
                context,
                title.hashCode(),
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )

            val notification = NotificationCompat.Builder(context, YTOK_NOTIFICATION_CHANNEL_ID)
                .setSmallIcon(R.mipmap.ic_launcher)
                .setContentTitle(title)
                .setContentText(body)
                .setStyle(NotificationCompat.BigTextStyle().bigText(body))
                .setColor(0xFFFF1E6E.toInt())
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setAutoCancel(true)
                .setContentIntent(pendingIntent)
                .build()

            runCatching {
                NotificationManagerCompat.from(context)
                    .notify(System.currentTimeMillis().toInt(), notification)
            }.onFailure {
                Log.w(FCM_TAG, "Notification display skipped: ${it.message}")
            }
        }
    }
}
