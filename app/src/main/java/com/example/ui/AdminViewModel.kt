package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ArticleCategory
import com.example.data.ArticleReport
import com.example.data.MemberArticle
import com.example.data.MemberRepository
import com.example.data.UiState
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class ParsedGuestDraft(
    val authorName: String,
    val title: String,
    val category: ArticleCategory,
    val body: String,
)

class AdminViewModel(
    private val repository: MemberRepository,
    val currentUser: FirebaseUser,
) : ViewModel() {

    val displayName: String = currentUser.displayName?.trim().orEmpty().ifBlank { "Admin" }
    val email: String = currentUser.email?.trim().orEmpty()
    val isAdmin: Boolean = repository.isAdmin(currentUser)

    private val _isSaving = MutableStateFlow(false)
    val isSaving: StateFlow<Boolean> = _isSaving.asStateFlow()

    private val _showComposer = MutableStateFlow(false)
    val showComposer: StateFlow<Boolean> = _showComposer.asStateFlow()

    private val _editingArticle = MutableStateFlow<MemberArticle?>(null)
    val editingArticle: StateFlow<MemberArticle?> = _editingArticle.asStateFlow()

    private val _importedDraft = MutableStateFlow<ParsedGuestDraft?>(null)
    val importedDraft: StateFlow<ParsedGuestDraft?> = _importedDraft.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    val articlesState: StateFlow<UiState<List<MemberArticle>>> = repository.observeArticles()
        .map<List<MemberArticle>, UiState<List<MemberArticle>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError != null) {
                emit(UiState.Error(firestoreError.message ?: "Unable to load articles."))
            } else if (error is CancellationException) {
                throw error
            } else {
                emit(UiState.Error(error.message ?: "Unable to load articles."))
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = UiState.Loading,
        )

    val reportsState: StateFlow<UiState<List<ArticleReport>>> = (
        if (isAdmin) repository.observeReports() else flowOf(emptyList())
        )
        .map<List<ArticleReport>, UiState<List<ArticleReport>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError != null) {
                emit(UiState.Error(firestoreError.message ?: "Unable to load reports."))
            } else if (error is CancellationException) {
                throw error
            } else {
                emit(UiState.Error(error.message ?: "Unable to load reports."))
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = UiState.Loading,
        )

    fun openNewArticle() {
        _editingArticle.value = null
        _importedDraft.value = null
        _showComposer.value = true
    }

    fun openEditArticle(article: MemberArticle) {
        _editingArticle.value = article
        _importedDraft.value = null
        _showComposer.value = true
    }

    fun importGuestEmailText(rawText: String) {
        val cleaned = rawText.trim()
        if (cleaned.isBlank()) {
            _messages.tryEmit("Paste a guest submission email first.")
            return
        }
        val lines = cleaned.lines()
        var author = "Guest"
        var title = ""
        var category = ArticleCategory.COMMUNITY
        val bodyLines = mutableListOf<String>()
        var inBody = false

        for (line in lines) {
            val trimmed = line.trim()
            if (!inBody) {
                when {
                    trimmed.startsWith("Author:", ignoreCase = true) -> {
                        author = trimmed.substringAfter(":").trim().ifBlank { "Guest" }
                    }
                    trimmed.startsWith("Title:", ignoreCase = true) -> {
                        title = trimmed.substringAfter(":").trim()
                    }
                    trimmed.startsWith("Category:", ignoreCase = true) -> {
                        category = ArticleCategory.fromLabel(trimmed.substringAfter(":").trim())
                    }
                    trimmed.isEmpty() -> {
                        if (title.isNotBlank() || author != "Guest") {
                            inBody = true
                        }
                    }
                    else -> {
                        inBody = true
                        bodyLines.add(line)
                    }
                }
            } else {
                bodyLines.add(line)
            }
        }

        val body = bodyLines.joinToString("\n").trim().ifBlank { cleaned }
        _editingArticle.value = null
        _importedDraft.value = ParsedGuestDraft(
            authorName = author.take(80),
            title = title.take(120),
            category = category,
            body = body.take(5000),
        )
        _showComposer.value = true
    }

    fun dismissComposer() {
        _showComposer.value = false
        _editingArticle.value = null
        _importedDraft.value = null
    }

    fun saveArticle(
        title: String,
        category: ArticleCategory,
        body: String,
        authorName: String,
    ) {
        if (_isSaving.value) return
        val existing = _editingArticle.value
        viewModelScope.launch {
            _isSaving.value = true
            val result = if (existing == null) {
                repository.publishArticle(
                    title = title,
                    category = category,
                    body = body,
                    authorDisplayName = authorName,
                )
            } else {
                repository.updateArticle(
                    articleId = existing.id,
                    title = title,
                    category = category,
                    body = body,
                    authorDisplayName = authorName,
                )
            }
            _isSaving.value = false
            result.onSuccess {
                dismissComposer()
                _messages.tryEmit(if (existing == null) "Article published." else "Article updated.")
            }.onFailure { err ->
                _messages.tryEmit(err.message ?: "Could not save article.")
            }
        }
    }

    fun deleteArticle(article: MemberArticle) {
        if (_isSaving.value) return
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.deleteArticle(article.id)
            _isSaving.value = false
            result.onSuccess {
                _messages.tryEmit("Article deleted.")
            }.onFailure { err ->
                _messages.tryEmit(err.message ?: "Could not delete article.")
            }
        }
    }

    fun dismissReport(reportId: String) {
        if (_isSaving.value) return
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.deleteReport(reportId)
            _isSaving.value = false
            result.onSuccess {
                _messages.tryEmit("Report dismissed.")
            }.onFailure { err ->
                _messages.tryEmit(err.message ?: "Could not dismiss report.")
            }
        }
    }
}
