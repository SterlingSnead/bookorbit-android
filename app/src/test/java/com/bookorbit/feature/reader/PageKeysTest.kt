package com.bookorbit.feature.reader

import android.view.KeyEvent
import com.bookorbit.core.settings.VolumeKeyMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PageKeysTest {
    private val down = KeyEvent.KEYCODE_VOLUME_DOWN
    private val up = KeyEvent.KEYCODE_VOLUME_UP

    @Test
    fun `volume down goes forward unless reversed or off`() {
        assertEquals(true, PageKeys.direction(down, VolumeKeyMode.ON))
        assertEquals(false, PageKeys.direction(up, VolumeKeyMode.ON))
        assertEquals(false, PageKeys.direction(down, VolumeKeyMode.REVERSED))
        assertEquals(true, PageKeys.direction(up, VolumeKeyMode.REVERSED))
        assertNull(PageKeys.direction(down, VolumeKeyMode.OFF))
        assertNull(PageKeys.direction(KeyEvent.KEYCODE_BACK, VolumeKeyMode.ON))
        // A page-turner's own keys work whatever the volume setting is.
        assertEquals(true, PageKeys.direction(KeyEvent.KEYCODE_PAGE_DOWN, VolumeKeyMode.OFF))
    }

    @Test
    fun `volume works normally when no reader is open`() {
        assertFalse(PageKeys.handle(KeyEvent.ACTION_DOWN, down, 0))
    }

    @Test
    fun `one page per press, and the release is swallowed too`() {
        val turns = mutableListOf<Boolean>()
        val detach = PageKeys.attach({ VolumeKeyMode.ON }) { turns += it }
        assertTrue(PageKeys.handle(KeyEvent.ACTION_DOWN, down, 0))
        assertTrue(PageKeys.handle(KeyEvent.ACTION_DOWN, down, 1))
        assertTrue(PageKeys.handle(KeyEvent.ACTION_DOWN, down, 2))
        assertTrue(PageKeys.handle(KeyEvent.ACTION_UP, down, 0))
        assertEquals(listOf(true), turns)
        detach()
        assertFalse(PageKeys.handle(KeyEvent.ACTION_DOWN, down, 0))
    }

    @Test
    fun `closing an old reader leaves the new one attached`() {
        val oldGone = PageKeys.attach({ VolumeKeyMode.ON }) {}
        var turned = 0
        val newGone = PageKeys.attach({ VolumeKeyMode.ON }) { turned++ }
        oldGone()
        assertTrue(PageKeys.handle(KeyEvent.ACTION_DOWN, up, 0))
        assertEquals(1, turned)
        newGone()
    }

    @Test
    fun `tap layouts`() {
        assertEquals(TapAction.PREVIOUS, tapAction(0.1, "sides"))
        assertEquals(TapAction.MENU, tapAction(0.5, "sides"))
        assertEquals(TapAction.NEXT, tapAction(0.9, "sides"))
        assertEquals(TapAction.NEXT, tapAction(0.5, "right"))
        assertEquals(TapAction.PREVIOUS, tapAction(0.9, "left"))
        assertEquals(TapAction.NEXT, tapAction(0.1, "left"))
        listOf(0.05, 0.5, 0.95).forEach { assertEquals(TapAction.MENU, tapAction(it, "swipe")) }
    }
}
