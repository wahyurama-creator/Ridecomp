package com.ridecomp.ui.theme

import androidx.compose.animation.core.TweenSpec
import androidx.compose.animation.core.tween

/** Durations of the few animations off the ride screen. The phone's "remove animations" setting makes them instant. */
object RideCompMotion {
    /** One picture, text or colour turning into another. */
    const val FADE_MS = 250

    fun <T> fade(): TweenSpec<T> = tween(FADE_MS)
}
