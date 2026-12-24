package com.example

import com.example.core.XmlTimecycleEngine
import org.junit.Assert.*
import org.junit.Test

class ExportIntegrityTest {
    @Test
    fun roundTrip_rejectsStaleAndUnexpectedValues() {
        val original = """
            <timecycle_modifier_data version="1.000000">
                <modifier name="test" numMods="2" userFlags="0">
                    <fog_density>1.000 0.750</fog_density>
                    <postfx_exposure>0.200 1.000</postfx_exposure>
                </modifier>
            </timecycle_modifier_data>
        """.trimIndent().toByteArray(Charsets.UTF_8)
        val engine = XmlTimecycleEngine(original)
        val id = engine.snapshotParameters().first { it.tagName == "fog_density" }.id
        assertTrue(engine.editParameterRaw(id, "2.000 0.750"))
        val expected = engine.snapshotParameters().associate { it.id to it.tokens }
        val exported = engine.exportValidatedBytes()
        XmlTimecycleEngine.validateExport(original, exported, expected)
        val altered = exported.toString(Charsets.UTF_8)
            .replace("2.000 0.750", "2.000 0.500").toByteArray(Charsets.UTF_8)
        assertFalse(exported.contentEquals(altered))
        for (invalid in listOf(original, altered)) {
            assertTrue(runCatching {
                XmlTimecycleEngine.validateExport(original, invalid, expected)
            }.exceptionOrNull() is IllegalArgumentException)
        }
        assertNotNull(engine.undo())
        engine.exportValidatedBytes()
        assertNotNull(engine.redo())
        assertArrayEquals(exported, engine.exportValidatedBytes())
    }

    @Test
    fun archiveIntegrity_rejectsMissingExtraAndAlteredEntries() {
        val expected = linkedMapOf(
            "mods/a.xml" to "<root/>".toByteArray(),
            "assets/data.bin" to ByteArray(20000) { (it % 251).toByte() },
            "empty.txt" to byteArrayOf()
        )
        fun archive(files: Map<String, ByteArray>): ByteArray {
            val out = java.io.ByteArrayOutputStream()
            com.example.core.GlobalBatch.write(files, out)
            return out.toByteArray()
        }
        com.example.core.GlobalBatch.validateArchive(expected, archive(expected).inputStream())
        val variants = listOf(
            expected - "empty.txt",
            expected + ("extra.txt" to byteArrayOf(1)),
            expected + ("assets/data.bin" to expected.getValue("assets/data.bin").copyOf().apply { this[8192] = 0 }),
            expected + ("assets/data.bin" to byteArrayOf(1)),
            expected + ("empty.txt" to byteArrayOf(1))
        )
        for (variant in variants) {
            assertTrue(runCatching {
                com.example.core.GlobalBatch.validateArchive(expected, archive(variant).inputStream())
            }.isFailure)
        }
        val duplicate = archive(expected + ("mods/b.xml" to "<root/>".toByteArray()))
        val marker = "mods/b.xml".toByteArray()
        for (i in 0..duplicate.size - marker.size) {
            if (marker.indices.all { duplicate[i + it] == marker[it] }) duplicate[i + 5] = 'a'.code.toByte()
        }
        assertTrue(runCatching {
            com.example.core.GlobalBatch.validateArchive(expected, duplicate.inputStream())
        }.isFailure)
    }

    @Test
    fun untouchedProtection_rejectsChangesOutsideEditableTargets() {
        val original = linkedMapOf(
            "mods/a.xml" to "<root/>".toByteArray(),
            "mods/b.xml" to "<root/>".toByteArray(),
            "metadata.xml" to "<metadata/>".toByteArray(),
            "data.bin" to byteArrayOf(0, 1, 2, -1)
        )
        val editable = setOf("mods/a.xml")
        val current = original + ("mods/a.xml" to "<root>2</root>".toByteArray())
        com.example.core.GlobalBatch.validateUntouched(original, current, editable)
        for (variant in listOf(
            current - "data.bin",
            current + ("extra.txt" to byteArrayOf()),
            current + ("data.bin" to byteArrayOf(0, 1, 3, -1)),
            current + ("metadata.xml" to "<metadata>changed</metadata>".toByteArray()),
            current + ("mods/b.xml" to "<root>3</root>".toByteArray())
        )) {
            assertTrue(runCatching {
                com.example.core.GlobalBatch.validateUntouched(original, variant, editable)
            }.isFailure)
        }
    }

    @Test
    fun corruptedInputs_rejectMalformedXmlAndUnsafeZipEntries() {
        val invalidXml = listOf(
            "<timecycle_modifier_data><modifier>".toByteArray(),
            "<!DOCTYPE root [<!ENTITY x 'test'>]><root>&x;</root>".toByteArray(),
            "<root>".toByteArray() + byteArrayOf(0) + "</root>".toByteArray(),
            "<root>".toByteArray() + byteArrayOf(0xC3.toByte(), 0x28) + "</root>".toByteArray()
        )
        for (bytes in invalidXml) {
            assertTrue(runCatching { XmlTimecycleEngine(bytes) }.isFailure)
        }
        fun archive(name: String): ByteArray {
            val out = java.io.ByteArrayOutputStream()
            com.example.core.GlobalBatch.write(mapOf(name to "<root/>".toByteArray()), out)
            return out.toByteArray()
        }
        val valid = archive("mods/a.xml")
        assertEquals(setOf("mods/a.xml"), com.example.core.GlobalBatch.read(valid.inputStream()).keys)
        val invalidZip = listOf(
            archive("../a.xml"),
            archive("/a.xml"),
            archive("C:/a.xml"),
            archive("readme.txt"),
            valid.copyOf(12),
            byteArrayOf(1, 2, 3)
        )
        for (bytes in invalidZip) {
            assertTrue(runCatching {
                com.example.core.GlobalBatch.read(bytes.inputStream())
            }.isFailure)
        }
    }
}
