package com.example.data

import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId

const val WELCOME_BONUS_COINS = 100L
const val MIN_PAYOUT_COINS = 500L

enum class GiftItem(
    val apiValue: String,
    val labelFr: String,
    val emoji: String,
    val costCoins: Long,
    val taglineFr: String
) {
    GOLDEN_HEART("GOLDEN_HEART", "Cœur Doré", "💛", 10L, "Un merci chaleureux"),
    AFRICAN_COFFEE("AFRICAN_COFFEE", "Café Africain", "☕", 25L, "Soutenir un créateur"),
    GOLD_DRUM("GOLD_DRUM", "Tambour d'Or", "🥁", 50L, "Applaudir la performance"),
    ROYAL_CROWN("ROYAL_CROWN", "Couronne Royale", "👑", 100L, "Reconnaissance VIP"),
    PAN_AFRICAN_STAR("PAN_AFRICAN_STAR", "Étoile Panafricaine", "🌟", 250L, "Soutien majeur")
}

enum class PayoutMethod(val apiValue: String, val labelFr: String, val hintFr: String) {
    MOBILE_MONEY("MOBILE_MONEY", "Mobile Money", "Ex : +221 77 000 00 00 (Orange / Wave / MTN)"),
    BANK_TRANSFER("BANK_TRANSFER", "Virement bancaire", "Ex : IBAN ou référence compte"),
    PAYPAL("PAYPAL", "PayPal", "Ex : nom@exemple.com")
}

data class WalletAccount(
    @DocumentId val id: String = "",
    val userId: String = "",
    val coinsBalance: Long = 0L,
    val spentCoins: Long = 0L,
    val monetizationEnabled: Boolean = true,
    val supportGoal: String = "",
    val tier: String = "FREE",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

data class GiftTransaction(
    @DocumentId val id: String = "",
    val senderId: String = "",
    val senderName: String = "",
    val recipientId: String = "",
    val recipientName: String = "",
    val giftType: String = GiftItem.GOLDEN_HEART.apiValue,
    val giftLabel: String = GiftItem.GOLDEN_HEART.labelFr,
    val giftEmoji: String = GiftItem.GOLDEN_HEART.emoji,
    val amount: Long = 10L,
    val contextType: String = "PROFILE",
    val contextId: String = "",
    val note: String = "",
    val createdAt: Timestamp? = null
)

data class PayoutRequestRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val amountCoins: Long = 0L,
    val payoutMethod: String = PayoutMethod.MOBILE_MONEY.apiValue,
    val contactHandle: String = "",
    val status: String = "PENDING_REVIEW",
    val createdAt: Timestamp? = null
)

data class PlayPackPreview(
    val skuId: String,
    val title: String,
    val coins: Int,
    val bonusLabel: String,
    val suggestedPrice: String
)

val PLAY_COIN_PACKS: List<PlayPackPreview> = listOf(
    PlayPackPreview(
        skuId = "coins_100",
        title = "Pack Découverte",
        coins = 100,
        bonusLabel = "Idéal pour débuter",
        suggestedPrice = "1,99 € (Google Play)"
    ),
    PlayPackPreview(
        skuId = "coins_500",
        title = "Pack Créateur",
        coins = 500,
        bonusLabel = "+10% de valeur",
        suggestedPrice = "7,99 € (Google Play)"
    ),
    PlayPackPreview(
        skuId = "coins_1200",
        title = "Pack Ambassadeur",
        coins = 1200,
        bonusLabel = "Meilleure offre",
        suggestedPrice = "16,99 € (Google Play)"
    )
)

data class GiftTarget(
    val recipientId: String,
    val recipientName: String,
    val contextType: String, // LIVE, POST, PROFILE
    val contextId: String = ""
)
