package com.example

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.YtokCommerceRepository
import com.example.data.YtokMediaStorageRepository
import com.example.data.YtokPreferences
import com.example.data.YtokRepository
import com.example.model.AdSlot
import com.example.model.Comment
import com.example.model.Conversation
import com.example.model.DirectMessage
import com.example.model.DraftPost
import com.example.model.GiftItem
import com.example.model.LiveComment
import com.example.model.LiveStream
import com.example.model.MonetizationApplication
import com.example.model.MusicTrack
import com.example.model.NotificationItem
import com.example.model.PlatformSettings
import com.example.model.Post
import com.example.model.ReportItem
import com.example.model.SavedRef
import com.example.model.UiState
import com.example.model.UserPrivateInfo
import com.example.model.UserProfile
import com.example.model.VerificationApplication
import com.example.model.Wallet
import com.example.model.WalletTransaction
import com.example.model.WithdrawalRequest
import com.example.payments.CoinCheckoutOutcome
import com.example.payments.NepalPaymentGateway
import com.example.payments.generatePaymentReference
import com.example.payments.initiateSecureGatewayCheckout
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface MediaUploadState {
    data object Idle : MediaUploadState
    data class Uploading(val progress: Float, val label: String) : MediaUploadState
    data class Error(val message: String) : MediaUploadState
}

class YtokViewModel(
    private val repo: YtokRepository,
    private val commerceRepo: YtokCommerceRepository,
    private val storageRepo: YtokMediaStorageRepository,
    private val prefs: YtokPreferences,
    val currentUserId: String,
) : ViewModel() {

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    private val _uploadState = MutableStateFlow<MediaUploadState>(MediaUploadState.Idle)
    val uploadState: StateFlow<MediaUploadState> = _uploadState.asStateFlow()

    private val _latestCheckout = MutableStateFlow<CoinCheckoutOutcome?>(null)
    val latestCheckout: StateFlow<CoinCheckoutOutcome?> = _latestCheckout.asStateFlow()

    private val _isAdmin = MutableStateFlow(false)
    val isAdmin: StateFlow<Boolean> = _isAdmin.asStateFlow()

    private val _profileState = MutableStateFlow<UiState<UserProfile>>(UiState.Loading)
    val profileState: StateFlow<UiState<UserProfile>> = _profileState.asStateFlow()

    // Track local reactions for instant responsive UI feedback
    private val _localReactions = MutableStateFlow<Map<String, String>>(emptyMap())
    val localReactions: StateFlow<Map<String, String>> = _localReactions.asStateFlow()

    val languageCode: StateFlow<String> = prefs.languageFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT), "EN")
    val countryName: StateFlow<String> = prefs.countryFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT), "Nepal")
    val themeMode: StateFlow<String> = prefs.themeModeFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT), "DARK")

    val platformSettings: StateFlow<PlatformSettings> = commerceRepo.observePlatformSettings(currentUserId)
        .unwrapErrorToDefault(PlatformSettings())
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT), PlatformSettings())

    val feedPosts: StateFlow<UiState<List<Post>>> = repo.observePublicFeed(currentUserId)
        .toUiStateFlow("Unable to load video feed")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT), UiState.Loading)

    val myPosts: StateFlow<UiState<List<Post>>> = repo.observeUserPosts(currentUserId, currentUserId)
        .toUiStateFlow("Unable to load your posts")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT), UiState.Loading)

    val drafts: StateFlow<List<DraftPost>> = repo.observeDrafts(currentUserId)
        .unwrapErrorToDefault(emptyList())
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT), emptyList())

    val discoverUsers: StateFlow<List<UserProfile>> = repo.observeDiscoverUsers(currentUserId)
        .unwrapErrorToDefault(emptyList())
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT), emptyList())

    val privateInfo: StateFlow<UserPrivateInfo?> = repo.observePrivateInfo(currentUserId)
        .unwrapErrorToDefault(null)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT), null)

    val savedRefs: StateFlow<List<SavedRef>> = repo.observeSavedRefs(currentUserId)
        .unwrapErrorToDefault(emptyList())
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT), emptyList())

    val followingRefs: StateFlow<List<SavedRef>> = repo.observeFollowing(currentUserId)
        .unwrapErrorToDefault(emptyList())
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT), emptyList())

    val followersRefs: StateFlow<List<SavedRef>> = repo.observeFollowers(currentUserId)
        .unwrapErrorToDefault(emptyList())
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT), emptyList())

    val blockedRefs: StateFlow<List<SavedRef>> = repo.observeBlocked(currentUserId)
        .unwrapErrorToDefault(emptyList())
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT), emptyList())

    val notifications: StateFlow<List<NotificationItem>> = repo.observeNotifications(currentUserId)
        .unwrapErrorToDefault(emptyList())
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT), emptyList())

    val liveStreams: StateFlow<UiState<List<LiveStream>>> = commerceRepo.observeLiveStreams(currentUserId)
        .toUiStateFlow("Unable to load LIVE rooms")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT), UiState.Loading)

    val myLiveHistory: StateFlow<List<LiveStream>> = commerceRepo.observeHostLiveHistory(currentUserId, currentUserId)
        .unwrapErrorToDefault(emptyList())
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT), emptyList())

    val wallet: StateFlow<Wallet> = commerceRepo.observeWallet(currentUserId)
        .unwrapErrorToDefault(Wallet(id = currentUserId, userId = currentUserId))
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT), Wallet(id = currentUserId, userId = currentUserId))

    val myTransactions: StateFlow<List<WalletTransaction>> = commerceRepo.observeMyTransactions(currentUserId)
        .unwrapErrorToDefault(emptyList())
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT), emptyList())

    val myWithdrawals: StateFlow<List<WithdrawalRequest>> = commerceRepo.observeMyWithdrawals(currentUserId)
        .unwrapErrorToDefault(emptyList())
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT), emptyList())

    val myMonetizationApps: StateFlow<List<MonetizationApplication>> = commerceRepo.observeMyMonetizationApps(currentUserId)
        .unwrapErrorToDefault(emptyList())
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT), emptyList())

    val myVerificationApps: StateFlow<List<VerificationApplication>> = commerceRepo.observeMyVerificationApps(currentUserId)
        .unwrapErrorToDefault(emptyList())
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT), emptyList())

    val musicTracks: StateFlow<List<MusicTrack>> = commerceRepo.observeMusicTracks(currentUserId)
        .unwrapErrorToDefault(emptyList())
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT), emptyList())

    val gifts: StateFlow<List<GiftItem>> = commerceRepo.observeGifts(currentUserId)
        .unwrapErrorToDefault(emptyList())
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT), emptyList())

    val ads: StateFlow<List<AdSlot>> = commerceRepo.observeAds(currentUserId)
        .unwrapErrorToDefault(emptyList())
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT), emptyList())

    val conversations: StateFlow<List<Conversation>> = commerceRepo.observeConversations(currentUserId)
        .unwrapErrorToDefault(emptyList())
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT), emptyList())

    // Admin streams (loaded when admin screen opens or isAdmin == true)
    private val _adminReports = MutableStateFlow<List<ReportItem>>(emptyList())
    val adminReports: StateFlow<List<ReportItem>> = _adminReports.asStateFlow()
    private val _adminWithdrawals = MutableStateFlow<List<WithdrawalRequest>>(emptyList())
    val adminWithdrawals: StateFlow<List<WithdrawalRequest>> = _adminWithdrawals.asStateFlow()
    private val _adminMonetizationApps = MutableStateFlow<List<MonetizationApplication>>(emptyList())
    val adminMonetizationApps: StateFlow<List<MonetizationApplication>> = _adminMonetizationApps.asStateFlow()
    private val _adminVerificationApps = MutableStateFlow<List<VerificationApplication>>(emptyList())
    val adminVerificationApps: StateFlow<List<VerificationApplication>> = _adminVerificationApps.asStateFlow()
    private val _adminAllPosts = MutableStateFlow<List<Post>>(emptyList())
    val adminAllPosts: StateFlow<List<Post>> = _adminAllPosts.asStateFlow()
    private val _adminAllUsers = MutableStateFlow<List<UserProfile>>(emptyList())
    val adminAllUsers: StateFlow<List<UserProfile>> = _adminAllUsers.asStateFlow()

    init {
        bootstrapSession()
    }

    private fun bootstrapSession() {
        val fbUser = Firebase.auth.currentUser ?: return
        viewModelScope.launch {
            val initRes = repo.ensureUserInitialized(
                uid = currentUserId,
                displayName = fbUser.displayName,
                email = fbUser.email,
                phoneNumber = fbUser.phoneNumber,
                photoUrl = fbUser.photoUrl?.toString(),
                defaultCountry = countryName.value,
                defaultLanguage = languageCode.value,
            )
            initRes.onFailure {
                _profileState.value = UiState.Error(it.localizedMessage ?: "Failed to initialize profile")
            }

            val admin = commerceRepo.checkIsAdmin(currentUserId, fbUser.email, fbUser.isEmailVerified)
            _isAdmin.value = admin
            if (admin) {
                commerceRepo.adminSeedGiftCatalogIfEmpty()
                commerceRepo.adminSeedMusicCatalogIfEmpty()
                observeAdminData()
            }

            repo.observeUserProfile(currentUserId)
                .toUiStateFlow("Failed to load profile")
                .collect { state ->
                    if (state is UiState.Success) {
                        val profile = state.data
                        if (profile != null) _profileState.value = UiState.Success(profile)
                    } else if (state is UiState.Error) {
                        _profileState.value = state
                    }
                }
        }
    }

    private fun observeAdminData() {
        viewModelScope.launch {
            commerceRepo.observeAllReportsForAdmin(currentUserId).unwrapErrorToDefault(emptyList()).collect { _adminReports.value = it }
        }
        viewModelScope.launch {
            commerceRepo.observeAllWithdrawalsForAdmin(currentUserId).unwrapErrorToDefault(emptyList()).collect { _adminWithdrawals.value = it }
        }
        viewModelScope.launch {
            commerceRepo.observeAllMonetizationForAdmin(currentUserId).unwrapErrorToDefault(emptyList()).collect { _adminMonetizationApps.value = it }
        }
        viewModelScope.launch {
            commerceRepo.observeAllVerificationForAdmin(currentUserId).unwrapErrorToDefault(emptyList()).collect { _adminVerificationApps.value = it }
        }
        viewModelScope.launch {
            commerceRepo.observeAllPostsForAdmin(currentUserId).unwrapErrorToDefault(emptyList()).collect { _adminAllPosts.value = it }
        }
        viewModelScope.launch {
            commerceRepo.observeAllUsersForAdmin(currentUserId).unwrapErrorToDefault(emptyList()).collect { _adminAllUsers.value = it }
        }
    }

    private fun <T> Flow<T>.toUiStateFlow(fallback: String): Flow<UiState<T>> =
        this.map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val fsError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (fsError == null && error is CancellationException) throw error
                emit(UiState.Error((fsError ?: error).message ?: fallback))
            }

    private fun <T> Flow<T>.unwrapErrorToDefault(default: T): Flow<T> =
        this.catch { error ->
            val fsError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsError == null && error is CancellationException) throw error
            emit(default)
        }

    fun clearToast() {
        _toastMessage.value = null
    }

    fun showToast(msg: String) {
        _toastMessage.value = msg
    }

    fun clearUploadError() {
        if (_uploadState.value is MediaUploadState.Error) {
            _uploadState.value = MediaUploadState.Idle
        }
    }

    fun clearLatestCheckout() {
        _latestCheckout.value = null
    }

    private fun currentProfile(): UserProfile? = (profileState.value as? UiState.Success)?.data

    // --- Preference setters ---
    fun setLanguage(code: String) {
        viewModelScope.launch {
            prefs.setLanguage(code)
            currentProfile()?.let { p ->
                repo.updateUserProfile(p.userId, p.displayName, p.username, p.bio, p.avatarUrl, p.country, code, p.privateAccount)
            }
        }
    }

    fun setCountry(country: String) {
        viewModelScope.launch {
            prefs.setCountry(country)
            currentProfile()?.let { p ->
                repo.updateUserProfile(p.userId, p.displayName, p.username, p.bio, p.avatarUrl, country, p.language, p.privateAccount)
            }
        }
    }

    fun setThemeMode(mode: String) {
        viewModelScope.launch { prefs.setThemeMode(mode) }
    }

    // --- Post Interactions ---
    fun reactToPost(post: Post, kind: String) {
        val actor = currentProfile() ?: return
        viewModelScope.launch {
            repo.reactToPost(post, actor, kind)
                .onSuccess { newKind ->
                    val map = _localReactions.value.toMutableMap()
                    if (newKind == null) map.remove(post.id) else map[post.id] = newKind
                    _localReactions.value = map
                }
                .onFailure { showToast(it.localizedMessage ?: "Action failed") }
        }
    }

    fun toggleSavePost(post: Post, currentlySaved: Boolean) {
        viewModelScope.launch {
            repo.toggleSavePost(currentUserId, post, currentlySaved)
                .onSuccess { saved -> showToast(if (saved) "Saved to favorites" else "Removed from saved") }
                .onFailure { showToast(it.localizedMessage ?: "Could not save post") }
        }
    }

    fun recordShare(post: Post) {
        viewModelScope.launch { repo.incrementShare(post) }
    }

    fun observeComments(postId: String): Flow<List<Comment>> =
        repo.observeComments(postId, currentUserId).unwrapErrorToDefault(emptyList())

    fun addComment(post: Post, text: String) {
        val actor = currentProfile() ?: return
        viewModelScope.launch {
            repo.addComment(post, actor, text)
                .onFailure { showToast(it.localizedMessage ?: "Comment failed") }
        }
    }

    fun deleteComment(post: Post, commentId: String) {
        viewModelScope.launch { repo.deleteComment(post, commentId) }
    }

    fun toggleFollow(targetUid: String, targetUsername: String, currentlyFollowing: Boolean) {
        val actor = currentProfile() ?: return
        viewModelScope.launch {
            repo.toggleFollow(actor, targetUid, targetUsername, currentlyFollowing)
                .onSuccess { nowFollowing ->
                    showToast(if (nowFollowing) "Following @$targetUsername" else "Unfollowed @$targetUsername")
                }
                .onFailure { showToast(it.localizedMessage ?: "Follow action failed") }
        }
    }

    fun toggleBlockUser(targetUid: String, targetLabel: String, unblock: Boolean) {
        viewModelScope.launch {
            repo.toggleBlockUser(currentUserId, targetUid, targetLabel, unblock)
                .onSuccess { showToast(if (unblock) "User unblocked" else "User blocked") }
        }
    }

    fun submitReport(targetType: String, targetId: String, reason: String, details: String) {
        viewModelScope.launch {
            repo.submitReport(targetType, targetId, reason, details)
                .onSuccess { showToast("Report submitted to Ytok moderation") }
                .onFailure { showToast(it.localizedMessage ?: "Failed to submit report") }
        }
    }

    // --- Create / Drafts / Delete ---
    fun publishPost(
        context: Context,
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
        visibility: String,
        onSuccess: () -> Unit,
    ) {
        val author = currentProfile() ?: return
        if (_uploadState.value is MediaUploadState.Uploading) return

        viewModelScope.launch {
            var finalMediaUri = mediaUri
            var finalMediaUris = mediaUris

            val needsSlideshowUpload = postType == "SLIDESHOW" && mediaUris.any { it.isNotBlank() && !storageRepo.isRemoteUrl(it) }
            val needsSingleUpload = postType != "SLIDESHOW" && mediaUri.isNotBlank() && !storageRepo.isRemoteUrl(mediaUri)

            if (needsSlideshowUpload) {
                _uploadState.value = MediaUploadState.Uploading(0f, "Uploading slideshow photos to Firebase Storage...")
                val uploadRes = storageRepo.uploadSlideshowMedia(
                    context = context.applicationContext,
                    uid = currentUserId,
                    uriStrings = mediaUris,
                    onProgress = { p ->
                        _uploadState.value = MediaUploadState.Uploading(p, "Uploading slideshow photos (${(p * 100).toInt()}%)")
                    },
                )
                uploadRes.onSuccess { urls ->
                    finalMediaUris = urls
                    finalMediaUri = urls.firstOrNull().orEmpty()
                }.onFailure { err ->
                    val msg = err.localizedMessage ?: "Failed to upload slideshow photos."
                    _uploadState.value = MediaUploadState.Error(msg)
                    showToast(msg)
                    return@launch
                }
            } else if (needsSingleUpload) {
                val noun = if (postType == "VIDEO") "video" else "photo"
                _uploadState.value = MediaUploadState.Uploading(0f, "Uploading $noun to Firebase Storage...")
                val uploadRes = storageRepo.uploadPostMedia(
                    context = context.applicationContext,
                    uid = currentUserId,
                    uriString = mediaUri,
                    postType = postType,
                    onProgress = { p ->
                        _uploadState.value = MediaUploadState.Uploading(p, "Uploading $noun (${(p * 100).toInt()}%)")
                    },
                )
                uploadRes.onSuccess { url ->
                    finalMediaUri = url
                    finalMediaUris = emptyList()
                }.onFailure { err ->
                    val msg = err.localizedMessage ?: "Failed to upload $noun."
                    _uploadState.value = MediaUploadState.Error(msg)
                    showToast(msg)
                    return@launch
                }
            }

            _uploadState.value = MediaUploadState.Uploading(1f, "Publishing post...")
            repo.publishPost(
                author, postType, finalMediaUri, finalMediaUris, coverColorHex, caption, hashtags,
                musicId, musicTitle, musicArtist, filterName, durationSec, visibility,
            ).onSuccess {
                _uploadState.value = MediaUploadState.Idle
                showToast("Published to Ytok!")
                onSuccess()
            }.onFailure {
                val msg = it.localizedMessage ?: "Publish failed"
                _uploadState.value = MediaUploadState.Error(msg)
                showToast(msg)
            }
        }
    }

    fun saveDraft(
        postType: String,
        mediaUri: String,
        coverColorHex: String,
        caption: String,
        hashtags: List<String>,
        musicTitle: String,
        musicArtist: String,
        filterName: String,
        durationSec: Long,
    ) {
        viewModelScope.launch {
            repo.saveDraft(
                currentUserId, postType, mediaUri, coverColorHex, caption, hashtags,
                musicTitle, musicArtist, filterName, durationSec,
            ).onSuccess { showToast("Draft saved") }
                .onFailure { showToast(it.localizedMessage ?: "Could not save draft") }
        }
    }

    fun deleteDraft(draftId: String) {
        viewModelScope.launch {
            repo.deleteDraft(currentUserId, draftId).onSuccess { showToast("Draft deleted") }
        }
    }

    fun deletePost(postId: String) {
        viewModelScope.launch {
            val targetPost = (myPosts.value as? UiState.Success)?.data?.firstOrNull { it.id == postId }
            repo.deletePost(postId).onSuccess {
                targetPost?.let { post ->
                    if (post.mediaUri.isNotBlank()) storageRepo.deleteMediaByUrl(post.mediaUri)
                    post.mediaUris.forEach { url ->
                        if (url != post.mediaUri) storageRepo.deleteMediaByUrl(url)
                    }
                }
                showToast("Post deleted")
            }
        }
    }

    // --- Profile & Settings ---
    fun updateProfile(
        displayName: String,
        username: String,
        bio: String,
        avatarUrl: String,
        country: String,
        language: String,
        privateAccount: Boolean,
        context: Context? = null,
        onDone: () -> Unit = {},
    ) {
        viewModelScope.launch {
            var resolvedAvatarUrl = avatarUrl
            if (context != null && avatarUrl.isNotBlank() && !storageRepo.isRemoteUrl(avatarUrl)) {
                showToast("Uploading profile photo...")
                val uploadRes = storageRepo.uploadAvatar(
                    context = context.applicationContext,
                    uid = currentUserId,
                    uriString = avatarUrl,
                )
                uploadRes.onSuccess { url ->
                    resolvedAvatarUrl = url
                }.onFailure { err ->
                    showToast(err.localizedMessage ?: "Could not upload profile photo")
                    return@launch
                }
            }
            repo.updateUserProfile(currentUserId, displayName, username, bio, resolvedAvatarUrl, country, language, privateAccount)
                .onSuccess {
                    prefs.setCountry(country)
                    prefs.setLanguage(language)
                    showToast("Profile updated")
                    onDone()
                }
                .onFailure { showToast(it.localizedMessage ?: "Could not update profile") }
        }
    }

    fun updatePrivateSettings(
        phone: String,
        timezone: String,
        themeModeValue: String,
        notifyLikes: Boolean,
        notifyComments: Boolean,
        notifyFollowers: Boolean,
        notifyLive: Boolean,
        notifyGifts: Boolean,
    ) {
        viewModelScope.launch {
            prefs.setThemeMode(themeModeValue)
            repo.updatePrivateSettings(
                currentUserId, phone, timezone, themeModeValue,
                notifyLikes, notifyComments, notifyFollowers, notifyLive, notifyGifts,
            ).onSuccess { showToast("Settings saved") }
        }
    }

    fun markNotificationRead(notifId: String) {
        viewModelScope.launch { repo.markNotificationRead(currentUserId, notifId) }
    }

    fun deleteAccountData(onDeleted: () -> Unit) {
        viewModelScope.launch {
            repo.deleteAccountData(currentUserId)
                .onSuccess {
                    showToast("Profile data deleted")
                    onDeleted()
                }
                .onFailure { showToast(it.localizedMessage ?: "Could not delete account data") }
        }
    }

    // --- LIVE ---
    fun startLiveStream(title: String, category: String, multiGuest: Boolean, onStarted: (LiveStream) -> Unit) {
        val host = currentProfile() ?: return
        viewModelScope.launch {
            commerceRepo.startLiveStream(host, title, category, multiGuest, platformSettings.value, isAdmin.value)
                .onSuccess { stream ->
                    showToast("You are LIVE!")
                    onStarted(stream)
                }
                .onFailure { showToast(it.localizedMessage ?: "Could not start LIVE") }
        }
    }

    fun endLiveStream(streamId: String, onEnded: () -> Unit) {
        viewModelScope.launch {
            commerceRepo.endLiveStream(streamId)
                .onSuccess {
                    showToast("LIVE session ended")
                    onEnded()
                }
        }
    }

    fun observeLiveComments(streamId: String): Flow<List<LiveComment>> =
        commerceRepo.observeLiveComments(streamId, currentUserId).unwrapErrorToDefault(emptyList())

    fun sendLiveComment(streamId: String, text: String) {
        val sender = currentProfile() ?: return
        viewModelScope.launch { commerceRepo.postLiveComment(streamId, sender, text) }
    }

    fun sendLiveHeart(stream: LiveStream) {
        viewModelScope.launch { commerceRepo.sendLiveHeart(stream) }
    }

    fun sendLiveGift(stream: LiveStream, gift: GiftItem, onGiftBurst: (GiftItem) -> Unit) {
        val sender = currentProfile() ?: return
        viewModelScope.launch {
            commerceRepo.sendGiftInLive(stream, sender, wallet.value, gift)
                .onSuccess { onGiftBurst(gift) }
                .onFailure { showToast(it.localizedMessage ?: "Could not send gift") }
        }
    }

    fun banViewerInLive(streamId: String, targetUid: String, username: String) {
        viewModelScope.launch {
            commerceRepo.banViewerInLive(streamId, targetUid, username)
                .onSuccess { showToast("Viewer removed from LIVE") }
        }
    }

    // --- Wallet, Coins, Monetization, Verification ---
    fun requestCoinPurchase(context: Context, coins: Long, priceNpr: Double, gateway: NepalPaymentGateway) {
        val user = currentProfile() ?: return
        val refId = generatePaymentReference(gateway)
        viewModelScope.launch {
            commerceRepo.requestCoinPurchase(
                user = user,
                coins = coins,
                priceNpr = priceNpr,
                gatewayLabel = gateway.displayName,
                referenceId = refId,
            ).onSuccess { savedRef ->
                val outcome = initiateSecureGatewayCheckout(
                    context = context,
                    gateway = gateway,
                    referenceId = savedRef,
                    userId = currentUserId,
                    coins = coins,
                    amountNpr = priceNpr,
                )
                _latestCheckout.value = outcome
                showToast(
                    if (outcome.launchedExternalCheckout) "Opening ${gateway.displayName} checkout..."
                    else "${gateway.displayName} order logged ($savedRef)"
                )
            }.onFailure { showToast(it.localizedMessage ?: "Request failed") }
        }
    }

    fun requestWithdrawal(method: String, accountLabel: String, amountNpr: Double, onDone: () -> Unit) {
        val user = currentProfile() ?: return
        viewModelScope.launch {
            commerceRepo.submitWithdrawalRequest(
                user, wallet.value, platformSettings.value.minWithdrawalNpr,
                method, accountLabel, amountNpr,
            ).onSuccess {
                showToast("Withdrawal request submitted for admin & gateway verification")
                onDone()
            }.onFailure {
                showToast(it.localizedMessage ?: "Withdrawal request rejected")
            }
        }
    }

    fun applyMonetization(identityNote: String, paymentMethod: String, onDone: () -> Unit) {
        val user = currentProfile() ?: return
        viewModelScope.launch {
            commerceRepo.applyMonetization(user, identityNote, paymentMethod, platformSettings.value, isAdmin.value)
                .onSuccess {
                    showToast("Monetization application submitted for admin review")
                    onDone()
                }
                .onFailure { showToast(it.localizedMessage ?: "Submission failed") }
        }
    }

    fun applyVerification(category: String, reason: String, portfolioUrl: String, onDone: () -> Unit) {
        val user = currentProfile() ?: return
        viewModelScope.launch {
            commerceRepo.applyVerification(user, category, reason, portfolioUrl)
                .onSuccess {
                    showToast("Blue badge application submitted")
                    onDone()
                }
                .onFailure { showToast(it.localizedMessage ?: "Submission failed") }
        }
    }

    fun createOriginalSound(title: String) {
        val user = currentProfile() ?: return
        viewModelScope.launch {
            commerceRepo.createOriginalSound(currentUserId, title, user.displayName, user.language)
                .onSuccess { showToast("Original sound added to library") }
        }
    }

    // --- Direct Messages ---
    fun observeMessages(convId: String): Flow<List<DirectMessage>> =
        commerceRepo.observeMessages(convId, currentUserId).unwrapErrorToDefault(emptyList())

    fun sendMessage(otherUid: String, otherName: String, text: String, onSent: (String) -> Unit = {}) {
        val me = currentProfile() ?: return
        viewModelScope.launch {
            commerceRepo.sendDirectMessage(me, otherUid, otherName, text)
                .onSuccess { convId -> onSent(convId) }
                .onFailure { showToast(it.localizedMessage ?: "Could not send message") }
        }
    }

    // --- Admin Actions ---
    fun adminSaveSettings(settings: PlatformSettings) {
        viewModelScope.launch {
            commerceRepo.adminUpdatePlatformSettings(settings)
                .onSuccess { showToast("Platform settings saved") }
                .onFailure { showToast(it.localizedMessage ?: "Permission denied") }
        }
    }

    fun adminSetUserVerified(uid: String, verified: Boolean) {
        viewModelScope.launch {
            commerceRepo.adminUpdateUserFlags(uid, verified = verified)
                .onSuccess { showToast(if (verified) "Blue badge granted" else "Blue badge removed") }
        }
    }

    fun adminSetUserSuspended(uid: String, suspended: Boolean) {
        viewModelScope.launch {
            commerceRepo.adminUpdateUserFlags(uid, suspended = suspended)
                .onSuccess { showToast(if (suspended) "Account suspended" else "Account restored") }
        }
    }

    fun adminSetUserMonetized(uid: String, monetized: Boolean) {
        viewModelScope.launch {
            commerceRepo.adminUpdateUserFlags(uid, monetized = monetized)
                .onSuccess { showToast(if (monetized) "LIVE & Monetization unlocked for user" else "LIVE & Monetization locked for user") }
                .onFailure { showToast(it.localizedMessage ?: "Update failed") }
        }
    }

    fun adminEndLiveStream(streamId: String) {
        viewModelScope.launch {
            commerceRepo.endLiveStream(streamId)
                .onSuccess { showToast("LIVE session ended by Admin") }
                .onFailure { showToast(it.localizedMessage ?: "Could not end LIVE") }
        }
    }

    fun adminRemovePost(postId: String, removed: Boolean) {
        viewModelScope.launch {
            commerceRepo.adminRemovePost(postId, removed)
                .onSuccess { showToast(if (removed) "Post removed" else "Post restored") }
        }
    }

    fun adminReviewMonetization(app: MonetizationApplication, status: String, note: String) {
        viewModelScope.launch {
            commerceRepo.adminReviewMonetization(app, status, note)
                .onSuccess { showToast("Application marked $status") }
        }
    }

    fun adminReviewVerification(app: VerificationApplication, status: String, note: String) {
        viewModelScope.launch {
            commerceRepo.adminReviewVerification(app, status, note)
                .onSuccess { showToast("Verification marked $status") }
        }
    }

    fun adminReviewWithdrawal(req: WithdrawalRequest, status: String, note: String) {
        viewModelScope.launch {
            commerceRepo.adminReviewWithdrawal(req, status, note)
                .onSuccess { showToast("Withdrawal updated: $status") }
        }
    }

    fun adminResolveReport(report: ReportItem, status: String) {
        viewModelScope.launch {
            commerceRepo.adminResolveReport(report, status, "Reviewed by Admin")
                .onSuccess { showToast("Report $status") }
        }
    }

    fun adminAddMusicTrack(title: String, artist: String, language: String, licenseType: String, territories: String) {
        viewModelScope.launch {
            commerceRepo.adminAddMusicTrack(title, artist, language, licenseType, territories)
                .onSuccess { showToast("Music track added") }
        }
    }

    fun adminAddGift(name: String, category: String, coinCost: Long) {
        viewModelScope.launch {
            commerceRepo.adminAddGift(name, category, coinCost)
                .onSuccess { showToast("Gift added to catalog") }
        }
    }

    fun adminAddAd(title: String, sponsor: String, ctaLabel: String, region: String) {
        viewModelScope.launch {
            commerceRepo.adminAddAdSlot(title, sponsor, ctaLabel, region)
                .onSuccess { showToast("Ad placement created") }
        }
    }

    fun adminDeleteMusicTrack(trackId: String) {
        viewModelScope.launch {
            commerceRepo.adminDeleteMusicTrack(trackId)
                .onSuccess { showToast("Track deleted") }
                .onFailure { showToast(it.localizedMessage ?: "Delete failed") }
        }
    }

    fun adminDeleteGift(giftId: String) {
        viewModelScope.launch {
            commerceRepo.adminDeleteGift(giftId)
                .onSuccess { showToast("Gift deleted") }
                .onFailure { showToast(it.localizedMessage ?: "Delete failed") }
        }
    }

    fun adminDeleteAd(adId: String) {
        viewModelScope.launch {
            commerceRepo.adminDeleteAdSlot(adId)
                .onSuccess { showToast("Ad removed") }
                .onFailure { showToast(it.localizedMessage ?: "Delete failed") }
        }
    }

    fun adminCreditWallet(targetUid: String, addNpr: Double, addCoins: Long, reason: String) {
        viewModelScope.launch {
            commerceRepo.adminCreditWallet(targetUid, addNpr, addCoins, reason)
                .onSuccess { showToast("Wallet adjusted") }
                .onFailure { showToast(it.localizedMessage ?: "Adjustment failed") }
        }
    }

    private companion object {
        const val STOP_TIMEOUT = 5000L
    }
}
