package com.example.hokm.ui.screens

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.hokm.data.AppSettings
import com.example.hokm.data.GameSnapshotEntity
import com.example.hokm.engine.toPersianDigits
import com.example.hokm.ui.components.AvatarBadge
import com.example.hokm.ui.components.HokmTableBackground
import com.example.ui.theme.EmeraldSurface
import com.example.ui.theme.EmeraldSurfaceElevated
import com.example.ui.theme.GoldHighlight
import com.example.ui.theme.IvoryText
import com.example.ui.theme.IvoryTextMuted
import com.example.ui.theme.ObsidianGreen
import com.example.ui.theme.RoyalGold

/**
 * Refined luxury Main Menu for HOKM ROYALE by MLD TECH.
 * - Top: Generous breathing space above the official logo (subtle rounded corners, exact aspect ratio)
 * - Center: STRICTLY 2 primary game buttons:
 *     1) SINGLE PLAYER / بازی تک‌نفره
 *     2) BLUETOOTH MULTIPLAYER / بازی بلوتوثی
 *   (plus sleek resume banner only when a saved single-player match exists)
 * - Directly above bottom nav: subtle soft-gold "BY MLD TECH"
 * - Bottom navigation bar: 4 items (خانه، پروفایل، تنظیمات، درباره بازی)
 */
@Composable
fun MainMenuScreen(
    settings: AppSettings,
    gamesWon: Int,
    savedSnapshot: GameSnapshotEntity?,
    onStartSinglePlayer: () -> Unit,
    onContinueSavedGame: () -> Unit,
    onOpenBluetooth: () -> Unit,
    onOpenRules: () -> Unit = {},
    onPickDifficulty: () -> Unit = {},
    onOpenWebVersion: () -> Unit = {},
    onOpenProfile: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenAbout: () -> Unit
) {
    val crestGlowAlpha = if (settings.reducedMotionEnabled) {
        0.30f
    } else {
        val infinite = rememberInfiniteTransition(label = "menu_glow")
        val animated by infinite.animateFloat(
            initialValue = 0.20f,
            targetValue = 0.48f,
            animationSpec = infiniteRepeatable(tween(2400), RepeatMode.Reverse),
            label = "crest_glow"
        )
        animated
    }

    HokmTableBackground(showInnerOval = true) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .displayCutoutPadding()
                .padding(horizontal = 20.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 500.dp)
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // --- Compact Top Profile & Difficulty Bar ---
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(30.dp),
                        color = EmeraldSurface.copy(alpha = 0.88f),
                        border = BorderStroke(1.1.dp, RoyalGold.copy(alpha = 0.48f)),
                        onClick = onOpenProfile,
                        modifier = Modifier.testTag("menu_avatar_chip")
                    ) {
                        Row(
                            modifier = Modifier.padding(start = 6.dp, end = 12.dp, top = 4.dp, bottom = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            AvatarBadge(
                                avatarId = settings.avatarId,
                                size = 38.dp,
                                customAvatarPath = settings.customAvatarPath
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column {
                                Text(
                                    text = settings.playerName.ifBlank { "نام بازیکن" },
                                    style = MaterialTheme.typography.titleSmall,
                                    color = IvoryText,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "${gamesWon.toPersianDigits()} برد",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = GoldHighlight
                                )
                            }
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = EmeraldSurface.copy(alpha = 0.90f),
                        border = BorderStroke(1.2.dp, RoyalGold.copy(alpha = 0.62f)),
                        shadowElevation = 6.dp,
                        onClick = onOpenWebVersion,
                        modifier = Modifier.testTag("menu_web_version_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 13.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Language,
                                contentDescription = "نسخه وب",
                                tint = GoldHighlight,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "نسخه وب",
                                style = MaterialTheme.typography.labelMedium,
                                color = GoldHighlight,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                // Generous breathing space above the official logo
                Spacer(modifier = Modifier.height(18.dp))

                // --- Official HOKM ROYALE Logo (rounded outer corners, exact 1:1 ratio, un-cropped) ---
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(210.dp)
                            .clip(RoundedCornerShape(32.dp))
                            .background(
                                Brush.radialGradient(
                                    colors = listOf(
                                        RoyalGold.copy(alpha = crestGlowAlpha * 0.42f),
                                        Color.Transparent
                                    )
                                )
                            )
                    )
                    Surface(
                        shape = RoundedCornerShape(28.dp),
                        color = Color.Transparent,
                        border = BorderStroke(1.2.dp, RoyalGold.copy(alpha = 0.45f)),
                        shadowElevation = 12.dp,
                        modifier = Modifier
                            .widthIn(max = 186.dp)
                            .fillMaxWidth(0.56f)
                            .aspectRatio(1f)
                            .testTag("menu_official_logo")
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.img_hokm_royale_logo),
                            contentDescription = "لوگوی رسمی HOKM ROYALE",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(RoundedCornerShape(28.dp))
                        )
                    }
                }

                Spacer(modifier = Modifier.height(22.dp))

                // --- Optional Sleek Saved Single-Player Resume Banner ---
                if (savedSnapshot != null) {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 360.dp)
                            .padding(bottom = 12.dp)
                            .testTag("menu_resume_banner"),
                        shape = RoundedCornerShape(16.dp),
                        color = EmeraldSurfaceElevated.copy(alpha = 0.92f),
                        border = BorderStroke(1.dp, GoldHighlight.copy(alpha = 0.5f)),
                        onClick = onContinueSavedGame
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 11.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Restore,
                                    contentDescription = null,
                                    tint = GoldHighlight,
                                    modifier = Modifier.size(20.dp)
                                )
                                Column {
                                    Text(
                                        text = "ادامه بازی ناتمام",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = GoldHighlight
                                    )
                                    Text(
                                        text = "نتیجه: ${savedSnapshot.scoreTeamA.toPersianDigits()} - ${savedSnapshot.scoreTeamB.toPersianDigits()}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = IvoryTextMuted
                                    )
                                }
                            }
                            Text(
                                text = "ادامه",
                                style = MaterialTheme.typography.labelLarge,
                                color = GoldHighlight,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                // --- Center: STRICTLY 2 PRIMARY GAME MODE BUTTONS ---
                // 1) SINGLE PLAYER / بازی تک‌نفره
                Button(
                    onClick = onStartSinglePlayer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 360.dp)
                        .height(66.dp)
                        .testTag("menu_single_player_button"),
                    shape = RoundedCornerShape(20.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = RoyalGold,
                        contentColor = ObsidianGreen
                    ),
                    elevation = ButtonDefaults.buttonElevation(defaultElevation = 10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(28.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "بازی تک‌نفره",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "SINGLE PLAYER",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 1.6.sp,
                            color = ObsidianGreen.copy(alpha = 0.78f)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // 2) BLUETOOTH MULTIPLAYER / بازی بلوتوثی
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 360.dp)
                        .height(66.dp)
                        .testTag("menu_bluetooth_button"),
                    shape = RoundedCornerShape(20.dp),
                    color = EmeraldSurfaceElevated.copy(alpha = 0.96f),
                    border = BorderStroke(1.5.dp, RoyalGold.copy(alpha = 0.72f)),
                    shadowElevation = 6.dp,
                    onClick = onOpenBluetooth
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Bluetooth,
                            contentDescription = null,
                            tint = GoldHighlight,
                            modifier = Modifier.size(25.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "بازی بلوتوثی",
                                style = MaterialTheme.typography.titleMedium,
                                color = GoldHighlight,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "BLUETOOTH MULTIPLAYER",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                                letterSpacing = 1.2.sp,
                                color = IvoryTextMuted
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // 3) RULES & GUIDE / قوانین بازی و راهنما (directly beneath Bluetooth button)
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 360.dp)
                        .height(54.dp)
                        .testTag("menu_rules_button"),
                    shape = RoundedCornerShape(18.dp),
                    color = EmeraldSurface.copy(alpha = 0.92f),
                    border = BorderStroke(1.2.dp, RoyalGold.copy(alpha = 0.52f)),
                    shadowElevation = 4.dp,
                    onClick = onOpenRules
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MenuBook,
                            contentDescription = "قوانین بازی و راهنما",
                            tint = GoldHighlight,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "قوانین بازی و راهنما",
                            style = MaterialTheme.typography.titleSmall,
                            color = GoldHighlight,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
            }

            // --- Subtle Soft-Gold Brand Signature directly above bottom navigation bar ---
            Text(
                text = "BY MLD TECH",
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                letterSpacing = 2.8.sp,
                color = GoldHighlight.copy(alpha = 0.68f),
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .padding(bottom = 8.dp)
                    .testTag("menu_brand_signature")
            )

            // --- Bottom Navigation Bar (4 items: خانه، پروفایل، تنظیمات، درباره بازی) ---
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 500.dp),
                shape = RoundedCornerShape(22.dp),
                color = EmeraldSurface.copy(alpha = 0.94f),
                border = BorderStroke(1.dp, RoyalGold.copy(alpha = 0.36f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    BottomDockItem(
                        label = "خانه",
                        icon = Icons.Rounded.Home,
                        isSelected = true,
                        testTag = "menu_home_button",
                        onClick = {},
                        modifier = Modifier.weight(1f)
                    )
                    BottomDockItem(
                        label = "پروفایل",
                        icon = Icons.Rounded.Person,
                        isSelected = false,
                        testTag = "menu_profile_button",
                        onClick = onOpenProfile,
                        modifier = Modifier.weight(1f)
                    )
                    BottomDockItem(
                        label = "تنظیمات",
                        icon = Icons.Rounded.Settings,
                        isSelected = false,
                        testTag = "menu_settings_button",
                        onClick = onOpenSettings,
                        modifier = Modifier.weight(1f)
                    )
                    BottomDockItem(
                        label = "درباره ما",
                        icon = Icons.Rounded.Info,
                        isSelected = false,
                        testTag = "menu_about_button",
                        onClick = onOpenAbout,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun BottomDockItem(
    label: String,
    icon: ImageVector,
    isSelected: Boolean,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .height(58.dp)
            .testTag(testTag),
        shape = RoundedCornerShape(16.dp),
        color = if (isSelected) RoyalGold.copy(alpha = 0.16f) else Color.Transparent,
        onClick = onClick
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (isSelected) GoldHighlight else IvoryTextMuted,
                modifier = Modifier.size(22.dp)
            )
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = if (isSelected) GoldHighlight else IvoryText,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                maxLines = 1
            )
        }
    }
}
