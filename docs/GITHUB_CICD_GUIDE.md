# Panduan GitHub & CI/CD — Timecycle Lab

Proyek ini sudah dilengkapi workflow **GitHub Actions** siap pakai untuk build otomatis, unit test, serta deployment rilis APK & AAB bertanda tangan.

## 1. Struktur Workflow
- `.github/workflows/android-ci.yml`
  - Berjalan otomatis setiap `push` / `pull_request` ke branch `main` atau `master` (dan bisa dijalankan manual lewat tab **Actions**).
  - Menggunakan **Android SDK bawaan runner** (`$ANDROID_HOME`) dengan penerimaan lisensi otomatis, **JDK 21 (Temurin)**, dan cache Gradle.
  - Otomatis menyiapkan `debug.keystore` dari `debug.keystore.base64` (atau membuat keystore debug sementara jika tidak tersedia).
  - Menjalankan `./gradlew :app:testDebugUnitTest` dan `./gradlew :app:assembleDebug`.
  - Mengunggah artefak **APK Debug** (`timecycle-lab-debug-apk`) dan laporan test.
- `.github/workflows/android-release.yml`
  - Berjalan otomatis ketika Anda push tag versi (`v1.0.0`, `v1.1.0`, dll.) atau dijalankan manual via `workflow_dispatch`.
  - Memvalidasi & mendekode keystore rilis dari GitHub Secrets, membangun **APK & AAB Release**, menghapus keystore sementara setelah build selesai, lalu mempublikasikan otomatis ke **GitHub Releases**.

## 2. Konfigurasi GitHub Secrets (untuk Release & Deploy)
Buka repository GitHub Anda → **Settings** → **Secrets and variables** → **Actions** → **New repository secret**:

| Nama Secret | Nilai |
| --- | --- |
| `KEYSTORE_BASE64` | Hasil encode base64 dari file `.jks` upload keystore (`base64 -w0 my-upload-key.jks`) |
| `STORE_PASSWORD` | Password keystore |
| `KEY_PASSWORD` | Password key alias `upload` |

> **Catatan keamanan:** Jangan pernah commit file `.jks`, `keystore.properties`, atau password langsung ke repository GitHub.

## 3. Membuat Rilis Otomatis
```bash
git tag v1.0.0
git push origin v1.0.0
```
Workflow `Android Release & Deploy` akan otomatis membuat build APK & AAB yang sudah di-sign dan mengunggahnya ke halaman **Releases**.
