package com.ridecomp.ui.theme

import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Every size used by the UI, in one place (UI-05, 02-DESIGN §3–4, 13-UI-SCREENS §1). */
object RideCompDimens {
    // Spacing scale
    val none = 0.dp
    val spacingXs = 4.dp
    val spacingS = 8.dp
    val spacingSm = 12.dp
    val spacingM = 16.dp
    val spacingL = 24.dp
    val spacingXl = 32.dp

    // Screen layout (13-UI-SCREENS §1.1)
    val screenPaddingHorizontal = 20.dp
    val screenPaddingTop = 24.dp

    /** Also keeps the end of a page clear of the raised Ride button. */
    val screenPaddingBottom = 32.dp
    val blockGap = 16.dp
    val cardGap = 10.dp
    val cardPaddingHorizontal = 16.dp
    val cardPaddingVertical = 14.dp

    // Touch targets (UI-07): usable with gloves. UI-07 (56 dp) wins over the design's 44 dp icon buttons (D-54).
    val touchTargetMin = 56.dp
    val touchTargetIncident = 96.dp

    // Button heights (13-UI-SCREENS §1.4)
    val buttonHeightHero = 88.dp
    val buttonHeightPrimary = 72.dp
    val buttonHeightSecondary = 64.dp
    val buttonHeightTertiary = 56.dp

    /** Off the ride screen only (share page actions): the minimum touch target. */
    val buttonHeightCompact = 48.dp

    /** A button beside a card's text (e.g. Pair): as wide as its label, never narrower than this. */
    val actionButtonMinWidth = 112.dp
    val buttonHeightIncident = 120.dp
    val lapButtonWidth = 120.dp
    val chipHeight = 48.dp

    // Fase 18 redesign: neutral placeholder for a card's mini track sketch / map thumbnail,
    // used until the data (polyline) is wired in — see T18.1 PLAN.md §4.1.
    val cardTrackPlaceholderHeight = 64.dp

    // Corners
    val cornerRadius = 8.dp
    val cornerRadiusSmall = 12.dp
    val cornerRadiusCard = 16.dp
    val cornerRadiusButton = 18.dp
    val cornerRadiusHero = 22.dp

    // Borders
    val borderThin = 1.dp
    val borderSelected = 2.dp

    /** Around a picture, where a thin line gets lost (T27.7). */
    val borderPreview = 3.dp

    // Ride screen chrome (02-DESIGN §3.4, 13-UI-SCREENS §2)
    val navBarHeight = 68.dp
    val navRideSize = 64.dp
    val navRideIconSize = 36.dp
    val rideTopBarHeight = 40.dp
    val statusIconSize = 16.dp
    val recDotSize = 8.dp
    val pageDotSize = 6.dp
    val pageDotActiveWidth = 20.dp

    val dividerThickness = 1.dp
    val dividerThicknessLight = 2.dp
    val iconSize = 24.dp
    val iconSizeLarge = 48.dp
    val avatarSize = 36.dp
    val countdownRing = 210.dp
    val countdownRingStroke = 10.dp
    val bannerMinHeight = 56.dp
    val bannerIconSize = 32.dp
    val contentMaxWidth = 600.dp
    val chartHeight = 140.dp
    val chartHeightLarge = 180.dp

    /** Bar of a zone in ZoneBars (T11.5). */
    val zoneBarHeight = 10.dp

    /** Number column of ZoneBars: "100%" fits at the largest font scale the app supports. */
    val zonePercentWidth = 44.dp
    val chartLabelGap = 6.dp
    val chartBarRadius = 3.dp
    val iconTileSize = 40.dp
    val formatBadgeWidth = 44.dp
    val stepBadgeSize = 28.dp
    val rankBadgeSize = 28.dp
    val rideSketchSize = 72.dp
    val planBarsHeight = 40.dp
    val linkBadgeSize = 64.dp
    val linkDotSize = 6.dp
    val avatarSizeLarge = 56.dp
    val poweredByHeight = 18.dp

    /** Strava's "Connect with Strava" button height (brand guidelines 1.1). */
    val stravaButtonHeight = 48.dp
    val routeSketchHeight = 180.dp
    val onboardingProgressHeight = 4.dp

    /** Badges (T39.3). On a medal smaller than the first, only the drawing and the number can be read. */
    val medalSmallBelow = 60.dp
    val medalInRow = 28.dp
    val medalOnShelfMax = 72.dp
    val medalRecent = 88.dp
    val medalDetail = 132.dp
    val medalBesideText = 56.dp

    /** The shields of a city (T39.10b): on the card of a spot, and large enough for its words beside the progress. */
    val medalOnCard = 96.dp
    val medalOfCity = 64.dp
    val stepBarHeight = 8.dp
    val stepBarGap = 3.dp

    /** One ride of an event challenge (T39.6a). */
    val challengeDot = 12.dp
    val challengeDotStroke = 1.5.dp
    val streakFlame = 76.dp

    /** The medal with its rays, or the flame, on the pages after a ride (T39.4). */
    val rewardPicture = 340.dp
    val badgeCardPreview = 300.dp

    /** In normal-size text: "Baterai HP 100%" in two lines. */
    val batteryTextMin = 56.dp
    val streakPillHeight = 48.dp

    /** How far the streak on Home reaches over the spacing around the header, so the header stays low. */
    val streakPillOverlap = 10.dp
    val streakDaySize = 36.dp
    val streakWeekSize = 32.dp
    val passportBikeWidth = 38.dp
    val passportBikeHeight = 26.dp

    /** Icon of a riding level (T10.12). */
    val levelIcon = 40.dp

    /** Onboarding illustrations (D-265): the card width and heights they are drawn for; `ArtBox` scales them. */
    val artWidth = 408.dp
    val tourArtHeight = 380.dp
    val setupArtHeight = 236.dp
    val weekArtHeight = 262.dp
    val tourRing = 210.dp
    val tourRingStroke = 20.dp
    val tourChartHeight = 190.dp
    val weekChartHeight = 170.dp
    val rulerHeight = 72.dp

    /** Bars that stand for a riding level. */
    val levelBarWidth = 9.dp
    val levelBarStep = 9.dp
    val gpsWaitOuter = 200.dp
    val gpsWaitInner = 140.dp
    val emptyIllustrationWidth = 140.dp
    val emptyIllustrationHeight = 90.dp

    // Toggle (13-UI-SCREENS §1.4): 56 × 34
    val toggleWidth = 56.dp
    val toggleHeight = 34.dp
    val toggleKnobSize = 26.dp
    val toggleKnobInset = 4.dp

    /** Width / height of the data page preview in the editor (portrait phone data area). */
    const val DATA_PAGE_PREVIEW_ASPECT_RATIO = 3f / 4f
    val chartStroke = 2.dp
    val markerDotRadius = 6.dp
    val turnArrowSize = 64.dp
    val previewPageHeight = 600.dp
    val navigationFieldHeight = 92.dp
    val storageBarHeight = 8.dp

    /** Thin progress bar, e.g. a bike part's wear (T7.3). */
    val progressBarHeight = 6.dp

    /** Today's training on Home (T16.12). */
    val progressRingSize = 96.dp
    val progressRingStroke = 8.dp

    /** Workout step bars (T23.2b). */
    val workoutStripHeight = 28.dp
    val workoutStripGap = 2.dp
    val workoutStepBarWidth = 6.dp
    val workoutStepBarHeight = 36.dp

    /** Workout page of the ride screen (T23.3b): the target scale, and the height its data rows need. */
    val workoutTargetScaleHeight = 10.dp
    val workoutTargetMarkerWidth = 4.dp
    val workoutOneDataRowMinHeight = 380.dp

    /** Lower than this (short screen, two banners) only the step and its target fit. */
    val workoutExtrasMinHeight = 250.dp
    val workoutTwoDataRowsMinHeight = 460.dp

    /** Lowest window with room for the workout strip above a full page, also under two banners (T23.3b). */
    val workoutStripMinWindowHeight = 760.dp

    /** Ghost on the ride screen (T29.1b): the strip above the pages, the markers and the height its data rows need. */
    val ghostStripHeight = 44.dp
    val ghostMarkerSize = 28.dp
    val ghostMarkerInset = 4.dp
    val riderMarkerSize = 16.dp

    /** On a lower map (short screen with a banner) the label would hide the rider. */
    val ghostLabelMinMapHeight = 160.dp
    val ghostOneDataRowMinHeight = 340.dp
    val ghostTwoDataRowsMinHeight = 430.dp

    /** Time difference along the route between two rides (T29.2). */
    val deltaChartHeight = 84.dp
    val deltaDotRadius = 4.dp

    /** Holding a dragged item this close to the edge scrolls the list, at most this far per second. */
    val dragScrollEdge = 72.dp
    val dragScrollPerSecond = 600.dp

    /** Label column of the zone bars ("Z1"…"Z5", Training tab). */
    val zoneLabelWidth = 28.dp

    // Share page (Phase 34)
    val shareTileMinWidth = 130.dp
    val shareTileRadius = 18.dp
    val shareRoundButton = 48.dp
    val shareSheetRadius = 28.dp

    /** How far each card behind the front one sticks out above it. */
    val shareStackPeek = 14.dp
    val shareStackMargin = 40.dp

    /** The settings scroll inside this, so the card stays visible on small screens. */
    val shareTabMaxHeight = 240.dp
    val shareTabUnderline = 3.dp

    /** Picture of a saved look. */
    val shareSavedWidth = 72.dp
    val sliderThumb = 24.dp
    val sliderTrack = 5.dp

    /** Checkerboard behind a transparent card in the preview (never exported). */
    val checkerCell = 12.dp

    /** Colour swatches of the share page. */
    val swatchSize = 44.dp
    val routeMapHeight = 220.dp

    /** Map detail (T27.7): the picture in the Maps screen's row, and the labels in the level's card. */
    val mapPreviewRowWidth = 88.dp
    val mapDetailLabelWidth = 88.dp
    val turnDistanceSize = 44.sp

    // Data field typography (02-DESIGN §4.2)
    val dataValueMinSize = 32.sp
    val dataValueMaxSize = 120.sp
    val dataValueStep = 2.sp
    val dataLabelSize = 12.sp
    val dataLabelHeroSize = 14.sp
    val dataLabelLetterSpacing = 0.5.sp

    // Text sizes (13-UI-SCREENS §1.3)
    val hugeNumberSize = 96.sp
    val pauseTimeSize = 64.sp
    val screenTitleSize = 26.sp

    /** Welcome headline (T10.12). */
    val displaySize = 38.sp
    val displayLineHeight = 42.sp

    /** The big speed on the welcome's sample ride card. */
    val welcomeSpeedSize = 64.sp
    val titleSize = 22.sp
    val cardTitleSize = 16.sp
    val bodySize = 15.sp
    val bodyLineHeight = 22.sp
    val captionSize = 12.sp
    val navLabelSize = 11.sp
    val attributionSize = 10.sp
    val buttonTextSize = 20.sp
    val buttonTextSizeLarge = 24.sp
    val buttonTextSizeSmall = 15.sp
    val chipCompactTextSize = 13.sp
    val buttonLetterSpacing = 1.sp
}
