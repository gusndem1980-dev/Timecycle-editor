package com.example.core

import android.content.Context
import java.io.File

/**
 * Lightweight app-private session cache so open edits survive process recreation without
 * needing broad storage permissions or a heavy database.
 */
class SessionStorage(context: Context) {

    private val dir = File(context.filesDir, "timecycle_session").apply { mkdirs() }
    private val currentXmlFile = File(dir, "current.xml")
    private val originalXmlFile = File(dir, "original.xml")
    private val metaFile = File(dir, "meta.txt")

    data class SavedSession(
        val filename: String,
        val isTemplate: Boolean,
        val activeSlot: Int,
        val originalBytes: ByteArray,
        val currentBytes: ByteArray,
    )

    fun saveSession(
        filename: String,
        isTemplate: Boolean,
        activeSlot: Int,
        originalBytes: ByteArray,
        currentBytes: ByteArray,
    ) {
        runCatching {
            originalXmlFile.writeBytes(originalBytes)
            currentXmlFile.writeBytes(currentBytes)
            metaFile.writeText("$filename\n$isTemplate\n$activeSlot")
        }
    }

    fun loadSession(): SavedSession? {
        return runCatching {
            if (!originalXmlFile.exists() || !currentXmlFile.exists() || !metaFile.exists()) return null
            val lines = metaFile.readLines()
            if (lines.size < 3) return null
            SavedSession(
                filename = lines[0],
                isTemplate = lines[1].toBooleanStrictOrNull() ?: false,
                activeSlot = lines[2].toIntOrNull()?.coerceIn(0, 12) ?: 8,
                originalBytes = originalXmlFile.readBytes(),
                currentBytes = currentXmlFile.readBytes(),
            )
        }.getOrNull()
    }

    fun clear() {
        runCatching {
            originalXmlFile.delete()
            currentXmlFile.delete()
            metaFile.delete()
        }
    }
}
