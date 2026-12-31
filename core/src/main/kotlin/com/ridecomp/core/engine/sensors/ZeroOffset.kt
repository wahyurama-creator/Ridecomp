package com.ridecomp.core.engine.sensors

/** How setting the zero of a power meter ended (T38.6). */
public sealed interface ZeroOffsetResult {
    /** [offset] as the meter gives it, only to compare with the last time; null when it does not tell. */
    public data class Done(val offset: Int?) : ZeroOffsetResult

    /** The crank moved, had weight on it, or stood in the wrong place. */
    public data object Refused : ZeroOffsetResult

    /** Asleep, out of reach, in use by another device, or no answer in time. */
    public data object NoAnswer : ZeroOffsetResult

    /** Only its maker's app can do it. */
    public data object Unsupported : ZeroOffsetResult
}

/**
 * Connects to a saved power meter, lets it set its zero ("Start Offset Compensation") and always disconnects and closes
 * the GATT afterwards (resource table 09 §1), at most [BleConfig.ZERO_OFFSET_TIMEOUT_MS] in all.
 */
public interface PowerMeterCalibrator {
    public suspend fun setZero(address: String): ZeroOffsetResult
}

/** Cycling Power Control Point 0x2A66 (04-INTEGRATIONS §A.3). */
public object PowerControlPoint {
    private const val OP_START_OFFSET_COMPENSATION = 0x0C
    private const val OP_RESPONSE = 0x20
    private const val SUCCESS = 0x01
    private const val OP_NOT_SUPPORTED = 0x02
    private const val INVALID_PARAMETER = 0x03
    private const val FAILED = 0x04

    /** 0xFFFF: the meter does not tell its offset. */
    private const val NOT_AVAILABLE = -1

    public val START_OFFSET_COMPENSATION: ByteArray = byteArrayOf(OP_START_OFFSET_COMPENSATION.toByte())

    /** The answer to [START_OFFSET_COMPENSATION]; null for any other or broken packet (SEC-IN-03). */
    public fun parseZeroOffset(bytes: ByteArray): ZeroOffsetResult? {
        val reader = ByteReader(bytes)
        if (reader.uint8() != OP_RESPONSE || reader.uint8() != OP_START_OFFSET_COMPENSATION) return null
        return when (reader.uint8()) {
            SUCCESS -> if (bytes.size == SIZE_WITH_STATUS) {
                // One byte instead of an offset is the reason why there is none.
                ZeroOffsetResult.Refused
            } else {
                ZeroOffsetResult.Done(reader.sint16()?.takeIf { it != NOT_AVAILABLE })
            }
            // There is no parameter to be invalid: a meter that answers this does not know the command either.
            OP_NOT_SUPPORTED, INVALID_PARAMETER -> ZeroOffsetResult.Unsupported
            FAILED -> ZeroOffsetResult.Refused
            else -> null
        }
    }

    private const val SIZE_WITH_STATUS = 4
}
