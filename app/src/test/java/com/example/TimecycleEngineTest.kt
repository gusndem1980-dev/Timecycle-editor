package com.example

import com.example.core.BatchOpType
import com.example.core.ColorMath
import com.example.core.GlobalBatch
import com.example.core.GtaTimeSlots
import com.example.core.PresetGradingEngine
import com.example.core.Rpf7Archive
import com.example.core.TargetFileCatalog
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

    @Test
    fun targetFileCatalog_recognizesAll21TargetsWithPathsAndHashes() {
        val loaded = listOf(
            "mods/timecycle_mods_1_6392a6ac.xml",
            "timecycle_mods_2.xml",
            "data\\timecycle\\timecycle_mods_3.xml",
            "timecycle_mods_4_b5beebfb.xml",
            "w_blizzard.xml",
            "weather/w_clear_3f49a945.xml",
            "w_clearing.xml",
            "w_clouds.xml",
            "w_extrasunny.xml",
            "w_foggy.xml",
            "w_halloween.xml",
            "w_neutral.xml",
            "w_overcast.xml",
            "w_rain.xml",
            "w_rainhalloween.xml",
            "w_smog.xml",
            "w_snow.xml",
            "w_snowhalloween.xml",
            "w_snowlight.xml",
            "w_thunder.xml",
            "w_xmas.xml",
            "custom_extra.xml",
        )
        val report = TargetFileCatalog.computeCoverage(loaded)
        assertEquals(17, report.weatherMatched)
        assertEquals(4, report.modifierMatched)
        assertEquals(21, report.totalMatched)
        assertTrue(report.isComplete)
        assertTrue(report.missingFiles.isEmpty())
        assertEquals(listOf("custom_extra.xml"), report.extraFiles)
    }

    @Test
    fun presetGradingEngine_weatherXml_isNonDestructiveAndIdempotent() {
        val realLikeWeather = """
            <?xml version="1.0" encoding="UTF-8"?>
            <!-- Modified by Reference Author -->
            <timecycle_keyframe_data version="1.000000">
              <cycle name="EXTRASUNNY" regions="2">
                <region name="GLOBAL">
                  <sky_zenith_col_r>0.1000 0.1200 0.1500 0.2000 0.3000 0.4000 0.4500 0.4200 0.3500 0.2500 0.1800 0.1400 0.1100</sky_zenith_col_r>
                  <light_dir_mult>1.0000 1.2000 1.5000 2.0000 4.0000 6.0000 8.0000 6.0000 4.0000 2.0000 1.5000 1.2000 1.0000</light_dir_mult>
                  <sky_sun_hdr>5.0000 5.0000 8.0000 12.0000 18.0000 24.0000 28.0000 24.0000 18.0000 12.0000 8.0000 5.0000 5.0000</sky_sun_hdr>
                  <fog_density>2.0000 2.5000 3.0000 2.0000 1.5000 1.0000 1.0000 1.0000 1.5000 2.0000 2.5000 2.5000 2.0000</fog_density>
                  <postfx_exposure>0.0000 0.0000 0.0000 0.0000 0.0000 0.0000 0.0000 0.0000 0.0000 0.0000 0.0000 0.0000 0.0000</postfx_exposure>
                  <postfx_desaturation>1.0000 1.0000 1.0000 1.0000 1.0000 1.0000 1.0000 1.0000 1.0000 1.0000 1.0000 1.0000 1.0000</postfx_desaturation>
                  <postfx_intensity_bloom>1.0000 1.0000 1.0000 1.0000 1.0000 1.0000 1.0000 1.0000 1.0000 1.0000 1.0000 1.0000 1.0000</postfx_intensity_bloom>
                  <untouched_custom_tag>0.4200 0.4200 0.4200 0.4200 0.4200 0.4200 0.4200 0.4200 0.4200 0.4200 0.4200 0.4200 0.4200</untouched_custom_tag>
                </region>
              </cycle>
            </timecycle_keyframe_data>
        """.trimIndent().toByteArray(Charsets.UTF_8)

        val engine = XmlTimecycleEngine(realLikeWeather)
        val quant = PresetGradingEngine.byId("quantv_style")!!
        val firstEdits = PresetGradingEngine.computeEditsForEngine(engine, quant)
        assertTrue(firstEdits.isNotEmpty())
        engine.applyEditsAtomic("Preset: QuantV", firstEdits)

        val afterFirstBloom = engine.snapshotParameters().first { it.tagName == "postfx_intensity_bloom" }.numericAt(0)!!
        assertEquals(1.35, afterFirstBloom, 0.01)

        // Applying the same preset again must produce 0 edits (idempotent / no compounding)
        assertTrue(PresetGradingEngine.computeEditsForEngine(engine, quant).isEmpty())

        // Switching to NVE must compute from initialTokens, not from QuantV values
        val nve = PresetGradingEngine.byId("nve_style")!!
        val switchEdits = PresetGradingEngine.computeEditsForEngine(engine, nve)
        engine.applyEditsAtomic("Preset: NVE", switchEdits)
        assertEquals(1.12, engine.snapshotParameters().first { it.tagName == "postfx_intensity_bloom" }.numericAt(0)!!, 0.01)

        val exported = engine.exportBytes().toString(Charsets.UTF_8)
        assertTrue(exported.contains("Modified by Reference Author"))
        assertTrue(exported.contains("regions=\"2\""))
        assertTrue(exported.contains("<untouched_custom_tag>0.4200"))
    }

    @Test
    fun presetGradingEngine_modifierXml_preservesBlendWeightSlot1() {
        val modXml = """
            <?xml version="1.0" encoding="UTF-8"?>
            <timecycle_modifier_data version="1.000000">
              <modifier name="underwater" numMods="2" userFlags="0">
                <fog_density>12.000 1.000</fog_density>
                <postfx_exposure>0.200 0.750</postfx_exposure>
              </modifier>
            </timecycle_modifier_data>
        """.trimIndent().toByteArray(Charsets.UTF_8)

        val profile = PresetGradingEngine.byId("quantv_style")!!
        val (outBytes, count) = PresetGradingEngine.applyToXmlBytes(modXml, profile)
        assertTrue(count >= 2)
        val out = XmlTimecycleEngine(outBytes)
        val fog = out.snapshotParameters().first { it.tagName == "fog_density" }
        assertEquals(12.0 * profile.fogDensityMult, fog.numericAt(0)!!, 0.01)
        assertEquals(1.0, fog.numericAt(1)!!, 0.0001)
        val exp = out.snapshotParameters().first { it.tagName == "postfx_exposure" }
        assertEquals(0.2 + profile.exposureOffset, exp.numericAt(0)!!, 0.01)
        assertEquals(0.75, exp.numericAt(1)!!, 0.0001)
    }

    @Test
    fun globalBatch_handles14TokenQuirkyTag_andApplyPresetDoesNotCompound() {
        val quirkyXml = """
            <?xml version="1.0" encoding="UTF-8"?>
            <timecycle_keyframe_data version="1.000000">
              <cycle name="EXTRASUNNY" regions="2">
                <region name="URBAN">
                  <chrom_aberration_coeff2>0.10 0.10 0.10 0.10 0.10 0.10 0.10 0.10 0.10 0.10 0.10 0.10 0.10 0.10</chrom_aberration_coeff2>
                  <fog_density>10.00 10.00 10.00 10.00 10.00 10.00 10.00 10.00 10.00 10.00 10.00 10.00 10.00</fog_density>
                </region>
              </cycle>
            </timecycle_keyframe_data>
        """.trimIndent().toByteArray(Charsets.UTF_8)

        val files = mapOf("w_extrasunny.xml" to quirkyXml)
        val ruleRes = GlobalBatch.apply(
            files = files,
            names = setOf("w_extrasunny.xml"),
            tags = setOf("chrom_aberration_coeff2"),
            scope = "Weather",
            group = "",
            slot = null,
            op = "Multiply",
            value = 2.0,
            upper = 0.0,
        )
        assertEquals(1, ruleRes.changedFiles)
        assertEquals(14, ruleRes.changedValues)
        assertTrue(ruleRes.diffSamples.isNotEmpty())

        val quant = PresetGradingEngine.byId("quantv_style")!!
        val preset1 = GlobalBatch.applyPreset(files, files, setOf("w_extrasunny.xml"), quant, true, false)
        val preset2 = GlobalBatch.applyPreset(preset1.files, files, setOf("w_extrasunny.xml"), quant, true, false)
        assertEquals(
            preset1.files["w_extrasunny.xml"]!!.toString(Charsets.UTF_8),
            preset2.files["w_extrasunny.xml"]!!.toString(Charsets.UTF_8),
        )
        assertTrue(preset1.diffSamples.isNotEmpty())
    }
}
