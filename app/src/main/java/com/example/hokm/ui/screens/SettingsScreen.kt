package com.example.hokm.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.hokm.data.AppSettings
import com.example.hokm.engine.Card
import com.example.hokm.engine.Difficulty
import com.example.hokm.engine.Rank
import com.example.hokm.engine.Suit
import com.example.hokm.engine.toPersianDigits
import androidx.compose.ui.text.style.TextAlign
import com.example.hokm.ui.components.HokmTableBackground
import com.example.hokm.ui.components.PlayingCardBack
import com.example.hokm.ui.components.PlayingCardView
import com.example.ui.theme.CardBackTheme
import com.example.ui.theme.CardTheme
import com.example.ui.theme.DangerRed
import com.example.ui.theme.DeepEmerald
import com.example.ui.theme.EmeraldSurface
import com.example.ui.theme.EmeraldSurfaceElevated
import com.example.ui.theme.GoldHighlight
import com.example.ui.theme.IvoryText
import com.example.ui.theme.IvoryTextMuted
import com.example.ui.theme.ObsidianGreen
import com.example.ui.theme.RoyalGold
import com.example.ui.theme.TableTheme

@Composable
fun SettingsScreen(
    settings: AppSettings,
    hasSavedGame: Boolean,
    onDifficultyChange: (Difficulty) -> Unit,
    onTargetPointsChange: (Int) -> Unit,
    onTableThemeChange: (TableTheme) -> Unit,
    onCardThemeChange: (CardTheme) -> Unit,
    onCardBackThemeChange: (CardBackTheme) -> Unit = {},
    onResetCardBackDefault: () -> Unit = {},
    onResetAppearanceDefaults: () -> Unit,
    onToggleSound: () -> Unit,
    onToggleMusic: () -> Unit,
    onToggleSingleTap: () -> Unit,
    onAnimationSpeedChange: (Float) -> Unit,
    onToggleTrumpCutEffect: () -> Unit = {},
    onToggleHapticFeedback: () -> Unit = {},
    onToggleTrumpCutSound: () -> Unit = {},
    onAnimationIntensityChange: (Float) -> Unit = {},
    onToggleReducedMotion: () -> Unit = {},
    onClearSavedGame: () -> Unit,
    onOpenProfile: () -> Unit,
    onOpenRules: () -> Unit,
    onOpenStats: () -> Unit,
    onBack: () -> Unit
) {
    val currentDiff = settings.difficulty
    val currentTableTheme = TableTheme.fromName(settings.tableThemeId)
    val currentCardTheme = CardTheme.fromName(settings.cardThemeId)
    val currentCardBackTheme = CardBackTheme.fromName(settings.cardBackThemeId)

    SubScreenScaffold(title = "تنظیمات و شخصی‌سازی", onBack = onBack) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // --- LIVE TABLE & CARD PREVIEW ---
            SettingsCard(title = "پیش‌نمایش زنده میز و کارت‌ها") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(126.dp)
                        .clip(RoundedCornerShape(16.dp))
                ) {
                    HokmTableBackground(
                        showInnerOval = true,
                        overrideTheme = currentTableTheme
                    ) {
                        Row(
                            modifier = Modifier.fillMaxSize(),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            PlayingCardBack(
                                overrideTheme = currentCardTheme,
                                overrideBackTheme = currentCardBackTheme,
                                modifier = Modifier
                                    .width(56.dp)
                                    .rotate(-10f)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            PlayingCardView(
                                card = Card(Suit.SPADES, Rank.ACE),
                                isHokm = true,
                                overrideTheme = currentCardTheme,
                                modifier = Modifier.width(62.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            PlayingCardView(
                                card = Card(Suit.HEARTS, Rank.QUEEN),
                                overrideTheme = currentCardTheme,
                                modifier = Modifier
                                    .width(56.dp)
                                    .rotate(10f)
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${currentTableTheme.persianName} • ${currentCardBackTheme.persianName}",
                        style = MaterialTheme.typography.labelSmall,
                        color = IvoryTextMuted,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedButton(
                        onClick = onResetAppearanceDefaults,
                        border = BorderStroke(1.dp, RoyalGold.copy(alpha = 0.45f)),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("settings_reset_appearance_button")
                    ) {
                        Icon(Icons.Rounded.Restore, contentDescription = null, tint = GoldHighlight, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("بازگردانی اولیه", color = GoldHighlight, style = MaterialTheme.typography.labelSmall)
                    }
                }
            }

            // --- 6 TABLE BACKGROUND THEMES ---
            SettingsCard(title = "طرح پس‌زمینه میز (۶ طرح)") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    TableTheme.entries.forEach { theme ->
                        val selected = theme == currentTableTheme
                        Surface(
                            modifier = Modifier
                                .width(114.dp)
                                .testTag("table_theme_${theme.name.lowercase()}"),
                            shape = RoundedCornerShape(14.dp),
                            color = if (selected) EmeraldSurfaceElevated else DeepEmerald,
                            border = BorderStroke(
                                width = if (selected) 2.dp else 0.8.dp,
                                color = if (selected) GoldHighlight else RoyalGold.copy(alpha = 0.25f)
                            ),
                            onClick = { onTableThemeChange(theme) }
                        ) {
                            Column(
                                modifier = Modifier.padding(6.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(50.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                ) {
                                    HokmTableBackground(showInnerOval = false, overrideTheme = theme) {
                                        if (selected) {
                                            Box(
                                                modifier = Modifier
                                                    .align(Alignment.Center)
                                                    .size(22.dp)
                                                    .clip(RoundedCornerShape(11.dp))
                                                    .background(RoyalGold),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(Icons.Rounded.Check, contentDescription = null, tint = ObsidianGreen, modifier = Modifier.size(15.dp))
                                            }
                                        }
                                    }
                                }
                                Spacer(modifier = Modifier.height(5.dp))
                                Text(
                                    text = theme.persianName,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (selected) GoldHighlight else IvoryText,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }

            // --- 5 CARD DESIGN THEMES ---
            SettingsCard(title = "طرح کارت‌های پاسور (۵ طرح)") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CardTheme.entries.forEach { cardTheme ->
                        val selected = cardTheme == currentCardTheme
                        Surface(
                            modifier = Modifier
                                .width(114.dp)
                                .testTag("card_theme_${cardTheme.name.lowercase()}"),
                            shape = RoundedCornerShape(14.dp),
                            color = if (selected) EmeraldSurfaceElevated else DeepEmerald,
                            border = BorderStroke(
                                width = if (selected) 2.dp else 0.8.dp,
                                color = if (selected) GoldHighlight else RoyalGold.copy(alpha = 0.25f)
                            ),
                            onClick = { onCardThemeChange(cardTheme) }
                        ) {
                            Column(
                                modifier = Modifier.padding(8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                PlayingCardView(
                                    card = Card(Suit.HEARTS, Rank.ACE),
                                    overrideTheme = cardTheme,
                                    modifier = Modifier.width(50.dp)
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = cardTheme.persianName,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (selected) GoldHighlight else IvoryText,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }

            // --- 12 EXCLUSIVE CARD BACK DESIGNS ---
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = EmeraldSurface.copy(alpha = 0.92f),
                border = BorderStroke(1.dp, RoyalGold.copy(alpha = 0.35f)),
                modifier = Modifier.testTag("settings_card_back_section")
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "طرح پشت کارت‌ها (۱۲ طرح)",
                                style = MaterialTheme.typography.titleMedium,
                                color = GoldHighlight
                            )
                            Text(
                                text = "انتخاب فعلی: ${currentCardBackTheme.persianName}",
                                style = MaterialTheme.typography.labelSmall,
                                color = IvoryTextMuted
                            )
                        }
                        OutlinedButton(
                            onClick = onResetCardBackDefault,
                            border = BorderStroke(1.dp, RoyalGold.copy(alpha = 0.45f)),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("settings_reset_card_back_button")
                        ) {
                            Icon(Icons.Rounded.Restore, contentDescription = null, tint = GoldHighlight, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("پیش‌فرض", color = GoldHighlight, style = MaterialTheme.typography.labelSmall)
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "طرح‌های سلطنتی و اختصاصی",
                        style = MaterialTheme.typography.labelMedium,
                        color = GoldHighlight.copy(alpha = 0.88f)
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    CardBackGrid(
                        items = CardBackTheme.entries.filter { it.categoryPersian == "سلطنتی و اختصاصی" },
                        selectedTheme = currentCardBackTheme,
                        onSelect = onCardBackThemeChange
                    )

                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = "طرح‌های تاریخ و هنر ایران",
                        style = MaterialTheme.typography.labelMedium,
                        color = GoldHighlight.copy(alpha = 0.88f)
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    CardBackGrid(
                        items = CardBackTheme.entries.filter { it.categoryPersian == "تاریخ و هنر ایران" },
                        selectedTheme = currentCardBackTheme,
                        onSelect = onCardBackThemeChange
                    )
                }
            }

            // Quick Access Links (Profile, Stats, Rules)
            SettingsCard(title = "دسترسی سریع") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    QuickNavButton(
                        label = "پروفایل",
                        icon = Icons.Rounded.Person,
                        testTag = "settings_open_profile_button",
                        onClick = onOpenProfile,
                        modifier = Modifier.weight(1f)
                    )
                    QuickNavButton(
                        label = "آمار و رکورد",
                        icon = Icons.Rounded.BarChart,
                        testTag = "settings_open_stats_button",
                        onClick = onOpenStats,
                        modifier = Modifier.weight(1f)
                    )
                    QuickNavButton(
                        label = "قوانین حکم",
                        icon = Icons.Rounded.MenuBook,
                        testTag = "settings_open_rules_button",
                        onClick = onOpenRules,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // AI Difficulty
            SettingsCard(title = "سطح هوش مصنوعی") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Difficulty.entries.forEach { diff ->
                        SelectableChip(
                            label = diff.persianName,
                            selected = diff == currentDiff,
                            onClick = { onDifficultyChange(diff) },
                            testTag = "settings_diff_${diff.name.lowercase()}",
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(currentDiff.subtitle, style = MaterialTheme.typography.bodySmall, color = IvoryTextMuted)
            }

            // Match Target Points
            SettingsCard(title = "تعداد دست برای برد مسابقه") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(3, 5, 7).forEach { target ->
                        SelectableChip(
                            label = "${target.toPersianDigits()} دست",
                            selected = settings.targetMatchPoints == target,
                            onClick = { onTargetPointsChange(target) },
                            testTag = "settings_target_$target",
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // Audio & Gameplay Toggles
            SettingsCard(title = "صدا و کنترل") {
                SettingSwitchRow(
                    title = "جلوه‌های صوتی",
                    subtitle = "صدای پخش و قرارگرفتن کارت روی میز",
                    checked = settings.soundEnabled,
                    onCheckedChange = { onToggleSound() },
                    testTag = "settings_sound_switch"
                )
                SettingSwitchRow(
                    title = "موسیقی پس‌زمینه",
                    subtitle = "ملودی آرام و ملایم سنتی",
                    checked = settings.musicEnabled,
                    onCheckedChange = { onToggleMusic() },
                    testTag = "settings_music_switch"
                )
                SettingSwitchRow(
                    title = "بازی تک‌لمسی کارت",
                    subtitle = "در صورت خاموش بودن، با لمس اول کارت انتخاب می‌شود",
                    checked = settings.singleTapPlay,
                    onCheckedChange = { onToggleSingleTap() },
                    testTag = "settings_single_tap_switch"
                )
            }

            // Animation Speed
            SettingsCard(title = "سرعت انیمیشن‌ها") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("آرام", style = MaterialTheme.typography.labelSmall, color = IvoryTextMuted)
                    Text("استاندارد", style = MaterialTheme.typography.labelSmall, color = GoldHighlight)
                    Text("سریع", style = MaterialTheme.typography.labelSmall, color = IvoryTextMuted)
                }
                Slider(
                    value = settings.animationSpeed,
                    onValueChange = onAnimationSpeedChange,
                    valueRange = 0.7f..1.5f,
                    steps = 3,
                    colors = SliderDefaults.colors(
                        thumbColor = GoldHighlight,
                        activeTrackColor = RoyalGold,
                        inactiveTrackColor = DeepEmerald
                    ),
                    modifier = Modifier.testTag("settings_speed_slider")
                )
            }

            // Gameplay Effects (Trump Cut, Haptics, Cut Sound, Intensity)
            SettingsCard(title = "افکت‌های گیم‌پلی") {
                SettingSwitchRow(
                    title = "فعال‌سازی افکت بریدن با حکم",
                    subtitle = "نمایش درخشش طلایی، لرزش خفیف میز و نشان «بُریدم!»",
                    checked = settings.trumpCutEffectEnabled,
                    onCheckedChange = { onToggleTrumpCutEffect() },
                    testTag = "settings_trump_cut_effect_switch"
                )
                SettingSwitchRow(
                    title = "بازخورد لمسی (لرزش گوشی)",
                    subtitle = "لرزش کوتاه هنگام بریدن دست با حکم",
                    checked = settings.hapticFeedbackEnabled,
                    onCheckedChange = { onToggleHapticFeedback() },
                    testTag = "settings_haptic_switch"
                )
                SettingSwitchRow(
                    title = "صدای اختصاصی بریدن",
                    subtitle = "پخش افکت صوتی ویژه هنگام بریدن با خال حکم",
                    checked = settings.trumpCutSoundEnabled,
                    onCheckedChange = { onToggleTrumpCutSound() },
                    testTag = "settings_trump_cut_sound_switch"
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("ملایم", style = MaterialTheme.typography.labelSmall, color = IvoryTextMuted)
                    Text("شدت انیمیشن", style = MaterialTheme.typography.labelSmall, color = GoldHighlight)
                    Text("پرهیجان", style = MaterialTheme.typography.labelSmall, color = IvoryTextMuted)
                }
                Slider(
                    value = settings.animationIntensity,
                    onValueChange = onAnimationIntensityChange,
                    valueRange = 0.4f..1.5f,
                    steps = 4,
                    colors = SliderDefaults.colors(
                        thumbColor = GoldHighlight,
                        activeTrackColor = RoyalGold,
                        inactiveTrackColor = DeepEmerald
                    ),
                    modifier = Modifier.testTag("settings_intensity_slider")
                )
                Spacer(modifier = Modifier.height(4.dp))
                SettingSwitchRow(
                    title = "حالت کاهش انیمیشن",
                    subtitle = "غیرفعال‌سازی ذرات سنگین و لرزش میز برای گوشی‌های ضعیف‌تر",
                    checked = settings.reducedMotionEnabled,
                    onCheckedChange = { onToggleReducedMotion() },
                    testTag = "settings_reduced_motion_switch"
                )
            }

            if (hasSavedGame) {
                OutlinedButton(
                    onClick = onClearSavedGame,
                    border = BorderStroke(1.dp, DangerRed.copy(alpha = 0.6f)),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("settings_clear_saved_button")
                ) {
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = null, tint = DangerRed)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("پاک‌کردن بازی ذخیره‌شده", color = DangerRed, style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

@Composable
private fun CardBackGrid(
    items: List<CardBackTheme>,
    selectedTheme: CardBackTheme,
    onSelect: (CardBackTheme) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items.chunked(2).forEach { pair ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                pair.forEach { backTheme ->
                    val selected = backTheme == selectedTheme
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .testTag("card_back_theme_${backTheme.name.lowercase()}"),
                        shape = RoundedCornerShape(14.dp),
                        color = if (selected) EmeraldSurfaceElevated else DeepEmerald,
                        border = BorderStroke(
                            width = if (selected) 2.2.dp else 0.9.dp,
                            color = if (selected) GoldHighlight else RoyalGold.copy(alpha = 0.25f)
                        ),
                        onClick = { onSelect(backTheme) }
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Box(contentAlignment = Alignment.TopEnd) {
                                PlayingCardBack(
                                    overrideBackTheme = backTheme,
                                    elevation = if (selected) 8.dp else 3.dp,
                                    modifier = Modifier.width(74.dp)
                                )
                                if (selected) {
                                    Box(
                                        modifier = Modifier
                                            .padding(4.dp)
                                            .size(22.dp)
                                            .clip(CircleShape)
                                            .background(RoyalGold),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Check,
                                            contentDescription = "انتخاب شده",
                                            tint = ObsidianGreen,
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(7.dp))
                            Text(
                                text = backTheme.persianName,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (selected) GoldHighlight else IvoryText,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                textAlign = TextAlign.Center,
                                maxLines = 1
                            )
                        }
                    }
                }
                if (pair.size == 1) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun QuickNavButton(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .height(64.dp)
            .testTag(testTag),
        shape = RoundedCornerShape(14.dp),
        color = DeepEmerald,
        border = BorderStroke(1.dp, RoyalGold.copy(alpha = 0.3f)),
        onClick = onClick
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(icon, contentDescription = null, tint = GoldHighlight, modifier = Modifier.size(20.dp))
            Spacer(modifier = Modifier.height(4.dp))
            Text(label, style = MaterialTheme.typography.labelSmall, color = IvoryText, maxLines = 1)
        }
    }
}

@Composable
private fun SettingsCard(
    title: String,
    content: @Composable () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = EmeraldSurface.copy(alpha = 0.92f),
        border = BorderStroke(0.9.dp, RoyalGold.copy(alpha = 0.28f))
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = GoldHighlight
            )
            Spacer(modifier = Modifier.height(10.dp))
            content()
        }
    }
}

@Composable
private fun SelectableChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .height(48.dp)
            .testTag(testTag),
        shape = RoundedCornerShape(12.dp),
        color = if (selected) RoyalGold else DeepEmerald,
        border = BorderStroke(1.dp, if (selected) GoldHighlight else RoyalGold.copy(alpha = 0.28f)),
        onClick = onClick
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 6.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = if (selected) ObsidianGreen else IvoryText,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun SettingSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, color = IvoryText)
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = IvoryTextMuted)
        }
        Spacer(modifier = Modifier.width(8.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = ObsidianGreen,
                checkedTrackColor = RoyalGold,
                uncheckedThumbColor = IvoryTextMuted,
                uncheckedTrackColor = EmeraldSurfaceElevated
            ),
            modifier = Modifier.testTag(testTag)
        )
    }
}
