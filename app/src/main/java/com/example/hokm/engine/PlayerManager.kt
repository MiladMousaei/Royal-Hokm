package com.example.hokm.engine

data class AvatarOption(
    val id: Int,
    val persianName: String,
    val title: String,
    val styleKey: String,
    val accentColorHex: Long,
    val secondaryColorHex: Long
)

data class SeatProfile(
    val seat: PlayerSeat,
    val name: String,
    val avatarId: Int,
    val isHuman: Boolean
)

/**
 * Manages player identities, EXACTLY 6 studio 3D royal avatars (3 male + 3 female),
 * and human/AI assignments per seat for HOKM ROYALE.
 */
object PlayerManager {
    val avatarOptions: List<AvatarOption> = listOf(
        AvatarOption(
            id = 0,
            persianName = "شهراد",
            title = "پادشاه سلطنتی",
            styleKey = "avatar_king",
            accentColorHex = 0xFFF3D982L,
            secondaryColorHex = 0xFF064E3BL
        ),
        AvatarOption(
            id = 1,
            persianName = "سهراب",
            title = "گیمر مدرن",
            styleKey = "avatar_gamer_m",
            accentColorHex = 0xFF10B981L,
            secondaryColorHex = 0xFF06281CL
        ),
        AvatarOption(
            id = 2,
            persianName = "کوروش",
            title = "جنتلمن کلاسیک",
            styleKey = "avatar_gentleman",
            accentColorHex = 0xFFD9B44AL,
            secondaryColorHex = 0xFF0F2B22L
        ),
        AvatarOption(
            id = 3,
            persianName = "تهمینه",
            title = "ملکه سلطنتی",
            styleKey = "avatar_queen_f",
            accentColorHex = 0xFFE5C76BL,
            secondaryColorHex = 0xFF083A2BL
        ),
        AvatarOption(
            id = 4,
            persianName = "باران",
            title = "گیمر مدرن",
            styleKey = "avatar_gamer_f",
            accentColorHex = 0xFF34D399L,
            secondaryColorHex = 0xFF0A2E23L
        ),
        AvatarOption(
            id = 5,
            persianName = "نگین",
            title = "بانوی کلاسیک",
            styleKey = "avatar_classic_f",
            accentColorHex = 0xFFF5D77FL,
            secondaryColorHex = 0xFF073B29L
        )
    )

    fun avatarById(id: Int): AvatarOption {
        return avatarOptions.firstOrNull { it.id == id } ?: avatarOptions.first()
    }

    fun buildSeatProfiles(
        playerName: String,
        playerAvatarId: Int,
        gameMode: GameMode,
        fourPlayerReal: Boolean = false
    ): Map<PlayerSeat, SeatProfile> {
        val cleanName = playerName.trim().ifEmpty { "شما" }
        val userAvatar = avatarById(playerAvatarId)

        val aiPool = avatarOptions.filter { it.id != userAvatar.id }
        val partnerAvatar = aiPool.getOrElse(0) { avatarOptions.first() }
        val eastAvatar = aiPool.getOrElse(1) { avatarOptions.first() }
        val westAvatar = aiPool.getOrElse(2) { avatarOptions.first() }

        val opponentHumanSeat = gameMode == GameMode.BLUETOOTH_MULTIPLAYER

        return mapOf(
            PlayerSeat.SOUTH to SeatProfile(
                seat = PlayerSeat.SOUTH,
                name = cleanName,
                avatarId = userAvatar.id,
                isHuman = true
            ),
            PlayerSeat.WEST to SeatProfile(
                seat = PlayerSeat.WEST,
                name = if (fourPlayerReal) "بازیکن ۲" else westAvatar.persianName,
                avatarId = westAvatar.id,
                isHuman = fourPlayerReal
            ),
            PlayerSeat.NORTH to SeatProfile(
                seat = PlayerSeat.NORTH,
                name = if (fourPlayerReal) "بازیکن ۳" else partnerAvatar.persianName,
                avatarId = partnerAvatar.id,
                isHuman = fourPlayerReal
            ),
            PlayerSeat.EAST to SeatProfile(
                seat = PlayerSeat.EAST,
                name = when {
                    fourPlayerReal -> "بازیکن ۴"
                    opponentHumanSeat -> "حریف بلوتوثی"
                    else -> eastAvatar.persianName
                },
                avatarId = eastAvatar.id,
                isHuman = opponentHumanSeat || fourPlayerReal
            )
        )
    }
}
