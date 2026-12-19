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
 * Eight distinct, royal & Iranian heritage playing card back designs:
 * 1. HOKM ROYALE (official logo)
 * 2. کوروش بزرگ (uploaded portrait IMG_1868)
 * 3. تخت جمشید (uploaded photograph IMG_1866)
 * 4. شیر و خورشید (uploaded golden emblem IMG_1867)
 * 5. Royal Emerald
 * 6. Black Premium
 * 7. Persian Heritage (Islimi / Gol-o-Boteh)
 * 8. Persian Tile
 *
 * Changing [CardBackTheme] affects ONLY the back of cards and never alters card faces,
 * ranks, suits, or game rules.
 */
enum class CardBackTheme(
    val persianName: String,
    val borderColor: Color,
    val innerAccent: Color,
    val baseColor: Color,
    val isOfficialLogo: Boolean = false,
    val isFramedArtwork: Boolean = false
) {
    HOKM_ROYALE_OFFICIAL(
        persianName = "HOKM ROYALE",
        borderColor = Color(0xFFD9B44A),
        innerAccent = Color(0xFFF3D982),
        baseColor = Color(0xFF062608),
        isOfficialLogo = true
    ),
    CYRUS_THE_GREAT(
        persianName = "کوروش بزرگ",
        borderColor = Color(0xFFD9B44A),
        innerAccent = Color(0xFFF0D27D),
        baseColor = Color(0xFF1D150E),
        isFramedArtwork = true
    ),
    PERSEPOLIS_PHOTO(
        persianName = "تخت جمشید",
        borderColor = Color(0xFFE2BE62),
        innerAccent = Color(0xFFF4DC8E),
        baseColor = Color(0xFF0F2134),
        isFramedArtwork = true
    ),
    LION_AND_SUN(
        persianName = "شیر و خورشید",
        borderColor = Color(0xFFE3BC55),
        innerAccent = Color(0xFFF8DF88),
        baseColor = Color(0xFF000000),
        isFramedArtwork = true
    ),
    ROYAL_EMERALD(
        persianName = "سبز زمردی",
        borderColor = Color(0xFFD9B44A),
        innerAccent = Color(0xFF0F5132),
        baseColor = Color(0xFF062A1C)
    ),
    BLACK_PREMIUM(
        persianName = "مشکی لوکس",
        borderColor = Color(0xFFE5C467),
        innerAccent = Color(0xFFD4AF37),
        baseColor = Color(0xFF0B0C10)
    ),
    PERSIAN_HERITAGE(
        persianName = "اسلیمی ایرانی",
        borderColor = Color(0xFFD9B555),
        innerAccent = Color(0xFF2B8A82),
        baseColor = Color(0xFF08222B)
    ),
    PERSIAN_TILE(
        persianName = "کاشی‌کاری ایرانی",
        borderColor = Color(0xFF39B5B5),
        innerAccent = Color(0xFF0E4B8E),
        baseColor = Color(0xFF09365E)
    );

    companion object {
        val DEFAULT: CardBackTheme = ROYAL_EMERALD

        fun fromName(name: String?): CardBackTheme = when (name) {
            "ROYAL_EMERALD_GOLD" -> ROYAL_EMERALD
            "LUXURY_BLACK_GOLD" -> BLACK_PREMIUM
            "PERSIAN_ISLIMI" -> PERSIAN_HERITAGE
            "PERSIAN_TILEWORK" -> PERSIAN_TILE
            "PERSEPOLIS_RELIEF" -> PERSEPOLIS_PHOTO
            else -> entries.firstOrNull { it.name == name } ?: DEFAULT
        }
    }
}

val LocalTableTheme = compositionLocalOf { TableTheme.EMERALD_VELVET }
val LocalCardTheme = compositionLocalOf { CardTheme.CLASSIC_STANDARD }
val LocalCardBackTheme = compositionLocalOf { CardBackTheme.DEFAULT }
