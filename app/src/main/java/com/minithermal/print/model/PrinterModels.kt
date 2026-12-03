package com.minithermal.print.model

import android.graphics.Bitmap
import com.google.zxing.BarcodeFormat
import java.util.UUID

enum class StudioTab(val label: String) {
    PHOTO("Photo"),
    NOTES("Notes"),
    PDF("PDF"),
    CODES("QR & Bar"),
    BANNER("Banner")
}

enum class DitherMode(val label: String, val description: String) {
    FLOYD_STEINBERG("Floyd-Steinberg", "Smooth photo gradients"),
    ATKINSON("Atkinson", "Crisp high-contrast detail"),
    BAYER_ORDERED("Bayer 4x4", "Retro halftone dot pattern"),
    THRESHOLD("B&W Threshold", "Sharpest for text & line art"),
    SKETCH("Sketch Edge", "Outline boost for drawings")
}

enum class ProtocolType(val label: String) {
    AUTO("Auto-Detect"),
    CAT_PRINTER("Cat / iPrint (0x51 0x78)"),
    ESC_POS_BLE("ESC/POS over BLE (GS v 0)")
}

enum class PaperWidth(val label: String, val widthPx: Int) {
    WIDTH_58MM("58mm (384 px)", 384),
    WIDTH_58MM_NARROW("58mm Compact (360 px)", 360),
    WIDTH_80MM("80mm (576 px)", 576)
}

enum class FitMode(val label: String) {
    FIT_WIDTH("Fit Width"),
    CENTER_ORIGINAL("Original Size"),
    CROP_FILL("Fill & Crop")
}

enum class NoteFontFamily(val label: String) {
    SANS("Sans"),
    SERIF("Serif"),
    MONO("Mono")
}

enum class NoteBorderStyle(val label: String) {
    NONE("None"),
    SIMPLE("Box"),
    DOUBLE("Double"),
    TICKET("Ticket")
}

enum class NoteAlign(val label: String) {
    LEFT("Left"),
    CENTER("Center"),
    RIGHT("Right")
}

enum class BlockKind(val label: String) {
    HEADING("Heading"),
    BODY("Text"),
    CHECKBOX("Todo"),
    DIVIDER("Divider")
}

data class NoteBlock(
    val id: String = UUID.randomUUID().toString(),
    val kind: BlockKind = BlockKind.BODY,
    val text: String = "",
    val checked: Boolean = false
)

enum class BarcodeKind(val label: String, val zxingFormat: BarcodeFormat, val isSquare: Boolean) {
    QR_CODE("QR Code", BarcodeFormat.QR_CODE, true),
    CODE_128("Code 128", BarcodeFormat.CODE_128, false),
    CODE_39("Code 39", BarcodeFormat.CODE_39, false),
    EAN_13("EAN-13 (12-13 digits)", BarcodeFormat.EAN_13, false),
    UPC_A("UPC-A (11-12 digits)", BarcodeFormat.UPC_A, false),
    PDF_417("PDF417", BarcodeFormat.PDF_417, false),
    AZTEC("Aztec", BarcodeFormat.AZTEC, true)
}

data class PrintOptions(
    val ditherMode: DitherMode = DitherMode.ATKINSON,
    val paperWidth: PaperWidth = PaperWidth.WIDTH_58MM,
    val fitMode: FitMode = FitMode.FIT_WIDTH,
    val darknessPercent: Int = 75,
    val brightness: Float = 0f,       // -100f .. +100f
    val contrast: Float = 1.0f,       // 0.5f .. 2.5f
    val thresholdBias: Int = 128,     // 40 .. 220
    val marginPx: Int = 8,            // 0 .. 40
    val rotationDeg: Int = 0,         // 0, 90, 180, 270
    val mirrorHorizontal: Boolean = false,
    val invertColors: Boolean = false,
    val flipOutput180: Boolean = false,
    val autoTrimWhitespace: Boolean = false,
    val feedAfterLines: Int = 48,     // 0 .. 160
    val copies: Int = 1,              // 1 .. 10
    val useRleCompression: Boolean = false,
    val protocolOverride: ProtocolType = ProtocolType.AUTO,
    val packetChunkBytes: Int = 100,  // 20 .. 240
    val lineDelayMs: Int = 12         // 4 .. 60
)

data class DiscoveredPrinter(
    val name: String,
    val address: String,
    val rssi: Int,
    val likelyProtocol: ProtocolType
)

sealed class ConnectionState {
    data object Disconnected : ConnectionState()
    data class Connecting(val deviceName: String) : ConnectionState()
    data class Connected(
        val deviceName: String,
        val address: String,
        val detectedProtocol: ProtocolType,
        val mtu: Int,
        val serviceInfo: String
    ) : ConnectionState()
    data class Error(val message: String) : ConnectionState()
}

data class PrintJobProgress(
    val active: Boolean = false,
    val currentCopy: Int = 1,
    val totalCopies: Int = 1,
    val sentBytes: Int = 0,
    val totalBytes: Int = 0,
    val statusText: String = ""
) {
    val fraction: Float
        get() = if (totalBytes <= 0) 0f else (sentBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
}

data class ProcessedThermalResult(
    val previewBitmap: Bitmap,
    val widthPx: Int,
    val heightPx: Int,
    /** Row-major 1-bit monochrome boolean/byte grid: 1 = burn black dot, 0 = white. */
    val monoPixels: ByteArray
)
