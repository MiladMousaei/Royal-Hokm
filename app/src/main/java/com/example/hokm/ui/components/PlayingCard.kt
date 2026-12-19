package com.example.hokm.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.hokm.engine.Card
import com.example.hokm.engine.Rank
import com.example.hokm.engine.Suit
import com.example.hokm.engine.persianDescription
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import com.example.ui.theme.CardBackTheme
import com.example.ui.theme.CardTheme
import com.example.ui.theme.GoldDeep
import com.example.ui.theme.GoldHighlight
import com.example.ui.theme.LocalCardBackTheme
import com.example.ui.theme.LocalCardTheme
import com.example.ui.theme.PlayfairDisplayFontFamily
import com.example.ui.theme.RoyalGold

const val CARD_ASPECT_RATIO = 0.705f

/**
 * Museum-grade realistic playing card with crisp vector pips, engraved royal
 * court portraits (Jack, Queen, King), ornate Ace crest, natural paper stock,
 * multi-layered drop shadows, and full support for all 5 customizable [CardTheme] designs.
 */
@Composable
fun PlayingCardView(
    card: Card,
    modifier: Modifier = Modifier,
    isHokm: Boolean = false,
    isSelected: Boolean = false,
    isDimmed: Boolean = false,
    isWinningGlow: Boolean = false,
    elevation: Dp = 6.dp,
    overrideTheme: CardTheme? = null
) {
    val theme = overrideTheme ?: LocalCardTheme.current
    val cornerRadius = 8.dp
    val shape = RoundedCornerShape(cornerRadius)
    val borderStroke = when {
        isWinningGlow -> BorderStroke(2.2.dp, GoldHighlight)
        isSelected -> BorderStroke(2.dp, RoyalGold)
        isHokm -> BorderStroke(1.4.dp, RoyalGold.copy(alpha = 0.85f))
        else -> BorderStroke(0.95.dp, theme.borderColor)
    }

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Surface(
            modifier = modifier
                .aspectRatio(CARD_ASPECT_RATIO)
                .shadow(
                    elevation = if (isSelected || isWinningGlow) elevation + 6.dp else elevation,
                    shape = shape,
                    ambientColor = Color.Black.copy(alpha = 0.55f),
                    spotColor = if (isWinningGlow) RoyalGold.copy(alpha = 0.7f) else Color.Black.copy(alpha = 0.65f)
                )
                .semantics { contentDescription = card.persianDescription() },
            shape = shape,
            color = theme.faceTop,
            border = borderStroke
        ) {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.linearGradient(
                            colors = listOf(theme.faceTop, theme.faceMid, theme.faceBottom),
                            start = Offset.Zero,
                            end = Offset(Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY)
                        )
                    )
            ) {
                val cardWidth = maxWidth
                val cardHeight = maxHeight
                val isCompact = cardWidth < 50.dp
                val suitColor = if (card.suit.isRed) theme.redSuitColor else theme.blackSuitColor
                val rankFontSize = (cardWidth.value * 0.235f).coerceIn(8.5f, 20f).sp
                val cornerPipSize = (cardWidth.value * 0.165f).coerceIn(6.dp.value, 14.dp.value).dp

                // Decorative inner border for Hokm cards and ornate themes
                if (!isCompact && (isHokm || theme.alwaysShowInnerFrame)) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(2.5.dp)
                            .border(
                                width = if (theme == CardTheme.PERSIAN_TRADITIONAL) 1.dp else 0.7.dp,
                                color = if (isHokm) RoyalGold.copy(alpha = 0.55f) else theme.innerFrameColor.copy(alpha = 0.52f),
                                shape = RoundedCornerShape(cornerRadius - 2.dp)
                            )
                    )
                }

                // --- Top-Left Corner Index ---
                Column(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(
                            start = (cardWidth * 0.065f).coerceAtLeast(2.dp),
                            top = (cardHeight * 0.032f).coerceAtLeast(1.5.dp)
                        ),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy((-1).dp)
                ) {
                    Text(
                        text = card.rank.label,
                        color = suitColor,
                        fontFamily = PlayfairDisplayFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = rankFontSize,
                        lineHeight = rankFontSize,
                        textAlign = TextAlign.Center,
                        letterSpacing = if (card.rank == Rank.TEN) (-0.8).sp else 0.sp
                    )
                    SuitVectorIcon(
                        suit = card.suit,
                        color = suitColor,
                        modifier = Modifier.size(cornerPipSize)
                    )
                }

                // --- Bottom-Right Inverted Corner Index ---
                if (!isCompact) {
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(
                                end = (cardWidth * 0.065f).coerceAtLeast(2.dp),
                                bottom = (cardHeight * 0.032f).coerceAtLeast(1.5.dp)
                            )
                            .rotate(180f),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy((-1).dp)
                    ) {
                        Text(
                            text = card.rank.label,
                            color = suitColor,
                            fontFamily = PlayfairDisplayFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = rankFontSize,
                            lineHeight = rankFontSize,
                            letterSpacing = if (card.rank == Rank.TEN) (-0.8).sp else 0.sp
                        )
                        SuitVectorIcon(
                            suit = card.suit,
                            color = suitColor,
                            modifier = Modifier.size(cornerPipSize)
                        )
                    }
                }

                // --- Center Artwork ---
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(
                            horizontal = cardWidth * if (isCompact) 0.14f else 0.19f,
                            vertical = cardHeight * if (isCompact) 0.18f else 0.13f
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    when {
                        card.isCourt -> CourtCardArtwork(card = card, suitColor = suitColor, isCompact = isCompact, theme = theme)
                        card.rank == Rank.ACE -> AceMedallionArtwork(suit = card.suit, suitColor = suitColor, isCompact = isCompact, theme = theme)
                        else -> PipLayoutCanvas(rank = card.rank, suit = card.suit, suitColor = suitColor, isCompact = isCompact)
                    }
                }

                // Tiny royal gold diamond badge for trump cards in hand
                if (isHokm) {
                    Canvas(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(top = 3.dp, end = 3.dp)
                            .size(if (isCompact) 5.dp else 7.dp)
                    ) {
                        drawCircle(color = RoyalGold)
                        drawCircle(color = GoldHighlight, radius = size.minDimension * 0.25f)
                    }
                }

                // Soft veil on illegal cards so players instantly read valid moves
                if (isDimmed) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color(0x88101C17))
                    )
                }
            }
        }
    }
}

@Composable
private fun CourtCardArtwork(
    card: Card,
    suitColor: Color,
    isCompact: Boolean,
    theme: CardTheme
) {
    val drawableRes = when (card.rank) {
        Rank.JACK -> R.drawable.img_court_jack
        Rank.QUEEN -> R.drawable.img_court_queen
        Rank.KING -> R.drawable.img_court_king
        else -> R.drawable.img_court_king
    }
    val frameColor = if (theme.isDarkFace) {
        RoyalGold.copy(alpha = 0.85f)
    } else if (card.suit.isRed) {
        suitColor.copy(alpha = 0.55f)
    } else {
        GoldDeep.copy(alpha = 0.72f)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(4.dp))
            .background(Color(0xFFFCF9F0))
            .border(width = if (isCompact) 0.7.dp else 1.1.dp, color = frameColor, shape = RoundedCornerShape(4.dp))
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Image(
                painter = painterResource(id = drawableRes),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                alignment = Alignment.TopCenter,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            )
            if (!isCompact) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .fillMaxHeight(0.012f)
                        .background(frameColor.copy(alpha = 0.55f))
                )
                Image(
                    painter = painterResource(id = drawableRes),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    alignment = Alignment.TopCenter,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .graphicsLayer { rotationZ = 180f }
                )
            }
        }

        if (!isCompact) {
            SuitVectorIcon(
                suit = card.suit,
                color = if (theme.isDarkFace) card.suit.displayColor(false) else suitColor,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(2.dp)
                    .size(10.dp)
            )
            SuitVectorIcon(
                suit = card.suit,
                color = if (theme.isDarkFace) card.suit.displayColor(false) else suitColor,
                inverted = true,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(2.dp)
                    .size(10.dp)
            )
        }
    }
}

@Composable
private fun AceMedallionArtwork(
    suit: Suit,
    suitColor: Color,
    isCompact: Boolean,
    theme: CardTheme
) {
    val isAceOfSpades = suit == Suit.SPADES
    Canvas(modifier = Modifier.fillMaxSize()) {
        val center = Offset(size.width / 2f, size.height / 2f)
        val minDim = minOf(size.width, size.height)

        if (!isCompact && isAceOfSpades) {
            drawCircle(
                color = RoyalGold.copy(alpha = 0.72f),
                radius = minDim * 0.52f,
                center = center,
                style = Stroke(width = minDim * 0.035f)
            )
            drawCircle(
                color = theme.innerFrameColor.copy(alpha = 0.5f),
                radius = minDim * 0.44f,
                center = center,
                style = Stroke(width = minDim * 0.015f)
            )
            drawSuitSymbol(suit, center, minDim * 0.36f, suitColor)
            drawSuitSymbol(
                Suit.DIAMONDS,
                Offset(center.x, center.y + minDim * 0.01f),
                minDim * 0.09f,
                if (theme == CardTheme.PREMIUM_BLACK) Color(0xFF1A1D24) else RoyalGold
            )
        } else {
            if (!isCompact) {
                drawCircle(
                    color = suitColor.copy(alpha = if (theme.isDarkFace) 0.16f else 0.12f),
                    radius = minDim * 0.48f,
                    center = center
                )
            }
            drawSuitSymbol(suit, center, minDim * 0.42f, suitColor)
        }
    }
}

@Composable
private fun PipLayoutCanvas(
    rank: Rank,
    suit: Suit,
    suitColor: Color,
    isCompact: Boolean
) {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        if (isCompact) {
            drawSuitSymbol(suit, Offset(w / 2f, h / 2f), minOf(w, h) * 0.42f, suitColor)
            return@Canvas
        }

        val lx = w * 0.22f
        val cx = w * 0.50f
        val rx = w * 0.78f
        val y1 = h * 0.12f
        val y2 = h * 0.30f
        val y3 = h * 0.37f
        val ym = h * 0.50f
        val y4 = h * 0.63f
        val y5 = h * 0.70f
        val y6 = h * 0.88f

        val pipRadius = minOf(w * 0.20f, h * 0.105f)
        val positions: List<Triple<Float, Float, Boolean>> = when (rank) {
            Rank.TWO -> listOf(Triple(cx, y1, false), Triple(cx, y6, true))
            Rank.THREE -> listOf(Triple(cx, y1, false), Triple(cx, ym, false), Triple(cx, y6, true))
            Rank.FOUR -> listOf(
                Triple(lx, y1, false), Triple(rx, y1, false),
                Triple(lx, y6, true), Triple(rx, y6, true)
            )
            Rank.FIVE -> listOf(
                Triple(lx, y1, false), Triple(rx, y1, false),
                Triple(cx, ym, false),
                Triple(lx, y6, true), Triple(rx, y6, true)
            )
            Rank.SIX -> listOf(
                Triple(lx, y1, false), Triple(rx, y1, false),
                Triple(lx, ym, false), Triple(rx, ym, false),
                Triple(lx, y6, true), Triple(rx, y6, true)
            )
            Rank.SEVEN -> listOf(
                Triple(lx, y1, false), Triple(rx, y1, false),
                Triple(cx, y2, false),
                Triple(lx, ym, false), Triple(rx, ym, false),
                Triple(lx, y6, true), Triple(rx, y6, true)
            )
            Rank.EIGHT -> listOf(
                Triple(lx, y1, false), Triple(rx, y1, false),
                Triple(cx, y2, false),
                Triple(lx, ym, false), Triple(rx, ym, false),
                Triple(cx, y5, true),
                Triple(lx, y6, true), Triple(rx, y6, true)
            )
            Rank.NINE -> listOf(
                Triple(lx, y1, false), Triple(rx, y1, false),
                Triple(lx, y3, false), Triple(rx, y3, false),
                Triple(cx, ym, false),
                Triple(lx, y4, true), Triple(rx, y4, true),
                Triple(lx, y6, true), Triple(rx, y6, true)
            )
            Rank.TEN -> listOf(
                Triple(lx, y1, false), Triple(rx, y1, false),
                Triple(cx, h * 0.23f, false),
                Triple(lx, y3, false), Triple(rx, y3, false),
                Triple(lx, y4, true), Triple(rx, y4, true),
                Triple(cx, h * 0.77f, true),
                Triple(lx, y6, true), Triple(rx, y6, true)
            )
            else -> emptyList()
        }

        for ((px, py, inverted) in positions) {
            val pt = Offset(px, py)
            if (inverted) {
                rotate(180f, pivot = pt) {
                    drawSuitSymbol(suit, pt, pipRadius, suitColor)
                }
            } else {
                drawSuitSymbol(suit, pt, pipRadius, suitColor)
            }
        }
    }
}

@Composable
fun PlayingCardBack(
    modifier: Modifier = Modifier,
    elevation: Dp = 4.dp,
    borderColor: Color? = null,
    overrideTheme: CardTheme? = null,
    overrideBackTheme: CardBackTheme? = null
) {
    val backTheme = overrideBackTheme ?: LocalCardBackTheme.current
    val shape = RoundedCornerShape(7.dp)
    val effectiveBorder = borderColor ?: backTheme.borderColor.copy(alpha = 0.85f)

    Surface(
        modifier = modifier
            .aspectRatio(CARD_ASPECT_RATIO)
            .shadow(
                elevation = elevation,
                shape = shape,
                ambientColor = Color.Black.copy(alpha = 0.6f),
                spotColor = Color.Black.copy(alpha = 0.7f)
            ),
        shape = shape,
        color = backTheme.baseColor,
        border = BorderStroke(1.2.dp, effectiveBorder)
    ) {
        when {
            backTheme.isOfficialLogo -> OfficialLogoCardBackContent(backTheme = backTheme)
            backTheme.isFramedArtwork -> FramedArtworkCardBackContent(backTheme = backTheme)
            else -> {
                val resId = cardBackDrawableRes(backTheme)
                Box(modifier = Modifier.fillMaxSize()) {
                    Image(
                        painter = painterResource(id = resId),
                        contentDescription = "پشت کارت: ${backTheme.persianName}",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                scaleX = 1.02f
                                scaleY = 1.02f
                            }
                    )
                    // Consistent subtle inner gold rim uniting all 8 card backs
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val inset = size.minDimension * 0.045f
                        drawRoundRect(
                            color = backTheme.borderColor.copy(alpha = 0.42f),
                            topLeft = Offset(inset, inset),
                            size = Size(size.width - inset * 2f, size.height - inset * 2f),
                            cornerRadius = CornerRadius(inset * 1.1f, inset * 1.1f),
                            style = Stroke(width = (size.minDimension * 0.012f).coerceAtLeast(0.8f))
                        )
                    }
                }
            }
        }
    }
}

/**
 * Framed royal gold card backs for the 3 exact user-uploaded historical artworks:
 * - [CardBackTheme.CYRUS_THE_GREAT] (`img_back_cyrus.jpg`, 1:1)
 * - [CardBackTheme.PERSEPOLIS_PHOTO] (`img_back_persepolis_photo.jpg`, 1080:731)
 * - [CardBackTheme.LION_AND_SUN] (`img_back_lion_sun.png`, 1:1 on seamless black velvet)
 *
 * Uses [ContentScale.Fit] inside its exact native aspect ratio so zero stretching,
 * cropping, or distortion ever occurs to the original uploaded artwork.
 */
@Composable
private fun FramedArtworkCardBackContent(backTheme: CardBackTheme) {
    val bgBrush = when (backTheme) {
        CardBackTheme.LION_AND_SUN -> Brush.verticalGradient(
            colors = listOf(Color(0xFF000000), Color(0xFF000000), Color(0xFF000000))
        )
        CardBackTheme.CYRUS_THE_GREAT -> Brush.verticalGradient(
            colors = listOf(Color(0xFF281D14), Color(0xFF1A120C), Color(0xFF0F0A07))
        )
        CardBackTheme.PERSEPOLIS_PHOTO -> Brush.verticalGradient(
            colors = listOf(Color(0xFF0D2338), Color(0xFF132638), Color(0xFF24180F))
        )
        else -> Brush.verticalGradient(listOf(backTheme.baseColor, backTheme.baseColor))
    }

    val isLionSun = backTheme == CardBackTheme.LION_AND_SUN
    val imageAspect = if (backTheme == CardBackTheme.PERSEPOLIS_PHOTO) 1080f / 731f else 1f
    val imageWidthFraction = when (backTheme) {
        CardBackTheme.LION_AND_SUN -> 0.90f
        CardBackTheme.PERSEPOLIS_PHOTO -> 0.87f
        else -> 0.84f
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(bgBrush),
        contentAlignment = Alignment.Center
    ) {
        // Symmetrical double royal gold border + subtle filigree ornaments
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val gold = backTheme.borderColor
            val goldBright = backTheme.innerAccent
            val strokeW = (w * 0.013f).coerceAtLeast(0.75f)

            val outerInset = w * 0.048f
            val innerInset = w * 0.088f
            drawRoundRect(
                color = gold.copy(alpha = 0.86f),
                topLeft = Offset(outerInset, outerInset),
                size = Size(w - outerInset * 2f, h - outerInset * 2f),
                cornerRadius = CornerRadius(w * 0.058f, w * 0.058f),
                style = Stroke(width = strokeW * 1.2f)
            )
            drawRoundRect(
                color = goldBright.copy(alpha = 0.44f),
                topLeft = Offset(innerInset, innerInset),
                size = Size(w - innerInset * 2f, h - innerInset * 2f),
                cornerRadius = CornerRadius(w * 0.042f, w * 0.042f),
                style = Stroke(width = strokeW * 0.72f)
            )

            // Corner gold studs
            val r = w * 0.025f
            val cornerPts = listOf(
                Offset(innerInset + r * 1.3f, innerInset + r * 1.3f),
                Offset(w - innerInset - r * 1.3f, innerInset + r * 1.3f),
                Offset(innerInset + r * 1.3f, h - innerInset - r * 1.3f),
                Offset(w - innerInset - r * 1.3f, h - innerInset - r * 1.3f)
            )
            cornerPts.forEach { pt ->
                drawCircle(color = goldBright.copy(alpha = 0.8f), radius = r * 0.52f, center = pt)
                drawCircle(
                    color = gold.copy(alpha = 0.5f),
                    radius = r,
                    center = pt,
                    style = Stroke(width = strokeW * 0.65f)
                )
            }

            // Symmetrical top & bottom divider lines framing the artwork
            val topLineY = innerInset + h * 0.085f
            val botLineY = h - innerInset - h * 0.085f
            listOf(topLineY, botLineY).forEach { y ->
                drawLine(
                    color = gold.copy(alpha = 0.52f),
                    start = Offset(innerInset + w * 0.08f, y),
                    end = Offset(w / 2f - w * 0.055f, y),
                    strokeWidth = strokeW * 0.75f
                )
                drawLine(
                    color = gold.copy(alpha = 0.52f),
                    start = Offset(w / 2f + w * 0.055f, y),
                    end = Offset(w - innerInset - w * 0.08f, y),
                    strokeWidth = strokeW * 0.75f
                )
                // Centered tiny gold diamond ornament
                val dSize = w * 0.032f
                rotate(degrees = 45f, pivot = Offset(w / 2f, y)) {
                    drawRect(
                        color = goldBright.copy(alpha = 0.9f),
                        topLeft = Offset(w / 2f - dSize / 2f, y - dSize / 2f),
                        size = Size(dSize, dSize)
                    )
                }
            }

            // Extra subtle geometric frame accents in upper/lower velvet bands for landscape Persepolis
            if (backTheme == CardBackTheme.PERSEPOLIS_PHOTO) {
                listOf(topLineY + h * 0.07f, botLineY - h * 0.07f).forEach { y ->
                    drawLine(
                        color = goldBright.copy(alpha = 0.25f),
                        start = Offset(innerInset + w * 0.14f, y),
                        end = Offset(w - innerInset - w * 0.14f, y),
                        strokeWidth = strokeW * 0.6f
                    )
                }
            }
        }

        // Exact unmodified uploaded artwork in its native aspect ratio (zero stretch / zero crop)
        if (isLionSun) {
            // Seamless black background — golden emblem floats directly on black velvet
            Image(
                painter = painterResource(id = cardBackDrawableRes(backTheme)),
                contentDescription = "پشت کارت: ${backTheme.persianName}",
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxWidth(imageWidthFraction)
                    .aspectRatio(imageAspect)
            )
        } else {
            Surface(
                shape = RoundedCornerShape(4.dp),
                color = backTheme.baseColor,
                border = BorderStroke(1.dp, backTheme.innerAccent.copy(alpha = 0.85f)),
                modifier = Modifier
                    .fillMaxWidth(imageWidthFraction)
                    .aspectRatio(imageAspect)
            ) {
                Image(
                    painter = painterResource(id = cardBackDrawableRes(backTheme)),
                    contentDescription = "پشت کارت: ${backTheme.persianName}",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }
}

/**
 * Official HOKM ROYALE logo card back:
 * Preserves the exact original logo asset colors, text, and 1:1 aspect ratio,
 * centered inside a symmetrical royal emerald & gold filigree border.
 */
@Composable
private fun OfficialLogoCardBackContent(backTheme: CardBackTheme) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(
                        Color(0xFF0E4420),
                        backTheme.baseColor,
                        Color(0xFF031406)
                    )
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val gold = backTheme.borderColor
            val goldBright = backTheme.innerAccent
            val strokeW = (w * 0.014f).coerceAtLeast(0.8f)

            // Subtle diagonal diamond filigree background
            val step = w / 5f
            var y = -h
            while (y < h * 2f) {
                drawLine(
                    color = gold.copy(alpha = 0.14f),
                    start = Offset(0f, y),
                    end = Offset(w, y + w * 1.3f),
                    strokeWidth = strokeW * 0.7f
                )
                drawLine(
                    color = gold.copy(alpha = 0.14f),
                    start = Offset(w, y),
                    end = Offset(0f, y + w * 1.3f),
                    strokeWidth = strokeW * 0.7f
                )
                y += step
            }

            // Outer double royal frame
            val outerInset = w * 0.055f
            val innerInset = w * 0.10f
            drawRoundRect(
                color = gold.copy(alpha = 0.85f),
                topLeft = Offset(outerInset, outerInset),
                size = Size(w - outerInset * 2f, h - outerInset * 2f),
                cornerRadius = CornerRadius(w * 0.06f, w * 0.06f),
                style = Stroke(width = strokeW * 1.25f)
            )
            drawRoundRect(
                color = goldBright.copy(alpha = 0.45f),
                topLeft = Offset(innerInset, innerInset),
                size = Size(w - innerInset * 2f, h - innerInset * 2f),
                cornerRadius = CornerRadius(w * 0.045f, w * 0.045f),
                style = Stroke(width = strokeW * 0.8f)
            )

            // Symmetrical top & bottom crown-diamond accents
            val r = w * 0.032f
            val corners = listOf(
                Offset(innerInset + r * 1.1f, innerInset + r * 1.1f),
                Offset(w - innerInset - r * 1.1f, innerInset + r * 1.1f),
                Offset(innerInset + r * 1.1f, h - innerInset - r * 1.1f),
                Offset(w - innerInset - r * 1.1f, h - innerInset - r * 1.1f)
            )
            corners.forEach { pt ->
                drawCircle(color = goldBright.copy(alpha = 0.78f), radius = r * 0.55f, center = pt)
                drawCircle(
                    color = gold.copy(alpha = 0.5f),
                    radius = r,
                    center = pt,
                    style = Stroke(width = strokeW * 0.7f)
                )
            }

            // Subtle halo ring behind centered official logo
            val logoCenter = Offset(w / 2f, h / 2f)
            drawCircle(
                color = gold.copy(alpha = 0.16f),
                radius = w * 0.43f,
                center = logoCenter
            )
            drawCircle(
                color = goldBright.copy(alpha = 0.55f),
                radius = w * 0.415f,
                center = logoCenter,
                style = Stroke(width = strokeW * 0.9f)
            )
        }

        // Exact unmodified official HOKM ROYALE logo preserving original 1:1 aspect ratio
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = Color(0xFF062608),
            border = BorderStroke(0.9.dp, backTheme.innerAccent.copy(alpha = 0.75f)),
            modifier = Modifier
                .fillMaxWidth(0.76f)
                .aspectRatio(1f)
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_hokm_royale_logo),
                contentDescription = "پشت کارت: لوگوی رسمی HOKM ROYALE",
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(10.dp))
            )
        }
    }
}

private fun cardBackDrawableRes(theme: CardBackTheme): Int = when (theme) {
    CardBackTheme.HOKM_ROYALE_OFFICIAL -> R.drawable.img_hokm_royale_logo
    CardBackTheme.CYRUS_THE_GREAT -> R.drawable.img_back_cyrus
    CardBackTheme.PERSEPOLIS_PHOTO -> R.drawable.img_back_persepolis_photo
    CardBackTheme.LION_AND_SUN -> R.drawable.img_back_lion_sun
    CardBackTheme.ROYAL_EMERALD -> R.drawable.img_card_back
    CardBackTheme.BLACK_PREMIUM -> R.drawable.img_back_black_gold
    CardBackTheme.PERSIAN_HERITAGE -> R.drawable.img_back_islimi
    CardBackTheme.PERSIAN_TILE -> R.drawable.img_back_tilework
}
