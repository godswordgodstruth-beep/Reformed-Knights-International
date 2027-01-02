package com.example.data

import android.content.Context
import android.content.SharedPreferences
import com.example.ui.theme.ThemeMode

class OrderPreferences(context: Context) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun getThemeMode(): ThemeMode {
        val raw = prefs.getString(KEY_THEME_MODE, ThemeMode.SYSTEM.name)
        return runCatching { ThemeMode.valueOf(raw ?: ThemeMode.SYSTEM.name) }
            .getOrDefault(ThemeMode.SYSTEM)
    }

    fun setThemeMode(mode: ThemeMode) {
        prefs.edit().putString(KEY_THEME_MODE, mode.name).apply()
    }

    fun getChatNickname(): String =
        prefs.getString(KEY_CHAT_NICKNAME, "").orEmpty()

    fun setChatNickname(nickname: String) {
        prefs.edit().putString(KEY_CHAT_NICKNAME, nickname.trim().take(40)).apply()
    }

    fun getOrCreateChatTag(): String {
        val existing = prefs.getString(KEY_CHAT_TAG, "").orEmpty()
        if (existing.isNotBlank()) return existing
        val chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        val generated = (1..4).map { chars.random() }.joinToString("")
        prefs.edit().putString(KEY_CHAT_TAG, generated).apply()
        return generated
    }

    fun getBlockedTags(): Set<String> =
        prefs.getStringSet(KEY_BLOCKED_TAGS, emptySet())?.toSet() ?: emptySet()

    fun blockTag(tag: String) {
        if (tag.isBlank()) return
        val updated = getBlockedTags().toMutableSet().apply { add(tag) }
        prefs.edit().putStringSet(KEY_BLOCKED_TAGS, updated).apply()
    }

    fun clearBlockedTags() {
        prefs.edit().remove(KEY_BLOCKED_TAGS).apply()
    }

    companion object {
        private const val PREFS_NAME = "rki_order_preferences"
        private const val KEY_THEME_MODE = "theme_mode"
        private const val KEY_CHAT_NICKNAME = "chat_nickname"
        private const val KEY_CHAT_TAG = "chat_sender_tag"
        private const val KEY_BLOCKED_TAGS = "chat_blocked_tags"
    }
}

