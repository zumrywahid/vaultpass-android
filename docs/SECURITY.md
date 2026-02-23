# VaultPass Android Security Model

## Architecture Overview

VaultPass follows a **local-first, zero-knowledge** architecture where all sensitive data
is encrypted on the device before being stored or transmitted. The server never sees
plaintext passwords.

## Encryption

### Key Derivation
- **Algorithm**: Argon2id (RFC 9106) via Bouncy Castle
- **Parameters**: 64 MB memory, 3 iterations, parallelism 1
- **Output**: 256-bit AES key
- **Salt**: 16 bytes from `java.security.SecureRandom`

### Vault Encryption
- **Algorithm**: AES-256-GCM (128-bit authentication tag)
- **IV**: 12 bytes, randomly generated per encryption operation
- **Wire format**: `[12-byte IV][ciphertext + GCM authentication tag]`
- **Storage**: Password and notes fields are encrypted individually; titles, usernames, and URLs
  are stored in plaintext in the local Room database for searchability.

### Master Password
- Master password is **never stored**
- A verification hash is derived using Argon2id with the stored salt
- The encryption key uses a **separate salt derivation** (XOR with 0xA5 mask) so that
  compromising the verification hash does not reveal the encryption key
- Password verification uses **constant-time comparison** to prevent timing attacks

## Key Storage

### Android Keystore
- Hardware-backed keys when available (TEE/StrongBox)
- **Vault key**: AES-256-GCM, non-biometric, used for encrypting biometric-enrolled session data
- **Biometric key**: AES-256-GCM, requires `BIOMETRIC_STRONG` authentication per use,
  invalidated on new biometric enrollment
- All keys are non-exportable with randomized encryption enforced

### Session Key Management
- The derived encryption key is held in `SessionKeyHolder` (in-memory only)
- Key is destroyed via `SecretKey.destroy()` when the session locks
- Session auto-locks after 5 minutes in background via `AppLifecycleObserver`

## Authentication

### Master Password
- Minimum 12 characters, requires uppercase, lowercase, digits, special characters
- Minimum 60 bits of entropy required
- Password text is cleared from UI state after successful authentication
- `CharArray` intermediates are zeroed after use to minimize memory exposure

### Biometrics
- Uses crypto-bound `BiometricPrompt` with `BIOMETRIC_STRONG` authenticators
- Every biometric operation requires fresh authentication (timeout = 0)
- Keys are automatically invalidated when biometric enrollment changes
- Falls back to master password on key invalidation

## Data Protection

### Backup Prevention
- `android:allowBackup="false"` in AndroidManifest
- `backup_rules.xml`: All domains excluded (sharedpref, database, file, external, root)
- `data_extraction_rules.xml`: All domains excluded for both cloud-backup and device-transfer

### Screen Capture Protection
- `FLAG_SECURE` is set on the main Activity window to prevent screenshots and screen recording

### Network Security
- `network_security_config.xml`: Cleartext traffic forbidden by default (HTTPS only)
- Cleartext permitted only for `10.0.2.2` and `localhost` (development)
- OkHttp logging restricted to `HEADERS` level (never logs request/response bodies)
- `Authorization` and `Cookie` headers are redacted from logs

### Clipboard Security
- Passwords copied via `SecureClipboardManager` are auto-cleared after 30 seconds
- On Android 13+, clipboard data is marked as `IS_SENSITIVE` to prevent it from
  appearing in clipboard previews

## Sync Security (E2E Encryption)

### Zero-Knowledge Architecture
- All vault entries are encrypted client-side before upload
- Server stores opaque base64-encoded encrypted blobs
- Encryption key is derived from the master password (never transmitted)
- Decryption happens exclusively on the client

### Wire Format
1. Vault entry fields are serialized to JSON
2. JSON bytes are encrypted with AES-256-GCM using the session key
3. Encrypted output (IV + ciphertext + tag) is Base64-encoded for transmission
4. GCM authentication tag ensures data integrity and tamper detection

## Autofill Security
- Autofill service only provides suggestions when the vault is unlocked (session key available)
- Domain matching uses package name heuristics (not user-controllable)
- Save requests are acknowledged but not auto-saved (user must manually add entries)

## Obfuscation (Release Builds)
- R8/ProGuard enabled with `isMinifyEnabled = true` and `isShrinkResources = true`
- 5 optimization passes with repackaging
- All `android.util.Log` calls are stripped via `assumenosideeffects`
- Bouncy Castle, Kotlin Serialization, Room, Retrofit, and navigation routes have appropriate
  keep rules

## Security Audit Checklist

| Category | Check | Status |
|----------|-------|--------|
| Crypto | AES-256-GCM with 128-bit tag | PASS |
| Crypto | Random IV per encryption (12 bytes) | PASS |
| Crypto | Argon2id key derivation (OWASP params) | PASS |
| Crypto | SecureRandom for all randomness | PASS |
| Auth | Constant-time password comparison | PASS |
| Auth | Password zeroed from memory after use | PASS |
| Auth | Separate verification hash and encryption key | PASS |
| Auth | Biometric crypto-bound (not boolean) | PASS |
| Auth | Session auto-lock (5 min background) | PASS |
| Storage | Backup disabled (allowBackup=false) | PASS |
| Storage | Data extraction rules exclude all | PASS |
| Storage | Passwords encrypted in Room DB | PASS |
| UI | FLAG_SECURE prevents screenshots | PASS |
| UI | Clipboard auto-clear (30s) | PASS |
| UI | IS_SENSITIVE clipboard flag (API 33+) | PASS |
| Network | HTTPS enforced (network security config) | PASS |
| Network | No body logging (HEADERS only) | PASS |
| Network | Auth header redacted from logs | PASS |
| Network | E2E encryption for sync | PASS |
| Build | R8/ProGuard enabled for release | PASS |
| Build | Log stripping in release | PASS |
| Code | No plaintext password logging | PASS |
| Code | No hardcoded secrets | PASS |
