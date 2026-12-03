package com.minithermal.print.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.minithermal.print.model.ConnectionState
import com.minithermal.print.model.DitherMode
import com.minithermal.print.model.PaperWidth
import com.minithermal.print.model.PrintJobProgress
import com.minithermal.print.model.PrintOptions
import com.minithermal.print.model.ProcessedThermalResult
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PrintOptionsPanel(
    options: PrintOptions,
    onOptionsChange: (PrintOptions) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Tune, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Column {
                        Text("Printing Options", fontWeight = FontWeight.SemiBold)
                        Text(
                            "${options.ditherMode.label} • Heat ${options.darknessPercent}% • ${options.copies}x",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
                TextButton(onClick = { expanded = !expanded }) {
                    Text(if (expanded) "Hide" else "Customize")
                    Icon(
                        if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                        contentDescription = null
                    )
                }
            }

            AnimatedVisibility(visible = expanded) {
                Column(
                    modifier = Modifier.padding(top = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Dithering Mode", style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        DitherMode.entries.forEach { mode ->
                            FilterChip(
                                selected = options.ditherMode == mode,
                                onClick = { onOptionsChange(options.copy(ditherMode = mode)) },
                                label = { Text(mode.label) }
                            )
                        }
                    }

                    Text("Paper Width", style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        PaperWidth.entries.forEach { pw ->
                            FilterChip(
                                selected = options.paperWidth == pw,
                                onClick = { onOptionsChange(options.copy(paperWidth = pw)) },
                                label = { Text(pw.label) }
                            )
                        }
                    }

                    LabeledSlider(
                        label = "Print Darkness / Heat: ${options.darknessPercent}%",
                        value = options.darknessPercent.toFloat(),
                        range = 10f..100f,
                        onValueChange = { onOptionsChange(options.copy(darknessPercent = it.roundToInt())) }
                    )

                    LabeledSlider(
                        label = "Brightness: ${options.brightness.roundToInt()}",
                        value = options.brightness,
                        range = -80f..80f,
                        onValueChange = { onOptionsChange(options.copy(brightness = it)) }
                    )

                    LabeledSlider(
                        label = "Contrast: ${String.format("%.2f", options.contrast)}x",
                        value = options.contrast,
                        range = 0.5f..2.2f,
                        onValueChange = { onOptionsChange(options.copy(contrast = it)) }
                    )

                    LabeledSlider(
                        label = "Threshold Bias: ${options.thresholdBias}",
                        value = options.thresholdBias.toFloat(),
                        range = 50f..210f,
                        onValueChange = { onOptionsChange(options.copy(thresholdBias = it.roundToInt())) }
                    )

                    LabeledSlider(
                        label = "Side Margin: ${options.marginPx} px",
                        value = options.marginPx.toFloat(),
                        range = 0f..36f,
                        onValueChange = { onOptionsChange(options.copy(marginPx = it.roundToInt())) }
                    )

                    LabeledSlider(
                        label = "Feed Paper After Print: ${options.feedAfterLines} lines",
                        value = options.feedAfterLines.toFloat(),
                        range = 0f..160f,
                        onValueChange = { onOptionsChange(options.copy(feedAfterLines = it.roundToInt())) }
                    )

                    LabeledSlider(
                        label = "Copies: ${options.copies}",
                        value = options.copies.toFloat(),
                        range = 1f..10f,
                        onValueChange = { onOptionsChange(options.copy(copies = it.roundToInt())) }
                    )

                    OptionToggle(
                        title = "Invert Colors (White-on-Black Sticker)",
                        checked = options.invertColors,
                        onCheckedChange = { onOptionsChange(options.copy(invertColors = it)) }
                    )
                    OptionToggle(
                        title = "Auto-Trim Top/Bottom Whitespace",
                        checked = options.autoTrimWhitespace,
                        onCheckedChange = { onOptionsChange(options.copy(autoTrimWhitespace = it)) }
                    )
                    OptionToggle(
                        title = "Flip Output 180° (Upside-Down Printer)",
                        checked = options.flipOutput180,
                        onCheckedChange = { onOptionsChange(options.copy(flipOutput180 = it)) }
                    )
                }
            }
        }
    }
}

@Composable
private fun LabeledSlider(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit
) {
    Column {
        Text(label, style = MaterialTheme.typography.bodySmall)
        Slider(value = value, onValueChange = onValueChange, valueRange = range)
    }
}

@Composable
private fun OptionToggle(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(title, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
fun ThermalPreviewCard(preview: ProcessedThermalResult?) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("1-Bit Thermal Paper Preview", fontWeight = FontWeight.SemiBold)
                if (preview != null) {
                    Text(
                        "${preview.widthPx} × ${preview.heightPx} px",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            if (preview == null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(120.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        "Pick an image or PDF above to see exact thermal dot output.",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            } else {
                val imgBmp = remember(preview.previewBitmap) { preview.previewBitmap.asImageBitmap() }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(0xFFE2E8F0))
                        .padding(12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        bitmap = imgBmp,
                        contentDescription = "Thermal Print Preview",
                        contentScale = ContentScale.FillWidth,
                        filterQuality = FilterQuality.None,
                        modifier = Modifier
                            .fillMaxWidth(0.85f)
                            .heightIn(max = 420.dp)
                            .border(1.dp, Color(0xFFCBD5E1))
                    )
                }
            }
        }
    }
}

@Composable
fun BottomPrintBar(
    connectionState: ConnectionState,
    progress: PrintJobProgress,
    hasPreview: Boolean,
    onOpenPrinters: () -> Unit,
    onPrint: () -> Unit,
    onCancel: () -> Unit
) {
    Surface(tonalElevation = 6.dp, shadowElevation = 8.dp) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (progress.active || progress.statusText.isNotBlank()) {
                if (progress.active) {
                    LinearProgressIndicator(
                        progress = { progress.fraction },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                Text(
                    progress.statusText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (progress.active) {
                    OutlinedButton(
                        onClick = onCancel,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Cancel Print")
                    }
                } else if (connectionState !is ConnectionState.Connected) {
                    OutlinedButton(
                        onClick = onOpenPrinters,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Connect Printer")
                    }
                    Button(
                        onClick = onOpenPrinters,
                        enabled = hasPreview,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.Print, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Select & Print")
                    }
                } else {
                    Button(
                        onClick = onPrint,
                        enabled = hasPreview,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.Print, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Print Now (${connectionState.deviceName})")
                    }
                }
            }
        }
    }
}
