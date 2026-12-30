package com.example.ui.screens

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Matrix
import android.net.Uri
import android.provider.Settings
import android.util.Log
import android.view.Surface
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.FocusMeteringAction
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Cameraswitch
import androidx.compose.material.icons.rounded.FlashOff
import androidx.compose.material.icons.rounded.FlashOn
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.data.ScanMode
import com.example.ui.components.InlineErrorBanner
import com.example.ui.theme.JetBrainsMonoFontFamily
import kotlinx.coroutines.delay
import java.util.concurrent.TimeUnit

private const val CAMERA_TAG = "CameraScannerPane"

@Composable
fun CameraScannerPane(
    mode: ScanMode,
    hasCameraPermission: Boolean,
    permissionDeniedOnce: Boolean,
    onRequestPermission: () -> Unit,
    onPickPhoto: () -> Unit,
    onPhotoCaptured: (Bitmap) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val displayRotation = LocalView.current.display?.rotation ?: Surface.ROTATION_0

    var useFrontCamera by remember { mutableStateOf(false) }
    var canSwitchLens by remember { mutableStateOf(false) }
    var hasFlashUnit by remember { mutableStateOf(false) }
    var torchEnabled by remember { mutableStateOf(false) }
    var isCapturing by remember { mutableStateOf(false) }
    var showShutterFlash by remember { mutableStateOf(false) }
    var cameraError by remember { mutableStateOf<String?>(null) }

    var cameraRef by remember { mutableStateOf<Camera?>(null) }
    var currentZoom by remember { mutableFloatStateOf(1f) }
    var minZoom by remember { mutableFloatStateOf(1f) }
    var maxZoom by remember { mutableFloatStateOf(4f) }
    var focusIndicatorOffset by remember { mutableStateOf<Offset?>(null) }
    var focusTriggerId by remember { mutableIntStateOf(0) }

    val previewView = remember(context) {
        PreviewView(context).apply {
            scaleType = PreviewView.ScaleType.FILL_CENTER
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
        }
    }

    val imageCapture = remember {
        ImageCapture.Builder()
            .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
            .build()
    }

    LaunchedEffect(displayRotation) {
        imageCapture.targetRotation = displayRotation
    }

    LaunchedEffect(torchEnabled, hasFlashUnit, cameraRef) {
        if (hasFlashUnit) {
            try {
                cameraRef?.cameraControl?.enableTorch(torchEnabled)
            } catch (e: Exception) {
                Log.w(CAMERA_TAG, "Unable to toggle torch", e)
            }
        }
    }

    LaunchedEffect(showShutterFlash) {
        if (showShutterFlash) {
            delay(130L)
            showShutterFlash = false
        }
    }

    LaunchedEffect(focusTriggerId) {
        if (focusTriggerId > 0) {
            delay(900L)
            focusIndicatorOffset = null
        }
    }

    // Bind CameraX once per lifecycle / permission / lens change instead of every recomposition.
    DisposableEffect(lifecycleOwner, hasCameraPermission, useFrontCamera, previewView) {
        if (!hasCameraPermission) {
            onDispose {}
        } else {
            val executor = ContextCompat.getMainExecutor(context)
            val providerFuture = ProcessCameraProvider.getInstance(context)
            var activeProvider: ProcessCameraProvider? = null

            providerFuture.addListener({
                try {
                    val provider = providerFuture.get()
                    activeProvider = provider
                    val hasBack = provider.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA)
                    val hasFront = provider.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA)
                    canSwitchLens = hasBack && hasFront

                    val selector = when {
                        useFrontCamera && hasFront -> CameraSelector.DEFAULT_FRONT_CAMERA
                        hasBack -> CameraSelector.DEFAULT_BACK_CAMERA
                        hasFront -> CameraSelector.DEFAULT_FRONT_CAMERA
                        else -> {
                            cameraError = "No camera found on this device. Use Choose Photo to scan from gallery."
                            return@addListener
                        }
                    }

                    val preview = Preview.Builder()
                        .setTargetRotation(displayRotation)
                        .build()
                        .also { it.surfaceProvider = previewView.surfaceProvider }

                    imageCapture.targetRotation = displayRotation
                    provider.unbindAll()

                    val camera = provider.bindToLifecycle(
                        lifecycleOwner,
                        selector,
                        preview,
                        imageCapture
                    )
                    cameraRef = camera
                    hasFlashUnit = camera.cameraInfo.hasFlashUnit()
                    if (!hasFlashUnit) torchEnabled = false

                    val zoomState = camera.cameraInfo.zoomState.value
                    minZoom = zoomState?.minZoomRatio ?: 1f
                    maxZoom = (zoomState?.maxZoomRatio ?: 4f).coerceAtMost(6f)
                    currentZoom = (zoomState?.zoomRatio ?: 1f).coerceIn(minZoom, maxZoom)
                    cameraError = null
                } catch (e: Exception) {
                    Log.e(CAMERA_TAG, "Failed to bind CameraX", e)
                    cameraError = "Camera preview unavailable. Try again or pick a photo from your gallery."
                }
            }, executor)

            onDispose {
                try {
                    cameraRef?.cameraControl?.enableTorch(false)
                } catch (_: Exception) {}
                cameraRef = null
                try {
                    activeProvider?.unbindAll()
                } catch (_: Exception) {}
            }
        }
    }

    val flashAlpha by animateFloatAsState(
        targetValue = if (showShutterFlash) 0.55f else 0f,
        animationSpec = tween(durationMillis = 120),
        label = "shutter_flash"
    )

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (cameraError != null) {
            InlineErrorBanner(message = cameraError.orEmpty())
        }

        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            shape = RoundedCornerShape(26.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHighest,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            if (hasCameraPermission) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(cameraRef) {
                            detectTapGestures { offset ->
                                val camera = cameraRef ?: return@detectTapGestures
                                try {
                                    val point = previewView.meteringPointFactory.createPoint(offset.x, offset.y)
                                    val action = FocusMeteringAction.Builder(
                                        point,
                                        FocusMeteringAction.FLAG_AF or FocusMeteringAction.FLAG_AE
                                    )
                                        .setAutoCancelDuration(3, TimeUnit.SECONDS)
                                        .build()
                                    camera.cameraControl.startFocusAndMetering(action)
                                    focusIndicatorOffset = offset
                                    focusTriggerId++
                                } catch (e: Exception) {
                                    Log.w(CAMERA_TAG, "Tap to focus failed", e)
                                }
                            }
                        }
                        .pointerInput(cameraRef, minZoom, maxZoom) {
                            detectTransformGestures { _, _, zoomChange, _ ->
                                val camera = cameraRef ?: return@detectTransformGestures
                                if (zoomChange != 1f) {
                                    val nextZoom = (currentZoom * zoomChange).coerceIn(minZoom, maxZoom)
                                    currentZoom = nextZoom
                                    camera.cameraControl.setZoomRatio(nextZoom)
                                }
                            }
                        }
                ) {
                    AndroidView(
                        factory = { previewView },
                        modifier = Modifier.fillMaxSize()
                    )

                    ScannerOverlay(
                        mode = mode,
                        bracketColor = MaterialTheme.colorScheme.primaryContainer,
                        focusOffset = focusIndicatorOffset,
                        modifier = Modifier.fillMaxSize()
                    )

                    // Top guidance pill
                    Surface(
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f),
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = 14.dp, start = 16.dp, end = 16.dp)
                    ) {
                        Text(
                            text = if (mode == ScanMode.LABEL_SCAN) {
                                "Align the Nutrition Facts label · Tap to focus"
                            } else {
                                "Center your meal · Tap to focus"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                            textAlign = TextAlign.Center
                        )
                    }

                    // Bottom zoom selector chips (1x / 2x) when camera supports zoom
                    if (maxZoom >= 1.8f) {
                        Surface(
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.86f),
                            shape = RoundedCornerShape(20.dp),
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(bottom = 14.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                val presets = listOf(1f, 2f)
                                presets.forEach { target ->
                                    val selected = kotlin.math.abs(currentZoom - target) < 0.35f
                                    Surface(
                                        onClick = {
                                            val clamped = target.coerceIn(minZoom, maxZoom)
                                            currentZoom = clamped
                                            cameraRef?.cameraControl?.setZoomRatio(clamped)
                                        },
                                        shape = RoundedCornerShape(16.dp),
                                        color = if (selected) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            Color.Transparent
                                        },
                                        modifier = Modifier.testTag("camera_zoom_${target.toInt()}x")
                                    ) {
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)
                                        ) {
                                            Text(
                                                text = "${target.toInt()}×",
                                                fontFamily = JetBrainsMonoFontFamily,
                                                fontWeight = FontWeight.SemiBold,
                                                fontSize = 12.sp,
                                                color = if (selected) {
                                                    MaterialTheme.colorScheme.onPrimary
                                                } else {
                                                    MaterialTheme.colorScheme.onSurface
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Subtle shutter capture flash overlay
                    if (flashAlpha > 0.01f) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color.White.copy(alpha = flashAlpha))
                        )
                    }
                }
            } else {
                CameraPermissionPlaceholder(
                    permissionDeniedOnce = permissionDeniedOnce,
                    onRequestPermission = onRequestPermission,
                    onOpenSettings = {
                        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                            data = Uri.fromParts("package", context.packageName, null)
                        }
                        context.startActivity(intent)
                    },
                    onPickPhoto = onPickPhoto
                )
            }
        }

        // Camera control bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Gallery Picker (zero-permission Android Photo Picker)
            Surface(
                onClick = onPickPhoto,
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .size(52.dp)
                    .testTag("gallery_picker_button")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.PhotoLibrary,
                        contentDescription = "Choose photo from gallery",
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            // Primary Shutter button
            Surface(
                onClick = {
                    if (!hasCameraPermission) {
                        onRequestPermission()
                    } else if (!isCapturing && cameraRef != null) {
                        isCapturing = true
                        showShutterFlash = true
                        cameraError = null
                        imageCapture.targetRotation = displayRotation
                        imageCapture.takePicture(
                            ContextCompat.getMainExecutor(context),
                            object : ImageCapture.OnImageCapturedCallback() {
                                override fun onCaptureSuccess(image: ImageProxy) {
                                    isCapturing = false
                                    try {
                                        val bitmap = imageProxyToRotatedBitmap(
                                            image = image,
                                            mirrorHorizontal = useFrontCamera
                                        )
                                        onPhotoCaptured(bitmap)
                                    } catch (e: Exception) {
                                        Log.e(CAMERA_TAG, "Failed to process captured frame", e)
                                        cameraError = "Could not process captured photo. Please try again."
                                    } finally {
                                        image.close()
                                    }
                                }

                                override fun onError(exception: ImageCaptureException) {
                                    isCapturing = false
                                    Log.e(CAMERA_TAG, "Photo capture failed", exception)
                                    cameraError = "Photo capture failed. Hold steady and try again."
                                }
                            }
                        )
                    }
                },
                enabled = !isCapturing,
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .size(74.dp)
                    .testTag("capture_shutter_button")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    if (isCapturing) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(28.dp),
                            color = MaterialTheme.colorScheme.onPrimary,
                            strokeWidth = 3.dp
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .size(58.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.22f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CameraAlt,
                                contentDescription = "Capture photo for AI analysis",
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                    }
                }
            }

            // Torch & optional Lens switch row
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Surface(
                    onClick = { torchEnabled = !torchEnabled },
                    enabled = hasCameraPermission && hasFlashUnit,
                    shape = CircleShape,
                    color = if (torchEnabled) {
                        MaterialTheme.colorScheme.tertiaryContainer
                    } else {
                        MaterialTheme.colorScheme.surface
                    },
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .size(52.dp)
                        .testTag("torch_toggle_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (torchEnabled) Icons.Rounded.FlashOn else Icons.Rounded.FlashOff,
                            contentDescription = if (torchEnabled) "Turn flash off" else "Turn flash on",
                            tint = when {
                                !hasCameraPermission || !hasFlashUnit ->
                                    MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
                                torchEnabled -> MaterialTheme.colorScheme.onTertiaryContainer
                                else -> MaterialTheme.colorScheme.onSurface
                            }
                        )
                    }
                }

                AnimatedVisibility(
                    visible = hasCameraPermission && canSwitchLens,
                    enter = fadeIn(),
                    exit = fadeOut()
                ) {
                    Surface(
                        onClick = {
                            torchEnabled = false
                            useFrontCamera = !useFrontCamera
                        },
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .size(52.dp)
                            .testTag("switch_camera_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Cameraswitch,
                                contentDescription = "Switch camera",
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ScannerOverlay(
    mode: ScanMode,
    bracketColor: Color,
    focusOffset: Offset?,
    modifier: Modifier = Modifier
) {
    Canvas(
        modifier = modifier.graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
    ) {
        val horizontalMargin = if (mode == ScanMode.LABEL_SCAN) size.width * 0.14f else size.width * 0.09f
        val verticalMargin = if (mode == ScanMode.LABEL_SCAN) size.height * 0.14f else size.height * 0.16f
        val frameWidth = (size.width - horizontalMargin * 2f).coerceAtLeast(100f)
        val frameHeight = (size.height - verticalMargin * 2f).coerceAtLeast(100f)
        val left = (size.width - frameWidth) / 2f
        val top = (size.height - frameHeight) / 2f
        val radius = 24.dp.toPx()

        // Dim exterior outside the active scan window
        drawRect(color = Color.Black.copy(alpha = 0.34f))
        drawRoundRect(
            color = Color.Transparent,
            topLeft = Offset(left, top),
            size = Size(frameWidth, frameHeight),
            cornerRadius = CornerRadius(radius, radius),
            blendMode = BlendMode.Clear
        )

        // Crisp rounded viewfinder corner brackets
        val stroke = 4.dp.toPx()
        val length = 30.dp.toPx()
        val right = left + frameWidth
        val bottom = top + frameHeight
        val cap = StrokeCap.Round

        drawLine(bracketColor, Offset(left, top + length), Offset(left, top + 6.dp.toPx()), stroke, cap)
        drawLine(bracketColor, Offset(left + 6.dp.toPx(), top), Offset(left + length, top), stroke, cap)

        drawLine(bracketColor, Offset(right - length, top), Offset(right - 6.dp.toPx(), top), stroke, cap)
        drawLine(bracketColor, Offset(right, top + 6.dp.toPx()), Offset(right, top + length), stroke, cap)

        drawLine(bracketColor, Offset(left, bottom - length), Offset(left, bottom - 6.dp.toPx()), stroke, cap)
        drawLine(bracketColor, Offset(left + 6.dp.toPx(), bottom), Offset(left + length, bottom), stroke, cap)

        drawLine(bracketColor, Offset(right - length, bottom), Offset(right - 6.dp.toPx(), bottom), stroke, cap)
        drawLine(bracketColor, Offset(right, bottom - length), Offset(right, bottom - 6.dp.toPx()), stroke, cap)

        // Tap-to-focus ring indicator
        if (focusOffset != null) {
            drawCircle(
                color = bracketColor,
                radius = 26.dp.toPx(),
                center = focusOffset,
                style = Stroke(width = 2.5.dp.toPx())
            )
        }
    }
}

@Composable
private fun CameraPermissionPlaceholder(
    permissionDeniedOnce: Boolean,
    onRequestPermission: () -> Unit,
    onOpenSettings: () -> Unit,
    onPickPhoto: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(28.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.CameraAlt,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(30.dp)
            )
        }
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = "Enable camera scanning",
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = if (permissionDeniedOnce) {
                "Camera access is currently off. Allow camera permission in Settings to scan live meals and labels, or pick a photo from your gallery."
            } else {
                "Use your camera to scan meals and nutrition labels instantly, or pick any photo from your gallery."
            },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(20.dp))
        Button(
            onClick = onRequestPermission,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.testTag("grant_camera_permission_button")
        ) {
            Text("Allow Camera")
        }
        if (permissionDeniedOnce) {
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedButton(
                onClick = onOpenSettings,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.testTag("open_camera_settings_button")
            ) {
                Icon(Icons.Rounded.Settings, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Open Settings")
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        OutlinedButton(
            onClick = onPickPhoto,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.testTag("pick_gallery_fallback_button")
        ) {
            Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text("Choose Photo")
        }
    }
}

private fun imageProxyToRotatedBitmap(image: ImageProxy, mirrorHorizontal: Boolean): Bitmap {
    val rawBitmap = image.toBitmap()
    val rotation = image.imageInfo.rotationDegrees.toFloat()
    val matrix = Matrix().apply {
        if (rotation != 0f) postRotate(rotation)
        if (mirrorHorizontal) postScale(-1f, 1f)
    }
    val transformed = if (rotation != 0f || mirrorHorizontal) {
        Bitmap.createBitmap(rawBitmap, 0, 0, rawBitmap.width, rawBitmap.height, matrix, true)
    } else {
        rawBitmap
    }
    return if (transformed.config == Bitmap.Config.ARGB_8888) {
        transformed
    } else {
        transformed.copy(Bitmap.Config.ARGB_8888, false)
    }
}
