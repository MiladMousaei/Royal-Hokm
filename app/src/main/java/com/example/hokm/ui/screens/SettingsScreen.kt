package com.example.hokm.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.hokm.data.AppSettings
import com.example.hokm.engine.Card
import com.example.hokm.engine.Difficulty
import com.example.hokm.engine.Rank
import com.example.hokm.engine.Suit
import com.example.hokm.engine.toPersianDigits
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
import com.example.ui.theme.SuccessEmerald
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
    onToggleEnableNers: () -> Unit = {},
    onToggleEnableAceNers: () -> Unit = {},
    onToggleEnableSers: () -> Unit = {},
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

    // All sections start collapsed for a clean, calm presentation; multiple can stay open simultaneously.
    var appearanceExpanded by rememberSaveable { mutableStateOf(false) }
    var audioExpanded by rememberSaveable { mutableStateOf(false) }
    var gameplayExpanded by rememberSaveable { mutableStateOf(false) }
    var multiplayerExpanded by rememberSaveable { mutableStateOf(false) }

    val specialModesCount = listOf(settings.enableNers, settings.enableAceNers, settings.enableSers).count { it }
    val audioSummary = when {
        settings.soundEnabled && settings.musicEnabled -> "موسیقی و افکت فعال"
        settings.soundEnabled -> "افکت فعال • موسیقی خاموش"
        settings.musicEnabled -> "موسیقی فعال • افکت خاموش"
        else -> "همه صداها خاموش"
    }
    val gameplaySummary = if (specialModesCount > 0) {
        "${currentDiff.persianName} • ${settings.targetMatchPoints.toPersianDigits()} دست • ${specialModesCount.toPersianDigits()} قانون ویژه"
    } else {
        "${currentDiff.persianName} • ${settings.targetMatchPoints.toPersianDigits()} دست"
    }

    SubScreenScaffold(title = "تنظیمات و شخصی‌سازی", onBack = onBack) {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "برای باز یا بسته کردن هر بخش، روی عنوان آن لمس کنید.",
                    style = MaterialTheme.typography.bodySmall,
                    color = IvoryTextMuted,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )

                // 1. APPEARANCE SETTINGS
                ExpandableSettingsSection(
                    title = "تنظیمات ظاهری",
                    subtitle = "${currentTableTheme.persianName} • ${currentCardBackTheme.persianName}",
                    icon = Icons.Rounded.Palette,
                    expanded = appearanceExpanded,
                    onToggle = { appearanceExpanded = !appearanceExpanded },
                    headerTestTag = "settings_section_appearance"
                ) {
                    // Live Table & Card Preview
                    SectionSubHeader(text = "پیش‌نمایش زنده میز و کارت‌ها")
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(92.dp)
                            .clip(RoundedCornerShape(14.dp))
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
                                        .width(42.dp)
                                        .rotate(-10f)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                PlayingCardView(
                                    card = Card(Suit.SPADES, Rank.ACE),
                                    isHokm = true,
                                    overrideTheme = currentCardTheme,
                                    modifier = Modifier.width(47.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                PlayingCardView(
                                    card = Card(Suit.HEARTS, Rank.QUEEN),
                                    overrideTheme = currentCardTheme,
                                    modifier = Modifier
                                        .width(42.dp)
                                        .rotate(10f)
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${currentCardTheme.persianName}",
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
                            Icon(
                                Icons.Rounded.Restore,
                                contentDescription = null,
                                tint = GoldHighlight,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("بازگردانی اولیه", color = GoldHighlight, style = MaterialTheme.typography.labelSmall)
                        }
                    }

                    SectionDivider()

                    // 6 Table Background Themes
                    SectionSubHeader(text = "انتخاب رنگ و طرح میز (۶ طرح)")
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
                                    .width(110.dp)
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
                                            .height(48.dp)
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
                                                    Icon(
                                                        Icons.Rounded.Check,
                                                        contentDescription = null,
                                                        tint = ObsidianGreen,
                                                        modifier = Modifier.size(15.dp)
                                                    )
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
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }

                    SectionDivider()

                    // 5 Card Face Themes
                    SectionSubHeader(text = "تنظیمات ظاهری کارت‌ها (۵ طرح)")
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
                                    .width(110.dp)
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
                                        modifier = Modifier.width(48.dp)
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = cardTheme.persianName,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (selected) GoldHighlight else IvoryText,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }

                    SectionDivider()

                    // 8 Card Back Designs
                    Column(modifier = Modifier.testTag("settings_card_back_section")) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "طرح پشت کارت‌ها (۸ طرح)",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = GoldHighlight,
                                    fontWeight = FontWeight.SemiBold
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
                                Icon(
                                    Icons.Rounded.Restore,
                                    contentDescription = null,
                                    tint = GoldHighlight,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("پیش‌فرض", color = GoldHighlight, style = MaterialTheme.typography.labelSmall)
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))
                        CardBackGrid(
                            items = CardBackTheme.entries,
                            selectedTheme = currentCardBackTheme,
                            onSelect = onCardBackThemeChange
                        )
                    }
                }

                // 2. AUDIO SETTINGS
                ExpandableSettingsSection(
                    title = "تنظیمات صدا",
                    subtitle = audioSummary,
                    icon = if (settings.soundEnabled || settings.musicEnabled) {
                        Icons.AutoMirrored.Rounded.VolumeUp
                    } else {
                        Icons.AutoMirrored.Rounded.VolumeOff
                    },
                    expanded = audioExpanded,
                    onToggle = { audioExpanded = !audioExpanded },
                    headerTestTag = "settings_section_audio"
                ) {
                    // Active audio status pill
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = DeepEmerald,
                        border = BorderStroke(
                            0.8.dp,
                            if (settings.soundEnabled || settings.musicEnabled) {
                                SuccessEmerald.copy(alpha = 0.55f)
                            } else {
                                RoyalGold.copy(alpha = 0.25f)
                            }
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_audio_status_banner")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(9.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (settings.soundEnabled || settings.musicEnabled) SuccessEmerald else IvoryTextMuted
                                    )
                            )
                            Text(
                                text = "وضعیت صدای بازی: $audioSummary",
                                style = MaterialTheme.typography.labelMedium,
                                color = IvoryText
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    SettingSwitchRow(
                        title = "موسیقی پس‌زمینه",
                        subtitle = "ملودی آرام و ملایم سنتی",
                        checked = settings.musicEnabled,
                        onCheckedChange = { onToggleMusic() },
                        testTag = "settings_music_switch"
                    )
                    SettingSwitchRow(
                        title = "افکت‌های صوتی",
                        subtitle = "صدای پخش، قرارگرفتن کارت و واکنش‌ها",
                        checked = settings.soundEnabled,
                        onCheckedChange = { onToggleSound() },
                        testTag = "settings_sound_switch"
                    )
                    SettingSwitchRow(
                        title = "صدای اختصاصی بریدن",
                        subtitle = "پخش افکت صوتی ویژه هنگام بریدن با خال حکم",
                        checked = settings.trumpCutSoundEnabled,
                        onCheckedChange = { onToggleTrumpCutSound() },
                        testTag = "settings_trump_cut_sound_switch"
                    )
                }

                // 3. GAMEPLAY SETTINGS
                ExpandableSettingsSection(
                    title = "تنظیمات بازی",
                    subtitle = gameplaySummary,
                    icon = Icons.Rounded.SportsEsports,
                    expanded = gameplayExpanded,
                    onToggle = { gameplayExpanded = !gameplayExpanded },
                    headerTestTag = "settings_section_gameplay"
                ) {
                    SectionSubHeader(text = "سطح دشواری هوش مصنوعی")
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

                    SectionDivider()

                    SectionSubHeader(text = "تعداد دست برای برد مسابقه")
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

                    SectionDivider()

                    SectionSubHeader(text = "قوانین ویژه (نرس، آس نرس و سرس)")
                    SettingSwitchRow(
                        title = "فعال‌سازی نرس",
                        subtitle = "بدون حکم • ۲ بالاترین و آس پایین‌ترین (۲ > ۳ > ... > K > A)",
                        checked = settings.enableNers,
                        onCheckedChange = { onToggleEnableNers() },
                        testTag = "settings_enable_ners_switch"
                    )
                    SettingSwitchRow(
                        title = "فعال‌سازی آس نرس",
                        subtitle = "بدون حکم • آس بالاترین، سپس ۲ تا شاه (A > ۲ > ۳ > ... > K)",
                        checked = settings.enableAceNers,
                        onCheckedChange = { onToggleEnableAceNers() },
                        testTag = "settings_enable_ace_ners_switch"
                    )
                    SettingSwitchRow(
                        title = "فعال‌سازی سرس",
                        subtitle = "بدون حکم • ترتیب کلاسیک قدرت (A > K > Q > J > ۱۰ > ... > ۲)",
                        checked = settings.enableSers,
                        onCheckedChange = { onToggleEnableSers() },
                        testTag = "settings_enable_sers_switch"
                    )
                    Text(
                        text = "با فعال‌کردن هر حالت، حاکم می‌تواند پیش از بازی آن را برای کل دست انتخاب کند.",
                        style = MaterialTheme.typography.labelSmall,
                        color = IvoryTextMuted,
                        modifier = Modifier.padding(top = 2.dp)
                    )

                    SectionDivider()

                    SectionSubHeader(text = "روند بازی و افکت‌ها")
                    SettingSwitchRow(
                        title = "بازی تک‌لمسی کارت",
                        subtitle = "در صورت خاموش بودن، با لمس اول کارت انتخاب می‌شود",
                        checked = settings.singleTapPlay,
                        onCheckedChange = { onToggleSingleTap() },
                        testTag = "settings_single_tap_switch"
                    )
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
                        title = "حالت کاهش انیمیشن",
                        subtitle = "غیرفعال‌سازی ذرات سنگین و لرزش میز برای گوشی‌های ضعیف‌تر",
                        checked = settings.reducedMotionEnabled,
                        onCheckedChange = { onToggleReducedMotion() },
                        testTag = "settings_reduced_motion_switch"
                    )

                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("آرام", style = MaterialTheme.typography.labelSmall, color = IvoryTextMuted)
                        Text("سرعت انیمیشن", style = MaterialTheme.typography.labelSmall, color = GoldHighlight)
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

                    Spacer(modifier = Modifier.height(4.dp))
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

                    if (hasSavedGame) {
                        SectionDivider()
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

                // 4. MULTIPLAYER SETTINGS
                ExpandableSettingsSection(
                    title = "تنظیمات چندنفره",
                    subtitle = "بازی بلوتوثی ۲ تا ۴ بازیکن",
                    icon = Icons.Rounded.Bluetooth,
                    expanded = multiplayerExpanded,
                    onToggle = { multiplayerExpanded = !multiplayerExpanded },
                    headerTestTag = "settings_section_multiplayer"
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = DeepEmerald,
                        border = BorderStroke(0.8.dp, RoyalGold.copy(alpha = 0.25f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "قوانین اتصال و بازی بلوتوثی",
                                style = MaterialTheme.typography.titleSmall,
                                color = GoldHighlight,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "• پشتیبانی از ۲ تا ۴ گوشی واقعی با تکمیل هوشمند صندلی‌های خالی توسط هوش مصنوعی.",
                                style = MaterialTheme.typography.bodySmall,
                                color = IvoryTextMuted
                            )
                            Text(
                                text = "• مهلت ۳۰ ثانیه‌ای اتصال مجدد در صورت قطع موقت بلوتوث و تایمر ۴۰ ثانیه‌ای هر نوبت.",
                                style = MaterialTheme.typography.bodySmall,
                                color = IvoryTextMuted
                            )
                            Text(
                                text = "• تعداد دست مسابقه (۳، ۵ یا ۷ دست) و قوانین ویژه فعال میزبان هنگام ساخت اتاق اعمال می‌شوند.",
                                style = MaterialTheme.typography.bodySmall,
                                color = IvoryTextMuted
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = onOpenProfile,
                            border = BorderStroke(1.dp, RoyalGold.copy(alpha = 0.45f)),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("settings_mp_open_profile_button")
                        ) {
                            Icon(
                                Icons.Rounded.Person,
                                contentDescription = null,
                                tint = GoldHighlight,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                "نام و آواتار",
                                color = GoldHighlight,
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 1
                            )
                        }
                        OutlinedButton(
                            onClick = onOpenRules,
                            border = BorderStroke(1.dp, RoyalGold.copy(alpha = 0.45f)),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("settings_mp_open_rules_button")
                        ) {
                            Icon(
                                Icons.AutoMirrored.Rounded.MenuBook,
                                contentDescription = null,
                                tint = GoldHighlight,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                "راهنمای قوانین",
                                color = GoldHighlight,
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ExpandableSettingsSection(
    title: String,
    subtitle: String,
    icon: ImageVector,
    expanded: Boolean,
    onToggle: () -> Unit,
    headerTestTag: String,
    content: @Composable ColumnScope.() -> Unit
) {
    val chevronRotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
        label = "section_chevron_rotation"
    )

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = EmeraldSurface.copy(alpha = if (expanded) 0.96f else 0.88f),
        border = BorderStroke(
            width = if (expanded) 1.3.dp else 0.9.dp,
            color = if (expanded) GoldHighlight.copy(alpha = 0.6f) else RoyalGold.copy(alpha = 0.28f)
        ),
        shadowElevation = if (expanded) 6.dp else 2.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 64.dp)
                    .clickable(onClick = onToggle)
                    .padding(horizontal = 14.dp, vertical = 12.dp)
                    .testTag(headerTestTag),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (expanded) RoyalGold.copy(alpha = 0.2f) else DeepEmerald),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = if (expanded) GoldHighlight else RoyalGold,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        color = GoldHighlight,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = IvoryTextMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(DeepEmerald.copy(alpha = 0.7f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ExpandMore,
                        contentDescription = if (expanded) "بستن بخش $title" else "باز کردن بخش $title",
                        tint = GoldHighlight,
                        modifier = Modifier
                            .size(22.dp)
                            .rotate(chevronRotation)
                    )
                }
            }

            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically(
                    animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing)
                ) + fadeIn(animationSpec = tween(durationMillis = 180)),
                exit = shrinkVertically(
                    animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing)
                ) + fadeOut(animationSpec = tween(durationMillis = 140))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 14.dp, end = 14.dp, bottom = 16.dp)
                ) {
                    HorizontalDivider(
                        color = RoyalGold.copy(alpha = 0.2f),
                        thickness = 0.8.dp,
                        modifier = Modifier.padding(bottom = 12.dp)
                    )
                    content()
                }
            }
        }
    }
}

@Composable
private fun SectionSubHeader(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        color = GoldHighlight,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(bottom = 8.dp)
    )
}

@Composable
private fun SectionDivider() {
    HorizontalDivider(
        color = RoyalGold.copy(alpha = 0.16f),
        thickness = 0.8.dp,
        modifier = Modifier.padding(vertical = 12.dp)
    )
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
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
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
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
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
