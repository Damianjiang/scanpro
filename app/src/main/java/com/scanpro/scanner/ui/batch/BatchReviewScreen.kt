package com.scanpro.scanner.ui.batch

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.automirrored.outlined.RotateRight
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Brush
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.CropFree
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.FilterAlt
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.scanpro.scanner.data.DocumentStore
import com.scanpro.scanner.data.ScanDoc
import com.scanpro.scanner.data.ScanFilter
import com.scanpro.scanner.data.ScanPage
import com.scanpro.scanner.ui.MainViewModel
import com.scanpro.scanner.ui.components.LoadingOverlay
import com.scanpro.scanner.ui.components.ZoomableBox
import com.scanpro.scanner.ui.components.rememberZoomState
import com.scanpro.scanner.ui.nav.Routes
import com.scanpro.scanner.ui.theme.MotionSpec
import kotlinx.coroutines.launch

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun BatchReviewScreen(vm: MainViewModel, nav: NavController, docId: String) {
    val docs by vm.docs.collectAsStateWithLifecycle()
    val doc = docs.firstOrNull { it.id == docId }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var deleting by remember { mutableStateOf<ScanPage?>(null) }
    var filterMenu by remember { mutableStateOf(false) }

    if (doc == null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("文档不存在", fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(12.dp))
                Button(onClick = { nav.popBackStack() }) { Text("返回") }
            }
        }
        return
    }

    val pages = doc.pages
    val pagerState = rememberPagerState(pageCount = { pages.size.coerceAtLeast(1) })
    val zoom = rememberZoomState()
    val currentPage = pages.getOrNull(pagerState.currentPage)
    val pageNumber = pagerState.currentPage + 1

    LaunchedEffect(pagerState.currentPage) {
        zoom.reset()
    }

    LaunchedEffect(pages.size) {
        if (pages.isEmpty()) return@LaunchedEffect
        if (pagerState.currentPage > pages.lastIndex) {
            pagerState.scrollToPage(pages.lastIndex)
        }
    }

    fun submit() {
        if (pages.isEmpty()) return
        nav.navigate(Routes.done(docId)) {
            popUpTo(Routes.HOME) { inclusive = false }
            launchSingleTop = true
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            Surface(color = MaterialTheme.colorScheme.primary) {
                Column(modifier = Modifier.statusBarsPadding()) {
                    Row(
                        modifier = Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconButton(onClick = { nav.popBackStack() }) {
                            Icon(Icons.Outlined.Close, contentDescription = "退出检查", tint = Color.White)
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "检查页面",
                                color = Color.White,
                                fontSize = 17.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                "左右滑动逐页检查，确认后提交",
                                color = Color.White.copy(alpha = 0.72f),
                                fontSize = 10.sp,
                            )
                        }
                        Surface(
                            color = Color.White.copy(alpha = 0.16f),
                            shape = CircleShape,
                        ) {
                            Text(
                                "共 ${pages.size} 页",
                                color = Color.White,
                                fontSize = 11.sp,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            )
                        }
                        Spacer(Modifier.width(10.dp))
                    }
                    Spacer(Modifier.height(8.dp))
                }
            }
        },
        bottomBar = {
            ReviewBottomBar(
                docId = docId,
                doc = doc,
                pages = pages,
                currentIndex = pagerState.currentPage,
                page = currentPage,
                onSelect = { index -> scope.launch { pagerState.animateScrollToPage(index) } },
                onPrev = {
                    scope.launch {
                        if (pagerState.currentPage > 0) pagerState.animateScrollToPage(pagerState.currentPage - 1)
                    }
                },
                onNext = {
                    scope.launch {
                        if (pagerState.currentPage < pages.lastIndex) pagerState.animateScrollToPage(pagerState.currentPage + 1)
                    }
                },
                onAdjust = {
                    currentPage?.let { page ->
                        if (vm.beginPageEdit(docId, page, Routes.batch(docId))) {
                            filterMenu = false
                            nav.navigate(Routes.CROP)
                        }
                    }
                },
                onFilter = { filterMenu = true },
                onRotate = { currentPage?.let { page -> scope.launch { vm.rotatePage(docId, page) } } },
                onErase = {
                    currentPage?.let { page ->
                        nav.navigate(Routes.erase(docId, page.id))
                    }
                },
                onDelete = { currentPage?.let { deleting = it } },
                onSubmit = ::submit,
            )
            Box {
                DropdownMenu(expanded = filterMenu, onDismissRequest = { filterMenu = false }) {
                    DropdownMenuItem(
                        text = { Text("去手写（打开画板）") },
                        leadingIcon = {
                            Icon(Icons.Outlined.Brush, contentDescription = null)
                        },
                        onClick = {
                            filterMenu = false
                            currentPage?.let { page -> nav.navigate(Routes.erase(docId, page.id)) }
                        },
                    )
                    HorizontalDivider()
                    ScanFilter.entries.forEach { f ->
                        DropdownMenuItem(
                            text = { Text(f.label) },
                            onClick = {
                                filterMenu = false
                                currentPage?.let { page ->
                                    scope.launch { vm.setPageFilter(docId, doc, page, f) }
                                }
                            },
                            trailingIcon = {
                                if (currentPage?.filter == f) {
                                    Icon(Icons.Outlined.Check, contentDescription = null)
                                }
                            },
                        )
                    }
                }
            }
        },
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            if (pages.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("没有页面，请返回重新拍摄", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            } else {
                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    contentPadding = PaddingValues(horizontal = 18.dp, vertical = 14.dp),
                    pageSpacing = 12.dp,
                    userScrollEnabled = !zoom.isZoomed,
                ) { index ->
                    val page = pages[index]
                    val file = DocumentStore.file(docId, page.finalFile)
                    Surface(
                        modifier = Modifier.fillMaxSize(),
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shadowElevation = 2.dp,
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            val model = ImageRequest.Builder(context)
                                .data(file)
                                .memoryCacheKey("${file.absolutePath}:${file.lastModified()}")
                                .crossfade(MotionSpec.duration(300))
                                .build()
                            ZoomableBox(
                                state = zoom,
                                modifier = Modifier.fillMaxSize(),
                            ) {
                                AsyncImage(
                                    model = model,
                                    contentDescription = "第 ${index + 1} 页",
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier.fillMaxSize().padding(4.dp),
                                )
                            }
                            Surface(
                                color = Color.Black.copy(alpha = 0.55f),
                                contentColor = Color.White,
                                shape = CircleShape,
                                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 10.dp),
                            ) {
                                Text(
                                    "${index + 1} / ${pages.size}",
                                    fontSize = 11.sp,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                                )
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 22.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AnimatedContent(
                        targetState = pageNumber,
                        modifier = Modifier.weight(1f),
                        transitionSpec = {
                            (
                                fadeIn(MotionSpec.tweenSpec(160)) +
                                    slideInHorizontally(MotionSpec.tweenSpec(200)) { (it * MotionSpec.distance / 10).toInt() }
                                ).togetherWith(
                                fadeOut(MotionSpec.tweenSpec(120)) +
                                    slideOutHorizontally(MotionSpec.tweenSpec(180)) { (-it * MotionSpec.distance / 12).toInt() },
                            )
                        },
                        label = "batch_page_label",
                    ) { number ->
                        Text(
                            "第 $number 页",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    AnimatedContent(
                        targetState = currentPage?.filter?.label.orEmpty(),
                        transitionSpec = {
                            fadeIn(MotionSpec.tweenSpec(160)) togetherWith fadeOut(MotionSpec.tweenSpec(120))
                        },
                        label = "batch_filter_label",
                    ) { label ->
                        Text(
                            label,
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }

    deleting?.let { page ->
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text("删除这一页？") },
            text = { Text("删除后不能恢复。") },
            confirmButton = {
                androidx.compose.material3.TextButton(onClick = {
                    vm.deletePage(docId, page.id)
                    deleting = null
                }) { Text("删除", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                androidx.compose.material3.TextButton(onClick = { deleting = null }) { Text("取消") }
            },
        )
    }

    LoadingOverlay(visible = vm.busy, text = vm.busyStatus.ifBlank { "正在处理" })
}

@Composable
private fun ReviewBottomBar(
    docId: String,
    doc: ScanDoc,
    pages: List<ScanPage>,
    currentIndex: Int,
    page: ScanPage?,
    onSelect: (Int) -> Unit,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onAdjust: () -> Unit,
    onFilter: () -> Unit,
    onRotate: () -> Unit,
    onErase: () -> Unit,
    onDelete: () -> Unit,
    onSubmit: () -> Unit,
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 4.dp,
        shadowElevation = 8.dp,
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 12.dp)) {
            if (pages.isNotEmpty()) {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 18.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    itemsIndexed(pages, key = { _, p -> p.id }) { index, p ->
                        val thumb = DocumentStore.file(docId, p.thumbFile)
                        val selected = index == currentIndex
                        val thumbScale by animateFloatAsState(
                            targetValue = if (selected) 1f else 0.94f,
                            animationSpec = MotionSpec.floatSpec(180),
                            label = "batch_thumb_scale",
                        )
                        val overlayColor by animateColorAsState(
                            targetValue = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.18f) else Color.Transparent,
                            animationSpec = MotionSpec.tweenSpec(180),
                            label = "batch_thumb_overlay",
                        )
                        val badgeColor by animateColorAsState(
                            targetValue = if (selected) MaterialTheme.colorScheme.primary else Color.Black.copy(alpha = 0.45f),
                            animationSpec = MotionSpec.tweenSpec(180),
                            label = "batch_thumb_badge",
                        )
                        Box(
                            modifier = Modifier
                                .size(width = 44.dp, height = 58.dp)
                                .graphicsLayer(scaleX = thumbScale, scaleY = thumbScale)
                                .clip(RoundedCornerShape(6.dp))
                                .background(Color(0xFFE7ECE9))
                                .clickable { onSelect(index) },
                        ) {
                            AsyncImage(
                                model = ImageRequest.Builder(LocalContext.current)
                                    .data(thumb)
                                    .memoryCacheKey("${thumb.absolutePath}:${thumb.lastModified()}")
                                    .build(),
                                contentDescription = "第 ${index + 1} 页",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                            Box(Modifier.fillMaxSize().background(overlayColor))
                            Surface(
                                color = badgeColor,
                                contentColor = Color.White,
                                shape = CircleShape,
                                modifier = Modifier.align(Alignment.BottomEnd).padding(2.dp).size(16.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text("${index + 1}", fontSize = 8.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(6.dp))
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
            ) {
                ReviewAction(Icons.Outlined.CropFree, "调整", enabled = page != null, onClick = onAdjust)
                ReviewAction(Icons.Outlined.FilterAlt, "滤镜", enabled = page != null, onClick = onFilter)
                ReviewAction(Icons.AutoMirrored.Outlined.RotateRight, "旋转", enabled = page != null, onClick = onRotate)
                ReviewAction(Icons.Outlined.Brush, "去手写", enabled = page != null, onClick = onErase)
                ReviewAction(Icons.Outlined.Delete, "删除", enabled = page != null, onClick = onDelete)
            }
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedButton(
                    onClick = onPrev,
                    enabled = currentIndex > 0,
                    modifier = Modifier.height(46.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp),
                ) {
                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = null, modifier = Modifier.size(17.dp))
                    Spacer(Modifier.width(3.dp))
                    Text("上一张", fontSize = 12.sp)
                }
                OutlinedButton(
                    onClick = onNext,
                    enabled = currentIndex < pages.lastIndex,
                    modifier = Modifier.height(46.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp),
                ) {
                    Text("下一张", fontSize = 12.sp)
                    Spacer(Modifier.width(3.dp))
                    Icon(Icons.AutoMirrored.Outlined.ArrowForward, contentDescription = null, modifier = Modifier.size(17.dp))
                }
                Button(
                    onClick = onSubmit,
                    enabled = pages.isNotEmpty(),
                    modifier = Modifier.height(46.dp).weight(1f),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                ) {
                    Icon(Icons.Outlined.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("提交", fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                }
            }
            Spacer(Modifier.height(5.dp))
            Text(
                doc.name,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp),
                fontSize = 10.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun ReviewAction(
    icon: ImageVector,
    label: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            icon,
            contentDescription = label,
            tint = if (enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
            modifier = Modifier.size(22.dp),
        )
        Spacer(Modifier.height(3.dp))
        Text(
            label,
            fontSize = 10.sp,
            color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
        )
    }
}
