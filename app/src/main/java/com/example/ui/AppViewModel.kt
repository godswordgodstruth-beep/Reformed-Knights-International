package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AppTab
import com.example.data.ArticleCategory
import com.example.data.DirectoryEntry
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
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class AppViewModel(
    private val repository: MemberRepository,
    val currentUser: FirebaseUser,
) : ViewModel() {

    val userId: String = currentUser.uid
    val userDisplayName: String = currentUser.displayName?.trim().orEmpty().ifBlank { "Member" }
    val userEmail: String = currentUser.email?.trim().orEmpty()
    val isAdmin: Boolean = repository.isAdmin(currentUser)

    private val _selectedTab = MutableStateFlow(AppTab.HOME)
    val selectedTab: StateFlow<AppTab> = _selectedTab.asStateFlow()

    private val _showWhoWeAre = MutableStateFlow(false)
    val showWhoWeAre: StateFlow<Boolean> = _showWhoWeAre.asStateFlow()

    private val _articleSearch = MutableStateFlow("")
    val articleSearch: StateFlow<String> = _articleSearch.asStateFlow()

    private val _selectedArticleCategory = MutableStateFlow<ArticleCategory?>(null)
    val selectedArticleCategory: StateFlow<ArticleCategory?> = _selectedArticleCategory.asStateFlow()

    private val _directorySearch = MutableStateFlow("")
    val directorySearch: StateFlow<String> = _directorySearch.asStateFlow()

    private val _isSaving = MutableStateFlow(false)
    val isSaving: StateFlow<Boolean> = _isSaving.asStateFlow()

    private val _activeArticle = MutableStateFlow<MemberArticle?>(null)
    val activeArticle: StateFlow<MemberArticle?> = _activeArticle.asStateFlow()

    private val _editingArticle = MutableStateFlow<MemberArticle?>(null)
    val editingArticle: StateFlow<MemberArticle?> = _editingArticle.asStateFlow()

    private val _showArticleComposer = MutableStateFlow(false)
    val showArticleComposer: StateFlow<Boolean> = _showArticleComposer.asStateFlow()

    private val _showDirectoryEditor = MutableStateFlow(false)
    val showDirectoryEditor: StateFlow<Boolean> = _showDirectoryEditor.asStateFlow()

    private val _reportingArticle = MutableStateFlow<MemberArticle?>(null)
    val reportingArticle: StateFlow<MemberArticle?> = _reportingArticle.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    val articlesState: StateFlow<UiState<List<MemberArticle>>> = repository.observeArticles()
        .map<List<MemberArticle>, UiState<List<MemberArticle>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError != null) {
                emit(UiState.Error(friendlyFirestoreMessage(firestoreError)))
            } else if (error is CancellationException) {
                throw error
            } else {
                emit(UiState.Error(error.message ?: "Could not load articles right now."))
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = UiState.Loading,
        )

    val directoryState: StateFlow<UiState<List<DirectoryEntry>>> = repository.observeDirectory()
        .map<List<DirectoryEntry>, UiState<List<DirectoryEntry>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError != null) {
                emit(UiState.Error(friendlyFirestoreMessage(firestoreError)))
            } else if (error is CancellationException) {
                throw error
            } else {
                emit(UiState.Error(error.message ?: "Could not load directory right now."))
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = UiState.Loading,
        )

    val myDirectoryEntry: StateFlow<DirectoryEntry?> = repository.observeMyDirectoryEntry(userId)
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError != null) {
                emit(null)
            } else if (error is CancellationException) {
                throw error
            } else {
                emit(null)
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = null,
        )

    init {
        viewModelScope.launch {
            repository.ensurePrivateProfile(currentUser)
        }
    }

    fun selectTab(tab: AppTab) {
        _showWhoWeAre.value = false
        _selectedTab.value = tab
    }

    fun openWhoWeAre() {
        _showWhoWeAre.value = true
    }

    fun closeWhoWeAre() {
        _showWhoWeAre.value = false
    }

    fun updateArticleSearch(query: String) {
        _articleSearch.value = query
    }

    fun selectArticleCategory(category: ArticleCategory?) {
        _selectedArticleCategory.value = category
    }

    fun updateDirectorySearch(query: String) {
        _directorySearch.value = query
    }

    fun openArticleReader(article: MemberArticle) {
        _activeArticle.value = article
    }

    fun dismissArticleReader() {
        _activeArticle.value = null
    }

    fun openNewArticleComposer() {
        _editingArticle.value = null
        _showArticleComposer.value = true
    }

    fun openEditArticleComposer(article: MemberArticle) {
        _activeArticle.value = null
        _editingArticle.value = article
        _showArticleComposer.value = true
    }

    fun dismissArticleComposer() {
        _showArticleComposer.value = false
        _editingArticle.value = null
    }

    fun openDirectoryEditor() {
        _showDirectoryEditor.value = true
    }

    fun dismissDirectoryEditor() {
        _showDirectoryEditor.value = false
    }

    fun openReportDialog(article: MemberArticle) {
        _reportingArticle.value = article
    }

    fun dismissReportDialog() {
        _reportingArticle.value = null
    }

    fun postMessage(message: String) {
        _messages.tryEmit(message)
    }

    fun canManageArticle(article: MemberArticle): Boolean =
        article.authorId == userId || isAdmin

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
                dismissArticleComposer()
                postMessage(if (existing == null) "Article published for all members." else "Article updated.")
            }.onFailure { err ->
                postMessage(err.message ?: "Could not save article.")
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
                _activeArticle.value = null
                postMessage("Article deleted.")
            }.onFailure { err ->
                postMessage(err.message ?: "Could not delete article.")
            }
        }
    }

    fun submitArticleReport(articleId: String, reason: String) {
        if (_isSaving.value) return
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.reportArticle(articleId, reason)
            _isSaving.value = false
            result.onSuccess {
                dismissReportDialog()
                _activeArticle.value = null
                postMessage("Report sent for review. Thank you.")
            }.onFailure { err ->
                postMessage(err.message ?: "Could not send report.")
            }
        }
    }

    fun saveDirectoryProfile(
        displayName: String,
        role: String,
        location: String,
        bio: String,
        contactNote: String,
        showInDirectory: Boolean,
    ) {
        if (_isSaving.value) return
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.saveDirectoryEntry(
                displayName = displayName,
                role = role,
                location = location,
                bio = bio,
                contactNote = contactNote,
                showInDirectory = showInDirectory,
            )
            _isSaving.value = false
            result.onSuccess {
                dismissDirectoryEditor()
                postMessage(
                    if (showInDirectory) "Your directory profile is live."
                    else "Your profile is hidden from the directory."
                )
            }.onFailure { err ->
                postMessage(err.message ?: "Could not save your directory profile.")
            }
        }
    }

    fun removeMyDirectoryProfile() {
        if (_isSaving.value) return
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.removeDirectoryEntry()
            _isSaving.value = false
            result.onSuccess {
                dismissDirectoryEditor()
                postMessage("Removed from the member directory.")
            }.onFailure { err ->
                postMessage(err.message ?: "Could not remove profile.")
            }
        }
    }

    private fun friendlyFirestoreMessage(error: FirebaseFirestoreException): String = when (error.code) {
        FirebaseFirestoreException.Code.PERMISSION_DENIED ->
            "Permission denied. Please sign out and sign back in."
        FirebaseFirestoreException.Code.UNAVAILABLE ->
            "Offline or unable to reach the server. Check your connection."
        else -> error.message ?: "Unable to sync right now."
    }
}
