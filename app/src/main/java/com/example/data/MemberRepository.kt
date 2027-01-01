package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class MemberRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = FirebaseAuth.getInstance(),
) {
    private val articlesRef = db.collection("articles")
    private val directoryRef = db.collection("directory")
    private val usersRef = db.collection("users")
    private val reportsRef = db.collection("article_reports")

    private fun requireUserId(): String {
        val uid = auth.currentUser?.uid
        check(!uid.isNullOrBlank()) { "Please sign in with Google to continue." }
        return uid
    }

    fun isAdmin(user: FirebaseUser?): Boolean {
        if (user == null) return false
        return user.isEmailVerified && user.email.equals(OrgContent.ADMIN_EMAIL, ignoreCase = true)
    }

    // ---------------------------------------------------------
    // Private Account Profile (/users/{uid})
    // ---------------------------------------------------------
    suspend fun ensurePrivateProfile(user: FirebaseUser): Result<Unit> {
        val path = "users/${user.uid}"
        return try {
            val docRef = usersRef.document(user.uid)
            val snap = docRef.get().await()
            val safeName = (user.displayName?.trim().orEmpty().ifBlank { "Member" }).take(80)
            val safeEmail = user.email?.trim().orEmpty().take(120)
            if (!snap.exists()) {
                val payload = mapOf(
                    "userId" to user.uid,
                    "displayName" to safeName,
                    "email" to safeEmail,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                docRef.set(payload).await()
            } else {
                val payload = mapOf(
                    "displayName" to safeName,
                    "email" to safeEmail,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                docRef.update(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    // ---------------------------------------------------------
    // Articles (/articles/{articleId})
    // ---------------------------------------------------------
    fun observeArticles(): Flow<List<MemberArticle>> {
        val path = "articles"
        return articlesRef
            .whereEqualTo("status", MemberArticle.STATUS_PUBLISHED)
            .limit(100)
            .snapshots()
            .map { snapshot ->
                snapshot.documents.mapNotNull { doc ->
                    doc.toObject(MemberArticle::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }.sortedByDescending { it.createdAt?.toDate()?.time ?: Long.MAX_VALUE }
            }
            .catch { error ->
                if (error !is CancellationException) {
                    handleFirestoreError(error, OperationType.LIST, path)
                }
                throw error
            }
    }

    suspend fun publishArticle(
        title: String,
        category: ArticleCategory,
        body: String,
        authorDisplayName: String,
    ): Result<String> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }

        val cleanTitle = title.trim()
        val cleanBody = body.trim()
        val cleanAuthor = authorDisplayName.trim().ifBlank { "Member" }.take(80)

        if (cleanTitle.length !in 3..120) {
            return Result.failure(IllegalArgumentException("Title must be between 3 and 120 characters."))
        }
        if (cleanBody.length !in 10..5000) {
            return Result.failure(IllegalArgumentException("Article body must be between 10 and 5,000 characters."))
        }
        if (cleanAuthor.length < 2) {
            return Result.failure(IllegalArgumentException("Author name must be at least 2 characters."))
        }

        val docRef = articlesRef.document()
        val path = "articles/${docRef.id}"
        return try {
            val payload = mapOf(
                "authorId" to uid,
                "authorName" to cleanAuthor,
                "title" to cleanTitle,
                "category" to category.label,
                "body" to cleanBody,
                "status" to MemberArticle.STATUS_PUBLISHED,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateArticle(
        articleId: String,
        title: String,
        category: ArticleCategory,
        body: String,
        authorDisplayName: String,
    ): Result<Unit> {
        val cleanTitle = title.trim()
        val cleanBody = body.trim()
        val cleanAuthor = authorDisplayName.trim().ifBlank { "Member" }.take(80)

        if (cleanTitle.length !in 3..120) {
            return Result.failure(IllegalArgumentException("Title must be between 3 and 120 characters."))
        }
        if (cleanBody.length !in 10..5000) {
            return Result.failure(IllegalArgumentException("Article body must be between 10 and 5,000 characters."))
        }

        val path = "articles/$articleId"
        return try {
            requireUserId()
            val payload = mapOf(
                "authorName" to cleanAuthor,
                "title" to cleanTitle,
                "category" to category.label,
                "body" to cleanBody,
                "status" to MemberArticle.STATUS_PUBLISHED,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            articlesRef.document(articleId).update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteArticle(articleId: String): Result<Unit> {
        val path = "articles/$articleId"
        return try {
            requireUserId()
            articlesRef.document(articleId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun reportArticle(articleId: String, reason: String): Result<Unit> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val cleanReason = reason.trim()
        if (cleanReason.length !in 3..500) {
            return Result.failure(IllegalArgumentException("Please write a short reason (3 to 500 characters)."))
        }
        val docRef = reportsRef.document()
        val path = "article_reports/${docRef.id}"
        return try {
            val payload = mapOf(
                "reporterId" to uid,
                "articleId" to articleId,
                "reason" to cleanReason,
                "createdAt" to FieldValue.serverTimestamp(),
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    fun observeReports(): Flow<List<ArticleReport>> {
        val path = "article_reports"
        return reportsRef
            .limit(100)
            .snapshots()
            .map { snapshot ->
                snapshot.documents.mapNotNull { doc ->
                    doc.toObject(ArticleReport::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }.sortedByDescending { it.createdAt?.toDate()?.time ?: Long.MAX_VALUE }
            }
            .catch { error ->
                if (error !is CancellationException) {
                    handleFirestoreError(error, OperationType.LIST, path)
                }
                throw error
            }
    }

    suspend fun deleteReport(reportId: String): Result<Unit> {
        val path = "article_reports/$reportId"
        return try {
            requireUserId()
            reportsRef.document(reportId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // ---------------------------------------------------------
    // Shared Member Directory (/directory/{memberId})
    // ---------------------------------------------------------
    fun observeDirectory(): Flow<List<DirectoryEntry>> {
        val path = "directory"
        return directoryRef
            .whereEqualTo("visibility", DirectoryEntry.VISIBILITY_MEMBERS)
            .limit(200)
            .snapshots()
            .map { snapshot ->
                snapshot.documents.mapNotNull { doc ->
                    doc.toObject(DirectoryEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }.sortedBy { it.displayName.lowercase() }
            }
            .catch { error ->
                if (error !is CancellationException) {
                    handleFirestoreError(error, OperationType.LIST, path)
                }
                throw error
            }
    }

    fun observeMyDirectoryEntry(userId: String): Flow<DirectoryEntry?> {
        val path = "directory/$userId"
        return directoryRef
            .document(userId)
            .snapshots()
            .map { snapshot ->
                if (snapshot.exists()) {
                    snapshot.toObject(DirectoryEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                } else {
                    null
                }
            }
            .catch { error ->
                if (error !is CancellationException) {
                    handleFirestoreError(error, OperationType.GET, path)
                }
                throw error
            }
    }

    suspend fun saveDirectoryEntry(
        displayName: String,
        role: String,
        location: String,
        bio: String,
        contactNote: String,
        showInDirectory: Boolean,
    ): Result<Unit> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }

        val cleanName = displayName.trim()
        val cleanRole = role.trim()
        val cleanLocation = location.trim()
        val cleanBio = bio.trim()
        val cleanContactNote = contactNote.trim()

        if (cleanName.length !in 2..80) {
            return Result.failure(IllegalArgumentException("Name must be between 2 and 80 characters."))
        }
        if (cleanRole.length > 60) {
            return Result.failure(IllegalArgumentException("Role must be 60 characters or fewer."))
        }
        if (cleanLocation.length > 80) {
            return Result.failure(IllegalArgumentException("Location must be 80 characters or fewer."))
        }
        if (cleanBio.length > 400) {
            return Result.failure(IllegalArgumentException("Bio must be 400 characters or fewer."))
        }
        if (cleanContactNote.length > 120) {
            return Result.failure(IllegalArgumentException("Contact note must be 120 characters or fewer."))
        }

        val visibility = if (showInDirectory) {
            DirectoryEntry.VISIBILITY_MEMBERS
        } else {
            DirectoryEntry.VISIBILITY_HIDDEN
        }

        val docRef = directoryRef.document(uid)
        val path = "directory/$uid"
        return try {
            val snap = docRef.get().await()
            if (!snap.exists()) {
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to cleanName,
                    "role" to cleanRole,
                    "location" to cleanLocation,
                    "bio" to cleanBio,
                    "contactNote" to cleanContactNote,
                    "visibility" to visibility,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                docRef.set(payload).await()
            } else {
                val payload = mapOf(
                    "displayName" to cleanName,
                    "role" to cleanRole,
                    "location" to cleanLocation,
                    "bio" to cleanBio,
                    "contactNote" to cleanContactNote,
                    "visibility" to visibility,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                docRef.update(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun removeDirectoryEntry(): Result<Unit> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val path = "directory/$uid"
        return try {
            directoryRef.document(uid).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    companion object {
        fun create(context: Context): MemberRepository {
            val dbId = context.getString(R.string.firestore_database_id)
            val firestore = FirebaseFirestore.getInstance(dbId)
            return MemberRepository(db = firestore)
        }
    }
}
