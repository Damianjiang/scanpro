package com.scanpro.scanner

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.core.view.WindowCompat
import com.scanpro.scanner.data.ImportInbox
import com.scanpro.scanner.data.SettingsStore
import com.scanpro.scanner.data.WelcomeStore
import com.scanpro.scanner.ui.MainViewModel
import com.scanpro.scanner.ui.components.LoadingOverlay
import com.scanpro.scanner.ui.nav.AppNav
import com.scanpro.scanner.ui.theme.MotionSpec
import com.scanpro.scanner.ui.theme.ScanProTheme
import com.scanpro.scanner.ui.theme.isDark
import com.scanpro.scanner.ui.update.UpdateDialog
import com.scanpro.scanner.ui.welcome.WelcomeFlow

class MainActivity : ComponentActivity() {

    private val vm: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        SettingsStore.init(this)
        WelcomeStore.init(this)
        handleIntent(intent)
        enableEdgeToEdge()
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = true
            isAppearanceLightNavigationBars = true
        }
        val appVersion = BuildConfig.VERSION_NAME
        setContent {
            val settings = SettingsStore.settings
            ScanProTheme(
                accent = settings.accent,
                fontScale = settings.fontSize.scale,
                darkTheme = settings.themeMode.isDark(),
            ) {
                Surface(color = MaterialTheme.colorScheme.background) {
                    var showWelcome by remember { mutableStateOf(!WelcomeStore.completed) }
                    var showMain by remember { mutableStateOf(WelcomeStore.completed) }
                    Box(modifier = Modifier.fillMaxSize()) {
                        if (showMain) {
                            AppNav(vm)
                        }
                        AnimatedVisibility(
                            visible = showWelcome,
                            enter = if (MotionSpec.enabled) {
                                fadeIn(MotionSpec.tweenSpec(300)) +
                                    scaleIn(initialScale = 0.96f, animationSpec = MotionSpec.tweenSpec(360))
                            } else {
                                EnterTransition.None
                            },
                            exit = if (MotionSpec.enabled) {
                                fadeOut(MotionSpec.tweenSpec(420)) +
                                    scaleOut(targetScale = 0.965f, animationSpec = MotionSpec.tweenSpec(480))
                            } else {
                                ExitTransition.None
                            },
                        ) {
                            WelcomeFlow(
                                onFinish = {
                                    WelcomeStore.complete(appVersion)
                                    showMain = true
                                    showWelcome = false
                                },
                            )
                        }
                        LoadingOverlay(
                            visible = vm.importing,
                            text = vm.importStatus.ifBlank { "正在导入文件" },
                        )
                        if (showMain && vm.updateVisible) {
                            vm.updateInfo?.let { info ->
                                UpdateDialog(
                                    info = info,
                                    currentVersion = appVersion,
                                    downloading = vm.updateDownloading,
                                    progress = vm.updateProgress,
                                    status = vm.updateStatus,
                                    error = vm.updateError,
                                    onInstall = { vm.installUpdate() },
                                    onGithub = { vm.openUpdatePage() },
                                    onDismiss = { vm.dismissUpdate() },
                                )
                            }
                        }
                    }
                    LaunchedEffect(showMain) {
                        if (showMain) vm.checkForUpdates(manual = false)
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent?) {
        if (intent == null) return
        val uris = when (intent.action) {
            Intent.ACTION_SEND -> listOfNotNull(intent.streamUri())
            Intent.ACTION_SEND_MULTIPLE -> intent.streamUris()
            Intent.ACTION_VIEW -> listOfNotNull(intent.data)
            else -> emptyList()
        }
        val clipUris = intent.clipData?.let { clip ->
            (0 until clip.itemCount).mapNotNull { clip.getItemAt(it).uri }
        }.orEmpty()
        ImportInbox.push(uris + clipUris)
    }

    @Suppress("DEPRECATION")
    private fun Intent.streamUri(): Uri? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
    } else {
        getParcelableExtra(Intent.EXTRA_STREAM) as? Uri
    }

    @Suppress("DEPRECATION")
    private fun Intent.streamUris(): List<Uri> =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            getParcelableArrayListExtra(Intent.EXTRA_STREAM, Uri::class.java)?.filterNotNull().orEmpty()
        } else {
            getParcelableArrayListExtra<Uri>(Intent.EXTRA_STREAM)?.filterNotNull().orEmpty()
        }
}
