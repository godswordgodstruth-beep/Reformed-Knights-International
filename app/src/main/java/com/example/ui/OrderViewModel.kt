package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import com.example.data.AppTab
import com.example.data.ChapterRegion
import com.example.data.EventCategory
import com.example.data.MemberInquiry
import com.example.data.OrderChapter
import com.example.data.OrderDispatch
import com.example.data.OrderEvent
import com.example.data.OrderPreferences
import com.example.data.OrderRepository
import com.example.ui.theme.ThemeMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class OrderUiState(
    val selectedTab: AppTab = AppTab.HOME,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,

    // Home
    val principleIndex: Int = 0,
    val bookmarkedPrincipleIds: Set<String> = emptySet(),

    // Events
    val eventCategoryFilter: EventCategory = EventCategory.ALL,
    val showGoingOnly: Boolean = false,
    val rsvpedEventIds: Set<String> = emptySet(),

    // Chapters
    val chapterSearchQuery: String = "",
    val chapterRegionFilter: ChapterRegion = ChapterRegion.ALL,
    val followedChapterIds: Set<String> = emptySet(),

    // Order / Membership
    val pledgedVirtueIds: Set<String> = emptySet(),
    val expandedVirtueId: String? = "v_truth",
    val memberInquiry: MemberInquiry? = null,

    // Modals & secondary pages
    val showWhoWeArePage: Boolean = false,
    val selectedDispatch: OrderDispatch? = null,
    val selectedEvent: OrderEvent? = null,
    val selectedChapter: OrderChapter? = null,
    val showInquiryDialog: Boolean = false,
    val showAboutDialog: Boolean = false,
    val snackbarMessage: String? = null,
) {
    val currentPrinciple get() = OrderRepository.principles[principleIndex % OrderRepository.principles.size]

    val filteredEvents: List<OrderEvent>
        get() = OrderRepository.events.filter { event ->
            val categoryMatch = eventCategoryFilter == EventCategory.ALL || event.category == eventCategoryFilter
            val goingMatch = !showGoingOnly || rsvpedEventIds.contains(event.id)
            categoryMatch && goingMatch
        }

    val filteredChapters: List<OrderChapter>
        get() {
            val query = chapterSearchQuery.trim().lowercase(Locale.getDefault())
            return OrderRepository.chapters.filter { chapter ->
                val regionMatch = chapterRegionFilter == ChapterRegion.ALL || chapter.region == chapterRegionFilter
                val queryMatch = query.isEmpty() ||
                    chapter.name.lowercase(Locale.getDefault()).contains(query) ||
                    chapter.cityCountry.lowercase(Locale.getDefault()).contains(query) ||
                    chapter.commander.lowercase(Locale.getDefault()).contains(query)
                regionMatch && queryMatch
            }
        }
}

class OrderViewModel(application: Application) : AndroidViewModel(application) {
    private val preferences = OrderPreferences(application.applicationContext)

    private val _uiState = MutableStateFlow(
        OrderUiState(
            themeMode = preferences.getThemeMode(),
            rsvpedEventIds = preferences.getRsvpedEventIds(),
            followedChapterIds = preferences.getFollowedChapterIds(),
            bookmarkedPrincipleIds = preferences.getBookmarkedPrincipleIds(),
            pledgedVirtueIds = preferences.getPledgedVirtueIds(),
            memberInquiry = preferences.getMemberInquiry(),
        ),
    )
    val uiState: StateFlow<OrderUiState> = _uiState.asStateFlow()

    fun selectTab(tab: AppTab) {
        _uiState.update { it.copy(selectedTab = tab, showWhoWeArePage = false) }
    }

    fun openWhoWeAre() {
        _uiState.update { it.copy(showWhoWeArePage = true) }
    }

    fun closeWhoWeAre() {
        _uiState.update { it.copy(showWhoWeArePage = false) }
    }

    fun setThemeMode(mode: ThemeMode) {
        preferences.setThemeMode(mode)
        _uiState.update { it.copy(themeMode = mode) }
    }

    fun nextPrinciple() {
        _uiState.update { state ->
            state.copy(principleIndex = (state.principleIndex + 1) % OrderRepository.principles.size)
        }
    }

    fun toggleBookmarkPrinciple(id: String) {
        _uiState.update { state ->
            val updated = state.bookmarkedPrincipleIds.toMutableSet()
            val added = if (updated.contains(id)) {
                updated.remove(id)
                false
            } else {
                updated.add(id)
                true
            }
            preferences.setBookmarkedPrincipleIds(updated)
            state.copy(
                bookmarkedPrincipleIds = updated,
                snackbarMessage = if (added) "Principle saved to your Order archive" else "Principle removed from saved",
            )
        }
    }

    fun setEventCategory(category: EventCategory) {
        _uiState.update { it.copy(eventCategoryFilter = category) }
    }

    fun toggleGoingOnly() {
        _uiState.update { it.copy(showGoingOnly = !it.showGoingOnly) }
    }

    fun openEventsGoingFilter() {
        _uiState.update {
            it.copy(
                selectedTab = AppTab.EVENTS,
                eventCategoryFilter = EventCategory.ALL,
                showGoingOnly = true,
            )
        }
    }

    fun toggleRsvp(event: OrderEvent) {
        _uiState.update { state ->
            val updated = state.rsvpedEventIds.toMutableSet()
            val attending = if (updated.contains(event.id)) {
                updated.remove(event.id)
                false
            } else {
                updated.add(event.id)
                true
            }
            preferences.setRsvpedEventIds(updated)
            state.copy(
                rsvpedEventIds = updated,
                snackbarMessage = if (attending) "RSVP confirmed for ${event.title}" else "RSVP removed",
            )
        }
    }

    fun updateChapterSearch(query: String) {
        _uiState.update { it.copy(chapterSearchQuery = query) }
    }

    fun setChapterRegion(region: ChapterRegion) {
        _uiState.update { it.copy(chapterRegionFilter = region) }
    }

    fun toggleFollowChapter(chapter: OrderChapter) {
        _uiState.update { state ->
            val updated = state.followedChapterIds.toMutableSet()
            val following = if (updated.contains(chapter.id)) {
                updated.remove(chapter.id)
                false
            } else {
                updated.add(chapter.id)
                true
            }
            preferences.setFollowedChapterIds(updated)
            state.copy(
                followedChapterIds = updated,
                snackbarMessage = if (following) "Following ${chapter.name}" else "Unfollowed ${chapter.name}",
            )
        }
    }

    fun toggleExpandVirtue(virtueId: String) {
        _uiState.update { state ->
            state.copy(expandedVirtueId = if (state.expandedVirtueId == virtueId) null else virtueId)
        }
    }

    fun togglePledgeVirtue(virtueId: String, title: String) {
        _uiState.update { state ->
            val updated = state.pledgedVirtueIds.toMutableSet()
            val pledged = if (updated.contains(virtueId)) {
                updated.remove(virtueId)
                false
            } else {
                updated.add(virtueId)
                true
            }
            preferences.setPledgedVirtueIds(updated)
            state.copy(
                pledgedVirtueIds = updated,
                snackbarMessage = if (pledged) "Pledged to $title" else "Removed pledge for $title",
            )
        }
    }

    fun openDispatch(dispatch: OrderDispatch) {
        _uiState.update { it.copy(selectedDispatch = dispatch) }
    }

    fun closeDispatch() {
        _uiState.update { it.copy(selectedDispatch = null) }
    }

    fun openEvent(event: OrderEvent) {
        _uiState.update { it.copy(selectedEvent = event) }
    }

    fun closeEvent() {
        _uiState.update { it.copy(selectedEvent = null) }
    }

    fun openChapter(chapter: OrderChapter) {
        _uiState.update { it.copy(selectedChapter = chapter) }
    }

    fun closeChapter() {
        _uiState.update { it.copy(selectedChapter = null) }
    }

    fun openInquiryDialog() {
        _uiState.update { it.copy(showInquiryDialog = true) }
    }

    fun closeInquiryDialog() {
        _uiState.update { it.copy(showInquiryDialog = false) }
    }

    fun submitInquiry(fullName: String, email: String, preferredChapterId: String, interestArea: String) {
        val dateText = SimpleDateFormat("MMM d, yyyy", Locale.getDefault()).format(Date())
        val inquiry = MemberInquiry(
            fullName = fullName.trim(),
            email = email.trim(),
            preferredChapterId = preferredChapterId,
            interestArea = interestArea,
            submittedDate = dateText,
        )
        preferences.setMemberInquiry(inquiry)
        val chapterName = OrderRepository.chapters.firstOrNull { it.id == preferredChapterId }?.name ?: "the Order"
        _uiState.update {
            it.copy(
                memberInquiry = inquiry,
                showInquiryDialog = false,
                snackbarMessage = "Inquiry card saved for $chapterName",
            )
        }
    }

    fun openAboutDialog() {
        _uiState.update { it.copy(showAboutDialog = true) }
    }

    fun closeAboutDialog() {
        _uiState.update { it.copy(showAboutDialog = false) }
    }

    fun resetFiltersOnEvents() {
        _uiState.update { it.copy(eventCategoryFilter = EventCategory.ALL, showGoingOnly = false) }
    }

    fun resetFiltersOnChapters() {
        _uiState.update { it.copy(chapterSearchQuery = "", chapterRegionFilter = ChapterRegion.ALL) }
    }

    fun clearSnackbar() {
        _uiState.update { it.copy(snackbarMessage = null) }
    }
}
