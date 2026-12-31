package com.bookorbit.app

import android.content.Intent
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * A book another app on this device asked us to open, e.g. a home-screen launcher's "continue
 * reading" cover. Sent as an explicit intent to [MainActivity]:
 *
 *   action  com.bookorbit.action.OPEN_BOOK
 *   bookId  Int
 *   mode    "read" | "pdf" | "comic" | "listen"
 */
data class LaunchTarget(val bookId: Int, val mode: Mode) {
    enum class Mode { READ, PDF, COMIC, LISTEN }

    companion object {
        const val ACTION = "com.bookorbit.action.OPEN_BOOK"
        const val EXTRA_BOOK_ID = "bookId"
        const val EXTRA_MODE = "mode"

        /** Null for anything that is not a well-formed request, so a stray intent just opens the app. */
        fun from(action: String?, bookId: Int, mode: String?): LaunchTarget? {
            if (action != ACTION || bookId <= 0) return null
            val parsed = Mode.entries.firstOrNull { it.name.equals(mode, ignoreCase = true) } ?: return null
            return LaunchTarget(bookId, parsed)
        }

        fun from(intent: Intent?): LaunchTarget? =
            from(intent?.action, intent?.getIntExtra(EXTRA_BOOK_ID, -1) ?: -1, intent?.getStringExtra(EXTRA_MODE))
    }
}

/**
 * Holds the request until the signed-in area can act on it: the intent arrives before the session is
 * restored, and possibly before the user has signed in at all.
 */
object PendingLaunch {
    private val _target = MutableStateFlow<LaunchTarget?>(null)
    val target: StateFlow<LaunchTarget?> = _target.asStateFlow()

    fun offer(target: LaunchTarget?) {
        if (target != null) _target.value = target
    }

    fun consumed(target: LaunchTarget) {
        _target.compareAndSet(target, null)
    }
}
