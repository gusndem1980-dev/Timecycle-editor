package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.core.SessionStorage
import java.io.File
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SessionStorageTest {

    private lateinit var sessionDir: File
    private lateinit var storage: SessionStorage

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        sessionDir = File(context.filesDir, "timecycle_session")
        sessionDir.deleteRecursively()
        storage = SessionStorage(context)
    }

    @After
    fun tearDown() {
        sessionDir.deleteRecursively()
    }

    @Test
    fun atomicSnapshot_roundTripsMetadataAndBytes() {
        val original = "<root><value>1</value></root>".toByteArray()
        val current = "<root><value>2</value></root>".toByteArray()

        assertTrue(
            storage.saveSession(
                filename = "timecycle.xml",
                isTemplate = false,
                activeSlot = 11,
                originalBytes = original,
                currentBytes = current,
            )
        )

        val restored = storage.loadSession()
        assertNotNull(restored)
        assertEquals("timecycle.xml", restored!!.filename)
        assertFalse(restored.isTemplate)
        assertEquals(11, restored.activeSlot)
        assertArrayEquals(original, restored.originalBytes)
        assertArrayEquals(current, restored.currentBytes)
        assertTrue(File(sessionDir, "session.bin").isFile)
    }

    @Test
    fun damagedActiveSnapshot_recoversPreviousCommittedSnapshot() {
        val original = "<root>original</root>".toByteArray()
        val current = "<root>edited</root>".toByteArray()

        assertTrue(
            storage.saveSession(
                filename = "recovery.xml",
                isTemplate = true,
                activeSlot = 4,
                originalBytes = original,
                currentBytes = current,
            )
        )

        val active = File(sessionDir, "session.bin")
        val backup = File(sessionDir, "session.bak")
        assertTrue(active.copyTo(backup, overwrite = true).exists())
        active.writeBytes(byteArrayOf(0x01, 0x02, 0x03))

        val restored = storage.loadSession()
        assertNotNull(restored)
        assertEquals("recovery.xml", restored!!.filename)
        assertTrue(restored.isTemplate)
        assertEquals(4, restored.activeSlot)
        assertArrayEquals(original, restored.originalBytes)
        assertArrayEquals(current, restored.currentBytes)
        assertTrue("Recovered snapshot should become active", active.isFile)
        assertFalse("Recovery backup should be consumed", backup.exists())
    }

    @Test
    fun checksumMismatch_rejectsModifiedSnapshot() {
        assertTrue(
            storage.saveSession(
                filename = "checksum.xml",
                isTemplate = false,
                activeSlot = 8,
                originalBytes = "<root>original</root>".toByteArray(),
                currentBytes = "<root>edited</root>".toByteArray(),
            )
        )

        val active = File(sessionDir, "session.bin")
        val bytes = active.readBytes()
        // The first payload byte follows the 8-byte header and 4-byte filename length.
        bytes[12] = (bytes[12].toInt() xor 0x01).toByte()
        active.writeBytes(bytes)

        assertNull(storage.loadSession())
    }

    @Test
    fun legacySession_isLoadedAndMigratedToAtomicSnapshot() {
        sessionDir.mkdirs()
        val original = "<root>before</root>".toByteArray()
        val current = "<root>after</root>".toByteArray()
        File(sessionDir, "original.xml").writeBytes(original)
        File(sessionDir, "current.xml").writeBytes(current)
        File(sessionDir, "meta.txt").writeText("legacy.xml\ntrue\n7")

        val restored = storage.loadSession()
        assertNotNull(restored)
        assertEquals("legacy.xml", restored!!.filename)
        assertTrue(restored.isTemplate)
        assertEquals(7, restored.activeSlot)
        assertArrayEquals(original, restored.originalBytes)
        assertArrayEquals(current, restored.currentBytes)

        assertTrue("Legacy session should be migrated", File(sessionDir, "session.bin").isFile)
        assertFalse(File(sessionDir, "original.xml").exists())
        assertFalse(File(sessionDir, "current.xml").exists())
        assertFalse(File(sessionDir, "meta.txt").exists())
    }

    @Test
    fun invalidSnapshotWithoutBackup_returnsNull() {
        sessionDir.mkdirs()
        File(sessionDir, "session.bin").writeBytes(byteArrayOf(0x01, 0x02, 0x03))

        assertNull(storage.loadSession())
    }

    @Test
    fun repeatedSaves_latestCommittedSnapshotWins() {
        val original = "<root>original</root>".toByteArray()
        assertTrue(
            storage.saveSession(
                filename = "first.xml",
                isTemplate = false,
                activeSlot = 2,
                originalBytes = original,
                currentBytes = "<root>first</root>".toByteArray(),
            )
        )
        assertTrue(
            storage.saveSession(
                filename = "second.xml",
                isTemplate = true,
                activeSlot = 9,
                originalBytes = original,
                currentBytes = "<root>second</root>".toByteArray(),
            )
        )

        val restored = storage.loadSession()
        assertNotNull(restored)
        assertEquals("second.xml", restored!!.filename)
        assertTrue(restored.isTemplate)
        assertEquals(9, restored.activeSlot)
        assertArrayEquals("<root>second</root>".toByteArray(), restored.currentBytes)
        assertFalse(File(sessionDir, "session.bak").exists())
    }

    @Test
    fun interruptedReplacement_recoversPreviousCommittedSnapshot() {
        val original = "<root>original</root>".toByteArray()
        val previous = "<root>last-safe-edit</root>".toByteArray()
        assertTrue(
            storage.saveSession(
                filename = "safe.xml",
                isTemplate = false,
                activeSlot = 6,
                originalBytes = original,
                currentBytes = previous,
            )
        )

        val active = File(sessionDir, "session.bin")
        val backup = File(sessionDir, "session.bak")
        assertTrue("Simulate old snapshot moved to backup", active.renameTo(backup))
        File(sessionDir, "session.tmp").writeBytes(byteArrayOf(0x01, 0x02))

        val restored = storage.loadSession()
        assertNotNull(restored)
        assertEquals("safe.xml", restored!!.filename)
        assertEquals(6, restored.activeSlot)
        assertArrayEquals(previous, restored.currentBytes)
        assertTrue("Previous snapshot should be restored as active", active.isFile)
        assertFalse("Incomplete temporary write should be discarded", File(sessionDir, "session.tmp").exists())
    }

    @Test
    fun validActiveSnapshot_takesPrecedenceOverStaleBackup() {
        val original = "<root>original</root>".toByteArray()
        assertTrue(
            storage.saveSession(
                filename = "active.xml",
                isTemplate = false,
                activeSlot = 1,
                originalBytes = original,
                currentBytes = "<root>active</root>".toByteArray(),
            )
        )
        val active = File(sessionDir, "session.bin")
        val staleBackup = File(sessionDir, "session.bak")
        val staleSnapshotBytes = active.readBytes()

        assertTrue(
            storage.saveSession(
                filename = "latest.xml",
                isTemplate = false,
                activeSlot = 10,
                originalBytes = original,
                currentBytes = "<root>latest</root>".toByteArray(),
            )
        )
        // Re-introduce the old snapshot to verify that a valid active snapshot wins.
        staleBackup.writeBytes(staleSnapshotBytes)
        val restored = storage.loadSession()
        assertNotNull(restored)
        assertEquals("latest.xml", restored!!.filename)
        assertArrayEquals("<root>latest</root>".toByteArray(), restored.currentBytes)
        assertFalse(staleBackup.exists())
    }

    @Test
    fun clear_removesCurrentBackupTemporaryAndLegacyFiles() {
        assertTrue(
            storage.saveSession(
                filename = "clear.xml",
                isTemplate = false,
                activeSlot = 8,
                originalBytes = byteArrayOf(1),
                currentBytes = byteArrayOf(2),
            )
        )
        sessionDir.mkdirs()
        File(sessionDir, "session.bak").writeBytes(byteArrayOf(1))
        File(sessionDir, "session.tmp").writeBytes(byteArrayOf(1))
        File(sessionDir, "original.xml").writeBytes(byteArrayOf(1))
        File(sessionDir, "current.xml").writeBytes(byteArrayOf(1))
        File(sessionDir, "meta.txt").writeText("legacy")

        storage.clear()

        assertNull(storage.loadSession())
        assertFalse(File(sessionDir, "session.bin").exists())
        assertFalse(File(sessionDir, "session.bak").exists())
        assertFalse(File(sessionDir, "session.tmp").exists())
        assertFalse(File(sessionDir, "original.xml").exists())
        assertFalse(File(sessionDir, "current.xml").exists())
        assertFalse(File(sessionDir, "meta.txt").exists())
    }
}
