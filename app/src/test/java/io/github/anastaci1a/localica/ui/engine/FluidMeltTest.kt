package io.github.anastaci1a.localica.ui.engine

import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.asAndroidPath
import io.github.anastaci1a.localica.navigation.InterfaceSettings
import io.github.anastaci1a.localica.ui.*
import io.github.anastaci1a.localica.ui.spec.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.math.*
import kotlin.random.Random

/** #1083: a flight's outline against the definition of its melt: the union of the two bodies, blurred by a Gaussian of the melt's radius, is
 * at least half covered inside it. The reference samples that far finer than the app does. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class FluidMeltTest {
    /** In pixels each body's left, top, right, bottom and corner, then the radius of every melt to try on them. */
    private val fixtures = """
S1: 306.3305 411.6207 773.6695 1312.9354 233.6695 499.5503 331.0704 580.4497 411.9698 34.3557; 56.25
S2: 358.9178 377.4736 541.0822 943.0228 91.0822 401.8164 282.2825 498.1836 378.6496 38.2204; 56.25
S3: 126.837 -83.5701 1822.2255 768.9657 426.2679 921.7493 766.8507 1029.821 874.9224 49.7966; 56.25
S4: 387.0234 77.6709 821.211 299.5469 110.938 532.865 38.6356 604.5061 80.2723 20.8183; 56.25
row 29883: 132.3111 370.0675 1247.4157 2411.2569 557.5523 862.3518 2406.8588 1025.3849 2569.8919 74.4593; 56.25
row 29763: 370.609 1781.7674 928.766 2541.8413 184.2748 474.4888 2541.936 824.8862 2892.3335 87.6872; 43.7377
row 62179: 2093.5053 568.9501 2260.2447 730.4249 80.7374 1555.4334 28.2459 2798.3166 1271.1291 621.4416; 1.1201
crossing: 33.7508 932.0113 866.23 1476.5057 78.9571 168.746 1464.0322 208.1242 1503.4105 19.6889; 0.3323
S5: 0 0 900 900 30 900.45 40 1530.45 860 22.65; 56.25
edge 1: 33.7607 33.8728 539.9723 1019.9924 78.934 179.0874 4.6939 251.6312 77.2378 36.2719; 0.5462
edge 2: 33.7915 1176.6848 978.7267 1721.1784 79.0878 569.5272 1696.0608 622.9771 1749.5107 26.7238; 0.4551
edge 3: 33.785 85.447 736.775 629.878 79.079 250.919 606.872 302 657.953 25.54; 0.9895
tangent circles R12, melt 20: 0 0 67.5 67.5 33.75 67.5 0 135 67.5 33.75; 56.25
tangent circles R25.6: 0 0 144 144 72 144 0 288 144 72; 56.25 14.686
tangent circles R60/20, melt 20: 0 0 337.5 337.5 168.75 337.5 112.5 450 225 56.25; 56.25
1px apart: 0 0 281.25 168.75 56.25 282.25 0 563.5 168.75 56.25; 56.25 14.686 1.125
3s apart, melt 20: 0 0 281.25 168.75 56.25 450 0 731.25 168.75 56.25; 56.25
3s apart, melt 5.2: 0 0 281.25 168.75 56.25 325.3081 0 606.5581 168.75 56.25; 14.686
11 in 250, melt 20: 0 0 703.125 703.125 78.75 337.5 14.0625 368.4375 45 15.4688; 56.25
11 on edge of 250: 0 0 703.125 703.125 78.75 281.25 -15.4688 312.1875 15.4688 15.4688; 56.25 14.686
thin 0.9s + block, melt 20: 0 0 562.5 50.625 25.3125 168.75 112.5 450 393.75 78.75; 56.25
thin 1.36s long, melt 20: 0 0 843.75 76.5 38.25 0 337.5 843.75 618.75 78.75; 56.25
thin 1.34s long, melt 20: 0 0 843.75 75.375 37.6875 0 337.5 843.75 618.75 78.75; 56.25
thin 3pt, melt 5.2: 0 0 562.5 8.4375 4.2188 168.75 14.0625 450 295.3125 78.75; 14.686
largest menu: 40 200 1040 2200 78.75 870 130 986 246 58; 56.25 14.686 4.6448 1.125
largest menu r12.5: 40 200 1040 2200 35.1563 870 130 986 246 58; 56.25 14.686 4.6448 1.125
row trigger: 60 300 1005 447 33.75 300 380 956 1167 35.1563; 56.25 14.686 1.125
wide 6:1, melt 20: 0 0 843.75 112.5 56.25 562.5 28.125 956.25 140.625 56.25; 56.25
tall 6:1, melt 20: 0 0 112.5 1968.75 56.25 28.125 1687.5 140.625 2081.25 56.25; 56.25
wide 9:1, melt 5.2: 0 0 1968.75 140.625 56.25 1687.5 84.375 2250 225 56.25; 14.686
tall 9:1: 0 0 140.625 1968.75 56.25 84.375 1687.5 225 2250 56.25; 14.686 4.6448
F10: 0 0 240 240 120 289.35 0 529.35 240 120; 52.5
F11: 0 0 400 400 8 470.875 0 870.875 400 8; 52.5
F1: 43.4323 995.1427 825.5842 1530 267.4287 233.2762 1584.8967 388.9779 1740.5984 72.3688; 56.25
F2: 409.3596 324.0917 490.6404 454.1353 40.6404 382.7543 165.469 517.2457 299.9603 44.0396; 45.6384
F3: 782.772 185.9112 1006.8995 470.436 112.0638 897.8215 47.9158 1011.4548 161.5491 56.8166; 39.7922
F4: 87.1117 2266.3778 167.8335 2452.1197 40.3609 50.8339 2510.5899 171.5707 2631.3267 60.3684; 51.2579
F5: 1117.7059 1864.1663 1247.2628 2280.0148 64.7784 1170.5488 2473.7973 1268.5058 2571.7543 48.9785; 41.648
F6: 730.7873 1605.5228 808.1368 1753.5639 38.6748 725.6369 1780.805 840.3441 1895.5123 57.3536; 50.489
F7: 606.4661 444.7088 692.9089 651.5655 43.2214 584.5589 235.1877 714.8161 365.4449 65.1286; 55.5949
F8: 81.5421 2273.5233 167.128 2476.9714 42.7929 41.7375 2603.7803 172.305 2734.3477 65.2837; 55.4849
F9: 349.4307 1674.213 949.9443 2307.0142 300.2568 597.8931 2342.5726 701.4819 2446.1614 51.7944; 45.9398""".trim().lines().flatMap { row ->
        val (name, bodies, melts) = row.split(": ", "; "); val b = bodies.split(' ').map { it.toFloat() }.toFloatArray()
        melts.split(' ').map { Triple(name, it.toFloat(), b) }
    }

    private fun flight() = GlassSilhouetteFrame(GlassSilhouetteGeometry(emptyList()), true)
    private fun GlassSilhouetteFrame.show(sigma: Float, bodies: FloatArray) = apply { fly { for (i in 0..9) it[i / 5 * 6 + i % 5] = bodies[i]; it[12] = sigma } }
    private fun GlassSilhouetteFrame.points() = path.asAndroidPath().approximate(.01f)
    /** What the outline draws: from x, y to x, y. A new contour starts at the length where the last one ended, and a path without any is still
     * approximated by two points at 0, 0. */
    private fun GlassSilhouetteFrame.lines() = if (path.isEmpty) emptyList<FloatArray>() else points().let { p -> (3 until p.size step 3).filter { p[it] > p[it - 3] }.map { floatArrayOf(p[it - 2], p[it - 1], p[it + 1], p[it + 2]) } }

    private fun distance(b: FloatArray, at: Int, x: Float, y: Float): Float {
        val dx = max(b[at] - x, x - b[at + 2]) + b[at + 4]; val dy = max(b[at + 1] - y, y - b[at + 3]) + b[at + 4]; val ox = max(dx, 0f); val oy = max(dy, 0f)
        return min(max(dx, dy), 0f) + sqrt(ox * ox + oy * oy) - b[at + 4]
    }
    /** The coverage at [z] radii inside a straight edge. */
    private fun normal(z: Double) = .5 + (0 until 1000).sumOf { exp(-((it + .5) * z / 1000).pow(2) / 2) } * z / 1000 / sqrt(2 * PI)

    private inner class Reference(sigma: Float, b: FloatArray) {
        val step = max(.25f, max(min(1f, sigma / 4), sigma / 40)); private val room = 4 * sigma + 4
        val left = min(b[0], b[5]) - room; val top = min(b[1], b[6]) - room
        val columns = ceil((max(b[2], b[7]) + room - left) / step).toInt() + 1; val rows = ceil((max(b[3], b[8]) + room - top) / step).toInt() + 1
        val covered = FloatArray(columns * rows) { q ->
            val x = left + q % columns * step; val y = top + q / columns * step; val one = distance(b, 0, x, y); val two = distance(b, 5, x, y)
            if (max(abs(one), abs(two)) >= step) (.5f - min(one, two) / step).coerceIn(0f, 1f) else {
                var sum = 0f
                for (k in 0..15) { val u = x + (k % 4 - 1.5f) * step / 4; val v = y + (k / 4 - 1.5f) * step / 4
                    sum += (.5f - 4 * min(distance(b, 0, u, v), distance(b, 5, u, v)) / step).coerceIn(0f, 1f) / 16 }
                sum
            }
        }
        private val variance = sigma * sigma - step * step / 12; private val reach = ceil(4 * sqrt(variance) / step).toInt()
        private val weights = FloatArray(2 * reach + 1) { exp(-((it - reach) * step).pow(2) / (2 * variance)) }.let { all -> val sum = all.sum(); FloatArray(all.size) { all[it] / sum } }
        init { blur(rows, columns, columns, 1); blur(columns, 1, rows, columns) }
        private fun blur(lines: Int, line: Int, count: Int, stride: Int) {
            val from = FloatArray(count + 2 * reach)
            for (j in 0 until lines) {
                for (i in 0 until count) from[i + reach] = covered[j * line + i * stride]
                for (i in 0 until count) { var sum = 0f; for (k in weights.indices) sum += weights[k] * from[i + k]; covered[j * line + i * stride] = sum }
            }
        }
        fun at(x: Float, y: Float): Float {
            val u = (x - left) / step; val v = (y - top) / step; val q = v.toInt() * columns + u.toInt(); val a = u - u.toInt(); val b = v - v.toInt()
            return (covered[q] * (1 - a) + covered[q + 1] * a) * (1 - b) + (covered[q + columns] * (1 - a) + covered[q + columns + 1] * a) * b
        }
        fun lines(): List<FloatArray> = buildList { for (q in 0 until covered.size - columns) if (q % columns < columns - 1) {
            val hits = mutableListOf<Float>()
            fun cross(a: Int, b: Int) { val u = covered[a] - .5f; val v = covered[b] - .5f; if ((u < 0) != (v < 0)) { val t = u / (u - v)
                hits += left + (a % columns + (b % columns - a % columns) * t) * step; hits += top + (a / columns + (b / columns - a / columns) * t) * step } }
            cross(q, q + 1); cross(q + 1, q + columns + 1); cross(q + columns, q + columns + 1); cross(q, q + columns)
            for (k in 0..hits.size - 4 step 4) add(FloatArray(4) { hits[k + it] })
        } }
    }

    /** At most a quarter of a pixel apart. */
    private inline fun List<FloatArray>.along(visit: (Float, Float) -> Unit) { for ((ax, ay, bx, by) in this) {
        val n = ceil(hypot(bx - ax, by - ay) * 4).toInt().coerceAtLeast(1)
        for (k in 0..n) visit(ax + (bx - ax) * k / n, ay + (by - ay) * k / n)
    } }
    private fun farthest(from: List<FloatArray>, to: List<FloatArray>): Float { var worst = 0f; from.along { x, y ->
        var near = Float.MAX_VALUE
        for ((ax, ay, bx, by) in to) { val u = bx - ax; val v = by - ay; val t = (((x - ax) * u + (y - ay) * v) / max(u * u + v * v, 1e-9f)).coerceIn(0f, 1f)
            near = min(near, (x - ax - u * t).pow(2) + (y - ay - v * t).pow(2)) }
        worst = max(worst, sqrt(near)) }; return worst }

    /** Whatever the reference puts further from its outline than the bound is on the same side of the app's; on a straight edge that is a distance in pixels. */
    private fun assertMelt(name: String, sigma: Float, bodies: FloatArray, frame: GlassSilhouetteFrame, near: Boolean = false) {
        val h = frame.grid[2]; val bound = max(.25f, .02f * sigma) + h * h / (6 * max(sigma, h / 2)); val most = normal(bound.toDouble() / sigma); val least = 1 - most
        val reference = Reference(sigma, bodies); val lines = frame.lines()
        lines.along { x, y -> val covered = reference.at(x, y); if (covered < least || covered > most) fail("$name: the outline runs through $x, $y, covered by $covered, not $least to $most") }
        val crossings = List(reference.rows) { mutableListOf<Float>() }
        for ((ax, ay, bx, by) in lines) for (j in ceil((min(ay, by) - reference.top) / reference.step).toInt()..((max(ay, by) - reference.top) / reference.step).toInt()) {
            val y = reference.top + j * reference.step
            if ((ay > y) != (by > y)) crossings[j] += ax + (y - ay) / (by - ay) * (bx - ax)
        }
        for ((j, row) in crossings.withIndex()) { row.sort(); var passed = 0
            for (i in 0 until reference.columns) {
                while (passed < row.size && row[passed] <= reference.left + i * reference.step) passed++
                val covered = reference.covered[j * reference.columns + i]
                if (if (passed % 2 == 1) covered < least else covered > most) fail("$name: sample $i, $j, covered by $covered, is on the wrong side of the outline")
            }
        }
        if (near) reference.lines().let { assertTrue("$name: the outlines are further than $bound px apart", max(farthest(lines, it), farthest(it, lines)) <= bound) }
        assertEquals("$name: a union failed", 0, frame.failedUnions)
    }

    @Test fun everyPointIsOnItsSideOfTheOutline() { for ((name, sigma, b) in fixtures) assertMelt("$name, melt $sigma", sigma, b, flight().show(sigma, b)) }

    @Test fun aRealFlightsOutlineIsTheMelts() {
        val spec = (uiSpec(InterfaceSettings(), UiSpecData(popupMotion = FluidPopupMotion), ExpansionGeometryDomain(1000f, 4000f, 1f / 30)) as SpecResult.Accepted).spec
        val s = 2.625f; val home = Rect(328 * s, 58 * s, 372 * s, 102 * s); val menu = Rect(130 * s, 110 * s, 380 * s, 410 * s)
        // Closing, the melt comes to rest at 20 once it is within (1 / 2.625)² of it, 78 ms in. At 80 ms it turns back, and is at 20(1 + u)e^-u with u = 2π / .42 · (14 / 60 - .08).
        val melts = mapOf("open 2" to 16f, "open 4" to 19.6f, "open 18" to 13.7f, "open 24" to 5.2f, "open 30" to 1.7f, "close 14" to 6.645f)
        EngineHarness(spec = spec).use { h ->
            h.setContext(60); val motion = PopupWindowMotion(h.clock, spec.expansion, "fluid", false, quiet = false, kind = PopupKind.Menu)
            motion.show(true); motion.place(home, menu, s, corner = 25 * s)
            fun rest() { while (h.clock.activeCount > 0) h.advance(1.0 / 60) }
            rest(); assertTrue(motion.expansion.acknowledgeNativeGate(motion.expansion.nativeGeneration))
            for ((case, frames) in listOf("open" to setOf(1, 2, 3, 6, 7, 12, 18, 24, 30), "close" to setOf(2, 5, 14))) {
                if (case == "close") { rest(); motion.show(false) }
                for (n in 1..30) {
                    h.advance(1.0 / 60)
                    val frame = flight().apply { fly { motion.slots(home, 22 * s, motionPixelRect(menu), Offset.Zero, s, it) } }; val slots = frame.slots
                    melts["$case $n"]?.let { assertEquals("$case $n: the melt in dp", it, slots[12] / s, .06f) }
                    if (n in frames) assertMelt("$case $n", slots[12], FloatArray(10) { slots[it / 5 * 6 + it % 5] }, frame, near = true)
                }
            }
            motion.dispose()
        }
    }

    /** The melt's radius at which a twelfth of the squared step equals its square, for bodies held still. */
    @Test fun theUnionTakesOverWhereTheSamplesCannotCarryTheMelt() {
        val held = listOf("edge 1" to 1.1396f, "edge 2" to 1.0917f, "edge 3" to 1.0849f, "row 62179" to 5.9249f, "crossing" to 1.0503f).map { (name, sigma) -> Triple(name, sigma, fixtures.first { it.first == name }.third) } +
            listOf(Triple("flats overlap", .7234f, floatArrayOf(0f, 0f, 900f, 300f, 30f, 200f, 299f, 500f, 500f, 30f)), Triple("corners overlap", 1.1561f, floatArrayOf(0f, 0f, 600f, 600f, 80f, 560f, 560f, 900f, 900f, 40f)),
                Triple("far apart", 1.3133f, floatArrayOf(0f, 0f, 600f, 300f, 80f, 700f, 100f, 900f, 300f, 40f)))
        for ((name, sigma, bodies) in held) {
            val union = flight().show(0f, bodies).points()
            assertTrue("$name: the union below", flight().show(sigma * .999f, bodies).points().contentEquals(union))
            val above = flight().show(sigma * 1.001f, bodies)
            assertTrue("$name: the contour above", above.melted && !above.points().contentEquals(union))
        }
    }

    @Test fun cutsLeaveCornersWholeAndEveryContourCloses() {
        val random = Random(1083); val frame = flight()
        fun body(x: Float, y: Float): FloatArray { val w = 10 + random.nextFloat().pow(2) * 1800; val h = 10 + random.nextFloat().pow(2) * 2200
            return floatArrayOf(x - w / 2, y - h / 2, x + w / 2, y + h / 2, random.nextFloat() * min(w, h) / 2) }
        val pairs = generateSequence { Triple("random", (if (random.nextInt(3) == 0) 3f else 56f) * random.nextFloat(), body(500f, 900f) + body(random.nextFloat() * 1080, random.nextFloat() * 2300)) }.take(10_000)
        for ((name, sigma, b) in fixtures.asSequence() + pairs) {
            frame.show(sigma, b); val cuts = frame.cuts; val g = frame.grid; val label = "$name, melt $sigma, bodies ${b.toList()}"
            for (at in 0..10 step 2) for (i in 0..5 step 5) { val edge = b[i + at / 6]; val far = b[i + at / 6 + 2]; val room = 3 * sigma; val corner = b[i + 4] + room
                for ((from, to) in listOf(edge - room to edge + corner, far - corner to far + room))
                    assertTrue("$label: cut ${at / 2} takes from a corner", cuts[at + 1] == 0f || min(to, cuts[at] + cuts[at + 1]) - max(from, cuts[at]) < .01f) }
            assertTrue("$label: ${g[3]} by ${g[4]} samples", g[3] * g[4] <= 4096 && max(g[3], g[4]) <= 128)
            fun squeezed(v: Float, axis: Int) = (axis * 6..axis * 6 + 4 step 2).fold(v) { out, i -> out - min(cuts[i + 1], max(0f, v - cuts[i])) }
            // Without the cuts no line is longer than a cell's diagonal, the one that closes a contour included.
            if (frame.melted) for ((ax, ay, bx, by) in frame.lines()) assertTrue("$label: a line from $ax, $ay to $bx, $by",
                hypot(squeezed(ax, 0) - squeezed(bx, 0), squeezed(ay, 1) - squeezed(by, 1)) < 1.5f * g[2])
        }
    }

    @Test fun noBoxOutgrowsTheSamplesOrTheLensBitmap() {
        val random = Random(1083); val grid = FloatArray(5)
        for (n in 0 until 10_000) {
            val box = FloatArray(12); box[2] = 1 + random.nextFloat().pow(3) * 6000; box[3] = 1 + random.nextFloat().pow(3) * 6000; val sigma = random.nextFloat() * 60
            meltGrid(box, sigma, grid); val (x, y, step, columns, rows) = grid
            assertTrue("${box.toList()}, melt $sigma: $columns by $rows samples", columns * rows <= 4096 && max(columns, rows) <= 128)
            assertTrue("${box.toList()}, melt $sigma: the samples end inside the blur", max(x, y) <= -2.5f * sigma + .01f && min(x + (columns - 1) * step - box[2], y + (rows - 1) * step - box[3]) >= 2.5f * sigma - .01f)
        }
    }
}
