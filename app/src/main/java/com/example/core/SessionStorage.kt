package com.example.core

import android.content.Context
import java.io.BufferedOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.zip.CRC32
import java.util.zip.CheckedInputStream
import java.util.zip.CheckedOutputStream

/**
 * Crash-resistant persistence for the last editing session.
 *
 * A complete snapshot is written and synced to a temporary file before it replaces
 * the active snapshot. The previous snapshot is retained as a recovery copy until
 * the new snapshot has been committed.
 */
class SessionStorage(context: Context) {

    private val dir = File(context.filesDir, "timecycle_session")
    private val sessionFile = File(dir, "session.bin")
    private val tempFile = File(dir, "session.tmp")
    private val backupFile = File(dir, "session.bak")

    // Files written by versions before the atomic snapshot format.
    private val legacyCurrentFile = File(dir, "current.xml")
    private val legacyOriginalFile = File(dir, "original.xml")
    private val legacyMetaFile = File(dir, "meta.txt")

    data class SavedSession(
        val filename: String,
        val isTemplate: Boolean,
        val activeSlot: Int,
        val originalBytes: ByteArray,
        val currentBytes: ByteArray,
    )

    @Synchronized
    fun saveSession(
        filename: String,
        isTemplate: Boolean,
        activeSlot: Int,
        originalBytes: ByteArray,
        currentBytes: ByteArray,
    ): Boolean {
        return runCatching {
            require(filename.toByteArray(Charsets.UTF_8).size <= MAX_FILENAME_BYTES) {
                "Nama file sesi terlalu panjang."
            }
            require(originalBytes.size <= MAX_SESSION_BYTES && currentBytes.size <= MAX_SESSION_BYTES) {
                "Ukuran sesi melebihi batas penyimpanan."
            }
            if (!dir.isDirectory && !dir.mkdirs()) {
                error("Tidak dapat membuat direktori sesi.")
            }

            writeSnapshot(
                filename = filename,
                isTemplate = isTemplate,
                activeSlot = activeSlot.coerceIn(0, 12),
                originalBytes = originalBytes,
                currentBytes = currentBytes,
            )

            // Keep the last committed snapshot available until the new one is in place.
            if (sessionFile.exists()) {
                if (backupFile.exists() && !backupFile.delete()) {
                    error("Tidak dapat membersihkan backup sesi lama.")
                }
                if (!sessionFile.renameTo(backupFile)) {
                    error("Tidak dapat mengamankan sesi sebelumnya.")
                }
            }

            if (!tempFile.renameTo(sessionFile)) {
                // Best-effort rollback if the new snapshot could not be committed.
                if (!sessionFile.exists() && backupFile.exists()) {
                    backupFile.renameTo(sessionFile)
                }
                error("Tidak dapat mengaktifkan snapshot sesi baru.")
            }

            // The active snapshot is committed; the previous one is no longer needed.
            if (backupFile.exists()) backupFile.delete()
            true
        }.getOrElse {
            if (tempFile.exists()) tempFile.delete()
            false
        }
    }

    @Synchronized
    fun loadSession(): SavedSession? {
        val current = readSnapshot(sessionFile)
        if (current != null) {
            if (backupFile.exists()) backupFile.delete()
            if (tempFile.exists()) tempFile.delete()
            return current
        }

        // Recover the last committed snapshot if the active file is missing or damaged.
        val backup = readSnapshot(backupFile)
        if (backup != null) {
            runCatching {
                if (sessionFile.exists()) sessionFile.delete()
                backupFile.renameTo(sessionFile)
            }
            if (tempFile.exists()) tempFile.delete()
            return backup
        }

        // An incomplete temporary write is never promoted without a verified commit.
        if (tempFile.exists()) tempFile.delete()
        return loadLegacySession()
    }

    @Synchronized
    fun clear() {
        listOf(
            sessionFile,
            tempFile,
            backupFile,
            legacyCurrentFile,
            legacyOriginalFile,
            legacyMetaFile,
        ).forEach { file ->
            runCatching { if (file.exists()) file.delete() }
        }
    }

    private fun writeSnapshot(
        filename: String,
        isTemplate: Boolean,
        activeSlot: Int,
        originalBytes: ByteArray,
        currentBytes: ByteArray,
    ) {
        val filenameBytes = filename.toByteArray(Charsets.UTF_8)

        FileOutputStream(tempFile).use { fileOutput ->
            val buffered = BufferedOutputStream(fileOutput)
            DataOutputStream(buffered).apply {
                writeInt(MAGIC)
                writeInt(FORMAT_VERSION)
                flush()
            }

            val checksum = CRC32()
            val checkedOutput = CheckedOutputStream(buffered, checksum)
            DataOutputStream(checkedOutput).apply {
                writeInt(filenameBytes.size)
                write(filenameBytes)
                writeBoolean(isTemplate)
                writeInt(activeSlot)
                writeInt(originalBytes.size)
                write(originalBytes)
                writeInt(currentBytes.size)
                write(currentBytes)
                flush()
            }

            // Write the checksum outside the checked stream so it is not checksummed.
            DataOutputStream(buffered).apply {
                writeLong(checksum.value)
                flush()
            }
            fileOutput.fd.sync()
        }
    }

    private fun readSnapshot(file: File): SavedSession? {
        if (!file.isFile) return null
        return runCatching {
            FileInputStream(file).use { fileInput ->
                val header = DataInputStream(fileInput)
                if (header.readInt() != MAGIC || header.readInt() != FORMAT_VERSION) {
                    return null
                }

                val checksum = CRC32()
                val checkedInput = CheckedInputStream(fileInput, checksum)
                val body = DataInputStream(checkedInput)

                val filenameLength = body.readInt()
                if (filenameLength !in 0..MAX_FILENAME_BYTES) return null
                val filenameBytes = ByteArray(filenameLength)
                body.readFully(filenameBytes)
                val filename = String(filenameBytes, Charsets.UTF_8)

                val isTemplate = body.readBoolean()
                val activeSlot = body.readInt().coerceIn(0, 12)

                val originalLength = body.readInt()
                if (originalLength !in 0..MAX_SESSION_BYTES) return null
                val originalBytes = ByteArray(originalLength)
                body.readFully(originalBytes)

                val currentLength = body.readInt()
                if (currentLength !in 0..MAX_SESSION_BYTES) return null
                val currentBytes = ByteArray(currentLength)
                body.readFully(currentBytes)

                val expectedChecksum = DataInputStream(fileInput).readLong()
                if (checksum.value != expectedChecksum || fileInput.read() != -1) {
                    return null
                }

                SavedSession(
                    filename = filename,
                    isTemplate = isTemplate,
                    activeSlot = activeSlot,
                    originalBytes = originalBytes,
                    currentBytes = currentBytes,
                )
            }
        }.getOrNull()
    }

    private fun loadLegacySession(): SavedSession? {
        val legacy = runCatching {
            if (!legacyOriginalFile.isFile || !legacyCurrentFile.isFile || !legacyMetaFile.isFile) {
                return null
            }
            val lines = legacyMetaFile.readLines(Charsets.UTF_8)
            if (lines.size < 3) return null

            SavedSession(
                filename = lines[0],
                isTemplate = lines[1].toBooleanStrictOrNull() ?: false,
                activeSlot = lines[2].toIntOrNull()?.coerceIn(0, 12) ?: 8,
                originalBytes = legacyOriginalFile.readBytes(),
                currentBytes = legacyCurrentFile.readBytes(),
            )
        }.getOrNull() ?: return null

        // Keep the legacy files until the atomic migration has committed successfully.
        if (saveSession(
                filename = legacy.filename,
                isTemplate = legacy.isTemplate,
                activeSlot = legacy.activeSlot,
                originalBytes = legacy.originalBytes,
                currentBytes = legacy.currentBytes,
            )
        ) {
            listOf(legacyCurrentFile, legacyOriginalFile, legacyMetaFile).forEach {
                runCatching { it.delete() }
            }
        }
        return legacy
    }

    private companion object {
        private const val MAGIC = 0x54435353 // "TCSS"
        private const val FORMAT_VERSION = 1
        private const val MAX_FILENAME_BYTES = 64 * 1024
        private const val MAX_SESSION_BYTES = 96 * 1024 * 1024
    }
}
