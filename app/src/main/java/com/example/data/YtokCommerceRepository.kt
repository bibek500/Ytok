package com.example.data

import com.example.core.OperationType
import com.example.core.handleFirestoreError
import com.example.model.AdSlot
import com.example.model.Conversation
import com.example.model.DirectMessage
import com.example.model.GiftItem
import com.example.model.LiveComment
import com.example.model.LiveStream
import com.example.model.MonetizationApplication
import com.example.model.MusicTrack
import com.example.model.PlatformSettings
import com.example.model.Post
import com.example.model.ReportItem
import com.example.model.UserProfile
import com.example.model.VerificationApplication
import com.example.model.Wallet
import com.example.model.WalletTransaction
import com.example.model.WithdrawalRequest
import com.example.payments.validatePayoutAccount
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class YtokCommerceRepository(
    private val db: FirebaseFirestore,
) {
    private val auth get() = Firebase.auth

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Please sign in to continue.")

    private fun <T> Flow<T>.logAndRethrow(uid: String, op: OperationType, path: String): Flow<T> =
        this.catch { error ->
            val fsError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsError == null && error is CancellationException) throw error
            val ex = fsError ?: (error as? Exception)
            if (ex != null && auth.currentUser?.uid == uid) {
                handleFirestoreError(ex, op, path)
            }
            throw error
        }

    // --- Platform Settings & Admin Check ---
    fun observePlatformSettings(uid: String): Flow<PlatformSettings> = flow {
        emitAll(
            db.collection("admin_settings").document("platform")
                .snapshots()
                .map { snap ->
                    snap.toObject(PlatformSettings::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        ?: PlatformSettings()
                }
                .logAndRethrow(uid, OperationType.GET, "admin_settings/platform")
        )
    }

    suspend fun checkIsAdmin(uid: String, email: String?, emailVerified: Boolean): Boolean {
        if (email.equals("nepalivivek251@gmail.com", ignoreCase = true) && emailVerified) return true
        return try {
            db.collection("admins").document(uid).get().await().exists()
        } catch (_: Exception) {
            false
        }
    }

    // --- LIVE Streams ---
    fun observeLiveStreams(uid: String): Flow<List<LiveStream>> = flow {
        emitAll(
            db.collection("live_streams")
                .whereEqualTo("status", "LIVE")
                .limit(40)
                .snapshots()
                .map { snap ->
                    snap.toObjects(LiveStream::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.viewerCount }
                }
                .logAndRethrow(uid, OperationType.LIST, "live_streams")
        )
    }

    fun observeHostLiveHistory(hostId: String, currentUid: String): Flow<List<LiveStream>> = flow {
        emitAll(
            db.collection("live_streams")
                .whereEqualTo("hostId", hostId)
                .limit(30)
                .snapshots()
                .map { snap ->
                    snap.toObjects(LiveStream::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                }
                .logAndRethrow(currentUid, OperationType.LIST, "live_streams")
        )
    }

    suspend fun startLiveStream(
        host: UserProfile,
        title: String,
        category: String,
        multiGuest: Boolean,
        settings: PlatformSettings,
        isAdmin: Boolean,
    ): Result<LiveStream> {
        val docRef = db.collection("live_streams").document()
        return try {
            val uid = requireUserId()
            val meetsThresholds = host.followersCount >= settings.minFollowers && host.totalViews >= settings.minViews
            if (!isAdmin && !host.monetized && !meetsThresholds) {
                return Result.failure(
                    IllegalStateException(
                        "LIVE unlocks at ${settings.minFollowers} followers & ${settings.minViews} views (you have ${host.followersCount} followers & ${host.totalViews} views)."
                    )
                )
            }
            val cleanTitle = title.trim().take(120)
            require(cleanTitle.isNotEmpty()) { "Enter a LIVE title first." }
            docRef.set(
                mapOf(
                    "hostId" to uid,
                    "hostUsername" to host.username.take(40),
                    "hostDisplayName" to host.displayName.take(60),
                    "hostAvatarUrl" to host.avatarUrl.take(600),
                    "hostVerified" to host.verified,
                    "title" to cleanTitle,
                    "category" to category.take(40),
                    "country" to host.country.take(40),
                    "status" to "LIVE",
                    "multiGuest" to multiGuest,
                    "viewerCount" to 1L,
                    "heartsCount" to 0L,
                    "giftsTotalCoins" to 0L,
                    "accentColorHex" to "#FF1E6E",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            val created = docRef.get().await()
                .toObject(LiveStream::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?: LiveStream(id = docRef.id, hostId = uid, hostUsername = host.username, hostDisplayName = host.displayName, title = cleanTitle, category = category, country = host.country, multiGuest = multiGuest, viewerCount = 1L)
            Result.success(created)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun endLiveStream(streamId: String): Result<Unit> = try {
        requireUserId()
        db.collection("live_streams").document(streamId).update(
            mapOf("status" to "ENDED", "viewerCount" to 0L, "updatedAt" to FieldValue.serverTimestamp())
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "live_streams/$streamId")
        Result.failure(e)
    }

    suspend fun sendLiveHeart(stream: LiveStream): Result<Unit> = try {
        requireUserId()
        db.collection("live_streams").document(stream.id).update(
            mapOf("heartsCount" to (stream.heartsCount + 1L), "updatedAt" to FieldValue.serverTimestamp())
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "live_streams/${stream.id}")
        Result.failure(e)
    }

    fun observeLiveComments(streamId: String, uid: String): Flow<List<LiveComment>> = flow {
        emitAll(
            db.collection("live_streams").document(streamId).collection("comments")
                .orderBy("createdAt", Query.Direction.ASCENDING)
                .limitToLast(80)
                .snapshots()
                .map { it.toObjects(LiveComment::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .logAndRethrow(uid, OperationType.LIST, "live_streams/$streamId/comments")
        )
    }

    suspend fun postLiveComment(streamId: String, sender: UserProfile, text: String, kind: String = "CHAT", giftName: String = "", giftCoins: Long = 0L): Result<Unit> {
        val docRef = db.collection("live_streams").document(streamId).collection("comments").document()
        return try {
            val uid = requireUserId()
            docRef.set(
                mapOf(
                    "senderId" to uid,
                    "senderUsername" to sender.username.take(40),
                    "senderVerified" to sender.verified,
                    "text" to text.trim().take(300),
                    "kind" to kind,
                    "giftName" to giftName.take(60),
                    "giftCoins" to giftCoins.coerceAtLeast(0L),
                    "createdAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun sendGiftInLive(stream: LiveStream, sender: UserProfile, wallet: Wallet, gift: GiftItem): Result<Unit> {
        return try {
            val uid = requireUserId()
            if (wallet.coinBalance < gift.coinCost) {
                return Result.failure(IllegalStateException("Insufficient coins (${wallet.coinBalance} available, ${gift.coinCost} needed). Request a coin top-up in Wallet."))
            }
            // Deduct coins strictly (never inflates balance — compliant with zero-trust rules)
            db.collection("wallets").document(uid).update(
                mapOf(
                    "coinBalance" to (wallet.coinBalance - gift.coinCost).coerceAtLeast(0L),
                    "totalGiftsSentCoins" to (wallet.totalGiftsSentCoins + gift.coinCost),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            db.collection("live_streams").document(stream.id).update(
                mapOf(
                    "giftsTotalCoins" to (stream.giftsTotalCoins + gift.coinCost),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            db.collection("transactions").document().set(
                mapOf(
                    "userId" to uid,
                    "type" to "GIFT_SENT",
                    "amountNpr" to 0.0,
                    "coins" to -gift.coinCost,
                    "currency" to wallet.currency,
                    "title" to "Sent ${gift.name}",
                    "subtitle" to "LIVE gift to @${stream.hostUsername}",
                    "status" to "COMPLETED",
                    "referenceId" to stream.id,
                    "createdAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            postLiveComment(
                streamId = stream.id,
                sender = sender,
                text = "sent ${gift.name} (${gift.coinCost} coins)",
                kind = "GIFT",
                giftName = gift.name,
                giftCoins = gift.coinCost,
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "live_streams/${stream.id}")
            Result.failure(e)
        }
    }

    suspend fun banViewerInLive(streamId: String, targetUid: String, username: String): Result<Unit> = try {
        requireUserId()
        db.collection("live_streams").document(streamId).collection("banned").document(targetUid)
            .set(mapOf("targetId" to targetUid, "label" to username.take(80), "createdAt" to FieldValue.serverTimestamp()))
            .await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "live_streams/$streamId/banned/$targetUid")
        Result.failure(e)
    }

    // --- Wallet, Coins & Withdrawals ---
    fun observeWallet(uid: String): Flow<Wallet> = flow {
        emitAll(
            db.collection("wallets").document(uid)
                .snapshots()
                .map { snap ->
                    snap.toObject(Wallet::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        ?: Wallet(id = uid, userId = uid)
                }
                .logAndRethrow(uid, OperationType.GET, "wallets/$uid")
        )
    }

    fun observeMyTransactions(uid: String): Flow<List<WalletTransaction>> = flow {
        emitAll(
            db.collection("transactions")
                .whereEqualTo("userId", uid)
                .limit(60)
                .snapshots()
                .map { snap ->
                    snap.toObjects(WalletTransaction::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                }
                .logAndRethrow(uid, OperationType.LIST, "transactions")
        )
    }

    fun observeMyWithdrawals(uid: String): Flow<List<WithdrawalRequest>> = flow {
        emitAll(
            db.collection("withdrawals")
                .whereEqualTo("userId", uid)
                .limit(40)
                .snapshots()
                .map { snap ->
                    snap.toObjects(WithdrawalRequest::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                }
                .logAndRethrow(uid, OperationType.LIST, "withdrawals")
        )
    }

    suspend fun requestCoinPurchase(
        user: UserProfile,
        coins: Long,
        priceNpr: Double,
        gatewayLabel: String,
        referenceId: String = gatewayLabel,
    ): Result<String> {
        val docRef = db.collection("transactions").document()
        return try {
            val uid = requireUserId()
            docRef.set(
                mapOf(
                    "userId" to uid,
                    "type" to "COIN_PURCHASE_REQUEST",
                    "amountNpr" to priceNpr,
                    "coins" to coins,
                    "currency" to "NPR",
                    "title" to "$coins Ytok Coins ($gatewayLabel)",
                    "subtitle" to "Ref $referenceId • Awaiting verified $gatewayLabel confirmation",
                    "status" to "REQUIRES_GATEWAY",
                    "referenceId" to referenceId.take(128),
                    "createdAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(referenceId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun submitWithdrawalRequest(
        user: UserProfile,
        wallet: Wallet,
        minWithdrawalNpr: Long,
        method: String,
        accountLabel: String,
        amountNpr: Double,
    ): Result<Unit> {
        val docRef = db.collection("withdrawals").document()
        return try {
            val uid = requireUserId()
            require(amountNpr >= minWithdrawalNpr.toDouble()) {
                "Minimum withdrawal is NPR $minWithdrawalNpr."
            }
            val validationError = validatePayoutAccount(method, accountLabel)
            if (validationError != null) {
                return Result.failure(IllegalArgumentException(validationError))
            }
            if (amountNpr > wallet.availableNpr) {
                return Result.failure(IllegalStateException("Amount exceeds available verified balance (NPR ${wallet.availableNpr})."))
            }
            docRef.set(
                mapOf(
                    "userId" to uid,
                    "username" to user.username.take(40),
                    "method" to method,
                    "accountLabel" to accountLabel.trim().take(120),
                    "amountNpr" to amountNpr,
                    "currency" to "NPR",
                    "status" to "PENDING_REVIEW",
                    "adminNote" to "",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            db.collection("transactions").document().set(
                mapOf(
                    "userId" to uid,
                    "type" to "WITHDRAWAL_REQUEST",
                    "amountNpr" to amountNpr,
                    "coins" to 0L,
                    "currency" to "NPR",
                    "title" to "Withdrawal via $method",
                    "subtitle" to "Pending admin & gateway confirmation — never auto-paid",
                    "status" to "PENDING_REVIEW",
                    "referenceId" to docRef.id,
                    "createdAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    // --- Monetization & Verification Applications ---
    fun observeMyMonetizationApps(uid: String): Flow<List<MonetizationApplication>> = flow {
        emitAll(
            db.collection("monetization_applications")
                .whereEqualTo("userId", uid)
                .limit(20)
                .snapshots()
                .map { snap ->
                    snap.toObjects(MonetizationApplication::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                }
                .logAndRethrow(uid, OperationType.LIST, "monetization_applications")
        )
    }

    suspend fun applyMonetization(
        user: UserProfile,
        identityNote: String,
        paymentMethod: String,
        settings: PlatformSettings,
        isAdmin: Boolean,
    ): Result<Unit> {
        val docRef = db.collection("monetization_applications").document()
        return try {
            val uid = requireUserId()
            val meetsThresholds = user.followersCount >= settings.minFollowers && user.totalViews >= settings.minViews
            if (!isAdmin && !user.monetized && !meetsThresholds) {
                return Result.failure(
                    IllegalStateException(
                        "Monetization unlocks at ${settings.minFollowers} followers & ${settings.minViews} views (you have ${user.followersCount} followers & ${user.totalViews} views)."
                    )
                )
            }
            require(identityNote.trim().length >= 2) { "Provide identity verification note." }
            docRef.set(
                mapOf(
                    "userId" to uid,
                    "username" to user.username.take(40),
                    "displayName" to user.displayName.take(60),
                    "followersAtApply" to user.followersCount,
                    "viewsAtApply" to user.totalViews,
                    "guidelinesAccepted" to true,
                    "identityNote" to identityNote.trim().take(200),
                    "paymentMethod" to paymentMethod.take(40),
                    "status" to "PENDING",
                    "adminNote" to "",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    fun observeMyVerificationApps(uid: String): Flow<List<VerificationApplication>> = flow {
        emitAll(
            db.collection("verification_applications")
                .whereEqualTo("userId", uid)
                .limit(20)
                .snapshots()
                .map { snap ->
                    snap.toObjects(VerificationApplication::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                }
                .logAndRethrow(uid, OperationType.LIST, "verification_applications")
        )
    }

    suspend fun applyVerification(user: UserProfile, category: String, reason: String, portfolioUrl: String): Result<Unit> {
        val docRef = db.collection("verification_applications").document()
        return try {
            val uid = requireUserId()
            require(reason.trim().length >= 5) { "Explain why your account should be verified." }
            docRef.set(
                mapOf(
                    "userId" to uid,
                    "username" to user.username.take(40),
                    "displayName" to user.displayName.take(60),
                    "category" to category.take(40),
                    "reason" to reason.trim().take(400),
                    "portfolioUrl" to portfolioUrl.trim().take(300),
                    "status" to "PENDING",
                    "adminNote" to "",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    // --- Music Library & Gifts & Ads ---
    fun observeMusicTracks(uid: String): Flow<List<MusicTrack>> = flow {
        emitAll(
            db.collection("music_tracks")
                .whereIn("licenseType", listOf("LICENSED", "ORIGINAL_SOUND", "ROYALTY_FREE"))
                .limit(60)
                .snapshots()
                .map { it.toObjects(MusicTrack::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .logAndRethrow(uid, OperationType.LIST, "music_tracks")
        )
    }

    fun observeGifts(uid: String): Flow<List<GiftItem>> = flow {
        emitAll(
            db.collection("gifts")
                .whereEqualTo("active", true)
                .limit(50)
                .snapshots()
                .map { snap ->
                    snap.toObjects(GiftItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.coinCost }
                }
                .logAndRethrow(uid, OperationType.LIST, "gifts")
        )
    }

    fun observeAds(uid: String): Flow<List<AdSlot>> = flow {
        emitAll(
            db.collection("ads")
                .whereEqualTo("active", true)
                .limit(20)
                .snapshots()
                .map { it.toObjects(AdSlot::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .logAndRethrow(uid, OperationType.LIST, "ads")
        )
    }

    suspend fun createOriginalSound(uid: String, title: String, artist: String, language: String): Result<Unit> {
        val docRef = db.collection("music_tracks").document()
        return try {
            check(requireUserId() == uid)
            docRef.set(
                mapOf(
                    "title" to title.trim().take(100),
                    "artist" to artist.trim().take(80),
                    "language" to language.take(30),
                    "category" to "Original",
                    "durationSec" to 30L,
                    "licenseType" to "ORIGINAL_SOUND",
                    "territories" to "Global",
                    "playsCount" to 0L,
                    "trending" to false,
                    "newRelease" to true,
                    "accentColorHex" to "#FF1E6E",
                    "createdBy" to uid,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    // --- Direct Messages ---
    fun observeConversations(uid: String): Flow<List<Conversation>> = flow {
        emitAll(
            db.collection("conversations")
                .whereArrayContains("participantUids", uid)
                .limit(40)
                .snapshots()
                .map { snap ->
                    snap.toObjects(Conversation::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt?.toDate()?.time ?: 0L }
                }
                .logAndRethrow(uid, OperationType.LIST, "conversations")
        )
    }

    fun observeMessages(convId: String, uid: String): Flow<List<DirectMessage>> = flow {
        emitAll(
            db.collection("conversations").document(convId).collection("messages")
                .whereArrayContains("participantUids", uid)
                .limit(100)
                .snapshots()
                .map { snap ->
                    snap.toObjects(DirectMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.createdAt?.toDate()?.time ?: 0L }
                }
                .logAndRethrow(uid, OperationType.LIST, "conversations/$convId/messages")
        )
    }

    suspend fun sendDirectMessage(me: UserProfile, otherUid: String, otherName: String, text: String): Result<String> {
        val sorted = listOf(me.userId, otherUid).sorted()
        val convId = "${sorted[0]}_${sorted[1]}"
        val convRef = db.collection("conversations").document(convId)
        val msgRef = convRef.collection("messages").document()
        return try {
            requireUserId()
            val clean = text.trim().take(600)
            require(clean.isNotEmpty()) { "Message cannot be empty." }
            val existing = convRef.get().await()
            if (!existing.exists()) {
                convRef.set(
                    mapOf(
                        "participantUids" to sorted,
                        "participantNames" to mapOf(me.userId to me.displayName, otherUid to otherName),
                        "lastMessage" to clean.take(400),
                        "lastSenderId" to me.userId,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            } else {
                convRef.update(
                    mapOf(
                        "lastMessage" to clean.take(400),
                        "lastSenderId" to me.userId,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }
            msgRef.set(
                mapOf(
                    "participantUids" to sorted,
                    "senderId" to me.userId,
                    "senderUsername" to me.username.take(40),
                    "text" to clean,
                    "createdAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(convId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, msgRef.path)
            Result.failure(e)
        }
    }

    // --- Admin Operations (Enforced server-side by firestore.rules) ---
    fun observeAllReportsForAdmin(uid: String): Flow<List<ReportItem>> = flow {
        emitAll(
            db.collection("reports").limit(60).snapshots()
                .map { snap -> snap.toObjects(ReportItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE).sortedByDescending { it.createdAt?.toDate()?.time ?: 0L } }
                .logAndRethrow(uid, OperationType.LIST, "reports")
        )
    }

    fun observeAllWithdrawalsForAdmin(uid: String): Flow<List<WithdrawalRequest>> = flow {
        emitAll(
            db.collection("withdrawals").limit(60).snapshots()
                .map { snap -> snap.toObjects(WithdrawalRequest::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE).sortedByDescending { it.createdAt?.toDate()?.time ?: 0L } }
                .logAndRethrow(uid, OperationType.LIST, "withdrawals")
        )
    }

    fun observeAllMonetizationForAdmin(uid: String): Flow<List<MonetizationApplication>> = flow {
        emitAll(
            db.collection("monetization_applications").limit(60).snapshots()
                .map { snap -> snap.toObjects(MonetizationApplication::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE).sortedByDescending { it.createdAt?.toDate()?.time ?: 0L } }
                .logAndRethrow(uid, OperationType.LIST, "monetization_applications")
        )
    }

    fun observeAllVerificationForAdmin(uid: String): Flow<List<VerificationApplication>> = flow {
        emitAll(
            db.collection("verification_applications").limit(60).snapshots()
                .map { snap -> snap.toObjects(VerificationApplication::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE).sortedByDescending { it.createdAt?.toDate()?.time ?: 0L } }
                .logAndRethrow(uid, OperationType.LIST, "verification_applications")
        )
    }

    fun observeAllPostsForAdmin(uid: String): Flow<List<Post>> = flow {
        emitAll(
            db.collection("posts").limit(80).snapshots()
                .map { snap -> snap.toObjects(Post::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE).sortedByDescending { it.createdAt?.toDate()?.time ?: 0L } }
                .logAndRethrow(uid, OperationType.LIST, "posts")
        )
    }

    fun observeAllUsersForAdmin(uid: String): Flow<List<UserProfile>> = flow {
        emitAll(
            db.collection("users").limit(100).snapshots()
                .map { snap -> snap.toObjects(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE).sortedByDescending { it.followersCount } }
                .logAndRethrow(uid, OperationType.LIST, "users")
        )
    }

    suspend fun adminUpdatePlatformSettings(settings: PlatformSettings): Result<Unit> = try {
        requireUserId()
        db.collection("admin_settings").document("platform").set(
            mapOf(
                "minFollowers" to settings.minFollowers.coerceAtLeast(0L),
                "minViews" to settings.minViews.coerceAtLeast(0L),
                "minWithdrawalNpr" to settings.minWithdrawalNpr.coerceIn(100L, 1_000_000L),
                "revenueRatePer1kViewsNpr" to settings.revenueRatePer1kViewsNpr.coerceIn(0.0, 10_000.0),
                "coinPriceNprPer100" to settings.coinPriceNprPer100.coerceIn(10L, 100_000L),
                "platformNote" to settings.platformNote.take(500),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.WRITE, "admin_settings/platform")
        Result.failure(e)
    }

    suspend fun adminUpdateUserFlags(targetUid: String, verified: Boolean? = null, monetized: Boolean? = null, suspended: Boolean? = null): Result<Unit> = try {
        requireUserId()
        val updates = mutableMapOf<String, Any>("updatedAt" to FieldValue.serverTimestamp())
        if (verified != null) updates["verified"] = verified
        if (monetized != null) updates["monetized"] = monetized
        if (suspended != null) updates["suspended"] = suspended
        db.collection("users").document(targetUid).update(updates).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "users/$targetUid")
        Result.failure(e)
    }

    suspend fun adminRemovePost(postId: String, removed: Boolean): Result<Unit> = try {
        requireUserId()
        db.collection("posts").document(postId).update(mapOf("removed" to removed, "updatedAt" to FieldValue.serverTimestamp())).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "posts/$postId")
        Result.failure(e)
    }

    suspend fun adminReviewMonetization(app: MonetizationApplication, status: String, note: String): Result<Unit> = try {
        requireUserId()
        db.collection("monetization_applications").document(app.id).update(
            mapOf("status" to status, "adminNote" to note.take(300), "updatedAt" to FieldValue.serverTimestamp())
        ).await()
        if (status == "APPROVED") {
            adminUpdateUserFlags(app.userId, monetized = true)
        }
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "monetization_applications/${app.id}")
        Result.failure(e)
    }

    suspend fun adminReviewVerification(app: VerificationApplication, status: String, note: String): Result<Unit> = try {
        requireUserId()
        db.collection("verification_applications").document(app.id).update(
            mapOf("status" to status, "adminNote" to note.take(300), "updatedAt" to FieldValue.serverTimestamp())
        ).await()
        if (status == "APPROVED") {
            adminUpdateUserFlags(app.userId, verified = true)
        }
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "verification_applications/${app.id}")
        Result.failure(e)
    }

    suspend fun adminReviewWithdrawal(req: WithdrawalRequest, status: String, note: String): Result<Unit> = try {
        requireUserId()
        db.collection("withdrawals").document(req.id).update(
            mapOf("status" to status, "adminNote" to note.take(300), "updatedAt" to FieldValue.serverTimestamp())
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "withdrawals/${req.id}")
        Result.failure(e)
    }

    suspend fun adminResolveReport(report: ReportItem, status: String, note: String): Result<Unit> = try {
        requireUserId()
        db.collection("reports").document(report.id).update(
            mapOf("status" to status, "adminNote" to note.take(300), "updatedAt" to FieldValue.serverTimestamp())
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "reports/${report.id}")
        Result.failure(e)
    }

    suspend fun adminSeedGiftCatalogIfEmpty(): Result<Unit> = try {
        requireUserId()
        val snap = db.collection("gifts").limit(1).get().await()
        if (snap.isEmpty) {
            val defaults = listOf(
                Triple("Namaste", "Nepal Classics", 5L) to "#FF8A65",
                Triple("Momo Plate", "Nepal Classics", 15L) to "#FFB74D",
                Triple("Prayer Flags", "Nepal Classics", 30L) to "#4FC3F7",
                Triple("Mt. Everest", "Nepal Classics", 150L) to "#64B5F6",
                Triple("Pink Rose", "Global", 10L) to "#FF4D8D",
                Triple("Heart Burst", "Global", 25L) to "#FF1E6E",
                Triple("Spotlight", "Global", 80L) to "#FFD54F",
                Triple("Ytok Crown", "Premium", 250L) to "#AB47BC",
            )
            defaults.forEach { (meta, color) ->
                db.collection("gifts").document().set(
                    mapOf(
                        "name" to meta.first,
                        "category" to meta.second,
                        "coinCost" to meta.third,
                        "iconKey" to meta.first.lowercase().replace(" ", "_"),
                        "colorHex" to color,
                        "active" to true,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }
        }
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "gifts")
        Result.failure(e)
    }

    suspend fun adminSeedMusicCatalogIfEmpty(): Result<Unit> = try {
        requireUserId()
        val snap = db.collection("music_tracks").limit(1).get().await()
        if (snap.isEmpty) {
            val tracks = listOf(
                mapOf("title" to "Kathmandu Lo-Fi Breeze", "artist" to "Ytok Audio Lab", "language" to "Nepali", "category" to "Trending", "durationSec" to 30L, "licenseType" to "ROYALTY_FREE", "territories" to "Global", "playsCount" to 0L, "trending" to true, "newRelease" to true, "accentColorHex" to "#FF1E6E"),
                mapOf("title" to "Himalayan Echoes (Flute)", "artist" to "Ytok Studio Collective", "language" to "Nepali", "category" to "Folk", "durationSec" to 45L, "licenseType" to "LICENSED", "territories" to "Nepal, Global", "playsCount" to 0L, "trending" to true, "newRelease" to false, "accentColorHex" to "#22D3EE"),
                mapOf("title" to "Mumbai Midnight Beat", "artist" to "Ytok Audio Lab", "language" to "Hindi", "category" to "Dance", "durationSec" to 30L, "licenseType" to "ROYALTY_FREE", "territories" to "India, Nepal, Global", "playsCount" to 0L, "trending" to true, "newRelease" to true, "accentColorHex" to "#F59E0B"),
                mapOf("title" to "Neon City Pulse", "artist" to "Ytok Originals", "language" to "English", "category" to "Electronic", "durationSec" to 30L, "licenseType" to "ROYALTY_FREE", "territories" to "Global", "playsCount" to 0L, "trending" to false, "newRelease" to true, "accentColorHex" to "#A855F7"),
                mapOf("title" to "Global Sunset Groove", "artist" to "Ytok Studio Collective", "language" to "International", "category" to "Chill", "durationSec" to 40L, "licenseType" to "LICENSED", "territories" to "Global", "playsCount" to 0L, "trending" to false, "newRelease" to false, "accentColorHex" to "#10B981"),
            )
            tracks.forEach { t ->
                db.collection("music_tracks").document().set(
                    t + mapOf(
                        "createdBy" to requireUserId(),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }
        }
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "music_tracks")
        Result.failure(e)
    }

    suspend fun adminAddMusicTrack(title: String, artist: String, language: String, licenseType: String, territories: String): Result<Unit> = try {
        val uid = requireUserId()
        db.collection("music_tracks").document().set(
            mapOf(
                "title" to title.trim().take(100),
                "artist" to artist.trim().take(80),
                "language" to language.take(30),
                "category" to "Catalog",
                "durationSec" to 30L,
                "licenseType" to licenseType,
                "territories" to territories.trim().take(80).ifBlank { "Global" },
                "playsCount" to 0L,
                "trending" to true,
                "newRelease" to true,
                "accentColorHex" to "#FF1E6E",
                "createdBy" to uid,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "music_tracks")
        Result.failure(e)
    }

    suspend fun adminAddGift(name: String, category: String, coinCost: Long): Result<Unit> = try {
        requireUserId()
        db.collection("gifts").document().set(
            mapOf(
                "name" to name.trim().take(50),
                "category" to category.take(40),
                "coinCost" to coinCost.coerceIn(1L, 1_000_000L),
                "iconKey" to name.lowercase().replace(" ", "_").take(40),
                "colorHex" to "#FF1E6E",
                "active" to true,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "gifts")
        Result.failure(e)
    }

    suspend fun adminAddAdSlot(title: String, sponsor: String, ctaLabel: String, region: String): Result<Unit> = try {
        requireUserId()
        db.collection("ads").document().set(
            mapOf(
                "title" to title.trim().take(100),
                "sponsor" to sponsor.trim().take(80),
                "ctaLabel" to ctaLabel.trim().take(40).ifBlank { "Explore" },
                "region" to region.ifBlank { "Global" },
                "active" to true,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "ads")
        Result.failure(e)
    }

    suspend fun adminDeleteMusicTrack(trackId: String): Result<Unit> = try {
        requireUserId()
        db.collection("music_tracks").document(trackId).delete().await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.DELETE, "music_tracks/$trackId")
        Result.failure(e)
    }

    suspend fun adminDeleteGift(giftId: String): Result<Unit> = try {
        requireUserId()
        db.collection("gifts").document(giftId).delete().await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.DELETE, "gifts/$giftId")
        Result.failure(e)
    }

    suspend fun adminDeleteAdSlot(adId: String): Result<Unit> = try {
        requireUserId()
        db.collection("ads").document(adId).delete().await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.DELETE, "ads/$adId")
        Result.failure(e)
    }

    suspend fun adminCreditWallet(targetUid: String, addNpr: Double, addCoins: Long, reason: String): Result<Unit> = try {
        requireUserId()
        val ref = db.collection("wallets").document(targetUid)
        val snap = ref.get().await()
        val avail = (snap.getDouble("availableNpr") ?: 0.0) + addNpr
        val total = (snap.getDouble("totalEarningsNpr") ?: 0.0) + addNpr
        val videoEarn = (snap.getDouble("videoEarningsNpr") ?: 0.0) + addNpr
        val coins = (snap.getLong("coinBalance") ?: 0L) + addCoins
        ref.update(
            mapOf(
                "availableNpr" to avail.coerceAtLeast(0.0),
                "totalEarningsNpr" to total.coerceAtLeast(0.0),
                "videoEarningsNpr" to videoEarn.coerceAtLeast(0.0),
                "coinBalance" to coins.coerceAtLeast(0L),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
        ).await()
        db.collection("transactions").document().set(
            mapOf(
                "userId" to targetUid,
                "type" to "ADMIN_ADJUSTMENT",
                "amountNpr" to addNpr.coerceAtLeast(0.0),
                "coins" to addCoins,
                "currency" to "NPR",
                "title" to reason.ifBlank { "Admin adjustment" }.take(120),
                "subtitle" to "Processed by Ytok Admin",
                "status" to "COMPLETED",
                "referenceId" to requireUserId(),
                "createdAt" to FieldValue.serverTimestamp(),
            )
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "wallets/$targetUid")
        Result.failure(e)
    }
}
