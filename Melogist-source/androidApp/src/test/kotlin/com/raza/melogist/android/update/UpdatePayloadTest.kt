package com.raza.melogist.android.update

import java.io.ByteArrayOutputStream
import java.io.File
import java.security.MessageDigest
import kotlin.random.Random
import org.junit.Assert.*
import org.junit.Test

class UpdatePayloadTest {
    private fun digest(data: ByteArray) = "sha256:" + MessageDigest.getInstance("SHA-256").digest(data).joinToString("") { "%02x".format(it) }

    @Test fun requiresValidMetadata() {
        val expected = digest(byteArrayOf(1))
        for (n in listOf(Long.MIN_VALUE, -1L, 0L, UpdatePayload.MAX_BYTES + 1L, Long.MAX_VALUE)) {
            assertFalse(UpdatePayload.validMetadata(n, expected))
        }
        for (bad in listOf(null, "", "sha256:", expected + "a", expected.dropLast(1), expected + "\n", "sha256:" + "x".repeat(64))) {
            assertFalse(UpdatePayload.validMetadata(1L, bad))
        }
        assertTrue(UpdatePayload.validMetadata(UpdatePayload.MAX_BYTES, expected))
    }

    @Test fun versionMustIncrease() {
        for (n in 1L..10000L) {
            assertTrue(UpdatePayload.acceptsVersion(n, n + 1))
            assertFalse(UpdatePayload.acceptsVersion(n, n))
            assertFalse(UpdatePayload.acceptsVersion(n, n - 1))
        }
        assertFalse(UpdatePayload.acceptsVersion(Long.MAX_VALUE, Long.MIN_VALUE))
    }

    @Test fun rejectDamagedStreams() {
        val rng = Random(218)
        for (n in listOf(1, 8191, 8192, 65535, 65536, 65537, 131072, 1048576) + List(120) { rng.nextInt(1, 65537) }) {
            val data = rng.nextBytes(n)
            val hash = digest(data)
            val output = ByteArrayOutputStream()
            assertTrue(UpdatePayload.verifyStream(data.inputStream(), output, n.toLong(), hash))
            assertArrayEquals(data, output.toByteArray())
            for (bad in listOf(data.copyOf(n - 1), data.copyOf(n + 1), data.copyOf().also { it[0] = it[0].inc() })) {
                assertFalse(UpdatePayload.verifyStream(bad.inputStream(), null, n.toLong(), hash))
            }
        }
    }

    @Test fun recheckOnDisk() {
        val f = File.createTempFile("release-test", ".bin")
        try {
            f.writeText("abc")
            val expected = "sha256:ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad"
            assertTrue(UpdatePayload.matches(f, 3L, expected))
            f.writeText("xyz")
            assertFalse(UpdatePayload.matches(f, 3L, expected))
            assertTrue(f.delete())
            assertFalse(UpdatePayload.matches(f, 3L, expected))
        } finally { f.delete() }
    }
}
