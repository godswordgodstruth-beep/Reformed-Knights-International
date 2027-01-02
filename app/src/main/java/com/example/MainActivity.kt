package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Article
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.rounded.Article
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.AppTab
import com.example.data.OrderPreferences
import com.example.data.SupabaseRepository
import com.example.notifications.CommunityNotificationHelper
import com.example.ui.screens.GuestAccountScreen
import com.example.ui.screens.GuestDirectoryScreen
import com.example.ui.screens.GuestHomeScreen
import com.example.ui.screens.SupabaseAdminScreen
import com.example.ui.screens.SupabaseArticlesScreen
import com.example.ui.screens.SupabaseChatScreen
import com.example.ui.screens.WhoWeAreScreen
import com.example.ui.theme.ReformedKnightsTheme
import com.example.ui.theme.ThemeMode
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val context = LocalContext.current
            val preferences = remember { OrderPreferences(context.applicationContext) }
            val supabaseRepository = remember { SupabaseRepository() }
            var themeMode by remember { mutableStateOf(preferences.getThemeMode()) }

            LaunchedEffect(Unit) {
                CommunityNotificationHelper.ensureChannel(context.applicationContext)
                if (preferences.isNotificationsEnabled() &&
                    CommunityNotificationHelper.hasNotificationPermission(context.applicationContext)
                ) {
                    CommunityNotificationHelper.scheduleBackgroundChecks(context.applicationContext)
                }
            }

            ReformedKnightsTheme(themeMode = themeMode) {
                ReformedKnightsApp(
                    repository = supabaseRepository,
                    preferences = preferences,
                    themeMode = themeMode,
                    onSelectTheme = { mode ->
                        themeMode = mode
                        preferences.setThemeMode(mode)
                    },
                )
            }
        }
    }
}

@Composable
private fun ReformedKnightsApp(
    repository: SupabaseRepository,
    preferences: OrderPreferences,
    themeMode: ThemeMode,
    onSelectTheme: (ThemeMode) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var selectedTab by remember { mutableStateOf(AppTab.HOME) }
    var showWhoWeAre by remember { mutableStateOf(false) }
    var showAdminPortal by remember { mutableStateOf(false) }

    val onMessage: (String) -> Unit = { msg ->
        scope.launch { snackbarHostState.showSnackbar(msg) }
    }

    val fullScreenOpen = showWhoWeAre || showAdminPortal

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            modifier = Modifier.imePadding(),
            snackbarHost = { SnackbarHost(snackbarHostState) },
            contentWindowInsets = WindowInsets.safeDrawing,
            bottomBar = {
                if (!useRail && !fullScreenOpen) {
                    NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                        AppTab.entries.forEach { tab ->
                            val selected = selectedTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = {
                                    showWhoWeAre = false
                                    showAdminPortal = false
                                    selectedTab = tab
                                },
                                icon = {
                                    Icon(
                                        imageVector = tabIcon(tab, selected),
                                        contentDescription = tab.label,
                                    )
                                },
                                label = { Text(tab.label) },
                                modifier = Modifier.testTag("nav_${tab.name.lowercase()}"),
                            )
                        }
                    }
                }
            },
        ) { innerPadding ->
            Row(modifier = Modifier.fillMaxSize()) {
                if (useRail && !fullScreenOpen) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.padding(top = innerPadding.calculateTopPadding()),
                    ) {
                        AppTab.entries.forEach { tab ->
                            val selected = selectedTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = {
                                    showWhoWeAre = false
                                    showAdminPortal = false
                                    selectedTab = tab
                                },
                                icon = {
                                    Icon(
                                        imageVector = tabIcon(tab, selected),
                                        contentDescription = tab.label,
                                    )
                                },
                                label = { Text(tab.label) },
                                modifier = Modifier.testTag("rail_${tab.name.lowercase()}"),
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                    val contentPadding = if (useRail && !fullScreenOpen) {
                        PaddingValues(
                            top = innerPadding.calculateTopPadding(),
                            bottom = innerPadding.calculateBottomPadding(),
                        )
                    } else {
                        innerPadding
                    }

                    when {
                        showWhoWeAre -> {
                            WhoWeAreScreen(
                                onBack = { showWhoWeAre = false },
                                onMessage = onMessage,
                                contentPadding = contentPadding,
                            )
                        }

                        showAdminPortal -> {
                            SupabaseAdminScreen(
                                repository = repository,
                                onBack = { showAdminPortal = false },
                                onMessage = onMessage,
                                contentPadding = contentPadding,
                            )
                        }

                        else -> {
                            when (selectedTab) {
                                AppTab.HOME -> GuestHomeScreen(
                                    onOpenWhoWeAre = { showWhoWeAre = true },
                                    onOpenArticles = { selectedTab = AppTab.ARTICLES },
                                    onOpenDirectory = { selectedTab = AppTab.DIRECTORY },
                                    onMessage = onMessage,
                                    contentPadding = contentPadding,
                                )

                                AppTab.ARTICLES -> SupabaseArticlesScreen(
                                    repository = repository,
                                    preferences = preferences,
                                    onMessage = onMessage,
                                    contentPadding = contentPadding,
                                )

                                AppTab.CHAT -> SupabaseChatScreen(
                                    repository = repository,
                                    preferences = preferences,
                                    onMessage = onMessage,
                                    contentPadding = contentPadding,
                                )

                                AppTab.DIRECTORY -> GuestDirectoryScreen(
                                    onMessage = onMessage,
                                    contentPadding = contentPadding,
                                )

                                AppTab.ORDER -> GuestAccountScreen(
                                    themeMode = themeMode,
                                    onSelectTheme = onSelectTheme,
                                    onOpenWhoWeAre = { showWhoWeAre = true },
                                    onOpenAdminPortal = { showAdminPortal = true },
                                    preferences = preferences,
                                    onMessage = onMessage,
                                    contentPadding = contentPadding,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun tabIcon(tab: AppTab, selected: Boolean) = when (tab) {
    AppTab.HOME -> if (selected) Icons.Rounded.Home else Icons.Outlined.Home
    AppTab.ARTICLES -> if (selected) Icons.Rounded.Article else Icons.Outlined.Article
    AppTab.CHAT -> if (selected) Icons.Rounded.Forum else Icons.Outlined.Forum
    AppTab.DIRECTORY -> if (selected) Icons.Rounded.Groups else Icons.Outlined.Groups
    AppTab.ORDER -> if (selected) Icons.Rounded.Info else Icons.Outlined.Info
}
