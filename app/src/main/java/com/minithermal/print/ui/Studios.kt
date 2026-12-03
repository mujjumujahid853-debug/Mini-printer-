package com.minithermal.print.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Flip
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.InvertColors
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.RotateRight
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.minithermal.print.model.BarcodeKind
import com.minithermal.print.model.BlockKind
import com.minithermal.print.model.FitMode
import com.minithermal.print.model.NoteAlign
import com.minithermal.print.model.NoteBlock
import com.minithermal.print.model.NoteBorderStyle
import com.minithermal.print.model.NoteFontFamily
import com.minithermal.print.model.PrintOptions
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PhotoStudio(
    photoInfo: String,
    options: PrintOptions,
    onPickImage: () -> Unit,
    onOptionsChange: (PrintOptions) -> Unit
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Photo & Sticker Studio", fontWeight = FontWeight.Bold)
                    Text(photoInfo, style = MaterialTheme.typography.bodySmall)
                }
                Button(onClick = onPickImage) {
                    Icon(Icons.Default.Image, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Pick Photo")
                }
            }

            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = {
                        onOptionsChange(options.copy(rotationDeg = (options.rotationDeg + 90) % 360))
                    }
                ) {
                    Icon(Icons.Default.RotateRight, contentDescription = null)
                    Spacer(Modifier.width(4.dp))
                    Text("Rotate (${options.rotationDeg}°)")
                }
                FilterChip(
                    selected = options.mirrorHorizontal,
                    onClick = { onOptionsChange(options.copy(mirrorHorizontal = !options.mirrorHorizontal)) },
                    leadingIcon = { Icon(Icons.Default.Flip, contentDescription = null) },
                    label = { Text("Mirror") }
                )
                FilterChip(
                    selected = options.invertColors,
                    onClick = { onOptionsChange(options.copy(invertColors = !options.invertColors)) },
                    leadingIcon = { Icon(Icons.Default.InvertColors, contentDescription = null) },
                    label = { Text("Invert") }
                )
            }

            Text("Fit Mode", style = MaterialTheme.typography.labelLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FitMode.entries.forEach { fit ->
                    FilterChip(
                        selected = options.fitMode == fit,
                        onClick = { onOptionsChange(options.copy(fitMode = fit)) },
                        label = { Text(fit.label) }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NotesStudio(
    blocks: List<NoteBlock>,
    font: NoteFontFamily,
    fontSize: Float,
    align: NoteAlign,
    border: NoteBorderStyle,
    onAddBlock: (BlockKind) -> Unit,
    onUpdateBlock: (String, String?, Boolean?) -> Unit,
    onDeleteBlock: (String) -> Unit,
    onApplyTemplate: (String) -> Unit,
    onStyleChange: (NoteFontFamily, Float, NoteAlign, NoteBorderStyle) -> Unit
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("Templates", style = MaterialTheme.typography.labelLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("Todo", "Shipping", "Grocery", "Flashcard").forEach { tpl ->
                    OutlinedButton(onClick = { onApplyTemplate(tpl) }) {
                        Text(tpl)
                    }
                }
            }

            HorizontalDivider()

            Text("Blocks", style = MaterialTheme.typography.labelLarge)
            blocks.forEach { block ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    when (block.kind) {
                        BlockKind.DIVIDER -> {
                            Text(
                                "— Dashed Divider —",
                                modifier = Modifier.weight(1f),
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        BlockKind.CHECKBOX -> {
                            Checkbox(
                                checked = block.checked,
                                onCheckedChange = { onUpdateBlock(block.id, null, it) }
                            )
                            OutlinedTextField(
                                value = block.text,
                                onValueChange = { onUpdateBlock(block.id, it, null) },
                                label = { Text("Todo") },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        BlockKind.HEADING, BlockKind.BODY -> {
                            OutlinedTextField(
                                value = block.text,
                                onValueChange = { onUpdateBlock(block.id, it, null) },
                                label = { Text(block.kind.label) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                    IconButton(onClick = { onDeleteBlock(block.id) }) {
                        Icon(Icons.Default.Delete, contentDescription = "Delete block")
                    }
                }
            }

            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                BlockKind.entries.forEach { kind ->
                    OutlinedButton(onClick = { onAddBlock(kind) }) {
                        Icon(Icons.Default.Add, contentDescription = null)
                        Spacer(Modifier.width(4.dp))
                        Text(kind.label)
                    }
                }
            }

            HorizontalDivider()

            Text("Typography & Frame", style = MaterialTheme.typography.labelLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                NoteFontFamily.entries.forEach { f ->
                    FilterChip(
                        selected = font == f,
                        onClick = { onStyleChange(f, fontSize, align, border) },
                        label = { Text(f.label) }
                    )
                }
                NoteAlign.entries.forEach { a ->
                    FilterChip(
                        selected = align == a,
                        onClick = { onStyleChange(font, fontSize, a, border) },
                        label = { Text(a.label) }
                    )
                }
            }

            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                NoteBorderStyle.entries.forEach { b ->
                    FilterChip(
                        selected = border == b,
                        onClick = { onStyleChange(font, fontSize, align, b) },
                        label = { Text("Frame: ${b.label}") }
                    )
                }
            }

            Text("Text Size: ${fontSize.roundToInt()} px", style = MaterialTheme.typography.bodySmall)
            Slider(
                value = fontSize,
                onValueChange = { onStyleChange(font, it, align, border) },
                valueRange = 16f..48f
            )
        }
    }
}

@Composable
fun PdfStudio(
    pdfInfo: String,
    pageCount: Int,
    startPage: Int,
    endPage: Int,
    sharpness: Float,
    onPickPdf: () -> Unit,
    onRangeChange: (Int, Int) -> Unit,
    onSharpnessChange: (Float) -> Unit,
    onRenderPages: () -> Unit
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("PDF Document Printer", fontWeight = FontWeight.Bold)
                    Text(pdfInfo, style = MaterialTheme.typography.bodySmall)
                }
                Button(onClick = onPickPdf) {
                    Icon(Icons.Default.PictureAsPdf, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Open PDF")
                }
            }

            if (pageCount > 0) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Start Page: $startPage", style = MaterialTheme.typography.bodySmall)
                        Slider(
                            value = startPage.toFloat(),
                            onValueChange = { onRangeChange(it.roundToInt(), endPage) },
                            valueRange = 1f..pageCount.toFloat()
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text("End Page: $endPage", style = MaterialTheme.typography.bodySmall)
                        Slider(
                            value = endPage.toFloat(),
                            onValueChange = { onRangeChange(startPage, it.roundToInt()) },
                            valueRange = 1f..pageCount.toFloat()
                        )
                    }
                }

                Text(
                    "Render Sharpness: ${String.format("%.1f", sharpness)}x",
                    style = MaterialTheme.typography.bodySmall
                )
                Slider(
                    value = sharpness,
                    onValueChange = onSharpnessChange,
                    valueRange = 1.0f..3.0f
                )

                Button(onClick = onRenderPages, modifier = Modifier.fillMaxWidth()) {
                    Text("Render Pages $startPage–$endPage")
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BarcodeStudio(
    kind: BarcodeKind,
    content: String,
    title: String,
    subtitle: String,
    scalePercent: Int,
    border: Boolean,
    batchSerial: Boolean,
    copies: Int,
    onUpdate: (BarcodeKind, String, String, String, Int, Boolean, Boolean) -> Unit
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("Format", style = MaterialTheme.typography.labelLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                BarcodeKind.entries.forEach { k ->
                    FilterChip(
                        selected = kind == k,
                        onClick = { onUpdate(k, content, title, subtitle, scalePercent, border, batchSerial) },
                        label = { Text(k.label) }
                    )
                }
            }

            OutlinedTextField(
                value = content,
                onValueChange = { onUpdate(kind, it, title, subtitle, scalePercent, border, batchSerial) },
                label = { Text("Encoded Value (use {n} for batch index)") },
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = title,
                onValueChange = { onUpdate(kind, content, it, subtitle, scalePercent, border, batchSerial) },
                label = { Text("Top Label Title (optional)") },
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = subtitle,
                onValueChange = { onUpdate(kind, content, title, it, scalePercent, border, batchSerial) },
                label = { Text("Bottom Caption (optional)") },
                modifier = Modifier.fillMaxWidth()
            )

            Text("Code Size: $scalePercent%", style = MaterialTheme.typography.bodySmall)
            Slider(
                value = scalePercent.toFloat(),
                onValueChange = { onUpdate(kind, content, title, subtitle, it.roundToInt(), border, batchSerial) },
                valueRange = 45f..100f
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Label Border", modifier = Modifier.weight(1f))
                Switch(
                    checked = border,
                    onCheckedChange = { onUpdate(kind, content, title, subtitle, scalePercent, it, batchSerial) }
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Batch Auto-Number (#001..#${copies.toString().padStart(3, '0')})")
                    Text(
                        "Set Copies > 1 in Printing Options to print numbered labels.",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                Switch(
                    checked = batchSerial,
                    onCheckedChange = { onUpdate(kind, content, title, subtitle, scalePercent, border, it) }
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BannerStudio(
    text: String,
    font: NoteFontFamily,
    sizePx: Float,
    border: Boolean,
    onUpdate: (String, NoteFontFamily, Float, Boolean) -> Unit
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("Long-Strip Banner Printer", fontWeight = FontWeight.Bold)
            Text(
                "Prints giant rotated text along the full length of the paper roll.",
                style = MaterialTheme.typography.bodySmall
            )

            OutlinedTextField(
                value = text,
                onValueChange = { onUpdate(it, font, sizePx, border) },
                label = { Text("Banner Text") },
                modifier = Modifier.fillMaxWidth()
            )

            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                NoteFontFamily.entries.forEach { f ->
                    FilterChip(
                        selected = font == f,
                        onClick = { onUpdate(text, f, sizePx, border) },
                        label = { Text(f.label) }
                    )
                }
            }

            Text("Letter Height: ${sizePx.roundToInt()} px", style = MaterialTheme.typography.bodySmall)
            Slider(
                value = sizePx,
                onValueChange = { onUpdate(text, font, it, border) },
                valueRange = 64f..260f
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Frame Border", modifier = Modifier.weight(1f))
                Switch(
                    checked = border,
                    onCheckedChange = { onUpdate(text, font, sizePx, it) }
                )
            }
        }
    }
}
