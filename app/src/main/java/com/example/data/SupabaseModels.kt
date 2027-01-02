package com.example.data

import com.example.BuildConfig
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

data class SupabaseArticle(
    val id: String = "",
    val authorName: String = "",
    val title: String = "",
    val category: String = ArticleCategory.COMMUNITY.label,
    val body: String = "",
    val status: String = STATUS_PENDING,
    val authorId: String? = null,
    val createdAtIso: String = "",
    val updatedAtIso: String = "",
) {
    val excerpt: String
        get() {
            val singleLine = body.trim().replace(Regex("\\s+"), " ")
            return if (singleLine.length <= 150) singleLine else singleLine.take(147).trimEnd() + "…"
        }

    val readMinutes: Int
        get() {
            val words = body.trim().split(Regex("\\s+")).count { it.isNotBlank() }
            return (words / 180).coerceAtLeast(1)
        }

    val formattedDate: String
        get() = formatSupabaseDate(createdAtIso)

    companion object {
        const val STATUS_PENDING = "pending"
        const val STATUS_PUBLISHED = "published"
    }
}

data class ChatMessage(
    val id: String = "",
    val senderName: String = "",
    val senderTag: String = "",
    val body: String = "",
    val isAdmin: Boolean = false,
    val createdAtIso: String = "",
) {
    val formattedTime: String
        get() = formatSupabaseTime(createdAtIso)
}

data class TypingEntry(
    val senderTag: String = "",
    val senderName: String = "",
    val updatedAtIso: String = "",
)

data class BannedSender(
    val senderTag: String = "",
    val senderName: String = "",
    val reason: String = "",
    val createdAtIso: String = "",
) {
    val formattedDate: String
        get() = formatSupabaseDate(createdAtIso)
}

data class ContentReport(
    val id: String = "",
    val targetType: String = TYPE_CHAT,
    val targetId: String = "",
    val reason: String = "",
    val createdAtIso: String = "",
) {
    val formattedDate: String
        get() = formatSupabaseDate(createdAtIso)

    companion object {
        const val TYPE_ARTICLE = "article"
        const val TYPE_CHAT = "chat"
    }
}

data class SupabaseAdminSession(
    val accessToken: String,
    val userId: String,
    val email: String,
    val isAdmin: Boolean,
)

object SupabaseConfig {
    val rawUrl: String
        get() = BuildConfig.SUPABASE_URL.trim().trimEnd('/')

    val anonKey: String
        get() = BuildConfig.SUPABASE_ANON_KEY.trim()

    val isConfigured: Boolean
        get() = rawUrl.startsWith("https://") &&
            !rawUrl.contains("YOUR_PROJECT_REF", ignoreCase = true) &&
            anonKey.isNotEmpty() &&
            !anonKey.contains("YOUR_SUPABASE_ANON_KEY", ignoreCase = true)
}

private val isoParsers = listOf(
    "yyyy-MM-dd'T'HH:mm:ss.SSSSSSXXX",
    "yyyy-MM-dd'T'HH:mm:ss.SSSXXX",
    "yyyy-MM-dd'T'HH:mm:ssXXX",
    "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",
    "yyyy-MM-dd'T'HH:mm:ss'Z'",
)

private fun parseIsoDate(iso: String): java.util.Date? {
    if (iso.isBlank()) return null
    val normalized = if (iso.contains("+00:00")) iso.replace("+00:00", "Z") else iso
    for (pattern in isoParsers) {
        try {
            val parser = SimpleDateFormat(pattern, Locale.US).apply {
                timeZone = TimeZone.getTimeZone("UTC")
            }
            val parsed = parser.parse(normalized)
            if (parsed != null) return parsed
        } catch (_: Exception) {
            // Try next format
        }
    }
    return null
}

fun formatSupabaseDate(iso: String): String {
    val date = parseIsoDate(iso) ?: return "Recent"
    return SimpleDateFormat("MMM d, yyyy", Locale.getDefault()).format(date)
}

fun formatSupabaseTime(iso: String): String {
    val date = parseIsoDate(iso) ?: return "Just now"
    return SimpleDateFormat("MMM d · h:mm a", Locale.getDefault()).format(date)
}
