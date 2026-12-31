package com.bookorbit.feature.reader

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReaderSettingsTest {
    @Test
    fun `settings saved by the previous version still load`() {
        val old = """{"fontSize":21,"lineHeight":1.7,"fontFamily":null,"maxColumnCount":2,"gap":0.05,"justify":false,"isDark":true,"themeName":"sepia","flow":"paginated"}"""
        val s = Json { ignoreUnknownKeys = true }.decodeFromString<ReaderSettings>(old)
        assertEquals(21, s.fontSize)
        assertEquals("sepia", s.themeName)
        assertEquals("auto", s.mode)
        assertNull(s.indent)
        assertEquals("none", s.pageTurn)
    }

    @Test
    fun `auto follows the app and a fixed choice does not`() {
        assertTrue(ReaderSettings(mode = "auto").resolved(appIsDark = true).isDark)
        assertFalse(ReaderSettings(mode = "auto").resolved(appIsDark = false).isDark)
        assertFalse(ReaderSettings(mode = "light").resolved(appIsDark = true).isDark)
        assertTrue(ReaderSettings(mode = "dark").resolved(appIsDark = false).isDark)
    }

    @Test
    fun `a book's own look still uses the shared controls`() {
        val shared = ReaderSettings(fontSize = 14, tapZones = "left", pageTurn = "slide", keepAwake = false)
        val book = ReaderSettings(fontSize = 24, tapZones = "sides").withControlsOf(shared)
        assertEquals(24, book.fontSize)
        assertEquals("left", book.tapZones)
        assertEquals("slide", book.pageTurn)
        assertFalse(book.keepAwake)
    }

    @Test
    fun `relocate carries the page, location and time left`() {
        val e = ReaderBridge.parseEvent("""{"type":"relocate","cfi":"c","fraction":0.5,"chapterTitle":"One","pageLabel":"351","locationNumber":12,"locationTotal":40,"minutesLeft":13}""") as ReaderEvent.Relocate
        assertEquals("351", e.pageLabel)
        assertEquals(12, e.location)
        assertEquals(40, e.locationTotal)
        assertEquals(13, e.minutesLeft)
        val bare = ReaderBridge.parseEvent("""{"type":"relocate","cfi":"c","fraction":0.5,"pageLabel":null,"minutesLeft":null}""") as ReaderEvent.Relocate
        assertNull(bare.pageLabel)
        assertNull(bare.minutesLeft)
    }
}
