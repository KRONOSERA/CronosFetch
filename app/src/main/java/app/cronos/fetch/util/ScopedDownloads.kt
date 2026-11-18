package app.cronos.fetch.util

import android.content.ContentValues
import androidx.core.net.toUri
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.DocumentsContract
import android.provider.MediaStore
import android.webkit.MimeTypeMap
import androidx.annotation.RequiresApi
import androidx.documentfile.provider.DocumentFile
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.security.MessageDigest
import java.util.Locale
import java.util.UUID

internal object ScopedDownloads {
    private val mediaExtensions = setOf("aac", "flac", "m4a", "m4v", "mkv", "mov", "mp3", "mp4", "ogg", "opus", "ts", "wav", "webm")

    fun taskDirectory(context: Context): File =
        File(context.noBackupFilesDir, "download-staging/${UUID.randomUUID()}").apply {
            if (!mkdirs() && !isDirectory) throw IOException("Cannot create download staging")
        }

    fun publish(context: Context, directory: File, audio: Boolean, ticket: Long = CancellationEpoch.snapshot()): Result<List<String>> = runCatching {
        val root = directory.canonicalFile
        val prefix = root.path + File.separator
        val files = root.walkTopDown()
            .onEnter { (it == root || !it.isHidden) && (it == root || it.canonicalPath.startsWith(prefix)) }
            .filter {
                it.isFile && !it.isHidden && it.canonicalPath.startsWith(prefix) &&
                    it.extension.lowercase(Locale.ROOT) !in setOf("part", "tmp", "temp", "ytdl")
            }.toList()
        if (files.isEmpty()) throw IOException("No completed output file was found")
        val selectedTree = ScopedSettings.tree(context, audio)
        if (selectedTree.isEmpty() && Build.VERSION.SDK_INT < 29) throw IOException("Choose a download folder in Settings first")
        val tree = if (selectedTree.isEmpty()) null else {
            DocumentFile.fromTreeUri(context, selectedTree.toUri())?.takeIf { it.isDirectory && it.canWrite() }
                ?: throw IOException("The selected output folder is unavailable")
        }
        val exports = mutableListOf<Export>()
        try {
            files.forEach { source ->
                CancellationEpoch.check(ticket)
                val name = DownloadPolicy.filename(source.name)
                val mime = MimeTypeMap.getSingleton().getMimeTypeFromExtension(source.extension.lowercase(Locale.ROOT)) ?: "application/octet-stream"
                val output = if (tree != null) createDocument(tree, name, mime) else {
                    if (Build.VERSION.SDK_INT < 29) throw IOException("A download folder is required")
                    createMediaEntry(context, name, mime, audio)
                }
                exports.add(output)
                val destination = context.contentResolver.openOutputStream(output.uri) ?: throw IOException("The output file cannot be opened")
                destination.use { stream ->
                    if (source.inputStream().use { copyChecked(it, stream, ticket) } != source.length()) throw IOException("The output copy was incomplete")
                    stream.flush()
                }
                val storedHash = context.contentResolver.openInputStream(output.uri)?.use { digest(it) } ?: throw IOException("The output copy cannot be verified")
                if (!MessageDigest.isEqual(source.inputStream().use { digest(it) }, storedHash)) throw IOException("The output copy changed")
                output.completed = true
            }
            if (Build.VERSION.SDK_INT >= 29) exports.filter { it.pending }.forEach { publishMediaEntry(context, it.uri) }
        } catch (failure: Exception) {
            // Retain all source copies and every completed destination after a partial failure.
            // Cleanup applies only to newly allocated, incomplete outputs.
            exports.forEach { output ->
                runCatching {
                    when {
                        output.completed && output.pending && Build.VERSION.SDK_INT >= 29 -> publishMediaEntry(context, output.uri)
                        output.completed -> Unit
                        output.pending -> context.contentResolver.delete(output.uri, null, null)
                        else -> DocumentsContract.deleteDocument(context.contentResolver, output.uri)
                    }
                }
            }
            throw failure
        }
        CancellationEpoch.check(ticket)
        val media = files.zip(exports).filter { (source, _) -> source.extension.lowercase(Locale.ROOT) in mediaExtensions }.map { (_, output) -> output.uri.toString() }
        // Delete private staging copies only after the destination copies have verified.
        files.forEach { it.delete() }
        directory.delete()
        media
    }

    private fun copyChecked(input: InputStream, output: java.io.OutputStream, ticket: Long): Long {
        var copied = 0L
        val buffer = ByteArray(64 * 1024)
        while (true) {
            CancellationEpoch.check(ticket)
            val count = input.read(buffer)
            if (count < 0) return copied
            output.write(buffer, 0, count)
            copied += count
        }
    }

    private fun digest(input: InputStream): ByteArray {
        val digest = MessageDigest.getInstance("SHA-256")
        val buffer = ByteArray(64 * 1024)
        while (true) {
            val count = input.read(buffer)
            if (count < 0) break
            if (count > 0) digest.update(buffer, 0, count)
        }
        return digest.digest()
    }

    private data class Export(val uri: Uri, val pending: Boolean = false, var completed: Boolean = false)

    private fun createDocument(tree: DocumentFile, name: String, mime: String): Export {
        val existingUris = tree.listFiles().map { it.uri }.toSet()
        val uniqueName = if (tree.findFile(name) == null) name else {
            val suffix = UUID.randomUUID().toString().take(8)
            val extension = name.substringAfterLast('.', "")
            val stem = name.substringBeforeLast('.', name)
            if (extension.isEmpty()) "$stem ($suffix)" else "$stem ($suffix).$extension"
        }
        val document = tree.createFile(mime, uniqueName) ?: throw IOException("The selected folder cannot create a file")
        if (document.uri in existingUris) throw IOException("The provider returned an existing file")
        return Export(document.uri)
    }

    @RequiresApi(29)
    private fun publishMediaEntry(context: Context, uri: Uri) {
        val values = ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }
        if (context.contentResolver.update(uri, values, null, null) != 1) throw IOException("The output file could not be published")
    }

    @RequiresApi(29)
    private fun createMediaEntry(context: Context, name: String, mime: String, audio: Boolean): Export {
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, name)
            put(MediaStore.MediaColumns.MIME_TYPE, mime)
            val folder = if (audio) "Cronos Fetch/Audio" else "Cronos Fetch"
            put(MediaStore.MediaColumns.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/$folder")
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }
        val uri = context.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values) ?: throw IOException("Downloads rejected the output file")
        return Export(uri, pending = true)
    }
}
