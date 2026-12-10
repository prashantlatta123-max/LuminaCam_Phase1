package com.luminacam.pro.ui.screens

import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import android.view.TextureView
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.luminacam.pro.camera.Camera2Controller
import com.luminacam.pro.model.*
import com.luminacam.pro.ui.components.VivoPortraitPanel
import com.luminacam.pro.ui.theme.*
import com.luminacam.pro.viewmodel.CameraViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

@Composable
fun CameraScreen(
    viewModel: CameraViewModel,
    cameraController: Camera2Controller
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsState()
    val processing by viewModel.processingStatus.collectAsState()
    val lastSavedUri by viewModel.lastSavedUri.collectAsState()

    var focusPoint by remember { mutableStateOf<Offset?>(null) }
    var textureViewRef by remember { mutableStateOf<TextureView?>(null) }
    var resumeTrigger by remember { mutableIntStateOf(0) }
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                resumeTrigger++
            } else if (event == Lifecycle.Event.ON_PAUSE) {
                cameraController.stop()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            cameraController.stop()
        }
    }

    // Restart camera cleanly when switching front/rear, ultrawide, or returning from background
    LaunchedEffect(uiState.isFrontCamera, uiState.activeLensLabel, resumeTrigger, uiState.showSettings) {
        if (uiState.showSettings) return@LaunchedEffect
        val tv = textureViewRef ?: return@LaunchedEffect
        val diag = uiState.diagnostics
        when {
            uiState.isFrontCamera -> {
                cameraController.start(tv, diag.frontCameraId, front = true)
            }
            uiState.activeLensLabel == "0.5" && diag.ultraWideCameraId != null -> {
                cameraController.start(tv, diag.ultraWideCameraId, front = false)
            }
            else -> {
                cameraController.start(tv, diag.rearCameraId, front = false)
                val zoomVal = when (uiState.activeLensLabel) {
                    "2x" -> 2.0f
                    else -> 1.0f
                }
                cameraController.setZoom(zoomVal)
            }
        }
    }

    LaunchedEffect(uiState.flash) {
        cameraController.setFlash(uiState.flash)
    }

    LaunchedEffect(uiState.portraitConfig.focalLength, uiState.activeMode) {
        if (uiState.activeMode == CameraMode.PORTRAIT) {
            cameraController.setZoom(uiState.portraitConfig.focalLength.zoomFactor)
        }
    }

    LaunchedEffect(focusPoint) {
        if (focusPoint != null) {
            delay(1300)
            focusPoint = null
        }
    }

    if (uiState.showSettings) {
        SettingsScreen(
            settings = uiState.settings,
            diagnostics = uiState.diagnostics,
            onUpdateSettings = { viewModel.updateSettings(it) },
            onBack = { viewModel.openSettings(false) }
        )
        return
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MotoCharcoalBg)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // 1. TOP BAR (Matches Moto G31 stock UI: Flash, Timer, 3:4, HDR+, Settings + Down Chevron)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { viewModel.cycleFlash() }) {
                        Icon(
                            imageVector = when (uiState.flash) {
                                FlashSetting.OFF -> Icons.Rounded.FlashOff
                                FlashSetting.AUTO -> Icons.Rounded.FlashAuto
                                FlashSetting.ON -> Icons.Rounded.FlashOn
                            },
                            contentDescription = "Flash",
                            tint = if (uiState.flash == FlashSetting.OFF) Color.White else MotoOlivePill
                        )
                    }

                    IconButton(onClick = { viewModel.cycleTimer() }) {
                        if (uiState.timer == TimerSetting.OFF) {
                            Icon(Icons.Rounded.TimerOff, contentDescription = "Timer", tint = Color.White)
                        } else {
                            Text(
                                text = uiState.timer.label,
                                color = MotoOlivePill,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp
                            )
                        }
                    }

                    TextButton(onClick = { viewModel.cycleAspectRatio() }) {
                        Text(
                            text = uiState.aspectRatio.label,
                            color = Color.White,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    TextButton(onClick = { viewModel.cycleHdr() }) {
                        Text(
                            text = uiState.hdrMode.label,
                            color = if (uiState.hdrMode == HdrMode.OFF) Color.Gray else MotoOlivePill,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    IconButton(onClick = { viewModel.openSettings(true) }) {
                        Icon(Icons.Rounded.Settings, contentDescription = "Settings", tint = Color.White)
                    }
                }

                // Subtle Moto downward drawer indicator chevron
                Icon(
                    imageVector = Icons.Rounded.KeyboardArrowDown,
                    contentDescription = "Quick Drawer",
                    tint = Color(0xAAFFFFFF),
                    modifier = Modifier
                        .size(20.dp)
                        .clickable { viewModel.openSettings(true) }
                )
            }

            // 2. ROUNDED VIEWFINDER PREVIEW (Matches Moto G31 rounded preview canvas)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(horizontal = 4.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(Color.Black)
                    .pointerInput(uiState.settings.tapToFocus) {
                        detectTapGestures { offset ->
                            if (uiState.settings.tapToFocus && size.width > 0 && size.height > 0) {
                                focusPoint = offset
                                cameraController.tapToFocus(
                                    offset.x / size.width.toFloat(),
                                    offset.y / size.height.toFloat()
                                )
                            }
                        }
                    }
            ) {
                AndroidView(
                    factory = { ctx ->
                        TextureView(ctx).also { tv ->
                            textureViewRef = tv
                            cameraController.start(tv, uiState.diagnostics.rearCameraId, front = false)
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )

                // Rule of Thirds Grid
                if (uiState.settings.showGridLines) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val lineColor = Color(0x33FFFFFF)
                        drawLine(lineColor, Offset(size.width / 3f, 0f), Offset(size.width / 3f, size.height), 1f)
                        drawLine(lineColor, Offset(2f * size.width / 3f, 0f), Offset(2f * size.width / 3f, size.height), 1f)
                        drawLine(lineColor, Offset(0f, size.height / 3f), Offset(size.width, size.height / 3f), 1f)
                        drawLine(lineColor, Offset(0f, 2f * size.height / 3f), Offset(size.width, 2f * size.height / 3f), 1f)
                    }
                }

                // Tap-to-Focus Olive-Gold Ring
                focusPoint?.let { pt ->
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        drawCircle(
                            color = MotoOlivePill,
                            radius = 34.dp.toPx(),
                            center = pt,
                            style = Stroke(width = 2.dp.toPx())
                        )
                    }
                }

                // Live Processing Banner at Top of Viewfinder
                if (processing.isProcessing) {
                    Row(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = 12.dp)
                            .clip(RoundedCornerShape(20.dp))
                            .background(Color(0xCC161712))
                            .border(1.dp, MotoOlivePill, RoundedCornerShape(20.dp))
                            .padding(horizontal = 14.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CircularProgressIndicator(
                            progress = { processing.progress / 100f },
                            color = MotoOlivePill,
                            trackColor = Color(0x44FFFFFF),
                            strokeWidth = 2.5.dp,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "${processing.progress}% • ${processing.stageTitle}",
                            color = Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                // Countdown Overlay
                if (uiState.countdownSeconds > 0) {
                    Text(
                        text = "${uiState.countdownSeconds}",
                        color = MotoOlivePill,
                        fontSize = 72.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.align(Alignment.Center)
                    )
                }

                // BOTTOM INSIDE VIEWFINDER: Either Vivo Portrait Panel OR Moto Lens/Filter Controls
                if (uiState.activeMode == CameraMode.PORTRAIT) {
                    VivoPortraitPanel(
                        config = uiState.portraitConfig,
                        activeTab = uiState.activePortraitTab,
                        waitLockEnabled = uiState.settings.waitForPortraitLock,
                        onSelectFocalLength = { viewModel.selectFocalLength(it) },
                        onToggleTab = { viewModel.togglePortraitTab(it) },
                        onSelectBokehLens = { viewModel.selectBokehLens(it) },
                        onChangeAperture = { viewModel.setAperture(it) },
                        onToggleCineFlare = { viewModel.toggleCineFlare() },
                        onSelectColorStyle = { viewModel.selectColorStyle(it) },
                        onToggleRawLighting = { viewModel.toggleRawLighting() },
                        onChangeShadowTone = { viewModel.setShadowTone(it) },
                        onSelectAuraFill = { viewModel.selectAuraFill(it) },
                        onChangeRetouch = { viewModel.setRetouchStrength(it) },
                        onToggleWaitLock = {
                            viewModel.updateSettings { it.copy(waitForPortraitLock = !it.waitForPortraitLock) }
                        },
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 12.dp)
                    )
                } else {
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .padding(bottom = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        // Optional Quick Vivo Film Filter Strip
                        if (uiState.showQuickFilterBar) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 6.dp)
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                VivoColorStyle.entries.take(10).forEach { style ->
                                    val selected = uiState.portraitConfig.colorStyle == style
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(if (selected) MotoOlivePill else Color(0xBB161712))
                                            .clickable { viewModel.selectColorStyle(style) }
                                            .padding(horizontal = 10.dp, vertical = 5.dp)
                                    ) {
                                        Text(
                                            text = style.title,
                                            color = if (selected) MotoOlivePillText else Color.White,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                            }
                        }

                        // Exact Moto Viewfinder Bottom Controls: Left Vision/RAW, Center Macro/0.5/1x, Right Filters
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // Left: RAW Lighting Quick Icon
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(Color(0x66000000))
                                    .clickable {
                                        viewModel.toggleRawLighting()
                                        viewModel.showToast(
                                            if (!uiState.portraitConfig.rawLighting) "RAW Lighting ON" else "RAW Lighting OFF"
                                        )
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CenterFocusStrong,
                                    contentDescription = "RAW Lighting",
                                    tint = if (uiState.portraitConfig.rawLighting) MotoOlivePill else Color.White,
                                    modifier = Modifier.size(20.dp)
                                )
                            }

                            // Center: Macro Flower | 0.5 | 1x | 2x
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.LocalFlorist,
                                    contentDescription = "Macro",
                                    tint = if (uiState.activeLensLabel == "Macro") MotoOlivePill else Color.White,
                                    modifier = Modifier
                                        .size(22.dp)
                                        .clickable {
                                            viewModel.setLensLabel("Macro")
                                            viewModel.showToast("Macro Focus Mode")
                                        }
                                )
                                LensZoomChip("0.5", uiState.activeLensLabel == "0.5") {
                                    viewModel.setLensLabel("0.5")
                                }
                                LensZoomChip("1x", uiState.activeLensLabel == "1x") {
                                    viewModel.setLensLabel("1x")
                                }
                                LensZoomChip("2x", uiState.activeLensLabel == "2x") {
                                    viewModel.setLensLabel("2x")
                                }
                            }

                            // Right: 3-Circle Filters Icon
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(Color(0x66000000))
                                    .clickable { viewModel.toggleQuickFilterBar() },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Filter,
                                    contentDescription = "Vivo Styles",
                                    tint = if (uiState.showQuickFilterBar) MotoOlivePill else Color.White,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }

            // 3. MODE CAROUSEL (Matches Moto Olive-Gold Pill)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 14.dp, bottom = 10.dp)
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                CameraMode.entries.forEach { mode ->
                    val selected = uiState.activeMode == mode
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(22.dp))
                            .background(if (selected) MotoOlivePill else Color.Transparent)
                            .clickable { viewModel.selectMode(mode) }
                            .padding(horizontal = 16.dp, vertical = 7.dp)
                    ) {
                        Text(
                            text = mode.label,
                            color = if (selected) MotoOlivePillText else Color(0xDDFFFFFF),
                            fontSize = 15.sp,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                        )
                    }
                }
            }

            // 4. BOTTOM SHUTTER ROW (Flip Camera | Moto White Shutter + Progress Ring | Gallery Thumbnail)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 36.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Left: Flip Camera Circular Button (#393B2F)
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(MotoOliveControlBg)
                        .clickable { viewModel.toggleFrontCamera() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FlipCameraAndroid,
                        contentDescription = "Flip Camera",
                        tint = Color.White,
                        modifier = Modifier.size(24.dp)
                    )
                }

                // Center: Moto Shutter Button with Live Olive-Gold Progress / Lock Ring
                val animatedProgress by animateFloatAsState(
                    targetValue = if (processing.isProcessing) processing.progress / 100f else 0f,
                    label = "shutterProgress"
                )
                val locked = processing.isProcessing && uiState.settings.waitForPortraitLock

                Box(
                    modifier = Modifier
                        .size(78.dp)
                        .clickable {
                            viewModel.requestShutter {
                                cameraController.capturePhoto()
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        drawCircle(
                            color = Color(0x55FFFFFF),
                            style = Stroke(width = 4.dp.toPx())
                        )
                        if (processing.isProcessing) {
                            drawArc(
                                color = MotoOlivePill,
                                startAngle = -90f,
                                sweepAngle = animatedProgress * 360f,
                                useCenter = false,
                                style = Stroke(width = 4.5.dp.toPx(), cap = StrokeCap.Round)
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .size(62.dp)
                            .clip(CircleShape)
                            .background(if (locked) Color(0xFF9EA095) else Color.White),
                        contentAlignment = Alignment.Center
                    ) {
                        if (locked) {
                            Text(
                                text = "${processing.progress}%",
                                color = MotoCharcoalBg,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                // Right: Circular Gallery Thumbnail with Olive-Gold Ring
                GalleryThumbnailButton(
                    uri = lastSavedUri,
                    processingProgress = if (processing.isProcessing) processing.progress / 100f else 0f,
                    onClick = {
                        val intent = Intent(Intent.ACTION_VIEW).apply {
                            if (lastSavedUri != null) {
                                setDataAndType(lastSavedUri, "image/*")
                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            } else {
                                type = "image/*"
                            }
                        }
                        runCatching { context.startActivity(intent) }
                    }
                )
            }
        }

        // MORE MODES OVERLAY (Matches Screenshot 1000450233.png)
        if (uiState.activeMode == CameraMode.MORE) {
            MoreModesOverlay(
                onSelectMode = { viewModel.selectMode(it) },
                onOpenSettings = { viewModel.openSettings(true) },
                onShowMessage = { viewModel.showToast(it) },
                modifier = Modifier
                    .fillMaxSize()
                    .padding(bottom = 148.dp)
            )
        }

        // Subtle Floating Toast Pill
        uiState.toastMessage?.let { msg ->
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 68.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(Color(0xDD21221B))
                    .border(1.dp, MotoOlivePill.copy(alpha = 0.6f), RoundedCornerShape(20.dp))
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                Text(text = msg, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Medium)
            }
        }
    }
}

@Composable
private fun LensZoomChip(label: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(34.dp)
            .clip(CircleShape)
            .background(if (selected) Color(0x55000000) else Color.Transparent)
            .border(
                width = if (selected) 1.5.dp else 0.dp,
                color = if (selected) Color.White else Color.Transparent,
                shape = CircleShape
            )
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = Color.White,
            fontSize = 12.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
        )
    }
}

@Composable
private fun GalleryThumbnailButton(
    uri: Uri?,
    processingProgress: Float,
    onClick: () -> Unit
) {
    val context = LocalContext.current
    var thumbBitmap by remember { mutableStateOf<android.graphics.Bitmap?>(null) }

    LaunchedEffect(uri) {
        if (uri != null) {
            thumbBitmap = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openInputStream(uri)?.use { stream ->
                        val opts = BitmapFactory.Options().apply { inSampleSize = 8 }
                        BitmapFactory.decodeStream(stream, null, opts)
                    }
                }.getOrNull()
            }
        }
    }

    Box(
        modifier = Modifier
            .size(50.dp)
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        if (processingProgress > 0f) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawArc(
                    color = MotoOlivePill,
                    startAngle = -90f,
                    sweepAngle = processingProgress * 360f,
                    useCenter = false,
                    style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
                )
            }
        }
        Box(
            modifier = Modifier
                .size(42.dp)
                .clip(CircleShape)
                .background(MotoOliveControlBg),
            contentAlignment = Alignment.Center
        ) {
            val bmp = thumbBitmap
            if (bmp != null) {
                Image(
                    bitmap = bmp.asImageBitmap(),
                    contentDescription = "Gallery",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Icon(
                    imageVector = Icons.Rounded.Photo,
                    contentDescription = "Gallery",
                    tint = Color.LightGray,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}
