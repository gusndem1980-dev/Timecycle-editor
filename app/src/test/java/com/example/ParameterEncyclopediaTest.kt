package com.example

import com.example.core.ParameterEncyclopedia
import com.example.core.ArchiveParameterCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ParameterEncyclopediaTest {
    @Test
    fun parameterDescriptionsProvideSpecificMeanings() {
        val explanation = ParameterEncyclopedia.lookup("fog_density")
        assertNotNull(explanation)
        assertEquals("Thickness/opacity of distance fog.", explanation!!.english)
        assertTrue(explanation.indonesian.contains("Kepadatan kabut"))
    }

    @Test
    fun colorDescriptionsProvideSpecificMeanings() {
        val explanation = ParameterEncyclopedia.lookupColor("sky_zenith_col")
        assertNotNull(explanation)
        assertEquals("Colour at the sky zenith (the point directly overhead).", explanation!!.english)
        assertEquals("Warna langit pada titik zenit, yaitu bagian langit tepat di atas pengamat.", explanation.indonesian)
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
        assertEquals("RGB colour tint used by the post-processing colour-correction stage.", explanation!!.english)
        assertEquals("Warna tint RGB yang digunakan pada tahap koreksi warna post-processing.", explanation.indonesian)
    }

    @Test
    fun allArchiveParametersHaveAnEncyclopediaEntry() {
        assertEquals(434, ArchiveParameterCatalog.tags.size)
        ArchiveParameterCatalog.tags.forEach { tag ->
            assertNotNull("Missing encyclopedia entry: $tag", ParameterEncyclopedia.lookup(tag))
        }
    }

    @Test
    fun additionalColorGroupsHaveSpecificMeanings() {
        assertEquals(
            "Sky colour on the eastern side of the horizon.",
            ParameterEncyclopedia.lookupColor("sky_azimuth_east_col")!!.english,
        )
        assertEquals(
            "Colour used at the top region of the post-processing colour gradient.",
            ParameterEncyclopedia.lookupColor("postfx_grad_top_col")!!.english,
        )
    }

    @Test
    fun nonGradingPostFxIsKeptSeparate() {
        val explanation = ParameterEncyclopedia.lookup("postfx_noise")
        assertNotNull(explanation)
        assertEquals("Film grain / screen noise intensity.", explanation!!.english)
    }
}
