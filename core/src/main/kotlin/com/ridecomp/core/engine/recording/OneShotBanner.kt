package com.ridecomp.core.engine.recording

import com.ridecomp.core.config.ReminderConfig

/**
 * A ride alert shown once in the shared banner slot: it goes away by itself or when acknowledged. Another banner
 * taking the slot only hides it ([yieldSlot]): it comes back when the slot is free again (T21.3, T26.2).
 */
internal class OneShotBanner {
    var isPending: Boolean = false
        private set

    /** Does not change while the banner stays on screen: a change wakes a dimmed screen. */
    var shownAtMs: Long? = null
        private set
    private var countsFromMs = 0L

    fun show(nowMs: Long) {
        isPending = true
        appear(nowMs)
    }

    /** Called while pending and nothing else owns the slot. */
    fun onTick(nowMs: Long) {
        if (shownAtMs == null) appear(nowMs)
        if (nowMs - countsFromMs >= ReminderConfig.AUTO_DISMISS_MS) dismiss()
    }

    /** Stays on screen, its time starting again: called each second of a break. */
    fun hold(nowMs: Long) {
        if (!isPending) return
        if (shownAtMs == null) appear(nowMs)
        countsFromMs = nowMs
    }

    fun yieldSlot() {
        shownAtMs = null
    }

    /** True when it was on screen; one waiting behind another banner is not dismissed unseen. */
    fun acknowledge(): Boolean = (shownAtMs != null).also { isShown -> if (isShown) dismiss() }

    private fun appear(nowMs: Long) {
        shownAtMs = nowMs
        countsFromMs = nowMs
    }

    fun dismiss() {
        isPending = false
        shownAtMs = null
    }
}
