package com.bookorbit.feature.reader

enum class TapAction { PREVIOUS, NEXT, MENU }

/** What a tap at [x] (0 is the left edge, 1 the right) does under each tap layout. */
fun tapAction(x: Double, zones: String): TapAction = when (zones) {
    // Held in one hand: most of the page goes forward, a strip at the far side goes back.
    "right" -> if (x < 0.2) TapAction.PREVIOUS else if (x < 0.4) TapAction.MENU else TapAction.NEXT
    "left" -> if (x > 0.8) TapAction.PREVIOUS else if (x > 0.6) TapAction.MENU else TapAction.NEXT
    "swipe" -> TapAction.MENU
    else -> if (x < 0.3) TapAction.PREVIOUS else if (x > 0.7) TapAction.NEXT else TapAction.MENU
}
