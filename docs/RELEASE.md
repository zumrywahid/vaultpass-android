# VaultPass Android - Release Notes

## Version 1.0.0 (Build 1)

### Release Date
2026-02-23

### Overview
Initial release of VaultPass for Android - a local-first password manager with optional
encrypted cloud sync. Built natively with Kotlin and Jetpack Compose.

### Features

#### Core
- AES-256-GCM encrypted local vault with Argon2id key derivation
- Master password authentication with real-time strength validation
- Biometric unlock (fingerprint, face) via crypto-bound BiometricPrompt
- Password generator with configurable rules (length, character sets, ambiguous characters)
- Vault entry management: create, edit, delete, favorite, categorize
- Search and category filtering
- Swipe-to-delete with confirmation dialog

#### Security
- Zero-knowledge architecture (server never sees plaintext)
- Android Keystore for hardware-backed key storage
- Session auto-lock after 5 minutes in background
- FLAG_SECURE prevents screenshots and screen recording
- Secure clipboard with 30-second auto-clear
- IS_SENSITIVE clipboard flag on Android 13+
- No cloud backup of vault data
- HTTPS enforced via network security config
- R8 obfuscation with log stripping in release builds

#### Sync
- End-to-end encrypted cloud sync via Go backend
- Client-side encryption before transmission
- Conflict resolution (client-wins strategy)
- Offline-first with sync-when-available

#### Integration
- Android Autofill Framework integration
- Deep link support (vaultpass:// scheme)
- CSV import/export
- Bottom navigation with state preservation

### Technical Stack
- **Language**: Kotlin 2.0
- **UI**: Jetpack Compose with Material 3
- **Architecture**: MVVM with Hilt dependency injection
- **Database**: Room with encrypted fields
- **Network**: Retrofit + OkHttp + kotlinx.serialization
- **Crypto**: Bouncy Castle (Argon2id), JCE (AES-256-GCM)
- **Auth**: AndroidX Biometric, Android Keystore
- **Min SDK**: 30 (Android 11)
- **Target SDK**: 35 (Android 15)

### Build Configuration
- **Version Code**: 1
- **Version Name**: 1.0.0
- **Application ID**: com.vaultpass.android
- **Minification**: R8 enabled with ProGuard rules
- **Resource Shrinking**: Enabled
- **Schema Export**: Enabled for Room migration tracking

### Known Limitations
- Sync requires the VaultPass Go backend to be running
- Biometric unlock requires re-enrollment after device biometric changes
- CSV export outputs plaintext (user must handle exported files securely)

### Minimum Requirements
- Android 11 (API 30) or higher
- Biometric hardware (optional, for biometric unlock)
- Internet connection (optional, for cloud sync)

---

## Build Instructions

### Debug Build
```bash
./gradlew assembleDebug
```

### Release Build (requires keystore)

**Option 1: Via gradle.properties** (recommended for CI/CD)

Add to `~/.gradle/gradle.properties` (NOT checked into version control):
```properties
VAULTPASS_KEYSTORE_FILE=/path/to/vaultpass-release.jks
VAULTPASS_KEYSTORE_PASSWORD=<store-password>
VAULTPASS_KEY_ALIAS=vaultpass
VAULTPASS_KEY_PASSWORD=<key-password>
```

Then build:
```bash
./gradlew assembleRelease
```

**Option 2: Via command-line injection**
```bash
./gradlew assembleRelease \
  -PVAULTPASS_KEYSTORE_FILE=/path/to/vaultpass-release.jks \
  -PVAULTPASS_KEYSTORE_PASSWORD=<store-password> \
  -PVAULTPASS_KEY_ALIAS=vaultpass \
  -PVAULTPASS_KEY_PASSWORD=<key-password>
```

**Generate a new keystore** (first-time setup):
```bash
keytool -genkeypair -v \
  -keystore vaultpass-release.jks \
  -keyalg RSA -keysize 2048 \
  -validity 10000 \
  -alias vaultpass \
  -storepass <store-password> \
  -keypass <key-password> \
  -dname "CN=VaultPass, OU=Android, O=VaultPass, L=Unknown, ST=Unknown, C=US"
```

### Run Tests
```bash
./gradlew testDebugUnitTest
```

### Generate ProGuard Mapping
Mapping files are automatically generated at:
```
app/build/outputs/mapping/release/mapping.txt
```
Keep this file for crash report symbolication.
