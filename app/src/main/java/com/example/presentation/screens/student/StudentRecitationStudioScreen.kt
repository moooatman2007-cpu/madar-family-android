package com.example.presentation.screens.student

import android.Manifest
import android.content.pm.PackageManager
import android.provider.OpenableColumns
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.core.audio.RecitationAudioPlayer
import com.example.core.audio.RecitationMediaRecorder
import com.example.core.audio.RecordedAudioMetadata
import com.example.core.audio.formatDurationMmSs
import com.example.core.audio.formatFileSizeReadable
import com.example.core.audio.readAudioDurationSeconds
import com.example.core.components.MadarBadge
import com.example.core.components.MadarBadgeTone
import com.example.core.components.MadarCard
import com.example.core.components.MadarEmptyState
import com.example.presentation.screens.student.cosmic.CosmicBackground
import com.example.presentation.screens.student.cosmic.StudentCosmicTheme
import com.example.core.components.MadarInfoDialog
import com.example.core.components.MadarOutlinedButton
import com.example.core.components.MadarPrimaryButton
import com.example.core.designsystem.MadarThemeTokens
import com.example.core.util.OnlineAttemptPersistence
import com.example.core.util.PersistedRecitationDraft
import com.example.domain.model.OnlineRecitation
import com.example.domain.model.OnlineRecitationStartResult
import com.example.domain.model.OnlineRecitationStatus
import com.example.domain.model.OnlineRecitationValidation
import com.example.domain.model.ScreenUiState
import com.example.presentation.state.StudentDashboardUiState
import kotlinx.coroutines.delay
import java.io.File

private enum class StudioPhase {
    IDLE,
    RECORDING,
    PAUSED,
    READY_TO_SUBMIT,
}

/**
 * Full-screen Online Recitation recording studio.
 *
 * - Supports live AAC/M4A recording (up to 15 min / 25 MiB) with pause/resume, live waveform,
 *   local playback preview with seek, delete & re-record before submit, and optional SAF audio picker.
 * - Handles RECORD_AUDIO runtime permission cleanly with rationale & denied UI state.
 * - Persists uncommitted audio & server attempt metadata in app-private storage so network loss
 *   never discards the student's recording. Deletes local audio ONLY after server RPC confirmation.
 */
@Composable
fun StudentRecitationStudioScreen(
    targetId: String,
    uiState: StudentDashboardUiState,
    onStartRecitationAttempt: (OnlineRecitation, String, (OnlineRecitationStartResult) -> Unit) -> Unit,
    onSubmitRecitation: (
        attemptId: String,
        storagePrefix: String,
        audioFile: File,
        fileName: String,
        mimeType: String,
        durationSeconds: Int,
        studentNote: String,
        onConfirmed: () -> Unit,
    ) -> Unit,
    onDismissNotice: () -> Unit,
    onClearSessionState: () -> Unit,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val ext = MadarThemeTokens.colors
    val studentId = uiState.boundStudentId
    val recitation = (uiState.onlineRecitations as? ScreenUiState.Success)
        ?.data?.firstOrNull { it.targetId == targetId }

    val recorder = remember { RecitationMediaRecorder(context) }
    val player = remember { RecitationAudioPlayer() }

    var hasMicPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED,
        )
    }
    var micPermissionDenied by remember { mutableStateOf(false) }

    val persistedDraft = remember(studentId, targetId) {
        if (studentId.isNotBlank()) {
            OnlineAttemptPersistence.loadRecitationDraft(context, studentId, targetId)
        } else null
    }

    var studioPhase by remember {
        mutableStateOf(
            if (persistedDraft?.localAudioPath != null) StudioPhase.READY_TO_SUBMIT else StudioPhase.IDLE,
        )
    }
    var elapsedSeconds by remember { mutableIntStateOf(persistedDraft?.durationSeconds ?: 0) }
    var studentNote by remember { mutableStateOf(persistedDraft?.studentNote.orEmpty()) }
    var recordedAudio by remember {
        mutableStateOf(
            persistedDraft?.localAudioPath?.let { path ->
                val f = File(path)
                if (f.exists() && f.length() > 0L) {
                    RecordedAudioMetadata(
                        file = f,
                        fileName = persistedDraft.originalFileName ?: OnlineRecitationValidation.RECORDING_FILE_NAME,
                        mimeType = persistedDraft.mimeType ?: OnlineRecitationValidation.RECORDING_MIME_TYPE,
                        byteSize = f.length(),
                        durationSeconds = persistedDraft.durationSeconds.coerceAtLeast(1),
                    )
                } else null
            },
        )
    }
    var activeAttemptId by remember { mutableStateOf(persistedDraft?.attemptId) }
    var activeStoragePrefix by remember { mutableStateOf(persistedDraft?.storagePrefix) }
    var isPreviewPlaying by remember { mutableStateOf(false) }
    var previewPositionMs by remember { mutableIntStateOf(0) }
    var previewDurationMs by remember { mutableIntStateOf(0) }
    var localError by remember { mutableStateOf<String?>(null) }
    var showDiscardConfirm by remember { mutableStateOf(false) }
    var showLeaveConfirm by remember { mutableStateOf(false) }
    var confirmedSuccessDialog by remember { mutableStateOf(false) }

    val waveformLevels = remember { mutableStateListOf<Float>().apply { repeat(28) { add(0.10f) } } }

    // Synchronize attempt details returned from ViewModel
    LaunchedEffect(uiState.activeRecitationAttempt) {
        val started = uiState.activeRecitationAttempt ?: return@LaunchedEffect
        if (started.attemptId.isNotBlank() && started.storagePrefix.isNotBlank()) {
            activeAttemptId = started.attemptId
            activeStoragePrefix = started.storagePrefix
            if (studentId.isNotBlank() && recitation != null) {
                val idem = persistedDraft?.idempotencyKey
                    ?: OnlineAttemptPersistence.getOrCreateRecitationIdempotencyKey(
                        context, studentId, targetId, recitation.attemptsCount,
                    )
                OnlineAttemptPersistence.saveRecitationDraft(
                    context,
                    studentId,
                    targetId,
                    PersistedRecitationDraft(
                        idempotencyKey = idem,
                        attemptId = started.attemptId,
                        storagePrefix = started.storagePrefix,
                        localAudioPath = recordedAudio?.file?.absolutePath,
                        originalFileName = recordedAudio?.fileName,
                        mimeType = recordedAudio?.mimeType,
                        durationSeconds = recordedAudio?.durationSeconds ?: elapsedSeconds,
                        studentNote = studentNote,
                    ),
                )
            }
        }
    }

    // Live timer & waveform sampler while recording
    LaunchedEffect(studioPhase) {
        if (studioPhase == StudioPhase.RECORDING) {
            var tickAccumMs = 0L
            while (studioPhase == StudioPhase.RECORDING) {
                val amp = recorder.readNormalizedAmplitude()
                if (waveformLevels.size >= 28) waveformLevels.removeAt(0)
                waveformLevels.add(amp)
                delay(120L)
                tickAccumMs += 120L
                if (tickAccumMs >= 1_000L) {
                    elapsedSeconds += 1
                    tickAccumMs -= 1_000L
                    if (elapsedSeconds >= OnlineRecitationValidation.MAX_DURATION_SECONDS) {
                        val meta = recorder.stopAndKeepFile(elapsedSeconds)
                        if (meta != null) {
                            recordedAudio = meta
                            studioPhase = StudioPhase.READY_TO_SUBMIT
                            localError = "تم الوصول إلى الحد الأقصى للتسجيل (15 دقيقة) وحُفظ التسجيل تلقائياً للمراجعة والإرسال."
                        }
                        break
                    }
                }
            }
        }
    }

    // Track preview playback slider
    LaunchedEffect(isPreviewPlaying) {
        while (isPreviewPlaying) {
            previewPositionMs = player.currentPositionMillis
            val dur = player.durationMillis
            if (dur > 0) previewDurationMs = dur
            if (!player.isPlaying) {
                isPreviewPlaying = false
                previewPositionMs = 0
                break
            }
            delay(200L)
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            // Stop and release hardware cleanly without deleting uncommitted saved recordings.
            if (recorder.isRecording || recorder.isPaused) {
                recorder.release(deleteFile = false)
            }
            player.release()
        }
    }

    val persistCurrentDraft: (RecordedAudioMetadata?) -> Unit = { audio ->
        if (studentId.isNotBlank() && recitation != null) {
            val idem = persistedDraft?.idempotencyKey
                ?: OnlineAttemptPersistence.getOrCreateRecitationIdempotencyKey(
                    context, studentId, targetId, recitation.attemptsCount,
                )
            OnlineAttemptPersistence.saveRecitationDraft(
                context,
                studentId,
                targetId,
                PersistedRecitationDraft(
                    idempotencyKey = idem,
                    attemptId = activeAttemptId,
                    storagePrefix = activeStoragePrefix,
                    localAudioPath = audio?.file?.absolutePath,
                    originalFileName = audio?.fileName,
                    mimeType = audio?.mimeType,
                    durationSeconds = audio?.durationSeconds ?: elapsedSeconds,
                    studentNote = studentNote,
                ),
            )
        }
    }

    val startRecordingInternal: () -> Unit = {
        if (studentId.isBlank()) {
            localError = "تعذر التحقق من حساب الطالب. حدّث الصفحة وحاول مرة أخرى."
        } else {
            runCatching {
                player.release()
                isPreviewPlaying = false
                elapsedSeconds = 0
                waveformLevels.clear()
                repeat(28) { waveformLevels.add(0.10f) }
                recorder.start(
                    studentId = studentId,
                    targetId = targetId,
                    onLimitReached = {
                        val saved = recorder.stopAndKeepFile(elapsedSeconds)
                        if (saved != null) {
                            recordedAudio = saved
                            persistCurrentDraft(saved)
                            studioPhase = StudioPhase.READY_TO_SUBMIT
                            localError = "وصل التسجيل للحد الأقصى (15 دقيقة أو 25 ميجابايت) وتم حفظه للمراجعة والرفع."
                        }
                    },
                )
                studioPhase = StudioPhase.RECORDING
            }.onFailure { err ->
                localError = err.message ?: "تعذر تشغيل الميكروفون. تأكد من عدم استخدامه في تطبيق آخر."
                studioPhase = StudioPhase.IDLE
            }
        }
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        hasMicPermission = granted
        micPermissionDenied = !granted
        if (granted) {
            startRecordingInternal()
        }
    }

    val audioFilePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        runCatching {
            val resolver = context.contentResolver
            val rawMime = resolver.getType(uri)
            val normalizedMime = OnlineRecitationValidation.normalizeMimeType(rawMime)
            require(OnlineRecitationValidation.isMimeTypeAllowed(normalizedMime)) {
                "صيغة الملف غير مدعومة. اختر ملف M4A أو MP4 أو AAC أو MP3 أو OGG أو WEBM."
            }
            val displayName = resolver.query(
                uri,
                arrayOf(OpenableColumns.DISPLAY_NAME),
                null,
                null,
                null,
            )?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            } ?: "recitation-audio.m4a"

            val safeExt = displayName.substringAfterLast('.', "m4a").lowercase().take(6)
            val destFile = File(
                OnlineAttemptPersistence.pendingAudioDirectory(context),
                "picked_${System.currentTimeMillis()}.$safeExt",
            )
            var totalBytes = 0L
            resolver.openInputStream(uri)?.use { input ->
                destFile.outputStream().use { output ->
                    val buffer = ByteArray(16_384)
                    while (true) {
                        val read = input.read(buffer)
                        if (read < 0) break
                        totalBytes += read
                        if (totalBytes > OnlineRecitationValidation.MAX_FILE_BYTES) {
                            destFile.delete()
                            error("حجم الملف يتجاوز الحد الأقصى المسموح (25 ميجابايت).")
                        }
                        output.write(buffer, 0, read)
                    }
                }
            } ?: error("تعذر قراءة الملف الصوتي المختار.")

            val durationSec = readAudioDurationSeconds(destFile)
            val validationError = OnlineRecitationValidation.validateAudio(
                mimeType = normalizedMime,
                byteSize = destFile.length(),
                durationSeconds = durationSec,
            )
            if (validationError != null) {
                destFile.delete()
                error(validationError)
            }
            RecordedAudioMetadata(
                file = destFile,
                fileName = displayName,
                mimeType = normalizedMime,
                byteSize = destFile.length(),
                durationSeconds = durationSec.coerceAtLeast(1),
            )
        }.onSuccess { picked ->
            player.release()
            isPreviewPlaying = false
            recordedAudio?.file?.let { prev -> if (prev.exists()) runCatching { prev.delete() } }
            recordedAudio = picked
            elapsedSeconds = picked.durationSeconds
            studioPhase = StudioPhase.READY_TO_SUBMIT
            persistCurrentDraft(picked)
        }.onFailure { err ->
            localError = err.message ?: "تعذر استيراد الملف الصوتي."
        }
    }

    val performUpload: (String, String, RecordedAudioMetadata) -> Unit = { attId, prefix, audio ->
        onSubmitRecitation(
            attId,
            prefix,
            audio.file,
            audio.fileName,
            audio.mimeType,
            audio.durationSeconds,
            studentNote,
        ) {
            // ONLY runs after server RPC confirms submission succeeded.
            if (studentId.isNotBlank() && recitation != null) {
                OnlineAttemptPersistence.clearRecitationDraft(
                    context = context,
                    studentId = studentId,
                    targetId = targetId,
                    deleteLocalAudio = true,
                )
                OnlineAttemptPersistence.clearIdempotencyKeyForRecitation(
                    context = context,
                    studentId = studentId,
                    targetId = targetId,
                    attemptsCount = recitation.attemptsCount,
                )
            }
            recordedAudio = null
            activeAttemptId = null
            activeStoragePrefix = null
            studioPhase = StudioPhase.IDLE
            elapsedSeconds = 0
            confirmedSuccessDialog = true
        }
    }

    val handleSubmitTapped: () -> Unit = {
        val currentRec = recitation
        val audio = recordedAudio
        if (currentRec == null || audio == null) {
            localError = "سجّل أو اختر ملفاً صوتياً أولاً."
        } else {
            val validationError = OnlineRecitationValidation.validateAudio(
                mimeType = audio.mimeType,
                byteSize = audio.byteSize,
                durationSeconds = audio.durationSeconds,
            )
            if (validationError != null) {
                localError = validationError
            } else {
                persistCurrentDraft(audio)
                val existingAttempt = activeAttemptId
                val existingPrefix = activeStoragePrefix
                if (!existingAttempt.isNullOrBlank() && !existingPrefix.isNullOrBlank()) {
                    performUpload(existingAttempt, existingPrefix, audio)
                } else {
                    val idem = persistedDraft?.idempotencyKey
                        ?: if (studentId.isNotBlank()) {
                            OnlineAttemptPersistence.getOrCreateRecitationIdempotencyKey(
                                context, studentId, targetId, currentRec.attemptsCount,
                            )
                        } else {
                            java.util.UUID.randomUUID().toString()
                        }
                    onStartRecitationAttempt(currentRec, idem) { startResult ->
                        activeAttemptId = startResult.attemptId
                        activeStoragePrefix = startResult.storagePrefix
                        persistCurrentDraft(audio)
                        performUpload(startResult.attemptId, startResult.storagePrefix, audio)
                    }
                }
            }
        }
    }

    BackHandler {
        when {
            studioPhase == StudioPhase.RECORDING || studioPhase == StudioPhase.PAUSED -> showLeaveConfirm = true
            uiState.isUploadingOnlineRecitation -> Unit // wait for active upload request
            else -> {
                onClearSessionState()
                onBack()
            }
        }
    }

    val isEditable = recitation != null &&
        recitation.effectiveStatus != OnlineRecitationStatus.RECORDED &&
        recitation.effectiveStatus != OnlineRecitationStatus.APPROVED

    StudentCosmicTheme {
        CosmicBackground(modifier = Modifier.fillMaxSize()) {
            Scaffold(
                containerColor = Color.Transparent,
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .testTag("student_recitation_studio_screen"),
        topBar = {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 2.dp,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    IconButton(
                        onClick = {
                            if (studioPhase == StudioPhase.RECORDING || studioPhase == StudioPhase.PAUSED) {
                                showLeaveConfirm = true
                            } else if (!uiState.isUploadingOnlineRecitation) {
                                onClearSessionState()
                                onBack()
                            }
                        },
                        modifier = Modifier.testTag("recitation_studio_close_btn"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "إغلاق الاستوديو",
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = recitation?.title ?: "استوديو التسميع",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = ext.navyHeading,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        val meta = listOf(
                            recitation?.teacherName.orEmpty(),
                            recitation?.subjectName.orEmpty(),
                        ).filter { it.isNotBlank() }.joinToString(" • ")
                        if (meta.isNotBlank()) {
                            Text(
                                text = meta,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    recitation?.let {
                        MadarBadge(
                            text = it.effectiveStatus.labelAr,
                            tone = when (it.effectiveStatus) {
                                OnlineRecitationStatus.APPROVED -> MadarBadgeTone.POSITIVE
                                OnlineRecitationStatus.RECORDED -> MadarBadgeTone.WARNING
                                OnlineRecitationStatus.VOID -> MadarBadgeTone.DANGER
                                else -> MadarBadgeTone.NAVY
                            },
                        )
                    }
                }
            }
        },
    ) { padding ->
        if (recitation == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(16.dp),
                contentAlignment = Alignment.Center,
            ) {
                MadarEmptyState(
                    title = "مهمة التسميع غير متاحة",
                    description = "تعذر العثور على هذه المهمة. عد لقائمة التسميع وحدّث البيانات.",
                    actionLabel = "العودة",
                    onActionClick = {
                        onClearSessionState()
                        onBack()
                    },
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                // Content reference card
                item(key = "recitation_info_card") {
                    MadarCard(accentStripColor = MaterialTheme.colorScheme.secondary) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.MenuBook,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = recitation.contentReference.ifBlank { "المقرر المحدد من المعلم" },
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = ext.navyHeading,
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "الدرجة النهائية: ${formatExamNum(recitation.maxScore)} • المحاولات: ${recitation.attemptsCount} / ${recitation.maxAttempts} • الحد الأقصى: 15 دقيقة / 25 م.ب",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                // Approved score/note card (STRICTLY ONLY when APPROVED)
                if (recitation.effectiveStatus == OnlineRecitationStatus.APPROVED && recitation.visibleScore != null) {
                    item(key = "studio_approved_result") {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("studio_approved_result_card"),
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.CheckCircle,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.secondary,
                                    )
                                    Text(
                                        text = "تم اعتماد التسميع: ${formatExamNum(recitation.visibleScore!!)} / ${formatExamNum(recitation.maxScore)}",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.secondary,
                                    )
                                }
                                recitation.visibleTeacherNote?.let { note ->
                                    Text(
                                        text = "ملاحظة المعلم: $note",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    )
                                }
                            }
                        }
                    }
                } else if (recitation.effectiveStatus == OnlineRecitationStatus.RECORDED) {
                    item(key = "studio_waiting_review") {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.tertiaryContainer,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = "تم رفع التسميع وتسليمه للخادم. ستظهر الدرجة وملاحظة المعلم بعد المراجعة والاعتماد.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onTertiaryContainer,
                                modifier = Modifier.padding(14.dp),
                            )
                        }
                    }
                }

                // Mic permission denied state
                if (isEditable && micPermissionDenied && !hasMicPermission) {
                    item(key = "mic_permission_denied_card") {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.errorContainer,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.35f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("recitation_mic_permission_denied"),
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.MicOff,
                                    contentDescription = "صلاحية الميكروفون مرفوضة",
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(32.dp),
                                )
                                Text(
                                    text = "يلزم السماح باستخدام الميكروفون",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    textAlign = TextAlign.Center,
                                )
                                Text(
                                    text = "لا يمكن تسجيل التسميع الصوتي بدون إذن الميكروفون. يمكنك منح الإذن الآن أو اختيار ملف صوتي محفوظ على جهازك.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    textAlign = TextAlign.Center,
                                )
                                MadarPrimaryButton(
                                    text = "طلب إذن الميكروفون",
                                    onClick = { micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO) },
                                    modifier = Modifier.testTag("recitation_request_mic_btn"),
                                )
                            }
                        }
                    }
                }

                // Main recording studio deck
                if (isEditable) {
                    item(key = "studio_recorder_deck") {
                        Surface(
                            shape = RoundedCornerShape(26.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, ext.hairlineStrong),
                            shadowElevation = 3.dp,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(20.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(16.dp),
                            ) {
                                // Timer display
                                Text(
                                    text = formatDurationMmSs(elapsedSeconds),
                                    style = MaterialTheme.typography.displaySmall,
                                    fontWeight = FontWeight.Bold,
                                    color = when (studioPhase) {
                                        StudioPhase.RECORDING -> MaterialTheme.colorScheme.error
                                        StudioPhase.PAUSED -> MaterialTheme.colorScheme.tertiary
                                        else -> ext.navyHeading
                                    },
                                    modifier = Modifier.testTag("recitation_studio_timer"),
                                )
                                Text(
                                    text = when (studioPhase) {
                                        StudioPhase.IDLE -> "اضغط زر الميكروفون لبدء التسجيل"
                                        StudioPhase.RECORDING -> "جارٍ التسجيل الصوتي..."
                                        StudioPhase.PAUSED -> "التسجيل متوقف مؤقتاً"
                                        StudioPhase.READY_TO_SUBMIT -> "التسجيل جاهز للمعاينة والإرسال"
                                    } + " • الحد الأقصى 15:00",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center,
                                )

                                // Waveform visualizer
                                WaveformVisualizer(
                                    levels = waveformLevels,
                                    active = studioPhase == StudioPhase.RECORDING,
                                    barColor = when (studioPhase) {
                                        StudioPhase.RECORDING -> MaterialTheme.colorScheme.secondary
                                        StudioPhase.PAUSED -> MaterialTheme.colorScheme.tertiary
                                        else -> MaterialTheme.colorScheme.outlineVariant
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(64.dp),
                                )

                                // Recording control row
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(20.dp),
                                ) {
                                    when (studioPhase) {
                                        StudioPhase.IDLE -> {
                                            BigRecordButton(
                                                onClick = {
                                                    if (hasMicPermission) {
                                                        startRecordingInternal()
                                                    } else {
                                                        micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                                    }
                                                },
                                            )
                                        }
                                        StudioPhase.RECORDING, StudioPhase.PAUSED -> {
                                            FilledTonalIconButton(
                                                onClick = {
                                                    runCatching {
                                                        if (studioPhase == StudioPhase.RECORDING) {
                                                            recorder.pause()
                                                            studioPhase = StudioPhase.PAUSED
                                                        } else {
                                                            recorder.resume()
                                                            studioPhase = StudioPhase.RECORDING
                                                        }
                                                    }.onFailure {
                                                        localError = "تعذر تغيير حالة التسجيل مؤقتاً."
                                                    }
                                                },
                                                modifier = Modifier
                                                    .size(56.dp)
                                                    .testTag("recitation_pause_resume_btn"),
                                            ) {
                                                Icon(
                                                    imageVector = if (studioPhase == StudioPhase.RECORDING) {
                                                        Icons.Rounded.Pause
                                                    } else {
                                                        Icons.Rounded.PlayArrow
                                                    },
                                                    contentDescription = if (studioPhase == StudioPhase.RECORDING) {
                                                        "إيقاف مؤقت"
                                                    } else {
                                                        "استئناف التسجيل"
                                                    },
                                                    modifier = Modifier.size(28.dp),
                                                )
                                            }
                                            Surface(
                                                onClick = {
                                                    val saved = recorder.stopAndKeepFile(elapsedSeconds)
                                                    if (saved != null) {
                                                        recordedAudio = saved
                                                        elapsedSeconds = saved.durationSeconds
                                                        studioPhase = StudioPhase.READY_TO_SUBMIT
                                                        persistCurrentDraft(saved)
                                                    } else {
                                                        localError = "التسجيل قصير جداً أو لم يُحفظ بشكل صحيح. جرّب مرة أخرى."
                                                        studioPhase = StudioPhase.IDLE
                                                    }
                                                },
                                                shape = CircleShape,
                                                color = MaterialTheme.colorScheme.error,
                                                shadowElevation = 4.dp,
                                                modifier = Modifier
                                                    .size(72.dp)
                                                    .testTag("recitation_stop_btn"),
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.Stop,
                                                        contentDescription = "إيقاف وإنهاء التسجيل",
                                                        tint = Color.White,
                                                        modifier = Modifier.size(34.dp),
                                                    )
                                                }
                                            }
                                        }
                                        StudioPhase.READY_TO_SUBMIT -> {
                                            OutlinedButton(
                                                onClick = { showDiscardConfirm = true },
                                                enabled = !uiState.isUploadingOnlineRecitation,
                                                colors = ButtonDefaults.outlinedButtonColors(
                                                    contentColor = MaterialTheme.colorScheme.error,
                                                ),
                                                modifier = Modifier.testTag("recitation_delete_rerecord_btn"),
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.DeleteOutline,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(18.dp),
                                                )
                                                Spacer(Modifier.size(6.dp))
                                                Text("حذف وإعادة التسجيل")
                                            }
                                        }
                                    }
                                }

                                // Optional SAF Audio File Picker
                                if (studioPhase == StudioPhase.IDLE || studioPhase == StudioPhase.READY_TO_SUBMIT) {
                                    MadarOutlinedButton(
                                        text = "أو اختر ملفاً صوتياً من جهازك",
                                        onClick = { audioFilePicker.launch(arrayOf("audio/*")) },
                                        leadingIcon = Icons.Rounded.AudioFile,
                                        enabled = !uiState.isUploadingOnlineRecitation,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("recitation_pick_audio_btn"),
                                    )
                                }
                            }
                        }
                    }

                    // Preview & Metadata card when audio is ready
                    recordedAudio?.let { audio ->
                        item(key = "studio_preview_card") {
                            MadarCard(
                                accentStripColor = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.testTag("recitation_preview_card"),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "معاينة التسجيل قبل التسليم",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = ext.navyHeading,
                                        )
                                        Text(
                                            text = "${audio.fileName} • ${formatDurationMmSs(audio.durationSeconds)} • ${formatFileSizeReadable(audio.byteSize)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    FilledTonalIconButton(
                                        onClick = {
                                            player.togglePlay(
                                                file = audio.file,
                                                onPrepared = { dur ->
                                                    previewDurationMs = dur
                                                    isPreviewPlaying = true
                                                },
                                                onCompletion = {
                                                    isPreviewPlaying = false
                                                    previewPositionMs = 0
                                                },
                                                onError = { msg -> localError = msg },
                                            )
                                            isPreviewPlaying = player.isPlaying
                                        },
                                        modifier = Modifier
                                            .size(48.dp)
                                            .testTag("recitation_preview_play_btn"),
                                    ) {
                                        Icon(
                                            imageVector = if (isPreviewPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                            contentDescription = if (isPreviewPlaying) "إيقاف المعاينة" else "تشغيل المعاينة",
                                        )
                                    }
                                }
                                val totalMs = (previewDurationMs.takeIf { it > 0 } ?: (audio.durationSeconds * 1000)).coerceAtLeast(1)
                                Slider(
                                    value = previewPositionMs.coerceIn(0, totalMs).toFloat() / totalMs.toFloat(),
                                    onValueChange = { fraction ->
                                        val targetMs = (fraction * totalMs).toInt()
                                        previewPositionMs = targetMs
                                        player.seekTo(targetMs)
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }

                        // Student note & Upload button
                        item(key = "studio_note_and_submit") {
                            MadarCard {
                                OutlinedTextField(
                                    value = studentNote,
                                    onValueChange = {
                                        studentNote = it.take(400)
                                        persistCurrentDraft(recordedAudio)
                                    },
                                    label = { Text("ملاحظة اختيارية للمعلم") },
                                    placeholder = { Text("مثال: أعدت الآية الثالثة للتأكد من التجويد") },
                                    enabled = !uiState.isUploadingOnlineRecitation,
                                    minLines = 2,
                                    maxLines = 4,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("recitation_student_note_input"),
                                )
                                Spacer(Modifier.height(14.dp))
                                if (uiState.isUploadingOnlineRecitation || uiState.isStartingOnlineRecitation) {
                                    Column(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        LinearProgressIndicator(
                                            progress = { uiState.recitationUploadProgress.coerceIn(0.05f, 1f) },
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(8.dp)
                                                .clip(RoundedCornerShape(999.dp))
                                                .testTag("recitation_upload_progress"),
                                        )
                                        Text(
                                            text = uiState.recitationNotice
                                                ?: "جارٍ تجهيز ورفع التسجيل بأمان إلى الخادم...",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.primary,
                                        )
                                    }
                                } else {
                                    MadarPrimaryButton(
                                        text = "رفع وتسليم التسميع الآن",
                                        onClick = handleSubmitTapped,
                                        leadingIcon = Icons.Rounded.Upload,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("recitation_submit_btn"),
                                    )
                                    Spacer(Modifier.height(6.dp))
                                    Text(
                                        text = "يُحفظ تسجيلك على جهازك ولن يُحذف إلا بعد تأكيد الخادم استلامه بنجاح.",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showDiscardConfirm) {
        AlertDialog(
            onDismissRequest = { showDiscardConfirm = false },
            title = { Text("حذف التسجيل الحالي؟") },
            text = { Text("سيتم حذف هذا التسجيل غير المسلّم من الجهاز لتبدأ تسجيلاً جديداً.") },
            confirmButton = {
                Button(
                    onClick = {
                        showDiscardConfirm = false
                        player.release()
                        isPreviewPlaying = false
                        recordedAudio?.file?.let { runCatching { it.delete() } }
                        recordedAudio = null
                        elapsedSeconds = 0
                        studioPhase = StudioPhase.IDLE
                        if (studentId.isNotBlank()) {
                            OnlineAttemptPersistence.clearRecitationDraft(
                                context, studentId, targetId, deleteLocalAudio = true,
                            )
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                ) {
                    Text("حذف وإعادة")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDiscardConfirm = false }) { Text("إلغاء") }
            },
        )
    }

    if (showLeaveConfirm) {
        AlertDialog(
            onDismissRequest = { showLeaveConfirm = false },
            title = { Text("إيقاف التسجيل والخروج؟") },
            text = { Text("سيتم إيقاف التسجيل الحالي وحفظ ما سُجّل محلياً حتى تعود إليه.") },
            confirmButton = {
                OutlinedButton(
                    onClick = {
                        showLeaveConfirm = false
                        val saved = recorder.stopAndKeepFile(elapsedSeconds)
                        if (saved != null) persistCurrentDraft(saved)
                        onClearSessionState()
                        onBack()
                    },
                ) {
                    Text("حفظ وخروج")
                }
            },
            dismissButton = {
                Button(onClick = { showLeaveConfirm = false }) { Text("متابعة التسجيل") }
            },
        )
    }

    if (confirmedSuccessDialog) {
        MadarInfoDialog(
            title = "تم تأكيد التسليم",
            message = uiState.recitationSuccessMessage
                ?: "تم رفع التسجيل الصوتي وتأكيد تسليمه من الخادم بنجاح.",
            onDismiss = {
                confirmedSuccessDialog = false
                onDismissNotice()
                onBack()
            },
        )
    }

            (localError ?: uiState.onlineRecitationError)?.let { err ->
                MadarInfoDialog(
                    title = "تنبيه الاستوديو",
                    message = err,
                    onDismiss = {
                        localError = null
                        onDismissNotice()
                    },
                )
            }
        }
    }
}

@Composable
private fun BigRecordButton(onClick: () -> Unit) {
    val secondary = MaterialTheme.colorScheme.secondary
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = secondary,
        shadowElevation = 6.dp,
        modifier = Modifier
            .size(84.dp)
            .shadow(elevation = 4.dp, shape = CircleShape, clip = false)
            .testTag("recitation_record_btn"),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = Icons.Rounded.Mic,
                contentDescription = "بدء تسجيل التسميع",
                tint = Color.White,
                modifier = Modifier.size(38.dp),
            )
        }
    }
}

@Composable
private fun WaveformVisualizer(
    levels: List<Float>,
    active: Boolean,
    barColor: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val count = levels.size.coerceAtLeast(1)
        val gap = 4.dp.toPx()
        val barWidth = ((size.width - gap * (count - 1)) / count).coerceAtLeast(2.dp.toPx())
        val centerY = size.height / 2f
        val maxBarHeight = size.height * 0.90f

        levels.forEachIndexed { idx, level ->
            val clamped = if (active) level.coerceIn(0.10f, 1f) else 0.14f
            val h = maxBarHeight * clamped
            val x = idx * (barWidth + gap)
            drawRoundRect(
                color = barColor.copy(alpha = if (active) 0.45f + clamped * 0.55f else 0.35f),
                topLeft = Offset(x, centerY - h / 2f),
                size = Size(barWidth, h),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f),
            )
        }
    }
}
