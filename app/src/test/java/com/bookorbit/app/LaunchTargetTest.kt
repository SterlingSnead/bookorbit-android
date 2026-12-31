package com.bookorbit.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LaunchTargetTest {
    @Test
    fun `parses a book request`() {
        assertEquals(LaunchTarget(42, LaunchTarget.Mode.LISTEN), LaunchTarget.from(LaunchTarget.ACTION, 42, "listen"))
        assertEquals(LaunchTarget(7, LaunchTarget.Mode.READ), LaunchTarget.from(LaunchTarget.ACTION, 7, "read"))
    }

    @Test
    fun `ignores anything malformed`() {
        assertNull(LaunchTarget.from("android.intent.action.MAIN", 42, "read"))
        assertNull(LaunchTarget.from(LaunchTarget.ACTION, -1, "read"))
        assertNull(LaunchTarget.from(LaunchTarget.ACTION, 42, "delete"))
        assertNull(LaunchTarget.from(LaunchTarget.ACTION, 42, null))
    }
}
