package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import java.text.SimpleDateFormat
import java.util.Locale

enum class AppTab(val label: String) {
    HOME("Home"),
    ARTICLES("Articles"),
    CHAT("Chat"),
    DIRECTORY("Directory"),
    ORDER("Info"),
}

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class ArticleCategory(val label: String) {
    ANNOUNCEMENT("Announcement"),
    REFLECTION("Reflection"),
    COMMUNITY("Community"),
    SERVICE("Service"),
    EVENT_NOTE("Event Note");

    companion object {
        fun fromLabel(raw: String): ArticleCategory =
            entries.firstOrNull { it.label.equals(raw, ignoreCase = true) } ?: COMMUNITY
    }
}

@Keep
@IgnoreExtraProperties
data class MemberPrivateProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val email: String = "",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class DirectoryEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val role: String = "",
    val location: String = "",
    val bio: String = "",
    val contactNote: String = "",
    val visibility: String = VISIBILITY_MEMBERS,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null,
) {
    val listedForMembers: Boolean
        get() = visibility == VISIBILITY_MEMBERS

    companion object {
        const val VISIBILITY_MEMBERS = "members"
        const val VISIBILITY_HIDDEN = "hidden"
    }
}

@Keep
@IgnoreExtraProperties
data class MemberArticle(
    @DocumentId val id: String = "",
    val authorId: String = "",
    val authorName: String = "",
    val title: String = "",
    val category: String = ArticleCategory.COMMUNITY.label,
    val body: String = "",
    val status: String = STATUS_PUBLISHED,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null,
) {
    val excerpt: String
        get() {
            val singleLine = body.trim().replace(Regex("\\s+"), " ")
            return if (singleLine.length <= 160) singleLine else singleLine.take(157).trimEnd() + "…"
        }

    val readMinutes: Int
        get() {
            val words = body.trim().split(Regex("\\s+")).count { it.isNotBlank() }
            return (words / 180).coerceAtLeast(1)
        }

    companion object {
        const val STATUS_PUBLISHED = "published"
    }
}

@Keep
@IgnoreExtraProperties
data class ArticleReport(
    @DocumentId val id: String = "",
    val reporterId: String = "",
    val articleId: String = "",
    val reason: String = "",
    val createdAt: Timestamp? = null,
)

data class CoreValueItem(
    val id: String,
    val title: String,
    val description: String,
)

data class FaqItem(
    val id: String,
    val question: String,
    val answer: String,
)

object OrgContent {
    const val ORG_NAME = "Reformed Knights"
    const val ORG_FULL_NAME = "The Reformed Knights International"
    const val MOTTO = "Bringing the Light of Christ in the midst of darkness."
    const val CONTACT_EMAIL = "Reformedknightsnational@gmail.com"
    const val CONTACT_PHONE_RAW = "4233808353"
    const val CONTACT_PHONE_DISPLAY = "423-380-8353"
    const val OFFICIAL_WEBSITE_URL = "https://sites.google.com/view/reformedknightsofficial"
    const val OFFICIAL_WEBSITE_DISPLAY = "sites.google.com/view/reformedknightsofficial"
    const val ADMIN_EMAIL = "godswordgodstruth@gmail.com"

    val coreValues = listOf(
        CoreValueItem(
            id = "val_christ",
            title = "The Truth and Love of Christ",
            description = "First and always. We carry truth into the world with patience, mercy, and a hand held out.",
        ),
        CoreValueItem(
            id = "val_families",
            title = "A Future for Our Families",
            description = "Faithful families, healthy communities, and children raised with steady values and care.",
        ),
        CoreValueItem(
            id = "val_order",
            title = "Order and Stewardship",
            description = "Showing up honestly where decisions get made and bringing thoughtful proposals instead of only complaints.",
        ),
        CoreValueItem(
            id = "val_reform",
            title = "Reform Over Revenge",
            description = "We would rather fix what is broken than tear it down, correct a course than sink the ship.",
        ),
        CoreValueItem(
            id = "val_love",
            title = "Love Toward All",
            description = "Ending hatred, not just managing it. Treating every neighbor with dignity, fairness, and grace.",
        ),
    )

    val faqItems = listOf(
        FaqItem(
            id = "faq_basics",
            question = "What is Reformed Knights about?",
            answer = "We are a Christian community and fellowship dedicated to carrying the truth and love of Christ into everyday life — serving families, supporting local communities, and choosing reform over revenge.",
        ),
        FaqItem(
            id = "faq_party",
            question = "Are you a political party?",
            answer = "No. We are a community organization focused on faith, character, and constructive local action rather than partisan politics.",
        ),
        FaqItem(
            id = "faq_denomination",
            question = "Are Catholics, Orthodox, and other Christians welcome?",
            answer = "Yes. We are not a single denomination. We welcome fellow Christians in open fellowship and focus on the essentials of Christ, service, and mercy.",
        ),
        FaqItem(
            id = "faq_first_step",
            question = "How do I get started or get involved?",
            answer = "Explore the app anytime — no account or sign-in needed. Tap Email Us or Text Us to reach leadership directly and bring your questions.",
        ),
        FaqItem(
            id = "faq_articles",
            question = "How do I read or submit an article?",
            answer = "Open the Articles tab to read all published articles live — no sign-in needed. Tap Write Article to send your draft straight into the Admin review queue.",
        ),
        FaqItem(
            id = "faq_chat",
            question = "How does Community Chat work?",
            answer = "Open the Chat tab, pick a display name, and join the conversation right away. You can report inappropriate messages or block a sender on your device at any time.",
        ),
        FaqItem(
            id = "faq_privacy",
            question = "Do I need to create an account to use the app?",
            answer = "No. Guests can read published articles, submit drafts for review, and chat without creating an account. Only admins sign in to approve and moderate content.",
        ),
    )

    fun formatTimestamp(timestamp: Timestamp?): String {
        if (timestamp == null) return "Just now"
        val formatter = SimpleDateFormat("MMM d, yyyy", Locale.getDefault())
        return formatter.format(timestamp.toDate())
    }
}
