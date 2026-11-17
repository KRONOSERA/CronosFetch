package app.cronos.fetch.util

import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.security.MessageDigest

internal object VerifiedEngineFile {
    fun install(target: File, expectedHash: String, validate: (File) -> Unit = {}, openResource: () -> InputStream) {
        val directory = target.parentFile ?: throw IOException("No engine directory")
        if (!directory.mkdirs() && !directory.isDirectory) throw IOException("Cannot create engine directory")
        val staged = File.createTempFile("yt-dlp-", ".tmp", directory)
        try {
            openResource().use { input ->
                FileOutputStream(staged).use { output ->
                    input.copyTo(output)
                    output.fd.sync()
                }
            }
            if (sha256(staged) != expectedHash) throw IOException("Engine checksum mismatch")
            validate(staged)
            if (!staged.renameTo(target)) throw IOException("Cannot replace engine")
        } finally {
            staged.delete()
        }
    }

    fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
            var count = input.read(buffer)
            while (count != -1) {
                digest.update(buffer, 0, count)
                count = input.read(buffer)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }
}
