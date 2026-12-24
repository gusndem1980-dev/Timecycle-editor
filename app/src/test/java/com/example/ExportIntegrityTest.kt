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
}
