package com.example.core

import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.zip.Deflater
import java.util.zip.Inflater

/**
 * Pure-Kotlin GTA V RPF7 archive reader & sector-aligned rebuilder.
 *
 * Supports unencrypted (`OPEN` / `0x4E45504F` and `NONE` / `0x00000000`) RPF7 archives,
 * including both raw stored and raw-DEFLATE compressed binary entries (`.xml`, `.meta`, `.txt`).
 * Encrypted archives (`AES` / `NG`) are detected accurately and reported honestly without mock data.
 */
class Rpf7Archive private constructor(
    val sourceBytes: ByteArray,
    val encryptionType: Int,
    val encryptionLabel: String,
    val isEditable: Boolean,
    private val headerMagic: Int,
    private val entries: MutableList<RpfRawEntry>,
    private val namesBytes: ByteArray,
    private val dataStartOffset: Int,
    val fileEntries: List<RpfFileItem>,
) {

    data class RpfFileItem(
        val entryIndex: Int,
        val path: String,
        val name: String,
        val uncompressedSize: Int,
        val compressedSize: Int,
        val isCompressed: Boolean,
        val isEncrypted: Boolean,
        val isXmlLike: Boolean,
    )

    private data class RpfRawEntry(
        val index: Int,
        val isDirectory: Boolean,
        val isResource: Boolean,
        val nameOffset: Int,
        val name: String,
        val rawBytes: ByteArray,
        // Directory fields
        var dirStartIndex: Int = 0,
        var dirCount: Int = 0,
        // Binary/Resource fields
        var fileSize: Int = 0,           // compressed size (0 = stored uncompressed for binary)
        var fileOffsetSectors: Int = 0,  // offset in 512-byte sectors from archive start
        var uncompressedSize: Int = 0,
        var entryFlags: Int = 0,         // encryption flag for binary (1 = encrypted) or resource flags
    )

    /**
     * Extracts and (if deflated) decompresses a binary entry from the archive.
     */
    fun readFileBytes(entryIndex: Int): ByteArray {
        require(isEditable) { "Arsip RPF terenkripsi ($encryptionLabel). Gunakan OpenIV/CodeWalker untuk menyimpan ulang sebagai OPEN terlebih dahulu." }
        val entry = entries.getOrNull(entryIndex) ?: error("Entri RPF tidak ditemukan (#$entryIndex).")
        require(!entry.isDirectory) { "Entri adalah folder, bukan file." }
        require(!entry.isResource) { "Entri adalah resource biner (RSC7), bukan XML." }
        require(entry.entryFlags == 0) { "File '${entry.name}' terenkripsi di dalam RPF dan tidak dapat dibuka langsung." }

        val byteOffset = entry.fileOffsetSectors * SECTOR_SIZE
        val storedLen = if (entry.fileSize > 0) entry.fileSize else entry.uncompressedSize
        require(byteOffset >= 0 && storedLen >= 0 && byteOffset + storedLen <= sourceBytes.size) {
            "Offset data RPF rusak untuk '${entry.name}'."
        }
        val slice = sourceBytes.copyOfRange(byteOffset, byteOffset + storedLen)
        return if (entry.fileSize > 0) {
            inflateRawDeflate(slice, entry.uncompressedSize)
        } else {
            slice
        }
    }

    /**
     * Rebuilds the entire RPF7 archive cleanly with 512-byte sector alignment, replacing the
     * target binary entry payload while preserving every other file and resource byte-for-byte.
     */
    fun replaceFileAndRebuild(entryIndex: Int, newContent: ByteArray): ByteArray {
        require(isEditable) { "Tidak dapat menyimpan ke arsip RPF terenkripsi ($encryptionLabel)." }
        val target = entries.getOrNull(entryIndex) ?: error("Entri RPF tidak ditemukan.")
        require(!target.isDirectory && !target.isResource) { "Hanya file biner/XML yang dapat diperbarui." }
        require(target.entryFlags == 0) { "File '${target.name}' terenkripsi dan tidak dapat ditimpa." }

        val shouldCompress = target.fileSize > 0
        val newStoredPayload = if (shouldCompress) deflateRaw(newContent) else newContent

        // Build ordered payload table preserving original sector order for minimal diffs
        val payloadEntries = entries.filter { !it.isDirectory }.sortedBy { it.fileOffsetSectors }
        val updatedPayloads = HashMap<Int, ByteArray>(payloadEntries.size)

        for (e in payloadEntries) {
            if (e.index == entryIndex) {
                updatedPayloads[e.index] = newStoredPayload
                e.uncompressedSize = newContent.size
                e.fileSize = if (shouldCompress) newStoredPayload.size else 0
            } else {
                val origOffset = e.fileOffsetSectors * SECTOR_SIZE
                val origLen = if (e.isResource) {
                    e.fileSize
                } else {
                    if (e.fileSize > 0) e.fileSize else e.uncompressedSize
                }
                val safeLen = origLen.coerceAtLeast(0).coerceAtMost((sourceBytes.size - origOffset).coerceAtLeast(0))
                val raw = if (origOffset in 0..sourceBytes.size && safeLen > 0) {
                    sourceBytes.copyOfRange(origOffset, origOffset + safeLen)
                } else {
                    ByteArray(0)
                }
                updatedPayloads[e.index] = raw
            }
        }

        // Compute aligned start offset for file data
        val headerAndTocSize = HEADER_SIZE + (entries.size * ENTRY_SIZE) + namesBytes.size
        val startSector = maxOf(
            alignToSector(headerAndTocSize) / SECTOR_SIZE,
            dataStartOffset / SECTOR_SIZE,
        )

        var currentSector = startSector
        val dataBuffer = ByteArrayOutputStream()

        for (e in payloadEntries) {
            val payload = updatedPayloads[e.index] ?: ByteArray(0)
            e.fileOffsetSectors = currentSector
            dataBuffer.write(payload)
            val pad = sectorPadding(payload.size)
            if (pad > 0) {
                dataBuffer.write(ByteArray(pad))
            }
            currentSector += (payload.size + pad) / SECTOR_SIZE
        }

        val out = ByteArrayOutputStream(startSector * SECTOR_SIZE + dataBuffer.size())

        // Write 16-byte header
        val header = ByteBuffer.allocate(HEADER_SIZE).order(ByteOrder.LITTLE_ENDIAN)
        header.putInt(headerMagic)
        header.putInt(entries.size)
        header.putInt(namesBytes.size)
        header.putInt(encryptionType)
        out.write(header.array())

        // Write 16-byte TOC entries
        for (e in entries) {
            out.write(serializeEntry(e))
        }

        // Write names table
        out.write(namesBytes)

        // Pad up to startSector * SECTOR_SIZE
        val currentPos = HEADER_SIZE + (entries.size * ENTRY_SIZE) + namesBytes.size
        val gap = (startSector * SECTOR_SIZE) - currentPos
        if (gap > 0) {
            out.write(ByteArray(gap))
        }

        // Write sector-aligned file payloads
        out.write(dataBuffer.toByteArray())
        return out.toByteArray()
    }

    private fun serializeEntry(e: RpfRawEntry): ByteArray {
        val buf = e.rawBytes.copyOf(ENTRY_SIZE)
        if (e.isDirectory) {
            return buf
        }
        // Binary/Resource share: nameOffset (0..1), fileSize (2..4), fileOffset (5..7)
        val bb = ByteBuffer.wrap(buf).order(ByteOrder.LITTLE_ENDIAN)
        if (e.isResource) {
            // Preserve resource high bit (bit 23 of offset field = 0x800000)
            writeU24(buf, 5, (e.fileOffsetSectors and 0x7FFFFF) or 0x800000)
            return buf
        }
        writeU24(buf, 2, e.fileSize and 0xFFFFFF)
        writeU24(buf, 5, e.fileOffsetSectors and 0x7FFFFF)
        bb.putInt(8, e.uncompressedSize)
        bb.putInt(12, e.entryFlags)
        return buf
    }

    companion object {
        const val HEADER_SIZE = 16
        const val ENTRY_SIZE = 16
        const val SECTOR_SIZE = 512

        // Little-endian representation of GTA V RPF7 magic bytes ("7FPR" -> 0x52504637, "RPF7" -> 0x37465052)
        const val MAGIC_RPF7_STD = 0x52504637
        const val MAGIC_RPF7_ALT = 0x37465052

        const val ENC_NONE = 0x00000000
        const val ENC_OPEN = 0x4E45504F // "OPEN"
        const val ENC_AES = 0x0FFFFFFF
        const val ENC_NG = 0x0FEFFFFF

        const val DIR_OFFSET_SENTINEL = 0x7FFFFF

        /**
         * Parses an RPF7 archive from bytes.
         */
        fun parse(bytes: ByteArray): Rpf7Archive {
            require(bytes.size >= HEADER_SIZE) { "File terlalu kecil untuk menjadi arsip RPF7 yang valid." }
            val header = ByteBuffer.wrap(bytes, 0, HEADER_SIZE).order(ByteOrder.LITTLE_ENDIAN)
            val magic = header.getInt(0)
            require(magic == MAGIC_RPF7_STD || magic == MAGIC_RPF7_ALT) {
                "Format file bukan GTA V RPF7 yang valid (header magic tidak dikenali)."
            }

            val entryCount = header.getInt(4)
            val namesLength = header.getInt(8)
            val encryptionType = header.getInt(12)

            val encLabel = when (encryptionType) {
                ENC_NONE -> "NONE (Terbuka)"
                ENC_OPEN -> "OPEN (Tanpa Enkripsi)"
                ENC_AES -> "AES-256 (Terenkripsi)"
                ENC_NG -> "NG / Rockstar (Terenkripsi)"
                else -> "0x${encryptionType.toUInt().toString(16).uppercase()}"
            }

            val isEditable = (encryptionType == ENC_OPEN || encryptionType == ENC_NONE)
            if (!isEditable) {
                return Rpf7Archive(
                    sourceBytes = bytes,
                    encryptionType = encryptionType,
                    encryptionLabel = encLabel,
                    isEditable = false,
                    headerMagic = magic,
                    entries = mutableListOf(),
                    namesBytes = ByteArray(0),
                    dataStartOffset = 0,
                    fileEntries = emptyList(),
                )
            }

            require(entryCount in 1..200_000) { "Jumlah entri RPF tidak valid: $entryCount" }
            val tocEnd = HEADER_SIZE + entryCount * ENTRY_SIZE
            require(namesLength >= 0 && tocEnd + namesLength <= bytes.size) {
                "Struktur tabel nama / TOC RPF rusak atau terpotong."
            }

            val namesBytes = bytes.copyOfRange(tocEnd, tocEnd + namesLength)
            val entries = ArrayList<RpfRawEntry>(entryCount)

            for (i in 0 until entryCount) {
                val off = HEADER_SIZE + i * ENTRY_SIZE
                val raw = bytes.copyOfRange(off, off + ENTRY_SIZE)
                val bb = ByteBuffer.wrap(raw).order(ByteOrder.LITTLE_ENDIAN)
                val nameOffset = bb.getShort(0).toInt() and 0xFFFF
                val name = readCString(namesBytes, nameOffset)
                val offsetField = readU24(raw, 5)
                val isDir = offsetField == DIR_OFFSET_SENTINEL
                val isRes = !isDir && (offsetField and 0x800000) != 0

                if (isDir) {
                    entries.add(
                        RpfRawEntry(
                            index = i,
                            isDirectory = true,
                            isResource = false,
                            nameOffset = nameOffset,
                            name = name,
                            rawBytes = raw,
                            dirStartIndex = bb.getInt(8),
                            dirCount = bb.getInt(12),
                        ),
                    )
                } else {
                    val fileSize = readU24(raw, 2)
                    val fileOffset = offsetField and 0x7FFFFF
                    val uncompressedSize = bb.getInt(8)
                    val flags = bb.getInt(12)
                    entries.add(
                        RpfRawEntry(
                            index = i,
                            isDirectory = false,
                            isResource = isRes,
                            nameOffset = nameOffset,
                            name = name,
                            rawBytes = raw,
                            fileSize = fileSize,
                            fileOffsetSectors = fileOffset,
                            uncompressedSize = uncompressedSize,
                            entryFlags = flags,
                        ),
                    )
                }
            }

            val minHeaderSectorEnd = alignToSector(tocEnd + namesLength)
            val firstDataByte = entries
                .filter { !it.isDirectory && it.fileOffsetSectors > 0 }
                .minOfOrNull { it.fileOffsetSectors * SECTOR_SIZE }
                ?: minHeaderSectorEnd

            val fileItems = mutableListOf<RpfFileItem>()
            fun walkDir(entryIdx: Int, parentPath: String) {
                val dir = entries.getOrNull(entryIdx) ?: return
                val start = dir.dirStartIndex
                val end = (start + dir.dirCount).coerceAtMost(entries.size)
                for (childIdx in start until end) {
                    val child = entries[childIdx]
                    val fullPath = if (parentPath.isEmpty()) child.name else "$parentPath/${child.name}"
                    if (child.isDirectory) {
                        walkDir(childIdx, fullPath)
                    } else if (!child.isResource) {
                        val low = child.name.lowercase()
                        val isXmlLike = low.endsWith(".xml") || low.endsWith(".meta") ||
                            "timecycle" in low || low.startsWith("w_")
                        val displaySize = if (child.uncompressedSize > 0) child.uncompressedSize else child.fileSize
                        fileItems.add(
                            RpfFileItem(
                                entryIndex = child.index,
                                path = fullPath,
                                name = child.name,
                                uncompressedSize = displaySize,
                                compressedSize = child.fileSize,
                                isCompressed = child.fileSize > 0,
                                isEncrypted = child.entryFlags != 0,
                                isXmlLike = isXmlLike,
                            ),
                        )
                    }
                }
            }
            walkDir(0, "")

            // Sort XML/timecycle entries first for instant access
            val sortedItems = fileItems.sortedWith(
                compareByDescending<RpfFileItem> { "timecycle" in it.name.lowercase() || it.name.lowercase().startsWith("w_") }
                    .thenByDescending { it.isXmlLike }
                    .thenBy { it.path.lowercase() },
            )

            return Rpf7Archive(
                sourceBytes = bytes,
                encryptionType = encryptionType,
                encryptionLabel = encLabel,
                isEditable = true,
                headerMagic = magic,
                entries = entries,
                namesBytes = namesBytes,
                dataStartOffset = maxOf(minHeaderSectorEnd, firstDataByte),
                fileEntries = sortedItems,
            )
        }

        /**
         * Helper for creating a valid unencrypted `OPEN` RPF7 archive (used in unit tests & validation).
         */
        fun buildOpenArchive(files: List<Triple<String, ByteArray, Boolean>>): ByteArray {
            val namesOut = ByteArrayOutputStream()
            val nameOffsets = mutableMapOf<String, Int>()
            fun intern(s: String): Int {
                return nameOffsets.getOrPut(s) {
                    val off = namesOut.size()
                    namesOut.write(s.toByteArray(Charsets.US_ASCII))
                    namesOut.write(0)
                    off
                }
            }
            val rootNameOff = intern("")
            val entryCount = 1 + files.size
            val storedList = files.map { (name, bytes, compress) ->
                val stored = if (compress) deflateRaw(bytes) else bytes
                Triple(Triple(intern(name), bytes.size, compress), stored, name)
            }
            val namesBytes = namesOut.toByteArray()
            val tocEnd = HEADER_SIZE + entryCount * ENTRY_SIZE + namesBytes.size
            val dataStart = alignToSector(tocEnd)
            var currentSector = dataStart / SECTOR_SIZE

            val dataOut = ByteArrayOutputStream()
            val entryBufs = mutableListOf<ByteArray>()

            // Root directory entry
            val root = ByteArray(ENTRY_SIZE)
            ByteBuffer.wrap(root).order(ByteOrder.LITTLE_ENDIAN).apply {
                putShort(0, rootNameOff.toShort())
                writeU24(root, 5, DIR_OFFSET_SENTINEL)
                putInt(8, 1)
                putInt(12, files.size)
            }
            entryBufs.add(root)

            for ((meta, stored, _) in storedList) {
                val (nOff, rawSize, compress) = meta
                val e = ByteArray(ENTRY_SIZE)
                ByteBuffer.wrap(e).order(ByteOrder.LITTLE_ENDIAN).apply {
                    putShort(0, nOff.toShort())
                    writeU24(e, 2, if (compress) stored.size else 0)
                    writeU24(e, 5, currentSector)
                    putInt(8, rawSize)
                    putInt(12, 0)
                }
                entryBufs.add(e)
                dataOut.write(stored)
                val pad = sectorPadding(stored.size)
                if (pad > 0) dataOut.write(ByteArray(pad))
                currentSector += (stored.size + pad) / SECTOR_SIZE
            }

            val out = ByteArrayOutputStream()
            val header = ByteBuffer.allocate(HEADER_SIZE).order(ByteOrder.LITTLE_ENDIAN)
            header.putInt(MAGIC_RPF7_STD)
            header.putInt(entryCount)
            header.putInt(namesBytes.size)
            header.putInt(ENC_OPEN)
            out.write(header.array())
            entryBufs.forEach { out.write(it) }
            out.write(namesBytes)
            val gap = dataStart - tocEnd
            if (gap > 0) out.write(ByteArray(gap))
            out.write(dataOut.toByteArray())
            return out.toByteArray()
        }

        private fun readU24(buf: ByteArray, offset: Int): Int {
            return (buf[offset].toInt() and 0xFF) or
                ((buf[offset + 1].toInt() and 0xFF) shl 8) or
                ((buf[offset + 2].toInt() and 0xFF) shl 16)
        }

        private fun writeU24(buf: ByteArray, offset: Int, value: Int) {
            buf[offset] = (value and 0xFF).toByte()
            buf[offset + 1] = ((value shr 8) and 0xFF).toByte()
            buf[offset + 2] = ((value shr 16) and 0xFF).toByte()
        }

        private fun readCString(names: ByteArray, offset: Int): String {
            if (offset !in names.indices) return ""
            var end = offset
            while (end < names.size && names[end].toInt() != 0) end++
            return String(names, offset, end - offset, Charsets.US_ASCII)
        }

        private fun alignToSector(size: Int): Int {
            val rem = size % SECTOR_SIZE
            return if (rem == 0) size else size + (SECTOR_SIZE - rem)
        }

        private fun sectorPadding(size: Int): Int {
            val rem = size % SECTOR_SIZE
            return if (rem == 0) 0 else SECTOR_SIZE - rem
        }

        private fun inflateRawDeflate(data: ByteArray, expectedSize: Int): ByteArray {
            val inflater = Inflater(true)
            return try {
                inflater.setInput(data)
                val out = ByteArrayOutputStream(expectedSize.coerceAtLeast(1024))
                val buf = ByteArray(8192)
                while (!inflater.finished()) {
                    val count = inflater.inflate(buf)
                    if (count == 0) {
                        if (inflater.needsInput() || inflater.needsDictionary()) break
                    }
                    out.write(buf, 0, count)
                }
                out.toByteArray()
            } finally {
                inflater.end()
            }
        }

        private fun deflateRaw(data: ByteArray): ByteArray {
            val deflater = Deflater(Deflater.DEFAULT_COMPRESSION, true)
            return try {
                deflater.setInput(data)
                deflater.finish()
                val out = ByteArrayOutputStream(data.size)
                val buf = ByteArray(8192)
                while (!deflater.finished()) {
                    val count = deflater.deflate(buf)
                    out.write(buf, 0, count)
                }
                out.toByteArray()
            } finally {
                deflater.end()
            }
        }
    }
}
