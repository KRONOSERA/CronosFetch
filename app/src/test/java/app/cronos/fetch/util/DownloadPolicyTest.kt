package app.cronos.fetch.util

import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized

@RunWith(Parameterized::class)
class DownloadPolicyTest(private val url: String, private val expected: Boolean) {
    @Test fun validatesUntrustedInput() = assertEquals(url, expected, DownloadPolicy.accepts(url))

    companion object {
        @JvmStatic @Parameterized.Parameters(name = "{index}: allowed={1}")
        fun inputs(): List<Array<Any>> = listOf(
            "https://www.youtube.com/watch?v=owned" to true,
            "https://youtu.be/owned" to true,
            "https://music.youtube.com/watch?v=owned&list=licensed" to true,
            "HTTPS://VIMEO.COM:443/123" to true,
            "https://soundcloud.com/artist/track" to true,
            "https://www.dailymotion.com/video/owned" to true,
            "https://video.blender.org/w/licensed" to true,
            "https://media.w3.org/2010/05/bunny/trailer.mp4" to true,
            "https://upload.wikimedia.org/wikipedia/commons/a/ab/example.ogg" to true,
            "https://youtube.com/watch?v=two%20words" to true,
            "https://youtube.com/watch?v=%E2%80%A8" to false,
            "https://youtube.com/watch?v=%E2%80%A9" to false,
            "https://youtube.com/watch?v=%E2%80%AE" to false,
            "" to false,
            "http://youtube.com/watch?v=owned" to false,
            "file:///sdcard/private.txt" to false,
            "javascript:alert(1)" to false,
            "//youtube.com/watch" to false,
            "https://user@youtube.com/watch" to false,
            "https://user:secret@youtube.com/watch" to false,
            "https://youtube.com:8443/watch" to false,
            "https://youtube.com:0443/watch" to false,
            "https://youtube.com:/watch" to false,
            "https://youtube.com.evil.invalid/watch" to false,
            "https://evilyoutube.com/watch" to false,
            "https://youtube.com./watch" to false,
            "https://127.0.0.1/private" to false,
            "https://[::1]/private" to false,
            "https://localhost/private" to false,
            "https://xn--yutube-9jg.com/watch" to false,
            "https://youtube.com\\@evil.invalid/watch" to false,
            "https://youtube.com/watch\n?v=owned" to false,
            "https://youtube.com/watch\u0000" to false,
            "https://youtube.com/watch?v=%0D%0ASecret" to false,
            "https://youtube.com/%7f" to false,
            "https://youtube.com/%1B" to false,
            "https://youtube.com/%ZZ" to false,
            " https://youtube.com/watch" to false,
            "https://youtube.com/watch extra" to false,
            "https://youtube.com/a/../redirect" to false,
            "https://youtube.com/%2e%2e/redirect" to false,
            "https://youtube.com/redirect?q=https://evil.invalid" to false,
            "https://youtube.com/REDIRECT/" to false,
            ("https://youtube.com/watch?v=" + "a".repeat(8192)) to false,
        ).map { arrayOf<Any>(it.first, it.second) }
    }
}
