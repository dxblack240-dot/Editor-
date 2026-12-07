package com.contoh.editor.ui

/** mm:ss.mmm untuk timecode. */
fun formatTimecode(ms: Long): String {
    val m = ms / 60_000
    val s = (ms / 1000) % 60
    val milli = ms % 1000
    return "%02d:%02d.%03d".format(m, s, milli)
}
