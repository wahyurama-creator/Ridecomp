package com.ridecomp.feature.training.ui.share

import androidx.compose.ui.text.TextMeasurer
import com.ridecomp.core.engine.share.ShareDesign

/** Lays out one card. */
internal fun layoutCard(input: CardInput, measurer: TextMeasurer): CardScene =
    CardBuilder(input, measurer).apply { place() }.scene()

/** The only place that knows which function draws which design. */
@Suppress("CyclomaticComplexMethod") // One branch per design, exhaustive so none is missed.
private fun CardBuilder.place(): Unit = when (input.design) {
    ShareDesign.EVENT_ROUTE -> eventRoute()
    ShareDesign.EVENT_NUMBERS -> eventNumbers()
    ShareDesign.EVENT_RESULT -> eventResult()
    ShareDesign.TRACK_LINE -> trackLine()
    ShareDesign.PEAKS -> peaks()
    ShareDesign.RACE_NUMBER -> raceNumber()
    ShareDesign.TRAVEL_CARD -> travelCard()
    ShareDesign.SPEED_COLORS -> speedColors()
    ShareDesign.CHART_CARD -> chartCard()
    ShareDesign.SPLIT_BOARD -> splitBoard()
    ShareDesign.RECORD -> record()
    ShareDesign.ROUTE_STICKER -> routeSticker()
    ShareDesign.LABELS -> labels()
    ShareDesign.HILL -> hill()
    ShareDesign.CHART_STICKER -> chartSticker()
    ShareDesign.STICKER -> fullSticker()
    ShareDesign.DATE_TICKET -> dateTicket()
    ShareDesign.ROUTE_SIDE_STATS -> sideStats(hasRoute = true)
    ShareDesign.SIDE_STATS -> sideStats(hasRoute = false)
    ShareDesign.ROUTE_DOTTED_LIST -> dottedList(hasRoute = true)
    ShareDesign.DOTTED_LIST -> dottedList(hasRoute = false)
    ShareDesign.CENTER_STACK -> centerStack(hasRoute = false)
    ShareDesign.ROUTE_UNDER_STACK -> centerStack(hasRoute = true)
    ShareDesign.PILLS -> pills()
    ShareDesign.STAT_ROW, ShareDesign.STAT_GRID -> statGrid()
    ShareDesign.ROUTE_BESIDE_STATS -> routeBesideStats()
    ShareDesign.ROUTE_OVER_ROW -> routeOverRow()
    ShareDesign.BIG_STATS -> bigStats()
    ShareDesign.ROUTE_LOGO -> routeLogo()
    ShareDesign.STATS_SMALL_ROUTE -> statsSmallRoute()
    ShareDesign.PHOTO_FRAME -> photoFrame()
    ShareDesign.PHOTO_CHART -> photoChart()
    ShareDesign.MAP_LIGHT, ShareDesign.MAP_DARK -> map()
    ShareDesign.GLASS_PHOTO -> glassPhoto()
    ShareDesign.GLASS_ROUTE -> glassRoute()
    ShareDesign.GLASS_TILES -> glassTiles()
    ShareDesign.GLASS_CHART -> glassChart()
}
