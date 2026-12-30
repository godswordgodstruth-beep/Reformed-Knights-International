package com.example

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.outlined.Event
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.AppTab
import com.example.data.OrderRepository
import com.example.ui.OrderViewModel
import com.example.ui.components.AboutOrderDialog
import com.example.ui.components.ChapterDetailSheet
import com.example.ui.components.DispatchDetailSheet
import com.example.ui.components.EventDetailSheet
import com.example.ui.components.InquiryFormDialog
import com.example.ui.screens.ChaptersScreen
import com.example.ui.screens.EventsScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.OrderScreen
import com.example.ui.screens.WhoWeAreScreen
import com.example.ui.theme.ReformedKnightsTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val orderViewModel: OrderViewModel = viewModel()
            val uiState by orderViewModel.uiState.collectAsStateWithLifecycle()

            ReformedKnightsTheme(themeMode = uiState.themeMode) {
                ReformedKnightsApp(
                    viewModel = orderViewModel,
                )
            }
        }
    }
}

private data class TabNavItem(
    val tab: AppTab,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String,
)

private val fourTabs = listOf(
    TabNavItem(
        tab = AppTab.HOME,
        labelRes = R.string.tab_home,
        selectedIcon = Icons.Filled.Shield,
        unselectedIcon = Icons.Outlined.Shield,
        testTag = "nav_tab_home",
    ),
    TabNavItem(
        tab = AppTab.EVENTS,
        labelRes = R.string.tab_events,
        selectedIcon = Icons.Filled.Event,
        unselectedIcon = Icons.Outlined.Event,
        testTag = "nav_tab_events",
    ),
    TabNavItem(
        tab = AppTab.CHAPTERS,
        labelRes = R.string.tab_chapters,
        selectedIcon = Icons.Filled.Public,
        unselectedIcon = Icons.Outlined.Public,
        testTag = "nav_tab_chapters",
    ),
    TabNavItem(
        tab = AppTab.ORDER,
        labelRes = R.string.tab_order,
        selectedIcon = Icons.Filled.Groups,
        unselectedIcon = Icons.Outlined.Groups,
        testTag = "nav_tab_order",
    ),
)

@Composable
fun ReformedKnightsApp(
    viewModel: OrderViewModel,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(uiState.snackbarMessage) {
        val message = uiState.snackbarMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
        viewModel.clearSnackbar()
    }

    // Back from Who We Are or secondary tabs returns cleanly
    BackHandler(enabled = uiState.showWhoWeArePage) {
        viewModel.closeWhoWeAre()
    }
    BackHandler(enabled = !uiState.showWhoWeArePage && uiState.selectedTab != AppTab.HOME) {
        viewModel.selectTab(AppTab.HOME)
    }

    val rsvpCount = uiState.rsvpedEventIds.size

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 600.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (!useNavRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        tonalElevation = 3.dp,
                        windowInsets = WindowInsets.navigationBars,
                    ) {
                        fourTabs.forEach { item ->
                            val selected = uiState.selectedTab == item.tab
                            val showBadge = item.tab == AppTab.EVENTS && rsvpCount > 0
                            NavigationBarItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(item.tab) },
                                modifier = Modifier.testTag(item.testTag),
                                icon = {
                                    BadgedBox(
                                        badge = {
                                            if (showBadge) {
                                                Badge(
                                                    containerColor = MaterialTheme.colorScheme.secondary,
                                                    contentColor = MaterialTheme.colorScheme.onSecondary,
                                                ) {
                                                    Text("$rsvpCount")
                                                }
                                            }
                                        },
                                    ) {
                                        Icon(
                                            imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                            contentDescription = stringResource(item.labelRes),
                                        )
                                    }
                                },
                                label = {
                                    Text(
                                        text = stringResource(item.labelRes),
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    )
                                },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                ),
                            )
                        }
                    }
                }
            },
        ) { innerPadding ->
            Row(modifier = Modifier.fillMaxSize()) {
                if (useNavRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.windowInsetsPadding(WindowInsets.safeDrawing),
                    ) {
                        fourTabs.forEach { item ->
                            val selected = uiState.selectedTab == item.tab
                            val showBadge = item.tab == AppTab.EVENTS && rsvpCount > 0
                            NavigationRailItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(item.tab) },
                                modifier = Modifier.testTag(item.testTag),
                                icon = {
                                    BadgedBox(
                                        badge = {
                                            if (showBadge) {
                                                Badge(
                                                    containerColor = MaterialTheme.colorScheme.secondary,
                                                    contentColor = MaterialTheme.colorScheme.onSecondary,
                                                ) {
                                                    Text("$rsvpCount")
                                                }
                                            }
                                        },
                                    ) {
                                        Icon(
                                            imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                            contentDescription = stringResource(item.labelRes),
                                        )
                                    }
                                },
                                label = {
                                    Text(
                                        text = stringResource(item.labelRes),
                                        style = MaterialTheme.typography.labelMedium,
                                    )
                                },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                ),
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                    Crossfade(
                        targetState = uiState.selectedTab,
                        animationSpec = tween(durationMillis = 200),
                        label = "tab_crossfade",
                    ) { tab ->
                        when (tab) {
                            AppTab.HOME -> HomeScreen(
                                uiState = uiState,
                                contentPadding = innerPadding,
                                onJoinClick = { viewModel.selectTab(AppTab.ORDER) },
                                onExploreEventsClick = { viewModel.selectTab(AppTab.EVENTS) },
                                onNextPrinciple = viewModel::nextPrinciple,
                                onToggleBookmarkPrinciple = viewModel::toggleBookmarkPrinciple,
                                onDispatchClick = viewModel::openDispatch,
                                onExploreChaptersClick = { viewModel.selectTab(AppTab.CHAPTERS) },
                                onOpenWebsiteClick = { openWebsite(context, OrderRepository.OFFICIAL_WEBSITE_URL) },
                                onWhoWeAreClick = viewModel::openWhoWeAre,
                            )

                            AppTab.EVENTS -> EventsScreen(
                                uiState = uiState,
                                contentPadding = innerPadding,
                                onCategorySelected = viewModel::setEventCategory,
                                onToggleGoingOnly = viewModel::toggleGoingOnly,
                                onToggleRsvp = viewModel::toggleRsvp,
                                onEventClick = viewModel::openEvent,
                                onResetFilters = viewModel::resetFiltersOnEvents,
                            )

                            AppTab.CHAPTERS -> ChaptersScreen(
                                uiState = uiState,
                                contentPadding = innerPadding,
                                onSearchQueryChange = viewModel::updateChapterSearch,
                                onRegionSelected = viewModel::setChapterRegion,
                                onToggleFollow = viewModel::toggleFollowChapter,
                                onChapterClick = viewModel::openChapter,
                                onResetFilters = viewModel::resetFiltersOnChapters,
                            )

                            AppTab.ORDER -> OrderScreen(
                                uiState = uiState,
                                contentPadding = innerPadding,
                                onOpenInquiryDialog = viewModel::openInquiryDialog,
                                onViewGoingEvents = viewModel::openEventsGoingFilter,
                                onViewChapters = { viewModel.selectTab(AppTab.CHAPTERS) },
                                onToggleExpandVirtue = viewModel::toggleExpandVirtue,
                                onTogglePledgeVirtue = viewModel::togglePledgeVirtue,
                                onSelectThemeMode = viewModel::setThemeMode,
                                onShareApp = {
                                    shareText(context, context.getString(R.string.share_app_text))
                                },
                                onOpenWebsite = {
                                    openWebsite(context, OrderRepository.OFFICIAL_WEBSITE_URL)
                                },
                                onWhoWeAreClick = viewModel::openWhoWeAre,
                                onOpenAboutDialog = viewModel::openAboutDialog,
                            )
                        }
                    }
                }
            }
        }
    }

    AnimatedVisibility(
        visible = uiState.showWhoWeArePage,
        enter = slideInHorizontally(initialOffsetX = { it / 4 }) + fadeIn(tween(220)),
        exit = slideOutHorizontally(targetOffsetX = { it / 4 }) + fadeOut(tween(180)),
    ) {
        WhoWeAreScreen(
            onBackClick = viewModel::closeWhoWeAre,
            onOpenWebsiteClick = { openWebsite(context, OrderRepository.OFFICIAL_WEBSITE_URL) },
            onJoinClick = {
                viewModel.closeWhoWeAre()
                viewModel.selectTab(AppTab.ORDER)
                viewModel.openInquiryDialog()
            },
            onExploreChaptersClick = {
                viewModel.selectTab(AppTab.CHAPTERS)
            },
            onShareClick = {
                shareText(context, context.getString(R.string.share_app_text))
            },
        )
    }

    // Modal bottom sheets & dialogs
    uiState.selectedDispatch?.let { dispatch ->
        DispatchDetailSheet(
            dispatch = dispatch,
            onDismiss = viewModel::closeDispatch,
            onShare = { text -> shareText(context, text) },
        )
    }

    uiState.selectedEvent?.let { event ->
        EventDetailSheet(
            event = event,
            isGoing = uiState.rsvpedEventIds.contains(event.id),
            onDismiss = viewModel::closeEvent,
            onToggleRsvp = { viewModel.toggleRsvp(event) },
            onShare = { text -> shareText(context, text) },
        )
    }

    uiState.selectedChapter?.let { chapter ->
        ChapterDetailSheet(
            chapter = chapter,
            isFollowing = uiState.followedChapterIds.contains(chapter.id),
            onDismiss = viewModel::closeChapter,
            onToggleFollow = { viewModel.toggleFollowChapter(chapter) },
            onEmailChapter = { email, subject -> sendEmail(context, email, subject) },
            onOpenWebsite = { openWebsite(context, OrderRepository.OFFICIAL_WEBSITE_URL) },
        )
    }

    if (uiState.showInquiryDialog) {
        InquiryFormDialog(
            existingInquiry = uiState.memberInquiry,
            onDismiss = viewModel::closeInquiryDialog,
            onSubmit = viewModel::submitInquiry,
        )
    }

    if (uiState.showAboutDialog) {
        AboutOrderDialog(
            onDismiss = viewModel::closeAboutDialog,
            onOpenWebsite = { openWebsite(context, OrderRepository.OFFICIAL_WEBSITE_URL) },
        )
    }
}

private fun openWebsite(context: Context, url: String) {
    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
    try {
        context.startActivity(intent)
    } catch (_: ActivityNotFoundException) {
        // No browser installed on device
    }
}

private fun shareText(context: Context, text: String) {
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, text)
    }
    try {
        context.startActivity(Intent.createChooser(intent, "Share via"))
    } catch (_: ActivityNotFoundException) {
        // No share handler installed on device
    }
}

private fun sendEmail(context: Context, recipient: String, subject: String) {
    val intent = Intent(Intent.ACTION_SENDTO).apply {
        data = Uri.parse("mailto:$recipient")
        putExtra(Intent.EXTRA_SUBJECT, subject)
    }
    try {
        context.startActivity(intent)
    } catch (_: ActivityNotFoundException) {
        // No email client installed on device
    }
}
