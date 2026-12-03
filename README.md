# Thermal Studio (MiniThermalPrint)

A clean, open-source Android app (Kotlin + Jetpack Compose + Material 3) built from scratch for mini Bluetooth Low Energy (BLE) thermal printers compatible with **iPrint / Cat Printer** (`0x51 0x78` over `0xAF30`/`0xAE30`) and **ESC/POS over BLE UART** (`GS v 0`).

## Features & Printing Options

- **Multi-Protocol BLE Driver (`BlePrinterManager`)**
  - Auto-detects `0xAF30` / `0xAE30` (`0xAE01` / `0xAE02` with CCCD `0x2902` notifications & XOn/XOff flow control) Cat/iPrint printers (e.g., **SC03H / `sc03h-*`**, GB01, GB02, GB03, GT01, MX05, MX06, MX10, X6h variants) and BLE UART ESC/POS printers (`0xFFE0`, `49535343-...`, Nordic UART).
  - Manual protocol override, configurable BLE chunk size (20–240 bytes), line pacing delay (4–60 ms), RLE (`0xBF`) toggle, and Feed / Retract / Test Calibration Strip buttons.
- **5 Dithering Algorithms + Live 1-Bit Preview**
  - Floyd-Steinberg, Atkinson, Bayer 4x4 Ordered, B&W Threshold, and Sketch Edge Enhancement.
  - Brightness, Contrast, Threshold Bias, Invert Colors, Rotate/Mirror, Auto-Trim Whitespace, 180° Output Flip, Paper Width (`384px` / `360px` / `576px`), Post-Print Feed Lines, and Copies (`1–10x`).
- **5 Print Studios + Android Share Target**
  - **Photo & Sticker Studio**: Load from gallery or Android Share menu (`ACTION_SEND`).
  - **Notes & Templates**: Headings, body blocks, interactive checkboxes, dashed dividers, fonts (Sans/Serif/Mono), frames (Box, Double, Ticket), and quick templates (Todo, Shipping, Grocery, Flashcard).
  - **PDF Document Printer**: Built-in Android `PdfRenderer` with page range selection and render sharpness scaling.
  - **QR & Barcode Generator**: QR Code, Code 128, Code 39, EAN-13, UPC-A, PDF417, Aztec, optional titles/borders, and batch auto-numbering (`#001`, `#002`, ...).
  - **Long-Strip Banner Mode**: 90°-rotated giant banner text across the paper roll.

## Getting the Installable APK

### Option 1: Build Automatically via GitHub Actions (No Local SDK Needed)
1. Push this `MiniThermalPrint` folder to a new GitHub repository.
2. Open the **Actions** tab on GitHub and wait for **Build Android APK** to finish (or trigger it via **Run workflow**).
3. Download the **ThermalStudio-debug-apk** artifact (`app-debug.apk`) and install it on your Android phone.

### Option 2: Build Locally in Android Studio
1. Open `MiniThermalPrint` in **Android Studio** (Jellyfish or newer).
2. Let Gradle sync and download dependencies.
3. Click **Build → Build Bundle(s) / APK(s) → Build APK(s)**.
