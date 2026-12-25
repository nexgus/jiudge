package io.github.nexgus.jiudge.app

import io.github.nexgus.jiudge.core.paths.PhotoKey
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
        navigator.open(Screen.Photos("a-1.jsonl", listOf(photo(1), photo(2), photo(3)), photo(2)))
        navigator.photoRemoved(photo(2))
        assertEquals(photo(3), (navigator.current as Screen.Photos).current)
        navigator.photoRemoved(photo(3))
        assertEquals(photo(1), (navigator.current as Screen.Photos).current)
        navigator.photoRemoved(photo(1))
        assertEquals(Screen.Map, navigator.current)
    }

    @Test
    fun showPhotoIgnoresPhotosOutsideTheGroup() {
        navigator.reset(Screen.Map)
        navigator.open(Screen.Photos(null, listOf(photo(1), photo(2)), photo(1)))
        navigator.showPhoto(photo(9))
        assertEquals(photo(1), (navigator.current as Screen.Photos).current)
        navigator.showPhoto(photo(2))
        assertEquals(photo(2), (navigator.current as Screen.Photos).current)
    }

    @Test
    fun renamingAFileUpdatesEveryScreenThatShowsIt() {
        navigator.reset(Screen.Map)
        val photos = Screen.Photos("a-1.jsonl", listOf(photo(1), photo(2)), photo(2))
        navigator.open(saved)
        navigator.open(photos)
        navigator.renamed("x.jsonl", "y.jsonl")
        assertEquals(listOf(Screen.Map, saved, photos), navigator.stack.value)
        navigator.renamed("a-1.jsonl", "b-1.jsonl")
        val renamed = listOf(Screen.Map, Screen.Stats(StatsTarget.Saved("b-1.jsonl")), photos.copy(file = "b-1.jsonl"))
        assertEquals(renamed, navigator.stack.value)
    }

    private fun photo(number: Int) = PhotoKey("$number.jpg", number * 1_000L)
}
