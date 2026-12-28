package com.example.core

import androidx.compose.ui.graphics.Color
import com.google.firebase.Timestamp
import java.text.SimpleDateFormat
import java.util.Locale
import kotlin.math.abs

fun formatCompactCount(count: Long): String {
    val safe = count.coerceAtLeast(0L)
    return when {
        safe >= 1_000_000_000L -> String.format(Locale.US, "%.1fB", safe / 1_000_000_000.0)
        safe >= 1_000_000L -> String.format(Locale.US, "%.1fM", safe / 1_000_000.0)
        safe >= 1_000L -> String.format(Locale.US, "%.1fK", safe / 1_000.0)
        else -> safe.toString()
    }
}

fun parseHexColor(hex: String?, fallback: Color = Color(0xFFFF1E6E)): Color {
    if (hex.isNullOrBlank()) return fallback
    return try {
        val cleaned = hex.trim().removePrefix("#")
        val value = when (cleaned.length) {
            6 -> 0xFF000000L or cleaned.toLong(16)
            8 -> cleaned.toLong(16)
            else -> return fallback
        }
        Color(value)
    } catch (_: Exception) {
        fallback
    }
}

fun formatRelativeTime(timestamp: Timestamp?): String {
    if (timestamp == null) return "just now"
    val nowMs = System.currentTimeMillis()
    val diffSec = abs(nowMs - timestamp.toDate().time) / 1000L
    return when {
        diffSec < 60L -> "just now"
        diffSec < 3600L -> "${diffSec / 60L}m ago"
        diffSec < 86400L -> "${diffSec / 3600L}h ago"
        diffSec < 604800L -> "${diffSec / 86400L}d ago"
        else -> SimpleDateFormat("MMM d", Locale.US).format(timestamp.toDate())
    }
}

fun formatShortDate(timestamp: Timestamp?): String {
    val date = (timestamp ?: Timestamp.now()).toDate()
    return SimpleDateFormat("MMM d, yyyy", Locale.US).format(date)
}

fun generateYtokId(uid: String): String {
    val clean = uid.filter { it.isLetterOrDigit() }.uppercase(Locale.ROOT)
    val suffix = clean.takeLast(6).padStart(6, '8')
    return "YT-$suffix"
}

fun parseHashtags(raw: String): List<String> {
    return raw.split(",", " ", "\n")
        .map { it.trim().removePrefix("#").lowercase(Locale.ROOT) }
        .filter { it.length in 1..28 && it.all { ch -> ch.isLetterOrDigit() || ch == '_' } }
        .distinct()
        .take(10)
}
