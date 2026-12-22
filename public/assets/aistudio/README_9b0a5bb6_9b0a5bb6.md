# Timecycle Editor v1.0 — initial source
Native Kotlin Android, API 26+. Open XML through SAF, filter groups and parameters, edit numeric vectors, undo/redo, restore imported bytes, export XML and original backup. Template placeholders P.PPPP are supported where already present. No root or network permission.

Build: push all project contents (including .github) to GitHub, run Build Android APK in Actions, download artifact. Or use installed Gradle 8.9, JDK 17 and Android SDK 35: `gradle :app:assembleDebug`.

Limitations: not compiled or device-tested in authoring environment. No live game preview, RGB picker, batch editing, named time slots, or session persistence yet. XML serialization can change formatting. Numeric validation does not enforce game-specific ranges. Export before closing or rotating the app. Debug APK is not release signed. No original game files bundled.
