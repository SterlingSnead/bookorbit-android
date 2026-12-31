package com.bookorbit.feature.reader

import androidx.annotation.StringRes
import com.bookorbit.R
import kotlinx.serialization.Serializable

/**
 * Render settings for the foliate reader. Field names MUST match what the WebView bridge
 * (assets/reader/bridge.js) reads, since this is serialized straight into the begin/applyStyles
 * payloads. Mirrors the web client's ReaderState.
 */
@Serializable
data class ReaderSettings(
    val fontSize: Int = 16,
    val lineHeight: Double = 1.5,
    val fontFamily: String? = null,
    val maxColumnCount: Int = 2,
    val gap: Double = 0.05,
    val maxInlineSize: Int = 720,
    val maxBlockSize: Int = 1440,
    val justify: Boolean = true,
    val hyphenate: Boolean = true,
    val isDark: Boolean = true,
    val themeName: String = "default",
    val flow: String = "paginated", // "paginated" | "scrolled"
    /** "auto" follows the app's light or dark theme; "light" and "dark" fix it. [isDark] is what results. */
    val mode: String = "auto",
    // Null keeps whatever the book itself asks for. All in em.
    val paragraphSpacing: Double? = null,
    val letterSpacing: Double? = null,
    val wordSpacing: Double? = null,
    val indent: Double? = null,
    // Shown at the page edges while the controls are hidden.
    val showChapter: Boolean = true,
    val showPosition: Boolean = true,
    val showProgressBar: Boolean = false,
    // How the device is used, rather than how a book looks: always shared by every book.
    val pageTurn: String = "none", // "none" | "slide"
    val tapZones: String = "sides", // "sides" | "right" | "left" | "swipe"
    val keepAwake: Boolean = true,
    val controlsOnOpen: Boolean = true,
) {
    /** This look with [device]'s page turning and controls. */
    fun withControlsOf(device: ReaderSettings) = copy(
        pageTurn = device.pageTurn,
        tapZones = device.tapZones,
        keepAwake = device.keepAwake,
        controlsOnOpen = device.controlsOnOpen,
    )

    /** With [isDark] worked out for an app that is currently light or dark. */
    fun resolved(appIsDark: Boolean) = copy(isDark = if (mode == "auto") appIsDark else mode == "dark")
}

val FONT_SIZE_RANGE = 10..32
val LINE_HEIGHT_RANGE = 0.8..3.0

data class FontFamilyOption(@StringRes val label: Int, val value: String?)

val FONT_FAMILIES = listOf(
    FontFamilyOption(R.string.font_original, null),
    FontFamilyOption(R.string.font_serif, "Georgia, \"Times New Roman\", serif"),
    FontFamilyOption(R.string.font_sans, "-apple-system, \"Helvetica Neue\", Arial, sans-serif"),
    FontFamilyOption(R.string.font_monospace, "Menlo, Consolas, monospace"),
)

fun clampFontSize(v: Int): Int = v.coerceIn(FONT_SIZE_RANGE.first, FONT_SIZE_RANGE.last)

fun clampLineHeight(v: Double): Double =
    (Math.round(v * 10) / 10.0).coerceIn(LINE_HEIGHT_RANGE.start, LINE_HEIGHT_RANGE.endInclusive)
