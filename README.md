# USB Vault

[![Platform](https://img.shields.io/badge/Platform-Android%208.0%2B%20(API%2026%2B)-2E8BFF?style=for-the-badge&logo=android&logoColor=white)](https://developer.android.com)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.0.21-7F52FF?style=for-the-badge&logo=kotlin&logoColor=white)](https://kotlinlang.org)
[![Jetpack Compose](https://img.shields.io/badge/Jetpack%20Compose-Material%203-38BDF8?style=for-the-badge&logo=jetpackcompose&logoColor=white)](https://developer.android.com/jetpack/compose)
[![Encryption](https://img.shields.io/badge/Encryption-AES--256%207z%20%2B%20Header%20Enc-22C55E?style=for-the-badge)](#security-architecture)
[![Offline](https://img.shields.io/badge/Network-100%25%20Offline%20(No%20Internet)-0B1428?style=for-the-badge)](#honest-security-boundaries)
[![License: MIT](https://img.shields.io/badge/License-MIT-F8FAFC?style=for-the-badge)](LICENSE)

**USB Vault** is a completely offline, production-grade Android USB OTG & USB-C encryption application built with **Kotlin**, **Jetpack Compose**, and the native **7-Zip / LZMA SDK**.

It creates and manages **100% standard, cross-platform AES-256 `.7z` archives** with encrypted headers and filenames (`-mhe=on`) directly on external USB drives—with zero proprietary archive wrappers, zero cloud sync, and zero plaintext password storage.

---

## Core Features

| Feature | Implementation |
|---|---|
| **AES-256 `.7z` Engine** | Native 7-Zip JNI (`7-Zip-JBinding-4Android`, 16 KB ELF aligned) using AES-256-CBC + SHA-256 ($2^{19}$ iterations) |
| **Encrypted Headers (`-mhe=on`)** | Hides filenames, directory trees, and file sizes inside `.7z` archives by default |
| **Files & Entire Folders** | Recursive folder encryption preserving nested paths and timestamps, plus Zip-Slip path traversal protection on extraction |
| **USB OTG / USB-C Manager** | Live USB Mass Storage detection (`UsbManager` + `StorageManager`) + Android SAF persistable read/write mounts (no root required) |
| **USB File Explorer** | Browse, search, filter, sort, create folders, rename items, and batch-select files/folders directly on USB |
| **Offline Recovery Keys** | CSPRNG `UVRK-...` recovery key with 4-character SHA-256 checksum + PBKDF2-HMAC-SHA256 (210,000 rounds) + AES-256-GCM `.uvkey` envelope |
| **Master Vault Lock** | PBKDF2-HMAC-SHA256 (210,000 rounds) + Android Keystore AES-256-GCM wrapping, optional Biometric unlock, persistent exponential brute-force lockout, auto-lock on timeout / background / USB detach |
| **Non-Destructive Guarantee** | **Original source files are never automatically deleted** after encryption |
| **In-Memory Verification** | 7-Zip `TEST` mode checks AES-256 decryption & CRC-32 checksums in RAM without writing plaintext to disk, plus SHA-256 digest |
| **Secure Temp Cleanup** | Multi-pass random + zero overwrite, `fsync`, rename, and unlink for staging files on completion, cancellation, startup, and lock |
| **Large-File & Batch Support** | `VaultOperationService` foreground service with live progress notification, cancel action, and 64 KB chunked streaming I/O |
| **Compression Tuning** | Store (0), Fastest (1), Fast (3), Normal (5), Maximum (7), Ultra (9), Solid Archive toggle, and 1–4 CPU threads |

---

## Cross-Platform Compatibility

Every archive created by USB Vault is a standard `.7z` file—no proprietary format or companion desktop app is needed:

- **Windows:** [7-Zip](https://www.7-zip.org/) GUI or `7z x archive.7z`
- **Linux:** `7z x archive.7z` (extract) or `7z t archive.7z` (verify CRC-32)
- **macOS:** [Keka](https://www.keka.io/) or `7zz x archive.7z` (`brew install sevenzip`)

---

## Tech Stack & Project Structure

- **Build:** Android Gradle Plugin `8.7.3`, Gradle `8.9`, JDK `17`, `compileSdk 35`, `minSdk 26`
- **UI:** Jetpack Compose BOM `2025.02.00`, Material 3, Navigation Compose
- **Storage & State:** Room `2.6.1` (KSP), DataStore Preferences `1.1.1`, DocumentFile `1.0.1`
- **Crypto & Archive:** `com.github.omicronapps:7-Zip-JBinding-4Android:Release-16.02-2.03`, Android Keystore, Biometric `1.1.0`

```text
app/src/main/java/com/usbvault/app/
├── core/
│   ├── crypto/      # SevenZipEngine, KeystoreManager, MasterLockManager, RecoveryKeyManager,
│   │                # PasswordStrengthAnalyzer, SecureFileWiper, PathSanitizer
│   ├── usb/         # UsbDriveManager, UsbModels, UsbBroadcastReceiver
│   ├── service/     # VaultOperationService (Foreground Service)
│   └── util/        # Formatters & auto-clearing sensitive clipboard helper
├── data/
│   ├── local/       # Room VaultDatabase (VaultRecord, ActivityLog, MountedDrive), SecurityPreferences
│   └── repository/  # VaultRepository (SAF <-> Staging <-> 7-Zip <-> Audit DB)
└── ui/
    ├── theme/       # Dark Navy (#060B18), Electric Blue (#2E8BFF), Crisp White (#F8FAFC)
    ├── components/  # GlassCard, FloatingCapsuleNavBar, PasswordStrengthMeter, ActiveOperationOverlay
    ├── state/       # MainViewModel
    └── screens/     # Lock, Dashboard, UsbExplorer, CryptoStudio, Vaults, ActivityHistory, SecuritySettings

https://github.com/shahalamlaskarofficial/USB-Vault/issues/1#issue-7403422363
