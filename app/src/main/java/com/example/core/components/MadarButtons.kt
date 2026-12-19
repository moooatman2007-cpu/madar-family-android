package com.example.core.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.designsystem.MadarRadius
import com.example.core.designsystem.MadarSizes
import com.example.core.designsystem.MadarThemeTokens
import com.example.core.designsystem.madarPressScale

@Composable
fun MadarPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    isLoading: Boolean = false,
    leadingIcon: ImageVector? = null,
    fillWidth: Boolean = true,
    tag: String? = null,
) {
    val spacing = MadarThemeTokens.spacing
    val interactionSource = remember { MutableInteractionSource() }
    val appliedModifier = modifier
        .let { if (fillWidth) it.fillMaxWidth() else it }
        .defaultMinSize(minHeight = MadarSizes.buttonPrimaryMinHeight)
        .madarPressScale(interactionSource, enabled = enabled && !isLoading)
        .let { if (tag != null) it.testTag(tag) else it }

    Button(
        onClick = { if (!isLoading) onClick() },
        enabled = enabled,
        interactionSource = interactionSource,
        modifier = appliedModifier,
        shape = RoundedCornerShape(MadarRadius.button),
        elevation = ButtonDefaults.buttonElevation(
            defaultElevation = 3.dp,
            pressedElevation = 1.dp,
            focusedElevation = 3.dp,
        ),
        colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant,
            disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        ),
        contentPadding = PaddingValues(horizontal = spacing.space16, vertical = spacing.space12),
    ) {
        if (isLoading) {
            CircularProgressIndicator(
                modifier = Modifier.size(MadarSizes.iconLg),
                strokeWidth = 2.dp,
                color = MaterialTheme.colorScheme.onPrimary,
            )
            Spacer(Modifier.width(spacing.space8))
        } else if (leadingIcon != null) {
            Icon(
                imageVector = leadingIcon,
                contentDescription = null,
                modifier = Modifier.size(MadarSizes.iconMd),
            )
            Spacer(Modifier.width(spacing.space8))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun MadarSecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    leadingIcon: ImageVector? = null,
    fillWidth: Boolean = true,
    tag: String? = null,
) {
    val spacing = MadarThemeTokens.spacing
    val interactionSource = remember { MutableInteractionSource() }
    val appliedModifier = modifier
        .let { if (fillWidth) it.fillMaxWidth() else it }
        .defaultMinSize(minHeight = MadarSizes.buttonSecondaryMinHeight)
        .madarPressScale(interactionSource, enabled = enabled)
        .let { if (tag != null) it.testTag(tag) else it }

    Button(
        onClick = onClick,
        enabled = enabled,
        interactionSource = interactionSource,
        modifier = appliedModifier,
        shape = RoundedCornerShape(MadarRadius.button),
        elevation = ButtonDefaults.buttonElevation(
            defaultElevation = 1.dp,
            pressedElevation = 0.dp,
        ),
        colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.secondary,
            contentColor = MaterialTheme.colorScheme.onSecondary,
        ),
        contentPadding = PaddingValues(horizontal = spacing.space16, vertical = spacing.space12),
    ) {
        if (leadingIcon != null) {
            Icon(
                imageVector = leadingIcon,
                contentDescription = null,
                modifier = Modifier.size(MadarSizes.iconMd),
            )
            Spacer(Modifier.width(spacing.space8))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun MadarOutlinedButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    leadingIcon: ImageVector? = null,
    fillWidth: Boolean = true,
    tag: String? = null,
) {
    val spacing = MadarThemeTokens.spacing
    val interactionSource = remember { MutableInteractionSource() }
    val appliedModifier = modifier
        .let { if (fillWidth) it.fillMaxWidth() else it }
        .defaultMinSize(minHeight = MadarSizes.buttonSecondaryMinHeight)
        .madarPressScale(interactionSource, enabled = enabled)
        .let { if (tag != null) it.testTag(tag) else it }

    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        interactionSource = interactionSource,
        modifier = appliedModifier,
        shape = RoundedCornerShape(MadarRadius.button),
        border = BorderStroke(spacing.hairlineThickness, MadarThemeTokens.colors.hairlineStrong),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.primary,
        ),
        contentPadding = PaddingValues(horizontal = spacing.space16, vertical = spacing.space12),
    ) {
        if (leadingIcon != null) {
            Icon(
                imageVector = leadingIcon,
                contentDescription = null,
                modifier = Modifier.size(MadarSizes.iconMd),
            )
            Spacer(Modifier.width(spacing.space8))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun MadarTextButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leadingIcon: ImageVector? = null,
    tag: String? = null,
    enabled: Boolean = true,
) {
    val spacing = MadarThemeTokens.spacing
    val appliedModifier = modifier
        .defaultMinSize(minHeight = MadarSizes.buttonTextMinHeight)
        .let { if (tag != null) it.testTag(tag) else it }

    TextButton(
        onClick = onClick,
        enabled = enabled,
        modifier = appliedModifier,
        shape = RoundedCornerShape(MadarRadius.button),
        colors = ButtonDefaults.textButtonColors(
            contentColor = MaterialTheme.colorScheme.primary,
        ),
    ) {
        if (leadingIcon != null) {
            Icon(
                imageVector = leadingIcon,
                contentDescription = null,
                modifier = Modifier.size(MadarSizes.iconMd),
            )
            Spacer(Modifier.width(spacing.space4))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
