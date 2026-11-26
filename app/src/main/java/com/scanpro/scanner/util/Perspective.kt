package com.scanpro.scanner.util

import android.graphics.Bitmap
import org.opencv.android.Utils
import org.opencv.core.Core
import org.opencv.core.Mat
import org.opencv.core.MatOfPoint2f
import org.opencv.core.Point
import org.opencv.core.Scalar
import org.opencv.core.Size
import org.opencv.imgproc.Imgproc
import kotlin.math.max
import kotlin.math.sqrt

object Perspective {

    fun warp(src: Bitmap, quad: FloatArray, maxSide: Int = 3000): Bitmap {
        if (!OpenCvEngine.ensure()) {
            return Bitmap.createScaledBitmap(
                src,
                maxSide,
                (src.height.toFloat() / src.width * maxSide).toInt(),
                true,
            )
        }
        val sw = src.width.toDouble()
        val sh = src.height.toDouble()
        val srcPts = floatArrayOf(
            quad[0] * sw.toFloat(), quad[1] * sh.toFloat(),
            quad[2] * sw.toFloat(), quad[3] * sh.toFloat(),
            quad[4] * sw.toFloat(), quad[5] * sh.toFloat(),
            quad[6] * sw.toFloat(), quad[7] * sh.toFloat(),
        )

        var outW = max(dist(srcPts, 0, 2), dist(srcPts, 6, 4)).toInt().coerceAtLeast(8)
        var outH = max(dist(srcPts, 0, 6), dist(srcPts, 2, 4)).toInt().coerceAtLeast(8)
        val scale = maxSide.toFloat() / max(outW, outH)
        if (scale < 1f) {
            outW = (outW * scale).toInt().coerceAtLeast(8)
            outH = (outH * scale).toInt().coerceAtLeast(8)
        }

        val srcMat = Mat()
        val dstMat = Mat()
        val srcPoints = MatOfPoint2f()
        val dstPoints = MatOfPoint2f()
        var transform: Mat? = null
        return try {
            Utils.bitmapToMat(src, srcMat)
            srcPoints.fromArray(
                Point(srcPts[0].toDouble(), srcPts[1].toDouble()),
                Point(srcPts[2].toDouble(), srcPts[3].toDouble()),
                Point(srcPts[4].toDouble(), srcPts[5].toDouble()),
                Point(srcPts[6].toDouble(), srcPts[7].toDouble()),
            )
            dstPoints.fromArray(
                Point(0.0, 0.0),
                Point(outW.toDouble(), 0.0),
                Point(outW.toDouble(), outH.toDouble()),
                Point(0.0, outH.toDouble()),
            )
            val t = Imgproc.getPerspectiveTransform(srcPoints, dstPoints)
            transform = t
            Imgproc.warpPerspective(
                srcMat,
                dstMat,
                t,
                Size(outW.toDouble(), outH.toDouble()),
                Imgproc.INTER_LINEAR,
                Core.BORDER_CONSTANT,
                Scalar(255.0, 255.0, 255.0, 255.0),
            )
            val out = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
            Utils.matToBitmap(dstMat, out)
            out
        } catch (t: Throwable) {
            Bitmap.createScaledBitmap(src, outW, outH, true)
        } finally {
            srcMat.release()
            dstMat.release()
            srcPoints.release()
            dstPoints.release()
            transform?.release()
        }
    }

    private fun dist(p: FloatArray, a: Int, b: Int): Float {
        val dx = p[a] - p[b]
        val dy = p[a + 1] - p[b + 1]
        return sqrt(dx * dx + dy * dy)
    }
}
