package com.minithermal.print

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.BluetoothConnected
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.minithermal.print.model.ConnectionState
import com.minithermal.print.model.StudioTab
import com.minithermal.print.ui.BannerStudio
import com.minithermal.print.ui.BarcodeStudio
import com.minithermal.print.ui.BottomPrintBar
import com.minithermal.print.ui.MainViewModel
import com.minithermal.print.ui.NotesStudio
import com.minithermal.print.ui.PdfStudio
import com.minithermal.print.ui.PhotoStudio
import com.minithermal.print.ui.PrintOptionsPanel
import com.minithermal.print.ui.PrinterSheet
import com.minithermal.print.ui.ThermalPreviewCard
import com.minithermal.print.ui.theme.MiniThermalTheme

class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        handleIncomingIntent(intent)

        setContent {
            MiniThermalTheme {
                ThermalStudioScreen(viewModel)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent?.action != Intent.ACTION_SEND) return
        val uri: Uri? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableExtra(Intent.EXTRA_STREAM)
        }
        uri ?: return
        val mime = intent.type.orEmpty()
        if (mime == "application/pdf") {
            viewModel.loadPdfUri(uri)
        } else if (mime.startsWith("image/")) {
            viewModel.loadImageUri(uri)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ThermalStudioScreen(viewModel: MainViewModel) {
    val activeTab by viewModel.activeTab.collectAsState()
    val options by viewModel.printOptions.collectAsState()
    val preview by viewModel.previewResult.collectAsState()
    val statusBanner by viewModel.statusBanner.collectAsState()

    val connectionState by viewModel.printerManager.connectionState.collectAsState()
    val isScanning by viewModel.printerManager.isScanning.collectAsState()
    val discovered by viewModel.printerManager.discoveredPrinters.collectAsState()
    val printProgress by viewModel.printerManager.printProgress.collectAsState()

    val photoInfo by viewModel.photoInfo.collectAsState()
    val noteBlocks by viewModel.noteBlocks.collectAsState()
    val noteFont by viewModel.noteFont.collectAsState()
    val noteFontSize by viewModel.noteFontSize.collectAsState()
    val noteAlign by viewModel.noteAlign.collectAsState()
    val noteBorder by viewModel.noteBorder.collectAsState()

    val pdfInfo by viewModel.pdfInfo.collectAsState()
    val pdfPages by viewModel.pdfPageCount.collectAsState()
    val pdfStart by viewModel.pdfStartPage.collectAsState()
    val pdfEnd by viewModel.pdfEndPage.collectAsState()
    val pdfSharpness by viewModel.pdfSharpness.collectAsState()

    val barcodeKind by viewModel.barcodeKind.collectAsState()
    val barcodeContent by viewModel.barcodeContent.collectAsState()
    val barcodeTitle by viewModel.barcodeTitle.collectAsState()
    val barcodeSubtitle by viewModel.barcodeSubtitle.collectAsState()
    val barcodeScale by viewModel.barcodeScale.collectAsState()
    val barcodeBorder by viewModel.barcodeBorder.collectAsState()
    val barcodeBatch by viewModel.barcodeBatchSerial.collectAsState()

    val bannerText by viewModel.bannerText.collectAsState()
    val bannerFont by viewModel.bannerFont.collectAsState()
    val bannerSize by viewModel.bannerSize.collectAsState()
    val bannerBorder by viewModel.bannerBorder.collectAsState()

    var showPrinterSheet by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { granted ->
        if (granted.values.all { it }) {
            viewModel.printerManager.startScan()
        }
    }

    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        uri?.let { viewModel.loadImageUri(it) }
    }

    val pdfPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri?.let { viewModel.loadPdfUri(it) }
    }

    fun openPrinterSetupAndScan() {
        showPrinterSheet = true
        if (viewModel.printerManager.hasBlePermissions()) {
            if (connectionState !is ConnectionState.Connected) {
                viewModel.printerManager.startScan()
            }
        } else {
            permissionLauncher.launch(viewModel.printerManager.requiredPermissions())
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Thermal Studio", fontWeight = FontWeight.Bold) },
                actions = {
                    val connected = connectionState as? ConnectionState.Connected
                    AssistChip(
                        onClick = { openPrinterSetupAndScan() },
                        label = { Text(connected?.deviceName ?: "Connect BLE") },
                        leadingIcon = {
                            Icon(
                                if (connected != null) Icons.Default.BluetoothConnected else Icons.Default.Bluetooth,
                                contentDescription = null
                            )
                        },
                        modifier = Modifier.padding(end = 12.dp)
                    )
                }
            )
        },
        bottomBar = {
            BottomPrintBar(
                connectionState = connectionState,
                progress = printProgress,
                hasPreview = preview != null,
                onOpenPrinters = { openPrinterSetupAndScan() },
                onPrint = { viewModel.printCurrentPreview() },
                onCancel = { viewModel.printerManager.cancelPrint() }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            ScrollableTabRow(
                selectedTabIndex = StudioTab.entries.indexOf(activeTab),
                edgePadding = 12.dp
            ) {
                StudioTab.entries.forEach { tab ->
                    Tab(
                        selected = activeTab == tab,
                        onClick = { viewModel.selectTab(tab) },
                        text = { Text(tab.label) }
                    )
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                statusBanner?.let { msg ->
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.errorContainer
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(msg, modifier = Modifier.weight(1f))
                            TextButton(onClick = { viewModel.dismissBanner() }) {
                                Text("OK")
                            }
                        }
                    }
                }

                when (activeTab) {
                    StudioTab.PHOTO -> PhotoStudio(
                        photoInfo = photoInfo,
                        options = options,
                        onPickImage = { imagePicker.launch("image/*") },
                        onOptionsChange = { viewModel.updateOptions(it) }
                    )
                    StudioTab.NOTES -> NotesStudio(
                        blocks = noteBlocks,
                        font = noteFont,
                        fontSize = noteFontSize,
                        align = noteAlign,
                        border = noteBorder,
                        onAddBlock = { viewModel.addNoteBlock(it) },
                        onUpdateBlock = { id, text, checked -> viewModel.updateNoteBlock(id, text, checked) },
                        onDeleteBlock = { viewModel.deleteNoteBlock(it) },
                        onApplyTemplate = { viewModel.applyNoteTemplate(it) },
                        onStyleChange = { f, s, a, b -> viewModel.setNoteStyle(f, s, a, b) }
                    )
                    StudioTab.PDF -> PdfStudio(
                        pdfInfo = pdfInfo,
                        pageCount = pdfPages,
                        startPage = pdfStart,
                        endPage = pdfEnd,
                        sharpness = pdfSharpness,
                        onPickPdf = { pdfPicker.launch(arrayOf("application/pdf")) },
                        onRangeChange = { s, e -> viewModel.setPdfRange(s, e) },
                        onSharpnessChange = { viewModel.setPdfSharpness(it) },
                        onRenderPages = { viewModel.renderSelectedPdfPages() }
                    )
                    StudioTab.CODES -> BarcodeStudio(
                        kind = barcodeKind,
                        content = barcodeContent,
                        title = barcodeTitle,
                        subtitle = barcodeSubtitle,
                        scalePercent = barcodeScale,
                        border = barcodeBorder,
                        batchSerial = barcodeBatch,
                        copies = options.copies,
                        onUpdate = { k, c, t, sub, sc, br, batch ->
                            viewModel.updateBarcode(k, c, t, sub, sc, br, batch)
                        }
                    )
                    StudioTab.BANNER -> BannerStudio(
                        text = bannerText,
                        font = bannerFont,
                        sizePx = bannerSize,
                        border = bannerBorder,
                        onUpdate = { t, f, s, b -> viewModel.updateBanner(t, f, s, b) }
                    )
                }

                PrintOptionsPanel(
                    options = options,
                    onOptionsChange = { viewModel.updateOptions(it) }
                )

                ThermalPreviewCard(preview = preview)
            }
        }
    }

    if (showPrinterSheet) {
        PrinterSheet(
            connectionState = connectionState,
            isScanning = isScanning,
            discovered = discovered,
            options = options,
            onDismiss = { showPrinterSheet = false },
            onScan = {
                if (viewModel.printerManager.hasBlePermissions()) {
                    viewModel.printerManager.startScan()
                } else {
                    permissionLauncher.launch(viewModel.printerManager.requiredPermissions())
                }
            },
            onConnect = { viewModel.printerManager.connect(it) },
            onDisconnect = { viewModel.printerManager.disconnect() },
            onOptionsChange = { viewModel.updateOptions(it) },
            onFeedPaper = { viewModel.printerManager.feedPaper(options) },
            onRetractPaper = { viewModel.printerManager.retractPaper(options) },
            onTestPrint = { viewModel.printTestPattern() }
        )
    }
}
