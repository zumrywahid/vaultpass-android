# Changelog

All notable changes to VaultPass Android will be documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/),
and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [1.0.0] - 2026-02-23

### Added

#### Vault Management
- Vault entry CRUD operations with category support (Login, Credit Card, Secure Note, Identity, Other)
- Search and category filter for vault entries
- Swipe-to-delete with confirmation dialog
- Favorites system for quick access
- Deep link support (vaultpass:// scheme)

#### Security
- Master password authentication with Argon2id key derivation (Bouncy Castle)
- Biometric unlock (fingerprint/face) via crypto-bound BiometricPrompt
- AES-256-GCM encrypted local vault with per-field encryption
- Android Keystore integration for secure key storage
- FLAG_SECURE prevents screenshots and screen recording
- Session auto-lock after 5 minutes in background
- Secure clipboard with 30-second auto-clear
- All backup excluded (cloud backup and device transfer)
- HTTPS enforced in production (cleartext traffic blocked)
- Debug logging stripped in release builds via R8

#### Cloud Sync
- End-to-end encrypted cloud sync via VaultPass Go backend
- Zero-knowledge architecture (server never sees plaintext)
- Client-wins conflict resolution strategy
- Graceful handling of corrupted or tampered server entries
- Offline-safe (sync fails gracefully without network)
- Retry logic with exponential backoff for transient failures

#### Password Generator
- Configurable length, character sets, and ambiguity exclusion
- Real-time entropy-based password strength indicator

#### Integration
- Android Autofill Framework integration
- CSV import and export for backup and migration

#### UI/UX
- Material 3 theming with light/dark mode support
- Bottom navigation with state preservation
- Type-safe Compose navigation with nested auth/main graphs

#### Architecture
- MVVM with Jetpack Compose
- Hilt dependency injection
- Room database with encrypted fields
- Retrofit + OkHttp for networking with kotlinx-serialization
- Kotlin Coroutines and Flow for async operations
- 130+ unit and integration tests
