package app.cronos.fetch.util

import java.security.MessageDigest

/** The wrapper interpolates process keys into a cancellation shell command. */
object ProcessKeys {
    fun from(value: String): String = MessageDigest.getInstance("SHA-256")
        .digest(value.toByteArray(Charsets.UTF_8))
        .joinToString("") { "%02x".format(it) }

    fun accepts(value: String): Boolean = value.matches(Regex("[a-f0-9]{64}"))
}
