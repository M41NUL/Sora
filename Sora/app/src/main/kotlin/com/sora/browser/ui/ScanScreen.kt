// File: ScanScreen.kt
// Owner: MAINUL (CODEX-M41NUL)
// GitHub: M41NUL
// Description: Full-screen QR / barcode scan page (CameraX + ML Kit) with result card

package com.sora.browser.ui

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.util.Patterns
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import com.google.mlkit.vision.barcode.BarcodeScanner
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.common.InputImage
import com.sora.browser.util.UrlUtils
import java.util.concurrent.Executors
import androidx.camera.core.FocusMeteringAction
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.IntOffset
import kotlinx.coroutines.delay
import java.util.concurrent.TimeUnit
import kotlin.math.roundToInt

@Composable
fun ScanScreen(
    accent: Color,
    onOpen: (String) -> Unit,
    onOpenInNewTab: (String) -> Unit,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val haptic = LocalHapticFeedback.current

    var hasPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var found by remember { mutableStateOf<String?>(null) }
    var torch by remember { mutableStateOf(false) }
    var zoomRatio by remember { mutableFloatStateOf(1f) }
    var camera by remember { mutableStateOf<Camera?>(null) }

    val scanner = remember { BarcodeScanning.getClient() }
    DisposableEffect(Unit) { onDispose { scanner.close() } }

    val executor = remember { Executors.newSingleThreadExecutor() }
    DisposableEffect(Unit) { onDispose { executor.shutdown() } }

    fun onCode(value: String) {
        if (found != null) return
        found = value
        torch = false
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
    }

    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        hasPermission = it
    }
    val pickLauncher = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) scanFromImage(context, uri, scanner) { onCode(it) }
    }
    LaunchedEffect(Unit) {
        if (!hasPermission) permissionLauncher.launch(Manifest.permission.CAMERA)
    }

    val previewView = remember {
        PreviewView(context).apply {
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
            scaleType = PreviewView.ScaleType.FILL_CENTER
        }
    }

    DisposableEffect(hasPermission) {
        if (!hasPermission) return@DisposableEffect onDispose { }
        val future = ProcessCameraProvider.getInstance(context)
        future.addListener({
            runCatching {
                val provider = future.get()
                val preview = Preview.Builder().build().also {
                    it.setSurfaceProvider(previewView.surfaceProvider)
                }
                val analysis = ImageAnalysis.Builder()
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .build()
                analysis.setAnalyzer(executor) { proxy ->
                    if (found != null) proxy.close() else analyzeFrame(proxy, scanner) { onCode(it) }
                }
                provider.unbindAll()
                camera = provider.bindToLifecycle(
                    lifecycleOwner, CameraSelector.DEFAULT_BACK_CAMERA, preview, analysis
                )
            }.onFailure {
                Toast.makeText(context, "Camera isn't available", Toast.LENGTH_SHORT).show()
            }
        }, ContextCompat.getMainExecutor(context))
        onDispose {
            camera = null
            runCatching { future.get().unbindAll() }
        }
    }

    LaunchedEffect(torch, camera) { camera?.cameraControl?.enableTorch(torch) }
    LaunchedEffect(camera) { zoomRatio = 1f }

    val noRipple = remember { MutableInteractionSource() }
    var focusTap by remember { mutableStateOf<Offset?>(null) }
    LaunchedEffect(focusTap) {
        if (focusTap != null) {
            delay(900)
            focusTap = null
        }
    }

    // pinch = zoom, double tap = 1x / 2x, single tap = focus (like a phone camera)
    val gestures = Modifier
        .pointerInput(camera) {
            detectTransformGestures { _, _, change, _ ->
                val cam = camera ?: return@detectTransformGestures
                if (change == 1f) return@detectTransformGestures
                val state = cam.cameraInfo.zoomState.value
                val max = state?.maxZoomRatio ?: 1f
                val min = state?.minZoomRatio ?: 1f
                val next = (zoomRatio * change).coerceIn(min, max)
                zoomRatio = next
                cam.cameraControl.setZoomRatio(next)
            }
        }
        .pointerInput(camera) {
            detectTapGestures(
                onDoubleTap = {
                    val cam = camera ?: return@detectTapGestures
                    val max = cam.cameraInfo.zoomState.value?.maxZoomRatio ?: 1f
                    val target = if (zoomRatio > 1.5f) 1f else minOf(2f, max)
                    zoomRatio = target
                    cam.cameraControl.setZoomRatio(target)
                },
                onTap = { point ->
                    val cam = camera ?: return@detectTapGestures
                    focusTap = point
                    runCatching {
                        val meter = previewView.meteringPointFactory.createPoint(point.x, point.y)
                        cam.cameraControl.startFocusAndMetering(
                            FocusMeteringAction.Builder(meter)
                                .setAutoCancelDuration(3, TimeUnit.SECONDS)
                                .build()
                        )
                    }
                }
            )
        }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .blockTouches()
    ) {
        if (hasPermission) {
            AndroidView(factory = { previewView }, modifier = Modifier.fillMaxSize())
        }

        if (found != null) {
            // result shown: dim everything, tapping scans again
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.6f))
                    .clickable(interactionSource = noRipple, indication = null) { found = null }
            )
        } else if (hasPermission) {
            // dark scrim with a clear window where the frame is
            Canvas(
                Modifier
                    .fillMaxSize()
                    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
            ) {
                drawRect(Color.Black.copy(alpha = 0.5f))
                val side = size.width * 0.8f
                drawRect(
                    color = Color.Black,
                    topLeft = Offset((size.width - side) / 2f, (size.height - side) / 2f),
                    size = Size(side, side),
                    blendMode = BlendMode.Clear
                )
            }
            Box(Modifier.fillMaxSize().then(gestures))
        }

        if (hasPermission) {
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .fillMaxWidth(0.8f)
                    .aspectRatio(1f)
            ) {
                ScanFrame(locked = found != null, accent = accent, modifier = Modifier.fillMaxSize())
                if (found == null && zoomRatio > 1.05f) {
                    Text(
                        text = String.format(java.util.Locale.US, "%.1fx", zoomRatio),
                        color = Color.White,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 14.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.45f))
                            .padding(horizontal = 12.dp, vertical = 5.dp)
                    )
                }
            }
            focusTap?.let { point ->
                var shown by remember(point) { mutableStateOf(false) }
                LaunchedEffect(point) { shown = true }
                val ring by animateFloatAsState(if (shown) 1f else 0f, tween(220), label = "focusRing")
                Box(
                    modifier = Modifier
                        .offset { IntOffset((point.x - 34.dp.toPx()).roundToInt(), (point.y - 34.dp.toPx()).roundToInt()) }
                        .size(68.dp)
                        .graphicsLayer {
                            val sc = 1.35f - 0.35f * ring
                            scaleX = sc
                            scaleY = sc
                        }
                        .border(1.5.dp, Color.White, RoundedCornerShape(6.dp))
                )
            }
        } else {
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(horizontal = 32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text(
                    "Camera access is needed to scan codes",
                    color = Color.White,
                    fontSize = 15.sp,
                    textAlign = TextAlign.Center
                )
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color.White)
                        .clickable(interactionSource = noRipple, indication = null) {
                            permissionLauncher.launch(Manifest.permission.CAMERA)
                        }
                        .padding(horizontal = 24.dp, vertical = 11.dp)
                ) {
                    Text("Allow camera", color = Color.Black, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                }
            }
        }

        // top bar: back + centered title
        Row(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clickable(interactionSource = noRipple, indication = null, onClick = onClose),
                contentAlignment = Alignment.CenterStart
            ) {
                Icon(MenuIcons.Back, "Back", tint = Color.White, modifier = Modifier.size(28.dp))
            }
            Text(
                text = "Scan",
                color = Color.White,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(40.dp))
        }

        // hint + bottom actions
        if (found == null) {
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 24.dp)
                    .padding(bottom = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                if (hasPermission) {
                    Text(
                        text = "Scan any QR code or barcode",
                        color = Color.White,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Medium,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(36.dp))
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    if (hasPermission) {
                        ScanAction(MenuIcons.Flashlight, "Flash", torch, accent) { torch = !torch }
                    } else {
                        Spacer(Modifier.width(56.dp))
                    }
                    ScanAction(MenuIcons.Gallery, "Gallery", false, accent) {
                        pickLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    }
                }
            }
        }

        // result card
        found?.let { value ->
            ResultCard(
                value = value,
                modifier = Modifier.align(Alignment.BottomCenter),
                onOpen = { onOpen(value) },
                onNewTab = { onOpenInNewTab(value) }
            )
        }
    }
}

// ---------- pieces ----------

@Composable
private fun ScanFrame(locked: Boolean, accent: Color, modifier: Modifier) {
    val frameColor by animateColorAsState(if (locked) accent else Color.White, label = "frame")
    val t by rememberInfiniteTransition(label = "scan").animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(2200, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "line"
    )
    val lineColor = Color(0xFF3D5AFE)
    Canvas(modifier) {
        val len = 18.dp.toPx()
        val sw = 3.5.dp.toPx()
        val inset = sw / 2f
        val w = size.width
        val h = size.height
        val stroke = Stroke(width = sw, join = StrokeJoin.Miter)

        fun corner(x: Float, y: Float, dx: Float, dy: Float) {
            val path = Path().apply {
                moveTo(x, y + dy * len)
                lineTo(x, y)
                lineTo(x + dx * len, y)
            }
            drawPath(path, frameColor, style = stroke)
        }
        corner(inset, inset, 1f, 1f)
        corner(w - inset, inset, -1f, 1f)
        corner(inset, h - inset, 1f, -1f)
        corner(w - inset, h - inset, -1f, -1f)

        if (!locked) {
            val y = 16.dp.toPx() + t * (h - 32.dp.toPx())
            val from = Offset(10.dp.toPx(), y)
            val to = Offset(w - 10.dp.toPx(), y)
            val glow = Brush.horizontalGradient(
                listOf(Color.Transparent, lineColor.copy(alpha = 0.35f), Color.Transparent),
                startX = from.x, endX = to.x
            )
            val core = Brush.horizontalGradient(
                listOf(Color.Transparent, lineColor, Color.Transparent),
                startX = from.x, endX = to.x
            )
            drawLine(glow, from, to, 8.dp.toPx(), StrokeCap.Round)
            drawLine(core, from, to, 2.dp.toPx(), StrokeCap.Round)
        }
    }
}

@Composable
private fun ScanAction(icon: ImageVector, label: String, active: Boolean, accent: Color, onClick: () -> Unit) {
    val source = remember { MutableInteractionSource() }
    Column(
        modifier = Modifier.clickable(interactionSource = source, indication = null, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(56.dp)
                .clip(CircleShape)
                .background(if (active) accent else Color(0xFFEDEDF2)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                icon, label,
                tint = if (active) Color.White else Color(0xFF4A4A55),
                modifier = Modifier.size(26.dp)
            )
        }
        Spacer(Modifier.height(10.dp))
        Text(label, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun ResultCard(
    value: String,
    modifier: Modifier,
    onOpen: () -> Unit,
    onNewTab: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val source = remember { MutableInteractionSource() }
    val isLink = remember(value) {
        !value.any { it.isWhitespace() } &&
            (value.startsWith("http://") || value.startsWith("https://") || Patterns.WEB_URL.matcher(value).matches())
    }
    val host = remember(value) {
        UrlUtils.host(if (value.startsWith("http")) value else "https://$value")
    }

    Column(
        modifier = modifier
            .navigationBarsPadding()
            .padding(10.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(colors.surface)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row {
            Text(
                if (isLink) "Link found" else "Text found",
                color = colors.onSurfaceVariant,
                fontSize = 12.sp,
                modifier = Modifier.weight(1f)
            )
            Text("Tap the camera to scan again", color = colors.onSurfaceVariant, fontSize = 12.sp)
        }

        if (isLink) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                FaviconTile(title = host, domain = host, size = 44.dp)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        host, color = colors.onSurface, fontSize = 15.sp,
                        fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        value, color = colors.onSurfaceVariant, fontSize = 12.5.sp,
                        maxLines = 1, overflow = TextOverflow.Ellipsis
                    )
                }
            }
        } else {
            Text(
                text = value,
                color = colors.onSurface,
                fontSize = 14.sp,
                maxLines = 4,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(colors.surfaceVariant)
                    .padding(12.dp)
            )
        }

        // plain-text actions (no buttons): Open / Search, New tab, Copy, Share
        HorizontalDivider(color = colors.outlineVariant)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(28.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextAction(if (isLink) "Open" else "Search", strong = true, source = source, onClick = onOpen)
            if (isLink) TextAction("New tab", strong = false, source = source, onClick = onNewTab)
            TextAction("Copy", strong = false, source = source) {
                clipboard.setText(AnnotatedString(value))
                Toast.makeText(context, "Copied", Toast.LENGTH_SHORT).show()
            }
            TextAction("Share", strong = false, source = source) {
                val send = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, value)
                }
                runCatching { context.startActivity(Intent.createChooser(send, null)) }
            }
        }
    }
}

@Composable
private fun TextAction(
    text: String,
    strong: Boolean,
    source: MutableInteractionSource,
    onClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Text(
        text,
        modifier = Modifier
            .clickable(interactionSource = source, indication = null, onClick = onClick)
            .padding(vertical = 6.dp),
        color = colors.onSurface,
        fontSize = 15.sp,
        fontWeight = if (strong) FontWeight.SemiBold else FontWeight.Medium
    )
}

// ---------- scanning ----------

@androidx.annotation.OptIn(ExperimentalGetImage::class)
private fun analyzeFrame(proxy: ImageProxy, scanner: BarcodeScanner, onCode: (String) -> Unit) {
    val media = proxy.image
    if (media == null) {
        proxy.close()
        return
    }
    val input = InputImage.fromMediaImage(media, proxy.imageInfo.rotationDegrees)
    scanner.process(input)
        .addOnSuccessListener { list ->
            list.firstNotNullOfOrNull { it.rawValue?.takeIf { v -> v.isNotBlank() } }?.let(onCode)
        }
        .addOnCompleteListener { proxy.close() }
}

private fun scanFromImage(context: Context, uri: Uri, scanner: BarcodeScanner, onCode: (String) -> Unit) {
    val image = runCatching { InputImage.fromFilePath(context, uri) }.getOrNull()
    if (image == null) {
        Toast.makeText(context, "Couldn't read that image", Toast.LENGTH_SHORT).show()
        return
    }
    scanner.process(image)
        .addOnSuccessListener { list ->
            val value = list.firstNotNullOfOrNull { it.rawValue?.takeIf { v -> v.isNotBlank() } }
            if (value != null) onCode(value)
            else Toast.makeText(context, "No code found in that image", Toast.LENGTH_SHORT).show()
        }
        .addOnFailureListener {
            Toast.makeText(context, "Couldn't scan that image", Toast.LENGTH_SHORT).show()
        }
}
