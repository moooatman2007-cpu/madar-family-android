package com.example.core.components

import android.media.MediaPlayer
import android.net.Uri
import android.widget.MediaController
import android.widget.VideoView
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import coil.compose.AsyncImage
import com.example.domain.model.ChatMessage
import kotlinx.coroutines.delay

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun MadarChatAttachmentPreview(
    message: ChatMessage,
    isOwn: Boolean,
    ownContentColor: Color,
    onOpenAttachment: (String) -> Unit,
    onResolveAttachmentUrl: suspend (String) -> String?,
    onLongPress: () -> Unit = {},
) {
    val path = message.attachmentPath
    val mime = message.attachmentMimeType.orEmpty().lowercase()
    val isImage = mime.startsWith("image/")
    val isVideo = mime.startsWith("video/")
    val isAudio = mime.startsWith("audio/")
    val isPlayableMedia = isImage || isVideo || isAudio

    if (path.isNullOrBlank()) {
        AttachmentFallback(
            attachmentTag = "chat_attachment_${message.id}",
            name = message.attachmentName.orEmpty(),
            hint = "قيد الإرسال",
            isOwn = isOwn,
            ownContentColor = ownContentColor,
            onClick = null,
            onLongPress = onLongPress,
        )
        return
    }
    if (!isPlayableMedia) {
        AttachmentFallback(
            attachmentTag = "chat_attachment_${message.id}",
            name = message.attachmentName.orEmpty(),
            hint = "اضغط لفتح الملف",
            isOwn = isOwn,
            ownContentColor = ownContentColor,
            onClick = { onOpenAttachment(path) },
            onLongPress = onLongPress,
        )
        return
    }

    var signedUrl by remember(path) { mutableStateOf<String?>(null) }
    var failed by remember(path) { mutableStateOf(false) }
    LaunchedEffect(path) {
        signedUrl = onResolveAttachmentUrl(path)
        failed = signedUrl.isNullOrBlank()
    }

    when {
        signedUrl.isNullOrBlank() && !failed -> Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(92.dp)
                .combinedClickable(onClick = {}, onLongClick = onLongPress)
                .testTag("chat_attachment_${message.id}"),
            contentAlignment = Alignment.Center,
        ) {
            CircularProgressIndicator(
                modifier = Modifier.size(22.dp),
                strokeWidth = 2.dp,
                color = if (isOwn) ownContentColor else MaterialTheme.colorScheme.primary,
            )
        }
        failed -> AttachmentFallback(
            attachmentTag = "chat_attachment_${message.id}",
            name = message.attachmentName.orEmpty(),
            hint = "تعذر التحميل. اضغط لفتح الملف",
            isOwn = isOwn,
            ownContentColor = ownContentColor,
            onClick = { onOpenAttachment(path) },
            onLongPress = onLongPress,
        )
        isImage -> AsyncImage(
            model = signedUrl,
            contentDescription = "صورة مرفقة",
            contentScale = ContentScale.FillWidth,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 260.dp)
                .clip(RoundedCornerShape(12.dp))
                .combinedClickable(
                    onClick = { onOpenAttachment(path) },
                    onLongClick = onLongPress,
                )
                .testTag("chat_attachment_${message.id}"),
        )
        isVideo -> InlineVideoPlayer(
            attachmentTag = "chat_attachment_${message.id}",
            url = signedUrl!!,
            onLongPress = onLongPress,
        )
        isAudio -> InlineAudioPlayer(
            attachmentTag = "chat_attachment_${message.id}",
            url = signedUrl!!,
            isOwn = isOwn,
            ownContentColor = ownContentColor,
            onLongPress = onLongPress,
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AttachmentFallback(
    attachmentTag: String,
    name: String,
    hint: String,
    isOwn: Boolean,
    ownContentColor: Color,
    onClick: (() -> Unit)?,
    onLongPress: () -> Unit,
) {
    val bg = if (isOwn) ownContentColor.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceVariant
    val fg = if (isOwn) ownContentColor else MaterialTheme.colorScheme.onSurface
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(bg)
            .combinedClickable(
                onClick = { onClick?.invoke() },
                onLongClick = onLongPress,
            )
            .padding(horizontal = 10.dp, vertical = 8.dp)
            .testTag(attachmentTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(Icons.Rounded.AttachFile, contentDescription = null, tint = fg, modifier = Modifier.size(20.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(name, color = fg, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(hint, color = fg.copy(alpha = 0.72f), style = MaterialTheme.typography.labelSmall)
        }
    }
}

@Composable
private fun InlineVideoPlayer(
    attachmentTag: String,
    url: String,
    onLongPress: () -> Unit,
) {
    val currentLongPress by rememberUpdatedState(onLongPress)
    AndroidView(
        modifier = Modifier
            .fillMaxWidth()
            .height(210.dp)
            .clip(RoundedCornerShape(12.dp))
            .testTag(attachmentTag),
        factory = { context ->
            VideoView(context).apply {
                val playerView = this
                isLongClickable = true
                setOnLongClickListener {
                    currentLongPress()
                    true
                }
                setMediaController(MediaController(context).apply { setAnchorView(playerView) })
                tag = url
                setVideoURI(Uri.parse(url))
            }
        },
        update = { view ->
            view.setOnLongClickListener {
                currentLongPress()
                true
            }
            if (view.tag != url) {
                view.tag = url
                view.setVideoURI(Uri.parse(url))
            }
        },
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun InlineAudioPlayer(
    attachmentTag: String,
    url: String,
    isOwn: Boolean,
    ownContentColor: Color,
    onLongPress: () -> Unit,
) {
    var player by remember(url) { mutableStateOf<MediaPlayer?>(null) }
    var ready by remember(url) { mutableStateOf(false) }
    var failed by remember(url) { mutableStateOf(false) }
    var playing by remember(url) { mutableStateOf(false) }
    var durationMs by remember(url) { mutableStateOf(0) }
    var positionMs by remember(url) { mutableStateOf(0) }

    DisposableEffect(url) {
        val instance = MediaPlayer()
        player = instance
        instance.setOnPreparedListener {
            durationMs = it.duration.coerceAtLeast(0)
            ready = true
        }
        instance.setOnCompletionListener {
            playing = false
            positionMs = 0
        }
        instance.setOnErrorListener { _, _, _ ->
            failed = true
            playing = false
            true
        }
        try {
            instance.setDataSource(url)
            instance.prepareAsync()
        } catch (_: Throwable) {
            failed = true
        }
        onDispose {
            runCatching { instance.stop() }
            runCatching { instance.release() }
            if (player === instance) player = null
        }
    }

    LaunchedEffect(playing, url) {
        while (playing) {
            positionMs = runCatching { player?.currentPosition ?: 0 }.getOrDefault(0)
            delay(250)
        }
    }

    val foreground = if (isOwn) ownContentColor else MaterialTheme.colorScheme.onSurface
    val trackColor = foreground.copy(alpha = 0.22f)
    val fillColor = foreground.copy(alpha = 0.85f)
    val progressFraction = if (durationMs > 0) (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f

    Surface(
        color = if (isOwn) ownContentColor.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
            .widthIn(min = 190.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .combinedClickable(
                onClick = {},
                onLongClick = onLongPress,
            )
            .testTag(attachmentTag),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            IconButton(
                onClick = {
                    val active = player ?: return@IconButton
                    if (playing) {
                        active.pause()
                        playing = false
                    } else if (ready) {
                        active.start()
                        playing = true
                    }
                },
                enabled = ready && !failed,
                modifier = Modifier.size(40.dp),
            ) {
                Icon(
                    imageVector = if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = if (playing) "إيقاف مؤقت" else "تشغيل التسجيل",
                    tint = foreground,
                )
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .clip(RoundedCornerShape(50))
                        .background(trackColor),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(progressFraction)
                            .height(3.dp)
                            .clip(RoundedCornerShape(50))
                            .background(fillColor),
                    )
                }
                when {
                    failed -> Text(
                        text = "تعذر تشغيل التسجيل",
                        color = foreground.copy(alpha = 0.78f),
                        style = MaterialTheme.typography.labelSmall,
                    )
                    !ready -> Text(
                        text = "جارٍ تجهيز الصوت...",
                        color = foreground.copy(alpha = 0.78f),
                        style = MaterialTheme.typography.labelSmall,
                    )
                    else -> CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        Text(
                            text = "${formatAudioTime(positionMs)} / ${formatAudioTime(durationMs)}",
                            color = foreground.copy(alpha = 0.84f),
                            style = MaterialTheme.typography.labelSmall,
                        )
                    }
                }
            }
            if (!ready && !failed) {
                CircularProgressIndicator(
                    modifier = Modifier.size(16.dp),
                    strokeWidth = 2.dp,
                    color = foreground,
                )
            }
        }
    }
}

private fun formatAudioTime(milliseconds: Int): String {
    val totalSeconds = (milliseconds / 1000).coerceAtLeast(0)
    return "${totalSeconds / 60}:${(totalSeconds % 60).toString().padStart(2, '0')}"
}
