package com.minithermal.print.printer

import com.minithermal.print.model.PrintOptions
import com.minithermal.print.model.ProcessedThermalResult
import java.io.ByteArrayOutputStream

/**
 * Encoder for the open-source 0x51 0x78 BLE thermal printer protocol
 * used by GB01/GB02/GB03/GT01/MX05/MX06/MX10/PD01 and compatible iPrint-style pocket printers.
 */
object CatPrinterProtocol {

    private const val CMD_RETRACT_PAPER: Byte = 0xA0.toByte()
    private const val CMD_FEED_PAPER: Byte = 0xA1.toByte()
    private const val CMD_DRAW_BITMAP: Byte = 0xA2.toByte()
    private const val CMD_SET_QUALITY: Byte = 0xA4.toByte()
    private const val CMD_CONTROL_LATTICE: Byte = 0xA6.toByte()
    private const val CMD_SET_ENERGY: Byte = 0xAF.toByte()
    private const val CMD_SET_SPEED: Byte = 0xBD.toByte()
    private const val CMD_SET_DRAWING_MODE: Byte = 0xBE.toByte()
    private const val CMD_DRAW_RLE: Byte = 0xBF.toByte()

    private val LATTICE_START = byteArrayOf(
        0xAA.toByte(), 0x55, 0x17, 0x38, 0x44, 0x5F,
        0x5F, 0x5F, 0x44, 0x38, 0x2C
    )

    private val LATTICE_END = byteArrayOf(
        0xAA.toByte(), 0x55, 0x17, 0x00, 0x00, 0x00,
        0x00, 0x00, 0x00, 0x00, 0x17
    )

    fun buildPacket(cmd: Byte, payload: ByteArray): ByteArray {
        val len = payload.size
        val out = ByteArray(8 + len)
        out[0] = 0x51
        out[1] = 0x78
        out[2] = cmd
        out[3] = 0x00
        out[4] = (len and 0xFF).toByte()
        out[5] = ((len shr 8) and 0xFF).toByte()
        if (len > 0) {
            System.arraycopy(payload, 0, out, 6, len)
        }
        out[6 + len] = Crc8.compute(payload)
        out[7 + len] = 0xFF.toByte()
        return out
    }

    fun feedPaperPacket(steps: Int): ByteArray {
        val clamped = steps.coerceIn(1, 1000)
        return buildPacket(
            CMD_FEED_PAPER,
            byteArrayOf((clamped and 0xFF).toByte(), ((clamped shr 8) and 0xFF).toByte())
        )
    }

    fun retractPaperPacket(steps: Int): ByteArray {
        val clamped = steps.coerceIn(1, 500)
        return buildPacket(
            CMD_RETRACT_PAPER,
            byteArrayOf((clamped and 0xFF).toByte(), ((clamped shr 8) and 0xFF).toByte())
        )
    }

    /**
     * Builds the ordered list of BLE packets for a full print job.
     * Returning packets line-by-line lets the transport pace writes and report live progress.
     */
    fun buildPrintPackets(
        image: ProcessedThermalResult,
        options: PrintOptions
    ): List<ByteArray> {
        val packets = ArrayList<ByteArray>(image.heightPx + 12)

        // Map darkness 10..100% -> 2500..18000 energy units
        val energy = (2500 + ((options.darknessPercent.coerceIn(10, 100) - 10) * 15500) / 90)
            .coerceIn(1000, 0xFFFF)

        packets += buildPacket(CMD_SET_QUALITY, byteArrayOf(0x33))
        packets += buildPacket(
            CMD_SET_ENERGY,
            byteArrayOf((energy and 0xFF).toByte(), ((energy shr 8) and 0xFF).toByte())
        )
        packets += buildPacket(CMD_SET_DRAWING_MODE, byteArrayOf(0x00)) // 0 = image/raster mode
        packets += buildPacket(CMD_SET_SPEED, byteArrayOf(0x19))        // balanced speed
        packets += buildPacket(CMD_CONTROL_LATTICE, LATTICE_START)

        val width = image.widthPx
        val height = image.heightPx
        val bytesPerRow = (width + 7) / 8

        val rowIndices = if (options.flipOutput180) {
            (height - 1 downTo 0)
        } else {
            (0 until height)
        }

        for (y in rowIndices) {
            val rowOffset = y * width
            if (options.useRleCompression) {
                val rle = encodeRowRle(image.monoPixels, rowOffset, width, options.flipOutput180)
                // Fall back to raw if RLE is not smaller
                if (rle.size < bytesPerRow) {
                    packets += buildPacket(CMD_DRAW_RLE, rle)
                    continue
                }
            }
            val rowBytes = ByteArray(bytesPerRow)
            for (x in 0 until width) {
                val srcX = if (options.flipOutput180) (width - 1 - x) else x
                if (image.monoPixels[rowOffset + srcX].toInt() != 0) {
                    // LSB-first bit order per Cat/iPrint protocol
                    rowBytes[x ushr 3] = (rowBytes[x ushr 3].toInt() or (1 shl (x and 7))).toByte()
                }
            }
            packets += buildPacket(CMD_DRAW_BITMAP, rowBytes)
        }

        packets += buildPacket(CMD_CONTROL_LATTICE, LATTICE_END)
        if (options.feedAfterLines > 0) {
            packets += feedPaperPacket(options.feedAfterLines)
        }
        return packets
    }

    private fun encodeRowRle(
        pixels: ByteArray,
        rowOffset: Int,
        width: Int,
        reverseX: Boolean
    ): ByteArray {
        val out = ByteArrayOutputStream()
        var currentColor = -1
        var runLength = 0
        for (x in 0 until width) {
            val srcX = if (reverseX) (width - 1 - x) else x
            val color = if (pixels[rowOffset + srcX].toInt() != 0) 1 else 0
            if (color == currentColor && runLength < 127) {
                runLength++
            } else {
                if (runLength > 0) {
                    out.write(((currentColor shl 7) or runLength))
                }
                currentColor = color
                runLength = 1
            }
        }
        if (runLength > 0) {
            out.write(((currentColor shl 7) or runLength))
        }
        return out.toByteArray()
    }
}
