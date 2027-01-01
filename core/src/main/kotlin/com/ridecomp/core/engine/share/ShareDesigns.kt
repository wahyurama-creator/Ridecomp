package com.ridecomp.core.engine.share

import com.ridecomp.core.engine.share.ShareElement.CHART
import com.ridecomp.core.engine.share.ShareElement.DATE
import com.ridecomp.core.engine.share.ShareElement.HERO
import com.ridecomp.core.engine.share.ShareElement.LOGO
import com.ridecomp.core.engine.share.ShareElement.MEDAL
import com.ridecomp.core.engine.share.ShareElement.PANEL
import com.ridecomp.core.engine.share.ShareElement.ROUTE
import com.ridecomp.core.engine.share.ShareElement.STATS
import com.ridecomp.core.engine.share.ShareElement.STAT_1
import com.ridecomp.core.engine.share.ShareElement.STAT_2
import com.ridecomp.core.engine.share.ShareElement.STAT_3
import com.ridecomp.core.engine.share.ShareElement.TITLE

/** Filters of the share gallery (Phase 34). */
public enum class ShareCategory { EVENT, CARD, GLASS, TRANSPARENT, PHOTO, MAP }

/** Parts of a card the rider can move or hide. */
public enum class ShareElement {
    TITLE,
    DATE,

    /** The one very large number. */
    HERO,
    ROUTE,

    /** Elevation, splits, stamps or the board. */
    CHART,

    /** The badge of an event. */
    MEDAL,
    STATS,
    STAT_1,
    STAT_2,
    STAT_3,

    /** The glass or map panel with everything on it. */
    PANEL,

    /** Always shown (D-299): it can be moved, never hidden. */
    LOGO,
}

/** What a ride must have for a design to be offered; a card is never shown half empty. */
public enum class ShareNeed { EVENT, ROUTE, ELEVATION, SPLITS, RECORD, MAP }

/**
 * The 39 share designs in gallery order. [movable] parts can be dragged; dense designs only move the logo.
 * [maxStats] is how many statistics fit.
 */
public enum class ShareDesign(
    public val category: ShareCategory,
    public val needs: Set<ShareNeed>,
    public val elements: Set<ShareElement>,
    public val movable: Set<ShareElement> = elements,
    public val maxStats: Int = ShareCardConfig.ROW_STATS,
) {
    // One set for every event of the ride, over its own picture (T39.6b).
    EVENT_ROUTE(
        ShareCategory.EVENT,
        setOf(ShareNeed.EVENT, ShareNeed.ROUTE),
        setOf(TITLE, DATE, ROUTE, HERO, STATS, LOGO),
    ),
    EVENT_NUMBERS(ShareCategory.EVENT, setOf(ShareNeed.EVENT), setOf(TITLE, DATE, HERO, STATS, LOGO)),

    /** What all rides of the event add up to; locked until its challenge is done. */
    EVENT_RESULT(ShareCategory.EVENT, setOf(ShareNeed.EVENT), setOf(MEDAL, TITLE, DATE, STATS, LOGO)),

    TRACK_LINE(ShareCategory.CARD, setOf(ShareNeed.ROUTE), setOf(TITLE, DATE, ROUTE, HERO, STATS, LOGO)),
    PEAKS(
        ShareCategory.CARD,
        setOf(ShareNeed.ELEVATION),
        setOf(TITLE, DATE, HERO, STATS, LOGO),
    ),
    RACE_NUMBER(ShareCategory.CARD, emptySet(), setOf(TITLE, HERO, STATS, ROUTE, DATE, LOGO), setOf(LOGO)),
    TRAVEL_CARD(
        ShareCategory.CARD,
        setOf(ShareNeed.SPLITS),
        setOf(TITLE, DATE, CHART, HERO, STATS, LOGO),
        setOf(LOGO),
    ),
    SPEED_COLORS(ShareCategory.CARD, setOf(ShareNeed.ROUTE), setOf(TITLE, DATE, ROUTE, CHART, HERO, STATS, LOGO)),
    CHART_CARD(
        ShareCategory.CARD,
        setOf(ShareNeed.ELEVATION, ShareNeed.SPLITS),
        setOf(TITLE, DATE, HERO, CHART, STATS, LOGO),
        setOf(LOGO),
    ),
    SPLIT_BOARD(
        ShareCategory.CARD,
        setOf(ShareNeed.SPLITS),
        setOf(TITLE, DATE, HERO, CHART, STATS, LOGO),
        setOf(LOGO),
    ),
    RECORD(ShareCategory.CARD, setOf(ShareNeed.RECORD), setOf(DATE, HERO, ROUTE, STATS, LOGO), setOf(LOGO)),

    GLASS_PHOTO(
        ShareCategory.GLASS,
        emptySet(),
        setOf(PANEL, TITLE, DATE, HERO, ROUTE, STATS, LOGO),
        setOf(PANEL, LOGO),
    ),
    GLASS_ROUTE(
        ShareCategory.GLASS,
        setOf(ShareNeed.ROUTE),
        setOf(PANEL, TITLE, DATE, HERO, ROUTE, STATS, LOGO),
        setOf(PANEL, LOGO),
    ),
    GLASS_TILES(
        ShareCategory.GLASS,
        setOf(ShareNeed.ELEVATION),
        setOf(PANEL, TITLE, HERO, ROUTE, CHART, STATS, LOGO),
        setOf(PANEL, TITLE, LOGO),
    ),
    GLASS_CHART(
        ShareCategory.GLASS,
        setOf(ShareNeed.ELEVATION, ShareNeed.SPLITS),
        setOf(PANEL, TITLE, DATE, HERO, STATS, LOGO),
    ),

    ROUTE_STICKER(ShareCategory.TRANSPARENT, setOf(ShareNeed.ROUTE), setOf(ROUTE, HERO, LOGO)),
    LABELS(ShareCategory.TRANSPARENT, emptySet(), setOf(STAT_1, STAT_2, STAT_3, LOGO)),
    HILL(ShareCategory.TRANSPARENT, setOf(ShareNeed.ELEVATION), setOf(CHART, LOGO)),
    CHART_STICKER(ShareCategory.TRANSPARENT, setOf(ShareNeed.ELEVATION, ShareNeed.SPLITS), setOf(CHART, LOGO)),

    // The transparent layouts after the owner's Strava references (T4.5b, T10.6), kept by D-299.
    STICKER(
        ShareCategory.TRANSPARENT,
        setOf(ShareNeed.ROUTE),
        setOf(DATE, TITLE, HERO, ROUTE, CHART, STATS, LOGO),
        maxStats = ShareCardConfig.GRID_STATS,
    ),
    DATE_TICKET(ShareCategory.TRANSPARENT, emptySet(), setOf(DATE, LOGO)),
    ROUTE_SIDE_STATS(ShareCategory.TRANSPARENT, setOf(ShareNeed.ROUTE), maxStats = ShareCardConfig.MAX_STATS),
    SIDE_STATS(ShareCategory.TRANSPARENT, emptySet(), setOf(STATS, LOGO), maxStats = ShareCardConfig.MAX_STATS),
    ROUTE_DOTTED_LIST(ShareCategory.TRANSPARENT, setOf(ShareNeed.ROUTE), maxStats = ShareCardConfig.MAX_STATS),
    DOTTED_LIST(ShareCategory.TRANSPARENT, emptySet(), setOf(STATS, LOGO), maxStats = ShareCardConfig.MAX_STATS),
    CENTER_STACK(ShareCategory.TRANSPARENT, emptySet(), setOf(STATS, LOGO), maxStats = ShareCardConfig.MAX_STATS),
    ROUTE_UNDER_STACK(ShareCategory.TRANSPARENT, setOf(ShareNeed.ROUTE), maxStats = ShareCardConfig.MAX_STATS),
    PILLS(ShareCategory.TRANSPARENT, emptySet(), setOf(DATE, STATS, LOGO), maxStats = ShareCardConfig.MAX_STATS),
    STAT_ROW(ShareCategory.TRANSPARENT, emptySet(), setOf(STATS, LOGO)),
    ROUTE_BESIDE_STATS(ShareCategory.TRANSPARENT, setOf(ShareNeed.ROUTE)),
    STAT_GRID(ShareCategory.TRANSPARENT, emptySet(), setOf(STATS, LOGO), maxStats = ShareCardConfig.MAX_STATS),
    ROUTE_OVER_ROW(ShareCategory.TRANSPARENT, setOf(ShareNeed.ROUTE)),
    BIG_STATS(ShareCategory.TRANSPARENT, emptySet(), setOf(STATS, LOGO)),
    ROUTE_LOGO(ShareCategory.TRANSPARENT, setOf(ShareNeed.ROUTE), setOf(ROUTE, LOGO)),
    STATS_SMALL_ROUTE(ShareCategory.TRANSPARENT, setOf(ShareNeed.ROUTE)),

    PHOTO_FRAME(ShareCategory.PHOTO, emptySet(), setOf(TITLE, ROUTE, HERO, STATS, LOGO)),
    PHOTO_CHART(
        ShareCategory.PHOTO,
        setOf(ShareNeed.ELEVATION, ShareNeed.SPLITS),
        setOf(HERO, CHART, STATS, LOGO),
        setOf(HERO, STATS, LOGO),
    ),

    MAP_LIGHT(ShareCategory.MAP, setOf(ShareNeed.MAP), setOf(PANEL, HERO, TITLE, STATS, LOGO), setOf(PANEL, LOGO)),
    MAP_DARK(ShareCategory.MAP, setOf(ShareNeed.MAP), setOf(PANEL, HERO, TITLE, STATS, LOGO), setOf(PANEL, LOGO)),
    ;

    /** Shorthand of the reference stickers with a route, statistics and the logo. */
    constructor(category: ShareCategory, needs: Set<ShareNeed>, maxStats: Int = ShareCardConfig.ROW_STATS) :
        this(category, needs, setOf(ROUTE, STATS, LOGO), maxStats = maxStats)

    /** Parts with a switch: not the logo (D-299), nor the panel everything sits on. */
    public val hideable: Set<ShareElement> get() = elements - LOGO - PANEL

    /** The distance is already the large number, or is not (then it is the first statistic). */
    public val isDistanceHero: Boolean
        get() = HERO in elements && this != PEAKS && this != RECORD

    /** The map or the event's picture is the background there. */
    public val canHavePhoto: Boolean get() = category != ShareCategory.MAP && category != ShareCategory.EVENT

    /** The PNG has no background unless the rider adds a photo. */
    public val isTransparent: Boolean get() = category == ShareCategory.TRANSPARENT

    public companion object {
        /** The designs a ride has the data for, in gallery order. */
        public fun available(has: Set<ShareNeed>): List<ShareDesign> = entries.filter { has.containsAll(it.needs) }
    }
}
