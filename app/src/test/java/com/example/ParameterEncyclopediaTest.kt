package com.example

import com.example.core.ParameterEncyclopedia
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class ParameterEncyclopediaTest {
    @Test
    fun parameterDescriptionsAreMinimal() {
        val explanation = ParameterEncyclopedia.lookup("fog_density")
        assertNotNull(explanation)
        assertEquals("Technical parameter.", explanation!!.english)
        assertEquals("Parameter teknis.", explanation.indonesian)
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
}
