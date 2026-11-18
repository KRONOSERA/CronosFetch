package app.cronos.fetch.util

import android.content.ClipData
import androidx.core.net.toUri
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import androidx.documentfile.provider.DocumentFile
import app.cronos.fetch.App.Companion.context
import app.cronos.fetch.R
import java.io.File

const val AUDIO_REGEX = "(mp3|aac|opus|m4a)$"
const val THUMBNAIL_REGEX = "\\.(jpg|png)$"
const val SUBTITLE_REGEX = "\\.(lrc|vtt|srt|ass|json3|srv.|ttml)$"

object FileUtil {
    fun openFileFromResult(downloadResult: Result<List<String>>) {
        val filePaths = downloadResult.getOrNull()
        if (filePaths.isNullOrEmpty()) return
        openFile(filePaths.first()) {
            ToastUtil.makeToastSuspend(context.getString(R.string.file_unavailable))
        }
    }

    inline fun openFile(path: String, onFailureCallback: (Throwable) -> Unit) =
        path.runCatching {
            createIntentForOpeningFile(this)?.run { context.startActivity(this) }
                ?: throw Exception()
        }.onFailure {
            onFailureCallback(it)
        }

    private fun createIntentForFile(path: String?): Intent? {
        if (path == null) return null
        val uri = runCatching {
            val candidate = path.toUri()
            if (candidate.scheme == "content") {
                context.contentResolver.openAssetFileDescriptor(candidate, "r")?.use { candidate }
            } else {
                val file = File(path)
                if (!file.isFile) null else FileProvider.getUriForFile(context, context.getFileProvider(), file)
            }
        }.getOrNull() ?: return null
        return Intent().apply {
            flags = Intent.FLAG_GRANT_READ_URI_PERMISSION
            setDataAndType(uri, context.contentResolver.getType(uri) ?: "application/octet-stream")
        }
    }

    fun createIntentForOpeningFile(path: String?): Intent? = createIntentForFile(path)?.let {
        it.apply {
            action = (Intent.ACTION_VIEW)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    fun createIntentForSharingFile(path: String?): Intent? = createIntentForFile(path)?.apply {
        action = Intent.ACTION_SEND
        putExtra(Intent.EXTRA_STREAM, data)
        val mimeType = data?.let { context.contentResolver.getType(it) } ?: "media/*"
        setDataAndType(this.data, mimeType)
        clipData = ClipData(
            null,
            arrayOf(mimeType),
            ClipData.Item(data)
        )
    }

    fun Context.getFileProvider() = "$packageName.provider"

    fun String.getFileSize(): Long = this.run {
        val length = File(this).length()
        if (length == 0L)
            DocumentFile.fromSingleUri(context, this.toUri())?.length() ?: 0L
        else length
    }

    fun String.getFileName(): String {
        if (!startsWith("content://")) return File(this).nameWithoutExtension
        return DocumentFile.fromSingleUri(context, this.toUri())?.name ?: "video"
    }

    fun Context.getConfigFile(id: String): File {
        require(ProcessKeys.accepts(id))
        return cacheDir.createEmptyFile("postprocess-$id.conf").getOrThrow()
    }

    fun Context.getArchiveFile(): File =
        filesDir.createEmptyFile("archive.txt").getOrThrow()

    fun File.createEmptyFile(fileName: String): Result<File> = this.runCatching {
        mkdirs()
        resolve(fileName).apply {
            this@apply.createNewFile()
        }
    }.onFailure { app.cronos.fetch.util.SafeDiagnostics.report(it) }


    fun writeContentToFile(content: String, file: File): File = file.apply { writeText(content) }

}