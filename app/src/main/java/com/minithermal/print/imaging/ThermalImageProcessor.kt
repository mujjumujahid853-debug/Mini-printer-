package com.minithermal.print.imaging

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import com.minithermal.print.model.DitherMode
import com.minithermal.print.model.FitMode
import com.minithermal.print.model.PrintOptions
import com.minithermal.print.model.ProcessedThermalResult
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * Converts any source Bitmap into a 1-bit monochrome thermal print buffer and WYSIWYG preview.
 */
object ThermalImageProcessor {

    private val BAYER_4X4 = arrayOf(
        intArrayOf(0, 8, 2, 10),
        intArrayOf(12, 4, 14, 6),
        intArrayOf(3, 11, 1, 9),
        intArrayOf(15, 7, 13, 5)
    )

    fun process(source: Bitmap, options: PrintOptions): ProcessedThermalResult {
        val oriented = applyTransform(source, options.rotationDeg, options.mirrorHorizontal)
        val targetWidth = options.paperWidth.widthPx
        val fitted = fitToPaperWidth(oriented, targetWidth, options.fitMode, options.marginPx)
        if (oriented !== source && oriented !== fitted) {
            oriented.recycle()
        }

        val width = fitted.width
        val height = fitted.height
        val argb = IntArray(width * height)
        fitted.getPixels(argb, 0, width, 0, 0, width, height)
        if (fitted !== source) {
            fitted.recycle()
        }

        // Convert to grayscale luminance [0..255] with brightness/contrast/invert
        val lum = FloatArray(width * height)
        val contrast = options.contrast.coerceIn(0.4f, 2.6f)
        val brightness = options.brightness.coerceIn(-100f, 100f)

        for (i in argb.indices) {
            val c = argb[i]
            val a = (c ushr 24) and 0xFF
            val r = (c ushr 16) and 0xFF
            val g = (c ushr 8) and 0xFF
            val b = c and 0xFF

            // Alpha-composite onto white thermal paper
            val alpha = a / 255f
            val compR = r * alpha + 255f * (1f - alpha)
            val compG = g * alpha + 255f * (1f - alpha)
            val compB = b * alpha + 255f * (1f - alpha)

            var gray = 0.299f * compR + 0.587f * compG + 0.114f * compB
            if (options.invertColors) {
                gray = 255f - gray
            }
            gray = ((gray - 128f) * contrast + 128f + brightness).coerceIn(0f, 255f)
            lum[i] = gray
        }

        val mono = when (options.ditherMode) {
            DitherMode.THRESHOLD -> applyThreshold(lum, options.thresholdBias.toFloat())
            DitherMode.BAYER_ORDERED -> applyBayer(lum, width, height, options.thresholdBias)
            DitherMode.FLOYD_STEINBERG -> applyErrorDiffusion(lum, width, height, options.thresholdBias.toFloat(), atkinson = false)
            DitherMode.ATKINSON -> applyErrorDiffusion(lum, width, height, options.thresholdBias.toFloat(), atkinson = true)
            DitherMode.SKETCH -> applySketchDither(lum, width, height, options.thresholdBias.toFloat())
        }

        val finalGrid: Pair<Int, ByteArray> = if (options.autoTrimWhitespace) {
            trimVerticalWhitespace(mono, width, height)
        } else {
            height to mono
        }

        val outHeight = finalGrid.first.coerceAtLeast(1)
        val outMono = finalGrid.second

        // Build warm-paper preview bitmap
        val previewPixels = IntArray(width * outHeight)
        val blackColor = Color.rgb(20, 22, 24)
        val paperColor = Color.rgb(253, 251, 246)
        for (i in outMono.indices) {
            previewPixels[i] = if (outMono[i].toInt() != 0) blackColor else paperColor
        }
        val preview = Bitmap.createBitmap(width, outHeight, Bitmap.Config.ARGB_8888)
        preview.setPixels(previewPixels, 0, width, 0, 0, width, outHeight)

        return ProcessedThermalResult(
            previewBitmap = preview,
            widthPx = width,
            heightPx = outHeight,
            monoPixels = outMono
        )
    }

    private fun applyTransform(src: Bitmap, rotationDeg: Int, mirror: Boolean): Bitmap {
        val normalizedRot = ((rotationDeg % 360) + 360) % 360
        if (normalizedRot == 0 && !mirror) return src
        val matrix = Matrix().apply {
            if (normalizedRot != 0) postRotate(normalizedRot.toFloat())
            if (mirror) postScale(-1f, 1f)
        }
        return Bitmap.createBitmap(src, 0, 0, src.width, src.height, matrix, true)
    }

    private fun fitToPaperWidth(
        src: Bitmap,
        paperWidth: Int,
        fitMode: FitMode,
        marginPx: Int
    ): Bitmap {
        val margin = marginPx.coerceIn(0, (paperWidth / 4))
        val innerWidth = (paperWidth - margin * 2).coerceAtLeast(32)

        val scale = when (fitMode) {
            FitMode.FIT_WIDTH -> innerWidth.toFloat() / src.width.toFloat()
            FitMode.CENTER_ORIGINAL -> {
                if (src.width <= innerWidth) 1f else innerWidth.toFloat() / src.width.toFloat()
            }
            FitMode.CROP_FILL -> innerWidth.toFloat() / src.width.toFloat()
        }

        val scaledW = (src.width * scale).roundToInt().coerceAtLeast(1)
        val scaledH = (src.height * scale).roundToInt().coerceAtLeast(1)

        val outHeight = when (fitMode) {
            FitMode.CROP_FILL -> scaledH + margin * 2
            else -> scaledH + margin * 2
        }.coerceAtMost(8000)

        val out = Bitmap.createBitmap(paperWidth, outHeight, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        canvas.drawColor(Color.WHITE)

        val left = ((paperWidth - scaledW) / 2f)
        val top = margin.toFloat()
        val destRect = android.graphics.RectF(left, top, left + scaledW, top + scaledH)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        canvas.drawBitmap(src, null, destRect, paint)
        return out
    }

    private fun applyThreshold(lum: FloatArray, threshold: Float): ByteArray {
        val out = ByteArray(lum.size)
        for (i in lum.indices) {
            out[i] = if (lum[i] < threshold) 1 else 0
        }
        return out
    }

    private fun applyBayer(lum: FloatArray, width: Int, height: Int, bias: Int): ByteArray {
        val out = ByteArray(lum.size)
        val shift = bias - 128
        for (y in 0 until height) {
            val row = y * width
            for (x in 0 until width) {
                val threshold = ((BAYER_4X4[y and 3][x and 3] + 0.5f) * 16f) + shift
                out[row + x] = if (lum[row + x] < threshold) 1 else 0
            }
        }
        return out
    }

    private fun applyErrorDiffusion(
        lum: FloatArray,
        width: Int,
        height: Int,
        threshold: Float,
        atkinson: Boolean
    ): ByteArray {
        val work = lum.copyOf()
        val out = ByteArray(work.size)
        for (y in 0 until height) {
            val row = y * width
            for (x in 0 until width) {
                val idx = row + x
                val old = work[idx]
                val isBlack = old < threshold
                out[idx] = if (isBlack) 1 else 0
                val newVal = if (isBlack) 0f else 255f
                val err = old - newVal

                if (atkinson) {
                    val e = err / 8f
                    if (x + 1 < width) work[idx + 1] += e
                    if (x + 2 < width) work[idx + 2] += e
                    if (y + 1 < height) {
                        val next = idx + width
                        if (x - 1 >= 0) work[next - 1] += e
                        work[next] += e
                        if (x + 1 < width) work[next + 1] += e
                    }
                    if (y + 2 < height) {
                        work[idx + width * 2] += e
                    }
                } else {
                    if (x + 1 < width) work[idx + 1] += err * 7f / 16f
                    if (y + 1 < height) {
                        val next = idx + width
                        if (x - 1 >= 0) work[next - 1] += err * 3f / 16f
                        work[next] += err * 5f / 16f
                        if (x + 1 < width) work[next + 1] += err * 1f / 16f
                    }
                }
            }
        }
        return out
    }

    private fun applySketchDither(
        lum: FloatArray,
        width: Int,
        height: Int,
        threshold: Float
    ): ByteArray {
        val edged = lum.copyOf()
        for (y in 1 until height - 1) {
            for (x in 1 until width - 1) {
                val tl = lum[(y - 1) * width + (x - 1)]
                val tc = lum[(y - 1) * width + x]
                val tr = lum[(y - 1) * width + (x + 1)]
                val ml = lum[y * width + (x - 1)]
                val mr = lum[y * width + (x + 1)]
                val bl = lum[(y + 1) * width + (x - 1)]
                val bc = lum[(y + 1) * width + x]
                val br = lum[(y + 1) * width + (x + 1)]

                val gx = -tl + tr - 2f * ml + 2f * mr - bl + br
                val gy = -tl - 2f * tc - tr + bl + 2f * bc + br
                val mag = sqrt(gx * gx + gy * gy).coerceAtMost(255f)
                val base = lum[y * width + x]
                // Darken edges and lightly brighten flat regions for clean comic/sketch output
                edged[y * width + x] = (base * 0.72f + 255f * 0.28f - mag * 0.85f).coerceIn(0f, 255f)
            }
        }
        return applyErrorDiffusion(edged, width, height, threshold, atkinson = true)
    }

    private fun trimVerticalWhitespace(
        mono: ByteArray,
        width: Int,
        height: Int
    ): Pair<Int, ByteArray> {
        var topRow = 0
        var bottomRow = height - 1

        while (topRow < height && isRowBlank(mono, topRow * width, width)) {
            topRow++
        }
        if (topRow >= height) {
            return height to mono
        }
        while (bottomRow > topRow && isRowBlank(mono, bottomRow * width, width)) {
            bottomRow--
        }

        val pad = 8
        val keepTop = (topRow - pad).coerceAtLeast(0)
        val keepBottom = (bottomRow + pad).coerceAtMost(height - 1)
        val newHeight = keepBottom - keepTop + 1
        val trimmed = ByteArray(newHeight * width)
        System.arraycopy(mono, keepTop * width, trimmed, 0, trimmed.size)
        return newHeight to trimmed
    }

    private fun isRowBlank(mono: ByteArray, rowStart: Int, width: Int): Boolean {
        for (x in 0 until width) {
            if (mono[rowStart + x].toInt() != 0) return false
        }
        return true
    }
}
