package com.example.hokm.engine

enum class Suit(
    val code: Char,
    val persianName: String,
    val isRed: Boolean,
    val symbol: String
) {
    SPADES('S', "پیک", false, "♠"),
    HEARTS('H', "دل", true, "♥"),
    CLUBS('C', "گشنیز", false, "♣"),
    DIAMONDS('D', "خشت", true, "♦");

    companion object {
        fun fromCode(code: Char): Suit = entries.first { it.code == code }
    }
}

enum class Rank(
    val value: Int,
    val code: String,
    val label: String,
    val persianName: String
) {
    TWO(2, "2", "2", "۲"),
    THREE(3, "3", "3", "۳"),
    FOUR(4, "4", "4", "۴"),
    FIVE(5, "5", "5", "۵"),
    SIX(6, "6", "6", "۶"),
    SEVEN(7, "7", "7", "۷"),
    EIGHT(8, "8", "8", "۸"),
    NINE(9, "9", "9", "۹"),
    TEN(10, "10", "10", "۱۰"),
    JACK(11, "J", "J", "سرباز"),
    QUEEN(12, "Q", "Q", "بی‌بی"),
    KING(13, "K", "K", "شاه"),
    ACE(14, "A", "A", "تک");

    val isCourt: Boolean get() = this == JACK || this == QUEEN || this == KING

    companion object {
        fun fromCode(code: String): Rank = entries.first { it.code == code }
    }
}

data class Card(
    val suit: Suit,
    val rank: Rank
) {
    val id: String get() = "${suit.code}${rank.code}"

    val isCourt: Boolean get() = rank.isCourt

    override fun toString(): String = id

    companion object {
        fun fromId(id: String): Card {
            require(id.length >= 2) { "Invalid card id: $id" }
            val suit = Suit.fromCode(id[0])
            val rank = Rank.fromCode(id.substring(1))
            return Card(suit, rank)
        }
    }
}

enum class Team(val persianName: String) {
    TEAM_A("تیم شما"),
    TEAM_B("تیم حریف");

    fun opponent(): Team = if (this == TEAM_A) TEAM_B else TEAM_A
}

/**
 * Seats arranged around the table.
 * Turn rotation follows authentic Iranian Hokm (counter-clockwise: South -> East -> North -> West).
 */
enum class PlayerSeat(val team: Team, val defaultName: String) {
    SOUTH(Team.TEAM_A, "شما"),
    EAST(Team.TEAM_B, "آرش"),
    NORTH(Team.TEAM_A, "سارا"),
    WEST(Team.TEAM_B, "بهرام");

    fun nextSeat(): PlayerSeat = when (this) {
        SOUTH -> EAST
        EAST -> NORTH
        NORTH -> WEST
        WEST -> SOUTH
    }

    fun partnerSeat(): PlayerSeat = when (this) {
        SOUTH -> NORTH
        NORTH -> SOUTH
        EAST -> WEST
        WEST -> EAST
    }

    fun isOpponentOf(other: PlayerSeat): Boolean = this.team != other.team
}

enum class Difficulty(
    val persianName: String,
    val subtitle: String
) {
    EASY("آسان", "مناسب برای شروع و یادگیری"),
    MEDIUM("متوسط", "همکاری متعادل و حافظه پایه"),
    PRO("حرفه‌ای", "شمارش کارت و استراتژی پیشرفته"),
    MASTER("استاد", "تحلیل کامل دست‌ها و تاکتیک سطح بالا")
}

enum class GameMode(
    val persianName: String,
    val subtitle: String
) {
    SINGLE_PLAYER("بازی تک‌نفره", "شما + هوش مصنوعی در برابر دو حریف هوشمند"),
    BLUETOOTH_MULTIPLAYER("بازی دونفره بلوتوثی", "دو بازیکن واقعی با دو هم‌تیمی هوش مصنوعی از طریق بلوتوث")
}

enum class GamePhase {
    DEALING_INITIAL,
    CHOOSING_HOKM,
    DEALING_REMAINING,
    PLAYING,
    TRICK_COMPLETE,
    HAND_COMPLETE,
    MATCH_COMPLETE
}

data class PlayedCard(
    val seat: PlayerSeat,
    val card: Card
)

data class TrickRecord(
    val trickNumber: Int,
    val leader: PlayerSeat,
    val plays: List<PlayedCard>,
    val winner: PlayerSeat
)

data class HandResult(
    val handNumber: Int,
    val winnerTeam: Team,
    val tricksTeamA: Int,
    val tricksTeamB: Int,
    val pointsAwarded: Int,
    val isKot: Boolean,
    val isHakemKot: Boolean,
    val hokmSuit: Suit,
    val previousHakem: PlayerSeat,
    val nextHakem: PlayerSeat
)

/**
 * Formats an integer using Persian digits for cohesive RTL presentation.
 */
fun Int.toPersianDigits(): String {
    val map = charArrayOf('۰', '۱', '۲', '۳', '۴', '۵', '۶', '۷', '۸', '۹')
    return toString().map { ch ->
        if (ch in '0'..'9') map[ch - '0'] else ch
    }.joinToString("")
}

fun Card.persianDescription(): String = "${rank.persianName} ${suit.persianName}"
