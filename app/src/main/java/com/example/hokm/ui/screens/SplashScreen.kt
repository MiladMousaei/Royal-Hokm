package com.example.hokm.ui.screens

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.GoldDeep
import com.example.ui.theme.GoldHighlight
import com.example.ui.theme.IvoryText
import com.example.ui.theme.IvoryTextMuted
import com.example.ui.theme.ObsidianGreen
import com.example.ui.theme.RoyalGold
import kotlinx.coroutines.delay

/**
 * Luxury Splash / Initial Loading screen for HOKM ROYALE by MLD TECH.
 */
@Composable
fun SplashScreen(
    onFinished: () -> Unit
) {
    var revealed by remember { mutableStateOf(false) }

    val logoScale by animateFloatAsState(
        targetValue = if (revealed) 1f else 0.84f,
        animationSpec = tween(durationMillis = 700, easing = FastOutSlowInEasing),
        label = "splash_logo_scale"
    )
    val logoAlpha by animateFloatAsState(
        targetValue = if (revealed) 1f else 0f,
        animationSpec = tween(durationMillis = 650, easing = FastOutSlowInEasing),
        label = "splash_logo_alpha"
    )

    val infinite = rememberInfiniteTransition(label = "splash_glow")
    val glowAlpha by infinite.animateFloat(
        initialValue = 0.25f,
        targetValue = 0.60f,
        animationSpec = infiniteRepeatable(tween(1500), RepeatMode.Reverse),
        label = "glow_alpha"
    )
    val shimmerProgress by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1800, easing = LinearEasing)),
        label = "shimmer_x"
    )

    LaunchedEffect(Unit) {
        revealed = true
        delay(1750L)
        onFinished()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(Color(0xFF0E4432), Color(0xFF052017), Color(0xFF020B08)),
                    radius = 1200f
                )
            )
            .testTag("splash_screen"),
        contentAlignment = Alignment.Center
    ) {
        // Subtle ambient royal gold spotlight ring
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width * 0.5f, size.height * 0.44f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(RoyalGold.copy(alpha = glowAlpha * 0.35f), Color.Transparent),
                    center = center,
                    radius = size.minDimension * 0.58f
                ),
                radius = size.minDimension * 0.58f,
                center = center
            )
            // Delicate geometric gold corner arcs
            val shimmerX = size.width * (shimmerProgress * 1.4f - 0.2f)
            drawLine(
                brush = Brush.linearGradient(
                    colors = listOf(Color.Transparent, GoldHighlight.copy(alpha = 0.14f), Color.Transparent),
                    start = Offset(shimmerX - 180f, 0f),
                    end = Offset(shimmerX + 180f, size.height)
                ),
                start = Offset(shimmerX - 180f, 0f),
                end = Offset(shimmerX + 180f, size.height),
                strokeWidth = 90f
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 420.dp)
                .padding(horizontal = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            androidx.compose.material3.Surface(
                shape = RoundedCornerShape(30.dp),
                color = Color.Transparent,
                border = androidx.compose.foundation.BorderStroke(1.2.dp, RoyalGold.copy(alpha = 0.42f)),
                shadowElevation = 14.dp,
                modifier = Modifier
                    .size(216.dp)
                    .scale(logoScale)
                    .alpha(logoAlpha)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_hokm_royale_logo),
                    contentDescription = "لوگوی رسمی HOKM ROYALE",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(30.dp))
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = "حکم رویال",
                style = MaterialTheme.typography.displayMedium.copy(
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp
                ),
                color = GoldHighlight,
                textAlign = TextAlign.Center,
                modifier = Modifier.alpha(logoAlpha)
            )

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = "Developed by MLD TECH",
                style = MaterialTheme.typography.labelLarge.copy(letterSpacing = 1.8.sp),
                color = IvoryTextMuted,
                textAlign = TextAlign.Center,
                modifier = Modifier.alpha(logoAlpha)
            )

            Spacer(modifier = Modifier.height(28.dp))

            LinearProgressIndicator(
                color = RoyalGold,
                trackColor = ObsidianGreen.copy(alpha = 0.7f),
                strokeCap = StrokeCap.Round,
                modifier = Modifier
                    .fillMaxWidth(0.55f)
                    .height(4.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .alpha(logoAlpha)
            )

            Spacer(modifier = Modifier.height(12.dp))

            Text(
                text = "در حال آماده‌سازی میز بازی...",
                style = MaterialTheme.typography.bodySmall,
                color = IvoryText.copy(alpha = 0.72f),
                modifier = Modifier.alpha(logoAlpha)
            )
        }
    }
}
