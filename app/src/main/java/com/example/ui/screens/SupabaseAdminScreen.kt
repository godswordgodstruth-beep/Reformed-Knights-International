package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.HourglassTop
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddLink
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.ArticleCategory
import com.example.data.BannedSender
import com.example.data.ContentReport
import com.example.data.OrgContent
import com.example.data.SupabaseArticle
import com.example.data.SupabaseRepository
import com.example.ui.components.AttachMediaDialog
import com.example.ui.components.OrderCrestBadge
import com.example.ui.components.RichMediaPreviewList
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SupabaseAdminScreen(
    repository: SupabaseRepository,
    onBack: () -> Unit,
    onMessage: (String) -> Unit,
    contentPadding: PaddingValues,
) {
    BackHandler(onBack = onBack)

    val scope = rememberCoroutineScope()
    val session by repository.adminSession.collectAsState()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 720.dp)
                .fillMaxSize()
                .padding(bottom = contentPadding.calculateBottomPadding()),
        ) {
            TopAppBar(
                title = { Text("Admin Portal") },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("admin_back_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.cd_back),
                        )
                    }
                },
                actions = {
                    if (session != null) {
                        IconButton(
                            onClick = {
                                repository.signOutAdmin()
                                onMessage("Signed out of Admin Portal.")
                            },
                            modifier = Modifier.testTag("admin_sign_out_button"),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Logout,
                                contentDescription = stringResource(R.string.action_sign_out),
                            )
                        }
                    }
                },
            )

            when {
                !repository.isConfigured -> {
                    Box(modifier = Modifier.padding(16.dp)) {
                        SupabaseSetupNoticeCard(featureName = "the Admin Portal")
                    }
                }

                session == null -> {
                    AdminEmailSignInBody(
                        repository = repository,
                        onSignedIn = { s ->
                            if (s.isAdmin) {
                                onMessage("Welcome back, Admin!")
                            } else {
                                onMessage("Signed in, but this account is not yet on the admin_users list.")
                            }
                        },
                    )
                }

                !session!!.isAdmin -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        OrderCrestBadge(size = 64.dp)
                        Text(
                            text = "Admin Access Not Enabled",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = "You signed in as ${session!!.email}, but this user isn't listed in public.admin_users yet. Run the final SQL line in supabase_schema.sql in Supabase SQL Editor, then sign in again.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Button(onClick = { repository.signOutAdmin() }) {
                            Text("Sign Out")
                        }
                    }
                }

                else -> {
                    AdminDashboardBody(
                        repository = repository,
                        adminEmail = session!!.email,
                        onMessage = onMessage,
                    )
                }
            }
        }
    }
}

@Composable
private fun AdminEmailSignInBody(
    repository: SupabaseRepository,
    onSignedIn: (com.example.data.SupabaseAdminSession) -> Unit,
) {
    val scope = rememberCoroutineScope()
    var email by remember { mutableStateOf(OrgContent.ADMIN_EMAIL) }
    var password by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    var isBusy by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        OrderCrestBadge(size = 76.dp)
        Text(
            text = "Leadership Sign-In",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.SemiBold,
        )
        Text(
            text = "Sign in with your Supabase Admin email and password to approve guest articles, publish new posts, and moderate chat. No Google Testing mode required.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        OutlinedTextField(
            value = email,
            onValueChange = { email = it },
            label = { Text("Admin email") },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("admin_email_input"),
        )
        OutlinedTextField(
            value = password,
            onValueChange = { password = it },
            label = { Text("Password") },
            singleLine = true,
            visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
            trailingIcon = {
                IconButton(onClick = { showPassword = !showPassword }) {
                    Icon(
                        imageVector = if (showPassword) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                        contentDescription = if (showPassword) "Hide password" else "Show password",
                    )
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .testTag("admin_password_input"),
        )

        errorMessage?.let { msg ->
            Text(
                text = msg,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
        }

        Button(
            onClick = {
                if (isBusy) return@Button
                scope.launch {
                    isBusy = true
                    errorMessage = null
                    repository.signInAdmin(email, password)
                        .onSuccess { session -> onSignedIn(session) }
                        .onFailure { errorMessage = it.message ?: "Sign-in failed." }
                    isBusy = false
                }
            },
            enabled = email.isNotBlank() && password.length >= 6 && !isBusy,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 50.dp)
                .testTag("admin_sign_in_button"),
        ) {
            if (isBusy) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.onPrimary,
                )
                Spacer(modifier = Modifier.width(8.dp))
            } else {
                Icon(Icons.Rounded.AdminPanelSettings, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
            }
            Text(if (isBusy) "Signing In..." else "Sign In to Admin Portal")
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AdminDashboardBody(
    repository: SupabaseRepository,
    adminEmail: String,
    onMessage: (String) -> Unit,
) {
    val scope = rememberCoroutineScope()
    var articles by remember { mutableStateOf<List<SupabaseArticle>>(emptyList()) }
    var reports by remember { mutableStateOf<List<ContentReport>>(emptyList()) }
    var bannedSenders by remember { mutableStateOf<List<BannedSender>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    var editingArticle by remember { mutableStateOf<SupabaseArticle?>(null) }
    var showNewComposer by remember { mutableStateOf(false) }
    var deleteTarget by remember { mutableStateOf<SupabaseArticle?>(null) }

    fun reloadAll() {
        scope.launch {
            isLoading = true
            errorMessage = null
            repository.fetchAllArticlesAdmin()
                .onSuccess { articles = it }
                .onFailure { errorMessage = it.message }
            repository.fetchReportsAdmin()
                .onSuccess { reports = it }
            repository.fetchBannedSendersAdmin()
                .onSuccess { bannedSenders = it }
            isLoading = false
        }
    }

    LaunchedEffect(Unit) {
        reloadAll()
    }

    val pendingArticles = remember(articles) {
        articles.filter { it.status == SupabaseArticle.STATUS_PENDING }
    }
    val publishedArticles = remember(articles) {
        articles.filter { it.status == SupabaseArticle.STATUS_PUBLISHED }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item(key = "header_actions") {
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Signed in as Admin",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = adminEmail,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        IconButton(onClick = { reloadAll() }) {
                            Icon(Icons.Rounded.Refresh, contentDescription = "Refresh dashboard")
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Button(
                            onClick = { showNewComposer = true },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("admin_new_article_button"),
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Write & Publish")
                        }
                    }
                }
            }
        }

        if (isLoading && articles.isEmpty()) {
            item(key = "loading") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 32.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator()
                }
            }
        }

        errorMessage?.let { msg ->
            item(key = "err") {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = msg,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(14.dp),
                    )
                }
            }
        }

        // Pending Guest Submissions Queue
        item(key = "pending_header") {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(Icons.Outlined.HourglassTop, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                Text(
                    text = "Pending Guest Submissions (${pendingArticles.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }

        if (pendingArticles.isEmpty()) {
            item(key = "pending_empty") {
                Text(
                    text = "No guest articles waiting for review right now.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            items(pendingArticles, key = { "p_${it.id}" }) { article ->
                AdminArticleCard(
                    article = article,
                    isPending = true,
                    onError = onMessage,
                    onApprove = {
                        scope.launch {
                            repository.approveArticleAdmin(article.id)
                                .onSuccess {
                                    onMessage("Published! Guests can read it live right now.")
                                    reloadAll()
                                }
                                .onFailure { onMessage(it.message ?: "Could not publish.") }
                        }
                    },
                    onEdit = { editingArticle = article },
                    onDelete = { deleteTarget = article },
                )
            }
        }

        // Published Articles
        item(key = "published_header") {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(Icons.Outlined.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text(
                    text = "Published Articles (${publishedArticles.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }

        if (publishedArticles.isEmpty()) {
            item(key = "published_empty") {
                Text(
                    text = "No articles published yet.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            items(publishedArticles, key = { "pub_${it.id}" }) { article ->
                AdminArticleCard(
                    article = article,
                    isPending = false,
                    onError = onMessage,
                    onApprove = null,
                    onEdit = { editingArticle = article },
                    onDelete = { deleteTarget = article },
                )
            }
        }

        // Moderation Reports
        item(key = "reports_header") {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(Icons.Outlined.Flag, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                Text(
                    text = "Moderation Reports (${reports.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }

        if (reports.isEmpty()) {
            item(key = "reports_empty") {
                Text(
                    text = "No reported articles or messages.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            items(reports, key = { "r_${it.id}" }) { report ->
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = "Reported ${report.targetType.uppercase()}",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.error,
                            )
                            Text(
                                text = report.formattedDate,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Text(
                            text = report.reason,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            OutlinedButton(
                                onClick = {
                                    scope.launch {
                                        val deleteResult = if (report.targetType == ContentReport.TYPE_CHAT) {
                                            repository.deleteChatMessageAdmin(report.targetId)
                                        } else {
                                            repository.deleteArticleAdmin(report.targetId)
                                        }
                                        deleteResult
                                            .onSuccess {
                                                repository.deleteReportAdmin(report.id)
                                                onMessage("Removed reported item.")
                                                reloadAll()
                                            }
                                            .onFailure { onMessage(it.message ?: "Could not remove item.") }
                                    }
                                },
                                modifier = Modifier.weight(1f),
                            ) {
                                Text("Delete Item")
                            }
                            TextButton(
                                onClick = {
                                    scope.launch {
                                        repository.deleteReportAdmin(report.id)
                                            .onSuccess {
                                                onMessage("Report dismissed.")
                                                reloadAll()
                                            }
                                            .onFailure { onMessage(it.message ?: "Could not dismiss report.") }
                                    }
                                },
                                modifier = Modifier.weight(1f),
                            ) {
                                Text("Dismiss")
                            }
                        }
                    }
                }
            }
        }

        // Muted / Banned Chat Users
        item(key = "banned_header") {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(Icons.Outlined.Block, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                Text(
                    text = "Muted / Banned Users (${bannedSenders.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }

        if (bannedSenders.isEmpty()) {
            item(key = "banned_empty") {
                Text(
                    text = "No users are muted. To mute someone, open Community Chat while signed in as Admin, tap ⋮ on their message, and choose Mute / Ban Sender.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            items(bannedSenders, key = { "ban_${it.senderTag}" }) { banned ->
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = banned.senderName.ifBlank { "Unnamed sender" },
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = "Tag ${banned.senderTag} · ${banned.formattedDate}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        OutlinedButton(
                            onClick = {
                                scope.launch {
                                    repository.unbanSenderAdmin(banned.senderTag)
                                        .onSuccess {
                                            onMessage("Unbanned ${banned.senderName}.")
                                            reloadAll()
                                        }
                                        .onFailure { onMessage(it.message ?: "Could not unban.") }
                                }
                            },
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) {
                            Text("Unban")
                        }
                    }
                }
            }
        }
    }

    if (showNewComposer || editingArticle != null) {
        val current = editingArticle
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        var authorName by remember(current) { mutableStateOf(current?.authorName ?: OrgContent.ORG_NAME) }
        var title by remember(current) { mutableStateOf(current?.title.orEmpty()) }
        var category by remember(current) {
            mutableStateOf(ArticleCategory.fromLabel(current?.category ?: ArticleCategory.COMMUNITY.label))
        }
        var body by remember(current) { mutableStateOf(current?.body.orEmpty()) }
        var isSaving by remember { mutableStateOf(false) }
        var showAttachDialog by remember { mutableStateOf(false) }

        ModalBottomSheet(
            onDismissRequest = {
                if (!isSaving) {
                    showNewComposer = false
                    editingArticle = null
                }
            },
            sheetState = sheetState,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = if (current == null) "Write & Publish Article" else "Edit Article",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                )
                OutlinedTextField(
                    value = authorName,
                    onValueChange = { if (it.length <= 80) authorName = it },
                    label = { Text("Author name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = title,
                    onValueChange = { if (it.length <= 120) title = it },
                    label = { Text("Title") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ArticleCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat.label) },
                            modifier = Modifier.heightIn(min = 48.dp),
                        )
                    }
                }
                OutlinedTextField(
                    value = body,
                    onValueChange = { if (it.length <= 5000) body = it },
                    label = { Text("Article text") },
                    minLines = 6,
                    maxLines = 14,
                    supportingText = { Text("${body.trim().length}/5000 — paste links, videos, or GIFs too") },
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedButton(
                    onClick = { showAttachDialog = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp),
                ) {
                    Icon(Icons.Rounded.AddLink, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Add Link, Video, or GIF")
                }
                Button(
                    onClick = {
                        scope.launch {
                            isSaving = true
                            val result = if (current == null) {
                                repository.publishAdminArticle(authorName, title, category, body)
                            } else {
                                repository.updateArticleAdmin(
                                    articleId = current.id,
                                    authorName = authorName,
                                    title = title,
                                    category = category,
                                    bodyText = body,
                                    status = SupabaseArticle.STATUS_PUBLISHED,
                                )
                            }
                            result
                                .onSuccess {
                                    showNewComposer = false
                                    editingArticle = null
                                    onMessage("Article is now live for all guests!")
                                    reloadAll()
                                }
                                .onFailure { onMessage(it.message ?: "Could not save article.") }
                            isSaving = false
                        }
                    },
                    enabled = authorName.trim().length >= 2 &&
                        title.trim().length >= 3 &&
                        body.trim().length >= 10 &&
                        !isSaving,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 50.dp),
                ) {
                    Text(if (isSaving) "Publishing..." else "Publish Live Now")
                }
            }
        }

        if (showAttachDialog) {
            AttachMediaDialog(
                onDismiss = { showAttachDialog = false },
                onInsert = { url ->
                    val appended = if (body.isBlank()) url else "${body.trimEnd()}\n\n$url"
                    if (appended.length <= 5000) {
                        body = appended
                    } else {
                        onMessage("Article text is too long to add another link.")
                    }
                    showAttachDialog = false
                },
            )
        }
    }

    deleteTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("Delete Article?") },
            text = { Text("This permanently removes \"${target.title}\".") },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) { Text("Cancel") }
            },
            confirmButton = {
                Button(
                    onClick = {
                        scope.launch {
                            repository.deleteArticleAdmin(target.id)
                                .onSuccess {
                                    deleteTarget = null
                                    onMessage("Article deleted.")
                                    reloadAll()
                                }
                                .onFailure { onMessage(it.message ?: "Could not delete article.") }
                        }
                    },
                ) {
                    Text("Delete")
                }
            },
        )
    }
}

@Composable
private fun AdminArticleCard(
    article: SupabaseArticle,
    isPending: Boolean,
    onError: (String) -> Unit,
    onApprove: (() -> Unit)?,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = 1.dp,
            color = if (isPending) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outlineVariant,
        ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "${article.category.uppercase()} · ${article.formattedDate}",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isPending) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = if (isPending) "PENDING" else "LIVE",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isPending) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold,
                )
            }
            Text(
                text = article.title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = "By ${article.authorName}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
            )
            Text(
                text = article.excerpt,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            RichMediaPreviewList(
                text = article.body,
                onError = onError,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (onApprove != null) {
                    Button(
                        onClick = onApprove,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp),
                    ) {
                        Text("Approve")
                    }
                }
                OutlinedButton(
                    onClick = onEdit,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp),
                ) {
                    Icon(Icons.Outlined.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(if (isPending) "Edit" else "Edit")
                }
                IconButton(onClick = onDelete) {
                    Icon(
                        imageVector = Icons.Outlined.DeleteOutline,
                        contentDescription = "Delete article",
                        tint = MaterialTheme.colorScheme.error,
                    )
                }
            }
        }
    }
}
