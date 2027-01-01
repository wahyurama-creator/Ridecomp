package com.ridecomp.core.engine.share

import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Designs, colours, placement and undo of the share editor (T34.3). */
class ShareStyleTest {
    @Test
    fun `39 designs in six categories and the logo can move but never hide`() {
        val counts = ShareDesign.entries.groupingBy { it.category }.eachCount()

        assertEquals(
            mapOf(
                ShareCategory.EVENT to 3,
                ShareCategory.CARD to 8,
                ShareCategory.GLASS to 4,
                ShareCategory.TRANSPARENT to 20,
                ShareCategory.PHOTO to 2,
                ShareCategory.MAP to 2,
            ),
            counts,
        )
        ShareDesign.entries.forEach { design ->
            assertTrue(ShareElement.LOGO in design.elements && ShareElement.LOGO in design.movable, design.name)
            assertFalse(ShareElement.LOGO in design.hideable, design.name)
            assertTrue(design.elements.containsAll(design.movable), design.name)
        }
        val hidden = ShareStyle().withPlacement(ShareElement.LOGO, ElementPlacement(isHidden = true))
        assertTrue(hidden.isShown(ShareElement.LOGO))
        assertFalse(
            hidden.withPlacement(ShareElement.DATE, ElementPlacement(isHidden = true)).isShown(ShareElement.DATE),
        )
    }

    @Test
    fun `text stays readable on every background`() {
        val steps = 0..255 step 15
        for (r in steps) {
            for (g in steps) {
                for (b in steps) {
                    val colors = ShareColors(background = 0xFF shl 24 or (r shl 16) or (g shl 8) or b, line = -1)
                    // Large type needs 3.0 (WCAG AA); a mid grey is the worst case.
                    assertTrue(ShareColors.contrast(colors.ink, colors.background) >= 4.0, "ink on $r $g $b")
                    assertTrue(ShareColors.contrast(colors.soft, colors.background) >= 3.0, "soft on $r $g $b")
                }
            }
        }
    }

    @Test
    fun `an element stays on the card when dragged, enlarged or turned`() {
        val box = ElementBox(left = 20f, top = 20f, right = 120f, bottom = 60f)

        val dragged = ElementPlacement(dx = 900f, dy = -900f).keptInside(box, 360f, 640f)
        assertEquals(240f, dragged.dx)
        assertEquals(-20f, dragged.dy)

        val turned = ElementPlacement(dx = -900f, rotationDeg = 90f).keptInside(box, 360f, 640f)
        // Turned a quarter the box is 40 wide: its centre may come as close as 20 to the edge.
        assertTrue(abs(20f - (70f + turned.dx)) < 0.01f)

        // Larger than the card: it may not leave its centre outside either.
        val huge = ElementPlacement(dx = 900f, scale = 5f).keptInside(box, 360f, 640f)
        assertEquals(ElementPlacement.MAX_SCALE, huge.scale)
        assertTrue(70f + huge.dx in 0f..360f)
    }

    @Test
    fun `an element near the middle or upright snaps to it`() {
        val box = ElementBox(left = 20f, top = 20f, right = 120f, bottom = 60f)

        val near = ElementPlacement(dx = 107f, dy = 283f, rotationDeg = 88f).snapped(box, 360f, 640f)
        assertEquals(ElementPlacement(dx = 110f, dy = 280f, rotationDeg = 90f), near)
        assertTrue(near.isCenteredAcross(box, 360f) && near.isCenteredDown(box, 640f))

        val free = ElementPlacement(dx = 60f, dy = 60f, rotationDeg = -20f)
        assertEquals(free, free.snapped(box, 360f, 640f))
        assertFalse(free.isCenteredAcross(box, 360f) || free.isCenteredDown(box, 640f))
    }

    @Test
    fun `one finger movement is one undo step`() {
        var history = EditHistory(0)
        history = history.edit(1, gesture = "drag").edit(2, "drag").edit(3, "drag").endGesture()
        history = history.edit(10, "drag").endGesture()

        assertEquals(3, history.undo().present)
        assertEquals(0, history.undo().undo().present)
        assertFalse(history.undo().undo().canUndo)
        assertEquals(10, history.undo().undo().redo().redo().present)
    }

    @Test
    fun `a new edit drops the redo steps and an unchanged value is no step`() {
        val history = EditHistory("a").edit("b").edit("c").undo()

        assertTrue(history.canRedo)
        assertTrue(history.edit("b").canRedo)
        assertFalse(history.edit("d").canRedo)
        assertEquals("a", history.edit("d").undo().undo().present)
        assertEquals(EditHistory("a"), EditHistory("a").undo().redo())
    }

    @Test
    fun `undo remembers fifty steps`() {
        val history = (1..80).fold(EditHistory(0)) { h, i -> h.edit(i) }

        val oldest = generateSequence(history) { if (it.canUndo) it.undo() else null }.last()

        assertEquals(30, oldest.present)
    }

    @Test
    fun `statistics follow the design's limit and order`() {
        val style = ShareStyle()
        val all = ShareStat.entries

        assertEquals(
            listOf(ShareStat.ASCENT, ShareStat.TIME, ShareStat.AVG_SPEED),
            style.statsFor(ShareDesign.TRACK_LINE, all),
        )
        assertEquals(6, style.statsFor(ShareDesign.DOTTED_LIST, all).size)
        val picked = style.toggled(ShareStat.CALORIES, ShareDesign.TRACK_LINE, all)
        // Full: the last one makes room.
        assertEquals(
            listOf(ShareStat.ASCENT, ShareStat.TIME, ShareStat.CALORIES),
            picked.statsFor(ShareDesign.TRACK_LINE, all),
        )
        assertFalse(
            ShareStat.TIME in
                picked.toggled(ShareStat.TIME, ShareDesign.TRACK_LINE, all).statsFor(ShareDesign.TRACK_LINE, all),
        )
        // A saved style asks for heart rate, this ride has none: the design's own statistics.
        assertEquals(
            listOf(ShareStat.TIME),
            style.copy(
                stats = listOf(ShareStat.AVG_HEART_RATE),
            ).statsFor(ShareDesign.TRACK_LINE, listOf(ShareStat.TIME)),
        )
    }

    @Test
    fun `a saved style brings its look but not the photo or title of a ride`() {
        val look = ShareStyle(
            colors = ShareColors.PRESETS[2],
            cardCornerPercent = 40,
            title = "Lunas ke Lembang!",
            photo = SharePhoto("content://1"),
            placements = mapOf(ShareElement.TITLE to ElementPlacement(dx = 10f)),
        )
        val saved = SavedShareStyle("Tim hijau", ShareDesign.TRACK_LINE, look)
        val current = ShareStyle(title = "Pagi", photo = SharePhoto("content://2"))

        val same = saved.applyTo(current, ShareDesign.TRACK_LINE)
        assertEquals("Pagi", same.title)
        assertEquals("content://2", same.photo?.uri)
        assertEquals(40, same.cardCornerPercent)
        assertEquals(10f, same.placements[ShareElement.TITLE]?.dx)
        // Positions belong to a design.
        assertTrue(saved.applyTo(current, ShareDesign.LABELS).placements.isEmpty())
        assertEquals(null, saved.style.title)
        assertEquals(null, saved.style.photo)
    }

    @Test
    fun `turning past half a turn stays a small angle`() {
        val box = ElementBox(left = 20f, top = 20f, right = 120f, bottom = 60f)
        fun turned(degrees: Float) = ElementPlacement(rotationDeg = degrees).keptInside(box, 360f, 640f).rotationDeg

        assertEquals(8f, turned(-352f), 0.01f)
        assertEquals(-90f, turned(270f), 0.01f)
        assertEquals(45f, turned(45f), 0.01f)
    }

    @Test
    fun `a saved style never decides whether the ends of the route show`() {
        val open = SavedShareStyle("Tim", ShareDesign.TRACK_LINE, ShareStyle(isEndsHidden = false))

        assertTrue(open.applyTo(ShareStyle(isEndsHidden = true), ShareDesign.TRACK_LINE).isEndsHidden)
        assertFalse(open.applyTo(ShareStyle(isEndsHidden = false), ShareDesign.TRACK_LINE).isEndsHidden)
    }
}
