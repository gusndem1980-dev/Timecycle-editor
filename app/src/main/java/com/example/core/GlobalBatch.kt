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
    data class Result(val files: Map<String, ByteArray>, val changedFiles: Int, val changedValues: Int)

    private val leaf = Regex("<([A-Za-z_][\\w.-]*)>([^<>]*)</\\1>")
    private val token = Regex("\\S+")

    private fun validate(bytes: ByteArray): String {
        val s = bytes.toString(Charsets.UTF_8)
        require(!s.contains("<!DOCTYPE", true) && !s.contains("<!ENTITY", true)) { "DTD tidak diizinkan" }
        return DocumentBuilderFactory.newInstance()
            .apply { isExpandEntityReferences = false }
            .newDocumentBuilder()
            .parse(ByteArrayInputStream(bytes))
            .documentElement.tagName
    }

    fun read(input: InputStream): Map<String, ByteArray> {
        val out = linkedMapOf<String, ByteArray>()
        var total = 0L
        var count = 0
        ZipInputStream(input).use { zip ->
            while (true) {
                val e = zip.nextEntry ?: break
                require(++count <= 1000) { "Terlalu banyak entri ZIP" }
                if (!e.isDirectory) {
                    require(
                        !e.name.startsWith('/') && !e.name.contains('\\') &&
                            e.name.split('/').none { it == ".." || it == "." } && !e.name.contains(':'),
                    ) { "Path ZIP tidak aman" }
                    val b = ByteArrayOutputStream()
                    val buf = ByteArray(8192)
                    while (true) {
                        val n = zip.read(buf)
                        if (n < 0) break
                        total += n
                        require(total <= 64L * 1024 * 1024) { "ZIP terlalu besar" }
                        b.write(buf, 0, n)
                    }
                    require(out.put(e.name, b.toByteArray()) == null) { "Entri ZIP duplikat" }
                }
                zip.closeEntry()
            }
        }
        require(out.keys.any { it.endsWith(".xml", true) }) { "Tidak ada file XML di ZIP" }
        return out
    }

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
        require(tags.isNotEmpty() && value.isFinite() && upper.isFinite())
        if (op == "Clamp") require(value <= upper)
        var changedFiles = 0
        var changedValues = 0
        val output = files.mapValues { (name, bytes) ->
            if (name !in names || !name.endsWith(".xml", true)) return@mapValues bytes
            val root = validate(bytes)
            val weather = root == "timecycle_keyframe_data"
            val mods = root == "timecycle_modifier_data"
            if ((!weather && !mods) || (scope == "Weather" && !weather) || (scope == "Modifier" && !mods)) return@mapValues bytes
            val source = bytes.toString(Charsets.UTF_8)
            val groupTag = if (weather) "region" else "modifier"
            val groups = Regex("<$groupTag\\b([^>]*)>([\\s\\S]*?)</$groupTag>")
            val result = groups.replace(source) { g ->
                val groupName = Regex("\\bname\\s*=\\s*[\"']([^\"']*)[\"']").find(g.groupValues[1])?.groupValues?.get(1).orEmpty()
                if (group.isNotBlank() && !groupName.equals(group, true)) g.value else {
                    val body = Regex("<!--[\\s\\S]*?-->|" + leaf.pattern).replace(g.groupValues[2]) { m ->
                        val tag = m.groupValues[1]
                        val raw = m.groupValues[2]
                        val tokens = token.findAll(raw).toList()
                        if (m.value.startsWith("<!--") || tag !in tags || tokens.size != (if (weather) 13 else 2) || tokens.any { it.value.toDoubleOrNull()?.isFinite() != true }) {
                            m.value
                        } else {
                            var index = 0
                            val edited = token.replace(raw) { t ->
                                val i = index++
                                val old = t.value.toDouble()
                                if (slot != null && i != slot) t.value else {
                                    val v = when (op) {
                                        "Set" -> value
                                        "Add" -> old + value
                                        "Subtract" -> old - value
                                        "Multiply" -> old * value
                                        "Percent" -> old * (1 + value / 100)
                                        "Clamp" -> old.coerceIn(value, upper)
                                        else -> error("Operasi tidak dikenal")
                                    }
                                    require(v.isFinite()) { "Hasil tidak finite" }
                                    if (v == old) t.value else {
                                        changedValues++
                                        java.math.BigDecimal.valueOf(v).setScale(6, java.math.RoundingMode.HALF_UP).stripTrailingZeros().toPlainString()
                                    }
                                }
                            }
                            "<$tag>$edited</$tag>"
                        }
                    }
                    g.value.replaceRange(g.groups[2]!!.range.first - g.range.first, g.groups[2]!!.range.last - g.range.first + 1, body)
                }
            }
            if (result == source) bytes else {
                val b = result.toByteArray(Charsets.UTF_8)
                validate(b)
                changedFiles++
                b
            }
        }
        return Result(output, changedFiles, changedValues)
    }

    fun write(files: Map<String, ByteArray>, output: OutputStream) {
        ZipOutputStream(output).use { z ->
            files.forEach { (n, b) ->
                z.putNextEntry(ZipEntry(n))
                z.write(b)
                z.closeEntry()
            }
        }
    }
}
