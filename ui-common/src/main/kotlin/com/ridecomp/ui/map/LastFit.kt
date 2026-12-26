package com.ridecomp.ui.map

/**
 * What the camera was last fitted to. A map that only changes its style (names, theme, connection) then stays where the
 * rider moved it (T27.7).
 */
internal class LastFit {
    private var shown: Any? = null

    /** True once for each new [target]. */
    fun isNew(target: Any): Boolean = (target != shown).also { shown = target }
}
