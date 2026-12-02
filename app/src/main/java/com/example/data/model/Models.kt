package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.text.NumberFormat
import java.util.Currency
import java.util.Locale

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

val CONVERSATION_CATEGORIES = listOf(
    "Friendly conversations",
    "Life advice",
    "Business advice",
    "Entrepreneurship",
    "Motivation",
    "Personal development",
    "Mentorship",
    "Entertainment",
    "Music",
    "Beauty and fashion",
    "Gaming",
    "Language practice",
    "Creative collaboration",
    "Professional networking"
)

val SUPPORTED_LANGUAGES = listOf(
    "English", "Spanish", "French", "Portuguese", "Japanese",
    "Korean", "Mandarin", "Tagalog", "Hawaiian", "Arabic", "German", "Italian"
)

val SUPPORTED_CURRENCIES = listOf("USD", "EUR", "GBP", "CAD", "AUD")

enum class DurationTier(
    val label: String,
    val subtitle: String,
    val millis: Long
) {
    ONE_HOUR("1 Hour", "Quick deep-dive session", 3_600_000L),
    ONE_DAY("24 Hours", "Full-day ongoing thread", 86_400_000L),
    THREE_DAYS("3 Days", "Extended mentorship sprint", 259_200_000L),
    SEVEN_DAYS("7 Days", "Full week VIP access", 604_800_000L),
    EXEMPT_FREE("Friends & Family", "Fee-exempt direct access", 604_800_000L)
}

fun formatMoney(cents: Long, currencyCode: String = "USD"): String {
    return try {
        val format = NumberFormat.getCurrencyInstance(Locale.US)
        format.currency = Currency.getInstance(currencyCode)
        format.format(cents / 100.0)
    } catch (_: Exception) {
        "$currencyCode ${String.format(Locale.US, "%.2f", cents / 100.0)}"
    }
}

@Keep
@IgnoreExtraProperties
data class PublicCreatorProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val username: String = "",
    val displayName: String = "",
    val photoUrl: String = "",
    val coverPhotoUrl: String = "",
    val country: String = "",
    val city: String = "",
    val bio: String = "",
    val specialties: String = "",
    val interests: List<String> = emptyList(),
    val categories: List<String> = emptyList(),
    val languages: List<String> = listOf("English"),
    val verifiedBadge: Boolean = false,
    val featuredCreator: Boolean = false,
    val availableNow: Boolean = true,
    val acceptingPaidRequests: Boolean = true,
    val suspendedAccount: Boolean = false,
    val pricePerHourCents: Long = 2500L,
    val pricePerDayCents: Long = 6500L,
    val priceThreeDaysCents: Long = 15000L,
    val priceSevenDaysCents: Long = 29000L,
    val voiceNotePriceCents: Long = 500L,
    val photoMessagePriceCents: Long = 500L,
    val videoMessagePriceCents: Long = 1000L,
    val voiceCallPerMinCents: Long = 300L,
    val videoCallPerMinCents: Long = 500L,
    val promoDiscountPercent: Long = 0L,
    val availabilityHours: String = "Mon–Fri · 9:00 AM – 7:00 PM",
    val dailyRequestLimit: Long = 12L,
    val ratingAvg: Double = 0.0,
    val reviewCount: Long = 0L,
    val completedConversations: Long = 0L,
    val followersCount: Long = 0L,
    val adviceDisclaimerType: String = "CASUAL",
    val membershipTier: String = "FREE",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun effectivePriceForTier(tier: DurationTier): Long {
        val base = when (tier) {
            DurationTier.ONE_HOUR -> pricePerHourCents
            DurationTier.ONE_DAY -> pricePerDayCents
            DurationTier.THREE_DAYS -> priceThreeDaysCents
            DurationTier.SEVEN_DAYS -> priceSevenDaysCents
            DurationTier.EXEMPT_FREE -> 0L
        }
        return if (promoDiscountPercent in 1..80) {
            (base * (100L - promoDiscountPercent)) / 100L
        } else {
            base
        }
    }
}

@Keep
@IgnoreExtraProperties
data class PrivateUserAccount(
    @DocumentId val id: String = "",
    val userId: String = "",
    val email: String = "",
    val birthYear: Long = 1995L,
    val age18Confirmed: Boolean = false,
    val identityVerificationStatus: String = "UNVERIFIED",
    val identityDocumentNote: String = "",
    val twoFactorPreferred: Boolean = true,
    val allowDirectMessagesFromFollowers: Boolean = true,
    val hideOnlineStatus: Boolean = false,
    val exemptUserIds: List<String> = emptyList(),
    val blockedUserIds: List<String> = emptyList(),
    val favoriteCreatorIds: List<String> = emptyList(),
    val followingCreatorIds: List<String> = emptyList(),
    val paypalEmail: String = "",
    val paypalMerchantId: String = "",
    val paypalConnected: Boolean = false,
    val stripeConnectAccountId: String = "",
    val stripeOnboardingComplete: Boolean = false,
    val preferredCurrency: String = "USD",
    val availableBalanceCents: Long = 0L,
    val pendingBalanceCents: Long = 0L,
    val lifetimeEarningsCents: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PaidConversation(
    @DocumentId val id: String = "",
    val requesterId: String = "",
    val requesterName: String = "",
    val requesterPhotoUrl: String = "",
    val creatorId: String = "",
    val creatorName: String = "",
    val creatorPhotoUrl: String = "",
    val participantIds: List<String> = emptyList(),
    val topic: String = "",
    val introMessage: String = "",
    val durationTier: String = "ONE_HOUR",
    val durationMillis: Long = 3_600_000L,
    val grossPriceCents: Long = 0L,
    val platformFeePercent: Long = 15L,
    val platformFeeCents: Long = 0L,
    val creatorNetCents: Long = 0L,
    val currency: String = "USD",
    val paymentStatus: String = "UNPAID_AWAITING_CHECKOUT",
    val paymentProvider: String = "PAYPAL",
    val paypalOrderId: String = "",
    val stripeCheckoutSessionId: String = "",
    val status: String = "PENDING_CREATOR",
    val expiresAtMillis: Long = 0L,
    val lastMessagePreview: String = "",
    val typingUserIds: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ChatMessage(
    @DocumentId val id: String = "",
    val participantIds: List<String> = emptyList(),
    val senderId: String = "",
    val senderName: String = "",
    val messageType: String = "TEXT",
    val textBody: String = "",
    val translatedText: String = "",
    val mediaUrl: String = "",
    val mediaDurationSec: Long = 0L,
    val callDurationSec: Long = 0L,
    val readByRecipient: Boolean = false,
    val priceChargedCents: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CreatorReview(
    @DocumentId val id: String = "",
    val creatorId: String = "",
    val reviewerId: String = "",
    val reviewerName: String = "",
    val conversationId: String = "",
    val rating: Long = 5L,
    val qualityScore: Long = 5L,
    val comment: String = "",
    val moderationStatus: String = "APPROVED",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CommunityPost(
    @DocumentId val id: String = "",
    val authorId: String = "",
    val authorName: String = "",
    val authorPhotoUrl: String = "",
    val authorVerified: Boolean = false,
    val postType: String = "DISCUSSION",
    val interestGroup: String = "General",
    val title: String = "",
    val body: String = "",
    val likesCount: Long = 0L,
    val commentsCount: Long = 0L,
    val likedByUids: List<String> = emptyList(),
    val moderationStatus: String = "ACTIVE",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CommunityComment(
    @DocumentId val id: String = "",
    val postId: String = "",
    val authorId: String = "",
    val authorName: String = "",
    val authorPhotoUrl: String = "",
    val body: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class WalletTransaction(
    @DocumentId val id: String = "",
    val userId: String = "",
    val counterpartyId: String = "",
    val counterpartyName: String = "",
    val conversationId: String = "",
    val txType: String = "",
    val grossAmountCents: Long = 0L,
    val platformFeeCents: Long = 0L,
    val netAmountCents: Long = 0L,
    val currency: String = "USD",
    val status: String = "PENDING",
    val payoutMethod: String = "",
    val paypalReferenceId: String = "",
    val stripeReferenceId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SafetyReport(
    @DocumentId val id: String = "",
    val reporterId: String = "",
    val targetUserId: String = "",
    val targetContentId: String = "",
    val reportType: String = "SUPPORT_TICKET",
    val reason: String = "",
    val status: String = "OPEN",
    val adminNotes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PlatformConfig(
    @DocumentId val id: String = "settings",
    val commissionPercent: Long = 15L,
    val proMonthlyPriceCents: Long = 1999L,
    val eliteMonthlyPriceCents: Long = 4999L,
    val featuredBoostPriceCents: Long = 1499L,
    val activeCampaignTitle: String = "Redeemed Warrior Launch Spotlight",
    val activeCampaignDiscountPercent: Long = 0L,
    val safetyPolicySummary: String = "18+ verified platform. Casual conversations and mentorship are distinct from licensed medical, legal, or financial services.",
    val minWithdrawalCents: Long = 2000L,
    @ServerTimestamp val updatedAt: Timestamp? = null
)
