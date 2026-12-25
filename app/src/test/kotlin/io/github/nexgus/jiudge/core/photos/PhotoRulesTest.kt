package io.github.nexgus.jiudge.core.photos

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.ZoneId

class PhotoRulesTest {
    private val taipei = ZoneId.of("Asia/Taipei")
    private val cameras = setOf("com.camera")

    private fun photo(
        owner: String? = null,
        folder: String = "DCIM/Camera/",
        dateTaken: Long? = null,
    ) = MediaPhoto(1, "a.jpg", owner, folder, dateTaken, addedAt = 9_000, modifiedAt = 9)

    private fun exif(
        time: String? = null,
        offset: String? = null,
        make: String? = "Google",
        model: String? = "Pixel",
    ) = PhotoExif(make, model, time, offset)

    private fun epoch(text: String) = Instant.parse(text).toEpochMilli()

    @Test
    fun `a known saving app decides regardless of the folder`() {
        assertTrue(photo("com.camera", "Pictures/").mayBeFromCamera(cameras))
        assertFalse(photo("com.chat", "DCIM/Camera/").mayBeFromCamera(cameras))
    }

    @Test
    fun `an unknown saving app requires the DCIM folder`() {
        assertTrue(photo(folder = "DCIM/100ANDRO/").mayBeFromCamera(cameras))
        assertTrue(photo(folder = "dcim/").mayBeFromCamera(cameras))
        assertFalse(photo(folder = "DCIMx/").mayBeFromCamera(cameras))
        assertFalse(photo(folder = "Pictures/DCIM/").mayBeFromCamera(cameras))
        assertFalse(photo(folder = "").mayBeFromCamera(cameras))
    }

    @Test
    fun `camera information needs both make and model`() {
        assertTrue(exif().hasCamera)
        assertFalse(exif(make = null).hasCamera)
        assertFalse(exif(make = " ").hasCamera)
        assertFalse(exif(model = null).hasCamera)
        assertFalse(exif(model = "").hasCamera)
    }

    @Test
    fun `the time taken comes from the album then EXIF then the time added`() {
        assertEquals(5_000, photo(dateTaken = 5_000).takenAt(taipei) { error("不需要讀取 EXIF") })
        assertEquals(epoch("2026-12-05T01:02:03Z"), photo().takenAt(taipei) { exif("2026:12:05 09:02:03") })
        assertEquals(9_000, photo().takenAt(taipei) { exif() })
    }

    @Test
    fun `the EXIF offset takes precedence over the time zone of the phone`() {
        val time = "2026:12:05 09:02:03"
        assertEquals(epoch("2026-12-05T00:02:03Z"), exif(time, "+09:00").takenAt(taipei))
        assertEquals(epoch("2026-12-05T01:02:03Z"), exif(time, "   :  ").takenAt(taipei))
        assertNull(exif("0000:00:00 00:00:00").takenAt(taipei))
        assertNull(exif("    :  :     :  :  ").takenAt(taipei))
    }

    @Test
    fun `only the start of a period drops its fraction of a second`() {
        val periods = listOf(10_700L..20_300L, 30_000L..Long.MAX_VALUE)
        assertTrue(periods.covers(10_000))
        assertFalse(periods.covers(9_999))
        assertTrue(periods.covers(20_300))
        assertFalse(periods.covers(20_301))
        assertFalse(periods.covers(29_999))
        assertTrue(periods.covers(1_000_000))
        assertFalse(emptyList<LongRange>().covers(1))
    }

    @Test
    fun `full paths become folders relative to the storage root`() {
        val root = "/storage/emulated/0"
        assertEquals("DCIM/Camera/", folderOf("$root/DCIM/Camera/a.jpg", root))
        assertEquals("DCIM/", folderOf("$root/DCIM/a.jpg", root))
        assertEquals("DCIM/100/", folderOf("/storage/1234-ABCD/DCIM/100/a.jpg", root))
        assertEquals("Pictures/DCIM/", folderOf("$root/Pictures/DCIM/a.jpg", root))
        assertEquals("Documents/Jiudge/", folderOf("$root/Documents/Jiudge/", root))
        assertFalse(photo(folder = folderOf("$root/a.jpg", root)).mayBeFromCamera(cameras))
    }
}
