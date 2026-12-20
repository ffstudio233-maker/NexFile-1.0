# NexFileO — Next-Generation Native Android File Manager

Developer Branding: **SAYEM_6T9**  
Application ID: `com.aistudio.nexfileo.syxmtq`

## Features
- **Global Theme Engine (6 Modes)**: 3D Blue Glassmorphism, Midnight OLED, Auto Day/Night, 3D Nature, Butterfly 3D, and Custom Gallery Backdrop — controlled centrally by `MainActivity` and persisted via DataStore.
- **Play-Policy Compliant File Manager**: App workspace storage (`StatFs` real device disk analyzer), zero-permission Android Photo Picker (`PickMultipleVisualMedia`), Storage Access Framework (`OpenDocumentTree`, `OpenMultipleDocuments`, `CreateDocument`), Copy/Cut/Paste/Move/Rename/Delete, Multi-select, Search, Sort, Filter, Grid/List toggle, Starred/Favorites, Recent Files, and File Properties with SHA-256 checksums.
- **Safe ZIP Operations**: Compress selected items to `.zip` and extract `.zip` archives with strict Zip Slip path-traversal protection and entry/size caps.
- **Offline Nearby Sharing**: Google Nearby Connections API (`19.5.1`) discovery, advertising, 4-digit pairing code verification, SHA-256 integrity checks, atomic temp-file finalization, cancel/retry, and Room-persisted transfer history. Never auto-executes received APKs.
- **Safe Folder Vault & App Lock**: Hardware-backed Android Keystore `AES-256-GCM` encryption/decryption (no hardcoded keys), salted `PBKDF2WithHmacSHA256` PIN hashing, `BiometricPrompt` unlock, Auto-Lock on background, restore, and delete.
- **Media3 Audio & Video Players**:
  - Audio Player with `Equalizer`, `BassBoost`, EQ presets, animated visualizer, Shuffle/Repeat, Playback Speed, Sleep Timer, headphone-unplug pause, playlists (Room), and foreground notification controls (`AudioPlaybackService`).
  - Video Player with Media3 ExoPlayer, Picture-in-Picture, playback speed chips, and automatic resume position saved in Room.
- **Built-in Viewers & Code Editor**:
  - Image Viewer (pinch-to-zoom, pan, rotate 90°, slideshow, share, delete).
  - PDF Viewer (Android `PdfRenderer`, page navigation, zoom, share, external open).
  - Sandboxed HTML Viewer (`WebView` with JS off by default, no native JS interfaces, no file:// access).
  - Code Viewer & Editor (`JetBrains Mono`, line numbers, syntax highlighting, in-file search, encoding detection, Save/Save As, unsaved-changes confirmation).
- **Safe Metadata Migration**: Export/import compatible JSON backups (starred items, settings, playlists, transfer history). Encrypted vault blobs remain bound to the device Keystore.

## Build & Release Instructions
1. Open the project in Android Studio (Arctic Fox+ / Ladybug+ with JDK 17).
2. Debug APK build: `./gradlew :app:assembleDebug`
3. Unit tests: `./gradlew :app:testDebugUnitTest`
4. Release APK/AAB: configure signing credentials securely via environment variables (`KEYSTORE_PATH`, `STORE_PASSWORD`, `KEY_PASSWORD`) and run `./gradlew :app:bundleRelease` (never commit keystores or passwords).

## Notes on Hardware Verification
- **Nearby Connections** requires two physical Android devices with Google Play Services and Bluetooth/Wi-Fi permissions granted.
- **BiometricPrompt** and hardware `Equalizer`/`BassBoost` depend on device capabilities; graceful fallbacks are provided when unavailable.
