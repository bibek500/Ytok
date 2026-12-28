package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

@Keep
@IgnoreExtraProperties
data class PlatformSettings(
    @DocumentId val id: String = "platform",
    val minFollowers: Long = 500L,
    val minViews: Long = 10_000L,
    val minWithdrawalNpr: Long = 1_000L,
    val revenueRatePer1kViewsNpr: Double = 0.0,
    val coinPriceNprPer100: Long = 150L,
    val platformNote: String = "Revenue rates and eligibility thresholds are configured by Ytok Admin.",
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val username: String = "",
    val displayName: String = "",
    val ytokId: String = "YT-000000",
    val bio: String = "",
    val avatarUrl: String = "",
    val country: String = "Nepal",
    val language: String = "EN",
    val privateAccount: Boolean = false,
    val verified: Boolean = false,
    val monetized: Boolean = false,
    val suspended: Boolean = false,
    val followersCount: Long = 0L,
    val followingCount: Long = 0L,
    val likesCount: Long = 0L,
    val totalViews: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class UserPrivateInfo(
    @DocumentId val id: String = "info",
    val userId: String = "",
    val email: String = "",
    val phone: String = "",
    val timezone: String = "Asia/Kathmandu",
    val themeMode: String = "DARK",
    val notifyLikes: Boolean = true,
    val notifyComments: Boolean = true,
    val notifyFollowers: Boolean = true,
    val notifyLive: Boolean = true,
    val notifyGifts: Boolean = true,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class Post(
    @DocumentId val id: String = "",
    val authorId: String = "",
    val authorUsername: String = "",
    val authorDisplayName: String = "",
    val authorAvatarUrl: String = "",
    val authorVerified: Boolean = false,
    val postType: String = "VIDEO", // VIDEO, PHOTO, SLIDESHOW
    val mediaUri: String = "",
    val mediaUris: List<String> = emptyList(),
    val coverColorHex: String = "#FF1E6E",
    val caption: String = "",
    val hashtags: List<String> = emptyList(),
    val musicId: String = "",
    val musicTitle: String = "Original Sound",
    val musicArtist: String = "",
    val filterName: String = "Original",
    val durationSec: Long = 15L,
    val country: String = "Nepal",
    val language: String = "EN",
    val visibility: String = "PUBLIC",
    val likesCount: Long = 0L,
    val dislikesCount: Long = 0L,
    val commentsCount: Long = 0L,
    val sharesCount: Long = 0L,
    val viewsCount: Long = 0L,
    val savesCount: Long = 0L,
    val removed: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class Comment(
    @DocumentId val id: String = "",
    val authorId: String = "",
    val authorUsername: String = "",
    val authorVerified: Boolean = false,
    val text: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class LiveStream(
    @DocumentId val id: String = "",
    val hostId: String = "",
    val hostUsername: String = "",
    val hostDisplayName: String = "",
    val hostAvatarUrl: String = "",
    val hostVerified: Boolean = false,
    val title: String = "",
    val category: String = "Chat",
    val country: String = "Nepal",
    val status: String = "LIVE",
    val multiGuest: Boolean = false,
    val viewerCount: Long = 0L,
    val heartsCount: Long = 0L,
    val giftsTotalCoins: Long = 0L,
    val accentColorHex: String = "#FF1E6E",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class LiveComment(
    @DocumentId val id: String = "",
    val senderId: String = "",
    val senderUsername: String = "",
    val senderVerified: Boolean = false,
    val text: String = "",
    val kind: String = "CHAT", // CHAT, GIFT, SYSTEM
    val giftName: String = "",
    val giftCoins: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class Wallet(
    @DocumentId val id: String = "",
    val userId: String = "",
    val currency: String = "NPR",
    val availableNpr: Double = 0.0,
    val pendingNpr: Double = 0.0,
    val totalEarningsNpr: Double = 0.0,
    val videoEarningsNpr: Double = 0.0,
    val giftEarningsNpr: Double = 0.0,
    val rewardEarningsNpr: Double = 0.0,
    val coinBalance: Long = 0L,
    val totalGiftsSentCoins: Long = 0L,
    val totalGiftsReceivedCoins: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class WalletTransaction(
    @DocumentId val id: String = "",
    val userId: String = "",
    val type: String = "COIN_PURCHASE_REQUEST",
    val amountNpr: Double = 0.0,
    val coins: Long = 0L,
    val currency: String = "NPR",
    val title: String = "",
    val subtitle: String = "",
    val status: String = "PENDING_REVIEW",
    val referenceId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class WithdrawalRequest(
    @DocumentId val id: String = "",
    val userId: String = "",
    val username: String = "",
    val method: String = "ESEWA",
    val accountLabel: String = "",
    val amountNpr: Double = 0.0,
    val currency: String = "NPR",
    val status: String = "PENDING_REVIEW",
    val adminNote: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class MonetizationApplication(
    @DocumentId val id: String = "",
    val userId: String = "",
    val username: String = "",
    val displayName: String = "",
    val followersAtApply: Long = 0L,
    val viewsAtApply: Long = 0L,
    val guidelinesAccepted: Boolean = true,
    val identityNote: String = "",
    val paymentMethod: String = "ESEWA",
    val status: String = "PENDING",
    val adminNote: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class VerificationApplication(
    @DocumentId val id: String = "",
    val userId: String = "",
    val username: String = "",
    val displayName: String = "",
    val category: String = "Creator",
    val reason: String = "",
    val portfolioUrl: String = "",
    val status: String = "PENDING",
    val adminNote: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class ReportItem(
    @DocumentId val id: String = "",
    val reporterId: String = "",
    val targetType: String = "POST",
    val targetId: String = "",
    val reason: String = "",
    val details: String = "",
    val status: String = "OPEN",
    val adminNote: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class MusicTrack(
    @DocumentId val id: String = "",
    val title: String = "",
    val artist: String = "",
    val language: String = "Nepali",
    val category: String = "Trending",
    val durationSec: Long = 30L,
    val licenseType: String = "ROYALTY_FREE",
    val territories: String = "Global",
    val playsCount: Long = 0L,
    val trending: Boolean = false,
    val newRelease: Boolean = false,
    val accentColorHex: String = "#FF1E6E",
    val createdBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class GiftItem(
    @DocumentId val id: String = "",
    val name: String = "",
    val category: String = "Nepal Classics",
    val coinCost: Long = 10L,
    val iconKey: String = "heart",
    val colorHex: String = "#FF1E6E",
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class NotificationItem(
    @DocumentId val id: String = "",
    val actorId: String = "",
    val actorUsername: String = "",
    val type: String = "ANNOUNCEMENT",
    val title: String = "",
    val body: String = "",
    val targetId: String = "",
    val read: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class SavedRef(
    @DocumentId val id: String = "",
    val targetId: String = "",
    val label: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class DraftPost(
    @DocumentId val id: String = "",
    val postType: String = "VIDEO",
    val mediaUri: String = "",
    val coverColorHex: String = "#FF1E6E",
    val caption: String = "",
    val hashtags: List<String> = emptyList(),
    val musicTitle: String = "",
    val musicArtist: String = "",
    val filterName: String = "Original",
    val durationSec: Long = 15L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class Conversation(
    @DocumentId val id: String = "",
    val participantUids: List<String> = emptyList(),
    val participantNames: Map<String, String> = emptyMap(),
    val lastMessage: String = "",
    val lastSenderId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class DirectMessage(
    @DocumentId val id: String = "",
    val participantUids: List<String> = emptyList(),
    val senderId: String = "",
    val senderUsername: String = "",
    val text: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class AdSlot(
    @DocumentId val id: String = "",
    val title: String = "",
    val sponsor: String = "",
    val ctaLabel: String = "Learn More",
    val region: String = "Global",
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)
