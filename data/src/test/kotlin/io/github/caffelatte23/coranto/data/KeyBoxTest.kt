package io.github.caffelatte23.coranto.data

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import javax.crypto.KeyGenerator

class KeyBoxTest {
    @get:Rule val folder = TemporaryFolder()
    private val file by lazy { File(folder.root, "api_key") }
    private val generator = KeyGenerator.getInstance("AES").apply { init(256) }
    private val key = generator.generateKey()
    private val box by lazy { KeyBox(file) { key } }
    private val value = "dummy-for-round-trip"

    @Test fun roundTripAndTrim() =
        runBlocking {
            assertFalse(box.hasKey.value)
            assertNull(box.load())
            box.save("  $value\n")
            assertTrue(box.hasKey.value)
            assertEquals(value, KeyBox(file) { key }.load())
            box.clear()
            assertFalse(file.exists())
            assertFalse(box.hasKey.value)
        }

    @Test fun fileIsNotPlainTextAndSameValueEncryptsDifferently() =
        runBlocking {
            box.save(value)
            val first = file.readBytes()
            assertFalse(first.decodeToString().contains(value))
            assertFalse(box.toString().contains(value))
            box.save(value)
            assertFalse(first.contentEquals(file.readBytes()))
        }

    @Test fun blankIsRejected() {
        assertThrows(IllegalArgumentException::class.java) { runBlocking { box.save("  ") } }
    }

    @Test fun undecryptableKeyIsClearedAndNull() =
        runBlocking {
            box.save(value)
            assertCleared(KeyBox(file) { generator.generateKey() })
        }

    @Test fun corruptAndTruncatedFilesAreCleared() =
        runBlocking {
            box.save(value)
            val bytes = file.readBytes()
            bytes[bytes.lastIndex] = (bytes.last() + 1).toByte()
            file.writeBytes(bytes)
            assertCleared(box)
            file.writeBytes(bytes.take(5).toByteArray())
            assertCleared(box)
        }

    private suspend fun assertCleared(target: KeyBox) {
        assertNull(target.load())
        assertFalse(target.hasKey.value)
        assertFalse(file.exists())
    }
}
