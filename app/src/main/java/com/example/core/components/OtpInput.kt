package com.example.core.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.AutofillNode
import androidx.compose.ui.autofill.AutofillType
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalAutofill
import androidx.compose.ui.platform.LocalAutofillTree
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.core.config.MadarCodeConfig
import com.example.core.designsystem.MadarThemeTokens
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale

enum class OtpInputMode {
    /** Numeric-only OTP (default for email/SMS verification codes). */
    DIGITS_ONLY,

    /** Uppercase ASCII alphanumeric code (for invitation / student activation codes). */
    ALPHANUMERIC,
}

data class OtpVisualColors(
    val labelColor: Color,
    val emptyBoxBackground: Color,
    val filledBoxBackground: Color,
    val activeBoxBackground: Color,
    val errorBoxBackground: Color,
    val successBoxBackground: Color,
    val idleBorderColor: Color,
    val filledBorderColor: Color,
    val activeBorderColor: Color,
    val errorBorderColor: Color,
    val successBorderColor: Color,
    val textColor: Color,
    val errorTextColor: Color,
    val successTextColor: Color,
    val helperTextColor: Color,
    val cursorColor: Color,
    val separatorColor: Color,
    val timerColor: Color,
    val boxCornerRadius: Dp = 14.dp,
    val idleBorderWidth: Dp = 1.dp,
    val activeBorderWidth: Dp = 1.75.dp,
)

internal data class OtpCellMetrics(
    val boxWidth: Dp,
    val boxHeight: Dp,
    val spacing: Dp,
    val separatorWidth: Dp,
    val needsHorizontalScroll: Boolean,
)

internal fun normalizeOtpInput(
    raw: String,
    mode: OtpInputMode,
    maxLength: Int,
): String {
    if (raw.isEmpty() || maxLength <= 0) return ""
    val builder = StringBuilder(minOf(raw.length, maxLength))
    for (ch in raw) {
        val mapped = when (ch) {
            in '٠'..'٩' -> ('0'.code + (ch - '٠')).toChar()
            in '۰'..'۹' -> ('0'.code + (ch - '۰')).toChar()
            else -> ch
        }
        val accepted = when (mode) {
            OtpInputMode.DIGITS_ONLY -> if (mapped in '0'..'9') mapped else null
            OtpInputMode.ALPHANUMERIC -> when (mapped) {
                in '0'..'9', in 'A'..'Z' -> mapped
                in 'a'..'z' -> mapped.uppercaseChar()
                else -> null
            }
        }
        if (accepted != null) {
            builder.append(accepted)
            if (builder.length == maxLength) break
        }
    }
    return builder.toString()
}

internal fun formatGroupedCode(
    cleanCode: String,
    groupSize: Int = MadarCodeConfig.INVITE_CODE_GROUP_SIZE,
): String {
    if (groupSize <= 0 || cleanCode.length <= groupSize) return cleanCode
    return cleanCode.chunked(groupSize).joinToString("-")
}

internal fun resolveOtpFixedLength(length: Int?, mode: OtpInputMode): Int? {
    if (length == null) return null
    val upper = when (mode) {
        OtpInputMode.DIGITS_ONLY -> MadarCodeConfig.OTP_MAX_LENGTH
        OtpInputMode.ALPHANUMERIC -> MadarCodeConfig.INVITE_CODE_MAX_LENGTH
    }
    return length.coerceIn(MadarCodeConfig.OTP_FIXED_MIN_LENGTH, upper)
}

internal fun resolveOtpMaxLength(length: Int?, mode: OtpInputMode): Int {
    val fixed = resolveOtpFixedLength(length, mode)
    if (fixed != null) return fixed
    return when (mode) {
        OtpInputMode.DIGITS_ONLY -> MadarCodeConfig.OTP_MAX_LENGTH
        OtpInputMode.ALPHANUMERIC -> MadarCodeConfig.INVITE_CODE_MAX_LENGTH
    }
}

internal fun resolveOtpSlotCount(
    length: Int?,
    currentLength: Int,
    mode: OtpInputMode,
    minDynamicLength: Int = MadarCodeConfig.OTP_MIN_LENGTH,
    initialDynamicLength: Int = MadarCodeConfig.OTP_DYNAMIC_INITIAL_LENGTH,
): Int {
    val fixed = resolveOtpFixedLength(length, mode)
    if (fixed != null) return fixed
    val upper = resolveOtpMaxLength(null, mode)
    val minLen = minDynamicLength.coerceIn(MadarCodeConfig.OTP_FIXED_MIN_LENGTH, upper)
    val initial = initialDynamicLength.coerceIn(minLen, upper)
    return if (currentLength >= minLen) {
        currentLength.coerceAtMost(upper)
    } else {
        initial
    }
}

internal fun calculateOtpCellMetrics(
    availableWidth: Dp,
    slotCount: Int,
    separatorCount: Int,
    minBoxWidth: Dp = 40.dp,
    maxBoxWidth: Dp = 56.dp,
): OtpCellMetrics {
    val safeSlots = slotCount.coerceAtLeast(1)
    val safeSeps = separatorCount.coerceAtLeast(0)
    val preferredSpacing = when {
        safeSlots <= 4 -> 12.dp
        safeSlots == 5 -> 10.dp
        safeSlots == 6 -> 8.dp
        safeSlots <= 8 -> 6.dp
        else -> 4.dp
    }
    val preferredSepWidth = 10.dp
    val preferredOverhead = preferredSpacing * (safeSlots - 1 + safeSeps) + preferredSepWidth * safeSeps
    val preferredWidth = (availableWidth - preferredOverhead) / safeSlots

    val spacing: Dp
    val separatorWidth: Dp
    val boxWidth: Dp
    val needsScroll: Boolean

    if (preferredWidth >= minBoxWidth) {
        spacing = preferredSpacing
        separatorWidth = preferredSepWidth
        boxWidth = preferredWidth.coerceAtMost(maxBoxWidth)
        needsScroll = false
    } else {
        val compactSpacing = 4.dp
        val compactSepWidth = 8.dp
        val compactOverhead = compactSpacing * (safeSlots - 1 + safeSeps) + compactSepWidth * safeSeps
        val compactWidth = (availableWidth - compactOverhead) / safeSlots
        spacing = compactSpacing
        separatorWidth = compactSepWidth
        if (compactWidth >= minBoxWidth) {
            boxWidth = compactWidth
            needsScroll = false
        } else {
            boxWidth = minBoxWidth
            needsScroll = true
        }
    }

    val boxHeight = (boxWidth * 1.15f).coerceIn(48.dp, 64.dp)
    return OtpCellMetrics(
        boxWidth = boxWidth,
        boxHeight = boxHeight,
        spacing = spacing,
        separatorWidth = separatorWidth,
        needsHorizontalScroll = needsScroll,
    )
}

/**
 * Reusable single-line OTP / verification / invitation code input.
 *
 * - Supports fixed lengths (`4..10` for [OtpInputMode.DIGITS_ONLY], `4..12` for [OtpInputMode.ALPHANUMERIC])
 *   and dynamic variable length (`length = null`: starts at [initialDynamicLength] boxes, adapts to the
 *   entered/pasted count once `>= minConfirmLength` up to `10`/`12`, never auto-submits, and enables the
 *   confirm button once `>= minConfirmLength` characters are entered).
 * - Scales boxes down automatically to fit the available width with a `40.dp` minimum width, never wrapping
 *   onto a second line; if the minimum width exceeds the viewport, keeps boxes at `40.dp` on a single
 *   auto-scrolling horizontal row to prevent clipping.
 * - Always renders and fills left-to-right even inside RTL layouts.
 * - Normalizes Arabic-Indic digits, strips spaces/symbols (and letters in [OtpInputMode.DIGITS_ONLY]) on paste,
 *   supports Android SMS OTP autofill, auto-advances, and moves backward on backspace.
 * - Fires [onComplete] once per completed fixed-length code and blocks duplicate submissions while loading.
 */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun OtpInput(
    length: Int? = MadarCodeConfig.OTP_LENGTH,
    onComplete: (String) -> Unit,
    modifier: Modifier = Modifier,
    value: String? = null,
    onValueChange: ((String) -> Unit)? = null,
    mode: OtpInputMode = OtpInputMode.DIGITS_ONLY,
    groupSize: Int = 0,
    minConfirmLength: Int = MadarCodeConfig.OTP_MIN_LENGTH,
    initialDynamicLength: Int = MadarCodeConfig.OTP_DYNAMIC_INITIAL_LENGTH,
    isLoading: Boolean = false,
    isError: Boolean = false,
    errorMessage: String? = null,
    defaultErrorMessage: String? = if (mode == OtpInputMode.DIGITS_ONLY) {
        MadarCodeConfig.DEFAULT_OTP_ERROR_MESSAGE
    } else {
        null
    },
    isSuccess: Boolean = false,
    successMessage: String? = null,
    errorShakeKey: Any? = null,
    autoSubmit: Boolean = true,
    autoFocus: Boolean = false,
    showConfirmButton: Boolean = (length == null),
    confirmButtonText: String = "تأكيد",
    confirmEnabledOverride: Boolean? = null,
    showResend: Boolean = false,
    resendCooldownSeconds: Int = MadarCodeConfig.OTP_RESEND_COOLDOWN_SECONDS,
    onResendClick: (() -> Unit)? = null,
    label: String? = null,
    helperText: String? = null,
    enabled: Boolean = true,
    inputTag: String = "otp_hidden_input",
    boxTagPrefix: String = "otp_box",
    confirmButtonTag: String = "otp_confirm_button",
    resendButtonTag: String = "otp_resend_button",
    containerTag: String = "madar_otp_input",
    visualColors: OtpVisualColors? = null,
    confirmButtonContent: (@Composable (text: String, onClick: () -> Unit, isLoading: Boolean, enabled: Boolean, tag: String) -> Unit)? = null,
    resendButtonContent: (@Composable (text: String, enabled: Boolean, onClick: () -> Unit, tag: String) -> Unit)? = null,
) {
    val ext = MadarThemeTokens.colors
    val reduceMotion = MadarThemeTokens.reduceMotion
    val density = LocalDensity.current
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val focusRequester = remember { FocusRequester() }
    var isFieldFocused by remember { mutableStateOf(false) }

    val fixedLength = resolveOtpFixedLength(length, mode)
    val maxLength = resolveOtpMaxLength(length, mode)
    val isDynamicMode = fixedLength == null
    val effectiveAutoSubmit = !isDynamicMode && autoSubmit

    var internalValue by rememberSaveable { mutableStateOf("") }
    val rawValue = value ?: internalValue
    val normalizedValue = remember(rawValue, mode, maxLength) {
        normalizeOtpInput(rawValue, mode, maxLength)
    }

    val slotCount = resolveOtpSlotCount(
        length = length,
        currentLength = normalizedValue.length,
        mode = mode,
        minDynamicLength = minConfirmLength,
        initialDynamicLength = initialDynamicLength,
    )
    val separatorCount = remember(slotCount, groupSize) {
        if (groupSize <= 0) 0 else (slotCount - 1) / groupSize
    }
    val activeIndex = normalizedValue.length.coerceAtMost(slotCount - 1)

    var lastAutoSubmitted by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(normalizedValue, fixedLength) {
        if (fixedLength == null || normalizedValue.length < fixedLength) {
            lastAutoSubmitted = null
        } else if (normalizedValue != lastAutoSubmitted && !effectiveAutoSubmit) {
            lastAutoSubmitted = null
        }
    }

    val hasError = isError || !errorMessage.isNullOrBlank()
    val displayError = if (hasError) {
        errorMessage?.takeIf { it.isNotBlank() } ?: defaultErrorMessage
    } else {
        null
    }
    val hasSuccess = !hasError && (isSuccess || !successMessage.isNullOrBlank())

    // Subtle horizontal shake when entering/repeating an error state
    val shakeOffsetDp = remember { Animatable(0f) }
    var previousHasError by remember { mutableStateOf(false) }
    var previousErrorMessage by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(hasError, errorMessage, errorShakeKey) {
        val enteredError = hasError && (!previousHasError || errorMessage != previousErrorMessage || errorShakeKey != null)
        previousHasError = hasError
        previousErrorMessage = errorMessage
        if (enteredError) {
            if (reduceMotion) {
                shakeOffsetDp.snapTo(0f)
            } else {
                shakeOffsetDp.snapTo(0f)
                for (target in listOf(-8f, 8f, -6f, 6f, -3f, 3f, 0f)) {
                    shakeOffsetDp.animateTo(target, animationSpec = tween(durationMillis = 36))
                }
            }
        } else if (!hasError) {
            shakeOffsetDp.snapTo(0f)
        }
    }

    // Resend cooldown timer. Restarting it from the click handler updates the UI
    // synchronously and starts a fresh coroutine, instead of depending on a keyed
    // LaunchedEffect to be cancelled and recreated in the same frame.
    val resendTimerScope = rememberCoroutineScope()
    var resendCountdownJob by remember { mutableStateOf<Job?>(null) }
    var secondsRemaining by rememberSaveable(showResend, resendCooldownSeconds) {
        mutableIntStateOf(if (showResend) resendCooldownSeconds.coerceAtLeast(0) else 0)
    }

    fun restartResendCountdown() {
        val cooldown = resendCooldownSeconds.coerceAtLeast(0)
        resendCountdownJob?.cancel()
        secondsRemaining = if (showResend) cooldown else 0
        resendCountdownJob = if (showResend && cooldown > 0) {
            resendTimerScope.launch {
                repeat(cooldown) {
                    delay(1000L)
                    secondsRemaining = (secondsRemaining - 1).coerceAtLeast(0)
                }
                resendCountdownJob = null
            }
        } else {
            null
        }
    }

    LaunchedEffect(showResend, resendCooldownSeconds) {
        if (showResend) {
            restartResendCountdown()
        } else {
            resendCountdownJob?.cancel()
            resendCountdownJob = null
            secondsRemaining = 0
        }
    }

    val requiredToConfirm = fixedLength ?: minConfirmLength.coerceIn(MadarCodeConfig.OTP_FIXED_MIN_LENGTH, maxLength)
    val canConfirm = (confirmEnabledOverride ?: (normalizedValue.length >= requiredToConfirm)) &&
        enabled &&
        !isLoading

    fun emitNormalized(candidateRaw: String) {
        if (!enabled || isLoading) return
        val replaceThreshold = when {
            fixedLength != null -> fixedLength
            mode == OtpInputMode.ALPHANUMERIC -> MadarCodeConfig.INVITE_CODE_MIN_LENGTH
            else -> requiredToConfirm
        }
        val adjustedRaw = if (
            normalizedValue.isNotEmpty() &&
            candidateRaw.startsWith(normalizedValue)
        ) {
            val suffix = candidateRaw.removePrefix(normalizedValue)
            val normalizedSuffix = normalizeOtpInput(suffix, mode, maxLength)
            // Pasting a full new code (e.g. 6 or 8 digits) while a code is already present replaces it.
            val isFullPasteReplace = normalizedSuffix.length >= replaceThreshold ||
                (normalizedValue.length == maxLength && suffix.length > 1)
            if (isFullPasteReplace) suffix else candidateRaw
        } else {
            candidateRaw
        }
        val next = normalizeOtpInput(adjustedRaw, mode, maxLength)
        if (next != normalizedValue) {
            if (value == null) {
                internalValue = next
            }
            onValueChange?.invoke(next)
            if (fixedLength == null || next.length < fixedLength) {
                lastAutoSubmitted = null
            }
        }
        if (
            effectiveAutoSubmit &&
            fixedLength != null &&
            next.length == fixedLength &&
            lastAutoSubmitted != next
        ) {
            lastAutoSubmitted = next
            keyboardController?.hide()
            onComplete(next)
        }
    }

    fun triggerManualConfirm() {
        if (!canConfirm) return
        keyboardController?.hide()
        lastAutoSubmitted = normalizedValue
        onComplete(normalizedValue)
    }

    // SMS / Email OTP Autofill registration (Compose UI 1.7 AutofillNode API)
    val latestEmitNormalized by rememberUpdatedState<(String) -> Unit>(::emitNormalized)
    val autofill = LocalAutofill.current
    val autofillTree = LocalAutofillTree.current
    val autofillNode = remember(mode) {
        if (mode == OtpInputMode.DIGITS_ONLY) {
            AutofillNode(
                autofillTypes = listOf(AutofillType.SmsOtpCode),
                onFill = { filled -> latestEmitNormalized(filled) },
            )
        } else {
            null
        }
    }
    DisposableEffect(autofillTree, autofillNode) {
        if (autofillNode != null) {
            autofillTree += autofillNode
        }
        onDispose {
            if (autofillNode != null) {
                autofillTree.children.remove(autofillNode.id)
            }
        }
    }

    val horizontalScrollState = rememberScrollState()
    val textFieldValue = TextFieldValue(
        text = normalizedValue,
        selection = TextRange(normalizedValue.length),
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag(containerTag),
        horizontalAlignment = if (label != null) Alignment.Start else Alignment.CenterHorizontally,
    ) {
        if (!label.isNullOrBlank()) {
            Text(
                text = label,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = visualColors?.labelColor ?: ext.navyHeading,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(8.dp))
        }

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .madarBringIntoViewOnFocus(),
            contentAlignment = Alignment.Center,
        ) {
            val metrics = remember(maxWidth, slotCount, separatorCount) {
                calculateOtpCellMetrics(
                    availableWidth = maxWidth,
                    slotCount = slotCount,
                    separatorCount = separatorCount,
                )
            }

            // Keep the active box scrolled into view when horizontal scrolling is active
            LaunchedEffect(activeIndex, slotCount, metrics.needsHorizontalScroll, maxWidth) {
                if (!metrics.needsHorizontalScroll) return@LaunchedEffect
                val separatorsBefore = if (groupSize <= 0) 0 else activeIndex / groupSize
                val cellStridePx = with(density) { (metrics.boxWidth + metrics.spacing).toPx() }
                val sepStridePx = with(density) { (metrics.separatorWidth + metrics.spacing).toPx() }
                val targetCenterPx = activeIndex * cellStridePx + separatorsBefore * sepStridePx +
                    with(density) { metrics.boxWidth.toPx() / 2f }
                val viewportPx = with(density) { maxWidth.toPx() }
                val desiredScroll = (targetCenterPx - viewportPx / 2f).toInt().coerceAtLeast(0)
                if (reduceMotion) {
                    horizontalScrollState.scrollTo(desiredScroll)
                } else {
                    horizontalScrollState.animateScrollTo(desiredScroll)
                }
            }

            val keyboardOptions = remember(mode, showConfirmButton) {
                KeyboardOptions(
                    capitalization = if (mode == OtpInputMode.ALPHANUMERIC) {
                        KeyboardCapitalization.Characters
                    } else {
                        KeyboardCapitalization.None
                    },
                    autoCorrectEnabled = false,
                    keyboardType = if (mode == OtpInputMode.DIGITS_ONLY) {
                        KeyboardType.NumberPassword
                    } else {
                        KeyboardType.Ascii
                    },
                    imeAction = if (mode == OtpInputMode.DIGITS_ONLY || showConfirmButton) {
                        ImeAction.Done
                    } else {
                        ImeAction.Next
                    },
                )
            }

            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                BasicTextField(
                    value = textFieldValue,
                    onValueChange = { updated -> emitNormalized(updated.text) },
                    enabled = enabled,
                    readOnly = isLoading,
                    singleLine = true,
                    textStyle = TextStyle(
                        color = Color.Transparent,
                        textDirection = TextDirection.Ltr,
                    ),
                    cursorBrush = SolidColor(Color.Transparent),
                    keyboardOptions = keyboardOptions,
                    keyboardActions = KeyboardActions(
                        onNext = { focusManager.moveFocus(FocusDirection.Down) },
                        onDone = { if (canConfirm) triggerManualConfirm() },
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(focusRequester)
                        .onGloballyPositioned { coords ->
                            autofillNode?.boundingBox = coords.boundsInWindow()
                        }
                        .onFocusChanged { focusState ->
                            isFieldFocused = focusState.isFocused
                            if (autofillNode != null) {
                                if (focusState.isFocused) {
                                    autofill?.requestAutofillForNode(autofillNode)
                                } else {
                                    autofill?.cancelAutofillForNode(autofillNode)
                                }
                            }
                        }
                        .semantics {
                            contentDescription = label ?: "إدخال رمز التحقق"
                        }
                        .testTag(inputTag),
                    decorationBox = { innerTextField ->
                        val rowModifier = Modifier
                            .fillMaxWidth()
                            .graphicsLayer {
                                translationX = shakeOffsetDp.value * density.density
                            }
                            .then(
                                if (metrics.needsHorizontalScroll) {
                                    Modifier.horizontalScroll(horizontalScrollState)
                                } else {
                                    Modifier
                                },
                            )
                            .testTag("${containerTag}_row")

                        Box(
                            modifier = Modifier.fillMaxWidth(),
                            contentAlignment = Alignment.Center,
                        ) {
                            Box(
                                modifier = Modifier
                                    .matchParentSize()
                                    .alpha(0f),
                            ) {
                                innerTextField()
                            }
                            Box(
                                modifier = rowModifier,
                                contentAlignment = if (metrics.needsHorizontalScroll) {
                                    Alignment.CenterStart
                                } else {
                                    Alignment.Center
                                },
                            ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(metrics.spacing),
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(vertical = 2.dp),
                            ) {
                                val cellShape = RoundedCornerShape(visualColors?.boxCornerRadius ?: 14.dp)
                                val cellTextStyle = when {
                                    metrics.boxWidth <= 44.dp -> MaterialTheme.typography.titleLarge
                                    else -> MaterialTheme.typography.headlineMedium
                                }

                                repeat(slotCount) { index ->
                                    if (groupSize > 0 && index > 0 && index % groupSize == 0) {
                                        Box(
                                            modifier = Modifier.width(metrics.separatorWidth),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .width(metrics.separatorWidth - 2.dp)
                                                    .height(2.dp)
                                                    .clip(RoundedCornerShape(1.dp))
                                                    .background(visualColors?.separatorColor ?: ext.hairlineStrong),
                                            )
                                        }
                                    }

                                    val char = normalizedValue.getOrNull(index)?.toString().orEmpty()
                                    val isFilled = char.isNotEmpty()
                                    val isActiveSlot = isFieldFocused && !isLoading && enabled && (
                                        (normalizedValue.length == index) ||
                                            (normalizedValue.length >= slotCount && index == slotCount - 1)
                                        )
                                    val isHighlighted = isActiveSlot || (!isFieldFocused && normalizedValue.length == index && enabled && !hasError)

                                    val boxBackgroundColor = if (visualColors != null) {
                                        when {
                                            hasError -> visualColors.errorBoxBackground
                                            hasSuccess -> visualColors.successBoxBackground
                                            isActiveSlot -> visualColors.activeBoxBackground
                                            isFilled -> visualColors.filledBoxBackground
                                            else -> visualColors.emptyBoxBackground
                                        }
                                    } else {
                                        when {
                                            hasError -> ext.errorContainer
                                            hasSuccess -> ext.successContainer
                                            isActiveSlot || isFilled -> MaterialTheme.colorScheme.surface
                                            else -> ext.linenSurface
                                        }
                                    }
                                    val boxBorderColor = if (visualColors != null) {
                                        when {
                                            hasError -> visualColors.errorBorderColor
                                            hasSuccess -> visualColors.successBorderColor
                                            isActiveSlot -> visualColors.activeBorderColor
                                            isFilled -> visualColors.filledBorderColor
                                            else -> visualColors.idleBorderColor
                                        }
                                    } else {
                                        when {
                                            hasError -> ext.errorBorder
                                            hasSuccess -> ext.successBorder
                                            isActiveSlot -> MaterialTheme.colorScheme.primary
                                            isFilled -> ext.hairlineStrong
                                            isHighlighted -> ext.hairline
                                            else -> Color.Transparent
                                        }
                                    }
                                    val boxBorderWidth = if (visualColors != null) {
                                        when {
                                            hasError || hasSuccess || isActiveSlot -> visualColors.activeBorderWidth
                                            else -> visualColors.idleBorderWidth
                                        }
                                    } else {
                                        when {
                                            hasError || hasSuccess || isActiveSlot -> 1.75.dp
                                            isFilled || isHighlighted -> 1.dp
                                            else -> 1.dp
                                        }
                                    }

                                    Box(
                                        modifier = Modifier
                                            .size(width = metrics.boxWidth, height = metrics.boxHeight)
                                            .clip(cellShape)
                                            .background(boxBackgroundColor)
                                            .border(
                                                width = boxBorderWidth,
                                                color = boxBorderColor,
                                                shape = cellShape,
                                            )
                                            .testTag("${boxTagPrefix}_$index")
                                            .semantics {
                                                contentDescription = if (isFilled) {
                                                    "الخانة ${index + 1}: $char"
                                                } else {
                                                    "الخانة ${index + 1} فارغة"
                                                }
                                            },
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        if (isFilled) {
                                            Text(
                                                text = char,
                                                style = cellTextStyle.copy(
                                                    fontWeight = FontWeight.Bold,
                                                    textDirection = TextDirection.Ltr,
                                                ),
                                                color = if (visualColors != null) {
                                                    if (hasError) visualColors.errorTextColor else visualColors.textColor
                                                } else {
                                                    if (hasError) ext.onErrorContainer else ext.navyHeading
                                                },
                                                maxLines = 1,
                                                softWrap = false,
                                                overflow = TextOverflow.Clip,
                                                textAlign = TextAlign.Center,
                                            )
                                        } else if (isActiveSlot) {
                                            Box(
                                                modifier = Modifier
                                                    .width(2.dp)
                                                    .height(22.dp)
                                                    .clip(RoundedCornerShape(1.dp))
                                                    .background(visualColors?.cursorColor ?: MaterialTheme.colorScheme.primary),
                                            )
                                        }
                                    }
                                }
                            }
                            }
                        }
                    },
                )
            }
        }

        if (!displayError.isNullOrBlank()) {
            Spacer(Modifier.height(10.dp))
            Text(
                text = displayError,
                style = MaterialTheme.typography.bodySmall,
                color = visualColors?.errorTextColor ?: ext.error,
                textAlign = if (label != null) TextAlign.Start else TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("${containerTag}_error"),
            )
        } else if (hasSuccess && !successMessage.isNullOrBlank()) {
            Spacer(Modifier.height(10.dp))
            Text(
                text = successMessage,
                style = MaterialTheme.typography.bodySmall,
                color = visualColors?.successTextColor ?: ext.success,
                textAlign = if (label != null) TextAlign.Start else TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("${containerTag}_success"),
            )
        } else if (!helperText.isNullOrBlank()) {
            Spacer(Modifier.height(6.dp))
            Text(
                text = helperText,
                style = MaterialTheme.typography.bodySmall,
                color = visualColors?.helperTextColor ?: MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = if (label != null) TextAlign.Start else TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
        }

        if (showConfirmButton) {
            Spacer(Modifier.height(24.dp))
            if (confirmButtonContent != null) {
                confirmButtonContent(confirmButtonText, ::triggerManualConfirm, isLoading, canConfirm, confirmButtonTag)
            } else {
                MadarPrimaryButton(
                    text = confirmButtonText,
                    onClick = ::triggerManualConfirm,
                    isLoading = isLoading,
                    enabled = canConfirm,
                    modifier = Modifier.defaultMinSize(minHeight = 56.dp),
                    tag = confirmButtonTag,
                )
            }
        }

        if (showResend && onResendClick != null) {
            Spacer(Modifier.height(20.dp))
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                if (secondsRemaining > 0) {
                    val minutes = secondsRemaining / 60
                    val secs = secondsRemaining % 60
                    val formattedTime = String.format(Locale.US, "%d:%02d", minutes, secs)
                    Text(
                        text = "إعادة إرسال الرمز خلال $formattedTime",
                        style = MaterialTheme.typography.bodyMedium,
                        color = visualColors?.timerColor ?: MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.testTag("${containerTag}_timer"),
                    )
                } else {
                    val handleResend = {
                        restartResendCountdown()
                        onResendClick()
                    }
                    if (resendButtonContent != null) {
                        resendButtonContent("إعادة الإرسال", !isLoading && enabled, handleResend, resendButtonTag)
                    } else {
                        MadarTextButton(
                            text = "إعادة الإرسال",
                            enabled = !isLoading && enabled,
                            onClick = handleResend,
                            tag = resendButtonTag,
                        )
                    }
                }
            }
        }
    }

    if (autoFocus && enabled) {
        LaunchedEffect(Unit) {
            runCatching { focusRequester.requestFocus() }
        }
    }
}
