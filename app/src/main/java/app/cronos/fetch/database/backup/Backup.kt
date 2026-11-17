package app.cronos.fetch.database.backup

import app.cronos.fetch.database.objects.CommandTemplate
import app.cronos.fetch.database.objects.DownloadedVideoInfo
import app.cronos.fetch.database.objects.OptionShortcut
import kotlinx.serialization.Serializable

@Serializable
data class Backup(
    val templates: List<CommandTemplate>? = null,
    val shortcuts: List<OptionShortcut>? = null,
    val downloadHistory: List<DownloadedVideoInfo>? = null
)