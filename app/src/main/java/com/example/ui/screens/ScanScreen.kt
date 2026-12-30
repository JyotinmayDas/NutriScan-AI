package com.example.ui.screens

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.util.Log
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.data.AiAnalysisDraft
import com.example.data.MealType
import com.example.data.ScanMode
import com.example.ui.ScanAnalysisState
import com.example.ui.components.InlineErrorBanner
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

private const val SCAN_TAG = "ScanScreen"

@Composable
fun ScanScreen(
    initialMode: ScanMode,
    analysisState: ScanAnalysisState,
    isSaving: Boolean,
    onAnalyzeBitmap: (Bitmap, ScanMode) -> Unit,
    onAnalyzeText: (String) -> Unit,
    onRetryAnalysis: () -> Unit,
    onClearAnalysis: () -> Unit,
    onLogMeal: (AiAnalysisDraft, MealType, Double) -> Unit,
    modifier: Modifier = Modifier
) {
    var activeMode by remember(initialMode) { mutableStateOf(initialMode) }
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var permissionDeniedOnce by remember { mutableStateOf(false) }

    // Re-check camera permission when returning from system Settings.
    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasCameraPermission =
                    ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                        PackageManager.PERMISSION_GRANTED
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
        if (!granted) permissionDeniedOnce = true
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val bitmap = decodeSoftwareBitmap(context, uri)
                if (bitmap != null) {
                    val mode = if (activeMode == ScanMode.LABEL_SCAN) {
                        ScanMode.LABEL_SCAN
                    } else {
                        ScanMode.MEAL_PHOTO
                    }
                    onAnalyzeBitmap(bitmap, mode)
                }
            }
        }
    }

    BackHandler(enabled = analysisState !is ScanAnalysisState.Idle) {
        onClearAnalysis()
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        when (analysisState) {
            is ScanAnalysisState.Idle -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 680.dp)
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    ModeToggleBar(
                        activeMode = activeMode,
                        onModeSelected = { activeMode = it }
                    )

                    if (activeMode == ScanMode.TEXT_LOG) {
                        DescribeFoodPane(
                            onAnalyzeText = onAnalyzeText,
                            onPickPhoto = {
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            modifier = Modifier.weight(1f)
                        )
                    } else {
                        CameraScannerPane(
                            mode = activeMode,
                            hasCameraPermission = hasCameraPermission,
                            permissionDeniedOnce = permissionDeniedOnce,
                            onRequestPermission = { permissionLauncher.launch(Manifest.permission.CAMERA) },
                            onPickPhoto = {
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            onPhotoCaptured = { bitmap -> onAnalyzeBitmap(bitmap, activeMode) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            is ScanAnalysisState.Analyzing -> {
                AnalyzingPane(
                    mode = analysisState.mode,
                    statusMessage = analysisState.statusMessage,
                    previewBitmap = analysisState.previewBitmap,
                    onCancel = onClearAnalysis
                )
            }

            is ScanAnalysisState.Result -> {
                AnalysisResultPane(
                    draft = analysisState.draft,
                    previewBitmap = analysisState.previewBitmap,
                    isSaving = isSaving,
                    onLogMeal = onLogMeal,
                    onScanAgain = onClearAnalysis
                )
            }

            is ScanAnalysisState.Error -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 520.dp)
                        .padding(24.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    InlineErrorBanner(message = analysisState.message)
                    Spacer(modifier = Modifier.height(20.dp))
                    if (analysisState.canRetrySameInput) {
                        Button(
                            onClick = onRetryAnalysis,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("scan_retry_button")
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Try Again")
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        OutlinedButton(
                            onClick = onClearAnalysis,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("scan_new_button")
                        ) {
                            Icon(Icons.Rounded.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("New Scan")
                        }
                    } else {
                        Button(
                            onClick = onClearAnalysis,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("scan_retry_button")
                        ) {
                            Icon(Icons.Rounded.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("New Scan")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ModeToggleBar(
    activeMode: ScanMode,
    onModeSelected: (ScanMode) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            ScanMode.entries.forEach { mode ->
                val selected = mode == activeMode
                Surface(
                    onClick = { onModeSelected(mode) },
                    shape = RoundedCornerShape(12.dp),
                    color = if (selected) MaterialTheme.colorScheme.surface else Color.Transparent,
                    shadowElevation = if (selected) 1.dp else 0.dp,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("scan_mode_${mode.name.lowercase()}")
                ) {
                    Text(
                        text = when (mode) {
                            ScanMode.MEAL_PHOTO -> "Meal Photo"
                            ScanMode.LABEL_SCAN -> "Label"
                            ScanMode.TEXT_LOG -> "Describe"
                        },
                        style = MaterialTheme.typography.labelLarge,
                        color = if (selected) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(vertical = 12.dp, horizontal = 6.dp),
                        maxLines = 1
                    )
                }
            }
        }
    }
}

private suspend fun decodeSoftwareBitmap(context: Context, uri: Uri): Bitmap? =
    withContext(Dispatchers.IO) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val source = ImageDecoder.createSource(context.contentResolver, uri)
                ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                    val maxSide = maxOf(info.size.width, info.size.height)
                    if (maxSide > 1600) {
                        val scale = 1600f / maxSide.toFloat()
                        decoder.setTargetSize(
                            (info.size.width * scale).roundToInt().coerceAtLeast(1),
                            (info.size.height * scale).roundToInt().coerceAtLeast(1)
                        )
                    }
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                }
            } else {
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream)
                }
            }
        } catch (e: Exception) {
            Log.e(SCAN_TAG, "Failed to decode gallery image", e)
            null
        }
    }
