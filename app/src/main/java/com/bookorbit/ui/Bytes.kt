package com.bookorbit.ui

/** A file size the way the server shows it: decimal units, one decimal place from a megabyte up. */
fun formatSize(bytes: Long): String = when {
    bytes >= 1_000_000_000_000 -> "%.2f TB".format(bytes / 1e12)
    bytes >= 1_000_000_000 -> "%.1f GB".format(bytes / 1e9)
    bytes >= 1_000_000 -> "%.1f MB".format(bytes / 1e6)
    bytes > 0 -> "%d KB".format((bytes / 1_000).coerceAtLeast(1))
    else -> "0 MB"
}
