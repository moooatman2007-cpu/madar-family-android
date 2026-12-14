package com.example.core.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.core.designsystem.MadarThemeTokens
import kotlinx.coroutines.delay

@Composable
fun MadarTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    placeholder: String? = null,
    leadingIcon: ImageVector? = null,
    isPassword: Boolean = false,
    isError: Boolean = false,
    errorText: String? = null,
    keyboardType: KeyboardType = KeyboardType.Text,
    imeAction: ImeAction = ImeAction.Next,
    onImeAction: () -> Unit = {},
    singleLine: Boolean = true,
    tag: String? = null,
) {
    var passwordVisible by remember { mutableStateOf(false) }

    Column(modifier = modifier.fillMaxWidth()) {
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 54.dp)
                .let { if (tag != null) it.testTag(tag) else it },
            label = { Text(label, style = MaterialTheme.typography.bodyMedium) },
            placeholder = placeholder?.let {
                {
                    Text(
                        it,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                    )
                }
            },
            leadingIcon = leadingIcon?.let {
                {
                    Icon(
                        imageVector = it,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                    )
                }
            },
            trailingIcon = if (isPassword) {
                {
                    IconButton(onClick = { passwordVisible = !passwordVisible }) {
                        Icon(
                            imageVector = if (passwordVisible) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                            contentDescription = if (passwordVisible) "إخفاء كلمة المرور" else "إظهار كلمة المرور",
                        )
                    }
                }
            } else null,
            isError = isError,
            singleLine = singleLine,
            visualTransformation = if (isPassword && !passwordVisible) PasswordVisualTransformation() else VisualTransformation.None,
            keyboardOptions = KeyboardOptions(
                keyboardType = keyboardType,
                imeAction = imeAction,
            ),
            keyboardActions = KeyboardActions(onAny = { onImeAction() }),
            shape = RoundedCornerShape(18.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = MaterialTheme.colorScheme.primary,
                unfocusedBorderColor = MadarThemeTokens.colors.hairlineStrong,
                focusedContainerColor = MaterialTheme.colorScheme.surface,
                unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                focusedLabelColor = MaterialTheme.colorScheme.primary,
            ),
        )
        if (isError && !errorText.isNullOrBlank()) {
            Text(
                text = errorText,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(start = 8.dp, top = 4.dp),
            )
        }
    }
}

@Composable
fun MadarSearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    tag: String = "madar_search_bar",
) {
    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        modifier = modifier
            .fillMaxWidth()
            .testTag(tag),
        placeholder = {
            Text(
                text = placeholder,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        },
        leadingIcon = {
            Icon(
                imageVector = Icons.Rounded.Search,
                contentDescription = "بحث",
                tint = MaterialTheme.colorScheme.primary,
            )
        },
        trailingIcon = if (query.isNotEmpty()) {
            {
                IconButton(onClick = { onQueryChange("") }) {
                    Icon(
                        imageVector = Icons.Rounded.Clear,
                        contentDescription = "مسح البحث",
                    )
                }
            }
        } else null,
        singleLine = true,
        shape = RoundedCornerShape(18.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = MaterialTheme.colorScheme.primary,
            unfocusedBorderColor = MadarThemeTokens.colors.hairline,
            focusedContainerColor = MaterialTheme.colorScheme.surface,
            unfocusedContainerColor = MadarThemeTokens.colors.linenSurface.copy(alpha = 0.65f),
        ),
    )
}

@Composable
fun MadarOtpInput(
    otpValue: String,
    onOtpChange: (String) -> Unit,
    codeLength: Int = 4,
    emailOrPhone: String,
    onChangeEmailClick: () -> Unit = {},
    isSubmitting: Boolean = false,
    errorMessage: String? = null,
    successMessage: String? = null,
    onSubmit: () -> Unit,
    onResendClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var secondsRemaining by remember { androidx.compose.runtime.mutableIntStateOf(60) }
    var isTimerActive by remember { mutableStateOf(true) }

    LaunchedEffect(isTimerActive) {
        if (isTimerActive) {
            secondsRemaining = 60
            while (secondsRemaining > 0) {
                delay(1000L)
                secondsRemaining--
            }
            isTimerActive = false
        }
    }

    val ext = MadarThemeTokens.colors
    val focusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current

    val normalizedValue = otpValue.map { char ->
        when (char) {
            in '٠'..'٩' -> ('0'.code + (char - '٠')).toChar()
            else -> char
        }
    }.joinToString("").filter { it.isDigit() }.take(codeLength)

    LaunchedEffect(normalizedValue) {
        if (normalizedValue != otpValue) {
            onOtpChange(normalizedValue)
        }
        if (normalizedValue.length == codeLength && !isSubmitting) {
            onSubmit()
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("madar_otp_container"),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "أرسلنا الرمز إلى $emailOrPhone",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.width(6.dp))
            MadarTextButton(
                text = "تغيير البريد",
                onClick = onChangeEmailClick,
                tag = "change_email_btn",
            )
        }

        Spacer(Modifier.height(24.dp))

        Box(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.Center,
        ) {
            androidx.compose.foundation.text.BasicTextField(
                value = normalizedValue,
                onValueChange = { newVal ->
                    val filtered = newVal.filter { it.isDigit() }.take(codeLength)
                    onOtpChange(filtered)
                },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                keyboardActions = KeyboardActions(onDone = {
                    if (normalizedValue.length == codeLength) {
                        keyboardController?.hide()
                        onSubmit()
                    }
                }),
                modifier = Modifier
                    .matchParentSize()
                    .alpha(0.01f)
                    .focusRequester(focusRequester)
                    .testTag("otp_hidden_input"),
            )

            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    repeat(codeLength) { index ->
                        val char = normalizedValue.getOrNull(index)?.toString() ?: ""
                        val isFocused = normalizedValue.length == index
                        val isFilled = char.isNotEmpty()

                        val boxBackgroundColor = when {
                            errorMessage != null -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.25f)
                            successMessage != null -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.3f)
                            isFocused || isFilled -> MaterialTheme.colorScheme.surface
                            else -> ext.linenSurface
                        }

                        val boxBorderColor = when {
                            errorMessage != null -> MaterialTheme.colorScheme.error
                            successMessage != null -> MaterialTheme.colorScheme.primary
                            isFocused -> MaterialTheme.colorScheme.primary
                            isFilled -> ext.hairlineStrong
                            else -> androidx.compose.ui.graphics.Color.Transparent
                        }

                        Box(
                            modifier = Modifier
                                .size(width = 56.dp, height = 64.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(boxBackgroundColor)
                                .border(
                                    width = if (isFocused || errorMessage != null || successMessage != null) 2.dp else 1.dp,
                                    color = boxBorderColor,
                                    shape = RoundedCornerShape(14.dp),
                                )
                                .clickable {
                                    focusRequester.requestFocus()
                                    keyboardController?.show()
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = char,
                                style = MaterialTheme.typography.headlineMedium,
                                fontWeight = FontWeight.Bold,
                                color = ext.navyHeading,
                            )
                        }
                    }
                }
            }
        }

        if (errorMessage != null) {
            Spacer(Modifier.height(12.dp))
            Text(
                text = errorMessage,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
                textAlign = TextAlign.Center,
            )
        }

        if (successMessage != null) {
            Spacer(Modifier.height(12.dp))
            Text(
                text = successMessage,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary,
                textAlign = TextAlign.Center,
            )
        }

        Spacer(Modifier.height(28.dp))

        MadarPrimaryButton(
            text = "تأكيد",
            onClick = {
                keyboardController?.hide()
                onSubmit()
            },
            isLoading = isSubmitting,
            enabled = normalizedValue.length == codeLength && !isSubmitting,
            modifier = Modifier.defaultMinSize(minHeight = 56.dp),
            tag = "otp_confirm_button",
        )

        Spacer(Modifier.height(24.dp))

        if (isTimerActive) {
            val formattedTime = if (secondsRemaining == 60) "1:00" else String.format("0:%02d", secondsRemaining)
            Text(
                text = "إعادة إرسال الرمز خلال $formattedTime",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            MadarTextButton(
                text = "إعادة الإرسال",
                onClick = {
                    isTimerActive = true
                    onResendClick()
                },
                tag = "otp_resend_button",
            )
        }
    }

    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
    }
}
