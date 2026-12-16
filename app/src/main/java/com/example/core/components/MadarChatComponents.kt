package com.example.core.components

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Done
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.designsystem.MadarRadius
import com.example.core.designsystem.MadarSizes
import com.example.core.designsystem.MadarThemeTokens
import com.example.domain.model.ChatMessage
import com.example.domain.model.MessageAttachment
import java.io.ByteArrayOutputStream
import kotlin.math.max
import kotlin.math.roundToInt

val PHASE_A_CHAT_REACTIONS = listOf("👍", "❤️", "😂", "😮", "😢", "👏")

@Composable
fun MadarChatTopBar(
    title: String,
    subtitle: String,
    accentIndex: Int,
    isBackendEnabled: Boolean,
    isThreadOpen: Boolean,
    onBack: () -> Unit,
    actions: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit = {},
) {
    val ext = MadarThemeTokens.colors
    val spacing = MadarThemeTokens.spacing
    Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 0.dp,
    ) {
        Column(modifier = Modifier.statusBarsPadding()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = spacing.space12, vertical = spacing.space8),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(spacing.space8),
            ) {
                Surface(
                    onClick = onBack,
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.background,
                    border = BorderStroke(spacing.hairlineThickness, ext.hairline),
                    modifier = Modifier
                        .size(MadarSizes.minTouchTarget)
                        .testTag("chat_back_button"),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "رجوع",
                            tint = ext.navyHeading,
                            modifier = Modifier.size(MadarSizes.iconLg),
                        )
                    }
                }
                Avatar(
                    name = title,
                    accentIndex = accentIndex,
                    size = MadarSizes.avatarMd,
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    borderColor = Color.Transparent,
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        color = ext.navyHeading,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                MadarBadge(
                    text = when {
                        !isBackendEnabled -> "قيد التفعيل"
                        !isThreadOpen -> "مغلقة"
                        else -> "مفتوحة"
                    },
                    tone = when {
                        !isBackendEnabled || !isThreadOpen -> MadarBadgeTone.WARNING
                        else -> MadarBadgeTone.POSITIVE
                    },
                    showDot = false,
                )
                actions()
            }
            androidx.compose.material3.HorizontalDivider(thickness = spacing.hairlineThickness, color = ext.hairline)
        }
    }
}

@Composable
fun MadarChatDateHeader(
    label: String,
    modifier: Modifier = Modifier,
) {
    if (label.isBlank()) return
    val ext = MadarThemeTokens.colors
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp)
            .testTag("chat_date_header"),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            color = ext.linenSurface,
            shape = RoundedCornerShape(50),
            border = BorderStroke(1.dp, ext.hairline),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MadarChatMessageBubble(
    message: ChatMessage,
    ownBubbleColor: Color,
    ownContentColor: Color,
    isFirstInGroup: Boolean = true,
    onOpenAttachment: (String) -> Unit,
    onResolveAttachmentUrl: suspend (String) -> String? = { null },
    onLongPressMessage: ((ChatMessage, Rect?) -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val isOwn = message.senderIsParent
    val ext = MadarThemeTokens.colors
    val haptic = LocalHapticFeedback.current
    val hasReactions = message.reactions.isNotEmpty()
    val visibleText = message.displayText
    val canReact = !message.id.startsWith("local-") && onLongPressMessage != null

    // Dual-party chat hides "أنت" and "المدرس". Only label a third family participant if present.
    val thirdPartyRoleLabel = if (!isOwn && message.senderRole != "TEACHER") {
        when (message.senderRole) {
            "PARENT" -> "ولي الأمر"
            "STUDENT" -> "الطالب"
            else -> null
        }
    } else {
        null
    }

    val tailRadius = 3.dp
    val cornerRadius = 16.dp
    val bubbleShape = RoundedCornerShape(
        topStart = if (isOwn && isFirstInGroup) tailRadius else cornerRadius,
        topEnd = if (!isOwn && isFirstInGroup) tailRadius else cornerRadius,
        bottomStart = cornerRadius,
        bottomEnd = cornerRadius,
    )

    var bubbleBounds by remember(message.id) { mutableStateOf<Rect?>(null) }
    val triggerLongPress: () -> Unit = {
        if (canReact) {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            onLongPressMessage?.invoke(message, bubbleBounds)
        }
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = if (isFirstInGroup) 8.dp else 2.dp)
            .testTag("chat_message_row_${message.id}"),
    ) {
        val maxBubbleWidth = maxWidth * 0.80f
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = if (isOwn) Alignment.Start else Alignment.End,
        ) {
            Box(
                modifier = Modifier
                    .widthIn(max = maxBubbleWidth)
                    .padding(bottom = if (hasReactions) 12.dp else 0.dp),
            ) {
                val interactionSource = remember { MutableInteractionSource() }
                Column(
                    modifier = Modifier
                        .testTag("chat_message_${message.id}")
                        .onGloballyPositioned { coords -> bubbleBounds = coords.boundsInRoot() }
                        .clip(bubbleShape)
                        .then(
                            if (isOwn) {
                                Modifier.background(
                                    Brush.linearGradient(
                                        colors = listOf(ownBubbleColor, ownBubbleColor.copy(alpha = 0.92f)),
                                    ),
                                )
                            } else {
                                Modifier
                                    .background(MaterialTheme.colorScheme.surface)
                                    .border(1.dp, ext.hairline, bubbleShape)
                            },
                        )
                        .combinedClickable(
                            interactionSource = interactionSource,
                            indication = null,
                            onClick = {},
                            onLongClick = { triggerLongPress() },
                        )
                        .padding(
                            start = 10.dp,
                            end = 10.dp,
                            top = 6.dp,
                            bottom = if (hasReactions) 10.dp else 6.dp,
                        ),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    if (thirdPartyRoleLabel != null) {
                        Text(
                            text = thirdPartyRoleLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary,
                        )
                    }

                    if (message.hasAttachment) {
                        MadarChatAttachmentPreview(
                            message = message,
                            isOwn = isOwn,
                            ownContentColor = ownContentColor,
                            onOpenAttachment = onOpenAttachment,
                            onResolveAttachmentUrl = onResolveAttachmentUrl,
                            onLongPress = triggerLongPress,
                        )
                        if (visibleText.isNotBlank()) {
                            BubbleTextWithInlineFooter(
                                text = visibleText,
                                textColor = if (isOwn) ownContentColor else MaterialTheme.colorScheme.onSurface,
                                footer = {
                                    BubbleTimestampAndStatus(
                                        message = message,
                                        isOwn = isOwn,
                                        ownContentColor = ownContentColor,
                                    )
                                },
                            )
                        } else {
                            Box(
                                modifier = Modifier.align(Alignment.End),
                            ) {
                                BubbleTimestampAndStatus(
                                    message = message,
                                    isOwn = isOwn,
                                    ownContentColor = ownContentColor,
                                )
                            }
                        }
                    } else {
                        BubbleTextWithInlineFooter(
                            text = visibleText,
                            textColor = if (isOwn) ownContentColor else MaterialTheme.colorScheme.onSurface,
                            footer = {
                                BubbleTimestampAndStatus(
                                    message = message,
                                    isOwn = isOwn,
                                    ownContentColor = ownContentColor,
                                )
                            },
                        )
                    }
                }

                if (hasReactions) {
                    val hasMine = message.reactions.any { it.reactedByMe }
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = if (hasMine) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                        border = BorderStroke(
                            1.dp,
                            if (hasMine) MaterialTheme.colorScheme.primary.copy(alpha = 0.45f) else ext.hairlineStrong,
                        ),
                        shadowElevation = 2.dp,
                        modifier = Modifier
                            .align(if (isOwn) Alignment.BottomEnd else Alignment.BottomStart)
                            .padding(horizontal = 8.dp)
                            .offset(y = 10.dp)
                            .testTag("chat_reaction_badge_${message.id}"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            message.reactions.forEach { reaction ->
                                Text(
                                    text = if (reaction.count > 1) "${reaction.emoji} ${reaction.count}" else reaction.emoji,
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                                    color = if (reaction.reactedByMe) MaterialTheme.colorScheme.onPrimaryContainer
                                    else MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BubbleTextWithInlineFooter(
    text: String,
    textColor: Color,
    footer: @Composable () -> Unit,
) {
    var lastLineWidthPx by remember(text) { mutableFloatStateOf(Float.MAX_VALUE) }
    var lineCount by remember(text) { mutableIntStateOf(1) }
    val density = LocalDensity.current
    val inlineGapPx = with(density) { 8.dp.roundToPx() }
    val stackedGapPx = with(density) { 2.dp.roundToPx() }

    Layout(
        content = {
            Text(
                text = text,
                style = MaterialTheme.typography.bodyMedium,
                color = textColor,
                onTextLayout = { result ->
                    if (result.lineCount > 0) {
                        lineCount = result.lineCount
                        val lastIdx = result.lineCount - 1
                        lastLineWidthPx = (result.getLineRight(lastIdx) - result.getLineLeft(lastIdx))
                            .coerceAtLeast(0f)
                    }
                },
            )
            footer()
        },
    ) { measurables, constraints ->
        val footerPlaceable = measurables[1].measure(constraints.copy(minWidth = 0))
        val textPlaceable = measurables[0].measure(constraints.copy(minWidth = 0))

        val isSingleLineInline = lineCount <= 1 &&
            textPlaceable.width + inlineGapPx + footerPlaceable.width <= constraints.maxWidth
        val isMultiLineLastInline = lineCount > 1 &&
            lastLineWidthPx.roundToInt() + inlineGapPx + footerPlaceable.width <= constraints.maxWidth

        when {
            isSingleLineInline -> {
                val totalWidth = (textPlaceable.width + inlineGapPx + footerPlaceable.width)
                    .coerceAtMost(constraints.maxWidth)
                val totalHeight = max(textPlaceable.height, footerPlaceable.height)
                layout(totalWidth, totalHeight) {
                    textPlaceable.placeRelative(0, 0)
                    footerPlaceable.placeRelative(
                        totalWidth - footerPlaceable.width,
                        totalHeight - footerPlaceable.height,
                    )
                }
            }
            isMultiLineLastInline -> {
                val totalWidth = max(
                    textPlaceable.width,
                    lastLineWidthPx.roundToInt() + inlineGapPx + footerPlaceable.width,
                ).coerceAtMost(constraints.maxWidth)
                val totalHeight = textPlaceable.height
                layout(totalWidth, totalHeight) {
                    textPlaceable.placeRelative(0, 0)
                    footerPlaceable.placeRelative(
                        totalWidth - footerPlaceable.width,
                        totalHeight - footerPlaceable.height,
                    )
                }
            }
            else -> {
                val totalWidth = max(textPlaceable.width, footerPlaceable.width)
                    .coerceAtMost(constraints.maxWidth)
                val totalHeight = textPlaceable.height + stackedGapPx + footerPlaceable.height
                layout(totalWidth, totalHeight) {
                    textPlaceable.placeRelative(0, 0)
                    footerPlaceable.placeRelative(
                        totalWidth - footerPlaceable.width,
                        textPlaceable.height + stackedGapPx,
                    )
                }
            }
        }
    }
}

@Composable
private fun BubbleTimestampAndStatus(
    message: ChatMessage,
    isOwn: Boolean,
    ownContentColor: Color,
) {
    val ext = MadarThemeTokens.colors
    val timeColor = if (isOwn) {
        ownContentColor.copy(alpha = 0.78f)
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Text(
            text = message.timestampLabel,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
            color = timeColor,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
        )
        if (isOwn) {
            val isPending = message.id.startsWith("local-") ||
                message.deliveryStatusLabel == "جارٍ الإرسال"
            val isRead = message.deliveryStatusLabel == "مقروءة"
            val readTint = if (ext.isDark) Color(0xFF1D4ED8) else Color(0xFF7DD3FC)
            when {
                isPending -> Icon(
                    imageVector = Icons.Rounded.Schedule,
                    contentDescription = "جارٍ الإرسال",
                    tint = timeColor,
                    modifier = Modifier.size(12.dp),
                )
                isRead -> Icon(
                    imageVector = Icons.Rounded.DoneAll,
                    contentDescription = "مقروءة",
                    tint = readTint,
                    modifier = Modifier.size(14.dp),
                )
                else -> Icon(
                    imageVector = Icons.Rounded.Done,
                    contentDescription = "مرسلة",
                    tint = timeColor,
                    modifier = Modifier.size(14.dp),
                )
            }
        }
    }
}

@Composable
fun MadarChatReactionOverlay(
    targetMessage: ChatMessage?,
    targetBoundsInRoot: Rect?,
    onSelectReaction: (messageId: String, emoji: String) -> Unit,
    onDismiss: () -> Unit,
) {
    val visible = targetMessage != null
    if (visible) {
        BackHandler(onBack = onDismiss)
    }
    val ext = MadarThemeTokens.colors
    val density = LocalDensity.current

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(animationSpec = tween(140)),
        exit = fadeOut(animationSpec = tween(120)),
    ) {
        val message = targetMessage ?: return@AnimatedVisibility
        var overlayRootTopPx by remember { mutableFloatStateOf(0f) }

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .onGloballyPositioned { overlayRootTopPx = it.positionInRoot().y }
                .background(Color.Black.copy(alpha = 0.42f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss,
                )
                .testTag("chat_reaction_overlay"),
        ) {
            val barHeightPx = with(density) { 54.dp.roundToPx() }
            val topMarginPx = with(density) { 68.dp.roundToPx() }
            val bottomMarginPx = with(density) { 96.dp.roundToPx() }
            val gapAboveBubblePx = with(density) { 10.dp.roundToPx() }
            val maxContainerHeightPx = with(density) { maxHeight.roundToPx() }

            val anchorTopPx = targetBoundsInRoot?.let { (it.top - overlayRootTopPx).roundToInt() }
            val barY = if (anchorTopPx != null) {
                val above = anchorTopPx - barHeightPx - gapAboveBubblePx
                val below = (targetBoundsInRoot.bottom - overlayRootTopPx).roundToInt() + gapAboveBubblePx
                val chosen = if (above >= topMarginPx) above else below
                chosen.coerceIn(topMarginPx, (maxContainerHeightPx - bottomMarginPx - barHeightPx).coerceAtLeast(topMarginPx))
            } else {
                (maxContainerHeightPx / 3).coerceAtLeast(topMarginPx)
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .offset { IntOffset(0, barY) },
                contentAlignment = if (message.senderIsParent) Alignment.CenterStart else Alignment.CenterEnd,
            ) {
                AnimatedVisibility(
                    visible = visible,
                    enter = scaleIn(initialScale = 0.85f, animationSpec = tween(160)) + fadeIn(tween(140)),
                    exit = scaleOut(targetScale = 0.85f, animationSpec = tween(110)) + fadeOut(tween(110)),
                ) {
                    val spacing = MadarThemeTokens.spacing
                    Surface(
                        shape = RoundedCornerShape(MadarRadius.reactionBar),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(spacing.hairlineThickness, ext.hairlineStrong),
                        shadowElevation = 10.dp,
                        modifier = Modifier
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = {},
                            )
                            .testTag("chat_reaction_bar"),
                    ) {
                        Row(
                            modifier = Modifier
                                .horizontalScroll(rememberScrollState())
                                .padding(horizontal = spacing.space8, vertical = spacing.space4),
                            horizontalArrangement = Arrangement.spacedBy(spacing.space4),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            PHASE_A_CHAT_REACTIONS.forEach { emoji ->
                                val selected = message.reactions.any { it.emoji == emoji && it.reactedByMe }
                                Box(
                                    modifier = Modifier
                                        .size(MadarSizes.reactionEmojiSize)
                                        .clip(CircleShape)
                                        .background(
                                            if (selected) MaterialTheme.colorScheme.primaryContainer
                                            else Color.Transparent,
                                        )
                                        .clickable {
                                            onSelectReaction(message.id, emoji)
                                            onDismiss()
                                        }
                                        .testTag("chat_reaction_option_$emoji"),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = emoji,
                                        fontSize = 22.sp,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun MadarChatComposer(
    draft: String,
    onDraftChange: (String) -> Unit,
    attachmentName: String?,
    attachmentSizeLabel: String?,
    onPickAttachment: () -> Unit,
    onClearAttachment: () -> Unit,
    onSend: () -> Unit,
    isThreadWritable: Boolean,
    isSending: Boolean,
    placeholder: String,
    inputTag: String,
    attachmentTag: String,
    sendTag: String,
    onRecordVoice: (() -> Unit)? = null,
    isRecording: Boolean = false,
    voiceTag: String = "chat_voice_btn",
    modifier: Modifier = Modifier,
) {
    val ext = MadarThemeTokens.colors
    val spacing = MadarThemeTokens.spacing
    val canEdit = isThreadWritable && !isSending
    val canSend = canEdit && !isRecording && (draft.isNotBlank() || !attachmentName.isNullOrBlank())
    Surface(
        modifier = modifier.testTag("madar_chat_composer"),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 0.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding(),
        ) {
            androidx.compose.material3.HorizontalDivider(thickness = spacing.hairlineThickness, color = ext.hairline)
            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val isCompact = maxWidth < MadarSizes.compactWidthBreakpoint
                val composerGap = if (isCompact) spacing.space4 else spacing.space8
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(
                            horizontal = if (isCompact) spacing.space8 else spacing.space12,
                            vertical = spacing.space8,
                        ),
                    verticalArrangement = Arrangement.spacedBy(spacing.space8),
                ) {
                if (!attachmentName.isNullOrBlank()) {
                    Surface(
                        color = ext.linenSurface,
                        shape = RoundedCornerShape(15.dp),
                        border = BorderStroke(1.dp, ext.hairline),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 10.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Madar3DIcon(
                                imageVector = Icons.Rounded.AttachFile,
                                size = 32.dp,
                                tone = MadarBadgeTone.INFO,
                                animated = false,
                            )
                            Spacer(Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = attachmentName,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = ext.navyHeading,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = attachmentSizeLabel.orEmpty(),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            IconButton(onClick = onClearAttachment, enabled = canEdit) {
                                Icon(Icons.Rounded.Close, contentDescription = "إزالة المرفق")
                            }
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(composerGap),
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        shape = CircleShape,
                        border = BorderStroke(1.dp, ext.hairline),
                    ) {
                        IconButton(
                            onClick = onPickAttachment,
                            enabled = canEdit,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag(attachmentTag),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AttachFile,
                                contentDescription = "إرفاق صورة أو ملف",
                                tint = ext.navyHeading,
                            )
                        }
                    }
                    if (onRecordVoice != null) {
                        Surface(
                            color = if (isRecording) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.surface,
                            shape = CircleShape,
                            border = BorderStroke(1.dp, if (isRecording) MaterialTheme.colorScheme.error else ext.hairline),
                        ) {
                            IconButton(
                                onClick = onRecordVoice,
                                enabled = isThreadWritable && (!isSending || isRecording),
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag(voiceTag),
                            ) {
                                Icon(
                                    imageVector = if (isRecording) Icons.Rounded.MicOff else Icons.Rounded.Mic,
                                    contentDescription = if (isRecording) "إنهاء التسجيل الصوتي" else "تسجيل رسالة صوتية",
                                    tint = if (isRecording) MaterialTheme.colorScheme.error else ext.navyHeading,
                                )
                            }
                        }
                    }
                    OutlinedTextField(
                        value = draft,
                        onValueChange = onDraftChange,
                        modifier = Modifier
                            .weight(1f)
                            .testTag(inputTag),
                        placeholder = {
                            Text(
                                text = placeholder,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                        shape = RoundedCornerShape(999.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = MaterialTheme.colorScheme.primary,
                            unfocusedBorderColor = ext.hairline,
                            focusedContainerColor = MaterialTheme.colorScheme.background,
                            unfocusedContainerColor = MaterialTheme.colorScheme.background,
                        ),
                        minLines = 1,
                        maxLines = 4,
                        enabled = canEdit,
                    )
                    Surface(
                        color = if (canSend) ext.goldFab else ext.goldFab.copy(alpha = 0.65f),
                        shape = CircleShape,
                    ) {
                        IconButton(
                            onClick = onSend,
                            enabled = canSend,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag(sendTag),
                        ) {
                            if (isSending) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    strokeWidth = 2.dp,
                                    color = ext.onGoldFab,
                                )
                            } else {
                                Icon(
                                    Icons.AutoMirrored.Rounded.Send,
                                    contentDescription = "إرسال الرسالة",
                                    tint = if (canSend) ext.onGoldFab else ext.onGoldFab.copy(alpha = 0.45f),
                                )
                            }
                        }
                    }
                }
                if (isRecording) {
                    Text(
                        text = "جارٍ تسجيل الرسالة الصوتية… اضغط زر الميكروفون لإنهاء التسجيل",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.align(Alignment.CenterHorizontally),
                    )
                }
                if (!isThreadWritable) {
                    Text(
                        text = "هذه المحادثة للقراءة فقط حاليًا.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.align(Alignment.CenterHorizontally),
                    )
                }
                }
            }
        }
    }
}

fun loadMessageAttachment(context: Context, uri: Uri): MessageAttachment? {
    val resolver = context.contentResolver
    val mimeType = resolver.getType(uri).orEmpty().lowercase()
    var fileName = "attachment"
    var advertisedSize = -1L
    resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { cursor ->
        if (cursor.moveToFirst()) {
            val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            val sizeIndex = cursor.getColumnIndex(OpenableColumns.SIZE)
            if (nameIndex >= 0) fileName = cursor.getString(nameIndex) ?: fileName
            if (sizeIndex >= 0 && !cursor.isNull(sizeIndex)) advertisedSize = cursor.getLong(sizeIndex)
        }
    }
    if (advertisedSize > MessageAttachment.MAX_BYTES) {
        return MessageAttachment(fileName, mimeType, MessageAttachment.MAX_BYTES + 1, byteArrayOf())
    }

    val input = resolver.openInputStream(uri) ?: return null
    val output = ByteArrayOutputStream()
    input.use { stream ->
        val buffer = ByteArray(8 * 1024)
        var total = 0
        while (true) {
            val count = stream.read(buffer)
            if (count < 0) break
            total += count
            if (total > MessageAttachment.MAX_BYTES) {
                return MessageAttachment(fileName, mimeType, MessageAttachment.MAX_BYTES + 1, byteArrayOf())
            }
            output.write(buffer, 0, count)
        }
    }
    val content = output.toByteArray()
    return MessageAttachment(fileName, mimeType, content.size, content)
}
