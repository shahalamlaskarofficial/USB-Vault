# Third-Party Open-Source Licenses & Attributions

USB Vault is built exclusively with free and open-source dependencies.

## 1. 7-Zip / LZMA SDK & p7zip
- **Author:** Igor Pavlov (7-Zip) and p7zip contributors
- **License:** GNU LGPL v2.1+ (with Public Domain / BSD 3-Clause LZMA SDK components)
- **Website:** https://www.7-zip.org/
- **Usage:** Standard `.7z` compression, AES-256 encryption, header encryption (`-mhe=on`), decryption, and CRC-32 integrity verification.

## 2. 7-Zip-JBinding & 7-Zip-JBinding-4Android
- **Authors:** Boris Brodski (7-Zip-JBinding), Fredrik Claesson / omicronapps (Android port, `Release-16.02-2.03`)
- **License:** GNU LGPL v2.1
- **Repository:** https://github.com/omicronapps/7-Zip-JBinding-4Android
- **LGPL Compliance Notice:** Linked dynamically as an unmodified prebuilt AAR containing native `.so` libraries (`com.github.omicronapps:7-Zip-JBinding-4Android:Release-16.02-2.03`). Full source code for the library is publicly available from the upstream repository above.

## 3. Android Jetpack & AndroidX
- **Libraries:** Compose UI, Material 3, Material Icons Extended, Navigation Compose, Room, DataStore, DocumentFile, Biometric, Lifecycle, Activity Compose, Fragment KTX, Core KTX, Core SplashScreen
- **Author:** The Android Open Source Project / Google LLC
- **License:** Apache License 2.0 (https://www.apache.org/licenses/LICENSE-2.0)

## 4. Kotlin Standard Library & Kotlinx Coroutines
- **Author:** JetBrains s.r.o. and Kotlin contributors
- **License:** Apache License 2.0 (https://www.apache.org/licenses/LICENSE-2.0)

## 5. JUnit 4 & JSON-Java (Test Scope Only)
- **JUnit 4:** Eclipse Public License 1.0 (not shipped in release APK)
- **org.json:json:** The JSON License (test scope only, not shipped in release APK)
