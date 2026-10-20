package com.devop.m_feishin.player

import org.junit.Assert.assertEquals
import org.junit.Test

class UpNextTest {
    @Test
    fun blockAfterCurrentStaysPut() {
        val ids = listOf("a", "cur", "u1", "u2", "b")
        assertEquals(ids, settleUpNext(ids, "cur", listOf("u1", "u2")))
    }

    @Test
    fun pinnedItemBetweenCurrentAndBlockIsKept() {
        val ids = listOf("cur", "p", "u1", "u2", "b")
        assertEquals(ids, settleUpNext(ids, "cur", listOf("u1", "u2")))
    }

    @Test
    fun playingSongBelowBlockMovesBlockAfterIt() {
        val ids = listOf("a", "u1", "u2", "b", "cur", "c")
        assertEquals(
            listOf("a", "b", "cur", "u1", "u2", "c"),
            settleUpNext(ids, "cur", listOf("u1", "u2")),
        )
    }

    @Test
    fun scatteredBlockIsGatheredAfterCurrentInAddedOrder() {
        // e.g. shuffle play order after ExoPlayer inserted new items at random positions
        val ids = listOf("x", "u2", "cur", "y", "u1", "z")
        assertEquals(
            listOf("x", "cur", "u1", "u2", "y", "z"),
            settleUpNext(ids, "cur", listOf("u1", "u2")),
        )
    }

    @Test
    fun replacedQueueKeepsCarriedBlockAtEndWhenAheadOfCurrent() {
        // Mirrors Feishin Play.NOW (no shuffle): default = [...new, ...priority]
        val ids = listOf("n1", "n2", "n3", "u1")
        assertEquals(ids, settleUpNext(ids, "n1", listOf("u1")))
    }

    @Test
    fun songMovedOutOfBlockLeavesUpNext() {
        val ids = listOf("cur", "u1", "a", "b", "u2")
        assertEquals(listOf("u1"), regroupUpNext(ids, "cur", listOf("u1", "u2"), setOf("u2")))
    }

    @Test
    fun songDroppedInsideBlockJoinsUpNext() {
        val ids = listOf("cur", "u1", "m", "u2", "a")
        assertEquals(listOf("u1", "m", "u2"), regroupUpNext(ids, "cur", listOf("u1", "u2"), setOf("m")))
    }

    @Test
    fun songDroppedFarFromBlockStaysInQueue() {
        val ids = listOf("cur", "u1", "a", "m")
        assertEquals(listOf("u1"), regroupUpNext(ids, "cur", listOf("u1"), setOf("m")))
    }
}
