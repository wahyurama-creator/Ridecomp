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

        /** The choice that keeps [detail] on any phone. */
        public fun of(detail: MapDetail): MapDetailChoice = entries.first { it.detail == detail }
    }
}

/** Which level suits a phone, by its memory (D-273, D-274, D-275). */
public object MapDetailRule {
    private const val BYTES_PER_GB = 1L shl 30

    /** Any phone draws area names. */
    private const val OFF_MIN_RAM_GB = 0
    private const val LIGHT_MIN_RAM_GB = 4

    /** Estimates: only a 4 GB emulator was measured (D-275). */
    private const val MEDIUM_MIN_RAM_GB = 6
    private const val FULL_MIN_RAM_GB = 6

    /** The size on the box: the system keeps a part to itself, so [totalBytes] is rounded up. */
    public fun nominalRamGb(totalBytes: Long): Int = ((totalBytes + BYTES_PER_GB - 1) / BYTES_PER_GB).toInt()

    /** From this memory [detail] should not stutter. The advice, the badge and the warning all read it here. */
    public fun minimumRamGb(detail: MapDetail): Int = when (detail) {
        MapDetail.OFF -> OFF_MIN_RAM_GB
        MapDetail.LIGHT -> LIGHT_MIN_RAM_GB
        MapDetail.MEDIUM -> MEDIUM_MIN_RAM_GB
        MapDetail.FULL -> FULL_MIN_RAM_GB
    }

    /** Never more than light: the higher levels are only for riders who pick them. */
    public fun recommended(ramGb: Int): MapDetail = if (ramGb >= LIGHT_MIN_RAM_GB) MapDetail.LIGHT else MapDetail.OFF

    /** What the rider picked, or what suits the phone: areas only while its battery saver is on. */
    public fun resolve(choice: MapDetailChoice, ramGb: Int, isPowerSaveOn: Boolean): MapDetail =
        choice.detail ?: if (isPowerSaveOn) MapDetail.OFF else recommended(ramGb)
}

/** What this phone can handle, said in Settings → Map. [ramGb] is null when the phone does not tell. */
public data class MapDetailAdvice(val ramGb: Int?, val isPowerSaveOn: Boolean = false) {
    /** The level that suits the phone. */
    val suited: MapDetail get() = ramGb?.let(MapDetailRule::recommended) ?: MapDetail.OFF

    /** The level maps show with [choice] now. */
    public fun levelOf(choice: MapDetailChoice): MapDetail = MapDetailRule.resolve(choice, ramGb ?: 0, isPowerSaveOn)

    /** Whether [detail] should draw without stutter; null when the memory is unknown. */
    public fun isSuited(detail: MapDetail): Boolean? = ramGb?.let { it >= MapDetailRule.minimumRamGb(detail) }
}
