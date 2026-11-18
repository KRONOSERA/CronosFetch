package app.cronos.fetch.util

import android.content.ClipData
import androidx.compose.ui.text.AnnotatedString
import app.cronos.fetch.App

/** Clipboard reads occur only from an explicit paste/copy action. */
object ClipboardAccess {
    fun getText(): AnnotatedString? = App.clipboard.primaryClip?.takeIf { it.itemCount > 0 }
        ?.getItemAt(0)?.text?.toString()?.let { AnnotatedString(it) }
    fun setText(value: AnnotatedString) {
        App.clipboard.setPrimaryClip(ClipData.newPlainText("Text", value.text))
    }
    fun hasText(): Boolean = getText() != null
}
