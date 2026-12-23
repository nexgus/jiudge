package io.github.nexgus.jiudge.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SnackbarQueueTest {
    private val queue = SnackbarQueue()

    private fun texts() = queue.messages.value.map { it.text }

    @Test
    fun messagesAreShownInCallOrder() {
        queue.show("甲")
        queue.show("乙")
        assertEquals(listOf("甲", "乙"), texts())
        queue.dismiss(
            queue.messages.value
                .first()
                .id,
        )
        assertEquals(listOf("乙"), texts())
    }

    @Test
    fun sameTextGetsDistinctIds() {
        repeat(2) { queue.show("甲", SnackbarAction("復原") {}) }
        queue.dismiss(
            queue.messages.value
                .first()
                .id,
        )
        assertEquals(listOf("甲"), texts())
    }

    @Test
    fun durationDependsOnAction() {
        queue.show("甲")
        queue.show("乙", SnackbarAction("復原") {})
        assertEquals(listOf(4_000L, 8_000L), queue.messages.value.map { it.durationMillis })
    }

    @Test
    fun actionRunsOnlyOnce() {
        var count = 0
        queue.show("甲", SnackbarAction("復原") { count++ })
        val id =
            queue.messages.value
                .first()
                .id
        queue.performAction(id)
        queue.performAction(id)
        assertEquals(1, count)
        assertTrue(texts().isEmpty())
    }

    @Test
    fun dismissedMessageDoesNotRunAction() {
        var count = 0
        queue.show("甲", SnackbarAction("復原") { count++ })
        val id =
            queue.messages.value
                .first()
                .id
        queue.dismiss(id)
        queue.performAction(id)
        assertEquals(0, count)
    }

    @Test
    fun repeatedMessageWithoutActionIsShownOnce() {
        listOf("甲", "甲", "乙", "甲").forEach { queue.show(it) }
        assertEquals(listOf("甲", "乙", "甲"), texts())
    }
}
