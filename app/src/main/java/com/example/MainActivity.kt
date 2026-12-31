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
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.rounded.Article
import androidx.compose.material.icons.rounded.Create
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.FloatingActionButton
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.auth.SignInResult
import com.example.auth.attemptAutoSignIn
import com.example.auth.signInWithGoogleInteractive
import com.example.auth.signOutWithCleanup
import com.example.data.AppTab
import com.example.data.MemberRepository
import com.example.data.OrderPreferences
import com.example.ui.AppViewModel
import com.example.ui.components.ArticleComposerSheet
import com.example.ui.components.ArticleReaderSheet
import com.example.ui.components.DirectoryEditorSheet
import com.example.ui.components.ReportArticleDialog
import com.example.ui.screens.AccountScreen
import com.example.ui.screens.ArticlesScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.DirectoryScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.WhoWeAreScreen
import com.example.ui.theme.ReformedKnightsTheme
import com.example.ui.theme.ThemeMode
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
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
    val auth = remember { FirebaseAuth.getInstance() }
    var currentUser by remember { mutableStateOf(auth.currentUser) }
    var isSigningIn by remember { mutableStateOf(false) }
    var authError by remember { mutableStateOf<String?>(null) }
    val authSnackbar = remember { SnackbarHostState() }

    DisposableEffect(auth) {
        val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
            currentUser = firebaseAuth.currentUser
        }
        auth.addAuthStateListener(listener)
        onDispose { auth.removeAuthStateListener(listener) }
    }

    LaunchedEffect(Unit) {
        if (auth.currentUser == null) {
            attemptAutoSignIn(context, auth)?.let { user ->
                currentUser = user
            }
        }
    }

    val user = currentUser
    if (user == null) {
        Scaffold(
            snackbarHost = { SnackbarHost(authSnackbar) },
            contentWindowInsets = WindowInsets.safeDrawing,
        ) { _ ->
            AuthScreen(
                isBusy = isSigningIn,
                errorMessage = authError,
                onGoogleSignIn = {
                    if (isSigningIn) return@AuthScreen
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
                onMessage = { msg ->
                    scope.launch { authSnackbar.showSnackbar(msg) }
                },
            )
        }
    } else {
        key(user.uid) {
            val viewModel: AppViewModel = viewModel(
                key = user.uid,
                factory = viewModelFactory {
                    initializer { AppViewModel(repository = repository, currentUser = user) }
                },
            )
            AuthenticatedAppContent(
                viewModel = viewModel,
                themeMode = themeMode,
                onSelectTheme = onSelectTheme,
                onSignOut = {
                    scope.launch {
                        signOutWithCleanup(context, auth)
                        currentUser = null
                    }
                },
            )
        }
    }
}

@Composable
private fun AuthenticatedAppContent(
    viewModel: AppViewModel,
    themeMode: ThemeMode,
    onSelectTheme: (ThemeMode) -> Unit,
    onSignOut: () -> Unit,
) {
    val selectedTab by viewModel.selectedTab.collectAsStateWithLifecycle()
    val showWhoWeAre by viewModel.showWhoWeAre.collectAsStateWithLifecycle()
    val articlesState by viewModel.articlesState.collectAsStateWithLifecycle()
    val directoryState by viewModel.directoryState.collectAsStateWithLifecycle()
    val myDirectoryEntry by viewModel.myDirectoryEntry.collectAsStateWithLifecycle()
    val articleSearch by viewModel.articleSearch.collectAsStateWithLifecycle()
    val selectedCategory by viewModel.selectedArticleCategory.collectAsStateWithLifecycle()
    val directorySearch by viewModel.directorySearch.collectAsStateWithLifecycle()
    val activeArticle by viewModel.activeArticle.collectAsStateWithLifecycle()
    val editingArticle by viewModel.editingArticle.collectAsStateWithLifecycle()
    val showArticleComposer by viewModel.showArticleComposer.collectAsStateWithLifecycle()
    val showDirectoryEditor by viewModel.showDirectoryEditor.collectAsStateWithLifecycle()
    val reportingArticle by viewModel.reportingArticle.collectAsStateWithLifecycle()
    val isSaving by viewModel.isSaving.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(viewModel) {
        viewModel.messages.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            contentWindowInsets = WindowInsets.safeDrawing,
            floatingActionButton = {
                if (!showWhoWeAre && selectedTab == AppTab.ARTICLES) {
                    FloatingActionButton(
                        onClick = viewModel::openNewArticleComposer,
                        containerColor = MaterialTheme.colorScheme.secondary,
                        contentColor = MaterialTheme.colorScheme.onSecondary,
                        modifier = Modifier.testTag("articles_fab"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Create,
                            contentDescription = "Write Article",
                        )
                    }
                }
            },
            bottomBar = {
                if (!useRail && !showWhoWeAre) {
                    NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                        AppTab.entries.forEach { tab ->
                            val selected = selectedTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(tab) },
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
                if (useRail && !showWhoWeAre) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.padding(top = innerPadding.calculateTopPadding()),
                    ) {
                        AppTab.entries.forEach { tab ->
                            val selected = selectedTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(tab) },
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
                    val contentPadding = if (useRail && !showWhoWeAre) {
                        PaddingValues(
                            top = innerPadding.calculateTopPadding(),
                            bottom = innerPadding.calculateBottomPadding(),
                        )
                    } else {
                        innerPadding
                    }

                    if (showWhoWeAre) {
                        WhoWeAreScreen(
                            onBack = viewModel::closeWhoWeAre,
                            onMessage = viewModel::postMessage,
                            contentPadding = contentPadding,
                        )
                    } else {
                        when (selectedTab) {
                            AppTab.HOME -> HomeScreen(
                                memberName = viewModel.userDisplayName,
                                articlesState = articlesState,
                                onOpenWhoWeAre = viewModel::openWhoWeAre,
                                onOpenArticles = { viewModel.selectTab(AppTab.ARTICLES) },
                                onWriteArticle = viewModel::openNewArticleComposer,
                                onOpenDirectory = { viewModel.selectTab(AppTab.DIRECTORY) },
                                onReadArticle = viewModel::openArticleReader,
                                onMessage = viewModel::postMessage,
                                contentPadding = contentPadding,
                            )

                            AppTab.ARTICLES -> ArticlesScreen(
                                articlesState = articlesState,
                                searchQuery = articleSearch,
                                selectedCategory = selectedCategory,
                                onSearchChange = viewModel::updateArticleSearch,
                                onCategorySelect = viewModel::selectArticleCategory,
                                onWriteArticle = viewModel::openNewArticleComposer,
                                onReadArticle = viewModel::openArticleReader,
                                contentPadding = contentPadding,
                            )

                            AppTab.DIRECTORY -> DirectoryScreen(
                                directoryState = directoryState,
                                myEntry = myDirectoryEntry,
                                currentUserId = viewModel.userId,
                                searchQuery = directorySearch,
                                onSearchChange = viewModel::updateDirectorySearch,
                                onEditMyProfile = viewModel::openDirectoryEditor,
                                contentPadding = contentPadding,
                            )

                            AppTab.ORDER -> AccountScreen(
                                displayName = viewModel.userDisplayName,
                                email = viewModel.userEmail,
                                themeMode = themeMode,
                                onSelectTheme = onSelectTheme,
                                onOpenWhoWeAre = viewModel::openWhoWeAre,
                                onSignOut = onSignOut,
                                onMessage = viewModel::postMessage,
                                contentPadding = contentPadding,
                            )
                        }
                    }
                }
            }
        }
    }

    activeArticle?.let { article ->
        ArticleReaderSheet(
            article = article,
            canManage = viewModel.canManageArticle(article),
            isSaving = isSaving,
            onDismiss = viewModel::dismissArticleReader,
            onEdit = { viewModel.openEditArticleComposer(article) },
            onDelete = { viewModel.deleteArticle(article) },
            onReport = { viewModel.openReportDialog(article) },
            onMessage = viewModel::postMessage,
        )
    }

    if (showArticleComposer) {
        ArticleComposerSheet(
            existing = editingArticle,
            defaultAuthorName = viewModel.userDisplayName,
            isSaving = isSaving,
            onDismiss = viewModel::dismissArticleComposer,
            onSave = { title, category, body, author ->
                viewModel.saveArticle(title, category, body, author)
            },
        )
    }

    if (showDirectoryEditor) {
        DirectoryEditorSheet(
            existing = myDirectoryEntry,
            defaultName = viewModel.userDisplayName,
            isSaving = isSaving,
            onDismiss = viewModel::dismissDirectoryEditor,
            onSave = { name, role, location, bio, contactNote, show ->
                viewModel.saveDirectoryProfile(name, role, location, bio, contactNote, show)
            },
            onRemove = viewModel::removeMyDirectoryProfile,
        )
    }

    reportingArticle?.let { article ->
        ReportArticleDialog(
            articleTitle = article.title,
            isSaving = isSaving,
            onDismiss = viewModel::dismissReportDialog,
            onSubmit = { reason -> viewModel.submitArticleReport(article.id, reason) },
        )
    }
}

private fun tabIcon(tab: AppTab, selected: Boolean) = when (tab) {
    AppTab.HOME -> if (selected) Icons.Rounded.Home else Icons.Outlined.Home
    AppTab.ARTICLES -> if (selected) Icons.Rounded.Article else Icons.Outlined.Article
    AppTab.DIRECTORY -> if (selected) Icons.Rounded.Groups else Icons.Outlined.Groups
    AppTab.ORDER -> if (selected) Icons.Rounded.Person else Icons.Outlined.Person
}
