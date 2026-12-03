package com.minithermal.print.imaging

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import com.google.zxing.EncodeHintType
import com.google.zxing.MultiFormatWriter
import com.minithermal.print.model.BarcodeKind
import com.minithermal.print.model.BlockKind
import com.minithermal.print.model.NoteAlign
import com.minithermal.print.model.NoteBlock
import com.minithermal.print.model.NoteBorderStyle
import com.minithermal.print.model.NoteFontFamily
import kotlin.math.roundToInt

object NoteRenderer {

    fun render(
        blocks: List<NoteBlock>,
        paperWidthPx: Int,
        fontFamily: NoteFontFamily,
        baseFontPx: Float,
        align: NoteAlign,
        borderStyle: NoteBorderStyle,
        lineSpacingMult: Float
    ): Bitmap {
        val outerPad = when (borderStyle) {
            NoteBorderStyle.NONE -> 12
            else -> 22
        }
        val contentWidth = (paperWidthPx - outerPad * 2).coerceAtLeast(80)

        val typeface = when (fontFamily) {
            NoteFontFamily.SANS -> Typeface.SANS_SERIF
            NoteFontFamily.SERIF -> Typeface.SERIF
            NoteFontFamily.MONO -> Typeface.MONOSPACE
        }

        val layoutAlign = when (align) {
            NoteAlign.LEFT -> Layout.Alignment.ALIGN_NORMAL
            NoteAlign.CENTER -> Layout.Alignment.ALIGN_CENTER
            NoteAlign.RIGHT -> Layout.Alignment.ALIGN_OPPOSITE
        }

        val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = baseFontPx
            this.typeface = typeface
        }
        val headingPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = (baseFontPx * 1.45f).coerceAtMost(64f)
            this.typeface = Typeface.create(typeface, Typeface.BOLD)
        }

        // First measure total height
        val items = mutableListOf<Pair<NoteBlock, StaticLayout?>>()
        var yCursor = outerPad.toFloat()

        for (block in blocks) {
            when (block.kind) {
                BlockKind.DIVIDER -> {
                    items += block to null
                    yCursor += 22f
                }
                BlockKind.HEADING -> {
                    val text = block.text.ifBlank { " " }
                    val layout = StaticLayout.Builder
                        .obtain(text, 0, text.length, headingPaint, contentWidth)
                        .setAlignment(layoutAlign)
                        .setLineSpacing(0f, lineSpacingMult)
                        .build()
                    items += block to layout
                    yCursor += layout.height + 10f
                }
                BlockKind.BODY -> {
                    val text = block.text.ifBlank { " " }
                    val layout = StaticLayout.Builder
                        .obtain(text, 0, text.length, bodyPaint, contentWidth)
                        .setAlignment(layoutAlign)
                        .setLineSpacing(0f, lineSpacingMult)
                        .build()
                    items += block to layout
                    yCursor += layout.height + 8f
                }
                BlockKind.CHECKBOX -> {
                    val boxSize = (baseFontPx * 0.9f).roundToInt()
                    val textWidth = (contentWidth - boxSize - 14).coerceAtLeast(40)
                    val text = block.text.ifBlank { "Item" }
                    val layout = StaticLayout.Builder
                        .obtain(text, 0, text.length, bodyPaint, textWidth)
                        .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                        .setLineSpacing(0f, lineSpacingMult)
                        .build()
                    items += block to layout
                    yCursor += maxOf(layout.height, boxSize) + 10f
                }
            }
        }

        val totalHeight = (yCursor + outerPad).roundToInt().coerceIn(80, 6000)
        val bmp = Bitmap.createBitmap(paperWidthPx, totalHeight, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.drawColor(Color.WHITE)

        drawBorder(canvas, paperWidthPx, totalHeight, borderStyle)

        val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            strokeWidth = 2.5f
            style = Paint.Style.STROKE
        }
        val dashedPaint = Paint(linePaint).apply {
            pathEffect = DashPathEffect(floatArrayOf(10f, 8f), 0f)
        }

        var drawY = outerPad.toFloat()
        for ((block, layout) in items) {
            when (block.kind) {
                BlockKind.DIVIDER -> {
                    val midY = drawY + 11f
                    canvas.drawLine(
                        outerPad.toFloat(),
                        midY,
                        (paperWidthPx - outerPad).toFloat(),
                        midY,
                        dashedPaint
                    )
                    drawY += 22f
                }
                BlockKind.HEADING -> {
                    canvas.save()
                    canvas.translate(outerPad.toFloat(), drawY)
                    layout?.draw(canvas)
                    canvas.restore()
                    drawY += (layout?.height ?: 0) + 10f
                }
                BlockKind.BODY -> {
                    canvas.save()
                    canvas.translate(outerPad.toFloat(), drawY)
                    layout?.draw(canvas)
                    canvas.restore()
                    drawY += (layout?.height ?: 0) + 8f
                }
                BlockKind.CHECKBOX -> {
                    val boxSize = (baseFontPx * 0.9f)
                    val boxLeft = outerPad.toFloat()
                    val boxTop = drawY + 4f
                    canvas.drawRect(boxLeft, boxTop, boxLeft + boxSize, boxTop + boxSize, linePaint)
                    if (block.checked) {
                        canvas.drawLine(
                            boxLeft + 4f,
                            boxTop + boxSize * 0.5f,
                            boxLeft + boxSize * 0.42f,
                            boxTop + boxSize - 4f,
                            linePaint
                        )
                        canvas.drawLine(
                            boxLeft + boxSize * 0.42f,
                            boxTop + boxSize - 4f,
                            boxLeft + boxSize - 3f,
                            boxTop + 4f,
                            linePaint
                        )
                    }
                    canvas.save()
                    canvas.translate(boxLeft + boxSize + 14f, drawY)
                    layout?.draw(canvas)
                    canvas.restore()
                    drawY += maxOf(layout?.height ?: 0, boxSize.roundToInt()) + 10f
                }
            }
        }
        return bmp
    }

    private fun drawBorder(canvas: Canvas, w: Int, h: Int, style: NoteBorderStyle) {
        if (style == NoteBorderStyle.NONE) return
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            this.style = Paint.Style.STROKE
            strokeWidth = 3f
        }
        when (style) {
            NoteBorderStyle.NONE -> Unit
            NoteBorderStyle.SIMPLE -> {
                canvas.drawRect(8f, 8f, w - 8f, h - 8f, paint)
            }
            NoteBorderStyle.DOUBLE -> {
                canvas.drawRect(6f, 6f, w - 6f, h - 6f, paint)
                paint.strokeWidth = 1.5f
                canvas.drawRect(13f, 13f, w - 13f, h - 13f, paint)
            }
            NoteBorderStyle.TICKET -> {
                val rect = RectF(8f, 8f, w - 8f, h - 8f)
                canvas.drawRoundRect(rect, 22f, 22f, paint)
                // Corner punch marks
                val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.BLACK
                    this.style = Paint.Style.FILL
                }
                canvas.drawCircle(22f, 22f, 4f, fill)
                canvas.drawCircle(w - 22f, 22f, 4f, fill)
                canvas.drawCircle(22f, h - 22f, 4f, fill)
                canvas.drawCircle(w - 22f, h - 22f, 4f, fill)
            }
        }
    }
}

object BarcodeRenderer {

    fun render(
        content: String,
        kind: BarcodeKind,
        paperWidthPx: Int,
        title: String,
        subtitle: String,
        codeScalePercent: Int,
        showBorder: Boolean
    ): Result<Bitmap> {
        val trimmed = content.trim()
        if (trimmed.isEmpty()) {
            return Result.failure(IllegalArgumentException("Enter text or numbers to encode."))
        }

        return runCatching {
            val scale = codeScalePercent.coerceIn(45, 100) / 100f
            val maxCodeWidth = ((paperWidthPx - 36) * scale).roundToInt().coerceAtLeast(120)
            val codeHeight = if (kind.isSquare) maxCodeWidth else (maxCodeWidth * 0.45f).roundToInt().coerceAtLeast(90)

            val hints = mapOf(
                EncodeHintType.MARGIN to 1
            )
            val matrix = MultiFormatWriter().encode(
                trimmed,
                kind.zxingFormat,
                maxCodeWidth,
                codeHeight,
                hints
            )

            val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.BLACK
                textSize = 26f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
            val subPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.BLACK
                textSize = 21f
                typeface = Typeface.MONOSPACE
            }

            val contentW = paperWidthPx - 32
            val titleLayout = if (title.isNotBlank()) {
                StaticLayout.Builder.obtain(title, 0, title.length, titlePaint, contentW)
                    .setAlignment(Layout.Alignment.ALIGN_CENTER)
                    .build()
            } else null

            val effectiveSub = subtitle.ifBlank { if (!kind.isSquare) trimmed else "" }
            val subLayout = if (effectiveSub.isNotBlank()) {
                StaticLayout.Builder.obtain(effectiveSub, 0, effectiveSub.length, subPaint, contentW)
                    .setAlignment(Layout.Alignment.ALIGN_CENTER)
                    .build()
            } else null

            val pad = 18
            val totalHeight = pad +
                (titleLayout?.height?.plus(12) ?: 0) +
                matrix.height +
                (subLayout?.height?.plus(12) ?: 0) +
                pad

            val out = Bitmap.createBitmap(paperWidthPx, totalHeight, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(out)
            canvas.drawColor(Color.WHITE)

            if (showBorder) {
                val border = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.BLACK
                    style = Paint.Style.STROKE
                    strokeWidth = 2.5f
                }
                canvas.drawRoundRect(RectF(6f, 6f, paperWidthPx - 6f, totalHeight - 6f), 14f, 14f, border)
            }

            var y = pad.toFloat()
            if (titleLayout != null) {
                canvas.save()
                canvas.translate(16f, y)
                titleLayout.draw(canvas)
                canvas.restore()
                y += titleLayout.height + 12f
            }

            val codeBmp = Bitmap.createBitmap(matrix.width, matrix.height, Bitmap.Config.ARGB_8888)
            val pixels = IntArray(matrix.width * matrix.height)
            for (my in 0 until matrix.height) {
                val offset = my * matrix.width
                for (mx in 0 until matrix.width) {
                    pixels[offset + mx] = if (matrix[mx, my]) Color.BLACK else Color.WHITE
                }
            }
            codeBmp.setPixels(pixels, 0, matrix.width, 0, 0, matrix.width, matrix.height)

            val codeLeft = ((paperWidthPx - matrix.width) / 2f)
            canvas.drawBitmap(codeBmp, codeLeft, y, null)
            codeBmp.recycle()
            y += matrix.height + 12f

            if (subLayout != null) {
                canvas.save()
                canvas.translate(16f, y)
                subLayout.draw(canvas)
                canvas.restore()
            }
            out
        }
    }
}

object BannerRenderer {

    /**
     * Renders text horizontally at a giant scale, then rotates 90° clockwise so the banner
     * fills the roll height vertically and runs as long as needed along the paper tape.
     */
    fun render(
        text: String,
        paperWidthPx: Int,
        fontFamily: NoteFontFamily,
        fontSizePx: Float,
        addBorder: Boolean
    ): Bitmap {
        val clean = text.ifBlank { "THERMAL BANNER" }
        val typeface = when (fontFamily) {
            NoteFontFamily.SANS -> Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            NoteFontFamily.SERIF -> Typeface.create(Typeface.SERIF, Typeface.BOLD)
            NoteFontFamily.MONO -> Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = fontSizePx.coerceIn(48f, (paperWidthPx * 0.72f))
            this.typeface = typeface
        }

        val textWidth = paint.measureText(clean).roundToInt().coerceIn(120, 5000)
        val padX = 36
        val horizWidth = textWidth + padX * 2
        val horizHeight = paperWidthPx

        val horiz = Bitmap.createBitmap(horizWidth, horizHeight, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(horiz)
        canvas.drawColor(Color.WHITE)

        if (addBorder) {
            val border = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.BLACK
                style = Paint.Style.STROKE
                strokeWidth = 5f
            }
            canvas.drawRect(8f, 8f, horizWidth - 8f, horizHeight - 8f, border)
        }

        val fm = paint.fontMetrics
        val baseline = (horizHeight - (fm.ascent + fm.descent)) / 2f
        canvas.drawText(clean, padX.toFloat(), baseline, paint)

        val matrix = Matrix().apply { postRotate(90f) }
        val rotated = Bitmap.createBitmap(horiz, 0, 0, horiz.width, horiz.height, matrix, true)
        horiz.recycle()
        return rotated
    }
}

object PdfRendererHelper {

    fun getPageCount(context: Context, uri: Uri): Int {
        return context.contentResolver.openFileDescriptor(uri, "r")?.use { pfd ->
            PdfRenderer(pfd).use { it.pageCount }
        } ?: 0
    }

    fun renderPageRange(
        context: Context,
        uri: Uri,
        paperWidthPx: Int,
        startPageOneBased: Int,
        endPageOneBased: Int,
        sharpnessScale: Float = 2.0f
    ): Result<Bitmap> {
        return runCatching {
            val pfd = context.contentResolver.openFileDescriptor(uri, "r")
                ?: error("Unable to open PDF file")

            pfd.use { descriptor ->
                PdfRenderer(descriptor).use { renderer ->
                    val total = renderer.pageCount
                    if (total <= 0) error("PDF has no pages")
                    val startIdx = (startPageOneBased - 1).coerceIn(0, total - 1)
                    val endIdx = (endPageOneBased - 1).coerceIn(startIdx, total - 1)

                    val renderedPages = mutableListOf<Bitmap>()
                    val renderW = (paperWidthPx * sharpnessScale.coerceIn(1f, 3f)).roundToInt()

                    for (idx in startIdx..endIdx) {
                        renderer.openPage(idx).use { page ->
                            val aspect = page.height.toFloat() / page.width.toFloat().coerceAtLeast(1f)
                            val renderH = (renderW * aspect).roundToInt().coerceAtLeast(40)
                            val pageBmp = Bitmap.createBitmap(renderW, renderH, Bitmap.Config.ARGB_8888)
                            val c = Canvas(pageBmp)
                            c.drawColor(Color.WHITE)
                            page.render(pageBmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_PRINT)
                            renderedPages += pageBmp
                        }
                    }

                    val gap = 24
                    val scaledHeights = renderedPages.map {
                        ((it.height.toFloat() / it.width.toFloat()) * paperWidthPx).roundToInt()
                    }
                    val combinedH = (scaledHeights.sum() + gap * (renderedPages.size - 1))
                        .coerceAtMost(9000)

                    val combined = Bitmap.createBitmap(paperWidthPx, combinedH, Bitmap.Config.ARGB_8888)
                    val outCanvas = Canvas(combined)
                    outCanvas.drawColor(Color.WHITE)

                    val drawPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
                    val dividerPaint = Paint().apply {
                        color = Color.BLACK
                        strokeWidth = 2f
                        pathEffect = DashPathEffect(floatArrayOf(8f, 8f), 0f)
                    }

                    var y = 0
                    renderedPages.forEachIndexed { index, pageBmp ->
                        val h = scaledHeights[index]
                        if (y + h <= combinedH) {
                            outCanvas.drawBitmap(
                                pageBmp,
                                null,
                                RectF(0f, y.toFloat(), paperWidthPx.toFloat(), (y + h).toFloat()),
                                drawPaint
                            )
                        }
                        pageBmp.recycle()
                        y += h
                        if (index < renderedPages.lastIndex && y + gap < combinedH) {
                            val midY = y + gap / 2f
                            outCanvas.drawLine(16f, midY, paperWidthPx - 16f, midY, dividerPaint)
                            y += gap
                        }
                    }
                    combined
                }
            }
        }
    }
}

object TestPatternRenderer {

    fun render(paperWidthPx: Int, protocolLabel: String, darknessPercent: Int): Bitmap {
        val height = 270
        val bmp = Bitmap.createBitmap(paperWidthPx, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.drawColor(Color.WHITE)

        val border = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            style = Paint.Style.STROKE
            strokeWidth = 3f
        }
        canvas.drawRect(4f, 4f, paperWidthPx - 4f, height - 4f, border)

        val title = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 26f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        val info = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 18f
            typeface = Typeface.MONOSPACE
        }

        canvas.drawText("THERMAL STUDIO TEST", 18f, 38f, title)
        canvas.drawText("Width: ${paperWidthPx}px | Heat: $darknessPercent%", 18f, 66f, info)
        canvas.drawText("Proto: $protocolLabel", 18f, 92f, info)

        // Checkerboard & gradient bar for dither calibration
        val fill = Paint().apply { style = Paint.Style.FILL }
        val barTop = 114f
        val barBottom = 174f
        val steps = 16
        val stepW = (paperWidthPx - 36f) / steps
        for (i in 0 until steps) {
            val shade = ((i * 255) / (steps - 1)).coerceIn(0, 255)
            fill.color = Color.rgb(shade, shade, shade)
            val left = 18f + i * stepW
            canvas.drawRect(left, barTop, left + stepW, barBottom, fill)
        }

        // Fine vertical line density check
        fill.color = Color.BLACK
        var x = 18
        var toggle = 0
        while (x < paperWidthPx - 18) {
            val step = if (toggle % 2 == 0) 4 else 8
            canvas.drawRect(x.toFloat(), 190f, (x + 2).toFloat(), 246f, fill)
            x += step
            toggle++
        }
        return bmp
    }
}
