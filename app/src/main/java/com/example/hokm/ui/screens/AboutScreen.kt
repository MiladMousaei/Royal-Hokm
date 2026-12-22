package com.example.hokm.ui.screens

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.BuildConfig
import com.example.R
import com.example.hokm.engine.toPersianDigits
import com.example.ui.theme.EmeraldSurface
import com.example.ui.theme.GoldDeep
import com.example.ui.theme.GoldHighlight
import com.example.ui.theme.IvoryText
import com.example.ui.theme.IvoryTextMuted
import com.example.ui.theme.PlayfairDisplayFontFamily
import com.example.ui.theme.RoyalGold
import kotlinx.coroutines.delay

/**
 * Minimal, spacious, fully RTL «درباره ما» screen aligned with the royal emerald & gold identity.
 * Structure:
 * 1) Brand header (official logo + HOKM ROYALE)
 * 2) Concise Persian introduction
 * 3) Developer signature (Developed by MLD TECH)
 * 4) Clickable Instagram button (@ mld.tech1) with official Instagram icon
 */
@Composable
fun AboutScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val instagramUrl = stringResource(id = R.string.instagram_url)
    val versionFa = remember {
        BuildConfig.VERSION_NAME.map { ch ->
            if (ch in '0'..'9') ch.digitToInt().toPersianDigits() else ch.toString()
        }.joinToString("")
    }

    val brandAlpha = remember { Animatable(0f) }
    val introAlpha = remember { Animatable(0f) }
    val footerAlpha = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        brandAlpha.animateTo(1f, animationSpec = tween(420, easing = FastOutSlowInEasing))
    }
    LaunchedEffect(Unit) {
        delay(90)
        introAlpha.animateTo(1f, animationSpec = tween(460, easing = FastOutSlowInEasing))
    }
    LaunchedEffect(Unit) {
        delay(180)
        footerAlpha.animateTo(1f, animationSpec = tween(460, easing = FastOutSlowInEasing))
    }

    fun openInstagram() {
        val igIntent = Intent(Intent.ACTION_VIEW, Uri.parse(instagramUrl)).apply {
            setPackage("com.instagram.android")
        }
        try {
            context.startActivity(igIntent)
        } catch (_: ActivityNotFoundException) {
            runCatching {
                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(instagramUrl)))
            }
        }
    }

    SubScreenScaffold(title = "درباره ما", onBack = onBack) {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp, vertical = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                // --- Top / Main Brand + Short Intro + Developer ---
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 420.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Spacer(modifier = Modifier.height(18.dp))

                    // 1. Brand Showcase
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.graphicsLayer {
                            alpha = brandAlpha.value
                            translationY = (1f - brandAlpha.value) * 18f
                        }
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(136.dp)
                                .clip(RoundedCornerShape(30.dp))
                                .background(
                                    Brush.radialGradient(
                                        colors = listOf(
                                            RoyalGold.copy(alpha = 0.22f),
                                            Color.Transparent
                                        )
                                    )
                                )
                                .testTag("about_official_logo")
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.img_hokm_royale_logo),
                                contentDescription = "لوگوی رسمی HOKM ROYALE",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .size(124.dp)
                                    .clip(RoundedCornerShape(26.dp))
                            )
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        Text(
                            text = "HOKM ROYALE",
                            fontFamily = PlayfairDisplayFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 28.sp,
                            letterSpacing = 3.2.sp,
                            color = GoldHighlight,
                            textAlign = TextAlign.Center
                        )
                    }

                    Spacer(modifier = Modifier.height(28.dp))

                    // Subtle golden divider
                    HorizontalDivider(
                        modifier = Modifier
                            .width(88.dp)
                            .graphicsLayer { alpha = introAlpha.value },
                        thickness = 1.dp,
                        color = RoyalGold.copy(alpha = 0.42f)
                    )

                    Spacer(modifier = Modifier.height(28.dp))

                    // 2. Concise Official Persian Introduction
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp)
                            .graphicsLayer {
                                alpha = introAlpha.value
                                translationY = (1f - introAlpha.value) * 16f
                            }
                    ) {
                        Text(
                            text = "HOKM ROYALE تجربه‌ای متفاوت از بازی محبوب حکم است؛ ترکیبی از طراحی مدرن، فضای سلطنتی ایرانی و رقابت هیجان‌انگیز با دوستان و هوش مصنوعی.",
                            style = MaterialTheme.typography.bodyLarge.copy(
                                lineHeight = 30.sp
                            ),
                            color = IvoryText,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = "هدف ما ارائه تجربه‌ای روان، لذت‌بخش و حرفه‌ای از بازی حکم در محیطی زیبا و متفاوت است.",
                            style = MaterialTheme.typography.bodyMedium.copy(
                                lineHeight = 27.sp
                            ),
                            color = IvoryTextMuted,
                            textAlign = TextAlign.Center
                        )
                    }

                    Spacer(modifier = Modifier.height(34.dp))

                    // 3. Developer Signature
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.graphicsLayer {
                            alpha = introAlpha.value
                            translationY = (1f - introAlpha.value) * 12f
                        }
                    ) {
                        HorizontalDivider(
                            modifier = Modifier.width(52.dp),
                            thickness = 0.8.dp,
                            color = GoldDeep.copy(alpha = 0.55f)
                        )
                        Text(
                            text = "Developed by MLD TECH",
                            fontFamily = PlayfairDisplayFontFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 14.sp,
                            letterSpacing = 1.6.sp,
                            color = GoldHighlight.copy(alpha = 0.92f),
                            textAlign = TextAlign.Center
                        )
                    }
                }

                // --- 4. Bottom Contact Section (Instagram Button + Subtle Version) ---
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 360.dp)
                        .padding(top = 36.dp, bottom = 12.dp)
                        .graphicsLayer {
                            alpha = footerAlpha.value
                            translationY = (1f - footerAlpha.value) * 14f
                        },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Surface(
                        onClick = ::openInstagram,
                        shape = RoundedCornerShape(24.dp),
                        color = EmeraldSurface.copy(alpha = 0.92f),
                        border = BorderStroke(
                            width = 1.1.dp,
                            brush = Brush.horizontalGradient(
                                colors = listOf(
                                    GoldDeep.copy(alpha = 0.55f),
                                    RoyalGold,
                                    GoldHighlight.copy(alpha = 0.85f)
                                )
                            )
                        ),
                        shadowElevation = 6.dp,
                        modifier = Modifier
                            .height(54.dp)
                            .widthIn(min = 216.dp)
                            .testTag("about_instagram_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 24.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_instagram),
                                contentDescription = "اینستاگرام",
                                tint = GoldHighlight,
                                modifier = Modifier.size(21.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                Text(
                                    text = "@ mld.tech1",
                                    color = IvoryText,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    letterSpacing = 0.6.sp
                                )
                            }
                        }
                    }

                    Text(
                        text = "نسخه $versionFa",
                        style = MaterialTheme.typography.labelSmall,
                        color = IvoryTextMuted.copy(alpha = 0.72f),
                        modifier = Modifier.testTag("about_version_text")
                    )

                    Text(
                        text = "تصویر پشت کارت تخت جمشید (دروازه ملل): اثر User:Ggia، از Wikimedia Commons، با مجوز CC BY-SA 3.0 (برش‌خورده و بهینه‌شده برای ابعاد کارت).",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 10.sp,
                            lineHeight = 16.sp
                        ),
                        color = IvoryTextMuted.copy(alpha = 0.56f),
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .padding(horizontal = 8.dp)
                            .testTag("about_persepolis_attribution")
                    )
                }
            }
        }
    }
}
