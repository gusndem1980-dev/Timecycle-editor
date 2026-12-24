# Timecycle Lab — Changelog

## v2.1.0 — Release candidate

Developer: Gusndem  
Application ID: `com.gusndem.timecyclelab`  
Version code: 21  
Minimum Android: 7.0 (API 24)

### Added
- Dedicated Timecycle Modifier Studio for `timecycle_mods_1.xml` through `timecycle_mods_4.xml`.
- Searchable modifier groups, categorized parameters, quick controls for fog, blur, depth of field, lighting and post-processing.
- Safe, Advanced and Expert scalar editing modes.
- Original/Modified visual comparison, screenshot import, 15 preset scenes, fullscreen comparison and zoom.
- Auto, Low, Balanced and High preview quality.
- Region-aware weather editing and global batch editing.
- Offline How It Works guide and modifier import confirmation.
- Indonesian and English interface options, with partial localization.
- Signed APK SHA-256 checksum in CI artifacts.

### Improved
- Preview throttling, parameter indexing, shader reuse and bitmap downsampling.
- Adaptive preview quality based on memory and thermal conditions.
- XML export caching and bounded undo history.
- Workspace history soft budget of 64 MiB, preserving the latest operation.
- XML and ZIP export validation, strict UTF-8 checks and unsafe archive path rejection.
- Multi-file import size and duplicate-name protections.
- Import/Export navigation, preview contrast and layout.
- Permanent release signing checks and CI dependency retry handling.

### Removed
- Direct RPF7 opening from the supported editing workflow; use a compatible external RPF editor.

### Installation
1. Obtain the signed release APK from the official repository release when published.
2. Verify the APK against its SHA-256 checksum when available.
3. Install on Android 7.0 or newer. Android may request permission to install from the selected source.
4. Updates require the same application ID and signing certificate. Back up project files before updating.

### Usage and safety
Back up original GTA V files. Import supported XML or ZIP files, select the intended region or modifier, make small edits, compare the preview, export a copy, and test it in GTA V using a compatible external RPF editor. Modifier editing is intended for experienced users; incorrect values can cause visual defects, FPS drops or mission issues.

### Known limitations
- Preview is an approximation, not the GTA V RAGE renderer.
- Region descriptions are practical guidance, not official geographic boundaries.
- Some parameter meanings and secondary modifier tokens are undocumented; preserve unknown values.
- Localization is not exhaustive, particularly dynamic engine errors.
- Import limits are not guarantees of peak RAM usage; large files may require substantial memory.
- Workspace history may retain fewer than ten operations; the newest operation may exceed its soft budget.
- Export validation does not guarantee atomic writes or compatibility with every GTA V version.
- Device performance and thermal behavior vary; no comprehensive device benchmark is claimed.
- User testing found no bugs in the M4.6 build; subsequent release changes require final verification.

### Ringkasan Bahasa Indonesia
Versi 2.1.0 menambahkan editor modifier khusus, preview Original/Modified, 15 preset scene, kontrol efek visual, pengeditan berdasarkan region, tutorial offline, peringatan impor modifier, optimasi performa, dan validasi XML/ZIP. Selalu cadangkan file original. Preview hanya simulasi; hasil akhir wajib diuji di GTA V. Dukungan bahasa Indonesia dan Inggris belum mencakup seluruh pesan dinamis.

Timecycle Lab is an independent utility and is not affiliated with Rockstar Games.
