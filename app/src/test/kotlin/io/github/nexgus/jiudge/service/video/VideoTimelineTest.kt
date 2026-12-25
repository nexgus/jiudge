package io.github.nexgus.jiudge.service.video

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VideoTimelineTest {
    @Test
    fun `intro advance and outro follow each other`() {
        val timeline = VideoTimeline(45, emptyList())

        assertEquals(1_350, timeline.frames)
        assertEquals(40.0, timeline.advanceS, 0.0)
        assertEquals(VideoPhase.INTRO, timeline.moment(59).phase)
        timeline.moment(60).run {
            assertEquals(VideoPhase.ADVANCE, phase)
            assertEquals(0.0, advanced, 1e-9)
        }
        assertEquals(VideoPhase.ADVANCE, timeline.moment(1_259).phase)
        timeline.moment(1_260).run {
            assertEquals(VideoPhase.OUTRO, phase)
            assertEquals(40.0, advanced, 0.0)
            assertEquals(0.0, elapsed, 1e-9)
        }
    }

    @Test
    fun `length out of range takes the nearest one`() {
        assertEquals(900, VideoTimeline(5, emptyList()).frames)
        assertEquals(1_800, VideoTimeline(300, emptyList()).frames)
    }

    @Test
    fun `photo stops the advance and adds two seconds`() {
        val timeline = VideoTimeline(30, listOf(0.4))

        assertEquals(960, timeline.frames)
        // 推進段 25 秒, 照片在推進 10 秒處, 即影片第 12 至 14 秒.
        assertNull(timeline.moment(359).photos)
        for (frame in listOf(360, 390, 419)) {
            timeline.moment(frame).run {
                assertNotNull(photos)
                assertEquals(10.0, advanced, 1e-9)
            }
        }
        timeline.moment(420).run {
            assertNull(photos)
            assertEquals(10.0, advanced, 1e-9)
        }
        assertEquals(1.0, timeline.moment(390).photos!!.zoom, 0.0)
        assertEquals(0.5, timeline.moment(366).photos!!.zoom, 1e-9)
        assertEquals(0.5, timeline.moment(414).photos!!.zoom, 1e-9)
    }

    @Test
    fun `photos less than one second apart are shown in succession`() {
        // 推進段 25 秒, 相隔 0.75 秒與 1.25 秒.
        val timeline = VideoTimeline(30, listOf(0.40, 0.43, 0.48))

        assertEquals(900 + 180, timeline.frames)
        val first = timeline.moment(360 + 30).photos!!
        assertEquals(listOf(0), first.layers.map { it.photo })
        val joint = timeline.moment(360 + 63).photos!!
        assertEquals(listOf(0, 1), joint.layers.map { it.photo })
        assertEquals(1.0, joint.layers.sumOf { it.alpha }, 1e-9)
        assertEquals(1.0, joint.zoom, 0.0)
        val second = timeline.moment(360 + 90).photos!!
        assertEquals(listOf(1), second.layers.map { it.photo })
        // 第三張另成一組, 之前繼續推進.
        timeline.moment(360 + 121).run {
            assertNull(photos)
            assertTrue(advanced > 10.0 && advanced < 12.0)
        }
        assertEquals(12.0, timeline.moment(540 + 10).advanced, 1e-9)
    }

    @Test
    fun `photos at both ends are shown inside the advance`() {
        val timeline = VideoTimeline(30, listOf(0.0, 1.0))

        assertEquals(0.0, timeline.moment(61).advanced, 0.0)
        assertNotNull(timeline.moment(61).photos)
        // 第二張在推進的終點, 其後為片尾.
        val last = 60 + 60 + 750 + 30
        assertEquals(25.0, timeline.moment(last).advanced, 1e-9)
        assertNotNull(timeline.moment(last).photos)
        assertEquals(VideoPhase.OUTRO, timeline.moment(60 + 60 + 750 + 60).phase)
        assertEquals(1_020, timeline.frames)
    }

    @Test
    fun `a described photo stays long enough to read the description`() {
        assertEquals(2.0, VideoTimeline.photoSeconds(null), 0.0)
        assertEquals(2.2, VideoTimeline.photoSeconds("花"), 0.0)
        assertEquals(3.0, VideoTimeline.photoSeconds("字".repeat(9)), 0.0)
        assertEquals(3.2, VideoTimeline.photoSeconds("字".repeat(10)), 0.0)
        assertEquals(4.0, VideoTimeline.photoSeconds("字".repeat(18)), 0.0)
        assertEquals(8.7, VideoTimeline.photoSeconds("字".repeat(60)), 0.0)
        // 使用者看到的一個字, 不是一個字元.
        assertEquals(3.0, VideoTimeline.photoSeconds("⛰".repeat(8) + "e\u0301"), 0.0)
    }

    @Test
    fun `the total length is rounded up to whole seconds`() {
        assertEquals(45, VideoTimeline.totalSeconds(45, emptyList()))
        assertEquals(49, VideoTimeline.totalSeconds(45, listOf(null, null)))
        assertEquals(58, VideoTimeline.totalSeconds(45, listOf("字".repeat(60), "字".repeat(18))))
        // 10 張各 2.2 秒, 相加恰為整秒.
        assertEquals(67, VideoTimeline.totalSeconds(45, List(10) { "花" }))
        val descriptions = listOf(null, "字".repeat(60), "花")
        val timeline = VideoTimeline(45, listOf(0.1, 0.5, 0.9), descriptions.map(VideoTimeline::photoSeconds))
        assertEquals(((45 + 2 + 8.7 + 2.2) * 30).toInt(), timeline.frames)
        assertEquals(58, VideoTimeline.totalSeconds(45, descriptions))
    }

    @Test
    fun `the advance resumes after each photo has taken its own time`() {
        val timeline = VideoTimeline(30, listOf(0.4, 0.8), listOf(8.7, 2.0))

        assertNull(timeline.moment(359).photos)
        assertNotNull(timeline.moment(360 + 260).photos)
        assertNull(timeline.moment(360 + 262).photos)
        // 第二張在推進 20 秒處.
        assertNull(timeline.moment(360 + 261 + 299).photos)
        assertNotNull(timeline.moment(360 + 261 + 301).photos)
        assertEquals(20.0, timeline.moment(360 + 261 + 301).advanced, 1e-9)
    }

    @Test
    fun `the description appears at the end of the zoom in and leaves at the start of the zoom out`() {
        val seconds = 4.0
        val timeline = VideoTimeline(30, listOf(0.4), listOf(seconds))

        fun textAt(second: Double) =
            timeline
                .moment(360 + (second * 30).toInt())
                .photos!!
                .layers
                .single()
                .textAlpha
        assertEquals(0.0, textAt(0.2), 1e-9)
        assertEquals(0.5, textAt(0.3), 1e-9)
        assertEquals(1.0, textAt(0.4), 1e-9)
        assertEquals(1.0, textAt(seconds - 0.4), 1e-9)
        assertEquals(0.5, textAt(seconds - 0.3), 1e-9)
        assertEquals(0.0, textAt(seconds - 0.2), 1e-9)
    }

    @Test
    fun `descriptions of photos in succession follow their own photo`() {
        val timeline = VideoTimeline(30, listOf(0.40, 0.42), listOf(4.0, 3.0))

        // 第一張縮回之前即換為第二張, 因此描述在換圖時才淡出.
        val before = timeline.moment(360 + 114).photos!!
        assertEquals(listOf(0 to 1.0), before.layers.map { it.photo to it.textAlpha })
        val joint = timeline.moment(360 + 123).photos!!
        assertEquals(listOf(0, 1), joint.layers.map { it.photo })
        for (layer in joint.layers) assertEquals(layer.alpha, layer.textAlpha, 1e-9)
        assertTrue(joint.layers.all { it.textAlpha > 0 })
        assertEquals(1.0, joint.zoom, 0.0)
        assertEquals(
            listOf(1),
            timeline
                .moment(360 + 200)
                .photos!!
                .layers
                .map { it.photo },
        )
        assertNull(timeline.moment(360 + 211).photos)
    }

    @Test
    fun `the readouts give way to photos and stay hidden between photos in succession`() {
        // 前兩張接連顯示, 第 12 至 18 秒; 第三張沒有描述.
        val timeline = VideoTimeline(30, listOf(0.40, 0.42, 0.8), listOf(4.0, 2.0, 2.0))

        fun alphaAt(frame: Int) = timeline.moment(frame).readoutAlpha
        assertEquals(0.0, alphaAt(30), 0.0)
        assertEquals(1.0, alphaAt(359), 0.0)
        assertEquals(1.0, alphaAt(360), 1e-9)
        assertEquals(0.5, alphaAt(366), 1e-9)
        for (frame in 372..(540 - 12)) assertEquals(0.0, alphaAt(frame), 1e-9)
        assertEquals(0.5, alphaAt(540 - 6), 1e-9)
        assertEquals(1.0, alphaAt(541), 1e-9)
        // 第三張在推進 20 秒處.
        assertEquals(0.0, alphaAt(60 + 600 + 180 + 30), 1e-9)
        assertEquals(1_140, timeline.frames)
    }
}
