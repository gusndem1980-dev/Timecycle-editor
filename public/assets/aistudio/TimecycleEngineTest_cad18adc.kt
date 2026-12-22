package com.example

import com.example.core.BatchOpType
import com.example.core.ColorMath
import com.example.core.GtaTimeSlots
import com.example.core.Rpf7Archive
import com.example.core.TimecycleTemplates
import com.example.core.XmlTimecycleEngine
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TimecycleEngineTest {

    @Test
    fun parseTemplate_detectsParametersAndRgbTriplets() {
        val xml = TimecycleTemplates.defaultTemplate.xmlContent.toByteArray(Charsets.UTF_8)
        val engine = XmlTimecycleEngine(xml)

        assertEquals("timecycle_keyframe_data", engine.rootTagName)
        assertTrue(engine.totalParameterCount() >= 30)

        val colors = engine.snapshotColorGroups()
        assertTrue(colors.any { it.baseName == "sky_zenith_col" })
        assertTrue(colors.any { it.baseName == "sky_horizon_col" })
        assertTrue(colors.any { it.baseName == "fog_col" })
    }

    @Test
    fun allForumInspiredPresets_parseCleanly() {
        assertTrue(TimecycleTemplates.all.size >= 8)
        val ids = TimecycleTemplates.all.map { it.id }.toSet()
        assertTrue("nve_style" in ids)
        assertTrue("quantv_style" in ids)
        assertTrue("chromatic" in ids)
        assertTrue("enhanced_visualv" in ids)
        assertTrue("realistic_redux" in ids)

        for (tpl in TimecycleTemplates.all) {
            val eng = XmlTimecycleEngine(tpl.xmlContent.toByteArray(Charsets.UTF_8))
            assertTrue("Preset ${tpl.id} must have >= 30 params", eng.totalParameterCount() >= 30)
            assertTrue("Preset ${tpl.id} must have RGB groups", eng.snapshotColorGroups().size >= 8)
        }
    }

    @Test
    fun placeholderTemplate_isPreservedAndCannotBeIntroduced() {
        val xml = TimecycleTemplates.defaultTemplate.xmlContent.toByteArray(Charsets.UTF_8)
        val engine = XmlTimecycleEngine(xml)
        val tplParam = engine.snapshotParameters().first { it.tagName == "reflection_tweak_template" }
        assertTrue(tplParam.hasPlaceholder)

        val tokens = tplParam.tokens.toMutableList()
        tokens[4] = "0.88"
        assertTrue(engine.editParameterRaw(tplParam.id, tokens.joinToString(" ")))

        tokens[4] = "P.PPPP"
        var threw = false
        try {
            engine.editParameterRaw(tplParam.id, tokens.joinToString(" "))
        } catch (_: IllegalArgumentException) {
            threw = true
        }
        assertTrue(threw)
    }

    @Test
    fun batchMultiply_andAtomicUndoRedo_workCorrectly() {
        val xml = TimecycleTemplates.defaultTemplate.xmlContent.toByteArray(Charsets.UTF_8)
        val engine = XmlTimecycleEngine(xml)
        val zenithR = engine.snapshotParameters().first { it.tagName == "sky_zenith_col_r" }
        val zenithG = engine.snapshotParameters().first { it.tagName == "sky_zenith_col_g" }
        val beforeR = zenithR.numericAt(8)!!
        val beforeG = zenithG.numericAt(8)!!

        val changed = engine.applyBatchOperation(
            targetIds = listOf(zenithR.id, zenithG.id),
            slotIndices = setOf(8),
            opType = BatchOpType.MULTIPLY,
            numericArg = 1.5,
        )
        assertEquals(2, changed)
        assertEquals(beforeR * 1.5, engine.parameterById(zenithR.id)!!.numericAt(8)!!, 0.02)
        assertEquals(beforeG * 1.5, engine.parameterById(zenithG.id)!!.numericAt(8)!!, 0.02)

        assertNotNull(engine.undo())
        assertEquals(beforeR, engine.parameterById(zenithR.id)!!.numericAt(8)!!, 0.001)
        assertEquals(beforeG, engine.parameterById(zenithG.id)!!.numericAt(8)!!, 0.001)
        assertEquals(0, engine.modifiedCount())

        assertNotNull(engine.redo())
        assertEquals(2, engine.modifiedCount())
    }

    @Test
    fun rpf7OpenArchive_roundTripEditCompressedAndPreservesNeighbor() {
        val nveXml = TimecycleTemplates.all.first { it.id == "nve_style" }.xmlContent.toByteArray(Charsets.UTF_8)
        val quantXml = TimecycleTemplates.all.first { it.id == "quantv_style" }.xmlContent.toByteArray(Charsets.UTF_8)
        val neighborBytes = "GTA5_MOD_NEIGHBOR_CONTENT_123456".toByteArray(Charsets.UTF_8)

        val archiveBytes = Rpf7Archive.buildOpenArchive(
            listOf(
                Triple("w_extrasunny.xml", nveXml, true),       // Deflate compressed
                Triple("timecycle_mods_1.xml", quantXml, false), // Uncompressed
                Triple("readme.txt", neighborBytes, false),
            ),
        )

        val rpf = Rpf7Archive.parse(archiveBytes)
        assertTrue(rpf.isEditable)
        assertEquals(3, rpf.fileEntries.size)

        val xmlEntry = rpf.fileEntries.first { it.name == "w_extrasunny.xml" }
        assertTrue(xmlEntry.isCompressed)
        val extracted = rpf.readFileBytes(xmlEntry.entryIndex)
        assertArrayEquals(nveXml, extracted)

        // Edit the extracted XML via XmlTimecycleEngine
        val editor = XmlTimecycleEngine(extracted)
        val fog = editor.snapshotParameters().first { it.tagName == "fog_density" }
        editor.applyBatchOperation(listOf(fog.id), setOf(5), BatchOpType.SET, 0.77)
        val modifiedXml = editor.exportBytes()

        // Rebuild RPF7 in-place and re-parse from scratch
        val rebuiltBytes = rpf.replaceFileAndRebuild(xmlEntry.entryIndex, modifiedXml)
        val reparsed = Rpf7Archive.parse(rebuiltBytes)
        assertTrue(reparsed.isEditable)

        val editedBack = reparsed.readFileBytes(reparsed.fileEntries.first { it.name == "w_extrasunny.xml" }.entryIndex)
        val verifyEditor = XmlTimecycleEngine(editedBack)
        assertEquals(0.77, verifyEditor.snapshotParameters().first { it.tagName == "fog_density" }.numericAt(5)!!, 0.01)

        // Untouched neighbor file must remain byte-for-byte identical
        val neighborBack = reparsed.readFileBytes(reparsed.fileEntries.first { it.name == "readme.txt" }.entryIndex)
        assertArrayEquals(neighborBytes, neighborBack)
    }

    @Test
    fun colorMath_hexAndHsvRoundTrip() {
        val (r, g, b) = ColorMath.parseHex("#FFB347")!!
        val hsv = ColorMath.rgbToHsv(r, g, b)
        val (r2, g2, b2) = ColorMath.hsvToRgb(hsv[0], hsv[1], hsv[2])
        assertEquals("#FFB347", ColorMath.rgbToHex(r2, g2, b2))
    }

    @Test
    fun previewScene_samplesAcrossAllHoursSmoothly() {
        val xml = TimecycleTemplates.defaultTemplate.xmlContent.toByteArray(Charsets.UTF_8)
        val engine = XmlTimecycleEngine(xml)
        val noon = engine.samplePreviewScene(12f)
        val midnight = engine.samplePreviewScene(0f)
        assertFalse(noon.zenithColor == midnight.zenithColor)
        assertEquals("12:00", GtaTimeSlots.formatHour(12f))
        assertEquals(5, GtaTimeSlots.nearestSlotIndex(12.2f))
    }
}
