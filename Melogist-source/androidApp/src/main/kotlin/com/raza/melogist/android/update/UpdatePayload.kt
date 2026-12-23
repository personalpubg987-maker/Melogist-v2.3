package com.raza.melogist.android.update

import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.security.MessageDigest

/** A staged installer session must never be committed unless its bytes match the release. */
internal object UpdatePayload {
    const val MAX_BYTES = 512L * 1024 * 1024
    private val digestForm = Regex("sha256:[0-9a-fA-F]{64}")

    fun validMetadata(size: Long, digest: String?): Boolean =
        size in 1L..MAX_BYTES && digest != null && digestForm.matches(digest)

    fun acceptsVersion(installed: Long, candidate: Long): Boolean = installed >= 0L && candidate > installed

    fun matches(file: File, size: Long, digest: String?): Boolean {
        if (!validMetadata(size, digest) || !file.isFile || file.length() != size) return false
        return try {
            file.inputStream().use { verifyStream(it, null, size, digest) }
        } catch (_: java.io.IOException) {
            false
        } catch (_: SecurityException) {
            false
        }
    }

    fun verifyStream(input: InputStream, output: OutputStream?, size: Long, digest: String?): Boolean {
        if (!validMetadata(size, digest)) return false
        val hash = MessageDigest.getInstance("SHA-256")
        val buffer = ByteArray(65536)
        var remaining = size
        while (remaining > 0) {
            val count = input.read(buffer, 0, minOf(remaining, buffer.size.toLong()).toInt())
            if (count <= 0) return false
            hash.update(buffer, 0, count)
            output?.write(buffer, 0, count)
            remaining -= count
        }
        if (input.read() != -1) return false
        val actual = hash.digest().joinToString("") { "%02x".format(it) }
        return actual.equals(digest?.removePrefix("sha256:"), ignoreCase = true)
    }
}
