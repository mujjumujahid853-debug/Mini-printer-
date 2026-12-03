package com.minithermal.print.printer

import com.minithermal.print.model.PrintOptions
import com.minithermal.print.model.ProcessedThermalResult

/**
 * Standard ESC/POS raster bitmap encoder (GS v 0) for generic 58mm/80mm BLE UART thermal printers.
 */
object EscPosProtocol {

    fun feedPaperPacket(lines: Int): ByteArray {
        val count = ((lines / 24).coerceIn(1, 15))
        return byteArrayOf(0x1B, 0x64, count.toByte()) // ESC d n
    }

    fun buildPrintPackets(
        image: ProcessedThermalResult,
        options: PrintOptions
    ): List<ByteArray> {
        val packets = ArrayList<ByteArray>()
        // ESC @ initialize printer
        packets += byteArrayOf(0x1B, 0x40)

        val width = image.widthPx
        val height = image.heightPx
        val bytesPerRow = (width + 7) / 8
        val bandHeight = 64 // Slice tall bitmaps into 64-row bands to avoid MCU buffer overflow

        var startY = 0
        while (startY < height) {
            val rowsInBand = minOf(bandHeight, height - startY)
            val header = byteArrayOf(
                0x1D, 0x76, 0x30, 0x00, // GS v 0 m=0 (normal)
                (bytesPerRow and 0xFF).toByte(),
                ((bytesPerRow shr 8) and 0xFF).toByte(),
                (rowsInBand and 0xFF).toByte(),
                ((rowsInBand shr 8) and 0xFF).toByte()
            )
            val bandData = ByteArray(header.size + rowsInBand * bytesPerRow)
            System.arraycopy(header, 0, bandData, 0, header.size)

            var outPos = header.size
            for (localY in 0 until rowsInBand) {
                val y = if (options.flipOutput180) {
                    height - 1 - (startY + localY)
                } else {
                    startY + localY
                }
                val rowOffset = y * width
                for (byteIdx in 0 until bytesPerRow) {
                    var b = 0
                    for (bit in 0 until 8) {
                        val x = byteIdx * 8 + bit
                        if (x < width) {
                            val srcX = if (options.flipOutput180) (width - 1 - x) else x
                            if (image.monoPixels[rowOffset + srcX].toInt() != 0) {
                                // MSB-first bit order for ESC/POS GS v 0
                                b = b or (0x80 ushr bit)
                            }
                        }
                    }
                    bandData[outPos++] = b.toByte()
                }
            }
            packets += bandData
            startY += rowsInBand
        }

        if (options.feedAfterLines > 0) {
            packets += feedPaperPacket(options.feedAfterLines)
        }
        return packets
    }
}
