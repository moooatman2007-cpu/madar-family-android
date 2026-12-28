package com.example.core.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.core.designsystem.MadarSemanticTone
import com.example.core.designsystem.MadarTextScale
import com.example.core.designsystem.MadarThemeTokens
import com.example.domain.model.ScreenUiState
import kotlinx.coroutines.delay

@Composable
fun MadarLoadingState(
    modifier: Modifier = Modifier,
    itemCount: Int = 3,
    variant: MadarSkeletonVariant = MadarSkeletonVariant.CARD,
) {
    SkeletonLoader(
        modifier = modifier,
        variant = variant,
        itemCount = itemCount,
        tag = "madar_loading_state",
    )
}

@Composable
fun MadarEmptyState(
    title: String,
    description: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onActionClick: (() -> Unit)? = null,
    showIllustration: Boolean = true,
    visual: MadarEmptyVisual = MadarEmptyVisual.GENERAL,
) {
    val meaningfulAction = actionLabel?.takeUnless {
        it.isBlank() || it == "تحديث" || it == "تحديث الحالة" || it == "إعادة المحاولة"
    }
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (showIllustration) {
            EmptyState(
                title = title,
                message = description,
                visual = visual,
                tag = "madar_empty_state",
            )
        } else {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 24.dp)
                    .testTag("madar_empty_state"),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = title,
                    style = MadarTextScale.Title,
                    color = MaterialTheme.colorScheme.onBackground,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = description,
                    style = MadarTextScale.Body,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
        }
        if (meaningfulAction != null && onActionClick != null) {
            MadarPrimaryButton(
                text = meaningfulAction,
                onClick = onActionClick,
                fillWidth = false,
                tag = "empty_state_action",
            )
            Spacer(Modifier.height(12.dp))
        }
    }
}

@Composable
fun MadarErrorState(
    title: String,
    description: String,
    icon: ImageVector = Icons.Rounded.ErrorOutline,
    modifier: Modifier = Modifier,
    actionLabel: String = "إعادة المحاولة",
    onActionClick: (() -> Unit)? = null,
    isWarning: Boolean = false,
) {
    val ext = MadarThemeTokens.colors
    val tone = if (isWarning) MadarSemanticTone.WARNING else MadarSemanticTone.ERROR
    val (bg, fg, _) = ext.semanticColors(tone)
    val accent = if (isWarning) ext.warning else ext.error

    MadarCard(
        modifier = modifier
            .padding(16.dp)
            .testTag("madar_error_state"),
        accentStripColor = accent,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(bg),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = fg,
                    modifier = Modifier.size(24.dp),
                )
            }
            Spacer(Modifier.height(12.dp))
            Text(
                text = title,
                style = MadarTextScale.Title,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = description,
                style = MadarTextScale.Body,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            if (onActionClick != null) {
                Spacer(Modifier.height(16.dp))
                MadarOutlinedButton(
                    text = actionLabel,
                    onClick = onActionClick,
                    leadingIcon = Icons.Rounded.Refresh,
                    fillWidth = false,
                    tag = "error_state_retry",
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun <T> MadarScreenStateView(
    state: ScreenUiState<T>,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    onEmptyAction: (() -> Unit)? = null,
    onRequestPermission: (() -> Unit)? = null,
    emptyVisual: MadarEmptyVisual = MadarEmptyVisual.GENERAL,
    enablePullToRefresh: Boolean = true,
    skeletonVariant: MadarSkeletonVariant = MadarSkeletonVariant.CARD,
    content: @Composable (T) -> Unit,
) {
    var isUserRefreshing by remember { mutableStateOf(false) }

    LaunchedEffect(state, isUserRefreshing) {
        if (isUserRefreshing) {
            if (state !is ScreenUiState.Loading) {
                delay(350L)
                isUserRefreshing = false
            }
        }
    }

    val stateBody: @Composable () -> Unit = {
        when (state) {
            is ScreenUiState.Loading -> MadarLoadingState(
                modifier = if (enablePullToRefresh) Modifier.fillMaxWidth() else modifier,
                variant = skeletonVariant,
            )
            is ScreenUiState.Empty -> {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 16.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    MadarEmptyState(
                        title = state.title,
                        description = state.description,
                        actionLabel = if (onEmptyAction != null) state.actionLabel else null,
                        onActionClick = onEmptyAction,
                        visual = emptyVisual,
                    )
                }
            }
            is ScreenUiState.Error -> MadarErrorState(
                title = state.title,
                description = state.description,
                onActionClick = onRetry,
            )
            is ScreenUiState.NoInternet -> MadarErrorState(
                title = "لا يوجد اتصال بالإنترنت",
                description = state.description,
                icon = Icons.Rounded.WifiOff,
                onActionClick = onRetry,
                isWarning = true,
            )
            is ScreenUiState.NoPermission -> MadarErrorState(
                title = "صلاحية مطلوبة: ${state.permissionName}",
                description = state.description,
                icon = Icons.Rounded.Lock,
                actionLabel = "منح الصلاحية",
                onActionClick = onRequestPermission ?: onRetry,
                isWarning = true,
            )
            is ScreenUiState.DataUnavailable -> MadarErrorState(
                title = state.title,
                description = state.description,
                icon = Icons.Rounded.CloudOff,
                actionLabel = "حاول تاني",
                onActionClick = onRetry,
                isWarning = true,
            )
            is ScreenUiState.Success -> {
                Column(modifier = Modifier.fillMaxWidth()) {
                    if (state.isPartial && !state.partialNotice.isNullOrBlank()) {
                        val ext = MadarThemeTokens.colors
                        Surface(
                            color = ext.warningContainer,
                            border = BorderStroke(1.dp, ext.warningBorder),
                            shape = MadarThemeTokens.shapes.card,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Info,
                                    contentDescription = null,
                                    tint = ext.onWarningContainer,
                                )
                                Text(
                                    text = state.partialNotice,
                                    style = MadarTextScale.Caption,
                                    color = ext.onWarningContainer,
                                )
                            }
                        }
                    }
                    content(state.data)
                }
            }
        }
    }

    if (enablePullToRefresh && state !is ScreenUiState.Loading) {
        PullToRefreshBox(
            isRefreshing = isUserRefreshing,
            onRefresh = {
                isUserRefreshing = true
                onRetry()
            },
            modifier = modifier,
        ) {
            stateBody()
        }
    } else {
        Box(modifier = modifier) {
            stateBody()
        }
    }
}

@Composable
fun <T> MadarSectionStateFeedback(
    state: ScreenUiState<T>,
    emptyTitle: String,
    emptyDescription: String,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    emptyActionLabel: String? = null,
    onEmptyAction: (() -> Unit)? = null,
    loadingItemCount: Int = 2,
    emptyVisual: MadarEmptyVisual = MadarEmptyVisual.GENERAL,
) {
    when (state) {
        is ScreenUiState.Loading -> MadarLoadingState(
            modifier = modifier,
            itemCount = loadingItemCount,
        )
        is ScreenUiState.Error -> MadarErrorState(
            title = state.title,
            description = state.description,
            onActionClick = onRetry,
            modifier = modifier,
        )
        is ScreenUiState.NoInternet -> MadarErrorState(
            title = "لا يوجد اتصال بالإنترنت",
            description = state.description,
            icon = Icons.Rounded.WifiOff,
            onActionClick = onRetry,
            isWarning = true,
            modifier = modifier,
        )
        is ScreenUiState.NoPermission -> MadarErrorState(
            title = "صلاحية مطلوبة: ${state.permissionName}",
            description = state.description,
            icon = Icons.Rounded.Lock,
            actionLabel = "حاول تاني",
            onActionClick = onRetry,
            isWarning = true,
            modifier = modifier,
        )
        is ScreenUiState.DataUnavailable -> MadarErrorState(
            title = state.title,
            description = state.description,
            icon = Icons.Rounded.CloudOff,
            actionLabel = "حاول تاني",
            onActionClick = onRetry,
            isWarning = true,
            modifier = modifier,
        )
        is ScreenUiState.Empty -> MadarEmptyState(
            title = state.title,
            description = state.description,
            actionLabel = if (onEmptyAction != null) state.actionLabel ?: emptyActionLabel else null,
            onActionClick = onEmptyAction,
            visual = emptyVisual,
            modifier = modifier,
        )
        is ScreenUiState.Success -> MadarEmptyState(
            title = emptyTitle,
            description = emptyDescription,
            actionLabel = if (onEmptyAction != null) emptyActionLabel else null,
            onActionClick = onEmptyAction,
            visual = emptyVisual,
            modifier = modifier,
        )
    }
}
