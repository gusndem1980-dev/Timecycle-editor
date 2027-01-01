package com.example.core

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import javax.xml.parsers.DocumentBuilderFactory

object GlobalBatch {
    data class DiffSample(
        val fileName: String,
        val tagName: String,
        val groupName: String,
        val beforeRaw: String,
        val afterRaw: String,
    )

    data class Result(
        val files: Map<String, ByteArray>,
        val changedFiles: Int,
        val changedValues: Int,
        val diffSamples: List<DiffSample> = emptyList(),
    )

    private val leaf = Regex("<([A-Za-z_][\\w.-]*)>([^<>]*)</\\1>")
    private val token = Regex("\\S+")

    private fun validate(bytes: ByteArray): String {
        val clean = XmlTimecycleEngine.checkedXmlBytes(bytes)
        return DocumentBuilderFactory.newInstance()
            .apply { isExpandEntityReferences = false }
            .newDocumentBuilder()
            .parse(ByteArrayInputStream(clean))
            .documentElement.tagName
    }

    fun read(input: InputStream): Map<String, ByteArray> {
        val out = linkedMapOf<String, ByteArray>()
        var total = 0L
        var count = 0
        ZipInputStream(input).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                require(++count <= MAX_ARCHIVE_ENTRIES) { "Terlalu banyak entri ZIP" }
                val normalizedName = validateEntryName(entry.name, entry.isDirectory)
                val skipMetadata = entry.isDirectory ||
                    normalizedName.startsWith("__MACOSX/") ||
                    normalizedName.endsWith(".DS_Store")
                val buffer = ByteArray(8192)
                if (skipMetadata) {
                    while (true) {
                        val n = zip.read(buffer)
                        if (n < 0) break
                        total += n
                        require(total <= MAX_ARCHIVE_BYTES) { "ZIP terlalu besar setelah ekstraksi" }
                    }
                } else {
                    val bytes = ByteArrayOutputStream()
                    while (true) {
                        val n = zip.read(buffer)
                        if (n < 0) break
                        total += n
                        require(total <= MAX_ARCHIVE_BYTES) { "ZIP terlalu besar setelah ekstraksi" }
                        bytes.write(buffer, 0, n)
                    }
                    require(!out.containsKey(normalizedName)) { "Entri ZIP duplikat: $normalizedName" }
                    out[normalizedName] = bytes.toByteArray()
                }
                zip.closeEntry()
            }
        }
        require(out.keys.any { it.endsWith(".xml", true) }) { "Tidak ada file XML di dalam arsip ZIP" }
        return out
    }

    fun detectKind(bytes: ByteArray): TargetFileCatalog.TargetKind? = runCatching {
        when (validate(bytes)) {
            "timecycle_keyframe_data" -> TargetFileCatalog.TargetKind.WEATHER
            "timecycle_modifier_data" -> TargetFileCatalog.TargetKind.MODIFIER
            else -> null
        }
    }.getOrNull()

    fun apply(
        files: Map<String, ByteArray>,
        names: Set<String>,
        tags: Set<String>,
        scope: String,
        group: String,
        slot: Int?,
        op: String,
        value: Double,
        upper: Double,
    ): Result {
        require(tags.isNotEmpty() && value.isFinite() && upper.isFinite()) { "Nama parameter atau nilai tidak valid" }
        if (op == "Clamp") require(value <= upper) { "Nilai minimum harus <= maksimum" }
        var changedFiles = 0
        var changedValues = 0
        val diffSamples = mutableListOf<DiffSample>()

        val output = files.mapValues { (name, bytes) ->
            if (name !in names || !name.endsWith(".xml", true)) return@mapValues bytes
            val root = validate(bytes)
            val weather = root == "timecycle_keyframe_data"
            val mods = root == "timecycle_modifier_data"
            if ((!weather && !mods) || (scope == "Weather" && !weather) || (scope == "Modifier" && !mods)) return@mapValues bytes

            val source = XmlTimecycleEngine.stripBom(bytes).toString(Charsets.UTF_8)
            val groupTag = if (weather) "region" else "modifier"
            val groups = Regex("<$groupTag\\b([^>]*)>([\\s\\S]*?)</$groupTag>")
            val result = groups.replace(source) { g ->
                val groupName = Regex("\\bname\\s*=\\s*[\"']([^\"']*)[\"']").find(g.groupValues[1])?.groupValues?.get(1).orEmpty()
                if (group.isNotBlank() && !groupName.equals(group, true)) {
                    g.value
                } else {
                    val body = Regex("<!--[\\s\\S]*?-->|" + leaf.pattern).replace(g.groupValues[2]) { m ->
                        val tag = m.groupValues[1]
                        val raw = m.groupValues[2]
                        val tokens = token.findAll(raw).toList()
                        // Support real GTA V quirky tags (e.g. w_extrasunny.xml chrom_aberration_coeff2 has 14 values)
                        val validCount = if (weather) tokens.size in 13..14 else tokens.size == 2
                        if (m.value.startsWith("<!--") || tag !in tags || !validCount || tokens.any { it.value.toDoubleOrNull()?.isFinite() != true }) {
                            m.value
                        } else {
                            var index = 0
                            var tagChanged = false
                            val edited = token.replace(raw) { t ->
                                val i = index++
                                val old = t.value.toDouble()
                                if ((mods && i != 0) || (slot != null && i != slot)) {
                                    t.value
                                } else {
                                    val v = when (op) {
                                        "Set" -> value
                                        "Add" -> old + value
                                        "Subtract" -> old - value
                                        "Multiply" -> old * value
                                        "Percent" -> old * (1 + value / 100)
                                        "Clamp" -> old.coerceIn(value, upper)
                                        else -> error("Operasi tidak dikenal")
                                    }
                                    require(v.isFinite()) { "Hasil perhitungan tidak finite" }
                                    if (v == old) {
                                        t.value
                                    } else {
                                        changedValues++
                                        tagChanged = true
                                        ColorMath.formatLikeToken(v, t.value)
                                    }
                                }
                            }
                            if (tagChanged && diffSamples.size < 40) {
                                diffSamples.add(
                                    DiffSample(
                                        fileName = TargetFileCatalog.baseName(name),
                                        tagName = tag,
                                        groupName = groupName,
                                        beforeRaw = raw.trim().replace(Regex("\\s+"), " "),
                                        afterRaw = edited.trim().replace(Regex("\\s+"), " "),
                                    ),
                                )
                            }
                            "<$tag>$edited</$tag>"
                        }
                    }
                    g.value.replaceRange(
                        g.groups[2]!!.range.first - g.range.first,
                        g.groups[2]!!.range.last - g.range.first + 1,
                        body,
                    )
                }
            }
            if (result == source) {
                bytes
            } else {
                val b = result.toByteArray(Charsets.UTF_8)
                validate(b)
                changedFiles++
                b
            }
        }
        return Result(output, changedFiles, changedValues, diffSamples)
    }

    /**
     * Non-destructively apply a PresetGradingEngine profile across selected Weather and/or Modifier XMLs.
     * Always grades from [originalFiles] so switching presets never compounds values!
     */
    fun applyPreset(
        currentFiles: Map<String, ByteArray>,
        originalFiles: Map<String, ByteArray>,
        names: Set<String>,
        profile: PresetGradingEngine.GradeProfile,
        includeWeather: Boolean,
        includeModifiers: Boolean,
        region: String? = null,
    ): Result {
        var changedFiles = 0
        var changedValues = 0
        val diffSamples = mutableListOf<DiffSample>()

        val output = currentFiles.mapValues { (name, bytes) ->
            if (name !in names || !name.endsWith(".xml", true)) return@mapValues bytes
            val baseBytes = originalFiles[name] ?: bytes
            val root = runCatching { validate(baseBytes) }.getOrNull() ?: return@mapValues bytes
            val isWeather = root == "timecycle_keyframe_data"
            val isMod = root == "timecycle_modifier_data"
            if ((!isWeather && !isMod) || (isWeather && !includeWeather) || (isMod && !includeModifiers)) {
                return@mapValues bytes
            }
            val engine = XmlTimecycleEngine(baseBytes)
            if (!baseBytes.contentEquals(bytes)) {
                val current = XmlTimecycleEngine(bytes).snapshotParameters().associateBy { it.id }
                val restore = engine.snapshotParameters().mapNotNull { p ->
                    val c = current[p.id]
                    if (c != null && c.currentRaw != p.currentRaw) ParamEdit(p.id, p.currentRaw, c.currentRaw) else null
                }
                if (restore.isNotEmpty()) engine.applyEditsAtomic("Restore current", restore)
            }
            val edits = PresetGradingEngine.computeEditsForEngine(engine, profile, region)
            if (edits.isEmpty()) return@mapValues bytes
            engine.applyEditsAtomic("Preset: ${profile.title}", edits)
            changedFiles++
            changedValues += edits.size
            for (d in engine.diffEntries()) {
                if (diffSamples.size >= 40) break
                diffSamples.add(
                    DiffSample(
                        fileName = TargetFileCatalog.baseName(name),
                        tagName = d.tagName,
                        groupName = d.group,
                        beforeRaw = d.beforeRaw,
                        afterRaw = d.afterRaw,
                    ),
                )
            }
            engine.exportBytes()
        }
        return Result(output, changedFiles, changedValues, diffSamples)
    }

    fun validateUntouched(original: Map<String, ByteArray>, current: Map<String, ByteArray>, editable: Set<String>) {
        require(original.keys == current.keys) { "Daftar file berubah." }
        for ((name, bytes) in original) {
            if (name !in editable) require(bytes.contentEquals(current.getValue(name))) {
                "File di luar target editing berubah: $name"
            }
        }
    }

    fun validateArchive(expected: Map<String, ByteArray>, input: InputStream) {
        require(expected.size <= MAX_ARCHIVE_ENTRIES) { "Terlalu banyak entri ZIP" }
        var total = 0L
        val verified = mutableSetOf<String>()
        ZipInputStream(input).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                require(!entry.isDirectory) { "Entri direktori tidak diharapkan: ${entry.name}" }
                val name = validateEntryName(entry.name)
                require(name == entry.name) { "Nama entri ZIP tidak kanonis: ${entry.name}" }
                require(verified.add(name)) { "Entri ZIP duplikat: $name" }
                val bytes = expected[name] ?: error("Entri ZIP tidak dikenal: $name")
                val buffer = ByteArray(8192)
                var offset = 0
                while (true) {
                    val n = zip.read(buffer)
                    if (n < 0) break
                    total += n
                    require(total <= MAX_ARCHIVE_BYTES) { "Arsip ZIP terlalu besar setelah ekstraksi" }
                    require(n <= bytes.size - offset) { "Ukuran entri ZIP berubah: $name" }
                    for (i in 0 until n) require(buffer[i] == bytes[offset + i]) {
                        "Isi entri ZIP berubah: $name"
                    }
                    offset += n
                }
                require(offset == bytes.size) { "Ukuran entri ZIP berubah: $name" }
                zip.closeEntry()
            }
        }
        require(verified == expected.keys) { "Daftar entri ZIP berubah." }
    }

    fun write(files: Map<String, ByteArray>, output: OutputStream) {
        require(files.size <= MAX_ARCHIVE_ENTRIES) { "Terlalu banyak entri ZIP" }
        var total = 0L
        val names = HashSet<String>()
        files.forEach { (name, bytes) ->
            val canonicalName = validateEntryName(name)
            require(canonicalName == name) { "Nama entri ZIP tidak kanonis: $name" }
            require(names.add(canonicalName)) { "Entri ZIP duplikat: $canonicalName" }
            total += bytes.size
            require(total <= MAX_ARCHIVE_BYTES) { "Arsip ZIP terlalu besar" }
        }
        ZipOutputStream(output).use { zip ->
            files.forEach { (name, bytes) ->
                zip.putNextEntry(ZipEntry(name))
                zip.write(bytes)
                zip.closeEntry()
            }
        }
    }

    private fun validateEntryName(name: String, isDirectory: Boolean = false): String {
        require(name.isNotBlank() && name.length <= MAX_ENTRY_NAME_LENGTH) {
            "Nama entri ZIP kosong atau terlalu panjang."
        }
        val normalized = name.replace('\\', '/')
        val path = if (isDirectory) normalized.removeSuffix("/") else normalized
        require(
            path.isNotBlank() &&
                !path.startsWith('/') &&
                !path.contains(':') &&
                !path.contains(0.toChar()) &&
                path.split('/').all { it.isNotEmpty() && it != "." && it != ".." },
        ) { "Path ZIP tidak aman: $name" }
        return path
    }

    private const val MAX_ARCHIVE_ENTRIES = 1000
    private const val MAX_ARCHIVE_BYTES = 96L * 1024 * 1024
    private const val MAX_ENTRY_NAME_LENGTH = 1024
}
