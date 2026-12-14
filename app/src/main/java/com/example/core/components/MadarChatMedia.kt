package com.example.core.components

import android.media.MediaPlayer
import android.net.Uri
import android.widget.MediaController
import android.widget.VideoView
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import coil.compose.AsyncImage
import com.example.domain.model.ChatMessage
import kotlinx.coroutines.delay

@Composable
internal fun MadarChatAttachmentPreview(
    message: ChatMessage,
    isOwn: Boolean,
    ownContentColor: Color,
    onOpenAttachment: (String) -> Unit,
    onResolveAttachmentUrl: suspend (String) -> String?,
) {
    val path = message.attachmentPath
    val mime = message.attachmentMimeType.orEmpty().lowercase()
    val isImage = mime.startsWith("image/")
    val isVideo = mime.startsWith("video/")
    val isAudio = mime.startsWith("audio/")
    val isPlayableMedia = isImage || isVideo || isAudio

    if (path.isNullOrBlank()) {
        AttachmentFallback(message.attachmentName.orEmpty(), "المرفق قيد الإرسال", isOwn, ownContentColor, null)
        return
    }
    if (!isPlayableMedia) {
        AttachmentFallback(message.attachmentName.orEmpty(), "اضغط لفتح الملف", isOwn, ownContentColor) {
            onOpenAttachment(path)
        }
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
            modifier = Modifier.fillMaxWidth().height(92.dp),
            contentAlignment = Alignment.Center,
        ) {
            CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
        }
        failed -> AttachmentFallback(
            message.attachmentName.orEmpty(),
            "تعذر تحميل الوسائط. اضغط لفتحها",
            isOwn,
            ownContentColor,
        ) { onOpenAttachment(path) }
        isImage -> AsyncImage(
            model = signedUrl,
            contentDescription = "صورة مرفقة",
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 260.dp)
                .clip(RoundedCornerShape(14.dp))
                .clickable { onOpenAttachment(path) },
        )
        isVideo -> InlineVideoPlayer(url = signedUrl!!)
        isAudio -> InlineAudioPlayer(url = signedUrl!!, isOwn = isOwn, ownContentColor = ownContentColor)
    }
}

@Composable
private fun AttachmentFallback(
    name: String,
    hint: String,
    isOwn: Boolean,
    ownContentColor: Color,
    onClick: (() -> Unit)?,
) {
    val bg = if (isOwn) Color.White.copy(alpha = 0.12f) else MaterialTheme.colorScheme.surfaceVariant
    val fg = if (isOwn) ownContentColor else MaterialTheme.colorScheme.onSurface
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(bg)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(Icons.Rounded.AttachFile, contentDescription = null, tint = fg)
        Column(modifier = Modifier.weight(1f)) {
            Text(name, color = fg, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(hint, color = fg.copy(alpha = 0.72f), style = MaterialTheme.typography.labelSmall)
        }
    }
}

@Composable
private fun InlineVideoPlayer(url: String) {
    AndroidView(
        modifier = Modifier
            .fillMaxWidth()
            .height(210.dp)
            .clip(RoundedCornerShape(14.dp)),
        factory = { context ->
            VideoView(context).apply {
                val playerView = this
                setMediaController(MediaController(context).apply { setAnchorView(playerView) })
                tag = url
                setVideoURI(Uri.parse(url))
            }
        },
        update = { view ->
            if (view.tag != url) {
                view.tag = url
                view.setVideoURI(Uri.parse(url))
            }
        },
    )
}

@Composable
private fun InlineAudioPlayer(url: String, isOwn: Boolean, ownContentColor: Color) {
    val context = LocalContext.current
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
    Surface(
        color = if (isOwn) Color.White.copy(alpha = 0.12f) else MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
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
            ) {
                Icon(
                    imageVector = if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = if (playing) "إيقاف مؤقت" else "تشغيل الرسالة الصوتية",
                    tint = foreground,
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text("رسالة صوتية", color = foreground, style = MaterialTheme.typography.labelMedium)
                Text(
                    when {
                        failed -> "تعذر تشغيل التسجيل"
                        !ready -> "جارٍ تجهيز الصوت..."
                        else -> "${formatAudioTime(positionMs)} / ${formatAudioTime(durationMs)}"
                    },
                    color = foreground.copy(alpha = 0.72f),
                    style = MaterialTheme.typography.labelSmall,
                )
            }
            if (!ready && !failed) CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
        }
    }
}

private fun formatAudioTime(milliseconds: Int): String {
    val totalSeconds = (milliseconds / 1000).coerceAtLeast(0)
    return "${totalSeconds / 60}:${(totalSeconds % 60).toString().padStart(2, '0')}"
}
