package com.example.hokm.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import com.example.hokm.engine.Suit
import com.example.ui.theme.LocalTableTheme
import com.example.ui.theme.TableTheme
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Procedural photorealistic card table surface supporting all 6 customizable
 * themes (Emerald Velvet, Luxury Dark Green, Leather Black, Wood Brown,
 * Royal Blue, Classic Red) with bespoke surface texture cues.
 */
@Composable
fun HokmTableBackground(
    modifier: Modifier = Modifier,
    showInnerOval: Boolean = true,
    overrideTheme: TableTheme? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val theme = overrideTheme ?: LocalTableTheme.current
    Box(modifier = modifier.fillMaxSize()) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val center = Offset(w / 2f, h * 0.46f)
            val maxDim = maxOf(w, h)

            // 1. Outer rail (mahogany, leather, or dark brushed metal)
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(theme.railDark, theme.railLight, theme.railDark)
                )
            )

            // 2. Inset baize / leather / wood playing field
            val inset = minOf(w, h) * 0.022f
            val railRadius = CornerRadius(inset * 2.1f, inset * 2.1f)
            drawRoundRect(
                brush = Brush.radialGradient(
                    colors = listOf(theme.feltCenter, theme.feltMid, theme.feltEdge),
                    center = center,
                    radius = maxDim * 0.68f
                ),
                topLeft = Offset(inset, inset),
                size = Size(w - inset * 2f, h - inset * 2f),
                cornerRadius = railRadius
            )

            // 3. Theme-specific procedural texture grain
            when {
                theme.isLeatherStyle -> {
                    // Subtle diamond quilted leather stitching
                    val step = (minOf(w, h) / 16f).coerceAtLeast(24f)
                    val stitchColor = Color.White.copy(alpha = 0.032f)
                    var gx = -h
                    while (gx < w + h) {
                        drawLine(
                            color = stitchColor,
                            start = Offset(gx, inset),
                            end = Offset(gx + h * 0.55f, h - inset),
                            strokeWidth = 1f
                        )
                        drawLine(
                            color = stitchColor,
                            start = Offset(gx + h * 0.55f, inset),
                            end = Offset(gx, h - inset),
                            strokeWidth = 1f
                        )
                        gx += step
                    }
                }
                theme.isWoodStyle -> {
                    // Smooth horizontal mahogany wood planks grain
                    val step = (h / 26f).coerceAtLeast(18f)
                    var gy = inset
                    var idx = 0
                    while (gy < h - inset) {
                        val grainAlpha = if (idx % 3 == 0) 0.055f else 0.025f
                        drawLine(
                            color = Color(0xFF1A0B04).copy(alpha = grainAlpha),
                            start = Offset(inset, gy),
                            end = Offset(w - inset, gy + (if (idx % 2 == 0) 3f else -3f)),
                            strokeWidth = if (idx % 4 == 0) 2.2f else 1.2f
                        )
                        gy += step
                        idx++
                    }
                }
                else -> {
                    // Soft woven velvet micro-diagonal felt texture
                    val weaveAlpha = 0.025f
                    val step = (minOf(w, h) / 28f).coerceAtLeast(16f)
                    var gx = -h
                    while (gx < w + h) {
                        drawLine(
                            color = Color.White.copy(alpha = weaveAlpha),
                            start = Offset(gx, inset),
                            end = Offset(gx + h * 0.45f, h - inset),
                            strokeWidth = 1f
                        )
                        gx += step
                    }
                }
            }

            // 4. Outer inlaid brass/gold trim border
            drawRoundRect(
                color = theme.trimAccent.copy(alpha = 0.36f),
                topLeft = Offset(inset, inset),
                size = Size(w - inset * 2f, h - inset * 2f),
                cornerRadius = railRadius,
                style = Stroke(width = 2.5f)
            )
            drawRoundRect(
                color = theme.trimDeep.copy(alpha = 0.25f),
                topLeft = Offset(inset + 7f, inset + 7f),
                size = Size(w - (inset + 7f) * 2f, h - (inset + 7f) * 2f),
                cornerRadius = CornerRadius(inset * 1.6f, inset * 1.6f),
                style = Stroke(width = 1f)
            )

            // 5. Overhead studio warm spotlight reflection
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        theme.spotlightTint.copy(alpha = 0.28f),
                        Color.Transparent
                    ),
                    center = Offset(w / 2f, h * 0.38f),
                    radius = maxDim * 0.42f
                ),
                radius = maxDim * 0.42f,
                center = Offset(w / 2f, h * 0.38f)
            )

            // 6. Central subtle Persian Shamsa oval medallion
            if (showInnerOval) {
                val ovalR = minOf(w, h) * 0.31f
                drawCircle(
                    color = theme.trimAccent.copy(alpha = 0.10f),
                    radius = ovalR,
                    center = center,
                    style = Stroke(width = 2f)
                )
                drawCircle(
                    color = theme.trimAccent.copy(alpha = 0.065f),
                    radius = ovalR * 0.88f,
                    center = center,
                    style = Stroke(width = 1.1f)
                )

                val starPath = Path()
                val points = 12
                for (i in 0 until points * 2) {
                    val angle = (i * PI / points) - PI / 2.0
                    val rad = if (i % 2 == 0) ovalR * 0.42f else ovalR * 0.22f
                    val px = center.x + (cos(angle) * rad).toFloat()
                    val py = center.y + (sin(angle) * rad).toFloat()
                    if (i == 0) starPath.moveTo(px, py) else starPath.lineTo(px, py)
                }
                starPath.close()
                drawPath(
                    path = starPath,
                    color = theme.trimAccent.copy(alpha = 0.075f),
                    style = Stroke(width = 1.4f)
                )

                val pipDist = ovalR * 0.72f
                val pipColor = theme.trimAccent.copy(alpha = 0.08f)
                drawSuitSymbol(Suit.SPADES, Offset(center.x, center.y - pipDist), ovalR * 0.08f, pipColor)
                drawSuitSymbol(Suit.HEARTS, Offset(center.x, center.y + pipDist), ovalR * 0.08f, pipColor)
                rotate(0f) {
                    drawSuitSymbol(Suit.CLUBS, Offset(center.x - pipDist, center.y), ovalR * 0.08f, pipColor)
                    drawSuitSymbol(Suit.DIAMONDS, Offset(center.x + pipDist, center.y), ovalR * 0.08f, pipColor)
                }
            }

            // 7. Gentle vignette around perimeter for natural depth
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.36f)),
                    center = center,
                    radius = maxDim * 0.72f
                )
            )
        }
        content()
    }
}
