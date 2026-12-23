package io.github.nexgus.jiudge.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class ScreenNavigatorTest {
    private val navigator = ScreenNavigator()
    private val saved = Screen.Stats(StatsTarget.Saved("a-1.jsonl"))

    @Test
    fun emptyUntilFirstScreenIsDecided() {
        assertNull(navigator.current)
        navigator.open(Screen.Files)
        assertNull(navigator.current)
        assertFalse(navigator.close())
    }

    @Test
    fun rootMustBeDownloadOrMap() {
        assertThrows(IllegalArgumentException::class.java) { navigator.reset(Screen.Files) }
    }

    @Test
    fun statsReturnsToTheScreenThatOpenedIt() {
        navigator.reset(Screen.Map)
        navigator.open(Screen.Files)
        navigator.open(saved)
        assertTrue(navigator.close())
        assertEquals(Screen.Files, navigator.current)

        navigator.closeToMap()
        navigator.open(saved)
        navigator.close()
        assertEquals(Screen.Map, navigator.current)
        assertFalse(navigator.close())
    }

    @Test
    fun openingTheSameScreenTwiceKeepsOneLayer() {
        navigator.reset(Screen.Map)
        navigator.open(Screen.Files)
        navigator.open(Screen.Files)
        assertEquals(listOf(Screen.Map, Screen.Files), navigator.stack.value)
    }

    @Test
    fun closeToMapDoesNotLeaveTheDownloadScreen() {
        navigator.reset(Screen.Download)
        navigator.closeToMap()
        assertEquals(Screen.Download, navigator.current)
    }

    @Test
    fun downloadCompletedShowsPreflightAboveTheMap() {
        navigator.reset(Screen.Download)
        navigator.downloadCompleted(showPreflight = true)
        assertEquals(listOf(Screen.Map, Screen.Preflight), navigator.stack.value)

        navigator.downloadCompleted(showPreflight = false)
        assertEquals(listOf<Screen>(Screen.Map), navigator.stack.value)
    }

    @Test
    fun removingPhotosMovesToTheNextOneAndFinallyCloses() {
        navigator.reset(Screen.Map)
        navigator.open(Screen.Photos("a-1.jsonl", listOf("1.jpg", "2.jpg", "3.jpg"), "2.jpg"))
        navigator.photoRemoved("2.jpg")
        assertEquals("3.jpg", (navigator.current as Screen.Photos).current)
        navigator.photoRemoved("3.jpg")
        assertEquals("1.jpg", (navigator.current as Screen.Photos).current)
        navigator.photoRemoved("1.jpg")
        assertEquals(Screen.Map, navigator.current)
    }

    @Test
    fun showPhotoIgnoresPhotosOutsideTheGroup() {
        navigator.reset(Screen.Map)
        navigator.open(Screen.Photos(null, listOf("1.jpg", "2.jpg"), "1.jpg"))
        navigator.showPhoto("9.jpg")
        assertEquals("1.jpg", (navigator.current as Screen.Photos).current)
        navigator.showPhoto("2.jpg")
        assertEquals("2.jpg", (navigator.current as Screen.Photos).current)
    }
}
