package com.example.data

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

class SupabaseRepository {
    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()
    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .writeTimeout(20, TimeUnit.SECONDS)
        .build()

    private val _adminSession = MutableStateFlow<SupabaseAdminSession?>(null)
    val adminSession: StateFlow<SupabaseAdminSession?> = _adminSession.asStateFlow()

    val isConfigured: Boolean
        get() = SupabaseConfig.isConfigured

    private fun baseHeaders(accessToken: String? = null): Request.Builder {
        val builder = Request.Builder()
            .header("apikey", SupabaseConfig.anonKey)
            .header("Content-Type", "application/json")
            .header("Accept", "application/json")
        val userToken = accessToken?.takeIf { it.isNotBlank() }
        if (userToken != null) {
            builder.header("Authorization", "Bearer $userToken")
        } else if (SupabaseConfig.anonKey.count { it == '.' } == 2) {
            builder.header("Authorization", "Bearer ${SupabaseConfig.anonKey}")
        }
        return builder
    }

    private fun requireConfigured() {
        if (!SupabaseConfig.isConfigured) {
            throw IllegalStateException(
                "Supabase is not connected yet. Add SUPABASE_URL and SUPABASE_ANON_KEY in Secrets to turn on live articles and chat."
            )
        }
    }

    private fun buildRestUrl(table: String, params: List<Pair<String, String>> = emptyList()): String {
        val base = "${SupabaseConfig.rawUrl}/rest/v1/$table".toHttpUrlOrNull()
            ?: throw IllegalStateException("Invalid SUPABASE_URL configuration.")
        val builder = base.newBuilder()
        params.forEach { (k, v) -> builder.addQueryParameter(k, v) }
        return builder.build().toString()
    }

    private fun parseError(body: String, code: Int): String {
        return try {
            val obj = JSONObject(body)
            obj.optString("msg").takeIf { it.isNotBlank() }
                ?: obj.optString("error_description").takeIf { it.isNotBlank() }
                ?: obj.optString("message").takeIf { it.isNotBlank() }
                ?: "Request failed ($code)."
        } catch (_: Exception) {
            when (code) {
                401, 403 -> "Permission denied. Check your sign-in and database setup."
                404 -> "Database table not found yet. Run supabase_schema.sql in Supabase first."
                else -> "Request failed ($code)."
            }
        }
    }

    private suspend fun executeString(request: Request): Result<String> = withContext(Dispatchers.IO) {
        try {
            client.newCall(request).execute().use { response ->
                val text = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    Result.failure(IOException(parseError(text, response.code)))
                } else {
                    Result.success(text)
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: IOException) {
            Result.failure(IOException(e.message ?: "Network error. Check your connection."))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // ---------------------------------------------------------
    // Public Articles (No sign-in needed to read or submit pending)
    // ---------------------------------------------------------
    suspend fun fetchPublishedArticles(): Result<List<SupabaseArticle>> {
        return runCatching {
            requireConfigured()
            val url = buildRestUrl(
                table = "articles",
                params = listOf(
                    "select" to "id,author_name,title,category,body,status,author_id,created_at,updated_at",
                    "status" to "eq.published",
                    "order" to "created_at.desc",
                    "limit" to "100",
                ),
            )
            val request = baseHeaders().url(url).get().build()
            val body = executeString(request).getOrThrow()
            parseArticles(body)
        }
    }

    suspend fun submitGuestArticle(
        authorName: String,
        title: String,
        category: ArticleCategory,
        bodyText: String,
    ): Result<Unit> {
        return runCatching {
            requireConfigured()
            val cleanAuthor = authorName.trim()
            val cleanTitle = title.trim()
            val cleanBody = bodyText.trim()
            require(cleanAuthor.length in 2..80) { "Please enter your name (2–80 characters)." }
            require(cleanTitle.length in 3..120) { "Title must be 3–120 characters." }
            require(cleanBody.length in 10..5000) { "Article must be 10–5,000 characters." }

            val payload = JSONObject().apply {
                put("author_name", cleanAuthor)
                put("title", cleanTitle)
                put("category", category.label)
                put("body", cleanBody)
                put("status", SupabaseArticle.STATUS_PENDING)
            }.toString()

            val request = baseHeaders()
                .header("Prefer", "return=minimal")
                .url(buildRestUrl("articles"))
                .post(payload.toRequestBody(jsonMediaType))
                .build()
            executeString(request).getOrThrow()
        }
    }

    // ---------------------------------------------------------
    // Public Community Chat (No sign-in needed)
    // ---------------------------------------------------------
    suspend fun fetchChatMessages(): Result<List<ChatMessage>> {
        return runCatching {
            requireConfigured()
            val url = buildRestUrl(
                table = "chat_messages",
                params = listOf(
                    "select" to "id,sender_name,sender_tag,body,is_admin,created_at",
                    "order" to "created_at.asc",
                    "limit" to "120",
                ),
            )
            val request = baseHeaders().url(url).get().build()
            val body = executeString(request).getOrThrow()
            parseChatMessages(body)
        }
    }

    suspend fun sendChatMessage(
        senderName: String,
        senderTag: String,
        messageText: String,
        postAsAdmin: Boolean = false,
    ): Result<Unit> {
        return runCatching {
            requireConfigured()
            val cleanName = senderName.trim()
            val cleanBody = messageText.trim()
            require(cleanName.length in 2..40) { "Nickname must be 2–40 characters." }
            require(cleanBody.length in 1..500) { "Message must be 1–500 characters." }

            val session = if (postAsAdmin) _adminSession.value?.takeIf { it.isAdmin } else null
            val payload = JSONObject().apply {
                put("sender_name", cleanName)
                put("sender_tag", senderTag.take(16))
                put("body", cleanBody)
                put("is_admin", session != null)
            }.toString()

            val request = baseHeaders(accessToken = session?.accessToken)
                .header("Prefer", "return=minimal")
                .url(buildRestUrl("chat_messages"))
                .post(payload.toRequestBody(jsonMediaType))
                .build()
            executeString(request).getOrThrow()
        }
    }

    suspend fun submitReport(
        targetType: String,
        targetId: String,
        reason: String,
    ): Result<Unit> {
        return runCatching {
            requireConfigured()
            val cleanReason = reason.trim()
            require(cleanReason.length in 3..500) { "Please add a short reason (3–500 characters)." }
            require(targetType == ContentReport.TYPE_ARTICLE || targetType == ContentReport.TYPE_CHAT) {
                "Invalid report target."
            }
            val payload = JSONObject().apply {
                put("target_type", targetType)
                put("target_id", targetId.trim())
                put("reason", cleanReason)
            }.toString()

            val request = baseHeaders()
                .header("Prefer", "return=minimal")
                .url(buildRestUrl("content_reports"))
                .post(payload.toRequestBody(jsonMediaType))
                .build()
            executeString(request).getOrThrow()
        }
    }

    // ---------------------------------------------------------
    // Live Typing Indicator (ephemeral, fails silently)
    // ---------------------------------------------------------
    suspend fun setTyping(senderTag: String, senderName: String) {
        if (!SupabaseConfig.isConfigured) return
        val cleanTag = senderTag.trim().take(16)
        val cleanName = senderName.trim().take(40)
        if (cleanTag.length < 2 || cleanName.length < 2) return
        runCatching {
            val nowIso = java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", java.util.Locale.US).apply {
                timeZone = java.util.TimeZone.getTimeZone("UTC")
            }.format(java.util.Date())
            val payload = JSONObject().apply {
                put("sender_tag", cleanTag)
                put("sender_name", cleanName)
                put("updated_at", nowIso)
            }.toString()
            val url = buildRestUrl("chat_typing", listOf("on_conflict" to "sender_tag"))
            val request = baseHeaders()
                .header("Prefer", "resolution=merge-duplicates,return=minimal")
                .url(url)
                .post(payload.toRequestBody(jsonMediaType))
                .build()
            executeString(request)
        }
    }

    suspend fun clearTyping(senderTag: String) {
        if (!SupabaseConfig.isConfigured) return
        val cleanTag = senderTag.trim().take(16)
        if (cleanTag.length < 2) return
        runCatching {
            val url = buildRestUrl("chat_typing", listOf("sender_tag" to "eq.$cleanTag"))
            val request = baseHeaders().url(url).delete().build()
            executeString(request)
        }
    }

    suspend fun fetchActiveTypers(excludeTag: String): List<TypingEntry> {
        if (!SupabaseConfig.isConfigured) return emptyList()
        return runCatching {
            val cutoffIso = java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", java.util.Locale.US).apply {
                timeZone = java.util.TimeZone.getTimeZone("UTC")
            }.format(java.util.Date(System.currentTimeMillis() - 8_000L))
            val params = mutableListOf(
                "select" to "sender_tag,sender_name,updated_at",
                "updated_at" to "gte.$cutoffIso",
                "limit" to "10",
            )
            if (excludeTag.isNotBlank()) {
                params.add("sender_tag" to "neq.$excludeTag")
            }
            val request = baseHeaders().url(buildRestUrl("chat_typing", params)).get().build()
            val raw = executeString(request).getOrThrow()
            val arr = JSONArray(raw)
            buildList(arr.length()) {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val tag = o.optString("sender_tag")
                    val name = o.optString("sender_name")
                    if (tag.isNotBlank() && name.isNotBlank()) {
                        add(TypingEntry(tag, name, o.optString("updated_at")))
                    }
                }
            }
        }.getOrDefault(emptyList())
    }

    // ---------------------------------------------------------
    // Admin Auth (Supabase Email + Password) & Verification
    // ---------------------------------------------------------
    suspend fun signInAdmin(email: String, password: String): Result<SupabaseAdminSession> {
        return runCatching {
            requireConfigured()
            val cleanEmail = email.trim()
            require(cleanEmail.contains("@") && cleanEmail.contains(".")) {
                "Enter a valid email address."
            }
            require(password.length >= 6) {
                "Enter your password (at least 6 characters)."
            }

            val authUrl = "${SupabaseConfig.rawUrl}/auth/v1/token?grant_type=password"
            val payload = JSONObject().apply {
                put("email", cleanEmail)
                put("password", password)
            }.toString()

            val request = baseHeaders()
                .url(authUrl)
                .post(payload.toRequestBody(jsonMediaType))
                .build()
            val responseBody = executeString(request).getOrThrow()
            val json = JSONObject(responseBody)
            val accessToken = json.optString("access_token")
            val userObj = json.optJSONObject("user")
            val userId = userObj?.optString("id").orEmpty()
            val resolvedEmail = userObj?.optString("email").orEmpty().ifBlank { cleanEmail }

            if (accessToken.isBlank() || userId.isBlank()) {
                throw IOException("Sign-in succeeded but no session token was returned.")
            }

            val isAdmin = checkAdminAllowlist(accessToken, userId)
            val session = SupabaseAdminSession(
                accessToken = accessToken,
                userId = userId,
                email = resolvedEmail,
                isAdmin = isAdmin,
            )
            _adminSession.value = session
            session
        }
    }

    private suspend fun checkAdminAllowlist(accessToken: String, userId: String): Boolean {
        val url = buildRestUrl(
            table = "admin_users",
            params = listOf(
                "select" to "user_id",
                "user_id" to "eq.$userId",
                "limit" to "1",
            ),
        )
        val request = baseHeaders(accessToken = accessToken).url(url).get().build()
        val result = executeString(request)
        if (result.isFailure) return false
        return try {
            JSONArray(result.getOrThrow()).length() > 0
        } catch (_: Exception) {
            false
        }
    }

    fun signOutAdmin() {
        _adminSession.value = null
    }

    private fun requireAdminSession(): SupabaseAdminSession {
        val session = _adminSession.value
            ?: throw IllegalStateException("Please sign in to the Admin Portal first.")
        if (!session.isAdmin) {
            throw SecurityException("This account is not listed as an Admin in Supabase.")
        }
        return session
    }

    // ---------------------------------------------------------
    // Admin Operations (Protected by RLS + admin_users allowlist)
    // ---------------------------------------------------------
    suspend fun fetchAllArticlesAdmin(): Result<List<SupabaseArticle>> {
        return runCatching {
            requireConfigured()
            val session = requireAdminSession()
            val url = buildRestUrl(
                table = "articles",
                params = listOf(
                    "select" to "id,author_name,title,category,body,status,author_id,created_at,updated_at",
                    "order" to "created_at.desc",
                    "limit" to "200",
                ),
            )
            val request = baseHeaders(accessToken = session.accessToken).url(url).get().build()
            val body = executeString(request).getOrThrow()
            parseArticles(body)
        }
    }

    suspend fun publishAdminArticle(
        authorName: String,
        title: String,
        category: ArticleCategory,
        bodyText: String,
    ): Result<Unit> {
        return runCatching {
            requireConfigured()
            val session = requireAdminSession()
            val cleanAuthor = authorName.trim().ifBlank { OrgContent.ORG_NAME }
            val cleanTitle = title.trim()
            val cleanBody = bodyText.trim()
            require(cleanAuthor.length in 2..80) { "Author name must be 2–80 characters." }
            require(cleanTitle.length in 3..120) { "Title must be 3–120 characters." }
            require(cleanBody.length in 10..5000) { "Article must be 10–5,000 characters." }

            val payload = JSONObject().apply {
                put("author_name", cleanAuthor)
                put("title", cleanTitle)
                put("category", category.label)
                put("body", cleanBody)
                put("status", SupabaseArticle.STATUS_PUBLISHED)
                put("author_id", session.userId)
            }.toString()

            val request = baseHeaders(accessToken = session.accessToken)
                .header("Prefer", "return=minimal")
                .url(buildRestUrl("articles"))
                .post(payload.toRequestBody(jsonMediaType))
                .build()
            executeString(request).getOrThrow()
        }
    }

    suspend fun updateArticleAdmin(
        articleId: String,
        authorName: String,
        title: String,
        category: ArticleCategory,
        bodyText: String,
        status: String,
    ): Result<Unit> {
        return runCatching {
            requireConfigured()
            val session = requireAdminSession()
            require(articleId.isNotBlank()) { "Missing article ID." }
            val cleanAuthor = authorName.trim()
            val cleanTitle = title.trim()
            val cleanBody = bodyText.trim()
            require(cleanAuthor.length in 2..80) { "Author name must be 2–80 characters." }
            require(cleanTitle.length in 3..120) { "Title must be 3–120 characters." }
            require(cleanBody.length in 10..5000) { "Article must be 10–5,000 characters." }
            require(status == SupabaseArticle.STATUS_PENDING || status == SupabaseArticle.STATUS_PUBLISHED) {
                "Invalid status."
            }

            val payload = JSONObject().apply {
                put("author_name", cleanAuthor)
                put("title", cleanTitle)
                put("category", category.label)
                put("body", cleanBody)
                put("status", status)
            }.toString()

            val url = buildRestUrl("articles", listOf("id" to "eq.$articleId"))
            val request = baseHeaders(accessToken = session.accessToken)
                .header("Prefer", "return=minimal")
                .url(url)
                .patch(payload.toRequestBody(jsonMediaType))
                .build()
            executeString(request).getOrThrow()
        }
    }

    suspend fun approveArticleAdmin(articleId: String): Result<Unit> {
        return runCatching {
            requireConfigured()
            val session = requireAdminSession()
            val payload = JSONObject().apply {
                put("status", SupabaseArticle.STATUS_PUBLISHED)
            }.toString()
            val url = buildRestUrl("articles", listOf("id" to "eq.$articleId"))
            val request = baseHeaders(accessToken = session.accessToken)
                .header("Prefer", "return=minimal")
                .url(url)
                .patch(payload.toRequestBody(jsonMediaType))
                .build()
            executeString(request).getOrThrow()
        }
    }

    suspend fun deleteArticleAdmin(articleId: String): Result<Unit> {
        return runCatching {
            requireConfigured()
            val session = requireAdminSession()
            val url = buildRestUrl("articles", listOf("id" to "eq.$articleId"))
            val request = baseHeaders(accessToken = session.accessToken)
                .url(url)
                .delete()
                .build()
            executeString(request).getOrThrow()
        }
    }

    suspend fun deleteChatMessageAdmin(messageId: String): Result<Unit> {
        return runCatching {
            requireConfigured()
            val session = requireAdminSession()
            val url = buildRestUrl("chat_messages", listOf("id" to "eq.$messageId"))
            val request = baseHeaders(accessToken = session.accessToken)
                .url(url)
                .delete()
                .build()
            executeString(request).getOrThrow()
        }
    }

    suspend fun fetchReportsAdmin(): Result<List<ContentReport>> {
        return runCatching {
            requireConfigured()
            val session = requireAdminSession()
            val url = buildRestUrl(
                table = "content_reports",
                params = listOf(
                    "select" to "id,target_type,target_id,reason,created_at",
                    "order" to "created_at.desc",
                    "limit" to "100",
                ),
            )
            val request = baseHeaders(accessToken = session.accessToken).url(url).get().build()
            val body = executeString(request).getOrThrow()
            parseReports(body)
        }
    }

    suspend fun deleteReportAdmin(reportId: String): Result<Unit> {
        return runCatching {
            requireConfigured()
            val session = requireAdminSession()
            val url = buildRestUrl("content_reports", listOf("id" to "eq.$reportId"))
            val request = baseHeaders(accessToken = session.accessToken)
                .url(url)
                .delete()
                .build()
            executeString(request).getOrThrow()
        }
    }

    suspend fun fetchBannedSendersAdmin(): Result<List<BannedSender>> {
        return runCatching {
            requireConfigured()
            val session = requireAdminSession()
            val url = buildRestUrl(
                table = "banned_senders",
                params = listOf(
                    "select" to "sender_tag,sender_name,reason,created_at",
                    "order" to "created_at.desc",
                    "limit" to "100",
                ),
            )
            val request = baseHeaders(accessToken = session.accessToken).url(url).get().build()
            val raw = executeString(request).getOrThrow()
            val arr = JSONArray(raw)
            buildList(arr.length()) {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    add(
                        BannedSender(
                            senderTag = o.optString("sender_tag"),
                            senderName = o.optString("sender_name"),
                            reason = o.optString("reason"),
                            createdAtIso = o.optString("created_at"),
                        )
                    )
                }
            }
        }
    }

    suspend fun banSenderAdmin(
        senderTag: String,
        senderName: String,
        reason: String = "",
    ): Result<Unit> {
        return runCatching {
            requireConfigured()
            val session = requireAdminSession()
            val cleanTag = senderTag.trim().take(16)
            require(cleanTag.length >= 2) { "This message has no sender tag to ban." }
            val payload = JSONObject().apply {
                put("sender_tag", cleanTag)
                put("sender_name", senderName.trim().take(40))
                put("reason", reason.trim().take(300))
            }.toString()
            val url = buildRestUrl("banned_senders", listOf("on_conflict" to "sender_tag"))
            val request = baseHeaders(accessToken = session.accessToken)
                .header("Prefer", "resolution=merge-duplicates,return=minimal")
                .url(url)
                .post(payload.toRequestBody(jsonMediaType))
                .build()
            executeString(request).getOrThrow()
        }
    }

    suspend fun unbanSenderAdmin(senderTag: String): Result<Unit> {
        return runCatching {
            requireConfigured()
            val session = requireAdminSession()
            val url = buildRestUrl("banned_senders", listOf("sender_tag" to "eq.${senderTag.trim()}"))
            val request = baseHeaders(accessToken = session.accessToken)
                .url(url)
                .delete()
                .build()
            executeString(request).getOrThrow()
        }
    }

    // ---------------------------------------------------------
    // JSON Parsing
    // ---------------------------------------------------------
    private fun parseArticles(raw: String): List<SupabaseArticle> {
        val arr = JSONArray(raw)
        return buildList(arr.length()) {
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                add(
                    SupabaseArticle(
                        id = o.optString("id"),
                        authorName = o.optString("author_name"),
                        title = o.optString("title"),
                        category = o.optString("category", ArticleCategory.COMMUNITY.label),
                        body = o.optString("body"),
                        status = o.optString("status", SupabaseArticle.STATUS_PENDING),
                        authorId = o.optString("author_id").takeIf { it.isNotBlank() && it != "null" },
                        createdAtIso = o.optString("created_at"),
                        updatedAtIso = o.optString("updated_at"),
                    )
                )
            }
        }
    }

    private fun parseChatMessages(raw: String): List<ChatMessage> {
        val arr = JSONArray(raw)
        return buildList(arr.length()) {
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                add(
                    ChatMessage(
                        id = o.optString("id"),
                        senderName = o.optString("sender_name"),
                        senderTag = o.optString("sender_tag"),
                        body = o.optString("body"),
                        isAdmin = o.optBoolean("is_admin", false),
                        createdAtIso = o.optString("created_at"),
                    )
                )
            }
        }
    }

    private fun parseReports(raw: String): List<ContentReport> {
        val arr = JSONArray(raw)
        return buildList(arr.length()) {
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                add(
                    ContentReport(
                        id = o.optString("id"),
                        targetType = o.optString("target_type", ContentReport.TYPE_CHAT),
                        targetId = o.optString("target_id"),
                        reason = o.optString("reason"),
                        createdAtIso = o.optString("created_at"),
                    )
                )
            }
        }
    }
}
