# VaultPass Android Security Model

## Threat Model

VaultPass is a local-first password manager. The primary threats are:
1. **Physical device access** (stolen/lost device)
2. **Malware on device** (clipboard sniffing, screen capture)
3. **Network interception** (MITM attacks on sync traffic)
4. **Backup extraction** (cloud backup services leaking data)
5. **Memory inspection** (debugging tools reading process memory)

## Cryptographic Architecture

### Key Derivation
- **Algorithm**: Argon2id (RFC 9106, OWASP recommended)
- **Memory cost**: 64 MB (exceeds OWASP minimum of 47 MB for mobile)
- **Iterations**: 3
- **Parallelism**: 1 (single-threaded for predictable timing on mobile)
- **Output**: 256-bit AES key
- **Salt**: 16 bytes from SecureRandom (/dev/urandom on Android)

### Vault Encryption
- **Algorithm**: AES-256-GCM (authenticated encryption)
- **IV**: 12 bytes (96 bits), randomly generated per operation
- **Tag length**: 128 bits
- **Wire format**: `[12-byte IV][ciphertext + GCM tag]`

### Key Storage
- **Android Keystore**: Hardware-backed key storage (TEE/StrongBox when available)
- **Vault key**: Non-biometric, used with master password derivation
- **Biometric key**: Bound to BIOMETRIC_STRONG, invalidated on enrollment change
- **Key properties**: Non-exportable, randomized encryption required, AES-256-GCM

### Master Password
- **Storage**: Never stored in plaintext or encrypted form
- **Verification**: Argon2id hash comparison with constant-time equality check
- **Separation**: Verification hash and encryption key use different salt derivations
- **Requirements**: 12+ characters, mixed case, digits, special characters, 60-bit entropy minimum

## Security Hardening Measures

### Application Level
- `FLAG_SECURE` on all activities (prevents screenshots and screen recording)
- `android:allowBackup="false"` in manifest
- All data excluded from cloud backup and device transfer
- Network security config enforces HTTPS (cleartext only for local dev server)
- HTTP logging limited to HEADERS level with Authorization header redacted

### Data Protection
- Clipboard auto-clear after 30 seconds
- `IS_SENSITIVE` flag on clipboard data (Android 13+)
- Session key destroyed on lock (SecretKey.destroy() + null reference)
- Password CharArrays zeroed after use
- No plaintext passwords logged or printed

### Network Security
- TLS required for all production traffic
- Certificate pinning via network security config
- JWT bearer tokens for API authentication
- Auth tokens excluded from OkHttp body logging

### Biometric Security
- Crypto-bound authentication (not just "authenticate and return boolean")
- BIOMETRIC_STRONG requirement (Class 3 biometrics only)
- Keys invalidated on new biometric enrollment
- Automatic fallback to master password when biometric key is invalidated

### Build Security
- R8/ProGuard enabled for release builds (minification + obfuscation)
- All Log.* calls stripped from release builds
- Source file names hidden in stack traces
- Crypto classes repackaged for additional obfuscation

## Security Checklist

- [x] No plaintext passwords in logs
- [x] No plaintext passwords in backups
- [x] Master password never stored
- [x] Constant-time hash comparison
- [x] Secure random for all key/password generation
- [x] AES-256-GCM for encryption
- [x] Argon2id for key derivation
- [x] Android Keystore for key storage
- [x] Biometric-bound crypto keys
- [x] FLAG_SECURE on activities
- [x] Clipboard auto-clear
- [x] HTTPS enforced in production
- [x] R8/ProGuard obfuscation
- [x] Backup exclusion rules
- [x] Session key cleanup on lock
- [x] Password CharArray zeroing
- [x] HTTP logging restricted to headers only
