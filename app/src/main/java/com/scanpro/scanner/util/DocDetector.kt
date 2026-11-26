package com.scanpro.scanner.util

import android.graphics.Bitmap
import org.opencv.android.Utils
import org.opencv.core.Core
import org.opencv.core.Mat
import org.opencv.core.MatOfPoint
import org.opencv.core.MatOfPoint2f
import org.opencv.core.Point
import org.opencv.core.Scalar
import org.opencv.core.Size
import org.opencv.imgproc.Imgproc
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

object DocDetector {

    private const val WORK_WIDTH = 720.0
    private const val MIN_AREA = 0.10
    private const val MAX_AREA = 0.92
    private const val EDGE_MARGIN = 0.022

    fun detect(src: Bitmap): FloatArray = detectOrNull(src) ?: fullFrame()

    fun detectOrNull(src: Bitmap): FloatArray? {
        if (!OpenCvEngine.ensure()) return null

        val ratio = (WORK_WIDTH / src.width).coerceAtMost(1.0)
        val workBmp = if (ratio < 1.0) {
            Bitmap.createScaledBitmap(
                src,
                max(1, (src.width * ratio).toInt()),
                max(1, (src.height * ratio).toInt()),
                true,
            )
        } else {
            src
        }
        val workW = workBmp.width.toDouble()
        val workH = workBmp.height.toDouble()
        val total = workW * workH
        val rgba = Mat()
        val rgb = Mat()
        val gray = Mat()
        val blurred = Mat()
        val equalized = Mat()
        val hsv = Mat()
        val edges = Mat()
        val dilated = Mat()
        val mask = Mat()
        val candidates = ArrayList<FloatArray>()
        return try {
            Utils.bitmapToMat(workBmp, rgba)
            Imgproc.cvtColor(rgba, gray, Imgproc.COLOR_RGBA2GRAY)
            Imgproc.GaussianBlur(gray, blurred, Size(5.0, 5.0), 0.0)

            val median = medianOf(blurred)
            val low = max(18.0, 0.45 * median)
            val high = min(240.0, 1.25 * median + 24.0)
            Imgproc.Canny(blurred, edges, low, high)
            Imgproc.dilate(
                edges,
                dilated,
                Imgproc.getStructuringElement(Imgproc.MORPH_RECT, Size(5.0, 5.0)),
                Point(-1.0, -1.0),
                1,
            )
            findQuad(dilated, total)?.let { candidates.add(it) }

            val clahe = Imgproc.createCLAHE(2.0, Size(8.0, 8.0))
            clahe.apply(gray, equalized)
            Imgproc.GaussianBlur(equalized, blurred, Size(5.0, 5.0), 0.0)
            Imgproc.Canny(blurred, edges, 32.0, 96.0)
            dilated.setTo(Scalar(0.0))
            Imgproc.dilate(
                edges,
                dilated,
                Imgproc.getStructuringElement(Imgproc.MORPH_RECT, Size(7.0, 7.0)),
                Point(-1.0, -1.0),
                1,
            )
            findQuad(dilated, total)?.let { candidates.add(it) }

            Imgproc.threshold(blurred, mask, 0.0, 255.0, Imgproc.THRESH_BINARY + Imgproc.THRESH_OTSU)
            cleanMask(mask)
            findQuad(mask, total)?.let { candidates.add(it) }

            Imgproc.cvtColor(rgba, rgb, Imgproc.COLOR_RGBA2RGB)
            Imgproc.cvtColor(rgb, hsv, Imgproc.COLOR_RGB2HSV)
            Core.inRange(hsv, Scalar(0.0, 0.0, 118.0), Scalar(180.0, 78.0, 255.0), mask)
            cleanMask(mask)
            findQuad(mask, total)?.let { candidates.add(it) }

            Imgproc.threshold(equalized, mask, 0.0, 255.0, Imgproc.THRESH_BINARY + Imgproc.THRESH_OTSU)
            cleanMask(mask)
            findQuad(mask, total)?.let { candidates.add(it) }

            if (candidates.isEmpty()) {
                Imgproc.Canny(blurred, edges, 14.0, 48.0)
                dilated.setTo(Scalar(0.0))
                Imgproc.dilate(
                    edges,
                    dilated,
                    Imgproc.getStructuringElement(Imgproc.MORPH_RECT, Size(7.0, 7.0)),
                    Point(-1.0, -1.0),
                    1,
                )
                findQuad(dilated, total)?.let { candidates.add(it) }
            }

            chooseBest(candidates, workW, workH)?.let {
                normalize(expandQuad(it, EDGE_MARGIN, workW, workH), workW, workH)
            }
        } catch (t: Throwable) {
            null
        } finally {
            rgba.release()
            rgb.release()
            gray.release()
            blurred.release()
            equalized.release()
            hsv.release()
            edges.release()
            dilated.release()
            mask.release()
            if (workBmp !== src) workBmp.recycle()
        }
    }

    fun fullFrame(): FloatArray = floatArrayOf(0f, 0f, 1f, 0f, 1f, 1f, 0f, 1f)

    private fun cleanMask(mask: Mat) {
        Imgproc.morphologyEx(
            mask,
            mask,
            Imgproc.MORPH_CLOSE,
            Imgproc.getStructuringElement(Imgproc.MORPH_RECT, Size(9.0, 9.0)),
        )
        Imgproc.morphologyEx(
            mask,
            mask,
            Imgproc.MORPH_OPEN,
            Imgproc.getStructuringElement(Imgproc.MORPH_RECT, Size(5.0, 5.0)),
        )
    }

    private fun chooseBest(candidates: List<FloatArray>, w: Double, h: Double): FloatArray? {
        var best: FloatArray? = null
        var bestScore = 0.0
        for (p in candidates) {
            val area = quadArea(p).toDouble() / (w * h)
            if (area < MIN_AREA) continue
            val sideScore = sideScore(p)
            if (sideScore <= 0.0) continue
            val score = area * sideScore
            if (score > bestScore) {
                bestScore = score
                best = p
            }
        }
        return best
    }

    private fun findQuad(binary: Mat, total: Double): FloatArray? {
        val contours = ArrayList<MatOfPoint>()
        val hierarchy = Mat()
        var best: FloatArray? = null
        var bestScore = 0.0
        try {
            Imgproc.findContours(
                binary,
                contours,
                hierarchy,
                Imgproc.RETR_LIST,
                Imgproc.CHAIN_APPROX_SIMPLE,
            )
            for (contour in contours) {
                val area = Imgproc.contourArea(contour)
                if (area < total * MIN_AREA || area > total * MAX_AREA) continue
                if (touchesAllBorders(contour, binary.cols(), binary.rows())) continue
                val curve = MatOfPoint2f(*contour.toArray())
                try {
                    val perimeter = Imgproc.arcLength(curve, true)
                    val candidates = ArrayList<FloatArray>()
                    for (eps in floatArrayOf(0.018f, 0.028f, 0.045f, 0.065f)) {
                        val approx = MatOfPoint2f()
                        try {
                            Imgproc.approxPolyDP(curve, approx, eps * perimeter, true)
                            if (approx.total() == 4L) {
                                val p = approx.toArray()
                                if (isConvex(p)) {
                                    val pts = floatArrayOf(
                                        p[0].x.toFloat(), p[0].y.toFloat(),
                                        p[1].x.toFloat(), p[1].y.toFloat(),
                                        p[2].x.toFloat(), p[2].y.toFloat(),
                                        p[3].x.toFloat(), p[3].y.toFloat(),
                                    )
                                    if (plausible(pts, total)) candidates.add(pts)
                                }
                            }
                        } finally {
                            approx.release()
                        }
                    }
                    if (candidates.isEmpty()) {
                        val rect = Imgproc.minAreaRect(curve)
                        val rectArea = rect.size.width * rect.size.height
                        if (rectArea > total * MIN_AREA && area / rectArea > 0.58) {
                            val pts = rectPoints(rect)
                            if (plausible(pts, total)) candidates.add(pts)
                        }
                    }
                    for (pts in candidates) {
                        val qArea = quadArea(pts).toDouble()
                        val fill = (qArea / area).coerceIn(0.0, 1.0)
                        val score = qArea * (0.65 + 0.35 * fill)
                        if (score > bestScore) {
                            bestScore = score
                            best = pts
                        }
                    }
                } finally {
                    curve.release()
                }
            }
        } finally {
            hierarchy.release()
            contours.forEach { it.release() }
        }
        return best
    }

    private fun plausible(p: FloatArray, total: Double): Boolean {
        val area = quadArea(p).toDouble()
        if (area < total * MIN_AREA || area > total * MAX_AREA) return false
        val sides = sideLengths(p)
        val minSide = sides.minOrNull() ?: return false
        val maxSide = sides.maxOrNull() ?: return false
        if (minSide < 24.0 || maxSide / minSide > 8.0) return false
        return isConvex(
            arrayOf(
                Point(p[0].toDouble(), p[1].toDouble()),
                Point(p[2].toDouble(), p[3].toDouble()),
                Point(p[4].toDouble(), p[5].toDouble()),
                Point(p[6].toDouble(), p[7].toDouble()),
            ),
        )
    }

    private fun sideScore(p: FloatArray): Double {
        val sides = sideLengths(p)
        val minSide = sides.minOrNull() ?: return 0.0
        val maxSide = sides.maxOrNull() ?: return 0.0
        if (minSide < 24.0 || maxSide / minSide > 8.0) return 0.0
        return (minSide / maxSide).coerceIn(0.15, 1.0)
    }

    private fun sideLengths(p: FloatArray): List<Double> {
        val lengths = ArrayList<Double>(4)
        for (i in 0 until 4) {
            val j = (i + 1) % 4
            lengths.add(
                hypot(
                    (p[j * 2] - p[i * 2]).toDouble(),
                    (p[j * 2 + 1] - p[i * 2 + 1]).toDouble(),
                ),
            )
        }
        return lengths
    }

    private fun touchesAllBorders(contour: MatOfPoint, cols: Int, rows: Int): Boolean {
        var left = false
        var top = false
        var right = false
        var bottom = false
        for (point in contour.toArray()) {
            if (point.x <= 1.5) left = true
            if (point.y <= 1.5) top = true
            if (point.x >= cols - 1.5) right = true
            if (point.y >= rows - 1.5) bottom = true
        }
        return left && top && right && bottom
    }

    private fun rectPoints(rect: org.opencv.core.RotatedRect): FloatArray {
        val p = arrayOfNulls<Point>(4)
        rect.points(p)
        return floatArrayOf(
            p[0]!!.x.toFloat(), p[0]!!.y.toFloat(),
            p[1]!!.x.toFloat(), p[1]!!.y.toFloat(),
            p[2]!!.x.toFloat(), p[2]!!.y.toFloat(),
            p[3]!!.x.toFloat(), p[3]!!.y.toFloat(),
        )
    }

    private fun isConvex(points: Array<Point>): Boolean {
        var sign = 0
        for (i in 0 until 4) {
            val a = points[i]
            val b = points[(i + 1) % 4]
            val c = points[(i + 2) % 4]
            val cross = (b.x - a.x) * (c.y - b.y) - (b.y - a.y) * (c.x - b.x)
            if (abs(cross) < 1e-6) continue
            val s = if (cross > 0) 1 else -1
            if (sign == 0) sign = s else if (s != sign) return false
        }
        return sign != 0
    }

    private fun quadArea(p: FloatArray): Float {
        var sum = 0.0
        for (i in 0 until 4) {
            val j = (i + 1) % 4
            sum += p[i * 2].toDouble() * p[j * 2 + 1] - p[j * 2].toDouble() * p[i * 2 + 1]
        }
        return (abs(sum) / 2.0).toFloat()
    }

    private fun expandQuad(pts: FloatArray, factor: Double, w: Double, h: Double): FloatArray {
        val cx = (pts[0] + pts[2] + pts[4] + pts[6]) / 4.0
        val cy = (pts[1] + pts[3] + pts[5] + pts[7]) / 4.0
        val out = FloatArray(8)
        val scale = 1.0 + factor
        for (i in 0 until 4) {
            out[i * 2] = (cx + (pts[i * 2] - cx) * scale).toFloat().coerceIn(0f, w.toFloat())
            out[i * 2 + 1] = (cy + (pts[i * 2 + 1] - cy) * scale).toFloat().coerceIn(0f, h.toFloat())
        }
        return out
    }

    private fun normalize(pts: FloatArray, w: Double, h: Double): FloatArray {
        val ordered = orderCorners(
            floatArrayOf(
                (pts[0] / w).toFloat(), (pts[1] / h).toFloat(),
                (pts[2] / w).toFloat(), (pts[3] / h).toFloat(),
                (pts[4] / w).toFloat(), (pts[5] / h).toFloat(),
                (pts[6] / w).toFloat(), (pts[7] / h).toFloat(),
            )
        )
        for (i in ordered.indices) ordered[i] = ordered[i].coerceIn(0f, 1f)
        if (abs(quadArea(ordered)) < MIN_AREA.toFloat()) return fullFrame()
        return ordered
    }

    private fun orderCorners(p: FloatArray): FloatArray {
        val points = List(4) { floatArrayOf(p[it * 2], p[it * 2 + 1]) }
        val sorted = points.sortedBy { it[0] + it[1] }
        val tl = sorted[0]
        val br = sorted[3]
        val mid = sorted.subList(1, 3)
        val tr = if (mid[0][0] > mid[1][0]) mid[0] else mid[1]
        val bl = if (mid[0][0] > mid[1][0]) mid[1] else mid[0]
        return floatArrayOf(tl[0], tl[1], tr[0], tr[1], br[0], br[1], bl[0], bl[1])
    }

    private fun medianOf(gray: Mat): Double {
        val data = ByteArray(gray.rows() * gray.cols())
        gray.get(0, 0, data)
        val hist = IntArray(256)
        for (b in data) hist[b.toInt() and 0xFF]++
        val total = data.size
        var acc = 0
        for (i in 0..255) {
            acc += hist[i]
            if (acc >= total / 2) return i.toDouble()
        }
        return 127.0
    }
}
