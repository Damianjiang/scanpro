package com.scanpro.scanner.util

import android.graphics.Bitmap
import com.scanpro.scanner.data.ScanFilter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.opencv.android.Utils
import org.opencv.core.Core
import org.opencv.core.CvType
import org.opencv.core.Mat
import org.opencv.core.MatOfFloat
import org.opencv.core.MatOfInt
import org.opencv.core.Point
import org.opencv.core.Scalar
import org.opencv.core.Size
import org.opencv.imgproc.Imgproc
import kotlin.math.max
import kotlin.math.min

object Filters {

    suspend fun apply(src: Bitmap, filter: ScanFilter): Bitmap = withContext(Dispatchers.Default) {
        if (filter == ScanFilter.ORIGINAL || !OpenCvEngine.ensure()) {
            return@withContext src.copy(Bitmap.Config.ARGB_8888, false)
        }
        val rgba = Mat()
        val rgb = Mat()
        var result: Mat? = null
        try {
            Utils.bitmapToMat(src, rgba)
            Imgproc.cvtColor(rgba, rgb, Imgproc.COLOR_RGBA2RGB)

            result = when (filter) {
                ScanFilter.ORIGINAL -> rgb.clone()
                ScanFilter.ENHANCE -> enhance(rgb)
                ScanFilter.SHADOW -> flattenIllumination(rgb)
                ScanFilter.MAGIC -> magic(rgb)
                ScanFilter.GRAY -> toGray(rgb)
                ScanFilter.BW -> binarize(rgb, 12.0)
                ScanFilter.INK -> binarize(rgb, 26.0)
                ScanFilter.EXAM -> exam(rgb)
                ScanFilter.HANDWRITING -> handwriting(rgb)
            }

            val outRgba = Mat()
            try {
                Imgproc.cvtColor(result, outRgba, Imgproc.COLOR_RGB2RGBA)
                val out = Bitmap.createBitmap(src.width, src.height, Bitmap.Config.ARGB_8888)
                Utils.matToBitmap(outRgba, out)
                out
            } finally {
                outRgba.release()
            }
        } catch (t: Throwable) {
            src.copy(Bitmap.Config.ARGB_8888, false)
        } finally {
            result?.release()
            rgb.release()
            rgba.release()
        }
    }

    private fun enhance(src: Mat): Mat {
        val flat = flattenIllumination(src)
        try {
            return whitePatch(flat)
        } finally {
            flat.release()
        }
    }

    private fun magic(src: Mat): Mat {
        val base = enhance(src)
        try {
            saturate(base, 1.22)
            sharpen(base)
            return base
        } catch (t: Throwable) {
            return base
        }
    }

    private fun flattenIllumination(src: Mat): Mat {
        val gray = Mat()
        val small = Mat()
        val bgSmall = Mat()
        val bg = Mat()
        val bg3 = Mat()
        val out = Mat()
        val kernel = Imgproc.getStructuringElement(Imgproc.MORPH_RECT, Size(25.0, 25.0))
        try {
            Imgproc.cvtColor(src, gray, Imgproc.COLOR_RGB2GRAY)
            val scale = 480.0 / max(src.cols(), src.rows())
            Imgproc.resize(gray, small, Size(0.0, 0.0), scale, scale, Imgproc.INTER_AREA)
            Imgproc.dilate(small, bgSmall, kernel)
            Imgproc.GaussianBlur(bgSmall, bgSmall, Size(0.0, 0.0), 6.0)
            Imgproc.resize(bgSmall, bg, src.size(), 0.0, 0.0, Imgproc.INTER_LINEAR)
            Core.max(bg, Scalar(28.0), bg)
            Imgproc.cvtColor(bg, bg3, Imgproc.COLOR_GRAY2RGB)
            Core.divide(src, bg3, out, 244.0)
            Core.min(out, Scalar(255.0, 255.0, 255.0), out)
            return out
        } finally {
            kernel.release()
            gray.release()
            small.release()
            bgSmall.release()
            bg.release()
            bg3.release()
        }
    }

    private fun whitePatch(src: Mat): Mat {
        val channels = ArrayList<Mat>()
        Core.split(src, channels)
        try {
            for (i in 0..2) {
                val p = percentile(channels[i], 0.98)
                val gain = if (p > 30.0) (248.0 / p).coerceIn(0.9, 1.45) else 1.0
                Core.multiply(channels[i], Scalar(gain), channels[i])
            }
            val out = Mat()
            Core.merge(channels, out)
            return out
        } finally {
            channels.forEach { it.release() }
        }
    }

    private fun percentile(ch: Mat, p: Double): Double {
        val small = Mat()
        val hist = Mat()
        try {
            Imgproc.resize(ch, small, Size(256.0, 256.0), 0.0, 0.0, Imgproc.INTER_AREA)
            Imgproc.calcHist(
                listOf(small),
                MatOfInt(0),
                Mat(),
                hist,
                MatOfInt(256),
                MatOfFloat(0f, 256f),
            )
            val total = small.rows().toDouble() * small.cols()
            var acc = 0.0
            for (i in 0 until 256) {
                acc += hist.get(i, 0)[0]
                if (acc >= total * p) return i.toDouble()
            }
            return 255.0
        } finally {
            small.release()
            hist.release()
        }
    }

    private fun saturate(src: Mat, factor: Double) {
        val hsv = Mat()
        val out = Mat()
        val ch = ArrayList<Mat>()
        try {
            Imgproc.cvtColor(src, hsv, Imgproc.COLOR_RGB2HSV)
            Core.split(hsv, ch)
            Core.multiply(ch[1], Scalar(factor, 0.0, 0.0, 0.0), ch[1])
            Core.merge(ch, hsv)
            Imgproc.cvtColor(hsv, out, Imgproc.COLOR_HSV2RGB)
            out.copyTo(src)
        } finally {
            ch.forEach { it.release() }
            hsv.release()
            out.release()
        }
    }

    private fun sharpen(src: Mat) {
        val kernel = Mat(3, 3, CvType.CV_32F, Scalar(0.0))
        val dst = Mat()
        try {
            kernel.put(0, 0, 0.0, -0.18, 0.0, -0.18, 1.72, -0.18, 0.0, -0.18, 0.0)
            Imgproc.filter2D(src, dst, -1, kernel)
            dst.copyTo(src)
        } finally {
            kernel.release()
            dst.release()
        }
    }

    private fun exam(src: Mat): Mat {
        val flat = flattenIllumination(src)
        val gray = Mat()
        val out = Mat()
        try {
            Imgproc.cvtColor(flat, gray, Imgproc.COLOR_RGB2GRAY)
            val clahe = Imgproc.createCLAHE(1.7, Size(8.0, 8.0))
            clahe.apply(gray, gray)
            Core.add(gray, Scalar(7.0), gray)
            Imgproc.cvtColor(gray, out, Imgproc.COLOR_GRAY2RGB)
            return out
        } finally {
            flat.release()
            gray.release()
        }
    }

    private fun handwriting(src: Mat): Mat {
        val flat = flattenIllumination(src)
        val hsv = Mat()
        val gray = Mat()
        val colored = Mat()
        val pencil = Mat()
        val mask = Mat()
        val openKernel = Imgproc.getStructuringElement(Imgproc.MORPH_ELLIPSE, Size(2.0, 2.0))
        val growKernel = Imgproc.getStructuringElement(Imgproc.MORPH_ELLIPSE, Size(3.0, 3.0))
        var owned = false
        try {
            Imgproc.cvtColor(flat, hsv, Imgproc.COLOR_RGB2HSV)
            Core.inRange(hsv, Scalar(0.0, 42.0, 35.0), Scalar(180.0, 255.0, 245.0), colored)

            Imgproc.cvtColor(flat, gray, Imgproc.COLOR_RGB2GRAY)
            Core.inRange(gray, Scalar(70.0), Scalar(190.0), pencil)

            Core.bitwise_or(colored, pencil, mask)
            Imgproc.morphologyEx(mask, mask, Imgproc.MORPH_OPEN, openKernel)
            Imgproc.dilate(mask, mask, growKernel, Point(-1.0, -1.0), 1)
            flat.setTo(Scalar(255.0, 255.0, 255.0), mask)
            owned = true
            return flat
        } finally {
            if (!owned) flat.release()
            hsv.release()
            gray.release()
            colored.release()
            pencil.release()
            mask.release()
            openKernel.release()
            growKernel.release()
        }
    }

    private fun toGray(src: Mat): Mat {
        val gray = Mat()
        val out = Mat()
        try {
            Imgproc.cvtColor(src, gray, Imgproc.COLOR_RGB2GRAY)
            Imgproc.cvtColor(gray, out, Imgproc.COLOR_GRAY2RGB)
            return out
        } finally {
            gray.release()
        }
    }

    private fun binarize(src: Mat, c: Double): Mat {
        val gray = Mat()
        val bin = Mat()
        val out = Mat()
        try {
            Imgproc.cvtColor(src, gray, Imgproc.COLOR_RGB2GRAY)
            var block = (min(src.cols(), src.rows()) / 45).toInt()
            if (block % 2 == 0) block++
            block = block.coerceIn(15, 81)
            Imgproc.adaptiveThreshold(
                gray,
                bin,
                255.0,
                Imgproc.ADAPTIVE_THRESH_GAUSSIAN_C,
                Imgproc.THRESH_BINARY,
                block,
                c,
            )
            Imgproc.cvtColor(bin, out, Imgproc.COLOR_GRAY2RGB)
            return out
        } finally {
            gray.release()
            bin.release()
        }
    }
}
