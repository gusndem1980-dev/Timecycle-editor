package com.example

import com.example.core.ModifierRangeRegistry as Registry
import org.junit.Assert.*
import org.junit.Test

class ModifierRangeRegistryTest {
    @Test fun normalizedBounds() {
        for (mode in listOf("Safe", "Advanced")) {
            val bounds = Registry.bounds("fog_alpha", 0.8f, 0.8f, mode)
            assertTrue(bounds.first >= 0f)
            assertTrue(bounds.second <= 1f)
            assertTrue(bounds.first < bounds.second)
        }
    }

    @Test fun nonNegativeBounds() {
        assertEquals(0f, Registry.bounds("fog_density", 0.3f, 0.3f, "Advanced").first, 0f)
    }

    @Test fun booleanBounds() {
        assertEquals(0f to 1f, Registry.bounds("dof_enable_hq", 1f, 1f, "Safe"))
    }

    @Test fun safeBoundsStableAcrossCurrentValues() {
        assertEquals(Registry.bounds("fog_density", 0.3f, 0.3f, "Safe"),
            Registry.bounds("fog_density", 0.3f, 0.4f, "Safe"))
    }

    @Test fun clampAndExpert() {
        val bounds = 0f to 1f
        assertEquals(1f, Registry.boundedValue(2f, 0.5f, bounds, "Safe"), 0f)
        assertEquals(2f, Registry.boundedValue(2f, 0.5f, bounds, "Expert"), 0f)
    }

    @Test fun originalTokenPreserved() {
        assertEquals("0.3000000", Registry.quantizedToken("fog_density", 0.3f, 0.3f, "0.3000000", 0f to 1f, "Safe"))
    }

    @Test fun quantizedPrecision() {
        assertEquals("0.124", Registry.quantizedToken("fog_density", 0.1236f, 0.3f, "0.300", 0f to 1f, "Safe"))
        assertEquals("124", Registry.quantizedToken("dof_far", 123.6f, 100f, "100", 0f to 200f, "Safe"))
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsNaN() {
        Registry.boundedValue(Float.NaN, 0.3f, 0f to 1f, "Expert")
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsInfinity() {
        Registry.bounds("fog_density", Float.POSITIVE_INFINITY, 0.3f, "Safe")
    }
}
