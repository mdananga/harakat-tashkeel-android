package com.harakattashkeel.app.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Crop
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.exifinterface.media.ExifInterface
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.harakattashkeel.app.engine.DocumentHelper
import com.harakattashkeel.app.model.OcrEngineMode
import com.harakattashkeel.app.ui.strings.AppStrings
import com.harakattashkeel.app.ui.theme.AmiriFont
import java.io.File
import kotlin.math.hypot

@Composable
fun CameraOcrScreen(
    strings: AppStrings,
    ocrMode: OcrEngineMode,
    pendingImage: Bitmap?,
    isOcrRunning: Boolean,
    ocrResultText: String?,
    onOcrModeChange: (OcrEngineMode) -> Unit,
    onCapturedImage: (Bitmap) -> Unit,
    onRetake: () -> Unit,
    onPickGallery: () -> Unit,
    onRunOcr: (Bitmap, OcrEngineMode) -> Unit,
    onApplyOcrText: (String, Boolean) -> Unit,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    var hasPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted -> hasPermission = granted }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0A0F12))
    ) {
        when {
            ocrResultText != null -> {
                OcrResultReviewView(
                    initialText = ocrResultText,
                    strings = strings,
                    onBack = onRetake,
                    onInsertOnly = { onApplyOcrText(it, false) },
                    onInsertAndRun = { onApplyOcrText(it, true) }
                )
            }
            pendingImage != null -> {
                CropAndScanView(
                    bitmap = pendingImage,
                    ocrMode = ocrMode,
                    isOcrRunning = isOcrRunning,
                    strings = strings,
                    onOcrModeChange = onOcrModeChange,
                    onRetake = onRetake,
                    onScan = { cropped -> onRunOcr(cropped, ocrMode) },
                    onClose = onClose
                )
            }
            !hasPermission -> {
                PermissionPlaceholder(
                    strings = strings,
                    onGrant = { permissionLauncher.launch(Manifest.permission.CAMERA) },
                    onGallery = onPickGallery,
                    onClose = onClose
                )
            }
            else -> {
                CameraPreviewView(
                    strings = strings,
                    ocrMode = ocrMode,
                    onOcrModeChange = onOcrModeChange,
                    onCaptured = onCapturedImage,
                    onGallery = onPickGallery,
                    onClose = onClose
                )
            }
        }
    }
}

@Composable
private fun CameraPreviewView(
    strings: AppStrings,
    ocrMode: OcrEngineMode,
    onOcrModeChange: (OcrEngineMode) -> Unit,
    onCaptured: (Bitmap) -> Unit,
    onGallery: () -> Unit,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val imageCapture = remember {
        ImageCapture.Builder()
            .setCaptureMode(ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY)
            .build()
    }
    val previewView = remember { PreviewView(context) }

    DisposableEffect(lifecycleOwner) {
        val future = ProcessCameraProvider.getInstance(context)
        val executor = ContextCompat.getMainExecutor(context)
        future.addListener({
            val provider = future.get()
            val preview = Preview.Builder().build().also {
                it.surfaceProvider = previewView.surfaceProvider
            }
            runCatching {
                provider.unbindAll()
                provider.bindToLifecycle(
                    lifecycleOwner,
                    CameraSelector.DEFAULT_BACK_CAMERA,
                    preview,
                    imageCapture
                )
            }
        }, executor)
        onDispose {
            runCatching { future.get().unbindAll() }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        AndroidView(factory = { previewView }, modifier = Modifier.fillMaxSize())

        // Top bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onClose,
                modifier = Modifier
                    .background(Color.Black.copy(alpha = 0.45f), CircleShape)
            ) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = Color.White)
            }

            // OCR Engine Switcher pill
            Row(
                modifier = Modifier
                    .background(Color.Black.copy(alpha = 0.52f), RoundedCornerShape(99.dp))
                    .padding(horizontal = 6.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                FilterChip(
                    selected = ocrMode == OcrEngineMode.TESSERACT,
                    onClick = { onOcrModeChange(OcrEngineMode.TESSERACT) },
                    label = { Text("Tesseract", fontSize = 12.sp) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                        labelColor = Color.White
                    )
                )
                FilterChip(
                    selected = ocrMode == OcrEngineMode.VISION_AI,
                    onClick = { onOcrModeChange(OcrEngineMode.VISION_AI) },
                    label = { Text("Vision AI", fontSize = 12.sp) },
                    leadingIcon = {
                        Icon(
                            Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp)
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                        labelColor = Color.White,
                        iconColor = Color.White,
                        selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimary
                    )
                )
            }
        }

        // Bottom shutter bar
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(Color.Black.copy(alpha = 0.45f))
                .navigationBarsPadding()
                .padding(vertical = 22.dp, horizontal = 32.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onGallery,
                modifier = Modifier
                    .size(52.dp)
                    .background(Color.White.copy(alpha = 0.16f), CircleShape)
            ) {
                Icon(Icons.Rounded.PhotoLibrary, contentDescription = strings.navGallery, tint = Color.White)
            }

            Surface(
                onClick = {
                    val dir = File(context.cacheDir, "images").apply { mkdirs() }
                    val file = File(dir, "capture_${System.currentTimeMillis()}.jpg")
                    val outputOpts = ImageCapture.OutputFileOptions.Builder(file).build()
                    imageCapture.takePicture(
                        outputOpts,
                        ContextCompat.getMainExecutor(context),
                        object : ImageCapture.OnImageSavedCallback {
                            override fun onImageSaved(output: ImageCapture.OutputFileResults) {
                                val decoded = BitmapFactory.decodeFile(file.absolutePath) ?: return
                                val orient = runCatching {
                                    ExifInterface(file.absolutePath).getAttributeInt(
                                        ExifInterface.TAG_ORIENTATION,
                                        ExifInterface.ORIENTATION_NORMAL
                                    )
                                }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)
                                onCaptured(DocumentHelper.rotateBitmapIfNeeded(decoded, orient))
                            }

                            override fun onError(exception: ImageCaptureException) {
                                // Ignore silently; user can retry or pick from gallery
                            }
                        }
                    )
                },
                shape = CircleShape,
                color = Color.White,
                modifier = Modifier.size(74.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.CameraAlt,
                        contentDescription = strings.navCamera,
                        tint = Color(0xFF0F766E),
                        modifier = Modifier.size(32.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.size(52.dp))
        }
    }
}

@Composable
private fun CropAndScanView(
    bitmap: Bitmap,
    ocrMode: OcrEngineMode,
    isOcrRunning: Boolean,
    strings: AppStrings,
    onOcrModeChange: (OcrEngineMode) -> Unit,
    onRetake: () -> Unit,
    onScan: (Bitmap) -> Unit,
    onClose: () -> Unit
) {
    var left by remember(bitmap) { mutableStateOf(0.06f) }
    var top by remember(bitmap) { mutableStateOf(0.12f) }
    var right by remember(bitmap) { mutableStateOf(0.94f) }
    var bottom by remember(bitmap) { mutableStateOf(0.88f) }
    var boxSize by remember { mutableStateOf(IntSize.Zero) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onClose) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = Color.White)
            }
            Text(
                text = strings.cameraTitle,
                color = Color.White,
                style = MaterialTheme.typography.titleMedium
            )
            TextButton(onClick = {
                left = 0f; top = 0f; right = 1f; bottom = 1f
            }) {
                Text(strings.cameraResetCrop, color = Color(0xFF5EEAD4))
            }
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 12.dp)
                .onSizeChanged { boxSize = it },
            contentAlignment = Alignment.Center
        ) {
            Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = null,
                contentScale = ContentScale.FillBounds,
                modifier = Modifier.fillMaxSize()
            )

            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        var activeCorner = -1
                        detectDragGestures(
                            onDragStart = { start ->
                                val w = size.width.toFloat().coerceAtLeast(1f)
                                val h = size.height.toFloat().coerceAtLeast(1f)
                                val corners = listOf(
                                    Offset(left * w, top * h),
                                    Offset(right * w, top * h),
                                    Offset(left * w, bottom * h),
                                    Offset(right * w, bottom * h)
                                )
                                activeCorner = corners.indexOfFirst {
                                    hypot(it.x - start.x, it.y - start.y) < 120f
                                }
                            },
                            onDrag = { change, dragAmount ->
                                if (activeCorner == -1) return@detectDragGestures
                                change.consume()
                                val w = size.width.toFloat().coerceAtLeast(1f)
                                val h = size.height.toFloat().coerceAtLeast(1f)
                                val dx = dragAmount.x / w
                                val dy = dragAmount.y / h
                                when (activeCorner) {
                                    0 -> {
                                        left = (left + dx).coerceIn(0f, right - 0.12f)
                                        top = (top + dy).coerceIn(0f, bottom - 0.12f)
                                    }
                                    1 -> {
                                        right = (right + dx).coerceIn(left + 0.12f, 1f)
                                        top = (top + dy).coerceIn(0f, bottom - 0.12f)
                                    }
                                    2 -> {
                                        left = (left + dx).coerceIn(0f, right - 0.12f)
                                        bottom = (bottom + dy).coerceIn(top + 0.12f, 1f)
                                    }
                                    3 -> {
                                        right = (right + dx).coerceIn(left + 0.12f, 1f)
                                        bottom = (bottom + dy).coerceIn(top + 0.12f, 1f)
                                    }
                                }
                            },
                            onDragEnd = { activeCorner = -1 }
                        )
                    }
            ) {
                val l = left * size.width
                val t = top * size.height
                val r = right * size.width
                val b = bottom * size.height
                val dim = Color.Black.copy(alpha = 0.52f)
                drawRect(dim, Offset(0f, 0f), Size(size.width, t))
                drawRect(dim, Offset(0f, b), Size(size.width, size.height - b))
                drawRect(dim, Offset(0f, t), Size(l, b - t))
                drawRect(dim, Offset(r, t), Size(size.width - r, b - t))
                drawRect(Color(0xFF5EEAD4), Offset(l, t), Size(r - l, b - t), style = Stroke(4f))

                listOf(Offset(l, t), Offset(r, t), Offset(l, b), Offset(r, b)).forEach { pt ->
                    drawCircle(Color(0xFF5EEAD4), radius = 16f, center = pt)
                    drawCircle(Color(0xFF0A0F12), radius = 7f, center = pt)
                }
            }

            if (isOcrRunning) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = Color.Black.copy(alpha = 0.78f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(22.dp),
                            color = Color(0xFF5EEAD4),
                            strokeWidth = 2.5.dp
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(strings.cameraScanning, color = Color.White)
                    }
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = strings.cameraCropHint,
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.78f),
                    modifier = Modifier.weight(1f)
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = ocrMode == OcrEngineMode.TESSERACT,
                    onClick = { onOcrModeChange(OcrEngineMode.TESSERACT) },
                    label = { Text(strings.ocrTesseract) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                        labelColor = Color.White
                    )
                )
                FilterChip(
                    selected = ocrMode == OcrEngineMode.VISION_AI,
                    onClick = { onOcrModeChange(OcrEngineMode.VISION_AI) },
                    label = { Text(strings.ocrVisionAi) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                        labelColor = Color.White
                    )
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onRetake,
                    enabled = !isOcrRunning,
                    shape = RoundedCornerShape(99.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = null, tint = Color.White)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(strings.cameraRetake, color = Color.White)
                }
                Button(
                    onClick = {
                        val cropped = DocumentHelper.cropBitmapNormalized(bitmap, left, top, right, bottom)
                        onScan(cropped)
                    },
                    enabled = !isOcrRunning,
                    shape = RoundedCornerShape(99.dp),
                    modifier = Modifier.weight(1.4f)
                ) {
                    Icon(Icons.Rounded.DocumentScanner, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(strings.cameraScanBtn)
                }
            }
        }
    }
}

@Composable
private fun OcrResultReviewView(
    initialText: String,
    strings: AppStrings,
    onBack: () -> Unit,
    onInsertOnly: (String) -> Unit,
    onInsertAndRun: (String) -> Unit
) {
    var text by remember(initialText) { mutableStateOf(initialText) }
    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                }
                Text(strings.ocrResultTitle, style = MaterialTheme.typography.titleLarge)
            }

            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    textStyle = TextStyle(
                        fontFamily = AmiriFont,
                        fontSize = 23.sp,
                        lineHeight = 38.sp,
                        textAlign = TextAlign.Right
                    ),
                    shape = RoundedCornerShape(20.dp),
                    placeholder = { Text(strings.ocrEmpty) }
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = { onInsertOnly(text) },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(99.dp)
                ) {
                    Text(strings.ocrInsertOnly)
                }
                Button(
                    onClick = { onInsertAndRun(text) },
                    modifier = Modifier.weight(1.25f),
                    shape = RoundedCornerShape(99.dp)
                ) {
                    Text(strings.ocrInsertAndRun)
                }
            }
        }
    }
}

@Composable
private fun PermissionPlaceholder(
    strings: AppStrings,
    onGrant: () -> Unit,
    onGallery: () -> Unit,
    onClose: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = Icons.Rounded.Crop,
            contentDescription = null,
            tint = Color(0xFF5EEAD4),
            modifier = Modifier.size(56.dp)
        )
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            strings.cameraPermissionTitle,
            style = MaterialTheme.typography.titleLarge,
            color = Color.White,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            strings.cameraPermissionBody,
            style = MaterialTheme.typography.bodyMedium,
            color = Color.White.copy(alpha = 0.78f),
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(24.dp))
        Button(onClick = onGrant, shape = RoundedCornerShape(99.dp)) {
            Text(strings.cameraGrantBtn)
        }
        Spacer(modifier = Modifier.height(10.dp))
        OutlinedButton(onClick = onGallery, shape = RoundedCornerShape(99.dp)) {
            Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, tint = Color.White)
            Spacer(modifier = Modifier.width(6.dp))
            Text(strings.navGallery, color = Color.White)
        }
        Spacer(modifier = Modifier.height(10.dp))
        TextButton(onClick = onClose) {
            Text(strings.popoverClose, color = Color.White.copy(alpha = 0.75f))
        }
    }
}
