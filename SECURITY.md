# Security Policy

## Supported Versions

| Version | Supported |
|---|---|
| `1.0.x` | Yes |

## Security Architecture Summary

- **Archive Format:** Standard `.7z` with AES-256-CBC encryption and encrypted headers (`-mhe=on`).
- **Master Vault Lock:** PBKDF2-HMAC-SHA256 (210,000 iterations, 256-bit salt) wrapped via hardware-backed Android Keystore AES-256-GCM, with persistent exponential lockout starting on the 3rd failed attempt.
- **Offline Recovery Keys:** `UVRK-...` key with checksum + PBKDF2-HMAC-SHA256 (210,000 iterations) + AES-256-GCM authenticated `.uvkey` envelope with AAD bound to the archive name.
- **Path Safety:** Canonical path validation (`PathSanitizer`) blocks Zip-Slip (`../`), drive prefixes, control characters, and Windows reserved filenames on extraction.
- **Zero Network Exposure:** No `INTERNET` permission, no analytics, and `android:allowBackup="false"`.
- **Non-Destructive Guarantee:** Source files on USB drives are never automatically deleted.

## Known Practical Limits

1. **Offline Brute Force:** Anyone possessing your physical USB drive can run offline password guesses against the `.7z` file. Use strong random passwords or 5+ word passphrases (70+ bits of entropy).
2. **NAND Flash Wear Leveling:** Overwriting temporary cache files is best-effort defense-in-depth and works alongside Android File-Based Encryption (FBE).
3. **Device Compromise:** Rooted/compromised operating systems or hardware keyloggers fall outside any user-space application's threat model.

## Reporting a Vulnerability

Do not open a public GitHub issue for security vulnerabilities. Report privately to **shahalamlaskar.official@gmail.com** with:
- Steps to reproduce or proof of concept
- Affected version and Android API level
- Expected vs. actual security behavior
