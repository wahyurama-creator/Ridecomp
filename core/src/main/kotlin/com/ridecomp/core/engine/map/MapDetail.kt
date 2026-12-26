package com.ridecomp.core.engine.map

/** How much of the names a map shows (T27.7), from least to most. */
public enum class MapDetail { OFF, LIGHT, MEDIUM, FULL }

/** What the rider picked in Settings → Map; stored by name. [detail] is null when the phone decides. */
public enum class MapDetailChoice(public val detail: MapDetail?) {
    AUTO(null),
    LIGHT(MapDetail.LIGHT),
    MEDIUM(MapDetail.MEDIUM),
    FULL(MapDetail.FULL),
    OFF(MapDetail.OFF),
    ;

    public companion object {
        public val DEFAULT: MapDetailChoice = AUTO
    }
}

/** The level a phone can draw without stutter, by its memory (D-273, D-274). */
public object MapDetailRule {
    /** Up to this memory maps name areas only. */
    private const val AREAS_ONLY_MAX_RAM_GB = 3
    private const val BYTES_PER_GB = 1L shl 30

    /** The size on the box: the system keeps a part to itself, so [totalBytes] is rounded up. */
    public fun nominalRamGb(totalBytes: Long): Int = ((totalBytes + BYTES_PER_GB - 1) / BYTES_PER_GB).toInt()

    /** Never more than light: the higher levels are only for riders who pick them. */
    public fun recommended(ramGb: Int): MapDetail =
        if (ramGb <= AREAS_ONLY_MAX_RAM_GB) MapDetail.OFF else MapDetail.LIGHT

    /** What the rider picked, or what suits the phone: areas only while its battery saver is on. */
    public fun resolve(choice: MapDetailChoice, ramGb: Int, isPowerSaveOn: Boolean): MapDetail =
        choice.detail ?: if (isPowerSaveOn) MapDetail.OFF else recommended(ramGb)
}

/** What suits this phone, said in Settings → Map. */
public data class MapDetailAdvice(val ramGb: Int, val detail: MapDetail) {
    /** The map can stutter with [choice] on this phone; the rider may still pick it. */
    public fun isAbove(choice: MapDetailChoice): Boolean = choice.detail?.let { it > detail } == true
}
