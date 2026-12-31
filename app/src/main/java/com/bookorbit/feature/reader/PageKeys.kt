package com.bookorbit.feature.reader

import android.view.KeyEvent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import com.bookorbit.core.settings.VolumeKeyMode

/**
 * Turns pages with the volume buttons (and a page-turner's Page Up / Page Down keys) while a reader is
 * on screen. The activity offers every key press here first; with no reader open, or with the setting
 * off, the volume buttons do their normal job.
 */
object PageKeys {
    private class Reader(val mode: () -> VolumeKeyMode, val turn: (forward: Boolean) -> Unit)

    private var reader: Reader? = null

    /** Whether [keyCode] goes forward (true), back (false) or isn't a page key (null). */
    fun direction(keyCode: Int, mode: VolumeKeyMode): Boolean? = when (keyCode) {
        KeyEvent.KEYCODE_PAGE_DOWN -> true
        KeyEvent.KEYCODE_PAGE_UP -> false
        KeyEvent.KEYCODE_VOLUME_DOWN -> if (mode == VolumeKeyMode.OFF) null else mode == VolumeKeyMode.ON
        KeyEvent.KEYCODE_VOLUME_UP -> if (mode == VolumeKeyMode.OFF) null else mode == VolumeKeyMode.REVERSED
        else -> null
    }

    /** True when the press was used. The release is used too, or the system would still show its volume panel. */
    fun handle(action: Int, keyCode: Int, repeatCount: Int): Boolean {
        val open = reader ?: return false
        val forward = direction(keyCode, open.mode()) ?: return false
        // One page per press: holding the button must not race through the book.
        if (action == KeyEvent.ACTION_DOWN && repeatCount == 0) open.turn(forward)
        return true
    }

    /** Registers a reader; run the result to unregister it. A newer reader is never removed by an older one. */
    fun attach(mode: () -> VolumeKeyMode, turn: (forward: Boolean) -> Unit): () -> Unit {
        val mine = Reader(mode, turn)
        reader = mine
        return { if (reader === mine) reader = null }
    }
}

@Composable
fun PageKeysEffect(mode: VolumeKeyMode, onTurn: (forward: Boolean) -> Unit) {
    val currentMode by rememberUpdatedState(mode)
    val currentTurn by rememberUpdatedState(onTurn)
    DisposableEffect(Unit) {
        val detach = PageKeys.attach({ currentMode }, { currentTurn(it) })
        onDispose { detach() }
    }
}
