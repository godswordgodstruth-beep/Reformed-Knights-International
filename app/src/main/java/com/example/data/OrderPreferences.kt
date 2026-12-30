package com.example.data

import android.content.Context
import android.content.SharedPreferences
import com.example.ui.theme.ThemeMode

class OrderPreferences(context: Context) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun getRsvpedEventIds(): Set<String> =
        prefs.getStringSet(KEY_RSVPS, emptySet())?.toSet() ?: emptySet()

    fun setRsvpedEventIds(ids: Set<String>) {
        prefs.edit().putStringSet(KEY_RSVPS, ids).apply()
    }

    fun getFollowedChapterIds(): Set<String> =
        prefs.getStringSet(KEY_FOLLOWED_CHAPTERS, setOf("ch_london", "ch_toronto"))?.toSet()
            ?: emptySet()

    fun setFollowedChapterIds(ids: Set<String>) {
        prefs.edit().putStringSet(KEY_FOLLOWED_CHAPTERS, ids).apply()
    }

    fun getBookmarkedPrincipleIds(): Set<String> =
        prefs.getStringSet(KEY_BOOKMARKED_PRINCIPLES, emptySet())?.toSet() ?: emptySet()

    fun setBookmarkedPrincipleIds(ids: Set<String>) {
        prefs.edit().putStringSet(KEY_BOOKMARKED_PRINCIPLES, ids).apply()
    }

    fun getPledgedVirtueIds(): Set<String> =
        prefs.getStringSet(KEY_PLEDGED_VIRTUES, emptySet())?.toSet() ?: emptySet()

    fun setPledgedVirtueIds(ids: Set<String>) {
        prefs.edit().putStringSet(KEY_PLEDGED_VIRTUES, ids).apply()
    }

    fun getThemeMode(): ThemeMode {
        val raw = prefs.getString(KEY_THEME_MODE, ThemeMode.SYSTEM.name)
        return runCatching { ThemeMode.valueOf(raw ?: ThemeMode.SYSTEM.name) }
            .getOrDefault(ThemeMode.SYSTEM)
    }

    fun setThemeMode(mode: ThemeMode) {
        prefs.edit().putString(KEY_THEME_MODE, mode.name).apply()
    }

    fun getMemberInquiry(): MemberInquiry? {
        val name = prefs.getString(KEY_INQUIRY_NAME, null) ?: return null
        val email = prefs.getString(KEY_INQUIRY_EMAIL, null) ?: return null
        val chapterId = prefs.getString(KEY_INQUIRY_CHAPTER, "ch_london") ?: "ch_london"
        val interest = prefs.getString(KEY_INQUIRY_INTEREST, OrderRepository.interestAreas.first())
            ?: OrderRepository.interestAreas.first()
        val date = prefs.getString(KEY_INQUIRY_DATE, "") ?: ""
        return MemberInquiry(
            fullName = name,
            email = email,
            preferredChapterId = chapterId,
            interestArea = interest,
            submittedDate = date,
        )
    }

    fun setMemberInquiry(inquiry: MemberInquiry?) {
        val editor = prefs.edit()
        if (inquiry == null) {
            editor.remove(KEY_INQUIRY_NAME)
                .remove(KEY_INQUIRY_EMAIL)
                .remove(KEY_INQUIRY_CHAPTER)
                .remove(KEY_INQUIRY_INTEREST)
                .remove(KEY_INQUIRY_DATE)
        } else {
            editor.putString(KEY_INQUIRY_NAME, inquiry.fullName)
                .putString(KEY_INQUIRY_EMAIL, inquiry.email)
                .putString(KEY_INQUIRY_CHAPTER, inquiry.preferredChapterId)
                .putString(KEY_INQUIRY_INTEREST, inquiry.interestArea)
                .putString(KEY_INQUIRY_DATE, inquiry.submittedDate)
        }
        editor.apply()
    }

    companion object {
        private const val PREFS_NAME = "rki_order_preferences"
        private const val KEY_RSVPS = "rsvped_events"
        private const val KEY_FOLLOWED_CHAPTERS = "followed_chapters"
        private const val KEY_BOOKMARKED_PRINCIPLES = "bookmarked_principles"
        private const val KEY_PLEDGED_VIRTUES = "pledged_virtues"
        private const val KEY_THEME_MODE = "theme_mode"
        private const val KEY_INQUIRY_NAME = "inquiry_name"
        private const val KEY_INQUIRY_EMAIL = "inquiry_email"
        private const val KEY_INQUIRY_CHAPTER = "inquiry_chapter"
        private const val KEY_INQUIRY_INTEREST = "inquiry_interest"
        private const val KEY_INQUIRY_DATE = "inquiry_date"
    }
}
