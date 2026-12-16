package com.example.core.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.focus.onFocusEvent
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.distinctUntilChanged

/**
 * Current bottom inset of the software keyboard (IME) in pixels.
 * Reads [WindowInsets.ime] through [derivedStateOf] to avoid unnecessary recompositions.
 */
@Composable
fun rememberImeBottomPx(): State<Int> {
    val ime = WindowInsets.ime
    val density = LocalDensity.current
    return remember(ime, density) {
        derivedStateOf { ime.getBottom(density) }
    }
}

/**
 * Whether the software keyboard (IME) currently occupies non-zero bottom inset space.
 */
@Composable
fun rememberIsImeVisible(): State<Boolean> {
    val ime = WindowInsets.ime
    val density = LocalDensity.current
    return remember(ime, density) {
        derivedStateOf { ime.getBottom(density) > 0 }
    }
}

/**
 * Ensures the decorated input (or wrapper containing an input, label, and error text)
 * scrolls into view above the software keyboard whenever it holds focus and the IME is visible.
 * Uses [onFocusEvent] (`hasFocus`) so it works on both direct text fields and wrapping containers.
 */
@OptIn(ExperimentalFoundationApi::class)
fun Modifier.madarBringIntoViewOnFocus(
    extraBottomPadding: Dp = 24.dp,
): Modifier = composed {
    val requester = remember { BringIntoViewRequester() }
    val density = LocalDensity.current
    val extraBottomPx = with(density) { extraBottomPadding.toPx() }
    val imeBottomPx by rememberImeBottomPx()
    var isFocused by remember { mutableStateOf(false) }
    var nodeSize by remember { mutableStateOf(IntSize.Zero) }

    LaunchedEffect(isFocused, imeBottomPx) {
        if (isFocused && imeBottomPx > 0) {
            // Wait one frame so the screen's imePadding layout pass shrinks the scroll viewport first.
            withFrameNanos { }
            val rect = if (nodeSize.width > 0 && nodeSize.height > 0) {
                Rect(
                    left = 0f,
                    top = 0f,
                    right = nodeSize.width.toFloat(),
                    bottom = nodeSize.height.toFloat() + extraBottomPx,
                )
            } else {
                null
            }
            requester.bringIntoView(rect)
        }
    }

    this
        .bringIntoViewRequester(requester)
        .onSizeChanged { nodeSize = it }
        .onFocusEvent { state -> isFocused = state.hasFocus }
}

private suspend fun LazyListState.scrollToVeryBottom(lastItemIndex: Int) {
    if (lastItemIndex < 0) return
    scrollToItem(index = lastItemIndex, scrollOffset = 0)
    val info = layoutInfo
    val lastVisible = info.visibleItemsInfo.lastOrNull { it.index == lastItemIndex }
    if (lastVisible != null) {
        val viewportEnd = info.viewportEndOffset - info.afterContentPadding
        val overflow = (lastVisible.offset + lastVisible.size) - viewportEnd
        if (overflow > 0) {
            scrollToItem(index = lastItemIndex, scrollOffset = overflow)
        }
    }
}

/**
 * Keeps a chat [LazyListState] anchored to its latest message:
 * - Jumps to [lastItemIndex] when a thread initially loads non-empty items.
 * - Smoothly scrolls when new items arrive while the user is pinned near the bottom (or replying).
 * - Re-anchors to the bottom whenever the list viewport shrinks (IME opening, system-bar insets
 *   arriving, or the composer growing for multiline text/attachments) while pinned to the bottom,
 *   without yanking the user away after they manually drag up to read older messages.
 */
@Composable
fun KeepChatScrolledToBottom(
    listState: LazyListState,
    threadId: String,
    lastItemIndex: Int,
) {
    val imeBottomPx by rememberImeBottomPx()
    val viewportHeight by remember(listState) {
        derivedStateOf { listState.layoutInfo.viewportSize.height }
    }
    val isNearBottom by remember(listState) {
        derivedStateOf {
            val info = listState.layoutInfo
            val total = info.totalItemsCount
            if (total == 0 || !listState.canScrollForward) {
                true
            } else {
                val lastVisible = info.visibleItemsInfo.lastOrNull()?.index ?: 0
                lastVisible >= (total - 2).coerceAtLeast(0)
            }
        }
    }

    var hasInitialScrolled by remember(threadId) { mutableStateOf(false) }
    var previousLastIndex by remember(threadId) { mutableIntStateOf(-1) }
    var previousViewportHeight by remember(threadId) { mutableIntStateOf(0) }
    var previousImeBottomPx by remember(threadId) { mutableIntStateOf(0) }
    var pinnedToBottom by remember(threadId) { mutableStateOf(true) }
    var pendingUserScrollSettlement by remember(threadId) { mutableStateOf(false) }

    // Only unpin when the user actively drags the list, never when viewport shrinks from insets/IME.
    LaunchedEffect(listState.interactionSource, threadId) {
        listState.interactionSource.interactions.collect { interaction ->
            if (interaction is DragInteraction.Start) {
                pendingUserScrollSettlement = true
            }
        }
    }
    LaunchedEffect(listState, threadId) {
        snapshotFlow { listState.isScrollInProgress }
            .distinctUntilChanged()
            .collect { scrolling ->
                if (!scrolling && pendingUserScrollSettlement && hasInitialScrolled) {
                    pendingUserScrollSettlement = false
                    pinnedToBottom = isNearBottom
                }
            }
    }

    LaunchedEffect(threadId, lastItemIndex, viewportHeight, imeBottomPx) {
        if (lastItemIndex < 0 || viewportHeight <= 0) {
            previousViewportHeight = viewportHeight
            previousImeBottomPx = imeBottomPx
            return@LaunchedEffect
        }
        val itemsGrew = hasInitialScrolled && lastItemIndex > previousLastIndex
        val viewportShrank = hasInitialScrolled && previousViewportHeight > 0 && viewportHeight < previousViewportHeight
        val imeGrew = hasInitialScrolled && imeBottomPx > previousImeBottomPx

        when {
            !hasInitialScrolled -> {
                withFrameNanos { }
                listState.scrollToVeryBottom(lastItemIndex)
                withFrameNanos { }
                hasInitialScrolled = true
                pinnedToBottom = true
            }
            itemsGrew && (pinnedToBottom || isNearBottom || imeBottomPx > 0) -> {
                listState.animateScrollToItem(index = lastItemIndex)
                listState.scrollToVeryBottom(lastItemIndex)
                pinnedToBottom = true
            }
            (viewportShrank || imeGrew) && pinnedToBottom -> {
                withFrameNanos { }
                listState.scrollToVeryBottom(lastItemIndex)
            }
        }
        previousLastIndex = lastItemIndex
        previousViewportHeight = viewportHeight
        previousImeBottomPx = imeBottomPx
    }
}
