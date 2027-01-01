package com.ridecomp.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

/** Colours of a medal from its edge to its middle. */
@Immutable
data class MedalPalette(
    val edge: Color,
    val ring: Color,
    val face: Color,
    val highlight: Color,
    val ink: Color,
    /** A light half over the face; not at night. */
    val hasSheen: Boolean = true,
    /** The flag on a summit. */
    val flag: Color = SummitFlag,
)

private val SummitFlag = Color(0xFFD8381E)

/** The medals (D-378): the same on both themes, but for the ones still to get. */
object MedalColors {
    val Bronze =
        MedalPalette(Color(0xFF7C4020), Color(0xFFA9592C), Color(0xFFCF8048), Color(0xFFEEB488), Color(0xFF351707))
    val Silver =
        MedalPalette(Color(0xFF66717C), Color(0xFF8D99A5), Color(0xFFB9C4CE), Color(0xFFEAF0F5), Color(0xFF1C242C))
    val Gold =
        MedalPalette(Color(0xFF9A6800), Color(0xFFCF9407), Color(0xFFF4BD1C), Color(0xFFFFE38A), Color(0xFF3A2600))
    val Dawn =
        MedalPalette(Color(0xFF8A2F3C), Color(0xFFC24A3F), Color(0xFFF2894A), Color(0xFFFFD58A), Color(0xFF40131F))
    val Night = MedalPalette(
        edge = Color(0xFF1B2858),
        ring = Color(0xFF2C3F86),
        face = Color(0xFF1B2760),
        highlight = Color(0xFFF6E3A1),
        ink = Color(0xFF0C1233),
        hasSheen = false,
    )
    val Year =
        MedalPalette(Color(0xFF0C5A6B), Color(0xFF148396), Color(0xFF1FA6B8), Color(0xFFB8F1F2), Color(0xFF04262E))
    val Bike =
        MedalPalette(Color(0xFF8F3A08), Color(0xFFC9530F), Color(0xFFFC6A1E), Color(0xFFFFB384), Color(0xFF2B0F00))
    val Secret =
        MedalPalette(Color(0xFF4B2A7D), Color(0xFF6C3FB0), Color(0xFF8B5AD6), Color(0xFFD9C2FF), Color(0xFF1F0D3D))

    /** Still to get. */
    fun locked(isDark: Boolean): MedalPalette = if (isDark) LockedDark else LockedLight

    /** New and not opened yet. */
    fun closed(isDark: Boolean): MedalPalette = locked(isDark).copy(highlight = Bike.face, hasSheen = false)

    private val LockedDark = MedalPalette(
        edge = Color(0xFF3D3D3D),
        ring = Color(0xFF262626),
        face = Color(0xFF1A1A1A),
        highlight = Color(0xFF3A3A3A),
        ink = Color(0xFF808080),
        flag = Color(0xFF808080),
    )
    private val LockedLight = MedalPalette(
        edge = Color(0xFFCFCFCF),
        ring = Color(0xFFDEDEDE),
        face = Color(0xFFE9E9E9),
        highlight = Color(0xFFF6F6F6),
        ink = Color(0xFF767676),
        flag = Color(0xFF767676),
    )
}

/** Colours of a shield: [picture] has its edge, sky (face), ground (ring), light (highlight), ink and accent (flag). */
@Immutable
data class ShieldPalette(val rim: Color, val picture: MedalPalette)

/** The badges of places (T39.10b): each place has colours of its own in the same golden frame. */
object ShieldColors {
    private val Edge = Color(0xFF5F4A1C)
    private val Rim = Color(0xFFD9B45C)

    /** Every place of a city. */
    val WholeCity = ShieldPalette(
        rim = Color(0xFFFFE38A),
        picture = MedalColors.Gold,
    )

    /** For a place the phone has no picture of. */
    val Unknown = of(
        sky = MedalColors.Bike.face,
        ground = MedalColors.Bike.ring,
        ink = MedalColors.Bike.ink,
        light = MedalColors.Bike.highlight,
        accent = MedalColors.Bike.ring,
    )

    fun of(sky: Color, ground: Color, ink: Color, light: Color, accent: Color): ShieldPalette = ShieldPalette(
        Rim,
        MedalPalette(edge = Edge, ring = ground, face = sky, highlight = light, ink = ink, flag = accent),
    )

    /** Still to get. */
    fun locked(isDark: Boolean): ShieldPalette = if (isDark) LockedDark else LockedLight

    private val LockedDark = ShieldPalette(
        rim = Color(0xFF2A2A2A),
        picture = MedalPalette(
            edge = Color(0xFF3D3D3D),
            ring = Color(0xFF2A2A2A),
            face = Color(0xFF1A1A1A),
            highlight = Color(0xFF8A8A8A),
            ink = Color(0xFF5F5F5F),
            flag = Color(0xFF747474),
        ),
    )
    private val LockedLight = ShieldPalette(
        rim = Color(0xFFDEDEDE),
        picture = MedalPalette(
            edge = Color(0xFFC4C4C4),
            ring = Color(0xFFD6D6D6),
            face = Color(0xFFEBEBEB),
            highlight = Color(0xFF767676),
            ink = Color(0xFFA6A6A6),
            flag = Color(0xFF909090),
        ),
    )
}
