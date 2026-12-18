package com.example.hokm.ui.screens

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.BuildConfig
import com.example.R
import com.example.hokm.engine.toPersianDigits
import com.example.ui.theme.EmeraldSurface
import com.example.ui.theme.GoldHighlight
import com.example.ui.theme.IvoryText
import com.example.ui.theme.IvoryTextMuted
import com.example.ui.theme.ObsidianGreen
import com.example.ui.theme.PlayfairDisplayFontFamily
import com.example.ui.theme.RoyalGold

@Composable
fun AboutScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val instagramUrl = stringResource(id = R.string.instagram_url)
    val instagramHandle = stringResource(id = R.string.instagram_handle)
    val versionName = BuildConfig.VERSION_NAME

    SubScreenScaffold(title = "درباره بازی", onBack = onBack) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(bottom = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Spacer(modifier = Modifier.height(4.dp))

            // Official HOKM ROYALE Logo (subtle rounded corners, exact aspect ratio)
            Surface(
                shape = RoundedCornerShape(26.dp),
                color = Color.Transparent,
                border = BorderStroke(1.2.dp, RoyalGold.copy(alpha = 0.45f)),
                shadowElevation = 10.dp,
                modifier = Modifier
                    .size(164.dp)
                    .testTag("about_official_logo")
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_hokm_royale_logo),
                    contentDescription = "لوگوی رسمی HOKM ROYALE",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(26.dp))
                )
            }

            Text(
                text = "HOKM ROYALE",
                fontFamily = PlayfairDisplayFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 27.sp,
                letterSpacing = 3.5.sp,
                color = GoldHighlight
            )

            Surface(
                shape = RoundedCornerShape(20.dp),
                color = RoyalGold.copy(alpha = 0.16f),
                border = BorderStroke(1.dp, RoyalGold.copy(alpha = 0.65f))
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "Developed by MLD TECH",
                        fontFamily = PlayfairDisplayFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        letterSpacing = 1.5.sp,
                        color = GoldHighlight
                    )
                    Text(
                        text = "طراحی و توسعه توسط MLD TECH",
                        style = MaterialTheme.typography.labelMedium,
                        color = IvoryText
                    )
                }
            }

            // Requested official Persian introduction text
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                color = EmeraldSurface.copy(alpha = 0.94f),
                border = BorderStroke(1.dp, RoyalGold.copy(alpha = 0.35f))
            ) {
                Text(
                    text = "«HOKM ROYALE یک بازی حرفه‌ای و لوکس حکم است که توسط برند MLD TECH طراحی و توسعه یافته است. این بازی با رابط کاربری زیبا، هوش مصنوعی هوشمند، امکانات شخصی‌سازی و قابلیت بازی دونفره از طریق بلوتوث تجربه‌ای متفاوت از حکم را ارائه می‌دهد.»",
                    style = MaterialTheme.typography.bodyMedium,
                    color = IvoryText,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(18.dp)
                )
            }

            // Clickable Instagram Link (@mld.tech1)
            Button(
                onClick = {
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
                },
                colors = ButtonDefaults.buttonColors(containerColor = RoyalGold, contentColor = ObsidianGreen),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("about_instagram_button")
            ) {
                Icon(Icons.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "اینستاگرام MLD TECH ($instagramHandle)",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
            }

            FeatureRow(
                icon = Icons.Rounded.Bluetooth,
                title = "رقابت دونفره و چهار نفره بلوتوثی",
                desc = "پشتیبانی از حالت دونفره با هوش مصنوعی و چهار نفره واقعی (بدون اینترنت) با بازیابی اتصال."
            )
            FeatureRow(
                icon = Icons.Rounded.Security,
                title = "امنیت و محرمانگی کامل کارت‌ها",
                desc = "کارت‌های مخفی هرگز برای گوشی‌های دیگر ارسال نمی‌شوند و تمام حرکات توسط میزبان اعتبارسنجی می‌گردند."
            )
            FeatureRow(
                icon = Icons.Rounded.Psychology,
                title = "هوش مصنوعی چهارسطحی",
                desc = "آسان، متوسط، حرفه‌ای و استاد با شمارش کارت و همکاری استراتژیک با هم‌تیمی."
            )
            FeatureRow(
                icon = Icons.Rounded.AutoAwesome,
                title = "شخصی‌سازی لوکس",
                desc = "۶ طرح میز حرفه‌ای، ۵ طرح کارت خوانا و ۵ آواتار سه‌بعدی اختصاصی همراه با پشتیبانی از عکس شخصی."
            )

            val persianDigits = charArrayOf('۰', '۱', '۲', '۳', '۴', '۵', '۶', '۷', '۸', '۹')
            val versionFa = versionName.map { ch -> if (ch in '0'..'9') persianDigits[ch - '0'] else ch }.joinToString("")
            Text(
                text = "نسخه $versionFa  •  HOKM ROYALE  •  MLD TECH",
                style = MaterialTheme.typography.labelSmall,
                color = IvoryTextMuted,
                modifier = Modifier.testTag("about_version_text")
            )
        }
    }
}

@Composable
private fun FeatureRow(icon: ImageVector, title: String, desc: String) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = EmeraldSurface.copy(alpha = 0.9f),
        border = BorderStroke(0.9.dp, RoyalGold.copy(alpha = 0.25f))
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(icon, contentDescription = null, tint = GoldHighlight, modifier = Modifier.size(26.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall, color = IvoryText)
                Text(desc, style = MaterialTheme.typography.bodySmall, color = IvoryTextMuted)
            }
        }
    }
}
