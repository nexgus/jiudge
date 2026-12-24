package io.github.nexgus.jiudge.feature.map

import io.github.nexgus.jiudge.core.map.MapCamera
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.mapsforge.core.model.LatLong

/** PIS §5.14 的判定. */
class LocationFollowTest {
    private val follow = LocationFollow()
    private val camera = MapCamera(LatLong(24.0, 121.0), 14.0)
    private val moved = MapCamera(LatLong(24.1, 121.0), 14.0)

    private fun at(
        visible: Boolean,
        edge: Boolean,
        camera: MapCamera = this.camera,
    ) = follow.judge(camera, visible, edge)

    @Test
    fun movesWhenEnteringTheEdge() {
        assertFalse(at(visible = true, edge = false))
        assertTrue(at(visible = true, edge = true))
    }

    @Test
    fun movesWhenLeavingTheScreen() {
        assertFalse(at(visible = true, edge = true))
        assertTrue(at(visible = false, edge = true))
    }

    @Test
    fun staysWhenTheUserMovedTheMapAway() {
        at(visible = true, edge = false)
        assertFalse(at(visible = false, edge = true, camera = moved))
        assertFalse(at(visible = false, edge = true, camera = moved))
        // 走進可見範圍時不移動, 離開過邊緣附近後才恢復.
        assertFalse(at(visible = true, edge = true, camera = moved))
        assertFalse(at(visible = true, edge = false, camera = moved))
        assertTrue(at(visible = true, edge = true, camera = moved))
    }

    @Test
    fun staysWhenTheUserPutTheLocationNearTheEdge() {
        assertFalse(at(visible = true, edge = true))
        assertFalse(at(visible = true, edge = true))
    }

    @Test
    fun rotationDoesNotHideAMove() {
        at(visible = true, edge = false)
        follow.rotated(moved)
        assertTrue(at(visible = true, edge = true, camera = moved))
    }

    @Test
    fun resetForgetsThePreviousSituation() {
        at(visible = true, edge = false)
        follow.reset()
        assertFalse(at(visible = false, edge = true))
    }
}
