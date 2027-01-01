package com.ridecomp.feature.training.ui.share

import android.graphics.Bitmap
import android.graphics.Color
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.ridecomp.core.engine.efforts.BestEffortKey
import com.ridecomp.core.engine.events.AppEvent
import com.ridecomp.core.engine.events.ChallengeKind
import com.ridecomp.core.engine.events.EventChallenge
import com.ridecomp.core.engine.events.EventStyle
import com.ridecomp.core.engine.events.EventText
import com.ridecomp.core.engine.events.EventTexts
import com.ridecomp.core.engine.events.ShareEvent
import com.ridecomp.core.engine.share.ElementPlacement
import com.ridecomp.core.engine.share.LinePoint
import com.ridecomp.core.engine.share.ShareCardConfig
import com.ridecomp.core.engine.share.ShareCardLine
import com.ridecomp.core.engine.share.ShareCategory
import com.ridecomp.core.engine.share.ShareColors
import com.ridecomp.core.engine.share.ShareDesign
import com.ridecomp.core.engine.share.ShareDetails
import com.ridecomp.core.engine.share.ShareElement
import com.ridecomp.core.engine.share.ShareFormat
import com.ridecomp.core.engine.share.SharePhoto
import com.ridecomp.core.engine.share.ShareRecord
import com.ridecomp.core.engine.share.ShareSplit
import com.ridecomp.core.engine.share.ShareStyle
import com.ridecomp.core.model.Activity
import com.ridecomp.core.model.ActivityStatus
import com.ridecomp.core.model.RideTotals
import com.ridecomp.core.model.UnitSystem
import com.ridecomp.core.usecase.ShareCardData
import com.ridecomp.ui.map.RouteSnapshot
import java.io.File
import java.time.LocalDate
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Draws every share design on a real phone (T34.4): nothing may lie outside the card, and the pictures are
 * kept in the test app's files to compare with the mockup.
 */
@RunWith(AndroidJUnit4::class)
class CardRenderTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val renderer = CardRenderer(context)

    private fun hill(at: Double) =
        640 + 690 * exp(-((at - 0.57) / 0.1).let { it * it }) + 160 * exp(-((at - 0.26) / 0.07).let { it * it }) +
            120 * exp(-((at - 0.86) / 0.04).let { it * it })

    private fun data(km: Int = 42, name: String = "Gowes Pagi ke Lembang", isFlat: Boolean = false): ShareCardData {
        val line = (0..900).map { i ->
            val a = 2 * PI * i / 900 * 0.96
            val r = 1 + 0.25 * sin(3 * a) + 0.12 * cos(7 * a)
            LinePoint(
                -7.0 + 0.05 * r * sin(a),
                110.0 + 0.04 * r * cos(a),
                i * km * 1_000.0 / 900,
                speedMps = 6 + 4 * sin(5 * a),
            )
        }
        val height = { at: Double -> if (isFlat) 20 + (hill(at) - 640) / 12 else hill(at) }
        val splits = List(km) { i ->
            val climb = height((i + 1.0) / km) - height(i.toDouble() / km)
            ShareSplit(1_000.0, 150 + climb * (if (isFlat) 6 else 1) * 0.6 + 12 * sin(i * 0.9), climb)
        }
        val totals = RideTotals(
            movingS = 7_100L * km / 42,
            distanceM = km * 1_000.0 + 600,
            ascentM = 684.0 * km / 42,
            avgSpeedMps = 6.0,
            avgHeartRateBpm = 142,
            avgPowerW = 180,
            calories = 1_250,
        )
        val details = ShareDetails(
            elevationM = List(ShareCardConfig.PROFILE_POINTS) { height(it / 79.0) },
            zonesS = listOf(600L, 1_800L, 2_600L, 1_500L, 300L),
            records = 2,
            segmentRecords = 1,
            splitsKm = splits,
            splitsMi = splits,
            record = ShareRecord(BestEffortKey.FASTEST_20_KM, 2_892.0, 2_988.0),
        )
        // 27 December 2026, 06:00 in Jakarta.
        val activity = Activity(1, "u", name, ActivityStatus.FINISHED, 1_798_326_000_000, null, totals, 0)
        return ShareCardData(activity, line, details)
    }

    private fun input(
        design: ShareDesign,
        data: ShareCardData,
        style: ShareStyle,
        photo: ImageBitmap? = null,
        title: String = "Gowes Ramadan",
    ) = CardInput(
        design,
        style,
        CardFacts(data, UnitSystem.METRIC, context.resources),
        renderer.icons,
        ShareCardLine.paced(data.line, isEndsHidden = true),
        photo,
        map(data).takeIf { design.category == ShareCategory.MAP },
        event = event(title).takeIf { design.category == ShareCategory.EVENT },
    )

    /** A plain picture with a strip where the decoration ends, and a round medal. */
    private fun event(title: String): CardEvent {
        val picture = Bitmap.createBitmap(1_080, 1_920, Bitmap.Config.ARGB_8888).apply {
            eraseColor(Color.rgb(19, 26, 58))
        }
        val medal = Bitmap.createBitmap(512, 512, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.rgb(224, 169, 46)) }
        val name = EventText(title, title)
        val texts = EventTexts(name, name, name, cardTitle = name, cardSubtitle = null, badge = name)
        val day = LocalDate.of(2026, 12, 27)
        val event = AppEvent(
            "ramadan",
            day..day,
            texts,
            EventStyle(-0xe37, -0x2076, -0x364215, "#RideCompRamadanBersamaTeman1448"),
            EventChallenge(ChallengeKind.RIDES, target = 5),
            emptyMap(),
        )
        val totals = RideTotals(movingS = 15_125, distanceM = 1_086_300.0, ascentM = 12_412.0)
        val shared = ShareEvent(event, doneAtMs = 1_798_326_000_000, left = 0, totals, isOver = false)
        return CardEvent(shared, "in", picture.asImageBitmap(), medal.asImageBitmap())
    }

    /** Grey streets instead of a real map, which needs the network. */
    private fun map(data: ShareCardData): CardMap {
        val picture = Bitmap.createBitmap(360, 640, Bitmap.Config.ARGB_8888).apply {
            eraseColor(Color.rgb(225, 230, 228))
        }
        val line = ShareCardLine.of(data.line, isEndsHidden = true)
        val spots = line.map { Offset(0.14f + it.x * 0.72f, 0.12f + it.y * 0.45f) }
        return CardMap(RouteSnapshot(picture.asImageBitmap(), spots), "© OpenFreeMap © OpenMapTiles © OpenStreetMap")
    }

    private fun save(image: ImageBitmap, name: String) {
        val folder = File(context.getExternalFilesDir(null), "cards").apply { mkdirs() }
        File(folder, "$name.png").outputStream().use {
            image.asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, it)
        }
    }

    private fun check(input: CardInput, name: String) {
        val scene = renderer.layout(input)
        assertTrue("$name has no logo", scene.items.any { it.element == ShareElement.LOGO })
        scene.items.forEach { item ->
            val isInside = item.box.left >= -1 &&
                item.box.top >= -1 &&
                item.box.right <= CARD_WIDTH + 1 &&
                item.box.bottom <= scene.height + 1
            assertTrue("$name: ${item.element} at ${item.box}", isInside)
        }
        save(renderer.render(input, WIDTH_PX), name)
    }

    /** The owner's rule: the logo can be moved, never lost, whatever a stored style says. */
    @Test
    fun theLogoIsNeverCoveredOrOffTheCard() {
        ShareFormat.entries.forEach { format ->
            designs.forEach { design ->
                listOf(-2_000f to -2_000f, 2_000f to 2_000f, 0f to 300f, 2_000f to 150f).forEach { (dx, dy) ->
                    val places = design.elements.associateWith { ElementPlacement(dx, dy, scale = 0.4f) }
                    val scene = renderer.layout(input(design, data(), ShareStyle(format = format, placements = places)))
                    val logo = scene.items.last()
                    assertEquals("$design", ShareElement.LOGO, logo.element)
                    val box = scene.placed(logo)
                    assertTrue(
                        "$design $format: logo at $box",
                        box.left > -1 && box.top > -1 && box.right < CARD_WIDTH + 1 && box.bottom < scene.height + 1,
                    )
                    assertTrue("$design $format: credit", scene.credit.isEmpty || !box.overlaps(scene.credit))
                }
            }
        }
    }

    private val designs = ShareDesign.entries

    @Test
    fun everyDesignInBothFormats() {
        ShareFormat.entries.forEach { format ->
            designs.forEach { check(input(it, data(), ShareStyle(format = format)), "${format.name}_${it.name}") }
        }
    }

    @Test
    fun longRidesAndLongTitlesFit() {
        val long = data(km = 1_234, name = "Gowes keliling Jawa Barat bareng teman kantor lewat Puncak dan Cianjur")
        ShareFormat.entries.forEach { format ->
            designs.forEach { check(input(it, long, ShareStyle(format = format)), "long_${format.name}_${it.name}") }
        }
    }

    @Test
    fun longEventTitlesFit() {
        ShareFormat.entries.forEach { format ->
            designs.filter { it.category == ShareCategory.EVENT }.forEach { design ->
                listOf("Gowes keliling kota merayakan Idulfitri!", "Kemerdekaankemerdekaankemerdekaanmerdeka").forEach {
                    val style = ShareStyle(format = format)
                    check(
                        input(design, data(), style, title = it),
                        "title${it.length}_${format.name}_${design.name}_${it.take(8)}",
                    )
                }
            }
        }
    }

    @Test
    fun flatRidesUseTheMirrorChart() {
        val flat = data(isFlat = true)
        check(input(ShareDesign.CHART_CARD, flat, ShareStyle()), "flat_CHART_CARD")
        check(input(ShareDesign.CHART_CARD, flat, ShareStyle(format = ShareFormat.SQUARE)), "flat_SQUARE_CHART_CARD")
    }

    @Test
    fun ownPhotoAndColors() {
        val photo = Bitmap.createBitmap(900, 600, Bitmap.Config.ARGB_8888).apply {
            for (x in 0 until width) {
                for (y in 0 until height) {
                    setPixel(x, y, Color.rgb(90 + x / 8, 120 + y / 6, if ((x / 60 + y / 60) % 2 == 0) 200 else 120))
                }
            }
        }.asImageBitmap()
        val blended = ShareStyle(photo = SharePhoto("x", blendPercent = 70))
        designs.forEach { check(input(it, data(), blended, photo), "photo_${it.name}") }
        designs.forEach { check(input(it, data(), ShareStyle(colors = ShareColors.PAPER)), "paper_${it.name}") }
    }

    /** Hidden parts may leave a gap, never a crash or a glass plate without content. */
    @Test
    fun hiddenPartsLeaveACardWithTheLogo() {
        designs.forEach { design ->
            val hidden = design.elements.associateWith { ElementPlacement(isHidden = true) }
            val scene = renderer.layout(input(design, data(), ShareStyle(placements = hidden)))
            assertTrue(design.name, scene.items.any { it.element == ShareElement.LOGO })
            assertTrue(design.name, scene.items.none { it.element in design.hideable })
        }
    }

    @Test
    fun roundedCornersAreTransparent() {
        val card = input(ShareDesign.TRACK_LINE, data(), ShareStyle(cardCornerPercent = 50))

        val picture = renderer.render(card, ShareCardConfig.STORY_WIDTH_PX).asAndroidBitmap()

        assertEquals(ShareCardConfig.STORY_WIDTH_PX, picture.width)
        assertEquals(ShareCardConfig.STORY_HEIGHT_PX, picture.height)
        assertEquals(0, Color.alpha(picture.getPixel(0, 0)))
        assertEquals(255, Color.alpha(picture.getPixel(picture.width / 2, 2)))
    }

    private companion object {
        const val WIDTH_PX = 540
    }
}
