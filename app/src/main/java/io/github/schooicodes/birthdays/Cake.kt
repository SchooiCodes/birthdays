package io.github.schooicodes.birthdays

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

private val DripLengths = floatArrayOf(.45f, .8f, .3f, 1f, .55f, .35f, .75f, .5f)

/** Appends a run of icing drips, travelling right to left from ([right], [top]) to [left]. */
private fun Path.drips(left: Float, right: Float, top: Float, depth: Float, count: Int) {
    // [count] drips with a gap between each, filling the width exactly.
    val step = (right - left) / (count - .32f)
    val drip = step * .68f
    val gap = step - drip
    var x = right
    repeat(count) { i ->
        val bottom = top + gap / 2 + (depth - gap / 2 - drip / 2).coerceAtLeast(0f) * DripLengths[i % DripLengths.size]
        lineTo(x, bottom)
        arcTo(Rect(x - drip, bottom - drip / 2, x, bottom + drip / 2), 0f, 180f, false)
        x -= drip
        if (i < count - 1) {
            lineTo(x, top + gap / 2)
            arcTo(Rect(x - gap, top, x, top + gap), 0f, -180f, false)
            x -= gap
        }
    }
}

/** A colour field whose lower edge drips like icing. Leave [depth] of empty space at the bottom. */
class DripShape(private val depth: Dp) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val d = with(density) { depth.toPx() }
        val count = (size.width / with(density) { 44.dp.toPx() }).toInt().coerceAtLeast(5)
        // The last drip runs off the left edge, so both sides look cropped.
        val overshoot = size.width / count * .3f
        return Outline.Generic(Path().apply {
            moveTo(-overshoot, 0f)
            lineTo(size.width + overshoot, 0f)
            drips(-overshoot, size.width + overshoot, size.height - d, d, count)
            close()
        })
    }
}

/** A cake topped with number candles for [age], or with [candles] plain ones when there's no age to show. */
@Composable
fun Cake(age: Int?, modifier: Modifier = Modifier, candles: Int = 1) {
    val measurer = rememberTextMeasurer()
    val dark = isSystemInDarkTheme()
    Canvas(modifier) { cake(age, candles, measurer, dark) }
}

private fun DrawScope.cake(age: Int?, candles: Int, measurer: TextMeasurer, dark: Boolean) {
    // Work in a 260 x 200 box, centred on the bottom edge.
    val u = minOf(size.width / 260f, size.height / 200f)
    val ox = (size.width - 260 * u) / 2
    val oy = size.height - 200 * u
    fun at(x: Float, y: Float) = Offset(ox + x * u, oy + y * u)

    if (age != null && age > 0) numberCandles(age.toString(), measurer, at(130f, 118f), u)
    else candles.coerceIn(1, 5).let { n ->
        repeat(n) { plainCandle(at(130f + (it - (n - 1) / 2f) * 34f, 118f), u) }
    }

    // Plate
    drawOval(Plum.copy(alpha = if (dark) .5f else .16f), at(8f, 184f), Size(244 * u, 16 * u))
    drawOval(Color.White, at(14f, 178f), Size(232 * u, 16 * u))

    // Sponge
    val body = Path().apply {
        val a = at(35f, 118f); val b = at(225f, 188f)
        moveTo(a.x, a.y); lineTo(b.x, a.y); lineTo(b.x, b.y - 8 * u)
        quadraticTo(b.x, b.y, b.x - 8 * u, b.y); lineTo(a.x + 8 * u, b.y)
        quadraticTo(a.x, b.y, a.x, b.y - 8 * u); close()
    }
    clipPath(body) {
        drawRect(Butter, at(35f, 110f), Size(190 * u, 90 * u))
        drawRect(Cherry, at(35f, 160f), Size(190 * u, 9 * u))
        drawRect(Flame.copy(alpha = .35f), at(190f, 110f), Size(40 * u, 90 * u))
    }

    // Icing
    val icing = Path().apply {
        val a = at(28f, 106f); val b = at(232f, 122f); val r = 12 * u
        moveTo(a.x, b.y); lineTo(a.x, a.y + r); quadraticTo(a.x, a.y, a.x + r, a.y)
        lineTo(b.x - r, a.y); quadraticTo(b.x, a.y, b.x, a.y + r); lineTo(b.x, b.y)
        drips(a.x, b.x, b.y, 34 * u, 8); close()
    }
    drawPath(icing, Color.White)
    clipPath(icing) { drawRect(Color(0xFFFFD9E7), at(196f, 100f), Size(40 * u, 60 * u)) }
}

private fun DrawScope.stripes(u: Float) = Brush.linearGradient(
    0f to Cherry, .6f to Cherry, .6f to Color.White, 1f to Color.White,
    start = Offset.Zero, end = Offset(11 * u, 15 * u), tileMode = TileMode.Repeated,
)

/** [foot] is the middle of the candles' lower edge. */
private fun DrawScope.numberCandles(digits: String, measurer: TextMeasurer, foot: Offset, u: Float) {
    val style = TextStyle(fontFamily = Fredoka, fontWeight = FontWeight.Bold, fontSize = (96 * u).toSp())
    val glyphs = digits.map { measurer.measure(it.toString(), style) }
    val gap = 4 * u
    var x = foot.x - (glyphs.sumOf { it.size.width } + gap * (glyphs.size - 1)) / 2
    glyphs.forEach { g ->
        val top = foot.y - g.firstBaseline
        val capTop = foot.y - 68 * u
        flame(Offset(x + g.size.width / 2f, capTop), u)
        drawText(g, stripes(u), Offset(x, top))
        x += g.size.width + gap
    }
}

private fun DrawScope.plainCandle(foot: Offset, u: Float) {
    val top = Offset(foot.x - 8 * u, foot.y - 62 * u)
    flame(Offset(foot.x, top.y), u)
    drawRoundRect(stripes(u), top, Size(16 * u, 70 * u), CornerRadius(4 * u))
}

private fun DrawScope.flame(wick: Offset, u: Float) {
    drawLine(Plum, wick + Offset(0f, 3 * u), wick - Offset(0f, 9 * u), 2.5f * u)
    fun drop(w: Float, h: Float, color: Color) {
        val b = wick.y - 5 * u
        drawPath(Path().apply {
            moveTo(wick.x, b - h * u)
            cubicTo(wick.x + w * .5f * u, b - h * .62f * u, wick.x + w * u, b - h * .5f * u, wick.x + w * u, b - h * .28f * u)
            cubicTo(wick.x + w * u, b + 2 * u, wick.x - w * u, b + 2 * u, wick.x - w * u, b - h * .28f * u)
            cubicTo(wick.x - w * u, b - h * .5f * u, wick.x - w * .5f * u, b - h * .62f * u, wick.x, b - h * u)
            close()
        }, color)
    }
    drop(9f, 27f, Flame)
    drop(5f, 15f, Butter)
}
