package com.example.hokm.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.hokm.data.MatchRecordEntity
import com.example.hokm.data.PlayerProfileEntity
import com.example.hokm.engine.Difficulty
import com.example.hokm.engine.GameMode
import com.example.hokm.engine.ScoreManager
import com.example.hokm.engine.toPersianDigits
import com.example.ui.theme.DangerRed
import com.example.ui.theme.DeepEmerald
import com.example.ui.theme.EmeraldSurface
import com.example.ui.theme.GoldHighlight
import com.example.ui.theme.IvoryText
import com.example.ui.theme.IvoryTextMuted
import com.example.ui.theme.RoyalGold
import com.example.ui.theme.SuccessEmerald

@Composable
fun StatsScreen(
    profile: PlayerProfileEntity,
    records: List<MatchRecordEntity>,
    onResetStats: () -> Unit,
    onBack: () -> Unit
) {
    var confirmReset by remember { mutableStateOf(false) }
    val winRate = if (profile.gamesPlayed > 0) {
        (profile.gamesWon * 100f) / profile.gamesPlayed
    } else 0f

    SubScreenScaffold(title = "آمار و رکوردها", onBack = onBack) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                // Hero Win Rate Ring Card
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = EmeraldSurface.copy(alpha = 0.94f),
                    border = BorderStroke(1.2.dp, RoyalGold.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Box(
                            modifier = Modifier.size(96.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                drawArc(
                                    color = DeepEmerald,
                                    startAngle = -90f,
                                    sweepAngle = 360f,
                                    useCenter = false,
                                    style = Stroke(width = 11.dp.toPx(), cap = StrokeCap.Round)
                                )
                                drawArc(
                                    color = RoyalGold,
                                    startAngle = -90f,
                                    sweepAngle = (winRate / 100f) * 360f,
                                    useCenter = false,
                                    style = Stroke(width = 11.dp.toPx(), cap = StrokeCap.Round)
                                )
                            }
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = "${winRate.toInt().toPersianDigits()}٪",
                                    fontSize = 20.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = GoldHighlight
                                )
                                Text(
                                    text = "نرخ برد",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = IvoryTextMuted
                                )
                            }
                        }

                        Spacer(modifier = Modifier.width(16.dp))

                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            StatLine("کل بازی‌ها", profile.gamesPlayed.toPersianDigits(), IvoryText)
                            StatLine("تعداد برد", profile.gamesWon.toPersianDigits(), SuccessEmerald)
                            StatLine("تعداد باخت", profile.gamesLost.toPersianDigits(), DangerRed)
                            StatLine("دست‌های برده‌شده", profile.totalHandsWon.toPersianDigits(), GoldHighlight)
                        }
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    HighlightStatTile(
                        title = "برد پیاپی",
                        value = profile.bestStreak.toPersianDigits(),
                        icon = Icons.Rounded.LocalFireDepartment,
                        accent = Color(0xFFFFB74D),
                        modifier = Modifier.weight(1f)
                    )
                    HighlightStatTile(
                        title = "کُت",
                        value = profile.kotsWon.toPersianDigits(),
                        icon = Icons.Rounded.EmojiEvents,
                        accent = GoldHighlight,
                        modifier = Modifier.weight(1f)
                    )
                    HighlightStatTile(
                        title = "حاکم کت",
                        value = profile.hakemKotsWon.toPersianDigits(),
                        icon = Icons.Rounded.EmojiEvents,
                        accent = Color(0xFFFFD54F),
                        modifier = Modifier.weight(1f).testTag("stats_hakem_kot_tile")
                    )
                }
            }

            item {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "تاریخچه مسابقات اخیر",
                    style = MaterialTheme.typography.titleMedium,
                    color = GoldHighlight
                )
            }

            if (records.isEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = EmeraldSurface.copy(alpha = 0.7f),
                        border = BorderStroke(0.8.dp, RoyalGold.copy(alpha = 0.2f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(28.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.EmojiEvents,
                                contentDescription = null,
                                tint = GoldHighlight.copy(alpha = 0.5f),
                                modifier = Modifier.size(40.dp)
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "هنوز مسابقه‌ای ثبت نشده است",
                                style = MaterialTheme.typography.titleSmall,
                                color = IvoryText
                            )
                            Text(
                                text = "پس از پایان اولین بازی، آمار و نتایج آن اینجا نمایش داده می‌شود.",
                                style = MaterialTheme.typography.bodySmall,
                                color = IvoryTextMuted,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            } else {
                items(records, key = { it.id }) { record ->
                    MatchHistoryRow(record)
                }
            }

            if (records.isNotEmpty() || profile.gamesPlayed > 0) {
                item {
                    Spacer(modifier = Modifier.height(6.dp))
                    OutlinedButton(
                        onClick = { confirmReset = true },
                        border = BorderStroke(1.dp, DangerRed.copy(alpha = 0.6f)),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("stats_reset_button")
                    ) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = null, tint = DangerRed)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("بازنشانی آمار و تاریخچه", color = DangerRed, style = MaterialTheme.typography.labelLarge)
                    }
                    Spacer(modifier = Modifier.height(20.dp))
                }
            }
        }
    }

    if (confirmReset) {
        AlertDialog(
            onDismissRequest = { confirmReset = false },
            containerColor = EmeraldSurface,
            title = { Text("بازنشانی آمار", color = GoldHighlight) },
            text = { Text("تمام تاریخچه مسابقات و رکوردهای ثبت‌شده پاک خواهند شد. آیا مطمئن هستید؟", color = IvoryText) },
            confirmButton = {
                TextButton(onClick = {
                    confirmReset = false
                    onResetStats()
                }) {
                    Text("بله، پاک شود", color = DangerRed)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmReset = false }) {
                    Text("انصراف", color = IvoryTextMuted)
                }
            }
        )
    }
}

@Composable
private fun StatLine(label: String, value: String, color: Color) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = IvoryTextMuted)
        Text(value, style = MaterialTheme.typography.titleMedium, color = color)
    }
}

@Composable
private fun HighlightStatTile(
    title: String,
    value: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        color = EmeraldSurface.copy(alpha = 0.9f),
        border = BorderStroke(1.dp, RoyalGold.copy(alpha = 0.3f))
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(26.dp))
            Spacer(modifier = Modifier.width(10.dp))
            Column {
                Text(value, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = IvoryText)
                Text(title, style = MaterialTheme.typography.labelSmall, color = IvoryTextMuted)
            }
        }
    }
}

@Composable
private fun MatchHistoryRow(record: MatchRecordEntity) {
    val diff = runCatching { Difficulty.valueOf(record.difficultyName).persianName }.getOrDefault("متوسط")
    val mode = runCatching { GameMode.valueOf(record.gameModeName).persianName }.getOrDefault("تک‌نفره")
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = EmeraldSurface.copy(alpha = 0.88f),
        border = BorderStroke(
            width = 1.dp,
            color = if (record.didWin) SuccessEmerald.copy(alpha = 0.45f) else DangerRed.copy(alpha = 0.35f)
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (record.didWin) SuccessEmerald.copy(alpha = 0.2f) else DangerRed.copy(alpha = 0.2f))
                            .padding(horizontal = 8.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = if (record.didWin) "برد" else "باخت",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (record.didWin) SuccessEmerald else DangerRed,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Text(
                        text = "$mode • $diff",
                        style = MaterialTheme.typography.labelMedium,
                        color = IvoryText
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "مدت: ${ScoreManager.formatDurationPersian(record.durationSeconds)}  •  کت: ${record.kotsAchieved.toPersianDigits()}",
                    style = MaterialTheme.typography.labelSmall,
                    color = IvoryTextMuted
                )
            }
            Text(
                text = "${record.teamAScore.toPersianDigits()} - ${record.teamBScore.toPersianDigits()}",
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = GoldHighlight
            )
        }
    }
}
