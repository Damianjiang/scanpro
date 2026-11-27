package com.scanpro.scanner.ui.scan

import android.graphics.Bitmap
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Brush
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Compare
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.scanpro.scanner.data.DocumentStore
import com.scanpro.scanner.data.ScanFilter
import com.scanpro.scanner.ui.MainViewModel
import com.scanpro.scanner.ui.components.LoadingOverlay
import com.scanpro.scanner.ui.components.ZoomableBox
import com.scanpro.scanner.ui.components.rememberZoomState
import com.scanpro.scanner.ui.nav.Routes
import com.scanpro.scanner.ui.theme.FilterBlack
import com.scanpro.scanner.ui.theme.MotionSpec
import com.scanpro.scanner.util.Filters
import com.scanpro.scanner.util.ImageOps
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun FilterScreen(vm: MainViewModel, nav: NavController) {
    val work = vm.workingPath
    var exiting by remember { mutableStateOf(false) }
    if (work == null) {
        if (!exiting) {
            LaunchedEffect(Unit) { nav.popBackStack() }
        }
        return
    }

    var base by remember(work) { mutableStateOf<Bitmap?>(null) }
    var preview by remember(work) { mutableStateOf<Bitmap?>(null) }
    var thumbs by remember(work) { mutableStateOf<Map<ScanFilter, Bitmap>>(emptyMap()) }
    var computing by remember { mutableStateOf(true) }
    var comparing by remember { mutableStateOf(false) }
    var applyAll by remember { mutableStateOf(false) }
    val zoom = rememberZoomState()
    val targetDoc = vm.targetDocId?.let { id -> vm.docs.value.firstOrNull { it.id == id } }
    val scope = rememberCoroutineScope()

    fun leaveEdit() {
        exiting = true
        val returnRoute = vm.editReturnRoute
        vm.cancelPageEdit()
        if (returnRoute != null) nav.popBackStack(returnRoute, false) else nav.popBackStack()
    }

    com.scanpro.scanner.ui.components.DarkSystemBars()

    LaunchedEffect(work) {
        zoom.reset()
        base = withContext(Dispatchers.IO) { ImageOps.decodeSampled(work, 1200) }
    }

    LaunchedEffect(base) {
        val src = base ?: return@LaunchedEffect
        val small = withContext(Dispatchers.Default) { ImageOps.thumbnail(src, 180) }
        val map = withContext(Dispatchers.Default) {
            ScanFilter.entries.associateWith { Filters.apply(small, it) }
        }
        if (small !== src) small.recycle()
        thumbs = map
    }

    LaunchedEffect(base, vm.filter) {
        val src = base ?: return@LaunchedEffect
        computing = true
        preview = withContext(Dispatchers.Default) { Filters.apply(src, vm.filter) }
        computing = false
    }

    val shown = if (comparing) base else preview

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(FilterBlack)
            .systemBarsPadding(),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().height(58.dp).padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = {
                if (vm.isEditingPage) {
                    leaveEdit()
                } else {
                    nav.popBackStack()
                }
            }) {
                Icon(Icons.Outlined.Close, contentDescription = "关闭", tint = Color.White)
            }
            Text(
                "滤镜",
                color = Color.White,
                fontSize = 17.sp,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(Modifier.weight(1f))
            ComparePill(
                active = comparing,
                onPressChange = { comparing = it },
            )
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(horizontal = 14.dp)
                .pointerInput(base) {
                    detectTapGestures(
                        onPress = {
                            comparing = true
                            tryAwaitRelease()
                            comparing = false
                        },
                    )
                },
            contentAlignment = Alignment.Center,
        ) {
            ZoomableBox(
                state = zoom,
                modifier = Modifier.fillMaxSize(),
            ) {
                Crossfade(
                    targetState = shown,
                    modifier = Modifier.fillMaxSize(),
                    animationSpec = MotionSpec.tweenSpec(180),
                    label = "filterPreview",
                ) { bmp ->
                    if (bmp != null) {
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = "扫描效果预览",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        com.scanpro.scanner.ui.components.LoadingIndicator(size = 24.dp)
                    }
                }
            }

            AnimatedContent(
                targetState = comparing,
                modifier = Modifier.align(Alignment.TopCenter).padding(top = 10.dp),
                transitionSpec = {
                    (
                        fadeIn(MotionSpec.tweenSpec(150)) +
                            scaleIn(initialScale = 0.9f, animationSpec = MotionSpec.tweenSpec(180))
                        ).togetherWith(
                        fadeOut(MotionSpec.tweenSpec(120)) +
                            scaleOut(targetScale = 0.94f, animationSpec = MotionSpec.tweenSpec(140)),
                    )
                },
                label = "filter_compare_tag",
            ) { show ->
                if (show) {
                    Surface(
                        color = Color.Black.copy(alpha = 0.55f),
                        shape = MaterialTheme.shapes.medium,
                    ) {
                        Text(
                            "原图",
                            color = Color.White,
                            fontSize = 11.sp,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                        )
                    }
                }
            }

            AnimatedContent(
                targetState = computing && !comparing,
                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 10.dp),
                transitionSpec = {
                    (
                        fadeIn(MotionSpec.tweenSpec(160)) +
                            androidx.compose.animation.scaleIn(initialScale = 0.94f, animationSpec = MotionSpec.tweenSpec(200))
                        ).togetherWith(fadeOut(MotionSpec.tweenSpec(120)))
                },
                label = "filter_computing",
            ) { show ->
                if (show) {
                    com.scanpro.scanner.ui.components.LoadingPill("正在生成预览", dark = true)
                }
            }
        }

        Text(
            "双指放大 · 按住「对比」看原图",
            color = Color.White.copy(alpha = 0.55f),
            fontSize = 10.sp,
            modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        )

        if (targetDoc != null && targetDoc.pages.isNotEmpty()) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Checkbox(
                    checked = applyAll,
                    onCheckedChange = { applyAll = it },
                    modifier = Modifier.size(32.dp),
                    colors = CheckboxDefaults.colors(
                        checkedColor = MaterialTheme.colorScheme.primary,
                        uncheckedColor = Color.White.copy(alpha = 0.5f),
                        checkmarkColor = Color.White,
                    ),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    "同时应用到已有 ${targetDoc.pages.size} 页",
                    color = Color.White.copy(alpha = 0.7f),
                    fontSize = 11.sp,
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            items(ScanFilter.entries) { f ->
                FilterThumb(
                    filter = f,
                    bitmap = thumbs[f],
                    selected = vm.filter == f,
                    onClick = { vm.updateFilter(f) },
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedButton(
                onClick = {
                    if (vm.isEditingPage) {
                        leaveEdit()
                    } else {
                        vm.discardWorking()
                        nav.popBackStack(Routes.CAMERA, false)
                    }
                },
                border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.28f)),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White.copy(alpha = 0.85f)),
                contentPadding = PaddingValues(horizontal = 12.dp),
                modifier = Modifier.height(48.dp),
            ) {
                Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(if (vm.isEditingPage) "取消" else "重拍", fontSize = 13.sp)
            }
            Spacer(Modifier.width(8.dp))
            OutlinedButton(
                onClick = {
                    scope.launch {
                        val returnRoute = vm.editReturnRoute
                        val docId = vm.savePage()
                        val pageId = vm.lastSavedPageId
                        if (docId != null && pageId != null) {
                            if (returnRoute != null) {
                                nav.popBackStack(returnRoute, false)
                            } else {
                                nav.navigate(Routes.doc(docId)) {
                                    popUpTo(Routes.HOME) { inclusive = false }
                                    launchSingleTop = true
                                }
                            }
                            nav.navigate(Routes.erase(docId, pageId))
                        }
                    }
                },
                border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.28f)),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White.copy(alpha = 0.9f)),
                contentPadding = PaddingValues(horizontal = 12.dp),
                modifier = Modifier.height(48.dp),
            ) {
                Icon(Icons.Outlined.Brush, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("去手写", fontSize = 13.sp)
            }
            Spacer(Modifier.width(8.dp))
            Button(
                onClick = {
                    scope.launch {
                        val returnRoute = vm.editReturnRoute
                        val docId = vm.savePage()
                        if (docId != null) {
                            if (applyAll) {
                                DocumentStore.get(docId)?.let { vm.setAllPagesFilter(it, vm.filter) }
                            }
                            if (returnRoute != null) {
                                nav.popBackStack(returnRoute, false)
                            } else {
                                nav.navigate(Routes.doc(docId)) {
                                    popUpTo(Routes.HOME) { inclusive = false }
                                    launchSingleTop = true
                                }
                            }
                        }
                    }
                },
                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                modifier = Modifier.height(48.dp).weight(1f),
            ) {
                Icon(Icons.Outlined.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("下一步", fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }

    LoadingOverlay(visible = vm.busy, text = vm.busyStatus.ifBlank { "正在处理" })
}

@Composable
private fun ComparePill(active: Boolean, onPressChange: (Boolean) -> Unit) {
    val bg by animateColorAsState(
        if (active) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.12f),
        label = "compareBg",
    )
    Row(
        modifier = Modifier
            .clip(CircleShape)
            .background(bg)
            .pointerInput(Unit) {
                detectTapGestures(
                    onPress = {
                        onPressChange(true)
                        tryAwaitRelease()
                        onPressChange(false)
                    },
                )
            }
            .padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Outlined.Compare, contentDescription = null, tint = Color.White, modifier = Modifier.size(15.dp))
        Spacer(Modifier.width(5.dp))
        Text("对比", color = Color.White, fontSize = 12.sp)
    }
}

@Composable
private fun FilterThumb(
    filter: ScanFilter,
    bitmap: Bitmap?,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val border by animateColorAsState(
        if (selected) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.12f),
        animationSpec = MotionSpec.tweenSpec(180),
        label = "thumbBorder",
    )
    val labelColor by animateColorAsState(
        if (selected) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.6f),
        animationSpec = MotionSpec.tweenSpec(180),
        label = "thumbLabel",
    )
    val containerColor by animateColorAsState(
        if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.08f) else Color.Transparent,
        animationSpec = MotionSpec.tweenSpec(180),
        label = "thumbBg",
    )
    Column(
        modifier = Modifier
            .width(74.dp)
            .clip(MaterialTheme.shapes.small)
            .clickable(onClick = onClick)
            .background(containerColor)
            .padding(4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .width(64.dp)
                .height(82.dp)
                .clip(MaterialTheme.shapes.extraSmall)
                .border(if (selected) 1.5.dp else 1.dp, border, MaterialTheme.shapes.extraSmall)
                .background(Color(0xFF232927)),
            contentAlignment = Alignment.Center,
        ) {
            if (bitmap != null) {
                Image(
                    bitmap = bitmap.asImageBitmap(),
                    contentDescription = filter.label,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize().padding(2.dp),
                )
            } else {
                CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp, color = Color.White.copy(alpha = 0.4f))
            }
            AnimatedContent(
                targetState = selected,
                modifier = Modifier.align(Alignment.TopEnd),
                transitionSpec = {
                    (
                        fadeIn(MotionSpec.tweenSpec(140)) +
                            scaleIn(initialScale = 0.7f, animationSpec = MotionSpec.tweenSpec(180))
                        ).togetherWith(
                        fadeOut(MotionSpec.tweenSpec(100)) +
                            scaleOut(targetScale = 0.8f, animationSpec = MotionSpec.tweenSpec(120)),
                    )
                },
                label = "filter_selected_check",
            ) { show ->
                if (show) {
                    Surface(
                        shape = MaterialTheme.shapes.extraSmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Outlined.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(11.dp))
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(5.dp))
        Text(
            filter.label,
            fontSize = 10.sp,
            color = labelColor,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            maxLines = 1,
        )
    }
}
