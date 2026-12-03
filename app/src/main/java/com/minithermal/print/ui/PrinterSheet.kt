package com.minithermal.print.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.BluetoothConnected
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.minithermal.print.model.ConnectionState
import com.minithermal.print.model.DiscoveredPrinter
import com.minithermal.print.model.PrintOptions
import com.minithermal.print.model.ProtocolType
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun PrinterSheet(
    connectionState: ConnectionState,
    isScanning: Boolean,
    discovered: List<DiscoveredPrinter>,
    options: PrintOptions,
    onDismiss: () -> Unit,
    onScan: () -> Unit,
    onConnect: (String) -> Unit,
    onDisconnect: () -> Unit,
    onOptionsChange: (PrintOptions) -> Unit,
    onFeedPaper: () -> Unit,
    onRetractPaper: () -> Unit,
    onTestPrint: () -> Unit
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Bluetooth Printer Setup",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = "Close")
                }
            }

            // Active Connection Card
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    when (connectionState) {
                        is ConnectionState.Connected -> {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    Icons.Default.BluetoothConnected,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Spacer(Modifier.width(8.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(connectionState.deviceName, fontWeight = FontWeight.Bold)
                                    Text(
                                        "${connectionState.address} • MTU ${connectionState.mtu}",
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                    Text(
                                        "${connectionState.detectedProtocol.label} (${connectionState.serviceInfo})",
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = onFeedPaper,
                                    modifier = Modifier.weight(1f)
                                ) { Text("Feed") }
                                OutlinedButton(
                                    onClick = onRetractPaper,
                                    modifier = Modifier.weight(1f)
                                ) { Text("Retract") }
                                OutlinedButton(
                                    onClick = onTestPrint,
                                    modifier = Modifier.weight(1f)
                                ) { Text("Test") }
                            }
                            OutlinedButton(
                                onClick = onDisconnect,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Disconnect")
                            }
                        }
                        is ConnectionState.Connecting -> {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                CircularProgressIndicator(modifier = Modifier.height(20.dp).width(20.dp))
                                Spacer(Modifier.width(12.dp))
                                Text("Connecting to ${connectionState.deviceName}...")
                            }
                        }
                        is ConnectionState.Error -> {
                            Text(
                                connectionState.message,
                                color = MaterialTheme.colorScheme.error,
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                        ConnectionState.Disconnected -> {
                            Text("Not connected. Scan below and tap your mini printer.")
                        }
                    }
                }
            }

            // Scan Button & Results
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Nearby BLE Printers", style = MaterialTheme.typography.titleMedium)
                Button(onClick = onScan, enabled = !isScanning) {
                    if (isScanning) {
                        CircularProgressIndicator(
                            modifier = Modifier.height(16.dp).width(16.dp),
                            strokeWidth = 2.dp
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("Scanning...")
                    } else {
                        Icon(Icons.Default.Refresh, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Scan BLE")
                    }
                }
            }

            if (discovered.isEmpty()) {
                Text(
                    text = if (isScanning) "Searching for BLE printers..." else "Tap Scan BLE with your thermal printer powered on.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    discovered.forEach { device ->
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onConnect(device.address) }
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.Bluetooth, contentDescription = null)
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(device.name, fontWeight = FontWeight.SemiBold)
                                    Text(
                                        "${device.address} • ${device.rssi} dBm",
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                                Text(
                                    text = if (device.likelyProtocol == ProtocolType.AUTO) "BLE" else device.likelyProtocol.name,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            }

            HorizontalDivider()

            // Protocol & Packet Timing Tuning
            Text("Driver & Timing Tuning", style = MaterialTheme.typography.titleMedium)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ProtocolType.entries.forEach { proto ->
                    FilterChip(
                        selected = options.protocolOverride == proto,
                        onClick = { onOptionsChange(options.copy(protocolOverride = proto)) },
                        label = { Text(proto.label) }
                    )
                }
            }

            Column {
                Text(
                    "BLE Chunk Size: ${options.packetChunkBytes} bytes",
                    style = MaterialTheme.typography.bodyMedium
                )
                Slider(
                    value = options.packetChunkBytes.toFloat(),
                    onValueChange = {
                        onOptionsChange(options.copy(packetChunkBytes = it.roundToInt()))
                    },
                    valueRange = 20f..240f
                )
            }

            Column {
                Text(
                    "Line Pacing Delay: ${options.lineDelayMs} ms (increase if print skips lines)",
                    style = MaterialTheme.typography.bodyMedium
                )
                Slider(
                    value = options.lineDelayMs.toFloat(),
                    onValueChange = {
                        onOptionsChange(options.copy(lineDelayMs = it.roundToInt()))
                    },
                    valueRange = 4f..60f
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("RLE Packet Compression (0xBF)", fontWeight = FontWeight.Medium)
                    Text(
                        "Speeds up sparse text on Cat/iPrint models; turn off if unsupported.",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                Switch(
                    checked = options.useRleCompression,
                    onCheckedChange = { onOptionsChange(options.copy(useRleCompression = it)) }
                )
            }

            Spacer(Modifier.height(16.dp))
        }
    }
}
