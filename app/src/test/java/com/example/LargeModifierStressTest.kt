package com.example

import com.example.core.BatchOpType
import com.example.core.XmlTimecycleEngine
import org.junit.Assert.*
import org.junit.Test

class LargeModifierStressTest {
    @Test
    fun largeModifier_batchUndoRedoAndExport() {
        val xml = buildString {
            append("<timecycle_modifier_data version=\"1.000000\">")
            repeat(650) { group ->
                val count = if (group < 500) 31 else 30
                append("<modifier name=\"stress_$group\" numMods=\"$count\" userFlags=\"0\">")
                repeat(count) { index ->
                    append("<stress_param_$index>1.000 0.750</stress_param_$index>")
                }
                append("</modifier>")
            }
            append("</timecycle_modifier_data>")
        }
        val engine = XmlTimecycleEngine(xml.toByteArray(Charsets.UTF_8))
        assertTrue(engine.isModifierFile)
        assertEquals(20000, engine.totalParameterCount())
        val parameters = engine.snapshotParameters()
        val firstGroup = parameters.first().group
        assertEquals(31, engine.snapshotParameters(firstGroup).size)
        val ids = parameters.map { it.id }
        assertEquals(20000, engine.applyBatchOperation(ids, setOf(0, 1), BatchOpType.MULTIPLY, 2.0))
        assertTrue(engine.snapshotParameters().all {
            it.numericAt(0) == 2.0 && it.numericAt(1) == 0.75
        })
        assertNotNull(engine.undo())
        assertEquals(0, engine.modifiedCount())
        assertTrue(engine.snapshotParameters().all { it.numericAt(0) == 1.0 })
        assertNotNull(engine.redo())
        assertEquals(20000, engine.modifiedCount())
        val restored = XmlTimecycleEngine(engine.exportBytes())
        assertEquals(20000, restored.totalParameterCount())
        assertEquals(ids, restored.snapshotParameters().map { it.id })
        assertTrue(restored.snapshotParameters().all {
            it.numericAt(0) == 2.0 && it.numericAt(1) == 0.75
        })
    }

    @Test
    fun historyBudget_preservesNewestBatchesAndClearsRedoOnNewEdit() {
        val xml = buildString {
            append("<timecycle_modifier_data>")
            repeat(200) { group ->
                append("<modifier name=\"history_$group\" numMods=\"100\" userFlags=\"0\">")
                repeat(100) { index ->
                    append("<stress_param_$index>1.000 0.750</stress_param_$index>")
                }
                append("</modifier>")
            }
            append("</timecycle_modifier_data>")
        }
        val engine = XmlTimecycleEngine(xml.toByteArray(Charsets.UTF_8))
        val ids = engine.snapshotParameters().map { it.id }
        assertEquals(20000, ids.size)
        repeat(3) { index ->
            assertEquals(20000, engine.applyBatchOperation(ids, setOf(0, 1), BatchOpType.SET, (index + 2).toDouble()))
        }
        assertNotNull(engine.undo())
        assertTrue(engine.snapshotParameters().all { it.numericAt(0) == 3.0 })
        assertNotNull(engine.undo())
        assertTrue(engine.snapshotParameters().all { it.numericAt(0) == 2.0 })
        assertFalse(engine.canUndo())
        assertNotNull(engine.redo())
        assertTrue(engine.canRedo())
        assertEquals(20000, engine.applyBatchOperation(ids, setOf(0, 1), BatchOpType.SET, 5.0))
        assertFalse(engine.canRedo())
        assertTrue(engine.snapshotParameters().all { it.numericAt(0) == 5.0 && it.numericAt(1) == 0.75 })
    }

    @Test
    fun multiFileZip_preservesUnselectedFilesAndSecondaryTokens() {
        val xml = buildString {
            append("<timecycle_modifier_data>")
            repeat(250) { group ->
                append("<modifier name=\"zip_$group\" numMods=\"20\" userFlags=\"0\">")
                repeat(20) { index ->
                    append("<stress_param_$index>1.000 0.750</stress_param_$index>")
                }
                append("</modifier>")
            }
            append("</timecycle_modifier_data>")
        }.toByteArray(Charsets.UTF_8)
        val files = (1..4).associate { "mods/timecycle_mods_$it.xml" to xml } +
            ("readme.txt" to "unchanged".toByteArray())
        val zip = java.io.ByteArrayOutputStream()
        com.example.core.GlobalBatch.write(files, zip)
        val imported = com.example.core.GlobalBatch.read(zip.toByteArray().inputStream())
        val selected = files.keys.filter { it.endsWith("_1.xml") || it.endsWith("_2.xml") || it.endsWith("_3.xml") }.toSet()
        val result = com.example.core.GlobalBatch.apply(
            imported, selected, (0 until 20).map { "stress_param_$it" }.toSet(),
            "Modifier", "", null, "Multiply", 2.0, 0.0
        )
        assertEquals(3, result.changedFiles)
        assertEquals(15000, result.changedValues)
        val output = java.io.ByteArrayOutputStream()
        com.example.core.GlobalBatch.write(result.files, output)
        val restored = com.example.core.GlobalBatch.read(output.toByteArray().inputStream())
        assertEquals(files.keys, restored.keys)
        for ((name, bytes) in restored) {
            if (name in selected) {
                val engine = XmlTimecycleEngine(bytes)
                assertEquals(5000, engine.totalParameterCount())
                assertTrue(engine.snapshotParameters().all {
                    it.numericAt(0) == 2.0 && it.numericAt(1) == 0.75
                })
            } else assertArrayEquals(files.getValue(name), bytes)
        }
    }

    @Test
    fun fullTargetSet_21XmlZipRoundTripAndSelectiveEditsPreserveUntouchedFiles() {
        val files = buildMap {
            for (target in com.example.core.TargetFileCatalog.ALL_TARGETS) {
                val xml = when (target.kind) {
                    com.example.core.TargetFileCatalog.TargetKind.WEATHER -> """
                        <timecycle_keyframe_data version="1.000000">
                            <cycle name="DEFAULT">
                                <region name="EXTRASUNNY">
                                    <light_dir_mult>\${List(13) { "1.000" }.joinToString(" ")}</light_dir_mult>
                                </region>
                            </cycle>
                        </timecycle_keyframe_data>
                    """.trimIndent()
                    com.example.core.TargetFileCatalog.TargetKind.MODIFIER -> """
                        <timecycle_modifier_data version="1.000000">
                            <modifier name="test" numMods="2" userFlags="0">
                                <light_dir_mult>1.000 0.750</light_dir_mult>
                            </modifier>
                        </timecycle_modifier_data>
                    """.trimIndent()
                }
                put("timecycle/\${target.filename}", xml.toByteArray(Charsets.UTF_8))
            }
            put("timecycle/readme.txt", "Keep this non-XML file unchanged.".toByteArray())
            put("timecycle/metadata.bin", byteArrayOf(0, 1, 2, 3, -1))
        }
        val original = files.mapValues { it.value.copyOf() }
        val xmlPaths = files.keys.filter { it.endsWith(".xml", true) }
        assertEquals(21, xmlPaths.size)
        val coverage = com.example.core.TargetFileCatalog.computeCoverage(xmlPaths)
        assertTrue("All 17 Weather and 4 Modifier targets must be present", coverage.isComplete)
        assertEquals(17, coverage.weatherMatched)
        assertEquals(4, coverage.modifierMatched)

        val importedZip = java.io.ByteArrayOutputStream()
        com.example.core.GlobalBatch.write(files, importedZip)
        val imported = com.example.core.GlobalBatch.read(importedZip.toByteArray().inputStream())
        assertEquals(files.keys, imported.keys)
        for ((name, bytes) in files) assertArrayEquals("Import changed $name", bytes, imported.getValue(name))

        val selectedWeather = xmlPaths.filter {
            com.example.core.TargetFileCatalog.classifyByName(it) ==
                com.example.core.TargetFileCatalog.TargetKind.WEATHER
        }.take(2).toSet()
        val selectedModifier = xmlPaths.first {
            com.example.core.TargetFileCatalog.classifyByName(it) ==
                com.example.core.TargetFileCatalog.TargetKind.MODIFIER
        }
        val weatherResult = com.example.core.GlobalBatch.apply(
            files = imported,
            names = selectedWeather,
            tags = setOf("light_dir_mult"),
            scope = "Weather",
            group = "",
            slot = null,
            op = "Multiply",
            value = 1.5,
            upper = 0.0,
        )
        assertEquals(2, weatherResult.changedFiles)
        assertEquals(26, weatherResult.changedValues)
        val modifierResult = com.example.core.GlobalBatch.apply(
            files = weatherResult.files,
            names = setOf(selectedModifier),
            tags = setOf("light_dir_mult"),
            scope = "Modifier",
            group = "",
            slot = null,
            op = "Multiply",
            value = 2.0,
            upper = 0.0,
        )
        assertEquals(1, modifierResult.changedFiles)
        assertEquals(2, modifierResult.changedValues)

        val editable = selectedWeather + selectedModifier
        com.example.core.GlobalBatch.validateUntouched(original, modifierResult.files, editable)
        for (name in selectedWeather) {
            val engine = XmlTimecycleEngine(modifierResult.files.getValue(name))
            assertTrue(engine.snapshotParameters().single().tokens.all { it == "1.500" })
        }
        val modifierEngine = XmlTimecycleEngine(modifierResult.files.getValue(selectedModifier))
        assertEquals(listOf("2.000", "1.500"), modifierEngine.snapshotParameters().single().tokens)

        val exportedZip = java.io.ByteArrayOutputStream()
        com.example.core.GlobalBatch.write(modifierResult.files, exportedZip)
        com.example.core.GlobalBatch.validateArchive(modifierResult.files, exportedZip.toByteArray().inputStream())
        val restored = com.example.core.GlobalBatch.read(exportedZip.toByteArray().inputStream())
        assertEquals(original.keys, restored.keys)
        for ((name, bytes) in modifierResult.files) {
            assertArrayEquals("Export changed $name", bytes, restored.getValue(name))
        }
        assertTrue(com.example.core.TargetFileCatalog.computeCoverage(restored.keys).isComplete)
    }

    @Test
    fun repeatedEditing_invalidatesExportCacheAndPreservesHistory() {
        val xml = buildString {
            append("<timecycle_modifier_data>")
            repeat(50) { group ->
                append("<modifier name=\"repeat_$group\" numMods=\"20\" userFlags=\"0\">")
                repeat(20) { index ->
                    append("<stress_param_$index>1.000 0.750</stress_param_$index>")
                }
                append("</modifier>")
            }
            append("</timecycle_modifier_data>")
        }.toByteArray(Charsets.UTF_8)
        val engine = XmlTimecycleEngine(xml)
        val ids = engine.snapshotParameters().map { it.id }
        val id = ids.first()
        fun verify(expected: Double) {
            val bytes = engine.exportBytes()
            val second = engine.exportBytes()
            assertArrayEquals(bytes, second)
            bytes.fill(0)
            assertArrayEquals(second, engine.exportBytes())
            val restored = XmlTimecycleEngine(second)
            assertEquals(1000, restored.totalParameterCount())
            assertEquals(expected, restored.parameterById(id)!!.numericAt(0)!!, 0.0)
            assertTrue(restored.snapshotParameters().all { it.numericAt(1) == 0.75 })
            assertTrue(restored.snapshotParameters().filter { it.id != id }.all { it.numericAt(0) == 1.0 })
        }
        repeat(250) { index ->
            val value = index + 2
            assertTrue(engine.editParameterRaw(id, "$value.000 0.750"))
            if (index % 25 == 0) verify(value.toDouble())
        }
        verify(251.0)
        repeat(100) { assertNotNull(engine.undo()) }
        assertFalse(engine.canUndo())
        verify(151.0)
        repeat(100) { assertNotNull(engine.redo()) }
        assertFalse(engine.canRedo())
        verify(251.0)
    }

    @Test
    fun largeExport_rejectsAttributeAndElementOrderChanges() {
        val xml = buildString {
            append("<timecycle_modifier_data version=\"1.000000\">")
            repeat(500) { group ->
                append("<modifier name=\"validate_$group\" numMods=\"40\" userFlags=\"0\">")
                repeat(40) { index ->
                    append("<stress_param_$index>1.000 0.750</stress_param_$index>")
                }
                append("</modifier>")
            }
            append("</timecycle_modifier_data>")
        }.toByteArray(Charsets.UTF_8)
        val engine = XmlTimecycleEngine(xml)
        val id = engine.snapshotParameters().first().id
        assertTrue(engine.editParameterRaw(id, "2.000 0.750"))
        val exported = engine.exportValidatedBytes()
        val restored = XmlTimecycleEngine(exported)
        assertEquals(20000, restored.totalParameterCount())
        assertEquals(2.0, restored.parameterById(id)!!.numericAt(0)!!, 0.0)
        val source = exported.toString(Charsets.UTF_8)
        val variants = listOf(
            source.replaceFirst("userFlags=\"0\"", "userFlags=\"1\""),
            source.replaceFirst("numMods=\"40\"", "numMods=\"39\""),
            source.replaceFirst("version=\"1.000000\"", "version=\"2.000000\""),
            source.replaceFirst("<stress_param_0>2.000 0.750</stress_param_0><stress_param_1>1.000 0.750</stress_param_1>",
                "<stress_param_1>1.000 0.750</stress_param_1><stress_param_0>2.000 0.750</stress_param_0>")
        )
        for (variant in variants) {
            assertFalse(source == variant)
            assertTrue(runCatching {
                XmlTimecycleEngine.validateExport(xml, variant.toByteArray(Charsets.UTF_8))
            }.exceptionOrNull() is IllegalArgumentException)
        }
    }
}
