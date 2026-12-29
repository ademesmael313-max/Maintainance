package com.upkeep.app.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FreeTierTest {

    @Test
    fun `a free library fills up at the limit`() {
        assertTrue(FreeTier.allowsNewItem(isPro = false, itemCount = 0))
        assertTrue(FreeTier.allowsNewItem(isPro = false, itemCount = FreeTier.ITEM_LIMIT - 1))
        assertFalse(FreeTier.allowsNewItem(isPro = false, itemCount = FreeTier.ITEM_LIMIT))
    }

    @Test
    fun `the unlock removes the limit rather than raising it`() {
        assertTrue(FreeTier.allowsNewItem(isPro = true, itemCount = FreeTier.ITEM_LIMIT))
        assertTrue(FreeTier.allowsNewItem(isPro = true, itemCount = 5_000))
        assertNull(FreeTier.remaining(isPro = true, itemCount = 5_000))
    }

    @Test
    fun `remaining never goes negative for a library that shrank after the limit changed`() {
        assertEquals(0, FreeTier.remaining(isPro = false, itemCount = FreeTier.ITEM_LIMIT + 3))
        assertEquals(2, FreeTier.remaining(isPro = false, itemCount = FreeTier.ITEM_LIMIT - 2))
    }
}
