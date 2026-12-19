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

            // 1. Full edge-to-edge royal baize / leather / wood background (zero outer side/top/bottom gaps)
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(theme.feltCenter, theme.feltMid, theme.feltEdge),
                    center = center,
                    radius = maxDim * 0.72f
                ),
                topLeft = Offset.Zero,
                size = Size(w, h)
            )

            // 2. Theme-specific procedural texture grain extending edge-to-edge
            when {
                theme.isLeatherStyle -> {
                    val step = (minOf(w, h) / 16f).coerceAtLeast(24f)
                    val stitchColor = Color.White.copy(alpha = 0.032f)
                    var gx = -h
                    while (gx < w + h) {
                        drawLine(
                            color = stitchColor,
                            start = Offset(gx, 0f),
                            end = Offset(gx + h * 0.55f, h),
                            strokeWidth = 1f
                        )
                        drawLine(
                            color = stitchColor,
                            start = Offset(gx + h * 0.55f, 0f),
                            end = Offset(gx, h),
                            strokeWidth = 1f
                        )
                        gx += step
                    }
                }
                theme.isWoodStyle -> {
                    val step = (h / 26f).coerceAtLeast(18f)
                    var gy = 0f
                    var idx = 0
                    while (gy < h) {
                        val grainAlpha = if (idx % 3 == 0) 0.055f else 0.025f
                        drawLine(
                            color = Color(0xFF1A0B04).copy(alpha = grainAlpha),
                            start = Offset(0f, gy),
                            end = Offset(w, gy + (if (idx % 2 == 0) 3f else -3f)),
                            strokeWidth = if (idx % 4 == 0) 2.2f else 1.2f
                        )
                        gy += step
                        idx++
                    }
                }
                else -> {
                    val weaveAlpha = 0.026f
                    val step = (minOf(w, h) / 28f).coerceAtLeast(16f)
                    var gx = -h
                    while (gx < w + h) {
                        drawLine(
                            color = Color.White.copy(alpha = weaveAlpha),
                            start = Offset(gx, 0f),
                            end = Offset(gx + h * 0.45f, h),
                            strokeWidth = 1f
                        )
                        gx += step
                    }
                }
            }

            // 3. Delicate ornamental inlaid gold hairline (purely decorative, felt fills 100% edge-to-edge)
            val hairlineInset = minOf(w, h) * 0.018f
            val hairlineRadius = CornerRadius(hairlineInset * 2f, hairlineInset * 2f)
            drawRoundRect(
                color = theme.trimAccent.copy(alpha = 0.22f),
                topLeft = Offset(hairlineInset, hairlineInset),
                size = Size(w - hairlineInset * 2f, h - hairlineInset * 2f),
                cornerRadius = hairlineRadius,
                style = Stroke(width = 1.6f)
            )
            drawRoundRect(
                color = theme.trimDeep.copy(alpha = 0.14f),
                topLeft = Offset(hairlineInset + 6f, hairlineInset + 6f),
                size = Size(w - (hairlineInset + 6f) * 2f, h - (hairlineInset + 6f) * 2f),
                cornerRadius = CornerRadius(hairlineInset * 1.5f, hairlineInset * 1.5f),
                style = Stroke(width = 0.9f)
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
