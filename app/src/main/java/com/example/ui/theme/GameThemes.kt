package com.example.ui.theme

import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color

/**
 * Six premium customizable card table backgrounds.
 */
enum class TableTheme(
    val persianName: String,
    val feltCenter: Color,
    val feltMid: Color,
    val feltEdge: Color,
    val railLight: Color,
    val railDark: Color,
    val trimAccent: Color,
    val trimDeep: Color,
    val spotlightTint: Color,
    val isLeatherStyle: Boolean = false,
    val isWoodStyle: Boolean = false
) {
    EMERALD_VELVET(
        persianName = "سبز مخملی کلاسیک",
        feltCenter = Color(0xFF14533C),
        feltMid = Color(0xFF0D3A2A),
        feltEdge = Color(0xFF061E16),
        railLight = Color(0xFF4A2B18),
        railDark = Color(0xFF231209),
        trimAccent = Color(0xFFD9B44A),
        trimDeep = Color(0xFF9E7B21),
        spotlightTint = Color(0xFF288461)
    ),
    LUXURY_DARK_GREEN(
        persianName = "سبز سلطنتی",
        feltCenter = Color(0xFF0D382B),
        feltMid = Color(0xFF08241C),
        feltEdge = Color(0xFF04130E),
        railLight = Color(0xFF2C261F),
        railDark = Color(0xFF12100C),
        trimAccent = Color(0xFFE5C76B),
        trimDeep = Color(0xFFA6852E),
        spotlightTint = Color(0xFF1F634D)
    ),
    LEATHER_BLACK(
        persianName = "مشکی چرمی",
        feltCenter = Color(0xFF23262B),
        feltMid = Color(0xFF16181C),
        feltEdge = Color(0xFF0A0B0D),
        railLight = Color(0xFF363A42),
        railDark = Color(0xFF111317),
        trimAccent = Color(0xFFD4AF37),
        trimDeep = Color(0xFF8C7222),
        spotlightTint = Color(0xFF464D59),
        isLeatherStyle = true
    ),
    WOOD_BROWN(
        persianName = "قهوه‌ای چوبی",
        feltCenter = Color(0xFF5C3A21),
        feltMid = Color(0xFF3E2615),
        feltEdge = Color(0xFF21130A),
        railLight = Color(0xFF6E4728),
        railDark = Color(0xFF2A160B),
        trimAccent = Color(0xFFE0B85A),
        trimDeep = Color(0xFF967028),
        spotlightTint = Color(0xFF8F5C35),
        isWoodStyle = true
    ),
    ROYAL_BLUE(
        persianName = "آبی سلطنتی",
        feltCenter = Color(0xFF143C6E),
        feltMid = Color(0xFF0C264A),
        feltEdge = Color(0xFF061329),
        railLight = Color(0xFF2E384D),
        railDark = Color(0xFF101624),
        trimAccent = Color(0xFFE2C168),
        trimDeep = Color(0xFF997A2E),
        spotlightTint = Color(0xFF2B6CB0)
    ),
    CLASSIC_RED(
        persianName = "قرمز کلاسیک",
        feltCenter = Color(0xFF6D1A23),
        feltMid = Color(0xFF4A1017),
        feltEdge = Color(0xFF26070B),
        railLight = Color(0xFF4A281A),
        railDark = Color(0xFF1F0E08),
        trimAccent = Color(0xFFE4BF60),
        trimDeep = Color(0xFF9E7B27),
        spotlightTint = Color(0xFF9E2B37)
    );

    companion object {
        fun fromName(name: String?): TableTheme =
            entries.firstOrNull { it.name == name } ?: EMERALD_VELVET
    }
}

/**
 * Five readable, distinct playing card face & back styling themes.
 */
enum class CardTheme(
    val persianName: String,
    val faceTop: Color,
    val faceMid: Color,
    val faceBottom: Color,
    val borderColor: Color,
    val innerFrameColor: Color,
    val redSuitColor: Color,
    val blackSuitColor: Color,
    val backBorderColor: Color,
    val backTintOverlay: Color,
    val isDarkFace: Boolean = false,
    val alwaysShowInnerFrame: Boolean = false
) {
    CLASSIC_STANDARD(
        persianName = "کلاسیک استاندارد",
        faceTop = Color(0xFFFCF9F0),
        faceMid = Color(0xFFFDFBF4),
        faceBottom = Color(0xFFEEE6D2),
        borderColor = Color(0xFFD3C7A9),
        innerFrameColor = Color(0xFFD9B44A),
        redSuitColor = Color(0xFFB71C2C),
        blackSuitColor = Color(0xFF181C22),
        backBorderColor = Color(0xFFD9B44A),
        backTintOverlay = Color.Transparent
    ),
    LUXURY_GOLD(
        persianName = "طلایی لوکس",
        faceTop = Color(0xFFFFF8E7),
        faceMid = Color(0xFFFAF0D4),
        faceBottom = Color(0xFFECDBAC),
        borderColor = Color(0xFFD4AF37),
        innerFrameColor = Color(0xFFB88E24),
        redSuitColor = Color(0xFFA61422),
        blackSuitColor = Color(0xFF1E1B16),
        backBorderColor = Color(0xFFF3D982),
        backTintOverlay = Color(0x30D4AF37),
        alwaysShowInnerFrame = true
    ),
    PREMIUM_BLACK(
        persianName = "مشکی پریمیوم",
        faceTop = Color(0xFF232730),
        faceMid = Color(0xFF1A1D24),
        faceBottom = Color(0xFF111318),
        borderColor = Color(0xFFD4AF37),
        innerFrameColor = Color(0xFF9E7B21),
        redSuitColor = Color(0xFFFF4D5E),
        blackSuitColor = Color(0xFFF4E4B0),
        backBorderColor = Color(0xFFD4AF37),
        backTintOverlay = Color(0x6606080B),
        isDarkFace = true,
        alwaysShowInnerFrame = true
    ),
    MINIMAL_WHITE(
        persianName = "سفید مینیمال",
        faceTop = Color(0xFFFFFFFF),
        faceMid = Color(0xFFFAFAFC),
        faceBottom = Color(0xFFF1F3F6),
        borderColor = Color(0xFFCFD6DF),
        innerFrameColor = Color(0xFFB8C2CE),
        redSuitColor = Color(0xFFD12638),
        blackSuitColor = Color(0xFF14181F),
        backBorderColor = Color(0xFFE5EAF0),
        backTintOverlay = Color(0x22FFFFFF)
    ),
    PERSIAN_TRADITIONAL(
        persianName = "طرح سنتی ایرانی",
        faceTop = Color(0xFFFAF3E0),
        faceMid = Color(0xFFF4E8CB),
        faceBottom = Color(0xFFE7D3A7),
        borderColor = Color(0xFF1B7B7E),
        innerFrameColor = Color(0xFFD4AF37),
        redSuitColor = Color(0xFFA91E2C),
        blackSuitColor = Color(0xFF10354A),
        backBorderColor = Color(0xFF39B5B5),
        backTintOverlay = Color(0x330F6E72),
        alwaysShowInnerFrame = true
    );

    companion object {
        fun fromName(name: String?): CardTheme =
            entries.firstOrNull { it.name == name } ?: CLASSIC_STANDARD
    }
}

/**
 * Twelve distinct, high-resolution, symmetrical playing card back designs:
 * 4 Royal & Exclusive designs (including the official HOKM ROYALE logo card)
 * + 8 Iranian History & Art heritage designs.
 *
 * Changing [CardBackTheme] affects ONLY the back of cards and never alters card faces,
 * ranks, suits, or game rules.
 */
enum class CardBackTheme(
    val persianName: String,
    val categoryPersian: String,
    val borderColor: Color,
    val innerAccent: Color,
    val baseColor: Color,
    val isOfficialLogo: Boolean = false
) {
    // --- Royal & Exclusive (4) ---
    HOKM_ROYALE_OFFICIAL(
        persianName = "حکم رویال رسمی",
        categoryPersian = "سلطنتی و اختصاصی",
        borderColor = Color(0xFFD9B44A),
        innerAccent = Color(0xFFF3D982),
        baseColor = Color(0xFF062608),
        isOfficialLogo = true
    ),
    ROYAL_EMERALD_GOLD(
        persianName = "سبز سلطنتی و طلایی",
        categoryPersian = "سلطنتی و اختصاصی",
        borderColor = Color(0xFFD9B44A),
        innerAccent = Color(0xFF0F5132),
        baseColor = Color(0xFF062A1C)
    ),
    LUXURY_BLACK_GOLD(
        persianName = "مشکی و طلایی لوکس",
        categoryPersian = "سلطنتی و اختصاصی",
        borderColor = Color(0xFFE5C467),
        innerAccent = Color(0xFFD4AF37),
        baseColor = Color(0xFF0B0C10)
    ),
    DIAMOND_GEOMETRIC(
        persianName = "الماسی طلایی",
        categoryPersian = "سلطنتی و اختصاصی",
        borderColor = Color(0xFFE8C868),
        innerAccent = Color(0xFF1F6E75),
        baseColor = Color(0xFF062229)
    ),

    // --- Iranian History & Art (8) ---
    ACHAEMENID_COLUMNS(
        persianName = "طرح هخامنشی",
        categoryPersian = "تاریخ و هنر ایران",
        borderColor = Color(0xFFD6B159),
        innerAccent = Color(0xFF8C6E33),
        baseColor = Color(0xFF23272A)
    ),
    PERSEPOLIS_RELIEF(
        persianName = "طرح تخت جمشید",
        categoryPersian = "تاریخ و هنر ایران",
        borderColor = Color(0xFFDFB860),
        innerAccent = Color(0xFF285348),
        baseColor = Color(0xFF142D28)
    ),
    PERSIAN_ISLIMI(
        persianName = "اصالت ایرانی (اسلیمی)",
        categoryPersian = "تاریخ و هنر ایران",
        borderColor = Color(0xFFD9B555),
        innerAccent = Color(0xFF2B8A82),
        baseColor = Color(0xFF08222B)
    ),
    PERSIAN_TILEWORK(
        persianName = "کاشی‌کاری ایرانی",
        categoryPersian = "تاریخ و هنر ایران",
        borderColor = Color(0xFF39B5B5),
        innerAccent = Color(0xFF0E4B8E),
        baseColor = Color(0xFF09365E)
    ),
    PERSIAN_CARPET(
        persianName = "فرش ایرانی",
        categoryPersian = "تاریخ و هنر ایران",
        borderColor = Color(0xFFD8B05A),
        innerAccent = Color(0xFF8F1D2C),
        baseColor = Color(0xFF55101A)
    ),
    PERSIAN_MINIATURE(
        persianName = "مینیاتور ایرانی",
        categoryPersian = "تاریخ و هنر ایران",
        borderColor = Color(0xFFE1BF67),
        innerAccent = Color(0xFF163D9B),
        baseColor = Color(0xFF0C2461)
    ),
    PERSIAN_GHALAMZANI(
        persianName = "قلم‌زنی سنتی",
        categoryPersian = "تاریخ و هنر ایران",
        borderColor = Color(0xFFCFA267),
        innerAccent = Color(0xFF8D5D38),
        baseColor = Color(0xFF1E2023)
    ),
    PERSIAN_STUCCO(
        persianName = "گچ‌بری و معماری",
        categoryPersian = "تاریخ و هنر ایران",
        borderColor = Color(0xFFC9AA6C),
        innerAccent = Color(0xFF174938),
        baseColor = Color(0xFFDED2BA)
    );

    companion object {
        val DEFAULT: CardBackTheme = ROYAL_EMERALD_GOLD

        fun fromName(name: String?): CardBackTheme =
            entries.firstOrNull { it.name == name } ?: DEFAULT
    }
}

val LocalTableTheme = compositionLocalOf { TableTheme.EMERALD_VELVET }
val LocalCardTheme = compositionLocalOf { CardTheme.CLASSIC_STANDARD }
val LocalCardBackTheme = compositionLocalOf { CardBackTheme.DEFAULT }
