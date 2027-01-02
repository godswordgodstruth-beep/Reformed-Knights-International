package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material.icons.rounded.AddLink
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.ChatMessage
import com.example.data.ContentReport
import com.example.data.OrderPreferences
import com.example.data.SupabaseRepository
import com.example.data.TypingEntry
import com.example.notifications.CommunityNotificationHelper
import com.example.ui.components.AttachMediaDialog
import com.example.ui.components.RichMediaPreviewList
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

@Composable
fun SupabaseChatScreen(
    repository: SupabaseRepository,
    preferences: OrderPreferences,
    onMessage: (String) -> Unit,
    contentPadding: PaddingValues,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    val adminSession by repository.adminSession.collectAsState()
    val isAdmin = adminSession?.isAdmin == true

    val senderTag = remember { preferences.getOrCreateChatTag() }
    var nickname by remember { mutableStateOf(preferences.getChatNickname()) }
    var blockedTags by remember { mutableStateOf(preferences.getBlockedTags()) }
    var showNicknameDialog by remember { mutableStateOf(false) }

    var alertsEnabled by remember {
        mutableStateOf(
            preferences.isNotificationsEnabled() &&
                CommunityNotificationHelper.hasNotificationPermission(context),
        )
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            preferences.setNotificationsEnabled(true)
            CommunityNotificationHelper.scheduleBackgroundChecks(context)
            alertsEnabled = true
            onMessage("Alerts enabled! You'll be notified about new messages and articles.")
        } else {
            preferences.setNotificationsEnabled(false)
            alertsEnabled = false
            onMessage("Notification permission denied. You can enable it anytime in phone settings.")
        }
    }

    var messages by remember { mutableStateOf<List<ChatMessage>>(emptyList()) }
    var activeTypers by remember { mutableStateOf<List<TypingEntry>>(emptyList()) }
    var isLoading by remember { mutableStateOf(repository.isConfigured) }
    var loadError by remember { mutableStateOf<String?>(null) }

    var draft by remember { mutableStateOf("") }
    var isSending by remember { mutableStateOf(false) }
    var lastSentMs by remember { mutableLongStateOf(0L) }
    var lastTypingPingMs by remember { mutableLongStateOf(0L) }
    var reportingMessage by remember { mutableStateOf<ChatMessage?>(null) }
    var showAttachDialog by remember { mutableStateOf(false) }

    val visibleMessages = remember(messages, blockedTags) {
        messages.filter { msg -> msg.senderTag.isBlank() || msg.senderTag !in blockedTags }
    }

    val visibleTypers = remember(activeTypers, blockedTags, senderTag) {
        activeTypers.filter { t -> t.senderTag != senderTag && t.senderTag !in blockedTags }
    }

    val typingText = remember(visibleTypers) {
        when (visibleTypers.size) {
            0 -> ""
            1 -> "${visibleTypers[0].senderName} is typing…"
            2 -> "${visibleTypers[0].senderName} and ${visibleTypers[1].senderName} are typing…"
            else -> "${visibleTypers[0].senderName} and ${visibleTypers.size - 1} others are typing…"
        }
    }

    suspend fun fetchLatest(scrollIfNew: Boolean) {
        if (!repository.isConfigured) {
            isLoading = false
            return
        }
        val previousCount = messages.size
        repository.fetchChatMessages()
            .onSuccess { list ->
                messages = list
                list.lastOrNull()?.id?.let { preferences.setLastSeenChatId(it) }
                loadError = null
                if (scrollIfNew && list.size > previousCount && list.isNotEmpty()) {
                    listState.animateScrollToItem((list.size - 1).coerceAtLeast(0))
                }
            }
            .onFailure {
                if (messages.isEmpty()) {
                    loadError = it.message ?: "Could not load chat messages."
                }
            }
        activeTypers = repository.fetchActiveTypers(excludeTag = senderTag)
        isLoading = false
    }

    DisposableEffect(senderTag) {
        onDispose {
            scope.launch { repository.clearTyping(senderTag) }
        }
    }

    LaunchedEffect(repository.isConfigured) {
        if (!repository.isConfigured) {
            isLoading = false
            return@LaunchedEffect
        }
        fetchLatest(scrollIfNew = true)
        while (isActive) {
            delay(3_000L)
            fetchLatest(scrollIfNew = true)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 680.dp)
                .fillMaxSize()
                .padding(
                    top = contentPadding.calculateTopPadding(),
                    bottom = contentPadding.calculateBottomPadding(),
                ),
        ) {
            // Header
            Surface(
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Forum,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(24.dp),
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Community Chat",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = if (nickname.isBlank()) {
                                "No sign-in required"
                            } else {
                                "Chatting as $nickname" + if (isAdmin) " (Admin)" else ""
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    IconButton(
                        onClick = {
                            if (alertsEnabled) {
                                preferences.setNotificationsEnabled(false)
                                CommunityNotificationHelper.cancelBackgroundChecks(context)
                                alertsEnabled = false
                                onMessage("Background alerts turned off.")
                            } else {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                    !CommunityNotificationHelper.hasNotificationPermission(context)
                                ) {
                                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                } else {
                                    preferences.setNotificationsEnabled(true)
                                    CommunityNotificationHelper.scheduleBackgroundChecks(context)
                                    alertsEnabled = true
                                    onMessage("Alerts enabled! You'll be notified about new messages and articles.")
                                }
                            }
                        },
                        modifier = Modifier.testTag("chat_alerts_toggle_button"),
                    ) {
                        Icon(
                            imageVector = if (alertsEnabled) {
                                Icons.Rounded.NotificationsActive
                            } else {
                                Icons.Outlined.NotificationsOff
                            },
                            contentDescription = if (alertsEnabled) "Turn off alerts" else "Turn on alerts",
                            tint = if (alertsEnabled) {
                                MaterialTheme.colorScheme.secondary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                        )
                    }
                    if (nickname.isNotBlank()) {
                        IconButton(onClick = { showNicknameDialog = true }) {
                            Icon(
                                Icons.Rounded.Edit,
                                contentDescription = "Change display name",
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                    IconButton(
                        onClick = { scope.launch { fetchLatest(scrollIfNew = true) } },
                        modifier = Modifier.testTag("chat_refresh_button"),
                    ) {
                        Icon(
                            Icons.Rounded.Refresh,
                            contentDescription = "Refresh chat",
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }

            if (blockedTags.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "${blockedTags.size} sender(s) hidden on this device.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    TextButton(
                        onClick = {
                            preferences.clearBlockedTags()
                            blockedTags = emptySet()
                            onMessage("Cleared blocked senders.")
                        },
                    ) {
                        Text("Show all")
                    }
                }
            }

            if (!repository.isConfigured) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(16.dp),
                    contentAlignment = Alignment.TopCenter,
                ) {
                    SupabaseSetupNoticeCard(featureName = "live community chat")
                }
            } else {
                // Messages list
                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    when {
                        isLoading && visibleMessages.isEmpty() -> {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                CircularProgressIndicator()
                            }
                        }

                        loadError != null && visibleMessages.isEmpty() -> {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(24.dp),
                                verticalArrangement = Arrangement.Center,
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Text(
                                    text = loadError.orEmpty(),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.error,
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                                Button(onClick = { scope.launch { fetchLatest(scrollIfNew = true) } }) {
                                    Text("Retry")
                                }
                            }
                        }

                        visibleMessages.isEmpty() -> {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(24.dp),
                                verticalArrangement = Arrangement.Center,
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Forum,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(40.dp),
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = "Start the conversation",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(
                                    text = "Be kind and respectful. Say hello to the fellowship below.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }

                        else -> {
                            LazyColumn(
                                state = listState,
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                item(key = "guidelines") {
                                    Text(
                                        text = "Keep fellowship respectful. Tap ⋮ on any message to report or hide a sender.",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(bottom = 4.dp),
                                    )
                                }
                                items(visibleMessages, key = { it.id }) { msg ->
                                    ChatBubbleRow(
                                        message = msg,
                                        isMine = msg.senderTag.isNotBlank() && msg.senderTag == senderTag,
                                        canAdminDelete = isAdmin,
                                        onError = onMessage,
                                        onReport = { reportingMessage = msg },
                                        onBlock = {
                                            if (msg.senderTag.isNotBlank()) {
                                                preferences.blockTag(msg.senderTag)
                                                blockedTags = preferences.getBlockedTags()
                                                onMessage("Hid messages from ${msg.senderName}.")
                                            }
                                        },
                                        onDelete = {
                                            scope.launch {
                                                repository.deleteChatMessageAdmin(msg.id)
                                                    .onSuccess {
                                                        messages = messages.filterNot { it.id == msg.id }
                                                        onMessage("Message deleted.")
                                                    }
                                                    .onFailure {
                                                        onMessage(it.message ?: "Could not delete message.")
                                                    }
                                            }
                                        },
                                        onBan = {
                                            scope.launch {
                                                repository.banSenderAdmin(
                                                    senderTag = msg.senderTag,
                                                    senderName = msg.senderName,
                                                    reason = "Muted by admin from chat",
                                                )
                                                    .onSuccess {
                                                        onMessage("${msg.senderName} can no longer post in chat.")
                                                    }
                                                    .onFailure {
                                                        onMessage(it.message ?: "Could not mute sender.")
                                                    }
                                            }
                                        },
                                    )
                                }
                            }
                        }
                    }
                }

                // Live typing indicator bar
                AnimatedVisibility(visible = typingText.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f))
                            .padding(horizontal = 16.dp, vertical = 6.dp)
                            .testTag("chat_typing_indicator"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(12.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.secondary,
                        )
                        Text(
                            text = typingText,
                            style = MaterialTheme.typography.labelSmall,
                            fontStyle = FontStyle.Italic,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                // Composer bar
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    if (nickname.isBlank()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = "Choose a display name to join chat.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Button(
                                onClick = { showNicknameDialog = true },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("chat_set_nickname_button"),
                            ) {
                                Text("Pick Name")
                            }
                        }
                    } else {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            IconButton(
                                onClick = { showAttachDialog = true },
                                modifier = Modifier.testTag("chat_attach_media_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AddLink,
                                    contentDescription = "Add link, video, or GIF",
                                    tint = MaterialTheme.colorScheme.secondary,
                                )
                            }
                            OutlinedTextField(
                                value = draft,
                                onValueChange = { updated ->
                                    if (updated.length <= 500) {
                                        draft = updated
                                        val now = System.currentTimeMillis()
                                        if (updated.isBlank()) {
                                            lastTypingPingMs = 0L
                                            scope.launch { repository.clearTyping(senderTag) }
                                        } else if (now - lastTypingPingMs >= 2_500L) {
                                            lastTypingPingMs = now
                                            scope.launch { repository.setTyping(senderTag, nickname) }
                                        }
                                    }
                                },
                                placeholder = { Text("Write a message...") },
                                maxLines = 4,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("chat_message_input"),
                            )
                            Button(
                                onClick = {
                                    val now = System.currentTimeMillis()
                                    if (now - lastSentMs < 2000L) {
                                        onMessage("Please wait a moment before sending again.")
                                        return@Button
                                    }
                                    val textToSend = draft.trim()
                                    if (textToSend.isEmpty() || isSending) return@Button
                                    scope.launch {
                                        isSending = true
                                        repository.clearTyping(senderTag)
                                        lastTypingPingMs = 0L
                                        repository.sendChatMessage(
                                            senderName = nickname,
                                            senderTag = senderTag,
                                            messageText = textToSend,
                                            postAsAdmin = isAdmin,
                                        )
                                            .onSuccess {
                                                draft = ""
                                                lastSentMs = System.currentTimeMillis()
                                                fetchLatest(scrollIfNew = true)
                                            }
                                            .onFailure {
                                                onMessage(it.message ?: "Could not send message.")
                                            }
                                        isSending = false
                                    }
                                },
                                enabled = draft.trim().isNotEmpty() && !isSending,
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("chat_send_button"),
                            ) {
                                if (isSending) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp,
                                        color = MaterialTheme.colorScheme.onPrimary,
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.Send,
                                        contentDescription = "Send message",
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showNicknameDialog) {
        var input by remember { mutableStateOf(nickname) }
        AlertDialog(
            onDismissRequest = { showNicknameDialog = false },
            title = { Text("Your Chat Display Name") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "No email or password needed. Pick the name others will see in chat.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OutlinedTextField(
                        value = input,
                        onValueChange = { if (it.length <= 40) input = it },
                        label = { Text("Display name") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("chat_nickname_input"),
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showNicknameDialog = false }) { Text("Cancel") }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val clean = input.trim()
                        preferences.setChatNickname(clean)
                        nickname = clean
                        showNicknameDialog = false
                    },
                    enabled = input.trim().length >= 2,
                    modifier = Modifier.testTag("chat_save_nickname_button"),
                ) {
                    Text("Save")
                }
            },
        )
    }

    if (showAttachDialog) {
        AttachMediaDialog(
            onDismiss = { showAttachDialog = false },
            onInsert = { url ->
                val appended = if (draft.isBlank()) url else "${draft.trimEnd()}\n$url"
                if (appended.length <= 500) {
                    draft = appended
                } else {
                    onMessage("Message is too long to add another link (max 500 characters).")
                }
                showAttachDialog = false
            },
        )
    }

    reportingMessage?.let { target ->
        ReportReasonDialog(
            title = "Report Message",
            subtitle = "Flag this message from ${target.senderName} for admin review.",
            onDismiss = { reportingMessage = null },
            onSubmit = { reason ->
                scope.launch {
                    repository.submitReport(
                        targetType = ContentReport.TYPE_CHAT,
                        targetId = target.id,
                        reason = reason,
                    )
                        .onSuccess {
                            reportingMessage = null
                            onMessage("Report sent to admins.")
                        }
                        .onFailure {
                            onMessage(it.message ?: "Could not send report.")
                        }
                }
            },
        )
    }
}

@Composable
private fun ChatBubbleRow(
    message: ChatMessage,
    isMine: Boolean,
    canAdminDelete: Boolean,
    onError: (String) -> Unit,
    onReport: () -> Unit,
    onBlock: () -> Unit,
    onDelete: () -> Unit,
    onBan: () -> Unit,
) {
    var menuOpen by remember { mutableStateOf(false) }
    val bgColor = when {
        message.isAdmin -> MaterialTheme.colorScheme.secondaryContainer
        isMine -> MaterialTheme.colorScheme.primaryContainer
        else -> MaterialTheme.colorScheme.surface
    }
    val fgColor = when {
        message.isAdmin -> MaterialTheme.colorScheme.onSecondaryContainer
        isMine -> MaterialTheme.colorScheme.onPrimaryContainer
        else -> MaterialTheme.colorScheme.onSurface
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isMine) Arrangement.End else Arrangement.Start,
    ) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = bgColor,
            border = if (isMine || message.isAdmin) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.widthIn(max = 310.dp),
        ) {
            Column(
                modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 10.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = message.senderName,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = fgColor,
                    )
                    if (message.isAdmin) {
                        Icon(
                            imageVector = Icons.Rounded.VerifiedUser,
                            contentDescription = "Admin",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(14.dp),
                        )
                    }
                    Spacer(modifier = Modifier.weight(1f))
                    Text(
                        text = message.formattedTime,
                        style = MaterialTheme.typography.labelSmall,
                        color = fgColor.copy(alpha = 0.7f),
                    )
                    if (!isMine || canAdminDelete) {
                        Box {
                            IconButton(
                                onClick = { menuOpen = true },
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.MoreVert,
                                    contentDescription = "Message options",
                                    tint = fgColor.copy(alpha = 0.8f),
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                            DropdownMenu(
                                expanded = menuOpen,
                                onDismissRequest = { menuOpen = false },
                            ) {
                                if (!isMine) {
                                    DropdownMenuItem(
                                        text = { Text("Report") },
                                        leadingIcon = { Icon(Icons.Outlined.Flag, contentDescription = null) },
                                        onClick = {
                                            menuOpen = false
                                            onReport()
                                        },
                                    )
                                    if (message.senderTag.isNotBlank()) {
                                        DropdownMenuItem(
                                            text = { Text("Block sender") },
                                            leadingIcon = { Icon(Icons.Outlined.Block, contentDescription = null) },
                                            onClick = {
                                                menuOpen = false
                                                onBlock()
                                            },
                                        )
                                    }
                                }
                                if (canAdminDelete) {
                                    DropdownMenuItem(
                                        text = { Text("Delete (Admin)") },
                                        leadingIcon = { Icon(Icons.Outlined.DeleteOutline, contentDescription = null) },
                                        onClick = {
                                            menuOpen = false
                                            onDelete()
                                        },
                                    )
                                    if (!isMine && message.senderTag.isNotBlank()) {
                                        DropdownMenuItem(
                                            text = { Text("Mute / Ban Sender") },
                                            leadingIcon = { Icon(Icons.Outlined.Block, contentDescription = null) },
                                            onClick = {
                                                menuOpen = false
                                                onBan()
                                            },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                Text(
                    text = message.body,
                    style = MaterialTheme.typography.bodyMedium,
                    color = fgColor,
                    modifier = Modifier.padding(end = 8.dp),
                )
                RichMediaPreviewList(
                    text = message.body,
                    onError = onError,
                    modifier = Modifier.padding(top = 8.dp, end = 8.dp),
                )
            }
        }
    }
}
