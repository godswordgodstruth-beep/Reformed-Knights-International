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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Article
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.rounded.Article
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.auth.SignInResult
import com.example.auth.signInWithGoogleInteractive
import com.example.auth.signOutWithCleanup
import com.example.data.AppTab
import com.example.data.MemberRepository
import com.example.data.OrderPreferences
import com.example.ui.AdminViewModel
import com.example.ui.screens.AdminPortalScreen
import com.example.ui.screens.AdminSignInScreen
import com.example.ui.screens.GuestAccountScreen
import com.example.ui.screens.GuestArticlesScreen
import com.example.ui.screens.GuestDirectoryScreen
import com.example.ui.screens.GuestHomeScreen
import com.example.ui.screens.WhoWeAreScreen
import com.example.ui.theme.ReformedKnightsTheme
import com.example.ui.theme.ThemeMode
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val context = LocalContext.current
            val preferences = remember { OrderPreferences(context.applicationContext) }
            val repository = remember { MemberRepository.create(context.applicationContext) }
            var themeMode by remember { mutableStateOf(preferences.getThemeMode()) }

            ReformedKnightsTheme(themeMode = themeMode) {
                ReformedKnightsApp(
                    repository = repository,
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
    repository: MemberRepository,
    themeMode: ThemeMode,
    onSelectTheme: (ThemeMode) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val auth = remember { FirebaseAuth.getInstance() }
    var currentUser by remember { mutableStateOf(auth.currentUser) }
    var isSigningIn by remember { mutableStateOf(false) }
    var authError by remember { mutableStateOf<String?>(null) }

    var selectedTab by remember { mutableStateOf(AppTab.HOME) }
    var showWhoWeAre by remember { mutableStateOf(false) }
    var showAdminPortal by remember { mutableStateOf(false) }

    DisposableEffect(auth) {
        val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
            currentUser = firebaseAuth.currentUser
        }
        auth.addAuthStateListener(listener)
        onDispose { auth.removeAuthStateListener(listener) }
    }

    val onMessage: (String) -> Unit = { msg ->
        scope.launch { snackbarHostState.showSnackbar(msg) }
    }

    val fullScreenOpen = showWhoWeAre || showAdminPortal

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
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
                            val user = currentUser
                            if (user == null) {
                                AdminSignInScreen(
                                    isBusy = isSigningIn,
                                    errorMessage = authError,
                                    onGoogleSignIn = {
                                        if (isSigningIn) return@AdminSignInScreen
                                        scope.launch {
                                            authError = null
                                            isSigningIn = true
                                            when (val result = signInWithGoogleInteractive(context, auth)) {
                                                is SignInResult.Success -> currentUser = result.user
                                                SignInResult.Cancelled -> Unit
                                                is SignInResult.Error -> authError = result.message
                                            }
                                            isSigningIn = false
                                        }
                                    },
                                    onBack = { showAdminPortal = false },
                                    contentPadding = contentPadding,
                                )
                            } else {
                                key(user.uid) {
                                    val adminViewModel: AdminViewModel = viewModel(
                                        key = "admin_${user.uid}",
                                        factory = viewModelFactory {
                                            initializer {
                                                AdminViewModel(
                                                    repository = repository,
                                                    currentUser = user,
                                                )
                                            }
                                        },
                                    )
                                    LaunchedEffect(adminViewModel) {
                                        adminViewModel.messages.collect { msg ->
                                            snackbarHostState.showSnackbar(msg)
                                        }
                                    }
                                    AdminPortalScreen(
                                        viewModel = adminViewModel,
                                        onBack = { showAdminPortal = false },
                                        onSignOut = {
                                            scope.launch {
                                                signOutWithCleanup(context, auth)
                                                currentUser = null
                                            }
                                        },
                                        contentPadding = contentPadding,
                                    )
                                }
                            }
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

                                AppTab.ARTICLES -> GuestArticlesScreen(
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
    AppTab.DIRECTORY -> if (selected) Icons.Rounded.Groups else Icons.Outlined.Groups
    AppTab.ORDER -> if (selected) Icons.Rounded.Info else Icons.Outlined.Info
}
