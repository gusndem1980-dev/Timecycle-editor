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
    fun validateExport_rejectsChangesToNonParameterTextAndComments() {
        val original = """
            <!-- original header -->
            <timecycle_modifier_data version="1.000000">
                <modifier name="test" numMods="2" userFlags="0">
                    <fog_density>1.000 0.750</fog_density>
                    <author>Rockstar</author>
                    <!-- preserve this comment -->
                </modifier>
            </timecycle_modifier_data>
        """.trimIndent().toByteArray(Charsets.UTF_8)
        val engine = XmlTimecycleEngine(original)
        val id = engine.snapshotParameters().first { it.tagName == "fog_density" }.id
        assertTrue(engine.editParameterRaw(id, "2.000 0.750"))
        val exported = engine.exportValidatedBytes()
        XmlTimecycleEngine.validateExport(original, exported)

        val changedMetadata = exported.toString(Charsets.UTF_8)
            .replace("<author>Rockstar</author>", "<author>Changed</author>")
            .toByteArray(Charsets.UTF_8)
        assertTrue(
            "Non-parameter metadata text must remain unchanged",
            runCatching { XmlTimecycleEngine.validateExport(original, changedMetadata) }.isFailure,
        )

        val changedComment = exported.toString(Charsets.UTF_8)
            .replace("preserve this comment", "comment was changed")
            .toByteArray(Charsets.UTF_8)
        assertTrue(
            "XML comments must remain unchanged",
            runCatching { XmlTimecycleEngine.validateExport(original, changedComment) }.isFailure,
        )
    }

    @Test
    fun zipWriter_rejectsUnsafeOrNonCanonicalEntryNames() {
        val invalidNames = listOf(
            "../a.xml",
            "/a.xml",
            "C:/a.xml",
            "mods\\\\a.xml",
            "mods//a.xml",
            "mods/./a.xml",
            "mods/../a.xml",
            "mods/\u0000a.xml",
        )
        for (name in invalidNames) {
            assertTrue(
                "Unsafe ZIP entry should be rejected: $name",
                runCatching {
                    com.example.core.GlobalBatch.write(mapOf(name to "<root/>".toByteArray()), java.io.ByteArrayOutputStream())
                }.isFailure,
            )
        }
        val tooMany = (0..1000).associate { "mods/$it.xml" to byteArrayOf() }
        assertTrue(
            runCatching {
                com.example.core.GlobalBatch.write(tooMany, java.io.ByteArrayOutputStream())
            }.isFailure,
        )
    }

    @Test
    fun zipReader_rejectsDuplicatePathsAfterSeparatorNormalization() {
        val output = java.io.ByteArrayOutputStream()
        java.util.zip.ZipOutputStream(output).use { zip ->
            listOf("mods\\\\a.xml", "mods/a.xml").forEachIndexed { index, name ->
                zip.putNextEntry(java.util.zip.ZipEntry(name))
                zip.write("<root>$index</root>".toByteArray())
                zip.closeEntry()
            }
        }
        assertTrue(
            runCatching { com.example.core.GlobalBatch.read(output.toByteArray().inputStream()) }.isFailure,
        )
    }

    @Test
    fun zipReader_rejectsArchivesWithTooManyEntries() {
        val output = java.io.ByteArrayOutputStream()
        java.util.zip.ZipOutputStream(output).use { zip ->
            repeat(1001) { index ->
                zip.putNextEntry(java.util.zip.ZipEntry("file_$index.xml"))
                zip.write(byteArrayOf())
                zip.closeEntry()
            }
        }
        assertTrue(
            runCatching { com.example.core.GlobalBatch.read(output.toByteArray().inputStream()) }.isFailure,
        )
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
        // Build raw ZIP fixtures directly so malformed paths can reach the reader.
        fun archive(name: String): ByteArray {
            val out = java.io.ByteArrayOutputStream()
            java.util.zip.ZipOutputStream(out).use { zip ->
                zip.putNextEntry(java.util.zip.ZipEntry(name))
                zip.write("<root/>".toByteArray())
                zip.closeEntry()
            }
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

    @Test
    fun secureXmlFactory_rejectsDoctypeAndExternalEntities() {
        val factory = com.example.core.secureTimecycleDocumentBuilderFactory()
        assertTrue(factory.getFeature(javax.xml.XMLConstants.FEATURE_SECURE_PROCESSING))
        assertTrue(factory.getFeature("http://apache.org/xml/features/disallow-doctype-decl"))
        assertFalse(factory.getFeature("http://xml.org/sax/features/external-general-entities"))
        assertFalse(factory.getFeature("http://xml.org/sax/features/external-parameter-entities"))
        assertFalse(factory.isXIncludeAware)
        assertFalse(factory.isExpandEntityReferences)

        val malicious = "<!DOCTYPE root [<!ENTITY x SYSTEM \"file:///etc/passwd\">]><root>&x;</root>"
            .toByteArray(Charsets.UTF_8)
        assertTrue(runCatching {
            factory.newDocumentBuilder().parse(malicious.inputStream())
        }.isFailure)
    }
}
