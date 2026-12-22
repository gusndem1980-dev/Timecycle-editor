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
    fun lerpScene_smoothlyBlendsBeforeAndAfter() {
        val xml = TimecycleTemplates.defaultTemplate.xmlContent.toByteArray(Charsets.UTF_8)
        val engine = XmlTimecycleEngine(xml)
        val fog = engine.snapshotParameters().first { it.tagName == "fog_density" }
        engine.applyBatchOperation(listOf(fog.id), setOf(8), BatchOpType.SET, 0.90)

        val before = engine.samplePreviewScene(19f, useOriginal = true)
        val after = engine.samplePreviewScene(19f, useOriginal = false)
        val mid = ColorMath.lerpScene(before, after, 0.5f)
        assertTrue(mid.fogDensity > before.fogDensity)
        assertTrue(mid.fogDensity < after.fogDensity)
    }

    @Test
    fun rpf7OpenArchive_roundTripEditCompressedAndPreservesNeighbor() {
        val nveXml = TimecycleTemplates.all.first { it.id == "nve_style" }.xmlContent.toByteArray(Charsets.UTF_8)
        val quantXml = TimecycleTemplates.all.first { it.id == "quantv_style" }.xmlContent.toByteArray(Charsets.UTF_8)
        val neighborBytes = "GTA5_MOD_NEIGHBOR_CONTENT_123456".toByteArray(Charsets.UTF_8)
        val archiveBytes = Rpf7Archive.buildOpenArchive(
            listOf(
                Triple("w_extrasunny.xml", nveXml, true),
                Triple("timecycle_mods_1.xml", quantXml, false),
                Triple("readme.txt", neighborBytes, false),
            ),
        )
        val rpf = Rpf7Archive.parse(archiveBytes)
        assertTrue(rpf.isEditable)
        val xmlEntry = rpf.fileEntries.first { it.name == "w_extrasunny.xml" }
        val extracted = rpf.readFileBytes(xmlEntry.entryIndex)
        assertArrayEquals(nveXml, extracted)

        val editor = XmlTimecycleEngine(extracted)
        val fog = editor.snapshotParameters().first { it.tagName == "fog_density" }
        editor.applyBatchOperation(listOf(fog.id), setOf(5), BatchOpType.SET, 0.77)
        val rebuiltBytes = rpf.replaceFileAndRebuild(xmlEntry.entryIndex, editor.exportBytes())
        val reparsed = Rpf7Archive.parse(rebuiltBytes)
        val editedBack = reparsed.readFileBytes(reparsed.fileEntries.first { it.name == "w_extrasunny.xml" }.entryIndex)
        val verifyEditor = XmlTimecycleEngine(editedBack)
        assertEquals(0.77, verifyEditor.snapshotParameters().first { it.tagName == "fog_density" }.numericAt(5)!!, 0.01)
        assertArrayEquals(neighborBytes, reparsed.readFileBytes(reparsed.fileEntries.first { it.name == "readme.txt" }.entryIndex))
    }

    @Test
    fun batchMultiply_andAtomicUndoRedo_workCorrectly() {
        val xml = TimecycleTemplates.defaultTemplate.xmlContent.toByteArray(Charsets.UTF_8)
        val engine = XmlTimecycleEngine(xml)
        val zenithR = engine.snapshotParameters().first { it.tagName == "sky_zenith_col_r" }
        val beforeR = zenithR.numericAt(8)!!
        assertEquals(1, engine.applyBatchOperation(listOf(zenithR.id), setOf(8), BatchOpType.MULTIPLY, 1.5))
        assertEquals(beforeR * 1.5, engine.parameterById(zenithR.id)!!.numericAt(8)!!, 0.02)
        assertNotNull(engine.undo())
        assertEquals(beforeR, engine.parameterById(zenithR.id)!!.numericAt(8)!!, 0.001)
        assertNotNull(engine.redo())
        assertEquals(1, engine.modifiedCount())
    }

    @Test
    fun previewScene_samplesAcrossAllHoursSmoothly() {
        val xml = TimecycleTemplates.defaultTemplate.xmlContent.toByteArray(Charsets.UTF_8)
        val engine = XmlTimecycleEngine(xml)
        val noon = engine.samplePreviewScene(12f)
        val midnight = engine.samplePreviewScene(0f)
        assertFalse(noon.zenithColor == midnight.zenithColor)
        assertEquals("12:00", GtaTimeSlots.formatHour(12f))
    }
}
