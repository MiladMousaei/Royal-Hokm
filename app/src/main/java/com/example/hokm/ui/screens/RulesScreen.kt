package com.example.hokm.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.hokm.engine.Suit
import com.example.hokm.ui.components.HokmTableBackground
import com.example.hokm.ui.components.SuitVectorIcon
import com.example.ui.theme.DeepEmerald
import com.example.ui.theme.EmeraldSurface
import com.example.ui.theme.GoldHighlight
import com.example.ui.theme.IvoryText
import com.example.ui.theme.IvoryTextMuted
import com.example.ui.theme.RoyalGold

@Composable
fun SubScreenScaffold(
    title: String,
    onBack: () -> Unit,
    content: @Composable () -> Unit
) {
    HokmTableBackground(showInnerOval = false) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 580.dp)
                    .fillMaxSize()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("subscreen_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "بازگشت",
                            tint = GoldHighlight
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = title,
                        style = MaterialTheme.typography.headlineMedium,
                        color = GoldHighlight
                    )
                }
                Box(modifier = Modifier.weight(1f)) {
                    content()
                }
            }
        }
    }
}

@Composable
fun RulesScreen(onBack: () -> Unit) {
    SubScreenScaffold(title = "راهنمای قوانین حکم", onBack = onBack) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Suit Overview Strip
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = EmeraldSurface.copy(alpha = 0.92f),
                border = BorderStroke(1.dp, RoyalGold.copy(alpha = 0.35f))
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "چهار خال استاندارد پاسور",
                        style = MaterialTheme.typography.titleMedium,
                        color = GoldHighlight
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        Suit.entries.forEach { suit ->
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(Color(0xFFFCF9F0))
                                    .padding(horizontal = 14.dp, vertical = 10.dp)
                            ) {
                                SuitVectorIcon(suit = suit, modifier = Modifier.size(28.dp))
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = suit.persianName,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color(0xFF181C22),
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }

            RuleCard(
                title = "۱. هدف بازی و تیم‌ها",
                body = "حکم یک بازی چهارنفره با دو تیم دونفره است. بازیکنان روبه‌روی هم (شما و شریک‌تان) یک تیم تشکیل می‌دهند. در هر راند، تیمی که زودتر ۷ دست از ۱۳ دست را ببرد برنده آن راند است."
            )
            RuleCard(
                title = "۲. حاکم و پخش کارت‌ها",
                body = "در آغاز بازی یک بازیکن به‌عنوان «حاکم» انتخاب می‌شود. ابتدا ۵ کارت به هر بازیکن داده می‌شود و حاکم با دیدن ۵ کارت اول خود، خال «حکم» را تعیین می‌کند. سپس ۸ کارت باقی‌مانده در دو نوبت چهارتایی پخش می‌شود تا هر بازیکن ۱۳ کارت کامل داشته باشد."
            )
            RuleCard(
                title = "۳. ترتیب ارزش کارت‌ها",
                body = "در تمام خال‌ها، قوی‌ترین کارت «تک (آس)» و سپس به‌ترتیب شاه (K)، بی‌بی (Q)، سرباز (J) و اعداد ۱۰ تا ۲ هستند."
            )
            RuleCard(
                title = "۴. قانون بازی کردن و دنبال‌کردن خال",
                body = "حاکم دست اول را شروع می‌کند. هر بازیکن در نوبت خود (پادساعتگرد) اگر از خال شروع‌شده کارت داشته باشد، حتماً باید همان خال را بازی کند. اگر آن خال را نداشته باشد، می‌تواند با «خال حکم» برش بزند یا هر کارت دیگری را رد دهد."
            )
            RuleCard(
                title = "۵. تشخیص برنده هر دست",
                body = "اگر حتی یک کارت از خال حکم بازی شده باشد، بالاترین کارت حکم برنده دست است. در غیر این صورت، بالاترین کارت از خال شروع‌شده دست را می‌برد. برنده هر دست، شروع‌کننده دست بعدی خواهد بود."
            )

            // Kot Scoring Card
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = EmeraldSurface.copy(alpha = 0.92f),
                border = BorderStroke(1.2.dp, RoyalGold.copy(alpha = 0.5f))
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "۶. سیستم امتیازدهی و «کت»",
                        style = MaterialTheme.typography.titleMedium,
                        color = GoldHighlight
                    )
                    ScoringRow("برد معمولی (حریف ۱ تا ۶ دست دارد)", "۱ امتیاز")
                    ScoringRow("کت (تیم بازنده هیچ دستی نبرده)", "۲ امتیاز")
                    ScoringRow("حاکم کت (تیم حاکم صفر شود)", "۳ امتیاز")
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "اگر تیم حاکم برنده شود، حاکم در دست بعد ثابت می‌ماند؛ در غیر این صورت، حاکمی به بازیکن سمت راست منتقل می‌شود.",
                        style = MaterialTheme.typography.bodySmall,
                        color = IvoryTextMuted
                    )
                }
            }
        }
    }
}

@Composable
private fun RuleCard(title: String, body: String) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = EmeraldSurface.copy(alpha = 0.9f),
        border = BorderStroke(0.9.dp, RoyalGold.copy(alpha = 0.25f))
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = GoldHighlight
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = body,
                style = MaterialTheme.typography.bodyMedium,
                color = IvoryText
            )
        }
    }
}

@Composable
private fun ScoringRow(label: String, points: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(DeepEmerald)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = IvoryText)
        Text(points, style = MaterialTheme.typography.labelLarge, color = GoldHighlight)
    }
}
