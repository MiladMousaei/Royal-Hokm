package com.example.hokm.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.Stars
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SentimentSatisfiedAlt
import androidx.compose.material.icons.rounded.Style
import androidx.compose.material.icons.rounded.WorkspacePremium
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.hokm.engine.Suit
import com.example.hokm.ui.components.HokmTableBackground
import com.example.hokm.ui.components.SuitVectorIcon
import com.example.ui.theme.DeepEmerald
import com.example.ui.theme.EmeraldSurface
import com.example.ui.theme.EmeraldSurfaceElevated
import com.example.ui.theme.GoldHighlight
import com.example.ui.theme.IvoryText
import com.example.ui.theme.IvoryTextMuted
import com.example.ui.theme.ObsidianGreen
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
                .displayCutoutPadding()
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
    SubScreenScaffold(title = "قوانین بازی و راهنما", onBack = onBack) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(bottom = 28.dp)
                .testTag("rules_screen_content"),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // --- الف) معرفی بازی حکم ---
            GuideSectionCard(
                badge = "الف",
                title = "معرفی بازی حکم",
                icon = Icons.Rounded.Groups,
                testTag = "rules_section_intro"
            ) {
                GuideBullet("حکم یک بازی چهارنفره ایرانی با یک دسته کامل ۵۲ کارتی است.")
                GuideBullet("بازیکنان روبه‌روی هم در دو تیم دونفره قرار می‌گیرند (شما و هم‌تیمی در برابر دو حریف).")
                GuideBullet("هدف هر تیم در هر راند، بردن زودتر حداقل ۷ دست از مجموع ۱۳ دست است.")
            }

            // --- ب) انتخاب حاکم ---
            GuideSectionCard(
                badge = "ب",
                title = "انتخاب حاکم و پخش کارت‌ها",
                icon = Icons.Rounded.Stars,
                testTag = "rules_section_hakem"
            ) {
                GuideBullet("در ابتدای مسابقه، یکی از بازیکنان به‌صورت تصادفی به‌عنوان «حاکم» انتخاب می‌شود.")
                GuideBullet("ابتدا ۵ کارت به هر بازیکن داده می‌شود تا حاکم با دیدن آن‌ها، خال «حکم» را تعیین کند.")
                GuideBullet("پس از مشخص شدن حکم، ۸ کارت باقی‌مانده در دو نوبت چهارتایی پخش می‌شود تا هر بازیکن ۱۳ کارت داشته باشد.")
                GuideBullet("شروع دست اول با حاکم است و ترتیب بازی به‌صورت پادساعتگرد (به سمت راست) ادامه می‌یابد.")
            }

            // --- ج) آموزش نحوه بازی ---
            GuideSectionCard(
                badge = "ج",
                title = "آموزش نحوه بازی",
                icon = Icons.Rounded.Style,
                testTag = "rules_section_gameplay"
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    Suit.entries.forEach { suit ->
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color(0xFFFCF9F0))
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            SuitVectorIcon(suit = suit, modifier = Modifier.size(26.dp))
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
                Spacer(modifier = Modifier.height(6.dp))
                GuideBullet("ترتیب قدرت کارت‌ها در همه خال‌ها: آس (تک)، شاه (K)، بی‌بی (Q)، سرباز (J)، ۱۰، ۹، ۸، ۷، ۶، ۵، ۴، ۳ و ۲.")
                GuideBullet("پیروی از خال شروع‌شده الزامی است؛ اگر از آن خال کارت دارید، باید همان را بازی کنید.")
                GuideBullet("بریدن با حکم: فقط زمانی که از خال شروع‌شده (غیر حکم) کارتی ندارید، می‌توانید با خال حکم برش بزنید و نشان «بُریدم!» فعال شود.")
                GuideBullet("تشخیص برنده دست: اگر کارت حکم بازی شده باشد، بالاترین حکم برنده است؛ در غیر این صورت، بالاترین کارت از خال شروع‌شده دست را می‌برد.")
            }

            // --- د) امتیازدهی (مطابق RuleEngine واقعی پروژه) ---
            GuideSectionCard(
                badge = "د",
                title = "سیستم امتیازدهی",
                icon = Icons.Rounded.EmojiEvents,
                testTag = "rules_section_scoring"
            ) {
                ScoringRow("برد عادی (تیم بازنده ۱ تا ۶ دست دارد)", "۱ امتیاز")
                ScoringRow("کت یا مارس (تیم حاکم ۷ - ۰ ببرد)", "۲ امتیاز")
                ScoringRow("حاکم‌کت (تیم حاکم ۰ - ۷ ببازد)", "۳ امتیاز")
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "مطابق موتور قوانین بازی: اگر تیم حاکم برنده راند شود، حاکم در دست بعدی ثابت می‌ماند؛ در غیر این صورت، حاکمی به بازیکن بعدی منتقل می‌شود.",
                    style = MaterialTheme.typography.bodySmall,
                    color = IvoryTextMuted
                )
            }

            // --- د۲) حالت‌های ویژه: نرس، آس نرس و سرس ---
            GuideSectionCard(
                badge = "د۲",
                title = "حالت‌های ویژه: نرس، آس نرس و سرس",
                icon = Icons.Rounded.Stars,
                testTag = "rules_section_special_modes"
            ) {
                GuideBullet("این حالت‌ها در حالت پیش‌فرض غیرفعال هستند و برای استفاده، باید از بخش «تنظیمات ← حالت‌های ویژه بازی» فعال شوند.")
                ModeInfoRow(
                    icon = Icons.Rounded.Style,
                    title = "سرس (Sers) — بدون حکم",
                    desc = "ترتیب قدرت کارت‌ها: A > K > Q > J > ۱۰ > ۹ > ۸ > ۷ > ۶ > ۵ > ۴ > ۳ > ۲. مثال: آس از شاه قوی‌تر است."
                )
                ModeInfoRow(
                    icon = Icons.Rounded.Style,
                    title = "نرس (Ners) — بدون حکم",
                    desc = "ترتیب قدرت برعکس است: ۲ > ۳ > ۴ > ۵ > ۶ > ۷ > ۸ > ۹ > ۱۰ > J > Q > K > A. مثال: ۲ از آس و شاه قوی‌تر است."
                )
                ModeInfoRow(
                    icon = Icons.Rounded.Style,
                    title = "آس نرس (Ace Ners) — بدون حکم",
                    desc = "آس بالاترین است و بقیه برعکس: A > ۲ > ۳ > ۴ > ۵ > ۶ > ۷ > ۸ > ۹ > ۱۰ > J > Q > K. مثال: آس از ۲ و ۲ از شاه قوی‌تر است."
                )
                GuideBullet("در هر سه حالت هیچ خال حکمی وجود ندارد و امکان بریدن با حکم نیز نیست؛ پیروی از خال شروع‌شده الزامی است.")
                GuideBullet("حاکم در ابتدای هر دست و پیش از انداختن اولین کارت می‌تواند یکی از حالت‌های فعال‌شده را انتخاب کند و تا پایان دست ثابت می‌ماند.")
                GuideBullet("امتیازدهی در حالت‌های ویژه: برد هر دست ۱ امتیاز استاندارد دارد (کت و حاکم‌کت ویژه در این حالت‌ها محاسبه نمی‌شود).")
            }

            // --- هـ) آموزش حالت‌های بازی ---
            GuideSectionCard(
                badge = "هـ",
                title = "حالت‌های بازی",
                icon = Icons.Rounded.Bluetooth,
                testTag = "rules_section_modes"
            ) {
                ModeInfoRow(
                    icon = Icons.Rounded.PlayArrow,
                    title = "تک‌نفره (Single Player)",
                    desc = "بازی آفلاین در برابر سه هوش مصنوعی با سطوح دشواری مختلف."
                )
                ModeInfoRow(
                    icon = Icons.Rounded.Bluetooth,
                    title = "بلوتوثی ۲ انسان + ۲ هوش مصنوعی",
                    desc = "دو بازیکن واقعی به‌صورت محلی متصل می‌شوند و دو صندلی دیگر با هوش مصنوعی پر می‌شوند."
                )
                ModeInfoRow(
                    icon = Icons.Rounded.Groups,
                    title = "بلوتوثی چندنفره (۲ تا ۴ بازیکن)",
                    desc = "۲، ۳ یا ۴ گوشی اندرویدی بدون اینترنت متصل می‌شوند و جایگاه‌های خالی به‌صورت خودکار با هوش مصنوعی پر می‌شوند."
                )
            }

            // --- و) معرفی امکانات ---
            GuideSectionCard(
                badge = "و",
                title = "امکانات و شخصی‌سازی",
                icon = Icons.Rounded.AutoAwesome,
                testTag = "rules_section_features"
            ) {
                ModeInfoRow(
                    icon = Icons.Rounded.WorkspacePremium,
                    title = "آواتار و پروفایل",
                    desc = "انتخاب از میان ۶ آواتار سه‌بعدی یا بارگذاری عکس دلخواه و مشاهده آمار کامل برد، کت و حاکم‌کت."
                )
                ModeInfoRow(
                    icon = Icons.Rounded.Palette,
                    title = "طرح میز، رویه و پشت کارت",
                    desc = "۶ طرح میز، ۵ طرح رویه کارت و ۸ طرح اختصاصی و ایرانی پشت کارت با ذخیره دائمی."
                )
                ModeInfoRow(
                    icon = Icons.Rounded.SentimentSatisfiedAlt,
                    title = "واکنش‌های ایموجی و تنظیمات",
                    desc = "۱۲ استیکر سه‌بعدی در حین بازی، افکت و صدای بریدن، کنترل سرعت انیمیشن و حالت کاهش انیمیشن."
                )
            }
        }
    }
}

@Composable
private fun GuideSectionCard(
    badge: String,
    title: String,
    icon: ImageVector,
    testTag: String,
    content: @Composable () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = EmeraldSurface.copy(alpha = 0.92f),
        border = BorderStroke(1.dp, RoyalGold.copy(alpha = 0.34f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(RoyalGold),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = badge,
                        style = MaterialTheme.typography.labelMedium,
                        color = ObsidianGreen,
                        fontWeight = FontWeight.Bold
                    )
                }
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = GoldHighlight,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = GoldHighlight,
                    fontWeight = FontWeight.Bold
                )
            }
            content()
        }
    }
}

@Composable
private fun GuideBullet(text: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.Top
    ) {
        Box(
            modifier = Modifier
                .padding(top = 7.dp)
                .size(6.dp)
                .clip(CircleShape)
                .background(GoldHighlight)
        )
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = IvoryText,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun ModeInfoRow(
    icon: ImageVector,
    title: String,
    desc: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(DeepEmerald.copy(alpha = 0.86f))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.Top
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = GoldHighlight,
            modifier = Modifier
                .padding(top = 2.dp)
                .size(20.dp)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                color = IvoryText,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = desc,
                style = MaterialTheme.typography.bodySmall,
                color = IvoryTextMuted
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
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = IvoryText,
            modifier = Modifier.weight(1f)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = points,
            style = MaterialTheme.typography.labelLarge,
            color = GoldHighlight,
            fontWeight = FontWeight.Bold
        )
    }
}
