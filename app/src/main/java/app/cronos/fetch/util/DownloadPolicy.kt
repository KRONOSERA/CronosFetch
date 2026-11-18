package app.cronos.fetch.util

import java.net.URI
import java.net.URISyntaxException
import java.text.Normalizer
import java.util.Locale

object DownloadPolicy {
    val supportedHosts = setOf(
        "youtube.com", "www.youtube.com", "m.youtube.com", "music.youtube.com", "youtu.be",
        "vimeo.com", "www.vimeo.com", "player.vimeo.com",
        "soundcloud.com", "www.soundcloud.com",
        "dailymotion.com", "www.dailymotion.com", "dai.ly",
        "video.blender.org", "media.w3.org", "upload.wikimedia.org",
    )
    private val escapedControls = Regex("%(?:0[0-9a-f]|1[0-9a-f]|7f)", RegexOption.IGNORE_CASE)
    private val deviceName = Regex("(?:CON|PRN|AUX|NUL|COM[1-9]|LPT[1-9])")

    fun accepts(value: String): Boolean {
        if (value.length !in 1..8192 || value.any { it.isWhitespace() || it.isISOControl() || Character.getType(it) == Character.FORMAT.toInt() || it == '\\' }) {
            return false
        }
        if (escapedControls.containsMatchIn(value)) return false
        val uri = try {
            URI(value)
        } catch (_: URISyntaxException) {
            return false
        }
        val host = uri.host?.lowercase(Locale.ROOT) ?: return false
        if (!"https".equals(uri.scheme, ignoreCase = true) || uri.rawUserInfo != null) return false
        if (host !in supportedHosts || (uri.port != -1 && uri.port != 443)) return false
        val authority = if (uri.port == 443) "$host:443" else host
        if (!authority.equals(uri.rawAuthority, ignoreCase = true)) return false
        val components = listOf(uri.path.orEmpty(), uri.query.orEmpty(), uri.fragment.orEmpty())
        if (components.any { it.any { char -> char.isISOControl() || Character.getType(char) in setOf(Character.FORMAT.toInt(), Character.LINE_SEPARATOR.toInt(), Character.PARAGRAPH_SEPARATOR.toInt()) } }) return false
        val path = uri.path.orEmpty()
        if (path.split('/').any { it == "." || it == ".." }) return false
        return !(host.endsWith("youtube.com") && path.trimEnd('/').equals("/redirect", ignoreCase = true))
    }

    fun filename(value: String): String {
        val normalized = Normalizer.normalize(value, Normalizer.Form.NFKC)
        val name = buildString {
            normalized.forEach {
                append(
                    if (it.isISOControl() || Character.getType(it) == Character.FORMAT.toInt() ||
                        it in "\\/:*?\"<>|"
                    ) '_' else it,
                )
            }
        }.trim(' ', '.').ifBlank { "download" }
        val safe = if (deviceName.matches(name.substringBefore('.').uppercase(Locale.ROOT))) "_$name" else name
        if (safe.toByteArray(Charsets.UTF_8).size <= 230) return safe
        val extension = safe.substringAfterLast('.', "").takeIf { it.length in 1..10 }
            ?.let { ".$it" }.orEmpty()
        val stem = if (extension.isEmpty()) safe else safe.removeSuffix(extension)
        var bytes = 0
        val budget = 230 - extension.toByteArray(Charsets.UTF_8).size
        val truncated = buildString {
            var index = 0
            while (index < stem.length) {
                val codePoint = stem.codePointAt(index)
                val chars = String(Character.toChars(codePoint))
                val size = chars.toByteArray(Charsets.UTF_8).size
                if (bytes + size > budget) break
                append(chars)
                bytes += size
                index += Character.charCount(codePoint)
            }
        }.trimEnd(' ', '.')
        return truncated.ifBlank { "download" } + extension
    }
}
