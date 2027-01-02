package com.example.ui.components

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.GifBox
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.ImageLoader
import coil.compose.AsyncImage
import coil.decode.GifDecoder
import coil.decode.ImageDecoderDecoder
import coil.request.ImageRequest

enum class MediaAttachmentKind(val label: String, val hint: String) {
    LINK("Link", "https://example.com"),
    VIDEO("Video", "https://youtu.be/... or video link"),
    GIF("GIF / Image", "https://media.giphy.com/.../giphy.gif"),
}

sealed interface ParsedMediaItem {
    val url: String

    data class GifOrImage(override val url: String, val isGif: Boolean) : ParsedMediaItem
    data class Video(override val url: String, val thumbnailUrl: String?, val hostLabel: String) : ParsedMediaItem
    data class WebLink(override val url: String, val hostLabel: String) : ParsedMediaItem
}

private val urlRegex = Regex("""https?://[^\s<>"]+""", RegexOption.IGNORE_CASE)
private val youtubeIdRegex = Regex("^[a-zA-Z0-9_-]{11}$")

fun sanitizeWebUrl(raw: String): String? {
    val cleaned = raw.trim().trimEnd('.', ',', ';', ')', ']', '!')
    if (cleaned.length < 10) return null
    val parsed = runCatching { Uri.parse(cleaned) }.getOrNull() ?: return null
    val scheme = parsed.scheme?.lowercase() ?: return null
    if (scheme != "https" && scheme != "http") return null
    if (parsed.host.isNullOrBlank()) return null
    return cleaned
}

fun extractYouTubeId(url: String): String? {
    val uri = runCatching { Uri.parse(url) }.getOrNull() ?: return null
    val host = uri.host?.lowercase()?.removePrefix("www.") ?: return null
    val candidate = when {
        host == "youtu.be" -> uri.pathSegments.firstOrNull()
        host == "youtube.com" || host == "m.youtube.com" -> when {
            uri.path == "/watch" -> uri.getQueryParameter("v")
            uri.pathSegments.firstOrNull() in listOf("shorts", "embed", "live") ->
                uri.pathSegments.getOrNull(1)
            else -> null
        }
        else -> null
    }
    return candidate?.takeIf { youtubeIdRegex.matches(it) }
}

fun extractMediaItems(text: String): List<ParsedMediaItem> {
    return urlRegex.findAll(text)
        .mapNotNull { sanitizeWebUrl(it.value) }
        .distinct()
        .take(5)
        .map { classifyMediaUrl(it) }
        .toList()
}

private fun classifyMediaUrl(url: String): ParsedMediaItem {
    val uri = runCatching { Uri.parse(url) }.getOrNull()
    val host = uri?.host?.lowercase()?.removePrefix("www.") ?: "link"
    val path = uri?.path?.lowercase().orEmpty()

    val isGif = path.endsWith(".gif") ||
        (host.contains("giphy.com") && path.contains(".gif")) ||
        (host.contains("tenor.com") && path.endsWith(".gif"))
    val isImage = isGif ||
        path.endsWith(".png") ||
        path.endsWith(".jpg") ||
        path.endsWith(".jpeg") ||
        path.endsWith(".webp")
    if (isImage) {
        return ParsedMediaItem.GifOrImage(url = url, isGif = isGif)
    }

    val ytId = extractYouTubeId(url)
    if (ytId != null) {
        return ParsedMediaItem.Video(
            url = url,
            thumbnailUrl = "https://img.youtube.com/vi/$ytId/hqdefault.jpg",
            hostLabel = "YouTube Video",
        )
    }

    val isVideo = path.endsWith(".mp4") ||
        path.endsWith(".webm") ||
        path.endsWith(".mov") ||
        host in setOf("vimeo.com", "tiktok.com", "m.tiktok.com", "rumble.com", "bitchute.com")
    if (isVideo) {
        return ParsedMediaItem.Video(
            url = url,
            thumbnailUrl = null,
            hostLabel = "Video · $host",
        )
    }

    return ParsedMediaItem.WebLink(url = url, hostLabel = host)
}

fun openExternalMediaUrl(context: Context, url: String, onError: (String) -> Unit) {
    val safe = sanitizeWebUrl(url)
    if (safe == null) {
        onError("That link isn't a valid web address.")
        return
    }
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(safe)))
    } catch (_: ActivityNotFoundException) {
        onError("No app found to open that link.")
    }
}

@Composable
fun rememberGifImageLoader(): ImageLoader {
    val context = LocalContext.current
    return remember(context) {
        ImageLoader.Builder(context)
            .components {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    add(ImageDecoderDecoder.Factory())
                } else {
                    add(GifDecoder.Factory())
                }
            }
            .build()
    }
}

@Composable
fun RichMediaPreviewList(
    text: String,
    onError: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val items = remember(text) { extractMediaItems(text) }
    if (items.isEmpty()) return

    val imageLoader = rememberGifImageLoader()

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items.forEach { item ->
            when (item) {
                is ParsedMediaItem.GifOrImage -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .clickable { openExternalMediaUrl(context, item.url, onError) },
                    ) {
                        AsyncImage(
                            model = ImageRequest.Builder(context)
                                .data(item.url)
                                .crossfade(true)
                                .build(),
                            imageLoader = imageLoader,
                            contentDescription = if (item.isGif) "Shared GIF" else "Shared image",
                            contentScale = ContentScale.FillWidth,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 120.dp, max = 260.dp),
                        )
                        if (item.isGif) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = Color(0xB3000000),
                                modifier = Modifier
                                    .align(Alignment.TopStart)
                                    .padding(8.dp),
                            ) {
                                Text(
                                    text = "GIF",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                )
                            }
                        }
                    }
                }

                is ParsedMediaItem.Video -> {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { openExternalMediaUrl(context, item.url, onError) },
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(if (item.thumbnailUrl != null) 168.dp else 72.dp)
                                    .background(Color(0xFF141E30)),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (item.thumbnailUrl != null) {
                                    AsyncImage(
                                        model = item.thumbnailUrl,
                                        contentDescription = "Video thumbnail",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxWidth().height(168.dp),
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xCC000000)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.PlayArrow,
                                        contentDescription = "Play video",
                                        tint = Color.White,
                                        modifier = Modifier.size(30.dp),
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Videocam,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(18.dp),
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = item.hostLabel,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Text(
                                        text = item.url,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                Icon(
                                    imageVector = Icons.Outlined.OpenInNew,
                                    contentDescription = "Open video",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                    }
                }

                is ParsedMediaItem.WebLink -> {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { openExternalMediaUrl(context, item.url, onError) },
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Link,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp),
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.hostLabel,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = item.url,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Icon(
                                imageVector = Icons.Outlined.OpenInNew,
                                contentDescription = "Open link",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AttachMediaDialog(
    onDismiss: () -> Unit,
    onInsert: (String) -> Unit,
) {
    var kind by remember { mutableStateOf(MediaAttachmentKind.LINK) }
    var rawUrl by remember { mutableStateOf("") }
    var errorText by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Link, Video, or GIF") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    MediaAttachmentKind.entries.forEach { option ->
                        FilterChip(
                            selected = kind == option,
                            onClick = {
                                kind = option
                                errorText = null
                            },
                            label = { Text(option.label, maxLines = 1) },
                            modifier = Modifier.heightIn(min = 48.dp),
                        )
                    }
                }

                Text(
                    text = when (kind) {
                        MediaAttachmentKind.LINK -> "Paste any website link starting with https://."
                        MediaAttachmentKind.VIDEO -> "Paste a YouTube, Vimeo, TikTok, or direct .mp4 video link."
                        MediaAttachmentKind.GIF -> "Paste a direct .gif, .jpg, .png, or .webp link (for example from Giphy or Tenor) and it will display right inside."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                OutlinedTextField(
                    value = rawUrl,
                    onValueChange = {
                        rawUrl = it
                        errorText = null
                    },
                    label = { Text("${kind.label} URL") },
                    placeholder = { Text(kind.hint) },
                    leadingIcon = {
                        Icon(
                            imageVector = when (kind) {
                                MediaAttachmentKind.LINK -> Icons.Outlined.Link
                                MediaAttachmentKind.VIDEO -> Icons.Rounded.Videocam
                                MediaAttachmentKind.GIF -> Icons.Outlined.GifBox
                            },
                            contentDescription = null,
                        )
                    },
                    singleLine = true,
                    isError = errorText != null,
                    supportingText = errorText?.let { err -> { Text(err) } },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("attach_media_url_input"),
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
        confirmButton = {
            Button(
                onClick = {
                    val sanitized = sanitizeWebUrl(rawUrl)
                    if (sanitized == null) {
                        errorText = "Please paste a valid https:// or http:// link."
                    } else {
                        onInsert(sanitized)
                    }
                },
                modifier = Modifier.testTag("attach_media_confirm_button"),
            ) {
                Text("Add")
            }
        },
    )
}
