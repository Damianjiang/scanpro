package com.scanpro.scanner.ui.nav

import android.widget.Toast
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.platform.LocalContext
import androidx.navigation.NavController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.scanpro.scanner.data.ImportInbox
import com.scanpro.scanner.data.SettingsStore
import com.scanpro.scanner.ui.MainViewModel
import com.scanpro.scanner.ui.theme.MotionSpec
import com.scanpro.scanner.ui.batch.BatchReviewScreen
import com.scanpro.scanner.ui.batch.DocCreatedScreen
import com.scanpro.scanner.ui.camera.CameraScreen
import com.scanpro.scanner.ui.doc.DocumentScreen
import com.scanpro.scanner.ui.doc.EraseScreen
import com.scanpro.scanner.ui.home.HomeScreen
import com.scanpro.scanner.ui.ocr.OcrScreen
import com.scanpro.scanner.ui.scan.CropScreen
import com.scanpro.scanner.ui.scan.FilterScreen
import com.scanpro.scanner.ui.settings.AboutScreen
import com.scanpro.scanner.ui.settings.LegalDoc
import com.scanpro.scanner.ui.settings.LegalScreen
import kotlinx.coroutines.flow.collect

object Routes {
    const val HOME = "home"
    const val CAMERA = "camera"
    const val CROP = "crop"
    const val FILTER = "filter"
    const val ABOUT = "about"
    const val DOC = "doc/{docId}"
    const val OCR = "ocr/{docId}"
    const val BATCH = "batch/{docId}"
    const val DONE = "done/{docId}"
    const val LEGAL = "legal/{type}"
    const val ERASE = "erase/{docId}/{pageId}"

    fun doc(id: String) = "doc/$id"
    fun ocr(id: String) = "ocr/$id"
    fun batch(id: String) = "batch/$id"
    fun done(id: String) = "done/$id"
    fun legal(type: String) = "legal/$type"
    fun erase(docId: String, pageId: String) = "erase/$docId/$pageId"
}

@Composable
fun AppNav(vm: MainViewModel) {
    val nav = rememberNavController()
    NavHost(
        navController = nav,
        startDestination = Routes.HOME,
        enterTransition = {
            if (!MotionSpec.enabled) {
                EnterTransition.None
            } else {
                fadeIn(MotionSpec.tweenSpec(220)) +
                    slideInHorizontally(MotionSpec.tweenSpec(280)) { (it * MotionSpec.distance / 10).toInt() }
            }
        },
        exitTransition = {
            if (!MotionSpec.enabled) {
                ExitTransition.None
            } else {
                fadeOut(MotionSpec.tweenSpec(160)) +
                    slideOutHorizontally(MotionSpec.tweenSpec(220)) { (-it * MotionSpec.distance / 14).toInt() }
            }
        },
        popEnterTransition = {
            if (!MotionSpec.enabled) {
                EnterTransition.None
            } else {
                fadeIn(MotionSpec.tweenSpec(220)) +
                    slideInHorizontally(MotionSpec.tweenSpec(260)) { (-it * MotionSpec.distance / 10).toInt() }
            }
        },
        popExitTransition = {
            if (!MotionSpec.enabled) {
                ExitTransition.None
            } else {
                fadeOut(MotionSpec.tweenSpec(160)) +
                    slideOutHorizontally(MotionSpec.tweenSpec(220)) { (it * MotionSpec.distance / 14).toInt() }
            }
        },
    ) {
        composable(Routes.HOME) { HomeScreen(vm, nav) }
        composable(Routes.CAMERA) { CameraScreen(vm, nav) }
        composable(Routes.CROP) { CropScreen(vm, nav) }
        composable(Routes.FILTER) { FilterScreen(vm, nav) }
        composable(Routes.ABOUT) { AboutScreen(nav, vm) }
        composable(Routes.LEGAL) { entry ->
            val type = entry.arguments?.getString("type").orEmpty()
            val doc = runCatching { LegalDoc.valueOf(type) }.getOrDefault(LegalDoc.TERMS)
            LegalScreen(nav, doc)
        }
        composable(Routes.DOC) { entry ->
            DocumentScreen(vm, nav, entry.arguments?.getString("docId").orEmpty())
        }
        composable(Routes.ERASE) { entry ->
            EraseScreen(
                vm = vm,
                nav = nav,
                docId = entry.arguments?.getString("docId").orEmpty(),
                pageId = entry.arguments?.getString("pageId").orEmpty(),
            )
        }
        composable(Routes.BATCH) { entry ->
            BatchReviewScreen(vm, nav, entry.arguments?.getString("docId").orEmpty())
        }
        composable(Routes.DONE) { entry ->
            DocCreatedScreen(vm, nav, entry.arguments?.getString("docId").orEmpty())
        }
        composable(Routes.OCR) { entry ->
            OcrScreen(vm, nav, entry.arguments?.getString("docId").orEmpty())
        }
    }
    val context = LocalContext.current
    val launchedWithShare = remember { ImportInbox.pending.isNotEmpty() }
    LaunchedEffect(Unit) {
        snapshotFlow { ImportInbox.pending }.collect { pending ->
            if (pending.isNotEmpty()) {
                val incoming = ImportInbox.take()
                vm.importIncoming(incoming, null) { docId ->
                    if (docId != null) {
                        nav.navigate(Routes.doc(docId))
                    } else {
                        Toast.makeText(context, "导入失败，请换一个文件试试", Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }
    }
    LaunchedEffect(Unit) {
        if (!launchedWithShare && SettingsStore.settings.startInCamera) {
            nav.navigate(Routes.CAMERA)
        }
    }
}
