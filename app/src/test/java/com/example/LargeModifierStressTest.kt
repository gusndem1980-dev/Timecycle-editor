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
}
