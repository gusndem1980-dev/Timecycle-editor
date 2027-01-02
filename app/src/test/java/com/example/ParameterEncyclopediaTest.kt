package com.example

import com.example.core.ParameterEncyclopedia
import com.example.core.ArchiveParameterCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class ParameterEncyclopediaTest {
    @Test
    fun parameterDescriptionsAreMinimal() {
        val explanation = ParameterEncyclopedia.lookup("fog_density")
        assertNotNull(explanation)
        assertEquals("Atmosphere parameter.", explanation!!.english)
        assertEquals("Parameter atmosfer.", explanation.indonesian)
    }

    @Test
    fun colorDescriptionsAreMinimal() {
        val explanation = ParameterEncyclopedia.lookupColor("sky_zenith_col")
        assertNotNull(explanation)
        assertEquals("Colour group.", explanation!!.english)
        assertEquals("Kelompok warna.", explanation.indonesian)
    }

    @Test
    fun rangesAndPerformanceMetadataArePreserved() {
        val explanation = ParameterEncyclopedia.lookup("ssao_inten")
        assertNotNull(explanation)
        assertEquals("0.0 - 10.0", explanation!!.range)
        assertEquals(true, explanation.performanceWarning)
    }

    @Test
    fun archiveInventoryCoversAllExtractedXmlParameters() {
        assertEquals(434, ArchiveParameterCatalog.tags.size)
        assertNotNull(ParameterEncyclopedia.lookup("hh_tex1UFrequency"))
        assertNotNull(ParameterEncyclopedia.lookup("postfx_tonemap_filmic_a"))
    }

    @Test
    fun postFxColorGroupsAreIdentifiedAsColorGrading() {
        val explanation = ParameterEncyclopedia.lookupColor("postfx_correct_col")
        assertNotNull(explanation)
        assertEquals("Color grading group.", explanation!!.english)
        assertEquals("Kelompok color grading.", explanation.indonesian)
    }

    @Test
    fun nonGradingPostFxIsKeptSeparate() {
        val explanation = ParameterEncyclopedia.lookup("postfx_noise")
        assertNotNull(explanation)
        assertEquals("Post-processing parameter.", explanation!!.english)
    }
}
