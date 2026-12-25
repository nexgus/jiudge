package io.github.nexgus.jiudge.service.video

import io.github.nexgus.jiudge.core.map.MapImageRenderer
import io.github.nexgus.jiudge.core.storage.AppSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipFile

/** 影片的內容不受地圖畫面的四個開關影響 (PIS §5.12). */
class VideoSwitchesTest {
    private val switches = listOf("getShowPhotoMarkers", "getShowDistanceMarkers", "getShowSlope", "getShowTrailsOnTop")

    @Test
    fun `no class that makes the video reads the switches of the map`() {
        val names = AppSettings::class.java.methods.map { it.name }
        assertTrue("開關已改名", names.containsAll(switches))
        val video = VideoProducer::class.java.name.substringBeforeLast('.')
        val prefixes = listOf("$video.", MapImageRenderer::class.java.name).map { it.replace('.', '/') }
        val location =
            VideoProducer::class.java.protectionDomain!!
                .codeSource.location
        ZipFile(File(location.toURI())).use { jar ->
            val classes = jar.entries().toList().filter { entry -> prefixes.any { entry.name.startsWith(it) } }
            assertTrue(classes.size > 20)
            // 被呼叫的函數名稱以文字存於 class 檔的常數區.
            val readers =
                classes.filter { entry ->
                    val code = jar.getInputStream(entry).use { it.readBytes() }.toString(Charsets.ISO_8859_1)
                    switches.any { it in code }
                }
            assertEquals(emptyList<ZipEntry>(), readers)
        }
    }
}
