package com.acp.snakemath.core.ui.drawing

import com.acp.snakemath.core.model.BoardTheme
import kotlin.math.round

/*
 * The scenery of SNOW, DESERT, CANDY and STONE, ported from `backdrops.js` of the surroundings design (T-044):
 * the same paths, colours and places. GRASS and NIGHT have the forest picture instead.
 */

private val scenes by lazy {
    mapOf(BoardTheme.SNOW to snow(), BoardTheme.DESERT to desert(), BoardTheme.CANDY to candy(),
        BoardTheme.STONE to stone())
}

/** [theme]'s scenery, or null where the forest picture is used. */
internal fun backdropOf(theme: BoardTheme): BackdropScene? = scenes[theme]

private fun rgb(value: Int) = 0xFF000000.toInt() or value

private fun faded(value: Int, opacity: Float) = (opacity * 255 + .5f).toInt() shl 24 or value

/** A number of a path, to two places. */
private fun n(value: Float): String = (round(value * 100) / 100).toString()

private fun circle(x: Float, y: Float, radius: Float) =
    "M${n(x - radius)} ${n(y)}A${n(radius)} ${n(radius)} 0 1 0 ${n(x + radius)} ${n(y)}" +
        "A${n(radius)} ${n(radius)} 0 1 0 ${n(x - radius)} ${n(y)}Z"

private fun dot(x: Float, y: Float, radius: Float, color: Int) = Shape(circle(x, y, radius), fill = color)

/** A shape of one colour, its outline stroked round in the same, as the design rounds its corners. */
private fun rounded(path: String, color: Int, width: Float) = Shape(path, fill = color, stroke = color, width = width)

private fun line(path: String, color: Int, width: Float) = Shape(path, stroke = color, width = width)

private fun single(piece: Shape, left: Float, top: Float, right: Float, bottom: Float) =
    Piece(left, top, right, bottom, listOf(piece))

// ---- Pieces, standing on 0,0 ----

private fun pine(needles: Int, trunk: Int, snow: Int? = null): Piece {
    val shapes = mutableListOf(Shape("M-5-12H5V2H-5Z", fill = trunk))
    for ((width, top, base) in listOf(Triple(38f, -52f, -8f), Triple(31f, -80f, -36f), Triple(23f, -106f, -64f))) {
        shapes += rounded("M0 ${n(top)}L${n(width)} ${n(base)}Q0 ${n(base + 9)} ${n(-width)} ${n(base)}Z", needles, 6f)
        if (snow != null) {
            val across = width * .03f
            shapes += rounded("M${n(across)} ${n(top - 4)}L${n(width * .62f + across)} ${n(top + (base - top) * .6f)}" +
                "q-6 7-10 0q-5 8-10 1q-4 7-9 0q-5 7-9-1Z", snow, 4f)
        }
    }
    return Piece(-41f, -113f, 41f, 3f, shapes)
}

private fun flake(color: Int) = Piece(-9f, -9f, 9f, 9f, listOf(0f, 60f, 120f).map {
    Shape("M0-8V8M-2.5-6L0-3.5L2.5-6M-2.5 6L0 3.5L2.5 6", stroke = color, width = 1.6f, turn = it)
})

private fun cactus(skin: Int, outline: Int, rib: Int? = null, flower: Int? = null): Piece {
    val trunk = "M0 0V-82"
    val arms = "M0-26H-22Q-26-26-26-30V-50M0-40H22Q26-40 26-44V-66"
    val shapes = mutableListOf(line(trunk, outline, 27f), line(arms, outline, 18f), line(trunk, skin, 22f),
        line(arms, skin, 13f))
    if (rib != null) shapes += line("M-5-6V-84M4-4V-86M-28-32V-51M24-46V-67", rib, 2.2f)
    if (flower != null) {
        shapes += listOf(dot(-5f, -95f, 5f, flower), dot(5f, -95f, 5f, flower), dot(0f, -99f, 5f, flower),
            dot(26f, -76f, 4f, flower), dot(0f, -95f, 3f, rgb(0xFFE27A)))
    }
    return Piece(-36f, if (flower != null) -105f else -97f, 36f, 14f, shapes)
}

private fun barrel(skin: Int, outline: Int, rib: Int, flower: Int) = Piece(-33f, -50f, 33f, 3f, listOf(
    Shape("M-24 0Q-32-38 0-40Q32-38 24 0Z", fill = skin, stroke = outline, width = 3f, round = false),
    line("M-13-2Q-19-30-3-38M0-1V-39M13-2Q19-30 3-38", rib, 2.2f),
    dot(-5f, -41f, 5f, flower), dot(5f, -41f, 5f, flower), dot(0f, -45f, 5f, flower),
    dot(0f, -41f, 3f, rgb(0xFFE27A))))

private fun lollipop(sweet: Int, swirl: Int, stick: Int, shine: Boolean = true): Piece {
    val shapes = mutableListOf(line("M0 4V-60", stick, 6f), dot(0f, -72f, 27f, sweet))
    for (i in 0 until 6) {
        shapes += Shape("M0-72Q14-76 13-95A27 27 0 0 1 25-82Q14-68 0-72Z", fill = swirl, turn = i * 60f,
            pivot = -72f)
    }
    if (shine) shapes += line("M-19-82Q-14-93-4-94", faded(0xFFFFFF, .75f), 4f)
    return Piece(-28f, -100f, 28f, 7f, shapes)
}

private fun cane(white: Int, red: Int): Piece {
    val path = "M0 2V-62A15 15 0 0 1 30-62V-54"
    return Piece(-8f, -84f, 38f, 9f, listOf(line(path, white, 13f),
        Shape(path, stroke = red, width = 13f, round = false, dash = 8f, gap = 9f),
        Shape("M-3 0V-62", stroke = faded(0xFFFFFF, .6f), width = 2.5f, round = false)))
}

private fun wrapped(paper: Int, stripe: Int) = Piece(-36f, -20f, 36f, 20f, listOf(
    rounded("M-15 0L-34-13Q-29 0-34 13ZM15 0L34-13Q29 0 34 13Z", paper, 4f),
    dot(0f, 0f, 17f, paper),
    Shape("M-9-14Q-2 0-9 14M1-17Q8 0 1 17M11-13Q16 0 11 13", stroke = stripe, width = 4.5f, round = false),
    line("M-10-7Q-7-12-2-13", faded(0xFFFFFF, .8f), 3f)))

private fun gum(color: Int, light: Int) = Piece(-23f, -37f, 23f, 6f,
    listOf(Shape("M-20 0Q-22-34 0-36Q22-34 20 0Q0 6-20 0Z", fill = color),
        line("M-12-16Q-11-27-3-30", light, 4f)) +
        listOf(4f to -24f, -6f to -8f, 10f to -12f, 2f to -14f, 13f to -3f, -13f to -4f)
            .map { (x, y) -> dot(x, y, 1.4f, faded(0xFFFFFF, .7f)) })

private fun rock(wide: Float, high: Float, body: Int, light: Int, dark: Int, moss: Int? = null): Piece {
    fun face(color: Int, vararg points: Pair<Float, Float>) = rounded(points.joinToString("L", "M", "Z") {
        "${n(it.first * wide)} ${n(it.second * high)}"
    }, color, 5f)
    val shapes = mutableListOf(
        face(body, -1f to 0f, -.93f to -.45f, -.5f to -.9f, .12f to -1f, .7f to -.72f, 1f to -.26f, .96f to 0f),
        face(light, -.9f to -.46f, -.5f to -.88f, .1f to -.97f, -.12f to -.6f, -.56f to -.4f),
        face(dark, .7f to -.68f, .97f to -.26f, .93f to 0f, .42f to 0f, .36f to -.42f))
    var left = -wide - 3
    var top = -high - 3
    var bottom = 3f
    if (moss != null) {
        shapes += rounded("M${n(-.62f * wide)} ${n(-.8f * high)}Q${n(-.2f * wide)} ${n(-1.16f * high)} " +
            "${n(.4f * wide)} ${n(-.93f * high)}q-5 11-12 5q-5 10-13 4q-6 9-12 2q-7 7-14-1Z", moss, 4f)
        left = minOf(left, .4f * wide - 54)
        top = -high * 1.05f - 3
        bottom = maxOf(bottom, -.8f * high + 14)
    }
    return Piece(left, top, wide + 3, bottom, shapes)
}

private fun spike(wide: Float, long: Float, color: Int, light: Int) = Piece(-wide, 0f, wide, long + 4, listOf(
    Shape("M${n(-wide)} 0H${n(wide)}L${n(wide * .18f)} ${n(long)}Q0 ${n(long + 4)} " +
        "${n(-wide * .12f)} ${n(long * .96f)}Z", fill = color),
    Shape("M${n(-wide * .6f)} 0H${n(-wide * .1f)}L${n(-wide * .02f)} ${n(long * .8f)}Z", fill = light)))

// ---- Scenes ----

private fun snow(): BackdropScene {
    val far = pine(rgb(0x1B5078), rgb(0x174567))
    val near = pine(rgb(0x2F7FAE), rgb(0x22628A), rgb(0xF4FBFF))
    val icicles = listOf(Triple(14f, 26f, 0x3F82AE), Triple(34f, 44f, 0x4B92C0), Triple(54f, 22f, 0x3F82AE),
        Triple(74f, 33f, 0x3A7AA5), Triple(93f, 15f, 0x3F82AE), Triple(316f, 20f, 0x3A7AA5),
        Triple(334f, 36f, 0x3F82AE), Triple(352f, 24f, 0x4B92C0), Triple(374f, 46f, 0x3F82AE))
        .map { (x, long, color) -> Placed(spike(9f, long, rgb(color), rgb(0x7DB9DD)), x, 0f, alpha = .75f) }
    val star = flake(rgb(0xD6EEFF))
    val flakes = listOf(listOf(352f, 150f, 1.1f, .45f), listOf(120f, 56f, .7f, .4f), listOf(262f, 48f, .8f, .4f),
        listOf(66f, 150f, .6f, .5f), listOf(368f, 218f, .8f, .4f), listOf(20f, 214f, .7f, .35f))
        .map { (x, y, size, opacity) -> Placed(star, x, y, size, alpha = opacity) }
    val flecks = listOf(92f to 98f, 300f to 84f, 206f to 52f, 48f to 190f, 340f to 190f, 376f to 110f,
        12f to 150f, 150f to 60f, 318f to 140f).mapIndexed { i, (x, y) ->
        val radius = 1.5f + i % 3 * .6f
        Placed(single(dot(0f, 0f, radius, rgb(0xE6F5FF)), -radius, -radius, radius, radius), x, y, alpha = .45f)
    }
    return BackdropScene(edge = rgb(0x0F3354), glow = rgb(0x215F8E),
        hanging = icicles,
        sky = flakes + flecks,
        far = listOf(Placed(far, 20f, 284f, 1.15f), Placed(far, 62f, 290f, .72f), Placed(far, 372f, 288f, 1.2f),
            Placed(far, 330f, 292f, .7f)),
        mid = Ground("M0 278Q70 256 150 284T300 280T390 272V844H0Z", rgb(0x1C527B), rgb(0x164567)),
        back = Ground("M0 742Q50 726 92 778T195 822T298 778Q340 726 390 742V844H0Z", rgb(0xCFE8F8), rgb(0x86B9DA)),
        standing = listOf(Placed(near, 30f, 806f, .62f), Placed(near, 362f, 808f, .66f),
            Placed(near, 74f, 822f, .36f)),
        front = Ground("M0 786Q34 768 70 800T150 832T240 834T322 798Q352 770 390 788V844H0Z", rgb(0xFFFFFF),
            rgb(0xB5DAF2)),
        // The lines of the drifts.
        lying = listOf(
            Placed(single(line("M0 0Q18-10 34 2", rgb(0x9CCBEA), 3f), -2f, -10f, 36f, 4f), 12f, 800f),
            Placed(single(line("M-34 4Q-18-8 0 0", rgb(0x9CCBEA), 3f), -36f, -10f, 2f, 6f), 374f, 800f)))
}

private fun desert(): BackdropScene {
    val far = cactus(rgb(0x6E3B17), rgb(0x6E3B17))
    val near = cactus(rgb(0x5E9A3C), rgb(0x2F5A20), rgb(0x93C95C), rgb(0xF58BA8))
    val sun = Piece(-54f, -54f, 54f, 54f, listOf(dot(0f, 0f, 54f, faded(0xF2A33A, .14f)),
        dot(0f, 0f, 36f, faded(0xF2A33A, .3f)), dot(0f, 0f, 24f, faded(0xF7B94F, .5f))))
    val clouds = Piece(0f, 26f, 92f, 56f, listOf(
        Shape("M0 34Q26 26 40 34T84 32Q92 40 78 42H0Z", fill = rgb(0x8A4E20)),
        Shape("M0 52Q18 46 34 52T52 56H0Z", fill = rgb(0x8A4E20))))
    // The mountains' places are those of the design, measured from the horizon.
    val west = single(Shape("M0 226H18L26 206H58L70 240L96 286H0Z", fill = rgb(0x5E3012)), 0f, 206f, 96f, 286f)
    val east = single(Shape("M0 214H-28L-38 200H-60L-70 236L-98 288H0Z", fill = rgb(0x5E3012)), -98f, 200f, 0f, 288f)
    return BackdropScene(edge = rgb(0x43210D), glow = rgb(0x7D431A),
        hanging = listOf(Placed(sun, 338f, 34f), Placed(clouds, 0f, 0f, alpha = .55f)),
        far = listOf(Placed(west, 0f, 0f), Placed(east, 390f, 0f), Placed(far, 24f, 290f, 1.12f),
            Placed(far, 366f, 292f, 1.2f), Placed(far, 322f, 294f, .62f)),
        mid = Ground("M0 282Q80 262 170 286T390 274V844H0Z", rgb(0x653513), rgb(0x532A0F)),
        back = Ground("M0 760Q60 742 112 790T214 822T390 752V844H0Z", rgb(0xC9843A), rgb(0x9A5C23)),
        standing = listOf(Placed(near, 38f, 830f, .72f), Placed(near, 350f, 832f, .74f)),
        front = Ground("M0 806Q46 794 96 820T214 836T312 818T390 802V844H0Z", rgb(0xF7CB78), rgb(0xD08F3E)),
        lying = listOf(Placed(barrel(rgb(0x6FA845), rgb(0x2F5A20), rgb(0xA9D670), rgb(0xF58BA8)), 84f, 836f, .62f),
            Placed(barrel(rgb(0x6FA845), rgb(0x2F5A20), rgb(0xA9D670), rgb(0xFFD25E)), 306f, 838f, .5f),
            // Lines in the sand.
            Placed(single(line("M0 0Q18-7 36 0", rgb(0xB87430), 2.5f), -2f, -7f, 38f, 2f), 8f, 822f),
            Placed(single(line("M-40 2Q-22-6 0 0", rgb(0xB87430), 2.5f), -42f, -7f, 2f, 4f), 376f, 836f)))
}

private fun candy(): BackdropScene {
    val icing = rgb(0xB24A7B)
    val icingLow = rgb(0x8E3560)
    fun drip(path: String, left: Float, right: Float) =
        single(Shape(path, fill = icing, fillTo = icingLow), left, 0f, right, 50f)
    val west = drip("M0 0H128V8Q108 4 98 14Q88 30 78 14Q68 6 58 30Q48 58 38 26Q28 8 18 22Q8 40 0 18Z", 0f, 128f)
    val east = drip("M-128 0H0V16Q-8 40-18 20Q-28 6-38 26Q-46 56-56 28Q-64 8-76 16Q-86 34-96 14Q-106 4-128 8Z",
        -128f, 0f)
    val sprinkles = listOf(Triple(104f, 74f, 0xF28AB8), Triple(286f, 70f, 0x8FD9F2), Triple(54f, 136f, 0xF7D548),
        Triple(344f, 146f, 0xA6DA24), Triple(206f, 54f, 0xFFFFFF)).mapIndexed { i, (x, y, color) ->
        Placed(single(line("M-4 0H4", rgb(color), 3.5f), -6f, -6f, 6f, 6f), x, y, turn = i * 47f, alpha = .5f)
    }
    val dimStick = rgb(0xE9C3B0)
    val stick = rgb(0xFFF3E6)
    val striped = cane(rgb(0xFFFFFF), rgb(0xEE3F6B))
    return BackdropScene(edge = rgb(0x35150F), glow = rgb(0x6B3429),
        hanging = listOf(Placed(west, 0f, 0f, alpha = .75f), Placed(east, 390f, 0f, alpha = .75f)),
        // Between the two drips, stretched over whatever the screen's width leaves there.
        band = single(Shape("M128 0H262V8H128Z", fill = icing, fillTo = icingLow), 128f, 0f, 262f, 50f),
        bandAlpha = .75f,
        sky = sprinkles,
        far = listOf(
            Placed(lollipop(rgb(0xF28AB8), rgb(0xC2527F), dimStick, false), 24f, 290f, 1.12f, alpha = .27f),
            Placed(lollipop(rgb(0xFFD9A0), rgb(0xD98A4E), dimStick, false), 66f, 292f, .7f, alpha = .27f),
            Placed(lollipop(rgb(0xF7A8D0), rgb(0xA6509A), dimStick, false), 368f, 292f, 1.18f, alpha = .27f),
            Placed(cane(rgb(0xF3D7DD), rgb(0xC2527F)), 316f, 292f, .8f, alpha = .27f)),
        mid = Ground("M0 280Q50 262 100 282T200 282T300 280T390 276V844H0Z", rgb(0x4C221A), rgb(0x411B14)),
        back = Ground("M0 768Q44 744 96 786T195 824T300 784Q346 744 390 764V844H0Z", rgb(0x8A4A38), rgb(0x6A3327)),
        standing = listOf(Placed(lollipop(rgb(0xF9609C), rgb(0xFFD9E8), stick), 22f, 822f, .8f),
            Placed(striped, 56f, 832f, .76f),
            Placed(lollipop(rgb(0x5CC4EA), rgb(0xE2F6FF), stick), 366f, 828f, .8f),
            Placed(striped, 316f, 834f, .7f)),
        front = Ground("M0 814Q20 800 40 814T80 818T120 828T160 834H230Q250 836 270 828T310 818T350 814T390 808" +
            "V844H0Z", rgb(0xFFC1DB), rgb(0xE878AA)),
        lying = listOf(Placed(gum(rgb(0x8ED03C), rgb(0xE3F8B8)), 100f, 836f, .62f),
            Placed(gum(rgb(0xF7C62B), rgb(0xFFF0B0)), 290f, 836f, .62f),
            Placed(wrapped(rgb(0xF7C62B), rgb(0xFF8A3C)), 36f, 829f, .56f, turn = -10f),
            Placed(wrapped(rgb(0xB27CF0), rgb(0xF1E2FF)), 350f, 830f, .58f, turn = 10f)))
}

private fun stone(): BackdropScene {
    val moss = rgb(0x7FA65A)
    fun distant(wide: Float, high: Float) = rock(wide, high, rgb(0x2F383E), rgb(0x364047), rgb(0x283035))
    fun boulder(wide: Float, high: Float) =
        rock(wide, high, rgb(0x5C6870), rgb(0x77848D), rgb(0x434D55), moss)
    fun grey(wide: Float, high: Float) = rock(wide, high, rgb(0x6B7780), rgb(0x8D9AA3), rgb(0x4E5961))
    fun pale(wide: Float, high: Float, mossy: Int? = null) =
        rock(wide, high, rgb(0x87949D), rgb(0xAAB6BE), rgb(0x626E77), mossy)
    fun dull(wide: Float, high: Float) = rock(wide, high, rgb(0x7A8790), rgb(0x9BA8B1), rgb(0x5A666E))
    val stalactites = listOf(10f to 46f, 34f to 30f, 56f to 56f, 80f to 24f, 100f to 14f, 300f to 16f,
        318f to 30f, 340f to 58f, 362f to 34f, 382f to 50f).mapIndexed { i, (x, long) ->
        Placed(spike(15f, long, rgb(if (i % 2 != 0) 0x38434A else 0x414D55), rgb(0x55626B)), x, -2f, alpha = .9f)
    }
    return BackdropScene(edge = rgb(0x1B2125), glow = rgb(0x3A444B),
        hanging = stalactites,
        far = listOf(Placed(distant(46f, 96f), 16f, 292f), Placed(distant(30f, 48f), 64f, 296f),
            Placed(distant(48f, 110f), 374f, 292f), Placed(distant(32f, 52f), 322f, 296f)),
        mid = Ground("M0 282Q90 268 180 288T390 278V844H0Z", rgb(0x2D353B), rgb(0x252C31)),
        standing = listOf(Placed(boulder(46f, 62f), 20f, 812f), Placed(boulder(48f, 68f), 372f, 812f),
            Placed(grey(30f, 36f), 74f, 826f), Placed(grey(32f, 40f), 318f, 826f)),
        front = Ground("M0 820Q60 806 120 826T270 828T390 816V844H0Z", rgb(0x6B7780), rgb(0x48525A)),
        lying = listOf(Placed(pale(26f, 25f, moss), 24f, 840f), Placed(dull(15f, 14f), 58f, 843f),
            Placed(pale(13f, 12f), 108f, 842f), Placed(pale(27f, 28f, moss), 366f, 841f),
            Placed(dull(17f, 16f), 328f, 843f), Placed(pale(12f, 11f), 284f, 842f)))
}
