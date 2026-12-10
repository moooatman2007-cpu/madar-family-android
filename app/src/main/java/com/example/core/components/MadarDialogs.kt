package com.example.core.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.BasicAlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.core.designsystem.MadarThemeTokens

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MadarInfoDialog(
    title: String,
    message: String,
    confirmLabel: String = "حسنًا",
    onDismiss: () -> Unit,
) {
    val ext = MadarThemeTokens.colors
    BasicAlertDialog(onDismissRequest = onDismiss) {
        Surface(
            shape = MadarThemeTokens.shapes.modalSheet,
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, ext.hairlineStrong),
            tonalElevation = 0.dp,
        ) {
            Column {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .background(MaterialTheme.colorScheme.primary),
                )
                Column(modifier = Modifier.padding(24.dp)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleLarge,
                        color = ext.navyHeading,
                    )
                    Spacer(Modifier.height(10.dp))
                    HorizontalDivider(color = ext.hairline)
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(22.dp))
                    MadarPrimaryButton(
                        text = confirmLabel,
                        onClick = onDismiss,
                        tag = "dialog_confirm",
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MadarConfirmDialog(
    title: String,
    message: String,
    confirmLabel: String,
    dismissLabel: String = "إلغاء",
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    val ext = MadarThemeTokens.colors
    BasicAlertDialog(onDismissRequest = onDismiss) {
        Surface(
            shape = MadarThemeTokens.shapes.modalSheet,
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, ext.hairlineStrong),
            tonalElevation = 0.dp,
        ) {
            Column {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .background(MaterialTheme.colorScheme.error),
                )
                Column(modifier = Modifier.padding(24.dp)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleLarge,
                        color = ext.navyHeading,
                    )
                    Spacer(Modifier.height(10.dp))
                    HorizontalDivider(color = ext.hairline)
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(22.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        MadarOutlinedButton(
                            text = dismissLabel,
                            onClick = onDismiss,
                            modifier = Modifier.weight(1f),
                            tag = "dialog_cancel",
                        )
                        MadarPrimaryButton(
                            text = confirmLabel,
                            onClick = onConfirm,
                            modifier = Modifier.weight(1f),
                            tag = "dialog_confirm",
                        )
                    }
                }
            }
        }
    }
}
