package com.example.core.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.core.designsystem.MadarThemeTokens
import com.example.domain.model.ScreenUiState

@Composable
fun MadarLoadingState(
    modifier: Modifier = Modifier,
    itemCount: Int = 3,
) {
    val ext = MadarThemeTokens.colors
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(16.dp)
            .testTag("madar_loading_state"),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        repeat(itemCount) { index ->
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, ext.hairline),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(ext.linenSurface),
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(0.55f)
                                    .height(12.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(ext.linenSurface),
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(0.35f)
                                    .height(10.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(ext.linenSurface.copy(alpha = 0.7f)),
                            )
                        }
                    }
                    if (index == 0) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(10.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(ext.linenSurface.copy(alpha = 0.65f)),
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun MadarEmptyState(
    title: String,
    description: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onActionClick: (() -> Unit)? = null,
    showIllustration: Boolean = true,
) {
    val ext = MadarThemeTokens.colors
    val primaryColor = MaterialTheme.colorScheme.primary
    val secondaryColor = MaterialTheme.colorScheme.secondary
    val citrusColor = MaterialTheme.colorScheme.tertiary

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .testTag("madar_empty_state"),
        shape = MadarThemeTokens.shapes.asymmetricHero,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, ext.hairline),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            if (showIllustration) {
                // Bespoke geometric Swiss-editorial Madar orbit illustration
                Canvas(modifier = Modifier.size(112.dp)) {
                    val w = size.width
                    val h = size.height
                    val center = Offset(w / 2f, h / 2f)

                    // Warm linen backdrop ring
                    drawCircle(
                        color = ext.linenSurface,
                        radius = w * 0.44f,
                        center = center,
                    )
                    // Outer editorial orbit arc
                    drawCircle(
                        color = ext.hairlineStrong,
                        radius = w * 0.36f,
                        center = center,
                        style = Stroke(width = 1.5.dp.toPx()),
                    )
                    // Editorial document rectangle
                    drawRoundRect(
                        color = primaryColor.copy(alpha = 0.12f),
                        topLeft = Offset(w * 0.32f, h * 0.28f),
                        size = Size(w * 0.36f, h * 0.44f),
                        cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx()),
                    )
                    drawRoundRect(
                        color = primaryColor,
                        topLeft = Offset(w * 0.32f, h * 0.28f),
                        size = Size(w * 0.36f, h * 0.44f),
                        cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx()),
                        style = Stroke(width = 2.dp.toPx()),
                    )
                    // Document ruling lines
                    drawLine(
                        color = primaryColor,
                        start = Offset(w * 0.39f, h * 0.42f),
                        end = Offset(w * 0.61f, h * 0.42f),
                        strokeWidth = 2.dp.toPx(),
                    )
                    drawLine(
                        color = secondaryColor,
                        start = Offset(w * 0.39f, h * 0.52f),
                        end = Offset(w * 0.56f, h * 0.52f),
                        strokeWidth = 2.dp.toPx(),
                    )
                    // Orbiting nodes
                    drawCircle(
                        color = citrusColor,
                        radius = 5.5.dp.toPx(),
                        center = Offset(w * 0.80f, h * 0.28f),
                    )
                    drawCircle(
                        color = secondaryColor,
                        radius = 4.5.dp.toPx(),
                        center = Offset(w * 0.19f, h * 0.68f),
                    )
                }
                Spacer(Modifier.height(16.dp))
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = ext.navyHeading,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = description,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            if (actionLabel != null && onActionClick != null) {
                Spacer(Modifier.height(20.dp))
                MadarPrimaryButton(
                    text = actionLabel,
                    onClick = onActionClick,
                    fillWidth = false,
                    tag = "empty_state_action",
                )
            }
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
    val bg = if (isWarning) ext.citrusContainer else ext.coralContainer
    val fg = if (isWarning) ext.onCitrusContainer else ext.onCoralContainer
    val accent = if (isWarning) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.error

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
                    .size(54.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(bg),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = fg,
                    modifier = Modifier.size(26.dp),
                )
            }
            Spacer(Modifier.height(12.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = ext.navyHeading,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = description,
                style = MaterialTheme.typography.bodyMedium,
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

@Composable
fun <T> MadarScreenStateView(
    state: ScreenUiState<T>,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    onEmptyAction: (() -> Unit)? = null,
    onRequestPermission: (() -> Unit)? = null,
    content: @Composable (T) -> Unit,
) {
    when (state) {
        is ScreenUiState.Loading -> MadarLoadingState(modifier = modifier)
        is ScreenUiState.Empty -> MadarEmptyState(
            title = state.title,
            description = state.description,
            actionLabel = state.actionLabel,
            onActionClick = onEmptyAction ?: onRetry,
            modifier = modifier,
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
            actionLabel = "منح الصلاحية",
            onActionClick = onRequestPermission ?: onRetry,
            isWarning = true,
            modifier = modifier,
        )
        is ScreenUiState.DataUnavailable -> MadarErrorState(
            title = state.title,
            description = state.description,
            icon = Icons.Rounded.CloudOff,
            actionLabel = "تحديث الحالة",
            onActionClick = onRetry,
            isWarning = true,
            modifier = modifier,
        )
        is ScreenUiState.Success -> {
            Column(modifier = modifier) {
                if (state.isPartial && !state.partialNotice.isNullOrBlank()) {
                    Surface(
                        color = MadarThemeTokens.colors.citrusContainer,
                        border = BorderStroke(1.dp, MadarThemeTokens.colors.citrusBorder),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 6.dp),
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Info,
                                contentDescription = null,
                                tint = MadarThemeTokens.colors.onCitrusContainer,
                            )
                            Text(
                                text = state.partialNotice,
                                style = MaterialTheme.typography.bodySmall,
                                color = MadarThemeTokens.colors.onCitrusContainer,
                            )
                        }
                    }
                }
                content(state.data)
            }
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
    emptyActionLabel: String? = "تحديث",
    onEmptyAction: (() -> Unit)? = null,
    loadingItemCount: Int = 2,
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
            actionLabel = "تحديث الحالة",
            onActionClick = onRetry,
            isWarning = true,
            modifier = modifier,
        )
        is ScreenUiState.DataUnavailable -> MadarErrorState(
            title = state.title,
            description = state.description,
            icon = Icons.Rounded.CloudOff,
            actionLabel = "تحديث الحالة",
            onActionClick = onRetry,
            isWarning = true,
            modifier = modifier,
        )
        is ScreenUiState.Empty -> MadarEmptyState(
            title = state.title,
            description = state.description,
            actionLabel = state.actionLabel ?: emptyActionLabel,
            onActionClick = onEmptyAction ?: onRetry,
            modifier = modifier,
        )
        is ScreenUiState.Success -> MadarEmptyState(
            title = emptyTitle,
            description = emptyDescription,
            actionLabel = emptyActionLabel,
            onActionClick = onEmptyAction ?: onRetry,
            modifier = modifier,
        )
    }
}

