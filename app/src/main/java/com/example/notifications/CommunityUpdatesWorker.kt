package com.example.notifications

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.data.OrderPreferences
import com.example.data.SupabaseRepository

class CommunityUpdatesWorker(
    appContext: Context,
    workerParams: WorkerParameters,
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        val prefs = OrderPreferences(applicationContext)
        if (!prefs.isNotificationsEnabled()) return Result.success()
        if (!CommunityNotificationHelper.hasNotificationPermission(applicationContext)) {
            return Result.success()
        }

        val repository = SupabaseRepository()
        if (!repository.isConfigured) return Result.success()

        val myTag = prefs.getOrCreateChatTag()
        val blockedTags = prefs.getBlockedTags()

        // Check for new chat messages
        val lastChatId = prefs.getLastSeenChatId()
        repository.fetchChatMessages().onSuccess { messages ->
            val newest = messages.lastOrNull()
            if (newest != null && newest.id.isNotBlank()) {
                if (lastChatId.isNotBlank() &&
                    newest.id != lastChatId &&
                    newest.senderTag != myTag &&
                    newest.senderTag !in blockedTags
                ) {
                    CommunityNotificationHelper.showChatNotification(
                        context = applicationContext,
                        senderName = newest.senderName,
                        body = newest.body,
                    )
                }
                prefs.setLastSeenChatId(newest.id)
            }
        }

        // Check for newly published articles
        val lastArticleId = prefs.getLastSeenArticleId()
        repository.fetchPublishedArticles().onSuccess { articles ->
            val newest = articles.firstOrNull()
            if (newest != null && newest.id.isNotBlank()) {
                if (lastArticleId.isNotBlank() && newest.id != lastArticleId) {
                    CommunityNotificationHelper.showArticleNotification(
                        context = applicationContext,
                        title = newest.title,
                        authorName = newest.authorName,
                    )
                }
                prefs.setLastSeenArticleId(newest.id)
            }
        }

        return Result.success()
    }
}
