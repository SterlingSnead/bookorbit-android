package com.bookorbit.ui.components

import com.bookorbit.core.model.BookCard
import com.bookorbit.feature.bookdetail.secondsLeft
import com.bookorbit.feature.dashboard.carouselBooks
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CarouselTest {
    private fun book(id: Int) = BookCard(id = id, addedAt = "")

    @Test
    fun `the fan wraps round, two each side of the front`() {
        assertEquals(listOf(0f, 1f, 2f, -2f, -1f), (0 until 5).map { CarouselMath.offset(it, 0f, 5) })
        assertEquals(listOf(1f, 2f, -2f, -1f, 0f), (0 until 5).map { CarouselMath.offset(it, 4f, 5) })
        assertEquals(0f, CarouselMath.offset(0, 0f, 1))
    }

    @Test
    fun `the front card is found however far it has been swiped`() {
        assertEquals(0, CarouselMath.front(5f, 5))
        assertEquals(4, CarouselMath.front(-1f, 5))
        assertEquals(2, CarouselMath.front(1.6f, 5))
    }

    @Test
    fun `a short swipe moves one card and a nudge springs back`() {
        assertEquals(1, CarouselMath.settle(0, 0.3f))
        assertEquals(-1, CarouselMath.settle(0, -0.3f))
        assertEquals(0, CarouselMath.settle(0, 0.1f))
        assertEquals(2, CarouselMath.settle(0, 2.1f))
    }

    @Test
    fun `reading and listening take turns, each book once`() {
        val ids = carouselBooks(listOf(1, 2, 3, 4).map(::book), listOf(2, 9).map(::book)).map { it.id }
        assertEquals(listOf(1, 2, 9, 3, 4), ids)
        assertEquals(5, carouselBooks((1..9).map(::book), emptyList()).size)
        assertEquals(emptyList<Int>(), carouselBooks(emptyList(), emptyList()).map { it.id })
    }

    @Test
    fun `time left needs enough reading to go on`() {
        assertEquals(3600L, secondsLeft(50.0, 3600.0))
        assertNull(secondsLeft(1.0, 3600.0))
        assertNull(secondsLeft(50.0, 60.0))
        assertNull(secondsLeft(100.0, 3600.0))
    }
}
