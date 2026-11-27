package com.scanpro.scanner.ui.settings

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Gavel
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Source
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.scanpro.scanner.R
import com.scanpro.scanner.data.SettingsStore
import com.scanpro.scanner.ui.MainViewModel
import com.scanpro.scanner.ui.components.LightSystemBars
import com.scanpro.scanner.ui.nav.Routes
import com.scanpro.scanner.ui.theme.MotionSpec

private const val PROJECT_URL = "https://github.com/Damianjiang/scanpro"

private data class OpenComponent(
    val name: String,
    val version: String,
    val license: String,
    val purpose: String,
    val url: String,
)

private val components = listOf(
    OpenComponent(
        name = "OpenCV",
        version = "4.10.0",
        license = "Apache License 2.0",
        purpose = "透视校正、边缘检测、去阴影和试卷增强",
        url = "https://github.com/opencv/opencv",
    ),
    OpenComponent(
        name = "CameraX",
        version = "1.3.4",
        license = "Apache License 2.0",
        purpose = "相机取景、拍照和生命周期管理",
        url = "https://github.com/androidx/androidx",
    ),
    OpenComponent(
        name = "Jetpack Compose",
        version = "2024.09",
        license = "Apache License 2.0",
        purpose = "界面、布局和页面动画",
        url = "https://github.com/androidx/androidx",
    ),
    OpenComponent(
        name = "Coil",
        version = "2.6.0",
        license = "Apache License 2.0",
        purpose = "缩略图和本地图片加载",
        url = "https://github.com/coil-kt/coil",
    ),
    OpenComponent(
        name = "Kotlin Coroutines",
        version = "1.8.1",
        license = "Apache License 2.0",
        purpose = "后台图像处理与线程调度",
        url = "https://github.com/Kotlin/kotlinx.coroutines",
    ),
    OpenComponent(
        name = "ML Kit 中文文字识别",
        version = "16.0.0",
        license = "Google ML Kit 服务条款，示例仓库 Apache License 2.0",
        purpose = "离线识别中文印刷体，用于文字提取和试卷重排",
        url = "https://github.com/googlesamples/mlkit",
    ),
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AboutScreen(nav: NavController, vm: MainViewModel) {
    LightSystemBars()
    val context = LocalContext.current
    val version = remember {
        runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }
            .getOrNull()
            .orEmpty()
    }
    var shown by remember { mutableStateOf(false) }
    var resetConfirm by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { shown = true }
    val contentAlpha by animateFloatAsState(
        targetValue = if (shown) 1f else 0f,
        animationSpec = MotionSpec.tweenSpec(320),
        label = "about_alpha",
    )
    val iconScale by animateFloatAsState(
        targetValue = if (shown) 1f else 0.7f,
        animationSpec = MotionSpec.bouncySpec(380),
        label = "about_icon_scale",
    )

    fun openGithub(url: String) {
        runCatching {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        }.onFailure {
            Toast.makeText(context, "没有找到可打开链接的应用", Toast.LENGTH_SHORT).show()
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text("关于", fontWeight = FontWeight.SemiBold) },
                navigationIcon = {
                    IconButton(onClick = { nav.popBackStack() }) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "返回")
                    }
                },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp)
                .graphicsLayer {
                    alpha = contentAlpha
                },
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.height(22.dp))
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .size(86.dp)
                    .graphicsLayer {
                        scaleX = iconScale
                        scaleY = iconScale
                    },
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Image(
                        painter = painterResource(R.drawable.ic_launcher_foreground_new),
                        contentDescription = null,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.size(58.dp),
                    )
                }
            }
            Spacer(Modifier.height(14.dp))
            Text("扫描王", fontSize = 23.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(4.dp))
            Text(
                "版本 $version",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(18.dp))

            InfoCard(
                icon = Icons.Outlined.Security,
                title = "文件留在本机",
                body = "扫描、识别、PDF 和 Word 都在设备上完成。除检查更新和下载新版安装包外，应用不会联网，也没有广告和统计 SDK。",
                tint = MaterialTheme.colorScheme.primary,
            )

            Spacer(Modifier.height(12.dp))
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(enabled = !vm.updateChecking) { vm.checkForUpdates(manual = true) },
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                shape = RoundedCornerShape(16.dp),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.11f),
                        modifier = Modifier.size(36.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                Icons.Outlined.SystemUpdate,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(19.dp),
                            )
                        }
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("检查更新", fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.height(2.dp))
                        Text(
                            when {
                                vm.updateChecking -> "正在测试节点并检查 GitHub 版本"
                                vm.updateStatus.isNotBlank() -> vm.updateStatus
                                else -> "启动时自动检查 GitHub 最新版本"
                            },
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Icon(
                        Icons.Outlined.ChevronRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }

            Spacer(Modifier.height(22.dp))
            SectionTitle("开源与署名")
            InfoCard(
                icon = Icons.Outlined.Source,
                title = "开源免费",
                body = "本项目是开源软件，所有功能免费，没有付费、订阅或内购。\n开发者：Damianjiang\n仓库：https://github.com/Damianjiang/scanpro\nMIT 许可证。再分发时不得移除署名、仓库地址和第三方组件链接。",
                tint = MaterialTheme.colorScheme.primary,
            )
            Spacer(Modifier.height(8.dp))
            OutlinedButton(
                onClick = { openGithub(PROJECT_URL) },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(Icons.AutoMirrored.Outlined.OpenInNew, contentDescription = null, modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(5.dp))
                Text("打开 GitHub 仓库", fontSize = 12.sp)
            }

            Spacer(Modifier.height(22.dp))
            SectionTitle("法律与隐私")
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                shape = RoundedCornerShape(16.dp),
            ) {
                Column {
                    LegalRow(Icons.Outlined.Gavel, "用户协议", "使用规则与责任说明") {
                        nav.navigate(Routes.legal(LegalDoc.TERMS.name))
                    }
                    LegalRow(Icons.Outlined.Lock, "隐私政策", "本地数据、权限和日志说明") {
                        nav.navigate(Routes.legal(LegalDoc.PRIVACY.name))
                    }
                    LegalRow(Icons.Outlined.Description, "权限说明", "相机与存储权限的用途") {
                        nav.navigate(Routes.legal(LegalDoc.PERMISSIONS.name))
                    }
                    LegalRow(Icons.Outlined.Source, "开源许可", "MIT、署名要求和第三方组件链接") {
                        nav.navigate(Routes.legal(LegalDoc.LICENSES.name))
                    }
                }
            }

            Spacer(Modifier.height(22.dp))
            SectionTitle("开源组件")
            Text(
                "这些组件只用于本地图像处理、相机和界面。点开可查看来源与许可证。",
                modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp),
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(6.dp))
            components.forEach { component ->
                ComponentCard(component, onOpen = { openGithub(component.url) })
                Spacer(Modifier.height(10.dp))
            }

            Spacer(Modifier.height(22.dp))
            Text(
                "由 Damianjiang 制作\n本项目以 MIT 许可证开源",
                fontSize = 11.sp,
                lineHeight = 18.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            )

            Spacer(Modifier.height(26.dp))
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { resetConfirm = true },
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.error.copy(alpha = 0.07f),
                ),
                elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                shape = RoundedCornerShape(16.dp),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        Icons.Outlined.Refresh,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(22.dp),
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "恢复默认设置",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.error,
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            "清空所有偏好，已扫描的文档不会删除",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Icon(
                        Icons.Outlined.ChevronRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
            Spacer(Modifier.height(30.dp))
        }
    }

    if (resetConfirm) {
        AlertDialog(
            onDismissRequest = { resetConfirm = false },
            title = { Text("恢复默认设置？") },
            text = {
                Text("主题、字号、动画、启动页、默认滤镜等会回到初始状态。已扫描的文档、图片和导出文件都不会删除。")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        SettingsStore.reset()
                        resetConfirm = false
                        Toast.makeText(context, "已恢复默认设置", Toast.LENGTH_SHORT).show()
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                ) {
                    Text("恢复")
                }
            },
            dismissButton = {
                TextButton(onClick = { resetConfirm = false }) {
                    Text("取消")
                }
            },
        )
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text,
        modifier = Modifier.fillMaxWidth().padding(start = 4.dp, bottom = 6.dp),
        fontSize = 15.sp,
        fontWeight = FontWeight.Bold,
    )
}

@Composable
private fun InfoCard(icon: ImageVector, title: String, body: String, tint: Color) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = tint.copy(alpha = 0.09f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        shape = RoundedCornerShape(16.dp),
    ) {
        Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.Top) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(12.dp))
            Column {
                Text(title, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(3.dp))
                Text(body, fontSize = 11.sp, lineHeight = 17.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun LegalRow(icon: ImageVector, title: String, desc: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Surface(
            shape = RoundedCornerShape(9.dp),
            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.11f),
            modifier = Modifier.size(34.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
            }
        }
        Spacer(Modifier.width(11.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            Text(desc, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Icon(Icons.Outlined.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(17.dp))
    }
}

@Composable
private fun ComponentCard(component: OpenComponent, onOpen: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        shape = RoundedCornerShape(14.dp),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(component.name, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.width(7.dp))
                Text(
                    component.version,
                    fontSize = 10.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.height(3.dp))
            Text(
                component.license,
                fontSize = 10.sp,
                color = MaterialTheme.colorScheme.primary,
            )
            Spacer(Modifier.height(5.dp))
            Text(
                component.purpose,
                fontSize = 11.sp,
                lineHeight = 16.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
            ) {
                OutlinedButton(
                    onClick = onOpen,
                    modifier = Modifier.height(34.dp),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp),
                ) {
                    Icon(Icons.AutoMirrored.Outlined.OpenInNew, contentDescription = null, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("前往 GitHub", fontSize = 11.sp)
                }
            }
        }
    }
}
