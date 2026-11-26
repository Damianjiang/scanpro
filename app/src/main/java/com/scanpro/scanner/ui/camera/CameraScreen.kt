package com.scanpro.scanner.ui.camera

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import android.view.Surface
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.AspectRatio
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.FlashOff
import androidx.compose.material.icons.outlined.FlashOn
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Grid3x3
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.navigation.NavController
import com.scanpro.scanner.data.ScanFilter
import com.scanpro.scanner.data.SettingsStore
import com.scanpro.scanner.ui.MainViewModel
import com.scanpro.scanner.ui.components.LoadingPill
import com.scanpro.scanner.ui.nav.Routes
import com.scanpro.scanner.ui.theme.CameraBlack
import com.scanpro.scanner.ui.theme.MotionSpec
import com.scanpro.scanner.util.ImageOps
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.round

private enum class CaptureMode(val label: String) {
    SINGLE("单张"),
    BATCH("连拍"),
    EXAM("试卷"),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CameraScreen(vm: MainViewModel, nav: NavController) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current

    val startInExam = remember { vm.consumeExamPreference() }
    val startInBatch = remember { vm.consumeBatchPreference() || SettingsStore.settings.defaultBatch }
    var mode by remember {
        mutableStateOf(
            when {
                startInExam -> CaptureMode.EXAM
                startInBatch -> CaptureMode.BATCH
                else -> CaptureMode.SINGLE
            },
        )
    }
    var batchDocId by remember { mutableStateOf<String?>(null) }
    var batchCount by remember { mutableIntStateOf(0) }
    var processing by remember { mutableStateOf(false) }
    var importSheet by remember { mutableStateOf(false) }
    var pending by remember { mutableIntStateOf(0) }
    var finishWhenIdle by remember { mutableStateOf(false) }
    val batchLock = remember { Mutex() }
    var toast by remember { mutableStateOf<String?>(null) }

    var hasPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED,
        )
    }
    var permissionAsked by remember { mutableStateOf(false) }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted -> hasPermission = granted; permissionAsked = true }

    LaunchedEffect(Unit) {
        if (!hasPermission && !permissionAsked) permissionLauncher.launch(Manifest.permission.CAMERA)
    }

    val previewView = remember {
        PreviewView(context).apply {
            scaleType = PreviewView.ScaleType.FIT_CENTER
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
        }
    }
    var imageCapture by remember { mutableStateOf<ImageCapture?>(null) }
    var camera by remember { mutableStateOf<Camera?>(null) }
    var zoomRatio by remember { mutableFloatStateOf(1f) }
    var minZoom by remember { mutableFloatStateOf(1f) }
    var maxZoom by remember { mutableFloatStateOf(4f) }
    var torchOn by remember { mutableStateOf(false) }
    var gridOn by remember { mutableStateOf(SettingsStore.settings.cameraGrid) }
    var errorText by remember { mutableStateOf<String?>(null) }
    val keepScreenOn = SettingsStore.settings.keepScreenOn
    val composeView = LocalView.current

    fun applyZoom(value: Float) {
        val target = value.coerceIn(minZoom, maxZoom)
        zoomRatio = target
        camera?.cameraControl?.setZoomRatio(target)
    }

    fun cycleZoom() {
        val next = when {
            zoomRatio < 1.35f -> 2f
            zoomRatio < 2.35f -> 3f
            else -> 1f
        }
        applyZoom(next)
    }

    DisposableEffect(keepScreenOn) {
        composeView.keepScreenOn = keepScreenOn
        onDispose { composeView.keepScreenOn = false }
    }

    DisposableEffect(Unit) {
        val window = (context as? Activity)?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, it.decorView) }
        controller?.isAppearanceLightStatusBars = false
        controller?.isAppearanceLightNavigationBars = false
        onDispose { }
    }

    LaunchedEffect(hasPermission) {
        if (!hasPermission) return@LaunchedEffect
        runCatching {
            val provider = withContext(Dispatchers.IO) { ProcessCameraProvider.getInstance(context).get() }
            val preview = Preview.Builder()
                .setTargetAspectRatio(AspectRatio.RATIO_4_3)
                .build()
                .also { it.setSurfaceProvider(previewView.surfaceProvider) }
            val capture = ImageCapture.Builder()
                .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                .setTargetAspectRatio(AspectRatio.RATIO_4_3)
                .setTargetRotation(previewView.display?.rotation ?: Surface.ROTATION_0)
                .build()
            provider.unbindAll()
            val bound = provider.bindToLifecycle(
                lifecycleOwner,
                CameraSelector.DEFAULT_BACK_CAMERA,
                preview,
                capture,
            )
            camera = bound
            imageCapture = capture
            val zoomState = bound.cameraInfo.zoomState.value
            minZoom = zoomState?.minZoomRatio ?: 1f
            maxZoom = (zoomState?.maxZoomRatio ?: 4f).coerceAtMost(8f)
            applyZoom(1f)
        }.onFailure { errorText = "相机启动失败" }
    }

    val flash = remember { Animatable(0f) }
    val shutterPulse = remember { Animatable(1f) }
    val thumbPulse = remember { Animatable(1f) }

    fun flashScreen() {
        scope.launch {
            flash.snapTo(0.72f)
            flash.animateTo(0f, MotionSpec.tweenSpec(300))
        }
    }

    fun openBatchDoc() {
        val id = batchDocId ?: return
        nav.navigate(Routes.batch(id)) {
            popUpTo(Routes.HOME) { inclusive = false }
            launchSingleTop = true
        }
    }

    fun finishBatch() {
        if (pending > 0) {
            finishWhenIdle = true
            toast = "正在保存剩余页"
            return
        }
        openBatchDoc()
    }

    suspend fun processAsBatchPage(path: String, pageNumber: Int, filter: ScanFilter) {
        val id = batchDocId ?: withContext(Dispatchers.IO) { vm.prepareBatchDoc(vm.targetDocId) }
            .also { batchDocId = it }
        val ok = withContext(Dispatchers.IO) {
            vm.appendAutoPage(path, id, 2200, filter)
        }
        if (ok) {
            toast = "第 $pageNumber 页已加入"
            scope.launch {
                thumbPulse.snapTo(1.18f)
                thumbPulse.animateTo(1f, MotionSpec.bouncySpec(220))
            }
        } else {
            batchCount = (batchCount - 1).coerceAtLeast(0)
            errorText = "这一页失败，请重拍"
        }
        File(path).delete()
    }

    fun enqueueBatch(path: String, filter: ScanFilter = SettingsStore.settings.defaultFilter) {
        batchCount += 1
        val pageNumber = batchCount
        pending += 1
        processing = false
        scope.launch {
            try {
                batchLock.withLock { processAsBatchPage(path, pageNumber, filter) }
            } finally {
                pending -= 1
                if (pending == 0 && finishWhenIdle) {
                    finishWhenIdle = false
                    openBatchDoc()
                }
            }
        }
    }

    val galleryLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            processing = true
            val path = withContext(Dispatchers.IO) {
                val f = File(context.cacheDir, "gal_${System.currentTimeMillis()}.jpg")
                if (!ImageOps.copyUriToFile(context, uri, f)) return@withContext null
                f.absolutePath
            }
            if (path == null) {
                processing = false
                errorText = "读取图片失败"
                return@launch
            }
            if (mode == CaptureMode.BATCH || mode == CaptureMode.EXAM) {
                enqueueBatch(path, if (mode == CaptureMode.EXAM) ScanFilter.EXAM else SettingsStore.settings.defaultFilter)
            } else {
                withContext(Dispatchers.IO) { ImageOps.normalizePhoto(path, 2800) }
                processing = false
                vm.setCaptured(path, vm.targetDocId)
                nav.navigate(Routes.CROP)
            }
        }
    }

    val fileLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments(),
    ) { uris ->
        if (uris.isEmpty()) return@rememberLauncherForActivityResult
        processing = true
        vm.importIncoming(uris, null) { id ->
            processing = false
            if (id != null) nav.navigate(Routes.doc(id))
            else errorText = "导入失败，请换一个文件试试"
        }
    }

    fun takePhoto() {
        val cap = imageCapture
        if (cap == null || processing) {
            errorText = if (cap == null) "相机还没准备好" else "正在保存上一页"
            return
        }
        processing = true
        haptics.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress)
        scope.launch {
            shutterPulse.snapTo(0.86f)
            shutterPulse.animateTo(1f, MotionSpec.bouncySpec(220))
        }
        flashScreen()

        val file = File(context.cacheDir, "cap_${System.currentTimeMillis()}.jpg")
        val options = ImageCapture.OutputFileOptions.Builder(file).build()
        cap.takePicture(
            options,
            ContextCompat.getMainExecutor(context),
            object : ImageCapture.OnImageSavedCallback {
                override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) {
                    if (mode == CaptureMode.BATCH || mode == CaptureMode.EXAM) {
                        enqueueBatch(
                            file.absolutePath,
                            if (mode == CaptureMode.EXAM) ScanFilter.EXAM else SettingsStore.settings.defaultFilter,
                        )
                        return
                    }
                    scope.launch {
                        withContext(Dispatchers.IO) {
                            ImageOps.normalizePhoto(file.absolutePath, 2800)
                        }
                        processing = false
                        vm.setCaptured(file.absolutePath, vm.targetDocId)
                        nav.navigate(Routes.CROP)
                    }
                }

                override fun onError(exception: ImageCaptureException) {
                    processing = false
                    errorText = "拍照失败：${exception.message}"
                }
            },
        )
    }

    LaunchedEffect(toast) {
        if (toast != null) {
            kotlinx.coroutines.delay(1400)
            toast = null
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(CameraBlack)) {
        if (hasPermission) {
            AndroidView(factory = { previewView }, modifier = Modifier.fillMaxSize())
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        detectTransformGestures { _, _, zoomChange, _ ->
                            applyZoom(zoomRatio * zoomChange)
                        }
                    },
            )
            Canvas(modifier = Modifier.fillMaxSize()) {
                if (gridOn) {
                    val stroke = 1.dp.toPx()
                    for (i in 1..2) {
                        val x = size.width * i / 3f
                        val y = size.height * i / 3f
                        drawLine(Color.White.copy(alpha = 0.2f), Offset(x, 0f), Offset(x, size.height), stroke)
                        drawLine(Color.White.copy(alpha = 0.2f), Offset(0f, y), Offset(size.width, y), stroke)
                    }
                }
            }
        } else {
            Column(
                modifier = Modifier.fillMaxSize().padding(32.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Icon(
                    Icons.Outlined.PhotoCamera,
                    contentDescription = null,
                    modifier = Modifier.size(64.dp),
                    tint = Color.White,
                )
                Spacer(Modifier.height(16.dp))
                Text("需要相机权限", color = Color.White, style = MaterialTheme.typography.bodyLarge)
                Spacer(Modifier.height(20.dp))
                Button(
                    onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                ) {
                    Text("授予相机权限")
                }
            }
        }

        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .height(190.dp)
                .background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.78f), Color.Transparent))),
        )
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(330.dp)
                .background(
                    Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.72f))),
                ),
        )

        Column(modifier = Modifier.fillMaxSize().systemBarsPadding()) {
            Row(
                modifier = Modifier.fillMaxWidth().height(58.dp).padding(horizontal = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = {
                    if (batchCount > 0) finishBatch() else nav.popBackStack()
                }) {
                    Icon(Icons.Outlined.Close, contentDescription = "关闭", tint = Color.White)
                }
                Spacer(Modifier.weight(1f))
                ModeSwitch(
                    mode = mode,
                    enabled = batchCount == 0 && !processing,
                    onSelect = { mode = it },
                )
                Spacer(Modifier.weight(1f))
                IconButton(onClick = {
                    torchOn = !torchOn
                    camera?.cameraControl?.enableTorch(torchOn)
                }) {
                    Icon(
                        if (torchOn) Icons.Outlined.FlashOn else Icons.Outlined.FlashOff,
                        contentDescription = "闪光灯",
                        tint = Color.White,
                    )
                }
                IconButton(onClick = {
                    val next = !gridOn
                    gridOn = next
                    SettingsStore.save(SettingsStore.settings.copy(cameraGrid = next))
                }) {
                    Icon(
                        Icons.Outlined.Grid3x3,
                        contentDescription = "网格",
                        tint = if (gridOn) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.7f),
                    )
                }
            }

            Spacer(Modifier.weight(1f))

            Spacer(Modifier.height(12.dp))

            AnimatedVisibility(
                visible = batchCount > 0,
                enter = fadeIn(MotionSpec.tweenSpec(180)) + scaleIn(initialScale = 0.96f, animationSpec = MotionSpec.tweenSpec(220)),
                exit = fadeOut(MotionSpec.tweenSpec(140)) + scaleOut(targetScale = 0.96f, animationSpec = MotionSpec.tweenSpec(160)),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 28.dp)
                        .background(Color.Black.copy(alpha = 0.42f), MaterialTheme.shapes.medium)
                        .padding(start = 14.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .graphicsLayer(scaleX = thumbPulse.value, scaleY = thumbPulse.value)
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.2f), MaterialTheme.shapes.extraSmall),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Outlined.PhotoCamera, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                    }
                    Spacer(Modifier.width(10.dp))
                    Text(
                        "已拍 $batchCount 页",
                        color = Color.White,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                    )
                    Spacer(Modifier.weight(1f))
                    Button(
                        onClick = { if (!processing) finishBatch() },
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                        shape = CircleShape,
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                        modifier = Modifier.height(36.dp),
                    ) {
                        Icon(Icons.Outlined.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("完成", fontSize = 12.sp)
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 30.dp, vertical = 18.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                ZoomShortcut(
                    zoom = zoomRatio,
                    enabled = hasPermission && imageCapture != null,
                    onClick = { cycleZoom() },
                )

                ShutterButton(
                    batchMode = mode != CaptureMode.SINGLE,
                    processing = processing,
                    enabled = hasPermission && imageCapture != null,
                    onClick = { takePhoto() },
                )

                GalleryShortcut {
                    importSheet = true
                }
            }
        }

        if (flash.value > 0f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.White.copy(alpha = flash.value)),
            )
        }

        AnimatedVisibility(
            visible = processing,
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 220.dp),
            enter = fadeIn(MotionSpec.tweenSpec(160)) + scaleIn(initialScale = 0.94f, animationSpec = MotionSpec.tweenSpec(200)),
            exit = fadeOut(MotionSpec.tweenSpec(140)) + scaleOut(targetScale = 0.96f, animationSpec = MotionSpec.tweenSpec(160)),
        ) {
            LoadingPill(
                text = if (mode != CaptureMode.SINGLE) "正在保存这一页" else "正在处理",
                dark = true,
            )
        }

        AnimatedVisibility(
            visible = toast != null,
            enter = fadeIn(MotionSpec.tweenSpec(180)) + scaleIn(initialScale = 0.94f, animationSpec = MotionSpec.tweenSpec(200)),
            exit = fadeOut(MotionSpec.tweenSpec(140)),
            modifier = Modifier.align(Alignment.Center),
        ) {
            Surface(
                color = MaterialTheme.colorScheme.primary,
                shape = CircleShape,
            ) {
                Text(
                    toast.orEmpty(),
                    color = Color.White,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                )
            }
        }

        AnimatedVisibility(
            visible = errorText != null,
            modifier = Modifier.align(Alignment.BottomCenter),
            enter = fadeIn(MotionSpec.tweenSpec(160)) + scaleIn(initialScale = 0.94f, animationSpec = MotionSpec.tweenSpec(180)),
            exit = fadeOut(MotionSpec.tweenSpec(120)),
        ) {
            Surface(
                color = MaterialTheme.colorScheme.errorContainer,
                shape = MaterialTheme.shapes.small,
                modifier = Modifier
                    .padding(horizontal = 24.dp, vertical = 200.dp)
                    .clickable { errorText = null },
            ) {
                Text(
                    errorText.orEmpty(),
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
    }

    if (importSheet) {
        ModalBottomSheet(
            onDismissRequest = { importSheet = false },
            containerColor = Color.White,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
            ) {
                ImportChoice(Icons.Outlined.PhotoLibrary, "相册导入") {
                    importSheet = false
                    galleryLauncher.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                    )
                }
                ImportChoice(Icons.Outlined.FolderOpen, "文件导入") {
                    importSheet = false
                    fileLauncher.launch(arrayOf("image/*", "application/pdf"))
                }
            }
        }
    }
}

@Composable
private fun ImportChoice(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.width(14.dp))
        Text(label, fontSize = 15.sp, fontWeight = FontWeight.Medium, color = Color(0xFF17211E))
    }
}

@Composable
private fun ModeSwitch(mode: CaptureMode, enabled: Boolean, onSelect: (CaptureMode) -> Unit) {
    val segment = 64.dp
    val index = CaptureMode.entries.indexOf(mode)
    val indicatorX by animateDpAsState(
        targetValue = segment * index,
        animationSpec = MotionSpec.tweenSpec(240),
        label = "mode_indicator",
    )
    Box(
        modifier = Modifier
            .background(Color.Black.copy(alpha = 0.38f), CircleShape)
            .padding(3.dp),
    ) {
        Box(modifier = Modifier.width(segment * CaptureMode.entries.size).height(34.dp)) {
            Box(
                modifier = Modifier
                    .offset(x = indicatorX)
                    .width(segment)
                    .fillMaxHeight()
                    .background(Color.White.copy(alpha = 0.95f), MaterialTheme.shapes.small),
            )
            Row(modifier = Modifier.fillMaxSize()) {
                CaptureMode.entries.forEach { entry ->
                    val selected = mode == entry
                    val fg by animateColorAsState(
                        if (selected) Color(0xFF17211E) else Color.White.copy(alpha = if (enabled) 0.9f else 0.5f),
                        animationSpec = MotionSpec.tweenSpec(180),
                        label = "modeFg",
                    )
                    Box(
                        modifier = Modifier
                            .width(segment)
                            .fillMaxHeight()
                            .clickable(enabled = enabled && !selected) { onSelect(entry) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            entry.label,
                            fontSize = 12.sp,
                            color = fg,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ZoomShortcut(zoom: Float, enabled: Boolean, onClick: () -> Unit) {
    val label = if (kotlin.math.abs(zoom - round(zoom)) < 0.05f) {
        "${round(zoom).toInt()}x"
    } else {
        String.format(java.util.Locale.US, "%.1fx", zoom)
    }
    Surface(
        shape = CircleShape,
        color = if (zoom > 1.05f) MaterialTheme.colorScheme.primary.copy(alpha = 0.28f) else Color.White.copy(alpha = 0.14f),
        modifier = Modifier
            .size(50.dp)
            .clickable(enabled = enabled, onClick = onClick),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                label,
                color = Color.White,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

@Composable
private fun GalleryShortcut(onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.9f else 1f,
        animationSpec = MotionSpec.floatSpec(140, bounce = true),
        label = "gallery_scale",
    )
    Surface(
        shape = CircleShape,
        color = Color.White.copy(alpha = if (pressed) 0.22f else 0.14f),
        modifier = Modifier
            .size(50.dp)
            .graphicsLayer(scaleX = scale, scaleY = scale)
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = onClick,
            ),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                Icons.Outlined.PhotoLibrary,
                contentDescription = "导入",
                tint = Color.White,
                modifier = Modifier.size(24.dp),
            )
        }
    }
}

@Composable
private fun ShutterButton(
    batchMode: Boolean,
    processing: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.88f else 1f,
        animationSpec = MotionSpec.floatSpec(160, bounce = true),
        label = "shutterScale",
    )

    val ringColor by animateColorAsState(
        if (batchMode) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.92f),
        animationSpec = MotionSpec.tweenSpec(220),
        label = "shutterRing",
    )
    val ringGlow by animateColorAsState(
        MaterialTheme.colorScheme.primary.copy(alpha = if (batchMode) 0.35f else 0f),
        animationSpec = MotionSpec.tweenSpec(220),
        label = "shutterGlow",
    )
    Box(
        modifier = Modifier
            .size(86.dp)
            .graphicsLayer(scaleX = scale, scaleY = scale)
            .clickable(
                interactionSource = interaction,
                indication = null,
                enabled = enabled && !processing,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawCircle(ringColor, radius = size.minDimension / 2f - 1.dp.toPx(), style = Stroke(3.dp.toPx()))
            if (batchMode) {
                drawCircle(ringGlow, radius = size.minDimension / 2f - 6.dp.toPx(), style = Stroke(1.5.dp.toPx()))
            }
            drawCircle(Color.White, radius = size.minDimension / 2f - 9.dp.toPx())
        }
        if (processing) {
            CircularProgressIndicator(
                modifier = Modifier.size(54.dp),
                strokeWidth = 3.dp,
                color = if (batchMode) MaterialTheme.colorScheme.primary else Color(0xFF17211E).copy(alpha = 0.6f),
            )
        }
    }
}
