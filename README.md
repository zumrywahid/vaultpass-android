# VaultPass for Android

A local-first password manager built natively with **Kotlin** and **Jetpack Compose**, featuring AES-256-GCM encryption, biometric authentication, and optional end-to-end encrypted cloud sync.

VaultPass follows a zero-knowledge architecture -- your passwords are encrypted on-device before they ever leave your phone. The server never sees plaintext.

<p align="center">
  <img src="screenshot/Screenshot_20260223_160510.png" width="200" alt="Unlock Screen" />
  <img src="screenshot/Screenshot_20260223_160112.png" width="200" alt="Vault List" />
  <img src="screenshot/Screenshot_20260223_162525.png" width="200" alt="New Entry" />
  <img src="screenshot/Screenshot_20260223_160103.png" width="200" alt="Password Generator" />
  <img src="screenshot/Screenshot_20260223_160050.png" width="200" alt="Settings" />
</p>

## Features

### Vault Management
- Create, edit, and delete vault entries with category support (Login, Credit Card, Secure Note, Identity)
- Search and filter by category
- Swipe-to-delete with confirmation
- Favorites for quick access
- Deep link support (`vaultpass://` scheme)

### Security
- **AES-256-GCM** encryption for all stored passwords
- **Argon2id** key derivation (64 MB memory, 3 iterations -- exceeds OWASP recommendations)
- **Android Keystore** for hardware-backed key storage (TEE/StrongBox)
- **Biometric unlock** via crypto-bound `BiometricPrompt` (Class 3 biometrics only)
- Separate verification hash and encryption key derivations
- Constant-time password comparison to prevent timing attacks
- `FLAG_SECURE` prevents screenshots and screen recording
- Session auto-lock after 5 minutes in background
- Secure clipboard with 30-second auto-clear and `IS_SENSITIVE` flag (Android 13+)
- Backup exclusion (both cloud backup and device transfer)
- HTTPS enforced via network security config
- R8 obfuscation with log stripping in release builds

### Password Generator
- Configurable length and character sets (uppercase, lowercase, numbers, symbols)
- Ambiguous character exclusion option
- Real-time entropy-based strength indicator

### Cloud Sync
- End-to-end encrypted sync via [VaultPass Go backend](https://github.com/zumrywahid/vaultpass-go)
- Zero-knowledge architecture -- server stores opaque encrypted blobs
- Client-side encryption/decryption with GCM authentication tags for tamper detection
- Offline-first with sync-when-available
- Client-wins conflict resolution

### Integration
- **Android Autofill Framework** for system-wide credential autofill
- CSV import/export for backup and migration
- Material 3 theming with light and dark mode

## Architecture

```
app/src/main/java/com/vaultpass/android/
├── data/
│   ├── auth/               # BiometricPrompt, master password, strength calculator
│   ├── autofill/           # Autofill service, dataset builder, structure parser
│   ├── clipboard/          # Secure clipboard with auto-clear
│   ├── crypto/             # AES-256-GCM, Argon2id, Keystore, session key
│   ├── csv/                # CSV import/export
│   ├── local/              # Room database, DAOs, entities
│   ├── remote/             # Retrofit API client, sync encryption, DTOs
│   ├── repository/         # Repository implementations with entity mappers
│   └── sync/               # Sync orchestration
├── di/                     # Hilt modules (Database, DataStore, Network, Repository, Security)
├── domain/
│   ├── model/              # Domain models (Vault, VaultEntry, GeneratorConfig, SyncState)
│   ├── repository/         # Repository interfaces
│   └── usecase/            # Password generator
└── ui/
    ├── auth/               # Unlock and Setup screens + ViewModels
    ├── generator/          # Password generator screen + ViewModel
    ├── navigation/         # Type-safe Compose navigation, lifecycle observer
    ├── settings/           # Settings screen + ViewModel
    ├── theme/              # Material 3 color, typography, theme
    └── vault/              # Vault list, detail, add screens + ViewModels
```

**Key architectural decisions:**

- **MVVM** with Jetpack Compose for reactive UI
- **Hilt** dependency injection across 5 modules
- **Room** database with per-field encryption (passwords/notes encrypted, titles/URLs searchable)
- **Retrofit + OkHttp** with kotlinx.serialization for type-safe networking
- **Kotlin Coroutines and Flow** for async operations throughout
- **Type-safe navigation** using `@Serializable` route objects with nested auth/main graphs

## Cryptographic Design

| Layer | Algorithm | Parameters |
|-------|-----------|------------|
| Key derivation | Argon2id (RFC 9106) | 64 MB memory, 3 iterations, 256-bit output |
| Vault encryption | AES-256-GCM | 12-byte IV, 128-bit auth tag |
| Key storage | Android Keystore | Hardware-backed, non-exportable |
| Biometric binding | CryptoObject | Invalidated on enrollment change |
| Randomness | java.security.SecureRandom | /dev/urandom backed |

The master password is **never stored**. A verification hash is derived with one salt, and the encryption key with a separate salt derivation, so compromising the hash does not reveal the key.

## Tech Stack

| Component | Technology |
|-----------|------------|
| Language | Kotlin 2.0 |
| UI Framework | Jetpack Compose + Material 3 |
| DI | Hilt |
| Database | Room |
| Networking | Retrofit + OkHttp |
| Serialization | kotlinx.serialization |
| Crypto | Bouncy Castle (Argon2id), JCE (AES-256-GCM) |
| Auth | AndroidX Biometric, Android Keystore |
| Async | Kotlin Coroutines + Flow |
| Testing | JUnit, MockK, Turbine, OkHttp MockWebServer |
| Min SDK | 30 (Android 11) |
| Target SDK | 35 (Android 15) |

## Build & Run

### Prerequisites
- Android Studio Ladybug or later
- JDK 17
- Android SDK 35

### Debug Build
```bash
./gradlew assembleDebug
```

### Release Build
Add to `~/.gradle/gradle.properties`:
```properties
VAULTPASS_KEYSTORE_FILE=/path/to/vaultpass-release.jks
VAULTPASS_KEYSTORE_PASSWORD=<store-password>
VAULTPASS_KEY_ALIAS=vaultpass
VAULTPASS_KEY_PASSWORD=<key-password>
```

```bash
./gradlew assembleRelease
```

### Run Tests
```bash
./gradlew testDebugUnitTest
```

## Related Projects

| Repository | Description |
|------------|-------------|
| [vaultpass-go](https://github.com/zumrywahid/vaultpass-go) | Go backend -- sync service, zero-knowledge architecture |
| [vaultpass-ios](https://github.com/zumrywahid/vaultpass-ios) | Native iOS client -- SwiftUI, Keychain, FaceID |

## License

This project is part of a portfolio demonstrating native Android development, security/crypto domain knowledge, and deep OS integration.
