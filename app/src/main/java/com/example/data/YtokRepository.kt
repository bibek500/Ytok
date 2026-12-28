package com.example.data

import android.util.Log
import com.example.core.OperationType
import com.example.core.generateYtokId
import com.example.core.handleFirestoreError
import com.example.model.Comment
import com.example.model.DraftPost
import com.example.model.NotificationItem
import com.example.model.Post
import com.example.model.ReportItem
import com.example.model.SavedRef
import com.example.model.UserPrivateInfo
import com.example.model.UserProfile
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
import java.util.Locale

class YtokRepository(
    internal val db: FirebaseFirestore,
) {
    private val auth get() = Firebase.auth

    internal fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Please sign in before accessing Ytok.")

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

    // --- Bootstrap User Profile & Private Info ---
    suspend fun ensureUserInitialized(
        uid: String,
        displayName: String?,
        email: String?,
        phoneNumber: String?,
        photoUrl: String?,
        defaultCountry: String,
        defaultLanguage: String,
    ): Result<UserProfile> {
        val userRef = db.collection("users").document(uid)
        val privateRef = userRef.collection("private").document("info")
        val walletRef = db.collection("wallets").document(uid)
        return try {
            val snap = userRef.get().await()
            val profile = if (!snap.exists()) {
                val safeDisplay = displayName?.takeIf { it.isNotBlank() }?.take(60)
                    ?: if (!phoneNumber.isNullOrBlank()) "Ytok Nepal Creator" else "Ytok Creator"
                val baseUsername = (email?.substringBefore("@") ?: if (!phoneNumber.isNullOrBlank()) "ytok" else safeDisplay)
                    .lowercase(Locale.ROOT)
                    .filter { it.isLetterOrDigit() || it == '_' }
                    .take(20)
                    .ifBlank { "creator" }
                val uniqueUsername = "${baseUsername}_${uid.takeLast(5).lowercase(Locale.ROOT)}"
                    .take(36)
                val payload = mapOf(
                    "userId" to uid,
                    "username" to uniqueUsername,
                    "displayName" to safeDisplay,
                    "ytokId" to generateYtokId(uid),
                    "bio" to "Creating on Ytok",
                    "avatarUrl" to (photoUrl ?: ""),
                    "country" to defaultCountry,
                    "language" to defaultLanguage,
                    "privateAccount" to false,
                    "verified" to false,
                    "monetized" to false,
                    "suspended" to false,
                    "followersCount" to 0L,
                    "followingCount" to 0L,
                    "likesCount" to 0L,
                    "totalViews" to 0L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                userRef.set(payload).await()
                privateRef.set(
                    mapOf(
                        "userId" to uid,
                        "email" to (email ?: ""),
                        "phone" to (phoneNumber ?: ""),
                        "timezone" to "Asia/Kathmandu",
                        "themeMode" to "DARK",
                        "notifyLikes" to true,
                        "notifyComments" to true,
                        "notifyFollowers" to true,
                        "notifyLive" to true,
                        "notifyGifts" to true,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
                userRef.get().await()
                    .toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    ?: UserProfile(id = uid, userId = uid, username = uniqueUsername, displayName = safeDisplay)
            } else {
                snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    ?: UserProfile(id = uid, userId = uid)
            }

            // Initialize zeroed wallet if absent
            if (!walletRef.get().await().exists()) {
                walletRef.set(
                    mapOf(
                        "userId" to uid,
                        "currency" to "NPR",
                        "availableNpr" to 0.0,
                        "pendingNpr" to 0.0,
                        "totalEarningsNpr" to 0.0,
                        "videoEarningsNpr" to 0.0,
                        "giftEarningsNpr" to 0.0,
                        "rewardEarningsNpr" to 0.0,
                        "coinBalance" to 0L,
                        "totalGiftsSentCoins" to 0L,
                        "totalGiftsReceivedCoins" to 0L,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }
            Result.success(profile)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, userRef.path)
            Result.failure(e)
        }
    }

    fun observeUserProfile(uid: String): Flow<UserProfile?> = flow {
        emitAll(
            db.collection("users").document(uid)
                .snapshots()
                .map { it.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .logAndRethrow(uid, OperationType.GET, "users/$uid")
        )
    }

    fun observePrivateInfo(uid: String): Flow<UserPrivateInfo?> = flow {
        emitAll(
            db.collection("users").document(uid).collection("private").document("info")
                .snapshots()
                .map { it.toObject(UserPrivateInfo::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .logAndRethrow(uid, OperationType.GET, "users/$uid/private/info")
        )
    }

    fun observeDiscoverUsers(currentUid: String): Flow<List<UserProfile>> = flow {
        emitAll(
            db.collection("users")
                .whereEqualTo("suspended", false)
                .limit(50)
                .snapshots()
                .map { snap -> snap.toObjects(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .logAndRethrow(currentUid, OperationType.LIST, "users")
        )
    }

    suspend fun updateUserProfile(
        uid: String,
        displayName: String,
        username: String,
        bio: String,
        avatarUrl: String,
        country: String,
        language: String,
        privateAccount: Boolean,
    ): Result<Unit> {
        val path = "users/$uid"
        return try {
            check(requireUserId() == uid) { "Account changed; refusing write." }
            val cleanUsername = username.trim().lowercase(Locale.ROOT)
                .filter { it.isLetterOrDigit() || it == '_' || it == '.' }
                .take(40)
            require(cleanUsername.length >= 2) { "Username must be at least 2 characters." }
            val cleanDisplay = displayName.trim().take(60)
            require(cleanDisplay.isNotEmpty()) { "Display name is required." }

            db.collection("users").document(uid).update(
                mapOf(
                    "displayName" to cleanDisplay,
                    "username" to cleanUsername,
                    "bio" to bio.trim().take(250),
                    "avatarUrl" to avatarUrl.trim().take(600),
                    "country" to country.take(40),
                    "language" to language.take(16),
                    "privateAccount" to privateAccount,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updatePrivateSettings(
        uid: String,
        phone: String,
        timezone: String,
        themeMode: String,
        notifyLikes: Boolean,
        notifyComments: Boolean,
        notifyFollowers: Boolean,
        notifyLive: Boolean,
        notifyGifts: Boolean,
    ): Result<Unit> {
        val path = "users/$uid/private/info"
        return try {
            check(requireUserId() == uid) { "Account changed." }
            val docRef = db.collection("users").document(uid).collection("private").document("info")
            val payload = mapOf(
                "userId" to uid,
                "phone" to phone.trim().take(32),
                "timezone" to timezone.take(64),
                "themeMode" to themeMode,
                "notifyLikes" to notifyLikes,
                "notifyComments" to notifyComments,
                "notifyFollowers" to notifyFollowers,
                "notifyLive" to notifyLive,
                "notifyGifts" to notifyGifts,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            docRef.set(payload, com.google.firebase.firestore.SetOptions.merge()).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- Public Posts Feed ---
    fun observePublicFeed(currentUid: String): Flow<List<Post>> = flow {
        emitAll(
            db.collection("posts")
                .whereEqualTo("removed", false)
                .whereEqualTo("visibility", "PUBLIC")
                .limit(60)
                .snapshots()
                .map { snap ->
                    snap.toObjects(Post::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                }
                .logAndRethrow(currentUid, OperationType.LIST, "posts")
        )
    }

    fun observeUserPosts(authorId: String, currentUid: String): Flow<List<Post>> = flow {
        emitAll(
            db.collection("posts")
                .whereEqualTo("authorId", authorId)
                .limit(60)
                .snapshots()
                .map { snap ->
                    snap.toObjects(Post::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .filter { !it.removed }
                        .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                }
                .logAndRethrow(currentUid, OperationType.LIST, "posts")
        )
    }

    suspend fun publishPost(
        author: UserProfile,
        postType: String,
        mediaUri: String,
        mediaUris: List<String>,
        coverColorHex: String,
        caption: String,
        hashtags: List<String>,
        musicId: String,
        musicTitle: String,
        musicArtist: String,
        filterName: String,
        durationSec: Long,
        visibility: String = "PUBLIC",
    ): Result<String> {
        val docRef = db.collection("posts").document()
        return try {
            val uid = requireUserId()
            check(uid == author.userId)
            val payload = mapOf(
                "authorId" to uid,
                "authorUsername" to author.username.take(40),
                "authorDisplayName" to author.displayName.take(60),
                "authorAvatarUrl" to author.avatarUrl.take(600),
                "authorVerified" to author.verified,
                "postType" to postType,
                "mediaUri" to mediaUri.take(800),
                "mediaUris" to mediaUris.take(10),
                "coverColorHex" to coverColorHex.take(16),
                "caption" to caption.trim().take(500),
                "hashtags" to hashtags.take(10),
                "musicId" to musicId.take(128),
                "musicTitle" to musicTitle.ifBlank { "Original Sound" }.take(120),
                "musicArtist" to musicArtist.ifBlank { author.displayName }.take(100),
                "filterName" to filterName.take(40),
                "durationSec" to durationSec.coerceIn(0L, 300L),
                "country" to author.country.take(40),
                "language" to author.language.take(16),
                "visibility" to visibility,
                "likesCount" to 0L,
                "dislikesCount" to 0L,
                "commentsCount" to 0L,
                "sharesCount" to 0L,
                "viewsCount" to 0L,
                "savesCount" to 0L,
                "removed" to false,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun deletePost(postId: String): Result<Unit> {
        val path = "posts/$postId"
        return try {
            requireUserId()
            db.collection("posts").document(postId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Drafts ---
    fun observeDrafts(uid: String): Flow<List<DraftPost>> = flow {
        emitAll(
            db.collection("users").document(uid).collection("drafts")
                .snapshots()
                .map { snap ->
                    snap.toObjects(DraftPost::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt?.toDate()?.time ?: 0L }
                }
                .logAndRethrow(uid, OperationType.LIST, "users/$uid/drafts")
        )
    }

    suspend fun saveDraft(
        uid: String,
        postType: String,
        mediaUri: String,
        coverColorHex: String,
        caption: String,
        hashtags: List<String>,
        musicTitle: String,
        musicArtist: String,
        filterName: String,
        durationSec: Long,
    ): Result<Unit> {
        val docRef = db.collection("users").document(uid).collection("drafts").document()
        return try {
            check(requireUserId() == uid)
            docRef.set(
                mapOf(
                    "postType" to postType,
                    "mediaUri" to mediaUri.take(800),
                    "coverColorHex" to coverColorHex.take(16),
                    "caption" to caption.trim().take(500),
                    "hashtags" to hashtags.take(10),
                    "musicTitle" to musicTitle.take(120),
                    "musicArtist" to musicArtist.take(100),
                    "filterName" to filterName.take(40),
                    "durationSec" to durationSec.coerceIn(5L, 180L),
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

    suspend fun deleteDraft(uid: String, draftId: String): Result<Unit> {
        val path = "users/$uid/drafts/$draftId"
        return try {
            check(requireUserId() == uid)
            db.collection("users").document(uid).collection("drafts").document(draftId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Reactions (Like / Dislike), Save, Share, View ---
    suspend fun reactToPost(post: Post, actor: UserProfile, kind: String): Result<String?> {
        val postRef = db.collection("posts").document(post.id)
        val reactionRef = postRef.collection("reactions").document(actor.userId)
        return try {
            val uid = requireUserId()
            check(uid == actor.userId)
            val existing = reactionRef.get().await()
            val prevKind = existing.getString("kind")

            var likeDelta = 0L
            var dislikeDelta = 0L
            val newKind: String?
            if (prevKind == kind) {
                reactionRef.delete().await()
                if (kind == "LIKE") likeDelta = -1L else dislikeDelta = -1L
                newKind = null
            } else {
                reactionRef.set(
                    mapOf(
                        "userId" to uid,
                        "kind" to kind,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
                if (kind == "LIKE") {
                    likeDelta = 1L
                    if (prevKind == "DISLIKE") dislikeDelta = -1L
                } else {
                    dislikeDelta = 1L
                    if (prevKind == "LIKE") likeDelta = -1L
                }
                newKind = kind
            }

            val nextLikes = (post.likesCount + likeDelta).coerceAtLeast(0L)
            val nextDislikes = (post.dislikesCount + dislikeDelta).coerceAtLeast(0L)
            postRef.update(
                mapOf(
                    "likesCount" to nextLikes,
                    "dislikesCount" to nextDislikes,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()

            if (likeDelta != 0L && post.authorId != uid) {
                if (likeDelta > 0L) {
                    pushNotification(
                        targetUid = post.authorId,
                        actor = actor,
                        type = "LIKE",
                        title = "New like",
                        body = "@${actor.username} liked your post",
                        targetId = post.id,
                    )
                }
            }
            Result.success(newKind)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, postRef.path)
            Result.failure(e)
        }
    }

    suspend fun incrementShare(post: Post): Result<Unit> = try {
        requireUserId()
        db.collection("posts").document(post.id).update(
            mapOf(
                "sharesCount" to (post.sharesCount + 1L),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "posts/${post.id}")
        Result.failure(e)
    }

    suspend fun toggleSavePost(uid: String, post: Post, currentlySaved: Boolean): Result<Boolean> {
        val saveRef = db.collection("users").document(uid).collection("saved").document(post.id)
        val postRef = db.collection("posts").document(post.id)
        return try {
            check(requireUserId() == uid)
            if (currentlySaved) {
                saveRef.delete().await()
                postRef.update(
                    mapOf("savesCount" to (post.savesCount - 1L).coerceAtLeast(0L), "updatedAt" to FieldValue.serverTimestamp())
                ).await()
                Result.success(false)
            } else {
                saveRef.set(
                    mapOf(
                        "targetId" to post.id,
                        "label" to post.caption.take(80),
                        "createdAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
                postRef.update(
                    mapOf("savesCount" to (post.savesCount + 1L), "updatedAt" to FieldValue.serverTimestamp())
                ).await()
                Result.success(true)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, saveRef.path)
            Result.failure(e)
        }
    }

    fun observeSavedRefs(uid: String): Flow<List<SavedRef>> = flow {
        emitAll(
            db.collection("users").document(uid).collection("saved")
                .snapshots()
                .map { it.toObjects(SavedRef::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .logAndRethrow(uid, OperationType.LIST, "users/$uid/saved")
        )
    }

    // --- Comments ---
    fun observeComments(postId: String, currentUid: String): Flow<List<Comment>> = flow {
        emitAll(
            db.collection("posts").document(postId).collection("comments")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(100)
                .snapshots()
                .map { it.toObjects(Comment::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .logAndRethrow(currentUid, OperationType.LIST, "posts/$postId/comments")
        )
    }

    suspend fun addComment(post: Post, actor: UserProfile, text: String): Result<Unit> {
        val commentRef = db.collection("posts").document(post.id).collection("comments").document()
        return try {
            val uid = requireUserId()
            val clean = text.trim().take(400)
            require(clean.isNotEmpty()) { "Comment cannot be empty." }
            commentRef.set(
                mapOf(
                    "authorId" to uid,
                    "authorUsername" to actor.username.take(40),
                    "authorVerified" to actor.verified,
                    "text" to clean,
                    "createdAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            db.collection("posts").document(post.id).update(
                mapOf("commentsCount" to (post.commentsCount + 1L), "updatedAt" to FieldValue.serverTimestamp())
            ).await()
            if (post.authorId != uid) {
                pushNotification(
                    targetUid = post.authorId,
                    actor = actor,
                    type = "COMMENT",
                    title = "New comment",
                    body = "@${actor.username}: ${clean.take(80)}",
                    targetId = post.id,
                )
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, commentRef.path)
            Result.failure(e)
        }
    }

    suspend fun deleteComment(post: Post, commentId: String): Result<Unit> = try {
        requireUserId()
        db.collection("posts").document(post.id).collection("comments").document(commentId).delete().await()
        db.collection("posts").document(post.id).update(
            mapOf("commentsCount" to (post.commentsCount - 1L).coerceAtLeast(0L), "updatedAt" to FieldValue.serverTimestamp())
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.DELETE, "posts/${post.id}/comments/$commentId")
        Result.failure(e)
    }

    // --- Follow Graph & Blocked ---
    fun observeFollowing(uid: String): Flow<List<SavedRef>> = flow {
        emitAll(
            db.collection("users").document(uid).collection("following")
                .snapshots()
                .map { it.toObjects(SavedRef::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .logAndRethrow(uid, OperationType.LIST, "users/$uid/following")
        )
    }

    fun observeFollowers(uid: String): Flow<List<SavedRef>> = flow {
        emitAll(
            db.collection("users").document(uid).collection("followers")
                .snapshots()
                .map { it.toObjects(SavedRef::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .logAndRethrow(uid, OperationType.LIST, "users/$uid/followers")
        )
    }

    fun observeBlocked(uid: String): Flow<List<SavedRef>> = flow {
        emitAll(
            db.collection("users").document(uid).collection("blocked")
                .snapshots()
                .map { it.toObjects(SavedRef::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .logAndRethrow(uid, OperationType.LIST, "users/$uid/blocked")
        )
    }

    suspend fun toggleFollow(
        actor: UserProfile,
        targetUid: String,
        targetUsername: String,
        currentlyFollowing: Boolean,
    ): Result<Boolean> {
        if (actor.userId == targetUid) return Result.success(false)
        val myRef = db.collection("users").document(actor.userId).collection("following").document(targetUid)
        val theirRef = db.collection("users").document(targetUid).collection("followers").document(actor.userId)
        val myProfileRef = db.collection("users").document(actor.userId)
        val theirProfileRef = db.collection("users").document(targetUid)
        return try {
            requireUserId()
            val targetSnap = theirProfileRef.get().await()
            val targetFollowers = targetSnap.getLong("followersCount") ?: 0L
            if (currentlyFollowing) {
                myRef.delete().await()
                theirRef.delete().await()
                myProfileRef.update(
                    mapOf("followingCount" to (actor.followingCount - 1L).coerceAtLeast(0L), "updatedAt" to FieldValue.serverTimestamp())
                ).await()
                theirProfileRef.update(
                    mapOf("followersCount" to (targetFollowers - 1L).coerceAtLeast(0L), "updatedAt" to FieldValue.serverTimestamp())
                ).await()
                Result.success(false)
            } else {
                myRef.set(
                    mapOf("targetId" to targetUid, "label" to targetUsername.take(40), "createdAt" to FieldValue.serverTimestamp())
                ).await()
                theirRef.set(
                    mapOf("targetId" to actor.userId, "label" to actor.username.take(40), "createdAt" to FieldValue.serverTimestamp())
                ).await()
                myProfileRef.update(
                    mapOf("followingCount" to (actor.followingCount + 1L), "updatedAt" to FieldValue.serverTimestamp())
                ).await()
                theirProfileRef.update(
                    mapOf("followersCount" to (targetFollowers + 1L), "updatedAt" to FieldValue.serverTimestamp())
                ).await()
                pushNotification(
                    targetUid = targetUid,
                    actor = actor,
                    type = "FOLLOW",
                    title = "New follower",
                    body = "@${actor.username} started following you",
                    targetId = actor.userId,
                )
                Result.success(true)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, myRef.path)
            Result.failure(e)
        }
    }

    suspend fun toggleBlockUser(uid: String, targetUid: String, targetLabel: String, unblock: Boolean): Result<Unit> {
        val ref = db.collection("users").document(uid).collection("blocked").document(targetUid)
        return try {
            check(requireUserId() == uid)
            if (unblock) {
                ref.delete().await()
            } else {
                ref.set(mapOf("targetId" to targetUid, "label" to targetLabel.take(80), "createdAt" to FieldValue.serverTimestamp())).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, ref.path)
            Result.failure(e)
        }
    }

    // --- Notifications ---
    fun observeNotifications(uid: String): Flow<List<NotificationItem>> = flow {
        emitAll(
            db.collection("users").document(uid).collection("notifications")
                .limit(60)
                .snapshots()
                .map { snap ->
                    snap.toObjects(NotificationItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                }
                .logAndRethrow(uid, OperationType.LIST, "users/$uid/notifications")
        )
    }

    suspend fun pushNotification(
        targetUid: String,
        actor: UserProfile,
        type: String,
        title: String,
        body: String,
        targetId: String = "",
    ) {
        try {
            val ref = db.collection("users").document(targetUid).collection("notifications").document()
            ref.set(
                mapOf(
                    "actorId" to actor.userId,
                    "actorUsername" to actor.username.take(40),
                    "type" to type,
                    "title" to title.take(100),
                    "body" to body.take(300),
                    "targetId" to targetId.take(128),
                    "read" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                )
            ).await()
        } catch (e: Exception) {
            Log.w("YtokNotif", "Skipping notification write: ${e.message}")
        }
    }

    suspend fun markNotificationRead(uid: String, notifId: String): Result<Unit> = try {
        check(requireUserId() == uid)
        db.collection("users").document(uid).collection("notifications").document(notifId)
            .update(mapOf("read" to true))
            .await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "users/$uid/notifications/$notifId")
        Result.failure(e)
    }

    // --- Reports ---
    suspend fun submitReport(targetType: String, targetId: String, reason: String, details: String): Result<Unit> {
        val docRef = db.collection("reports").document()
        return try {
            val uid = requireUserId()
            docRef.set(
                mapOf(
                    "reporterId" to uid,
                    "targetType" to targetType,
                    "targetId" to targetId.take(128),
                    "reason" to reason.trim().take(100),
                    "details" to details.trim().take(400),
                    "status" to "OPEN",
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

    suspend fun deleteAccountData(uid: String): Result<Unit> = try {
        check(requireUserId() == uid)
        db.collection("users").document(uid).collection("private").document("info").delete().await()
        db.collection("users").document(uid).delete().await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.DELETE, "users/$uid")
        Result.failure(e)
    }
}
