package com.mrm.server.ui.designsystem

import android.provider.Settings
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext

/**
 * MRM Server motion system — phase D of the UI audit.
 *
 * Purpose before decoration: motion explains where a screen came from and what
 * changed. Three durations only, so timing is consistent everywhere; nothing
 * bounces, nothing glows, and no animation loops for its own sake.
 *
 * Every animation in the app must ask [mrmMotionEnabled] first. Android's
 * "remove animations" accessibility setting (and Developer options' animator
 * scale at 0) must turn motion off, not merely speed it up: a looping
 * indeterminate bar still moves for someone who asked for no motion. Before
 * this file, three screens read the setting themselves and the three shimmer
 * bars in the home/update flows ignored it completely.
 */
object MrmMotion {
    /** Press feedback and colour/alpha changes. */
    const val Fast = 150

    /** The default: screen transitions, expanding panels, content swaps. */
    const val Base = 250

    /** A deliberate, larger move (sheet, wizard step). */
    const val Slow = 400

    val Standard = FastOutSlowInEasing
    val Enter = LinearOutSlowInEasing
}

/**
 * True when the system asks for motion. Read once per composition: the setting
 * only changes by leaving the app, which rebuilds the Activity anyway.
 */
@Composable
fun mrmMotionEnabled(): Boolean {
    val context = LocalContext.current
    return remember(context) {
        Settings.Global.getFloat(
            context.contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            1f
        ) > 0f
    }
}

/** [durationMillis] when motion is allowed, 0 when it is not. */
@Composable
fun mrmDuration(durationMillis: Int): Int = if (mrmMotionEnabled()) durationMillis else 0

/**
 * Enter/exit for a screen change: the new screen slides in a short distance from
 * the end edge (the RTL-aware direction a forward step reads as) while the old
 * one fades out slightly. With motion disabled both are instant cuts, which is
 * exactly the behaviour the app had before this phase.
 */
fun mrmScreenTransition(motionEnabled: Boolean): ContentTransform {
    if (!motionEnabled) return ContentTransform(EnterTransition.None, ExitTransition.None)
    return ContentTransform(
        targetContentEnter = fadeIn(tween(MrmMotion.Base, easing = MrmMotion.Enter)) +
            slideInHorizontally(tween(MrmMotion.Base, easing = MrmMotion.Standard)) { width -> width / 14 },
        initialContentExit = fadeOut(tween(MrmMotion.Fast, easing = MrmMotion.Standard)) +
            slideOutHorizontally(tween(MrmMotion.Base, easing = MrmMotion.Standard)) { width -> -width / 14 }
    )
}
