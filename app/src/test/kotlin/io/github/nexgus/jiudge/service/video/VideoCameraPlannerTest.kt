package io.github.nexgus.jiudge.service.video

import io.github.nexgus.jiudge.core.paths.SavedPath
import io.github.nexgus.jiudge.core.paths.parts
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.acos
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.sin

class VideoCameraPlannerTest {
    private class Planned(
        val route: VideoRoute,
        val timeline: VideoTimeline,
        val cameras: VideoCameras,
    ) {
        fun camera(frame: Int): Camera = cameras.at(timeline.moment(frame))

        fun position(frame: Int): Vec3 = route.positionAt(timeline.moment(frame).advanced / timeline.advanceS)
    }

    private fun plan(
        path: SavedPath,
        grid: TerrainGrid,
    ): Planned {
        val samples = RouteSamples.of(path.parts(), LocalPlane(ORIGIN))
        val route = VideoRoute(samples, grid)
        val timeline = VideoTimeline(30, emptyList())
        val planner = VideoCameraPlanner(route, grid, chaseDistance(samples), timeline.advanceS)
        return Planned(route, timeline, runBlocking { planner.plan(INTRO, OUTRO, Dispatchers.Default) })
    }

    private val loop =
        recorded(
            List(181) {
                val angle = it * PI / 90
                Triple(800 * sin(angle), 800 * cos(angle), it * 10)
            },
        )

    /** 中央為山, 環形的軌跡繞行山腰. */
    private val hill = terrain(24_000.0) { x, z -> 700 * exp(-(x * x + z * z) / (2 * 700.0 * 700.0)) }

    @Test
    fun `position stays in the picture and in sight on a hillside`() {
        val planned = plan(loop, hill)
        for (frame in 60 until planned.timeline.frames - 90) {
            val camera = planned.camera(frame)
            val at = camera.project(planned.position(frame))
            assertTrue("$frame $at", at.depth > 0 && at.x in 0.0..1_080.0 && at.y in 0.0..1_920.0)
            // 片頭的視角轉為推進的視角之後.
            if (frame >= 60 + 54) assertTrue("$frame", !hill.hides(camera.eye, planned.position(frame), 20.0))
        }
    }

    @Test
    fun `camera never flips`() {
        val planned = plan(loop, hill)
        for (frame in 1 until planned.timeline.frames) {
            val turn = planned.camera(frame - 1).forward dot planned.camera(frame).forward
            assertTrue("$frame", acos(turn.coerceAtMost(1.0)) < 5 * PI / 180)
        }
    }

    @Test
    fun `whole route fits the area given for the intro and the outro`() {
        val paths =
            listOf(
                loop,
                recorded(listOf(Triple(-3_000.0, 0.0, 0), Triple(0.0, 200.0, 900), Triple(3_000.0, 0.0, 1_800))),
                recorded(
                    listOf(Triple(0.0, -900.0, 0), Triple(0.0, 0.0, 10)),
                    listOf(Triple(500.0, 700.0, 900), Triple(900.0, 700.0, 990)),
                ),
            )
        for (path in paths) {
            val planned = plan(path, hill)
            for ((camera, area) in listOf(planned.cameras.intro to INTRO, planned.cameras.outro to OUTRO)) {
                for (at in planned.route.points.map(camera::project)) {
                    assertTrue("$at $area", at.x in area.left - 2..area.right + 2 && at.y in area.top - 2..area.bottom + 2)
                }
            }
        }
    }

    @Test
    fun `steep descent is looked at from where the slope is visible`() {
        // 往東下降, 坡度 0.4.
        val slope = terrain(24_000.0) { x, _ -> maxOf(0.0, 1_500 - x * 0.4) }
        val planned = plan(recorded(listOf(Triple(-1_000.0, 0.0, 0), Triple(1_000.0, 0.0, 3_000))), slope)
        val length = hypot(0.4 * HEIGHT_SCALE, 1.0)
        val normal = Vec3(0.4 * HEIGHT_SCALE / length, 1 / length, 0.0)
        for (frame in 60 + 60 until planned.timeline.frames - 90) {
            val toEye = (planned.camera(frame).eye - planned.position(frame)).normalized()
            assertTrue("$frame ${toEye dot normal}", toEye dot normal >= 0.5)
        }
    }

    @Test
    fun `route of a single place has a still camera`() {
        for (points in listOf(1, 30)) {
            val planned = plan(recorded(List(points) { Triple(0.0, 0.0, it) }), hill)
            val at = planned.camera(400).project(planned.position(400))

            assertTrue("$at", at.x in 0.0..1_080.0 && at.y in 0.0..1_920.0)
            assertEquals(0.0, (planned.camera(400).eye - planned.camera(500).eye).length, 1.0)
        }
    }

    @Test
    fun `last frame shows the view of the outro`() {
        val planned = plan(loop, hill)

        assertEquals(0.0, (planned.camera(planned.timeline.frames - 1).eye - planned.cameras.outro.eye).length, 1e-6)
    }

    private companion object {
        val INTRO = Area(110.0, 500.0, 970.0, 1_500.0)
        val OUTRO = Area(110.0, 410.0, 970.0, 1_180.0)
    }
}
