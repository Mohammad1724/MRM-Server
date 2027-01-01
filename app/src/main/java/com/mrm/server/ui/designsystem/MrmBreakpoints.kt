package com.mrm.server.ui.designsystem

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/**
 * MRM Server layout breakpoints — phase E of the UI audit.
 *
 * Deliberately tiny and dependency-free: the app only needs one decision today
 * (how wide may a column get before a tablet stretches it into unreadable
 * full-width rows), and a whole size-class dependency would be a new moving
 * part for that. The thresholds below follow Material's window size classes so
 * adding `mrmWidthClass()` later is a mechanical step, not a redesign.
 *
 * The window width, not the screen width, is the input: in split-screen and
 * freeform windows the app can be 400dp wide on a 1280dp tablet.
 */
object MrmBreakpoints {
    /** Below this the window is a phone in portrait or a narrow split. */
    const val CompactMaxDp = 599

    /** 600–839dp: a small tablet, a phone in landscape, or a wide split. */
    const val MediumMaxDp = 839

    /**
     * Reading width cap. Above this the content column stops growing and is
     * centred: rows of text and 48dp controls stretched across a 1000dp tablet
     * are harder to scan, not easier. It is a maximum, so every phone renders
     * exactly as before.
     */
    val MaxContentWidth = 720.dp
}

/**
 * The one place the reading-width cap is applied: fill the window, then stop at
 * [MrmBreakpoints.MaxContentWidth] (the parent centres the column). Kept as a
 * modifier so a device test can measure the real rule instead of a copy of it.
 */
fun Modifier.mrmContentWidth(): Modifier =
    widthIn(max = MrmBreakpoints.MaxContentWidth).fillMaxWidth()
