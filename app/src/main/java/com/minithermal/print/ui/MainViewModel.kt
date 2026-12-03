package com.minithermal.print.ui

import android.app.Application
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.minithermal.print.imaging.BannerRenderer
import com.minithermal.print.imaging.BarcodeRenderer
import com.minithermal.print.imaging.NoteRenderer
import com.minithermal.print.imaging.PdfRendererHelper
import com.minithermal.print.imaging.TestPatternRenderer
import com.minithermal.print.imaging.ThermalImageProcessor
import com.minithermal.print.model.BarcodeKind
import com.minithermal.print.model.BlockKind
import com.minithermal.print.model.DitherMode
import com.minithermal.print.model.NoteAlign
import com.minithermal.print.model.NoteBlock
import com.minithermal.print.model.NoteBorderStyle
import com.minithermal.print.model.NoteFontFamily
import com.minithermal.print.model.PrintOptions
import com.minithermal.print.model.ProcessedThermalResult
import com.minithermal.print.model.StudioTab
import com.minithermal.print.printer.BlePrinterManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainViewModel(application: Application) : AndroidViewModel(application) {

    val printerManager = BlePrinterManager(application.applicationContext)

    private val _activeTab = MutableStateFlow(StudioTab.NOTES)
    val activeTab: StateFlow<StudioTab> = _activeTab.asStateFlow()

    private val _printOptions = MutableStateFlow(PrintOptions())
    val printOptions: StateFlow<PrintOptions> = _printOptions.asStateFlow()

    private val _previewResult = MutableStateFlow<ProcessedThermalResult?>(null)
    val previewResult: StateFlow<ProcessedThermalResult?> = _previewResult.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    // Photo studio state
    private var photoSourceBitmap: Bitmap? = null
    private val _photoInfo = MutableStateFlow("No image selected yet")
    val photoInfo: StateFlow<String> = _photoInfo.asStateFlow()

    // Notes & Templates studio state
    private val _noteBlocks = MutableStateFlow(
        listOf(
            NoteBlock(kind = BlockKind.HEADING, text = "TODAY'S CHECKLIST"),
            NoteBlock(kind = BlockKind.DIVIDER),
            NoteBlock(kind = BlockKind.CHECKBOX, text = "Test mini thermal printer"),
            NoteBlock(kind = BlockKind.CHECKBOX, text = "Try Atkinson dithering mode"),
            NoteBlock(kind = BlockKind.CHECKBOX, text = "Print a QR label or PDF"),
            NoteBlock(kind = BlockKind.DIVIDER),
            NoteBlock(kind = BlockKind.BODY, text = "Powered by Thermal Studio")
        )
    )
    val noteBlocks: StateFlow<List<NoteBlock>> = _noteBlocks.asStateFlow()

    private val _noteFont = MutableStateFlow(NoteFontFamily.SANS)
    val noteFont: StateFlow<NoteFontFamily> = _noteFont.asStateFlow()

    private val _noteFontSize = MutableStateFlow(26f)
    val noteFontSize: StateFlow<Float> = _noteFontSize.asStateFlow()

    private val _noteAlign = MutableStateFlow(NoteAlign.LEFT)
    val noteAlign: StateFlow<NoteAlign> = _noteAlign.asStateFlow()

    private val _noteBorder = MutableStateFlow(NoteBorderStyle.TICKET)
    val noteBorder: StateFlow<NoteBorderStyle> = _noteBorder.asStateFlow()

    private val _noteSpacing = MutableStateFlow(1.2f)
    val noteSpacing: StateFlow<Float> = _noteSpacing.asStateFlow()

    // PDF studio state
    private var pdfUri: Uri? = null
    private var pdfRenderedBitmap: Bitmap? = null
    private val _pdfPageCount = MutableStateFlow(0)
    val pdfPageCount: StateFlow<Int> = _pdfPageCount.asStateFlow()
    private val _pdfStartPage = MutableStateFlow(1)
    val pdfStartPage: StateFlow<Int> = _pdfStartPage.asStateFlow()
    private val _pdfEndPage = MutableStateFlow(1)
    val pdfEndPage: StateFlow<Int> = _pdfEndPage.asStateFlow()
    private val _pdfSharpness = MutableStateFlow(2.0f)
    val pdfSharpness: StateFlow<Float> = _pdfSharpness.asStateFlow()
    private val _pdfInfo = MutableStateFlow("Pick a PDF document to print")
    val pdfInfo: StateFlow<String> = _pdfInfo.asStateFlow()

    // QR & Barcode studio state
    private val _barcodeKind = MutableStateFlow(BarcodeKind.QR_CODE)
    val barcodeKind: StateFlow<BarcodeKind> = _barcodeKind.asStateFlow()
    private val _barcodeContent = MutableStateFlow("https://github.com")
    val barcodeContent: StateFlow<String> = _barcodeContent.asStateFlow()
    private val _barcodeTitle = MutableStateFlow("SCAN ME")
    val barcodeTitle: StateFlow<String> = _barcodeTitle.asStateFlow()
    private val _barcodeSubtitle = MutableStateFlow("")
    val barcodeSubtitle: StateFlow<String> = _barcodeSubtitle.asStateFlow()
    private val _barcodeScale = MutableStateFlow(80)
    val barcodeScale: StateFlow<Int> = _barcodeScale.asStateFlow()
    private val _barcodeBorder = MutableStateFlow(true)
    val barcodeBorder: StateFlow<Boolean> = _barcodeBorder.asStateFlow()
    private val _barcodeBatchSerial = MutableStateFlow(false)
    val barcodeBatchSerial: StateFlow<Boolean> = _barcodeBatchSerial.asStateFlow()

    // Banner studio state
    private val _bannerText = MutableStateFlow("FRAGILE • HANDLE WITH CARE")
    val bannerText: StateFlow<String> = _bannerText.asStateFlow()
    private val _bannerFont = MutableStateFlow(NoteFontFamily.SANS)
    val bannerFont: StateFlow<NoteFontFamily> = _bannerFont.asStateFlow()
    private val _bannerSize = MutableStateFlow(150f)
    val bannerSize: StateFlow<Float> = _bannerSize.asStateFlow()
    private val _bannerBorder = MutableStateFlow(true)
    val bannerBorder: StateFlow<Boolean> = _bannerBorder.asStateFlow()

    private var previewJob: Job? = null

    init {
        refreshPreview(immediate = true)
    }

    fun selectTab(tab: StudioTab) {
        _activeTab.value = tab
        // Pick an ideal default dither mode when switching if user hasn't customized heavily
        when (tab) {
            StudioTab.PHOTO -> updateOptions(_printOptions.value.copy(ditherMode = DitherMode.ATKINSON))
            StudioTab.NOTES, StudioTab.CODES, StudioTab.BANNER ->
                updateOptions(_printOptions.value.copy(ditherMode = DitherMode.THRESHOLD))
            StudioTab.PDF -> updateOptions(_printOptions.value.copy(ditherMode = DitherMode.FLOYD_STEINBERG))
        }
    }

    fun updateOptions(newOptions: PrintOptions) {
        _printOptions.value = newOptions
        refreshPreview(immediate = false)
    }

    fun loadImageUri(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val ctx = getApplication<Application>()
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                ctx.contentResolver.openInputStream(uri)?.use {
                    BitmapFactory.decodeStream(it, null, bounds)
                }
                // Downsample huge camera photos safely before processing
                var sample = 1
                while (bounds.outWidth / sample > 1600 || bounds.outHeight / sample > 3200) {
                    sample *= 2
                }
                val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sample }
                val bmp = ctx.contentResolver.openInputStream(uri)?.use {
                    BitmapFactory.decodeStream(it, null, decodeOpts)
                }
                if (bmp != null) {
                    photoSourceBitmap = bmp
                    _photoInfo.value = "Loaded ${bmp.width} × ${bmp.height} px"
                    _activeTab.value = StudioTab.PHOTO
                    _statusBanner.value = null
                    refreshPreview(immediate = true)
                } else {
                    _statusBanner.value = "Could not decode selected image."
                }
            } catch (e: Exception) {
                _statusBanner.value = "Image load failed: ${e.message}"
            }
        }
    }

    fun loadPdfUri(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val count = PdfRendererHelper.getPageCount(getApplication(), uri)
                if (count <= 0) {
                    _statusBanner.value = "PDF has no readable pages."
                    return@launch
                }
                pdfUri = uri
                _pdfPageCount.value = count
                _pdfStartPage.value = 1
                _pdfEndPage.value = minOf(count, 3)
                _pdfInfo.value = "$count page(s) • Rendering pages 1–${_pdfEndPage.value}"
                _activeTab.value = StudioTab.PDF
                renderSelectedPdfPages()
            } catch (e: Exception) {
                _statusBanner.value = "PDF error: ${e.message}"
            }
        }
    }

    fun setPdfRange(start: Int, end: Int) {
        val max = _pdfPageCount.value.coerceAtLeast(1)
        val s = start.coerceIn(1, max)
        val e = end.coerceIn(s, max)
        _pdfStartPage.value = s
        _pdfEndPage.value = e
    }

    fun setPdfSharpness(value: Float) {
        _pdfSharpness.value = value
    }

    fun renderSelectedPdfPages() {
        val uri = pdfUri ?: return
        viewModelScope.launch(Dispatchers.IO) {
            _pdfInfo.value = "Rendering pages ${_pdfStartPage.value}–${_pdfEndPage.value}..."
            val res = PdfRendererHelper.renderPageRange(
                context = getApplication(),
                uri = uri,
                paperWidthPx = _printOptions.value.paperWidth.widthPx,
                startPageOneBased = _pdfStartPage.value,
                endPageOneBased = _pdfEndPage.value,
                sharpnessScale = _pdfSharpness.value
            )
            res.onSuccess { bmp ->
                pdfRenderedBitmap = bmp
                _pdfInfo.value = "${_pdfPageCount.value} page(s) • Showing ${_pdfStartPage.value}–${_pdfEndPage.value}"
                _statusBanner.value = null
                refreshPreview(immediate = true)
            }.onFailure { err ->
                _statusBanner.value = "PDF render error: ${err.message}"
            }
        }
    }

    // Note block mutations
    fun addNoteBlock(kind: BlockKind) {
        val defaultText = when (kind) {
            BlockKind.HEADING -> "Section Title"
            BlockKind.BODY -> "New line of text"
            BlockKind.CHECKBOX -> "Task item"
            BlockKind.DIVIDER -> ""
        }
        _noteBlocks.value = _noteBlocks.value + NoteBlock(kind = kind, text = defaultText)
        refreshPreview(immediate = false)
    }

    fun updateNoteBlock(id: String, text: String? = null, checked: Boolean? = null) {
        _noteBlocks.value = _noteBlocks.value.map { block ->
            if (block.id == id) {
                block.copy(
                    text = text ?: block.text,
                    checked = checked ?: block.checked
                )
            } else {
                block
            }
        }
        refreshPreview(immediate = false)
    }

    fun deleteNoteBlock(id: String) {
        val list = _noteBlocks.value.filterNot { it.id == id }
        _noteBlocks.value = if (list.isEmpty()) listOf(NoteBlock(kind = BlockKind.BODY, text = "")) else list
        refreshPreview(immediate = false)
    }

    fun applyNoteTemplate(templateName: String) {
        val blocks = when (templateName) {
            "Todo" -> listOf(
                NoteBlock(kind = BlockKind.HEADING, text = "TO-DO LIST"),
                NoteBlock(kind = BlockKind.DIVIDER),
                NoteBlock(kind = BlockKind.CHECKBOX, text = "Morning focus session"),
                NoteBlock(kind = BlockKind.CHECKBOX, text = "Reply to messages"),
                NoteBlock(kind = BlockKind.CHECKBOX, text = "Pack & ship orders"),
                NoteBlock(kind = BlockKind.CHECKBOX, text = "Evening workout")
            )
            "Shipping" -> listOf(
                NoteBlock(kind = BlockKind.HEADING, text = "SHIP TO:"),
                NoteBlock(kind = BlockKind.BODY, text = "Recipient Name\n123 Market Street, Apt 4B\nCity, State 10001"),
                NoteBlock(kind = BlockKind.DIVIDER),
                NoteBlock(kind = BlockKind.BODY, text = "ORDER #1048 • FRAGILE")
            )
            "Grocery" -> listOf(
                NoteBlock(kind = BlockKind.HEADING, text = "GROCERY RUN"),
                NoteBlock(kind = BlockKind.DIVIDER),
                NoteBlock(kind = BlockKind.CHECKBOX, text = "Milk & Eggs"),
                NoteBlock(kind = BlockKind.CHECKBOX, text = "Fresh Bread"),
                NoteBlock(kind = BlockKind.CHECKBOX, text = "Coffee Beans"),
                NoteBlock(kind = BlockKind.CHECKBOX, text = "Fruits & Greens")
            )
            "Flashcard" -> listOf(
                NoteBlock(kind = BlockKind.HEADING, text = "STUDY CARD"),
                NoteBlock(kind = BlockKind.DIVIDER),
                NoteBlock(kind = BlockKind.BODY, text = "Q: What is Floyd-Steinberg dithering?"),
                NoteBlock(kind = BlockKind.DIVIDER),
                NoteBlock(kind = BlockKind.BODY, text = "A: Error-diffusion algorithm that distributes quantization errors to neighboring pixels.")
            )
            else -> _noteBlocks.value
        }
        _noteBlocks.value = blocks
        refreshPreview(immediate = true)
    }

    fun setNoteStyle(
        font: NoteFontFamily = _noteFont.value,
        size: Float = _noteFontSize.value,
        align: NoteAlign = _noteAlign.value,
        border: NoteBorderStyle = _noteBorder.value,
        spacing: Float = _noteSpacing.value
    ) {
        _noteFont.value = font
        _noteFontSize.value = size
        _noteAlign.value = align
        _noteBorder.value = border
        _noteSpacing.value = spacing
        refreshPreview(immediate = false)
    }

    fun updateBarcode(
        kind: BarcodeKind = _barcodeKind.value,
        content: String = _barcodeContent.value,
        title: String = _barcodeTitle.value,
        subtitle: String = _barcodeSubtitle.value,
        scale: Int = _barcodeScale.value,
        border: Boolean = _barcodeBorder.value,
        batchSerial: Boolean = _barcodeBatchSerial.value
    ) {
        _barcodeKind.value = kind
        _barcodeContent.value = content
        _barcodeTitle.value = title
        _barcodeSubtitle.value = subtitle
        _barcodeScale.value = scale
        _barcodeBorder.value = border
        _barcodeBatchSerial.value = batchSerial
        refreshPreview(immediate = false)
    }

    fun updateBanner(
        text: String = _bannerText.value,
        font: NoteFontFamily = _bannerFont.value,
        size: Float = _bannerSize.value,
        border: Boolean = _bannerBorder.value
    ) {
        _bannerText.value = text
        _bannerFont.value = font
        _bannerSize.value = size
        _bannerBorder.value = border
        refreshPreview(immediate = false)
    }

    fun printCurrentPreview() {
        val opts = _printOptions.value
        // Support serial-numbered batch labels in QR/Barcode mode
        if (_activeTab.value == StudioTab.CODES && _barcodeBatchSerial.value && opts.copies > 1) {
            printBatchSerialCodes(opts)
            return
        }
        val preview = _previewResult.value
        if (preview == null) {
            _statusBanner.value = "Nothing ready to print yet."
            return
        }
        printerManager.printBitmap(preview, opts)
    }

    private fun printBatchSerialCodes(opts: PrintOptions) {
        viewModelScope.launch(Dispatchers.Default) {
            val baseContent = _barcodeContent.value
            val total = opts.copies.coerceIn(2, 10)
            val bitmaps = (1..total).mapNotNull { idx ->
                val serial = "#${idx.toString().padStart(3, '0')}"
                val sub = if (_barcodeSubtitle.value.isBlank()) serial else "${_barcodeSubtitle.value} $serial"
                val content = if (baseContent.contains("{n}")) baseContent.replace("{n}", idx.toString()) else baseContent
                BarcodeRenderer.render(
                    content = content,
                    kind = _barcodeKind.value,
                    paperWidthPx = opts.paperWidth.widthPx,
                    title = _barcodeTitle.value,
                    subtitle = sub,
                    codeScalePercent = _barcodeScale.value,
                    showBorder = _barcodeBorder.value
                ).getOrNull()
            }
            if (bitmaps.isEmpty()) {
                _statusBanner.value = "Could not encode batch barcodes."
                return@launch
            }
            // Stack batch labels vertically with cut marks into one clean print job
            val gap = 34
            val width = opts.paperWidth.widthPx
            val totalH = bitmaps.sumOf { it.height } + gap * (bitmaps.size - 1)
            val combined = Bitmap.createBitmap(width, totalH.coerceAtMost(9500), Bitmap.Config.ARGB_8888)
            val canvas = android.graphics.Canvas(combined)
            canvas.drawColor(android.graphics.Color.WHITE)
            val cutPaint = android.graphics.Paint().apply {
                color = android.graphics.Color.BLACK
                strokeWidth = 2f
                pathEffect = android.graphics.DashPathEffect(floatArrayOf(12f, 10f), 0f)
            }
            var y = 0
            bitmaps.forEachIndexed { index, b ->
                if (y + b.height <= combined.height) {
                    canvas.drawBitmap(b, 0f, y.toFloat(), null)
                }
                b.recycle()
                y += b.height
                if (index < bitmaps.lastIndex && y + gap < combined.height) {
                    val mid = y + gap / 2f
                    canvas.drawLine(16f, mid, (width - 16).toFloat(), mid, cutPaint)
                    y += gap
                }
            }
            val processed = ThermalImageProcessor.process(combined, opts.copy(copies = 1))
            combined.recycle()
            printerManager.printBitmap(processed, opts.copy(copies = 1))
        }
    }

    fun printTestPattern() {
        viewModelScope.launch(Dispatchers.Default) {
            val opts = _printOptions.value
            val proto = printerManager.effectiveProtocol(opts).label
            val raw = TestPatternRenderer.render(opts.paperWidth.widthPx, proto, opts.darknessPercent)
            val processed = ThermalImageProcessor.process(
                raw,
                opts.copy(ditherMode = DitherMode.FLOYD_STEINBERG, marginPx = 0, copies = 1)
            )
            raw.recycle()
            printerManager.printBitmap(processed, opts.copy(copies = 1))
        }
    }

    fun dismissBanner() {
        _statusBanner.value = null
    }

    private fun refreshPreview(immediate: Boolean) {
        previewJob?.cancel()
        previewJob = viewModelScope.launch {
            if (!immediate) delay(120L)
            val opts = _printOptions.value
            val tab = _activeTab.value

            val result = withContext(Dispatchers.Default) {
                val rawBmp: Bitmap? = when (tab) {
                    StudioTab.PHOTO -> photoSourceBitmap
                    StudioTab.NOTES -> NoteRenderer.render(
                        blocks = _noteBlocks.value,
                        paperWidthPx = opts.paperWidth.widthPx,
                        fontFamily = _noteFont.value,
                        baseFontPx = _noteFontSize.value,
                        align = _noteAlign.value,
                        borderStyle = _noteBorder.value,
                        lineSpacingMult = _noteSpacing.value
                    )
                    StudioTab.PDF -> pdfRenderedBitmap
                    StudioTab.CODES -> {
                        val res = BarcodeRenderer.render(
                            content = _barcodeContent.value,
                            kind = _barcodeKind.value,
                            paperWidthPx = opts.paperWidth.widthPx,
                            title = _barcodeTitle.value,
                            subtitle = _barcodeSubtitle.value,
                            codeScalePercent = _barcodeScale.value,
                            showBorder = _barcodeBorder.value
                        )
                        res.onFailure { _statusBanner.value = it.message }
                        res.getOrNull()
                    }
                    StudioTab.BANNER -> BannerRenderer.render(
                        text = _bannerText.value,
                        paperWidthPx = opts.paperWidth.widthPx,
                        fontFamily = _bannerFont.value,
                        fontSizePx = _bannerSize.value,
                        addBorder = _bannerBorder.value
                    )
                }

                if (rawBmp == null) {
                    null
                } else {
                    if (tab == StudioTab.CODES) _statusBanner.value = null
                    val processed = ThermalImageProcessor.process(rawBmp, opts)
                    if (tab != StudioTab.PHOTO && tab != StudioTab.PDF) {
                        rawBmp.recycle()
                    }
                    processed
                }
            }
            _previewResult.value = result
        }
    }
}
