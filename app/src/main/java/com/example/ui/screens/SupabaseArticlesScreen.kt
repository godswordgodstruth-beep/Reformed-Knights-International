package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.material.icons.outlined.Article
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.rounded.AddLink
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Create
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.ArticleCategory
import com.example.data.ContentReport
import com.example.data.OrderPreferences
import com.example.data.OrgContent
import com.example.data.SupabaseArticle
import com.example.data.SupabaseRepository
import com.example.ui.components.AttachMediaDialog
import com.example.ui.components.DrawableBannerImage
import com.example.ui.components.IntentActions
import com.example.ui.components.RichMediaPreviewList
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SupabaseArticlesScreen(
    repository: SupabaseRepository,
    preferences: OrderPreferences? = null,
    onMessage: (String) -> Unit,
    contentPadding: PaddingValues,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var articles by remember { mutableStateOf<List<SupabaseArticle>>(emptyList()) }
    var isLoading by remember { mutableStateOf(repository.isConfigured) }
    var loadError by remember { mutableStateOf<String?>(null) }

    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf<ArticleCategory?>(null) }
    var readingArticle by remember { mutableStateOf<SupabaseArticle?>(null) }
    var reportingArticle by remember { mutableStateOf<SupabaseArticle?>(null) }
    var showSubmitSheet by remember { mutableStateOf(false) }

    fun reload() {
        if (!repository.isConfigured) {
            isLoading = false
            loadError = null
            articles = emptyList()
            return
        }
        scope.launch {
            isLoading = true
            loadError = null
            repository.fetchPublishedArticles()
                .onSuccess { list ->
                    articles = list
                    list.firstOrNull()?.id?.let { preferences?.setLastSeenArticleId(it) }
                }
                .onFailure { loadError = it.message ?: "Could not load articles." }
            isLoading = false
        }
    }

    LaunchedEffect(repository.isConfigured) {
        reload()
    }

    val filteredArticles = remember(articles, searchQuery, selectedCategory) {
        val q = searchQuery.trim().lowercase()
        articles.filter { article ->
            val catOk = selectedCategory == null ||
                article.category.equals(selectedCategory!!.label, ignoreCase = true)
            val queryOk = q.isEmpty() ||
                article.title.lowercase().contains(q) ||
                article.authorName.lowercase().contains(q) ||
                article.body.lowercase().contains(q)
            catOk && queryOk
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 680.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(
                top = contentPadding.calculateTopPadding(),
                bottom = contentPadding.calculateBottomPadding() + 92.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item(key = "banner") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(170.dp),
                ) {
                    DrawableBannerImage(
                        resId = R.drawable.img_membership_hall_1798658672922,
                        contentDescription = stringResource(R.string.cd_articles_banner),
                        modifier = Modifier.fillMaxSize(),
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(Color(0x440A1426), Color(0xD90A1426)),
                                ),
                            ),
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 20.dp, vertical = 18.dp),
                        verticalArrangement = Arrangement.Bottom,
                    ) {
                        Text(
                            text = "LIVE COMMUNITY JOURNAL",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFFF5DF9E),
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = "Articles",
                            style = MaterialTheme.typography.headlineLarge,
                            color = Color.White,
                        )
                        Text(
                            text = "Read published articles anytime — no sign-in required.",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFFE7EBF3),
                        )
                    }
                }
            }

            if (!repository.isConfigured) {
                item(key = "not_configured") {
                    SupabaseSetupNoticeCard(
                        featureName = "live articles and guest submissions",
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                }
            } else {
                item(key = "controls") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            OutlinedTextField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                placeholder = { Text("Search articles...") },
                                leadingIcon = {
                                    Icon(Icons.Rounded.Search, contentDescription = null)
                                },
                                trailingIcon = {
                                    if (searchQuery.isNotEmpty()) {
                                        IconButton(onClick = { searchQuery = "" }) {
                                            Icon(
                                                Icons.Rounded.Close,
                                                contentDescription = stringResource(R.string.cd_clear_search),
                                            )
                                        }
                                    }
                                },
                                singleLine = true,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("articles_search_input"),
                            )
                            Surface(
                                shape = MaterialTheme.shapes.medium,
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            ) {
                                IconButton(
                                    onClick = { reload() },
                                    modifier = Modifier.testTag("articles_refresh_button"),
                                ) {
                                    Icon(
                                        Icons.Rounded.Refresh,
                                        contentDescription = "Refresh articles",
                                        tint = MaterialTheme.colorScheme.primary,
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            FilterChip(
                                selected = selectedCategory == null,
                                onClick = { selectedCategory = null },
                                label = { Text("All") },
                                modifier = Modifier.heightIn(min = 48.dp),
                            )
                            ArticleCategory.entries.forEach { cat ->
                                FilterChip(
                                    selected = selectedCategory == cat,
                                    onClick = {
                                        selectedCategory = if (selectedCategory == cat) null else cat
                                    },
                                    label = { Text(cat.label) },
                                    modifier = Modifier.heightIn(min = 48.dp),
                                )
                            }
                        }
                    }
                }

                when {
                    isLoading && articles.isEmpty() -> {
                        item(key = "loading") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 48.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                CircularProgressIndicator()
                            }
                        }
                    }

                    loadError != null && articles.isEmpty() -> {
                        item(key = "error") {
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp),
                                shape = MaterialTheme.shapes.large,
                                color = MaterialTheme.colorScheme.errorContainer,
                            ) {
                                Column(
                                    modifier = Modifier.padding(20.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Text(
                                        text = "Could not load articles",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onErrorContainer,
                                    )
                                    Text(
                                        text = loadError.orEmpty(),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onErrorContainer,
                                    )
                                    OutlinedButton(onClick = { reload() }) {
                                        Text("Try Again")
                                    }
                                }
                            }
                        }
                    }

                    filteredArticles.isEmpty() -> {
                        item(key = "empty") {
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp),
                                shape = MaterialTheme.shapes.large,
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(24.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Article,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.secondary,
                                        modifier = Modifier.size(36.dp),
                                    )
                                    Text(
                                        text = if (articles.isEmpty()) {
                                            "No published articles yet"
                                        } else {
                                            "No matching articles"
                                        },
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                    Text(
                                        text = if (articles.isEmpty()) {
                                            "Tap Write Article below to send the first submission for admin review."
                                        } else {
                                            "Try clearing your search or choosing a different category."
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }

                    else -> {
                        items(filteredArticles, key = { it.id }) { article ->
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp)
                                    .clip(MaterialTheme.shapes.large)
                                    .clickable { readingArticle = article }
                                    .testTag("article_card_${article.id}"),
                                shape = MaterialTheme.shapes.large,
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(18.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Surface(
                                            shape = MaterialTheme.shapes.small,
                                            color = MaterialTheme.colorScheme.secondaryContainer,
                                        ) {
                                            Text(
                                                text = article.category.uppercase(),
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                            )
                                        }
                                        Text(
                                            text = "${article.formattedDate} · ${article.readMinutes} min read",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    Text(
                                        text = article.title,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Text(
                                        text = article.excerpt,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 3,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = "By ${article.authorName}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.Medium,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        ExtendedFloatingActionButton(
            onClick = { showSubmitSheet = true },
            icon = { Icon(Icons.Rounded.Create, contentDescription = null) },
            text = { Text("Write Article") },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(
                    end = 16.dp,
                    bottom = contentPadding.calculateBottomPadding() + 16.dp,
                )
                .testTag("write_article_fab"),
        )
    }

    readingArticle?.let { article ->
        ArticleReaderDialog(
            article = article,
            onError = onMessage,
            onDismiss = { readingArticle = null },
            onReport = {
                readingArticle = null
                reportingArticle = article
            },
        )
    }

    reportingArticle?.let { article ->
        ReportReasonDialog(
            title = "Report Article",
            subtitle = "Tell leadership why \"${article.title}\" needs review.",
            onDismiss = { reportingArticle = null },
            onSubmit = { reason ->
                scope.launch {
                    repository.submitReport(
                        targetType = ContentReport.TYPE_ARTICLE,
                        targetId = article.id,
                        reason = reason,
                    )
                        .onSuccess {
                            reportingArticle = null
                            onMessage("Report sent to admins for review.")
                        }
                        .onFailure {
                            onMessage(it.message ?: "Could not send report.")
                        }
                }
            },
        )
    }

    if (showSubmitSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        var authorName by remember { mutableStateOf("") }
        var title by remember { mutableStateOf("") }
        var category by remember { mutableStateOf(ArticleCategory.COMMUNITY) }
        var body by remember { mutableStateOf("") }
        var isSending by remember { mutableStateOf(false) }
        var submitError by remember { mutableStateOf<String?>(null) }
        var showAttachDialog by remember { mutableStateOf(false) }

        val canSend = authorName.trim().length >= 2 &&
            title.trim().length >= 3 &&
            body.trim().length >= 10 &&
            !isSending

        ModalBottomSheet(
            onDismissRequest = { if (!isSending) showSubmitSheet = false },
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
                    text = "Submit Article for Review",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = if (repository.isConfigured) {
                        "No sign-in needed. Your article goes straight into the Admin review queue before appearing publicly."
                    } else {
                        "Live database isn't connected yet. You can still send your draft to leadership by email below."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                OutlinedTextField(
                    value = authorName,
                    onValueChange = { if (it.length <= 80) authorName = it },
                    label = { Text("Your name") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("submit_article_author_input"),
                )
                OutlinedTextField(
                    value = title,
                    onValueChange = { if (it.length <= 120) title = it },
                    label = { Text("Article title") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("submit_article_title_input"),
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
                    label = { Text("Write your article") },
                    supportingText = { Text("${body.trim().length}/5000 — paste links, videos, or GIFs too") },
                    minLines = 5,
                    maxLines = 12,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("submit_article_body_input"),
                )

                OutlinedButton(
                    onClick = { showAttachDialog = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("article_attach_media_button"),
                ) {
                    Icon(Icons.Rounded.AddLink, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Add Link, Video, or GIF")
                }

                submitError?.let { msg ->
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }

                if (repository.isConfigured) {
                    Button(
                        onClick = {
                            scope.launch {
                                isSending = true
                                submitError = null
                                repository.submitGuestArticle(
                                    authorName = authorName,
                                    title = title,
                                    category = category,
                                    bodyText = body,
                                )
                                    .onSuccess {
                                        showSubmitSheet = false
                                        onMessage("Sent! Your article is waiting for Admin approval.")
                                    }
                                    .onFailure {
                                        submitError = it.message ?: "Could not submit article."
                                    }
                                isSending = false
                            }
                        },
                        enabled = canSend,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 50.dp)
                            .testTag("submit_article_queue_button"),
                    ) {
                        if (isSending) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary,
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                        }
                        Text(if (isSending) "Sending..." else "Send to Admin Review Queue")
                    }
                } else {
                    Button(
                        onClick = {
                            IntentActions.submitArticleByEmail(
                                context = context,
                                authorName = authorName,
                                title = title,
                                category = category.label,
                                body = body,
                                onError = onMessage,
                            )
                        },
                        enabled = canSend,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 50.dp),
                    ) {
                        Icon(Icons.Rounded.Email, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Email Draft to Leadership")
                    }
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
                        onMessage("Article text is too long to add another link (max 5,000 characters).")
                    }
                    showAttachDialog = false
                },
            )
        }
    }
}

@Composable
private fun ArticleReaderDialog(
    article: SupabaseArticle,
    onError: (String) -> Unit,
    onDismiss: () -> Unit,
    onReport: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = article.category.uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = article.title,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = "By ${article.authorName} · ${article.formattedDate}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Text(
                    text = article.body,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                RichMediaPreviewList(
                    text = article.body,
                    onError = onError,
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onReport) {
                Icon(Icons.Outlined.Flag, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Report")
            }
        },
        confirmButton = {
            Button(onClick = onDismiss) {
                Text("Close")
            }
        },
    )
}

@Composable
fun ReportReasonDialog(
    title: String,
    subtitle: String,
    onDismiss: () -> Unit,
    onSubmit: (String) -> Unit,
) {
    var reason by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = reason,
                    onValueChange = { if (it.length <= 500) reason = it },
                    label = { Text("Reason") },
                    minLines = 3,
                    maxLines = 6,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
        confirmButton = {
            Button(
                onClick = { onSubmit(reason.trim()) },
                enabled = reason.trim().length >= 3,
            ) {
                Text("Send Report")
            }
        },
    )
}

@Composable
fun SupabaseSetupNoticeCard(
    featureName: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    imageVector = Icons.Outlined.CloudOff,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary,
                )
                Text(
                    text = "Database Setup Almost Complete",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            Text(
                text = "To turn on $featureName, finish connecting your free Supabase project by adding SUPABASE_URL and SUPABASE_ANON_KEY in AI Studio Secrets (and running supabase_schema.sql in Supabase).",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = "Meanwhile, you can still reach leadership directly at ${OrgContent.CONTACT_EMAIL}.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }
}
