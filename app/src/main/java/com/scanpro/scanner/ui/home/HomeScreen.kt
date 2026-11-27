package com.scanpro.scanner.ui.home

import android.app.Activity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.TextSnippet
import androidx.compose.material.icons.automirrored.outlined.Assignment
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.DocumentScanner
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FilterNone
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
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
import androidx.compose.ui.draw.scale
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
import com.scanpro.scanner.data.DocumentStore
import com.scanpro.scanner.data.ScanDoc
import com.scanpro.scanner.data.SettingsStore
import com.scanpro.scanner.data.StartPage
import com.scanpro.scanner.util.PdfImporter
import com.scanpro.scanner.ui.MainViewModel
import com.scanpro.scanner.ui.components.ConfirmDialog
import com.scanpro.scanner.ui.components.formatDate
import com.scanpro.scanner.ui.nav.Routes
import com.scanpro.scanner.ui.settings.SettingsScreen
import com.scanpro.scanner.ui.theme.MotionSpec
import kotlinx.coroutines.launch
import java.io.File

private enum class HomeTab(val label: String, val icon: ImageVector) {
    DOCS("文档", Icons.Outlined.Folder),
    SETTINGS("设置", Icons.Outlined.Settings);

    companion object {
        fun from(page: StartPage) = when (page) {
            StartPage.DOCS -> DOCS
            StartPage.SETTINGS -> SETTINGS
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun HomeScreen(vm: MainViewModel, nav: NavController) {
    val docs by vm.docs.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    val context = LocalContext.current

    var tab by remember { mutableStateOf(HomeTab.from(SettingsStore.settings.startPage)) }
    var settingsDetailOpen by remember { mutableStateOf(false) }
    var searchOpen by remember { mutableStateOf(false) }
    var exitConfirm by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    var menuDoc by remember { mutableStateOf<ScanDoc?>(null) }
    var renaming by remember { mutableStateOf<ScanDoc?>(null) }
    var deleting by remember { mutableStateOf<ScanDoc?>(null) }

    com.scanpro.scanner.ui.components.LightSystemBars()

    BackHandler(enabled = !settingsDetailOpen) {
        when {
            searchOpen -> {
                searchOpen = false
                query = ""
            }
            tab != HomeTab.DOCS -> tab = HomeTab.DOCS
            else -> exitConfirm = true
        }
    }

    val filePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments(),
    ) { uris ->
        if (uris.isNotEmpty()) {
            vm.importIncoming(uris, null) { id ->
                if (id != null) nav.navigate(Routes.doc(id))
                else scope.launch { snackbar.showSnackbar("导入失败，请换一个文件试试") }
            }
        }
    }

    val importFiles: () -> Unit = {
        filePicker.launch(arrayOf("image/*", "application/pdf"))
    }

    fun openCamera() {
        vm.resetScan(null)
        nav.navigate(Routes.CAMERA)
    }

    val filtered = remember(docs, query) {
        val base = if (query.isBlank()) docs else docs.filter {
            it.name.contains(query, true) ||
                it.pages.any { p -> p.ocrText?.contains(query, true) == true }
        }
        base.sortedByDescending { it.updatedAt }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = {
            SnackbarHost(
                snackbar,
                modifier = if (tab == HomeTab.SETTINGS) Modifier.padding(bottom = 72.dp) else Modifier,
            )
        },
        bottomBar = {
            if (!settingsDetailOpen) {
                HomeBottomBar(
                    current = tab,
                    onSelect = { tab = it },
                    onCamera = { openCamera() },
                )
            }
        },
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            AnimatedContent(
                targetState = tab,
                modifier = Modifier.fillMaxSize(),
                transitionSpec = {
                    if (!MotionSpec.enabled) {
                        EnterTransition.None togetherWith ExitTransition.None
                    } else {
                        val forward = targetState.ordinal > initialState.ordinal
                        val shift = MotionSpec.distance
                        if (forward) {
                            (fadeIn(MotionSpec.tweenSpec(220)) + slideInHorizontally(MotionSpec.tweenSpec(260)) { (it * shift / 14).toInt() })
                                .togetherWith(fadeOut(MotionSpec.tweenSpec(150)) + slideOutHorizontally(MotionSpec.tweenSpec(200)) { (-it * shift / 18).toInt() })
                        } else {
                            (fadeIn(MotionSpec.tweenSpec(220)) + slideInHorizontally(MotionSpec.tweenSpec(260)) { (-it * shift / 14).toInt() })
                                .togetherWith(fadeOut(MotionSpec.tweenSpec(150)) + slideOutHorizontally(MotionSpec.tweenSpec(200)) { (it * shift / 18).toInt() })
                        }
                    }
                },
                label = "home_tab",
            ) { targetTab ->
                Column(modifier = Modifier.fillMaxSize()) {
            when (targetTab) {
                HomeTab.DOCS -> DocsTab(
                    docs = docs,
                    filtered = filtered,
                    query = query,
                    onQuery = { query = it },
                    searchOpen = searchOpen,
                    onToggleSearch = { searchOpen = !searchOpen; if (!searchOpen) query = "" },
                    onOpenDoc = { nav.navigate(Routes.doc(it)) },
                    onLongPress = { menuDoc = it },
                    onCamera = { openCamera() },
                    onDeleteDocs = { ids ->
                        vm.deleteDocs(ids) { count ->
                            scope.launch { snackbar.showSnackbar("已删除 $count 份文档") }
                        }
                    },
                    onMergeDocs = { picked ->
                        vm.mergeDocs(picked.map { it.id }) { mergedId ->
                            if (mergedId == null) {
                                scope.launch { snackbar.showSnackbar("合并失败，文档没有可用页面") }
                            } else {
                                scope.launch {
                                    val result = snackbar.showSnackbar(
                                        "已合并 ${picked.size} 份文档",
                                        actionLabel = "打开",
                                        duration = androidx.compose.material3.SnackbarDuration.Long,
                                    )
                                    if (result == SnackbarResult.ActionPerformed) {
                                        nav.navigate(Routes.doc(mergedId))
                                    }
                                }
                            }
                        }
                    },
                )

                HomeTab.SETTINGS -> SettingsScreen(
                    onAbout = { nav.navigate(Routes.ABOUT) },
                    onMessage = { message -> scope.launch { snackbar.showSnackbar(message) } },
                    onFileImport = importFiles,
                    onDetailChanged = { settingsDetailOpen = it },
                )
            }
                }
            }
        }
    }

    if (menuDoc != null) {
        ModalBottomSheet(onDismissRequest = { menuDoc = null }) {
            Column(modifier = Modifier.padding(bottom = 24.dp)) {
                Text(
                    menuDoc!!.name,
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                HorizontalDivider()
                SheetAction(Icons.Outlined.Edit, "重命名") {
                    renaming = menuDoc
                    menuDoc = null
                }
                SheetAction(Icons.Outlined.Delete, "删除文档", tint = MaterialTheme.colorScheme.error) {
                    deleting = menuDoc
                    menuDoc = null
                }
            }
        }
    }

    renaming?.let { doc ->
        var name by remember(doc.id) { mutableStateOf(doc.name) }
        AlertDialog(
            onDismissRequest = { renaming = null },
            title = { Text("重命名文档") },
            text = {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    if (name.isNotBlank()) vm.renameDoc(doc, name.trim())
                    renaming = null
                }) { Text("保存") }
            },
            dismissButton = { TextButton(onClick = { renaming = null }) { Text("取消") } },
        )
    }

    deleting?.let { doc ->
        ConfirmDialog(
            title = "删除文档",
            text = "「${doc.name}」及全部页面图片将被永久删除。",
            confirmText = "删除",
            onConfirm = {
                vm.deleteDoc(doc)
                scope.launch { snackbar.showSnackbar("已删除") }
            },
            onDismiss = { deleting = null },
        )
    }

    if (exitConfirm) {
        AlertDialog(
            onDismissRequest = { exitConfirm = false },
            title = { Text("退出扫描王？") },
            text = { Text("文档已保存在本机，退出不会丢失。") },
            confirmButton = {
                TextButton(onClick = {
                    exitConfirm = false
                    (context as? Activity)?.finish()
                }) { Text("退出") }
            },
            dismissButton = {
                TextButton(onClick = { exitConfirm = false }) { Text("取消") }
            },
        )
    }

    LaunchedEffect(Unit) {
        vm.updateOcrText("")
    }
}

@Composable
private fun DocsTab(
    docs: List<ScanDoc>,
    filtered: List<ScanDoc>,
    query: String,
    onQuery: (String) -> Unit,
    searchOpen: Boolean,
    onToggleSearch: () -> Unit,
    onOpenDoc: (String) -> Unit,
    onLongPress: (ScanDoc) -> Unit,
    onCamera: () -> Unit,
    onDeleteDocs: (Set<String>) -> Unit,
    onMergeDocs: (List<ScanDoc>) -> Unit,
) {
    var selecting by remember { mutableStateOf(false) }
    var selected by remember { mutableStateOf<Set<String>>(emptySet()) }
    var confirmDelete by remember { mutableStateOf(false) }
    var confirmMerge by remember { mutableStateOf(false) }

    BackHandler(enabled = selecting) {
        selecting = false
        selected = emptySet()
    }

    LaunchedEffect(filtered) {
        if (!selecting) return@LaunchedEffect
        val visibleIds = filtered.map { it.id }.toSet()
        val kept = selected.intersect(visibleIds)
        if (kept != selected) selected = kept
        if (kept.isEmpty() && filtered.isEmpty()) selecting = false
    }

    val chosen = filtered.filter { it.id in selected }
    val allSelected = filtered.isNotEmpty() && chosen.size == filtered.size

    Column(modifier = Modifier.fillMaxSize()) {
        if (selecting) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(start = 8.dp, end = 10.dp, top = 10.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = { selecting = false; selected = emptySet() }) {
                    Icon(Icons.Outlined.Close, contentDescription = "退出多选", tint = MaterialTheme.colorScheme.onBackground)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text("已选 ${selected.size} 份", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onBackground)
                    Text("选 2 份以上可以合并", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                TextButton(
                    onClick = {
                        selected = if (allSelected) emptySet() else filtered.map { it.id }.toSet()
                    },
                ) {
                    Text(if (allSelected) "取消全选" else "全选")
                }
            }
            Text(
                "点文档继续选择，长按也可以切换选中",
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 22.dp, end = 20.dp, bottom = 6.dp),
            )
        } else {
            Row(
                modifier = Modifier.fillMaxWidth().padding(start = 20.dp, end = 10.dp, top = 12.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("文档", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onBackground)
                    Text("${docs.size} 份，${docs.sumOf { it.pageCount }} 页", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (docs.isNotEmpty()) {
                    TextButton(onClick = { selecting = true; selected = emptySet() }) {
                        Text("选择", fontSize = 13.sp)
                    }
                }
                IconButton(onClick = onToggleSearch) {
                    Icon(Icons.Outlined.Search, contentDescription = "搜索", tint = MaterialTheme.colorScheme.onBackground)
                }
            }
        }

        AnimatedVisibility(
            visible = searchOpen && !selecting,
            enter = expandVertically(MotionSpec.tweenSpec(220)) + fadeIn(MotionSpec.tweenSpec(180)),
            exit = shrinkVertically(MotionSpec.tweenSpec(200)) + fadeOut(MotionSpec.tweenSpec(140)),
        ) {
            OutlinedTextField(
                value = query,
                onValueChange = onQuery,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                placeholder = { Text("搜索文档或文字", fontSize = 13.sp) },
                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { onQuery("") }) {
                            Icon(Icons.Outlined.Close, contentDescription = "清空")
                        }
                    }
                },
                singleLine = true,
                shape = MaterialTheme.shapes.extraLarge,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surface,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                ),
            )
        }

        Box(modifier = Modifier.fillMaxWidth().weight(1f)) {
            if (filtered.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            Icons.Outlined.DocumentScanner,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(52.dp),
                        )
                        Spacer(Modifier.height(12.dp))
                        Text(if (docs.isEmpty()) "还没有文档" else "没有匹配的文档", fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            if (docs.isEmpty()) "点绿色按钮开始扫描" else "换个关键词",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (docs.isEmpty()) {
                            Spacer(Modifier.height(16.dp))
                            Button(onClick = onCamera) {
                                Text("拍照扫描")
                            }
                        }
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = 4.dp,
                        bottom = if (selecting) 94.dp else 16.dp,
                    ),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(filtered, key = { it.id }) { doc ->
                        val isSelected = doc.id in selected
                        DocRow(
                            doc = doc,
                            selecting = selecting,
                            selected = isSelected,
                            modifier = Modifier.animateItem(
                                fadeInSpec = MotionSpec.tweenSpec(180),
                                placementSpec = MotionSpec.offsetSpec(220),
                                fadeOutSpec = MotionSpec.tweenSpec(140),
                            ),
                            onClick = {
                                if (selecting) {
                                    selected = if (isSelected) selected - doc.id else selected + doc.id
                                } else {
                                    onOpenDoc(doc.id)
                                }
                            },
                            onLongClick = {
                                if (selecting) {
                                    selected = if (isSelected) selected - doc.id else selected + doc.id
                                } else {
                                    onLongPress(doc)
                                }
                            },
                        )
                    }
                }
            }

            androidx.compose.animation.AnimatedVisibility(
                visible = selecting,
                modifier = Modifier.align(Alignment.BottomCenter),
                enter = androidx.compose.animation.scaleIn(initialScale = 0.96f, animationSpec = MotionSpec.tweenSpec(200)) + fadeIn(MotionSpec.tweenSpec(180)),
                exit = androidx.compose.animation.scaleOut(targetScale = 0.97f, animationSpec = MotionSpec.tweenSpec(160)) + fadeOut(MotionSpec.tweenSpec(140)),
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shadowElevation = 10.dp,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        OutlinedButton(
                            onClick = { confirmDelete = true },
                            enabled = selected.isNotEmpty(),
                            modifier = Modifier.weight(1f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f)),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                        ) {
                            Icon(Icons.Outlined.Delete, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("删除")
                        }
                        Button(
                            onClick = { confirmMerge = true },
                            enabled = selected.size >= 2,
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("合并")
                        }
                    }
                }
            }
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("删除 ${selected.size} 份文档") },
            text = { Text("文档和里面的页面图片会被一起删除，无法恢复。") },
            confirmButton = {
                TextButton(
                    onClick = {
                        val ids = selected
                        confirmDelete = false
                        selecting = false
                        selected = emptySet()
                        onDeleteDocs(ids)
                    },
                ) {
                    Text("删除", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text("取消") }
            },
        )
    }

    if (confirmMerge) {
        AlertDialog(
            onDismissRequest = { confirmMerge = false },
            title = { Text("合并 ${chosen.size} 份文档") },
            text = { Text("按当前列表顺序合并成一份新文档，原文档保留。") },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmMerge = false
                        selecting = false
                        selected = emptySet()
                        onMergeDocs(chosen)
                    },
                ) {
                    Text("合并")
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmMerge = false }) { Text("取消") }
            },
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DocRow(
    doc: ScanDoc,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    selecting: Boolean = false,
    selected: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.985f else 1f,
        animationSpec = MotionSpec.floatSpec(140),
        label = "doc_row_scale",
    )
    val container by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
        } else {
            MaterialTheme.colorScheme.surface
        },
        animationSpec = MotionSpec.tweenSpec(180),
        label = "doc_row_container",
    )
    val borderColor by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.65f) else MaterialTheme.colorScheme.outlineVariant,
        animationSpec = MotionSpec.tweenSpec(180),
        label = "doc_row_border",
    )
    val borderWidth by animateDpAsState(
        targetValue = if (selected) 1.5.dp else 1.dp,
        animationSpec = MotionSpec.tweenSpec(180),
        label = "doc_row_border_width",
    )
    Card(
        modifier = modifier
            .fillMaxWidth()
            .scale(scale)
            .combinedClickable(
                interactionSource = interaction,
                indication = LocalIndication.current,
                onClick = onClick,
                onLongClick = onLongClick,
            ),
        colors = CardDefaults.cardColors(containerColor = container),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        border = BorderStroke(borderWidth, borderColor),
    ) {
        Row(
            modifier = Modifier.padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .width(82.dp)
                    .aspectRatio(0.74f)
                    .clip(MaterialTheme.shapes.small)
                    .background(MaterialTheme.colorScheme.surfaceVariant),
            ) {
                val thumb = doc.pages.firstOrNull()?.let { DocumentStore.file(doc.id, it.thumbFile) }
                if (thumb != null && thumb.exists()) {
                    AsyncImage(
                        model = File(thumb.absolutePath),
                        contentDescription = doc.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Icon(
                            Icons.Outlined.DocumentScanner,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(28.dp),
                        )
                    }
                }
                if (doc.pageCount > 1) {
                    Surface(
                        color = MaterialTheme.colorScheme.primary,
                        contentColor = Color.White,
                        shape = MaterialTheme.shapes.extraSmall,
                        modifier = Modifier.align(Alignment.BottomEnd).padding(5.dp),
                    ) {
                        Text(
                            "${doc.pageCount} 页",
                            fontSize = 9.sp,
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
                        )
                    }
                }
            }

            Spacer(Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    doc.name,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    "${doc.pageCount} 页，${formatDate(doc.updatedAt)}",
                    fontSize = 10.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (doc.pages.firstOrNull() != null) {
                    Spacer(Modifier.height(6.dp))
                    Surface(
                        color = MaterialTheme.colorScheme.background,
                        shape = MaterialTheme.shapes.extraSmall,
                    ) {
                        Text(
                            doc.pages.first().filter.label,
                            fontSize = 9.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        )
                    }
                }
            }

            AnimatedVisibility(
                visible = selecting,
                enter = expandHorizontally(MotionSpec.tweenSpec(180)) + fadeIn(MotionSpec.tweenSpec(150)),
                exit = shrinkHorizontally(MotionSpec.tweenSpec(150)) + fadeOut(MotionSpec.tweenSpec(120)),
            ) {
                Checkbox(
                    checked = selected,
                    onCheckedChange = null,
                    modifier = Modifier.padding(start = 4.dp),
                )
            }
            AnimatedVisibility(
                visible = !selecting,
                enter = fadeIn(MotionSpec.tweenSpec(150)),
                exit = fadeOut(MotionSpec.tweenSpec(100)),
            ) {
                Icon(
                    Icons.Outlined.ChevronRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

@Composable
private fun HomeBottomBar(current: HomeTab, onSelect: (HomeTab) -> Unit, onCamera: () -> Unit) {
    NavigationBar(
        containerColor = MaterialTheme.colorScheme.surface,
        tonalElevation = 3.dp,
    ) {
        HomeNavItem(HomeTab.DOCS, current, onSelect)
        NavigationBarItem(
            selected = false,
            onClick = onCamera,
            icon = {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Outlined.CameraAlt,
                        contentDescription = "扫描",
                        tint = Color.White,
                        modifier = Modifier.size(24.dp),
                    )
                }
            },
            label = { Text("扫描") },
            colors = NavigationBarItemDefaults.colors(
                unselectedIconColor = MaterialTheme.colorScheme.primary,
                unselectedTextColor = MaterialTheme.colorScheme.primary,
            ),
        )
        HomeNavItem(HomeTab.SETTINGS, current, onSelect)
    }
}

@Composable
private fun RowScope.HomeNavItem(
    tab: HomeTab,
    current: HomeTab,
    onSelect: (HomeTab) -> Unit,
) {
    NavigationBarItem(
        selected = tab == current,
        onClick = { onSelect(tab) },
        icon = { Icon(tab.icon, contentDescription = tab.label) },
        label = { Text(tab.label) },
        colors = NavigationBarItemDefaults.colors(
            selectedIconColor = MaterialTheme.colorScheme.primary,
            selectedTextColor = MaterialTheme.colorScheme.primary,
            indicatorColor = MaterialTheme.colorScheme.primaryContainer,
            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
            unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
        ),
    )
}

@Composable
private fun SheetAction(
    icon: ImageVector,
    label: String,
    tint: Color = MaterialTheme.colorScheme.onBackground,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 24.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = tint)
        Spacer(Modifier.width(20.dp))
        Text(label, style = MaterialTheme.typography.bodyLarge, color = tint)
    }
}
