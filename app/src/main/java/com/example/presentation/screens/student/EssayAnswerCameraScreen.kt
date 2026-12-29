package com.example.presentation.screens.student

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CropFree
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FlashOff
import androidx.compose.material.icons.rounded.FlashOn
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.mlkit.vision.documentscanner.GmsDocumentScannerOptions
import com.google.mlkit.vision.documentscanner.GmsDocumentScanning
import com.google.mlkit.vision.documentscanner.GmsDocumentScanningResult
import com.example.core.camera.EssayAnswerImageCompressor
import com.example.core.camera.EssayDocumentScannerPageLimit
import com.example.data.ExamV2PhotoStorageBridge
import com.example.domain.model.EssayAnswerPage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Full-screen in-app CameraX capture flow strictly scoped to a single ESSAY [questionId].
 *
 * - Never launches an external camera app.
 * - Requests `CAMERA` runtime permission gracefully with rationale & denied fallback.
 * - Compresses every page into app-private storage (`filesDir/exam_answers/<studentId>/<attemptId>/<questionId>/`).
 * - Supports capturing multiple ordered pages per question before returning them to the session screen.
 */
@Composable
fun EssayAnswerCameraScreen(
    studentId: String,
    attemptId: String,
    questionId: String,
    questionNumber: Int,
    existingPagesCount: Int,
    existingAttemptPagesCount: Int,
    existingMaxPageOrder: Int,
    onPagesConfirmed: (List<EssayAnswerPage>) -> Unit,
    onDismiss: () -> Unit,
    onPageCapturedImmediately: suspend (EssayAnswerPage) -> Result<EssayAnswerPage> = { Result.success(it) },
    onPageDeletedImmediately: (EssayAnswerPage) -> Unit = {},
) {
    BackHandler(onBack = onDismiss)

    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()

    var hasPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED,
        )
    }
    var permissionRequested by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        hasPermission = granted
        permissionRequested = true
    }

    LaunchedEffect(Unit) {
        if (!hasPermission && !permissionRequested) {
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    var flashMode by remember { mutableIntStateOf(ImageCapture.FLASH_MODE_OFF) }
    var isCapturing by remember { mutableStateOf(false) }
    var captureError by remember { mutableStateOf<String?>(null) }
    val capturedPages = remember { mutableStateListOf<EssayAnswerPage>() }
    // Capture a stable base snapshot. The parent persists each page immediately and
    // recomposes with updated counts; counting both parent state and this local list
    // would otherwise double-count pages and skip page_order values.
    val baseExistingQuestionPagesCount = remember(attemptId, questionId) {
        existingPagesCount.coerceAtLeast(0)
    }
    val baseExistingAttemptPagesCount = remember(attemptId, questionId) {
        existingAttemptPagesCount.coerceAtLeast(baseExistingQuestionPagesCount)
    }
    val baseExistingMaxPageOrder = remember(attemptId, questionId) {
        existingMaxPageOrder.coerceAtLeast(0)
    }
    var imageCaptureRef by remember { mutableStateOf<ImageCapture?>(null) }
    var cameraProviderRef by remember { mutableStateOf<ProcessCameraProvider?>(null) }

    // ML Kit owns the full document-scanning UI (edge detection, perspective crop,
    // page review and optional gallery import). CameraX remains the fallback.
    val documentScannerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult(),
    ) { activityResult ->
        if (activityResult.resultCode == Activity.RESULT_OK) {
            val scanResult = GmsDocumentScanningResult.fromActivityResultIntent(activityResult.data)
            val imageUris = scanResult?.pages?.map { it.imageUri }.orEmpty()
            if (imageUris.isEmpty()) {
                captureError = "لم يتم استلام صفحات من الماسح. يمكنك التصوير بالكاميرا كبديل."
            } else {
                val remainingSlots = EssayDocumentScannerPageLimit.remainingSlots(baseExistingQuestionPagesCount, baseExistingAttemptPagesCount, capturedPages.size)
                val selectedUris = imageUris.take(remainingSlots)
                scope.launch {
                    isCapturing = true
                    for (uri in selectedUris) {
                        try {
                            val tempFile = withContext(Dispatchers.IO) {
                                copyScannerImageToTempFile(context, uri)
                            }
                            val nextOrder = EssayDocumentScannerPageLimit.nextPageOrder(baseExistingMaxPageOrder, capturedPages.map { it.pageOrder })
                            val compressed = withContext(Dispatchers.IO) {
                                EssayAnswerImageCompressor.compressCapturedFileToQuestionPage(
                                    context = context,
                                    sourceFile = tempFile,
                                    studentId = studentId,
                                    attemptId = attemptId,
                                    questionId = questionId,
                                    pageOrder = nextOrder,
                                    deleteSourceAfterSave = true,
                                )
                            }.getOrThrow()
                            val persisted = onPageCapturedImmediately(compressed).getOrThrow()
                            capturedPages.add(persisted)
                        } catch (error: Exception) {
                            captureError = error.message
                                ?: "تعذر حفظ إحدى صفحات المسح. يمكنك متابعة التصوير بالكاميرا."
                            break
                        }
                    }
                    if (imageUris.size > selectedUris.size) {
                        captureError = "تم بلوغ الحد المسموح لصفحات السؤال أو المحاولة؛ لم تتم إضافة الصفحات الزائدة."
                    }
                    isCapturing = false
                }
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            runCatching { cameraProviderRef?.unbindAll() }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .testTag("essay_camera_screen"),
    ) {
        if (!hasPermission) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.2f),
                    modifier = Modifier.size(72.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.CameraAlt,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(34.dp),
                        )
                    }
                }
                Spacer(Modifier.height(16.dp))
                Text(
                    text = "إذن الكاميرا مطلوب لتصوير الإجابة",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "يستخدم مدار الكاميرا داخل التطبيق لتصوير أوراق إجابتك وحفظها بأمان على جهازك حتى تأكيد الخادم.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.8f),
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(20.dp))
                Button(
                    onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) },
                    modifier = Modifier.testTag("essay_camera_grant_permission_btn"),
                ) {
                    Text("السماح بالكاميرا")
                }
                Spacer(Modifier.height(8.dp))
                Button(
                    onClick = onDismiss,
                    colors = ButtonDefaults.buttonColors(containerColor = Color.White.copy(alpha = 0.16f)),
                ) {
                    Text("العودة للسؤال", color = Color.White)
                }
            }
        } else {
            AndroidView(
                factory = { ctx ->
                    PreviewView(ctx).apply {
                        scaleType = PreviewView.ScaleType.FILL_CENTER
                        val providerFuture = ProcessCameraProvider.getInstance(ctx)
                        providerFuture.addListener(
                            {
                                runCatching {
                                    val provider = providerFuture.get()
                                    cameraProviderRef = provider
                                    val preview = Preview.Builder().build().also {
                                        it.surfaceProvider = surfaceProvider
                                    }
                                    val imageCapture = ImageCapture.Builder()
                                        .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                                        .setFlashMode(flashMode)
                                        .build()
                                    imageCaptureRef = imageCapture
                                    provider.unbindAll()
                                    provider.bindToLifecycle(
                                        lifecycleOwner,
                                        CameraSelector.DEFAULT_BACK_CAMERA,
                                        preview,
                                        imageCapture,
                                    )
                                }.onFailure { err ->
                                    captureError = err.message ?: "تعذر تشغيل الكاميرا على هذا الجهاز."
                                }
                            },
                            ContextCompat.getMainExecutor(ctx),
                        )
                    }
                },
                update = {
                    imageCaptureRef?.flashMode = flashMode
                },
                modifier = Modifier.fillMaxSize(),
            )

            // Top overlay bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .background(Color.Black.copy(alpha = 0.45f))
                    .padding(horizontal = 8.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("essay_camera_close_btn"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "إغلاق الكاميرا",
                        tint = Color.White,
                    )
                }
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = Color.Black.copy(alpha = 0.55f),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.25f)),
                ) {
                    Text(
                        text = "س $questionNumber • ${baseExistingQuestionPagesCount + capturedPages.size} صفحة",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                    )
                }
                IconButton(
                    onClick = {
                        flashMode = if (flashMode == ImageCapture.FLASH_MODE_OFF) {
                            ImageCapture.FLASH_MODE_ON
                        } else {
                            ImageCapture.FLASH_MODE_OFF
                        }
                    },
                    modifier = Modifier.testTag("essay_camera_flash_btn"),
                ) {
                    Icon(
                        imageVector = if (flashMode == ImageCapture.FLASH_MODE_ON) {
                            Icons.Rounded.FlashOn
                        } else {
                            Icons.Rounded.FlashOff
                        },
                        contentDescription = "تبديل الفلاش",
                        tint = if (flashMode == ImageCapture.FLASH_MODE_ON) Color(0xFFFFD54F) else Color.White,
                    )
                }

                IconButton(
                    onClick = {
                        if (isCapturing) return@IconButton
                        val remainingSlots = EssayDocumentScannerPageLimit.remainingSlots(baseExistingQuestionPagesCount, baseExistingAttemptPagesCount, capturedPages.size)
                        if (remainingSlots == 0) {
                            captureError = "وصلت إلى الحد المسموح لصفحات السؤال أو المحاولة."
                            return@IconButton
                        }
                        val activity = context.findActivity()
                        if (activity == null) {
                            captureError = "تعذر تشغيل ماسح المستندات؛ استخدم كاميرا مدار كبديل."
                            return@IconButton
                        }
                        val options = GmsDocumentScannerOptions.Builder()
                            .setGalleryImportAllowed(true)
                            .setPageLimit(remainingSlots)
                            .setResultFormats(GmsDocumentScannerOptions.RESULT_FORMAT_JPEG)
                            .setScannerMode(GmsDocumentScannerOptions.SCANNER_MODE_FULL)
                            .build()
                        GmsDocumentScanning.getClient(options)
                            .getStartScanIntent(activity)
                            .addOnSuccessListener(activity) { intentSender ->
                                runCatching {
                                    documentScannerLauncher.launch(
                                        IntentSenderRequest.Builder(intentSender).build(),
                                    )
                                }.onFailure {
                                    captureError = "تعذر فتح ماسح المستندات؛ يمكنك استخدام كاميرا مدار."
                                }
                            }
                            .addOnFailureListener(activity) {
                                captureError = "ماسح المستندات غير متاح على هذا الجهاز أو لم تُثبت مكوناته. استخدم كاميرا مدار."
                            }
                    },
                    enabled = !isCapturing,
                    modifier = Modifier.testTag("essay_document_scanner_btn"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CropFree,
                        contentDescription = "مسح المستند أو الاستيراد من المعرض",
                        tint = Color.White,
                    )
                }
            }

            // Bottom overlay: error, captured thumbnails, shutter & confirm button
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .background(Color.Black.copy(alpha = 0.6f))
                    .padding(bottom = 16.dp, top = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                captureError?.let { err ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier.padding(horizontal = 16.dp),
                    ) {
                        Text(
                            text = err,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        )
                    }
                }

                if (capturedPages.isNotEmpty()) {
                    LazyRow(
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        itemsIndexed(capturedPages, key = { _, page -> page.pageId }) { idx, page ->
                            val canDeleteBeforeUpload =
                                !page.isUploaded &&
                                    !page.uploadConfirmed &&
                                    page.uploadIntentId.isNullOrBlank() &&
                                    page.uploadedStoragePath.isNullOrBlank() &&
                                    (page.syncState == EssayAnswerPage.SYNC_STATE_LOCAL_ENCRYPTED ||
                                        page.syncState == EssayAnswerPage.SYNC_STATE_FAILED)
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.width(88.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(72.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(Color.DarkGray),
                                ) {
                                EncryptedEssayAsyncImage(
                                    localPath = page.localPath,
                                    contentDescription = "صورة صفحة ${page.pageOrder}",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize(),
                                )
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = Color.Black.copy(alpha = 0.7f),
                                    modifier = Modifier
                                        .align(Alignment.BottomStart)
                                        .padding(4.dp),
                                ) {
                                    Text(
                                        text = "${page.pageOrder}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White,
                                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                                    )
                                }
                                if (canDeleteBeforeUpload) {
                                    IconButton(
                                        onClick = {
                                            ExamV2PhotoStorageBridge.deleteSingleEncryptedPage(page.localPath)
                                            onPageDeletedImmediately(page)
                                            capturedPages.removeAt(idx)
                                        },
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .size(48.dp),
                                    ) {
                                        Surface(shape = CircleShape, color = Color.Black.copy(alpha = 0.65f)) {
                                            Icon(
                                                imageVector = Icons.Rounded.DeleteOutline,
                                                contentDescription = "حذف الصفحة قبل رفعها",
                                                tint = Color(0xFFFF8A80),
                                                modifier = Modifier
                                                    .padding(4.dp)
                                                    .size(16.dp),
                                            )
                                        }
                                    }
                                } else {
                                    Icon(
                                        imageVector = Icons.Rounded.Lock,
                                        contentDescription = "تم إرسال الصفحة؛ لا يمكن حذف النسخة المحلية وحدها",
                                        tint = Color.White,
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(8.dp)
                                            .size(18.dp),
                                    )
                                }
                                }
                                Text(
                                    text = if (!canDeleteBeforeUpload) {
                                        when (page.syncState) {
                                            EssayAnswerPage.SYNC_STATE_CONFIRMED,
                                            EssayAnswerPage.SYNC_STATE_UPLOADED -> "وصلت للخادم • الحذف مقيد"
                                            else -> "رفع معلّق • الحذف مقيد"
                                        }
                                    } else when (page.syncState) {
                                        EssayAnswerPage.SYNC_STATE_CONFIRMED -> "تم رفعها"
                                        EssayAnswerPage.SYNC_STATE_UPLOADED -> "وصلت للخادم"
                                        EssayAnswerPage.SYNC_STATE_UPLOADING -> "جاري الرفع"
                                        EssayAnswerPage.SYNC_STATE_FAILED -> "فشل الرفع"
                                        EssayAnswerPage.SYNC_STATE_PENDING_RETRY -> "إعادة المحاولة"
                                        else -> "محفوظة على الجهاز"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = when (page.syncState) {
                                        EssayAnswerPage.SYNC_STATE_CONFIRMED,
                                        EssayAnswerPage.SYNC_STATE_UPLOADED -> Color(0xFF9BE7B2)
                                        EssayAnswerPage.SYNC_STATE_FAILED,
                                        EssayAnswerPage.SYNC_STATE_PENDING_RETRY -> Color(0xFFFFCC80)
                                        EssayAnswerPage.SYNC_STATE_UPLOADING -> Color(0xFFB3E5FC)
                                        else -> Color.White.copy(alpha = 0.9f)
                                    },
                                    maxLines = 1,
                                )
                                Text(
                                    text = when (page.localImageQuality) {
                                        "GOOD" -> "وضوح جيد"
                                        "FAIR" -> "وضوح متوسط"
                                        "POOR" -> "الصورة تحتاج وضوحًا أفضل"
                                        else -> "الوضوح غير محسوم"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = when (page.localImageQuality) {
                                        "GOOD" -> Color(0xFF9BE7B2)
                                        "FAIR" -> Color(0xFFFFCC80)
                                        "POOR" -> Color(0xFFFFCC80)
                                        else -> Color.White.copy(alpha = 0.8f)
                                    },
                                    maxLines = 2,
                                )
                            }
                        }
                    }
                } else {
                    Text(
                        text = "ضع ورقة الإجابة داخل الإطار واضغط للتصوير",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White.copy(alpha = 0.9f),
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Spacer(Modifier.size(84.dp))

                    // Shutter button
                    Surface(
                        onClick = {
                            val capture = imageCaptureRef ?: return@Surface
                            if (isCapturing) return@Surface
                            isCapturing = true
                            captureError = null
                            val tempFile = File(context.cacheDir, "raw_essay_${System.currentTimeMillis()}.jpg")
                            val outputOptions = ImageCapture.OutputFileOptions.Builder(tempFile).build()
                            capture.takePicture(
                                outputOptions,
                                ContextCompat.getMainExecutor(context),
                                object : ImageCapture.OnImageSavedCallback {
                                    override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) {
                                        scope.launch {
                                            val nextOrder = EssayDocumentScannerPageLimit.nextPageOrder(baseExistingMaxPageOrder, capturedPages.map { it.pageOrder })
                                            val res = withContext(Dispatchers.IO) {
                                                EssayAnswerImageCompressor.compressCapturedFileToQuestionPage(
                                                    context = context,
                                                    sourceFile = tempFile,
                                                    studentId = studentId,
                                                    attemptId = attemptId,
                                                    questionId = questionId,
                                                    pageOrder = nextOrder,
                                                    deleteSourceAfterSave = true,
                                                )
                                            }
                                            res.onSuccess { page ->
                                                // Immediately commit encrypted metadata to session store
                                                // BEFORE showing the thumbnail as saved — survives Force Stop!
                                                val persisted = onPageCapturedImmediately(page)
                                                isCapturing = false
                                                persisted.onSuccess { savedPage ->
                                                    capturedPages.add(savedPage)
                                                }.onFailure { err ->
                                                    // The page is already encrypted in app-private storage.
                                                    // Preserve it even if the session snapshot save fails.
                                                    captureError = err.message ?: "تعذر تسجيل الصورة محليًا؛ احتفظ مدار بالملف المشفّر للمحاولة."
                                                }
                                            }.onFailure { err ->
                                                isCapturing = false
                                                captureError = err.message ?: "تعذر تشفير وحفظ الصورة."
                                            }
                                        }
                                    }

                                    override fun onError(exception: ImageCaptureException) {
                                        if (tempFile.exists()) runCatching { tempFile.delete() }
                                        isCapturing = false
                                        captureError = "تعذر التقاط الصورة. حاول مرة أخرى."
                                    }
                                },
                            )
                        },
                        enabled = !isCapturing && EssayDocumentScannerPageLimit.remainingSlots(
                            baseExistingQuestionPagesCount,
                            baseExistingAttemptPagesCount,
                            capturedPages.size,
                        ) > 0,
                        shape = CircleShape,
                        color = Color.White,
                        border = BorderStroke(4.dp, Color.White.copy(alpha = 0.5f)),
                        modifier = Modifier
                            .size(72.dp)
                            .testTag("essay_camera_shutter_btn"),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            if (isCapturing) {
                                CircularProgressIndicator(
                                    color = MaterialTheme.colorScheme.primary,
                                    strokeWidth = 3.dp,
                                    modifier = Modifier.size(28.dp),
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.CameraAlt,
                                    contentDescription = "التقاط صورة الإجابة",
                                    tint = Color.Black,
                                    modifier = Modifier.size(30.dp),
                                )
                            }
                        }
                    }

                    // Confirm button
                    if (capturedPages.isNotEmpty()) {
                        Button(
                            onClick = { onPagesConfirmed(capturedPages.toList()) },
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                            modifier = Modifier.testTag("essay_camera_confirm_pages_btn"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.size(4.dp))
                            Text("اعتماد (${capturedPages.size})")
                        }
                    } else {
                        Spacer(Modifier.size(84.dp))
                    }
                }
            }
        }
    }
}

private fun Context.findActivity(): Activity? {
    var current: Context = this
    while (current is ContextWrapper) {
        if (current is Activity) return current
        current = current.baseContext
    }
    return current as? Activity
}

/**
 * ML Kit result URIs are copied only to a temporary cache file. The existing
 * compressor encrypts the output with Android Keystore and deletes this plaintext
 * temporary source in its finally block.
 */
private fun copyScannerImageToTempFile(context: Context, uri: Uri): File {
    val destination = File.createTempFile("madar_scanned_essay_", ".jpg", context.cacheDir)
    try {
        val input = context.contentResolver.openInputStream(uri)
            ?: error("تعذر قراءة الصورة من ماسح المستندات.")
        input.use { source ->
            destination.outputStream().use { output -> source.copyTo(output) }
        }
        check(destination.length() > 0L) { "صورة المسح فارغة." }
        return destination
    } catch (error: Exception) {
        destination.delete()
        throw error
    }
}
