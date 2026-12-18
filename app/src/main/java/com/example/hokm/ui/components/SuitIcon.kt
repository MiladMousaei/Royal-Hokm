package com.example.hokm.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import com.example.hokm.engine.Suit
import com.example.ui.theme.SuitCrimson
import com.example.ui.theme.SuitObsidian

fun Suit.displayColor(onDarkBackground: Boolean = false): Color {
    return if (isRed) {
        if (onDarkBackground) Color(0xFFFF5263) else SuitCrimson
    } else {
        if (onDarkBackground) Color(0xFFF3EFE6) else SuitObsidian
    }
}

/**
 * Razor-sharp vector Canvas suit emblems (Spade, Heart, Club, Diamond).
 * Never uses emojis or fallback glyphs so cards look crisp at any DPI.
 */
@Composable
fun SuitVectorIcon(
    suit: Suit,
    modifier: Modifier = Modifier,
    color: Color = suit.displayColor(),
    inverted: Boolean = false
) {
    Canvas(modifier = modifier) {
        val drawBlock: DrawScope.() -> Unit = {
            drawSuitSymbol(
                suit = suit,
                center = Offset(size.width / 2f, size.height / 2f),
                radius = minOf(size.width, size.height) * 0.46f,
                color = color
            )
        }
        if (inverted) {
            rotate(180f, pivot = Offset(size.width / 2f, size.height / 2f), block = drawBlock)
        } else {
            drawBlock()
        }
    }
}

fun DrawScope.drawSuitSymbol(
    suit: Suit,
    center: Offset,
    radius: Float,
    color: Color
) {
    when (suit) {
        Suit.HEARTS -> drawHeart(center, radius, color)
        Suit.DIAMONDS -> drawDiamond(center, radius, color)
        Suit.SPADES -> drawSpade(center, radius, color)
        Suit.CLUBS -> drawClub(center, radius, color)
    }
}

private fun DrawScope.drawHeart(c: Offset, r: Float, color: Color) {
    val path = Path().apply {
        val topY = c.y - r * 0.25f
        val bottomY = c.y + r * 0.92f
        moveTo(c.x, bottomY)
        cubicTo(
            c.x - r * 1.15f, c.y + r * 0.12f,
            c.x - r * 1.10f, c.y - r * 0.98f,
            c.x, topY
        )
        cubicTo(
            c.x + r * 1.10f, c.y - r * 0.98f,
            c.x + r * 1.15f, c.y + r * 0.12f,
            c.x, bottomY
        )
        close()
    }
    drawPath(path, color = color)
}

private fun DrawScope.drawDiamond(c: Offset, r: Float, color: Color) {
    val w = r * 0.78f
    val h = r * 1.02f
    val path = Path().apply {
        moveTo(c.x, c.y - h)
        quadraticTo(c.x + w * 0.28f, c.y - h * 0.22f, c.x + w, c.y)
        quadraticTo(c.x + w * 0.28f, c.y + h * 0.22f, c.x, c.y + h)
        quadraticTo(c.x - w * 0.28f, c.y + h * 0.22f, c.x - w, c.y)
        quadraticTo(c.x - w * 0.28f, c.y - h * 0.22f, c.x, c.y - h)
        close()
    }
    drawPath(path, color = color)
}

private fun DrawScope.drawSpade(c: Offset, r: Float, color: Color) {
    val body = Path().apply {
        val tipY = c.y - r * 0.98f
        val baseY = c.y + r * 0.42f
        moveTo(c.x, tipY)
        cubicTo(
            c.x + r * 1.16f, c.y - r * 0.02f,
            c.x + r * 1.10f, c.y + r * 0.88f,
            c.x + r * 0.08f, baseY
        )
        quadraticTo(c.x, baseY - r * 0.12f, c.x, baseY - r * 0.15f)
        quadraticTo(c.x, baseY - r * 0.12f, c.x - r * 0.08f, baseY)
        cubicTo(
            c.x - r * 1.10f, c.y + r * 0.88f,
            c.x - r * 1.16f, c.y - r * 0.02f,
            c.x, tipY
        )
        close()
    }
    val stem = Path().apply {
        moveTo(c.x - r * 0.09f, c.y + r * 0.25f)
        lineTo(c.x + r * 0.09f, c.y + r * 0.25f)
        quadraticTo(c.x + r * 0.12f, c.y + r * 0.72f, c.x + r * 0.36f, c.y + r * 0.96f)
        lineTo(c.x - r * 0.36f, c.y + r * 0.96f)
        quadraticTo(c.x - r * 0.12f, c.y + r * 0.72f, c.x - r * 0.09f, c.y + r * 0.25f)
        close()
    }
    drawPath(body, color = color)
    drawPath(stem, color = color)
}

private fun DrawScope.drawClub(c: Offset, r: Float, color: Color) {
    val lobeR = r * 0.42f
    drawCircle(color = color, radius = lobeR, center = Offset(c.x, c.y - r * 0.42f))
    drawCircle(color = color, radius = lobeR, center = Offset(c.x - r * 0.44f, c.y + r * 0.08f))
    drawCircle(color = color, radius = lobeR, center = Offset(c.x + r * 0.44f, c.y + r * 0.08f))
    drawCircle(color = color, radius = r * 0.26f, center = Offset(c.x, c.y + r * 0.02f))
    val stem = Path().apply {
        moveTo(c.x - r * 0.10f, c.y + r * 0.15f)
        lineTo(c.x + r * 0.10f, c.y + r * 0.15f)
        quadraticTo(c.x + r * 0.14f, c.y + r * 0.68f, c.x + r * 0.36f, c.y + r * 0.96f)
        lineTo(c.x - r * 0.36f, c.y + r * 0.96f)
        quadraticTo(c.x - r * 0.14f, c.y + r * 0.68f, c.x - r * 0.10f, c.y + r * 0.15f)
        close()
    }
    drawPath(stem, color = color)
}
