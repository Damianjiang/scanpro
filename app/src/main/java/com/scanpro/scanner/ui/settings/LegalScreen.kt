package com.scanpro.scanner.ui.settings

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.fadeIn
import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Article
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.scanpro.scanner.ui.components.LightSystemBars
import com.scanpro.scanner.ui.theme.MotionSpec
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LegalScreen(nav: NavController, doc: LegalDoc) {
    LightSystemBars()
    val context = LocalContext.current
    var content by remember(doc) { mutableStateOf<String?>(null) }
    var failed by remember(doc) { mutableStateOf(false) }

    LaunchedEffect(doc) {
        delay(220)
        content = withContext(Dispatchers.IO) {
            LegalAssets.read(context, doc)
        }
        failed = content == null
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text(doc.title, fontWeight = FontWeight.SemiBold) },
                navigationIcon = {
                    IconButton(onClick = { nav.popBackStack() }) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "返回")
                    }
                },
            )
        },
    ) { padding ->
        Box(modifier = Modifier.fillMaxSize().padding(padding)) {
            when {
                failed -> Column(
                    modifier = Modifier.fillMaxSize().padding(28.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Icon(Icons.AutoMirrored.Outlined.Article, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(44.dp))
                    Spacer(Modifier.height(10.dp))
                    Text("文件读取失败，请重新打开", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }

                content == null -> LegalLoading(doc.title)

                else -> AnimatedVisibility(
                    visible = true,
                    enter = fadeIn(MotionSpec.tweenSpec(260)),
                ) {
                    SelectionContainer {
                        Text(
                            text = content.orEmpty(),
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState())
                                .padding(start = 22.dp, end = 22.dp, top = 8.dp, bottom = 36.dp),
                            fontSize = 13.sp,
                            lineHeight = 22.sp,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LegalLoading(title: String) {
    val alpha = if (MotionSpec.enabled) {
        val pulse = rememberInfiniteTransition(label = "legal_loading")
        val value by pulse.animateFloat(
            initialValue = 0.35f,
            targetValue = 0.78f,
            animationSpec = infiniteRepeatable(MotionSpec.tweenSpec(900), RepeatMode.Reverse),
            label = "legal_alpha",
        )
        value
    } else {
        1f
    }

    Column(modifier = Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 12.dp)) {
        com.scanpro.scanner.ui.components.LoadingPill("正在读取$title")
        Spacer(Modifier.height(20.dp))
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
        ) {
            Column(modifier = Modifier.padding(18.dp)) {
                SkeletonLine(0.46f, 14.dp, alpha)
                Spacer(Modifier.height(14.dp))
                SkeletonLine(0.94f, 8.dp, alpha)
                Spacer(Modifier.height(9.dp))
                SkeletonLine(0.88f, 8.dp, alpha)
                Spacer(Modifier.height(9.dp))
                SkeletonLine(0.97f, 8.dp, alpha)
                Spacer(Modifier.height(22.dp))
                SkeletonLine(0.38f, 10.dp, alpha)
                Spacer(Modifier.height(12.dp))
                SkeletonLine(0.92f, 8.dp, alpha)
                Spacer(Modifier.height(9.dp))
                SkeletonLine(0.84f, 8.dp, alpha)
                Spacer(Modifier.height(9.dp))
                SkeletonLine(0.95f, 8.dp, alpha)
                Spacer(Modifier.height(22.dp))
                SkeletonLine(0.31f, 10.dp, alpha)
                Spacer(Modifier.height(12.dp))
                SkeletonLine(0.9f, 8.dp, alpha)
                Spacer(Modifier.height(9.dp))
                SkeletonLine(0.86f, 8.dp, alpha)
            }
        }
    }
}

@Composable
private fun SkeletonLine(fraction: Float, height: androidx.compose.ui.unit.Dp, alpha: Float) {
    Box(
        modifier = Modifier
            .fillMaxWidth(fraction)
            .height(height)
            .alpha(alpha)
            .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(4.dp)),
    )
}
