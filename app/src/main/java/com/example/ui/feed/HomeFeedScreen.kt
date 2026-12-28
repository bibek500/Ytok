package com.example.ui.feed

import android.content.Intent
import android.media.MediaPlayer
import android.net.Uri
import android.widget.VideoView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.ThumbDown
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.YtokViewModel
import com.example.core.formatCompactCount
import com.example.core.formatRelativeTime
import com.example.core.parseHexColor
import com.example.core.YtokStrings
import com.example.model.AdSlot
import com.example.model.Post
import com.example.model.UiState
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.GradientAvatar
import com.example.ui.components.VerifiedBadge
import com.example.ui.theme.YtokObsidian
import com.example.ui.theme.YtokPink
import com.example.ui.theme.YtokPinkSoft
import com.example.ui.theme.YtokWhite
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeFeedScreen(
    vm: YtokViewModel,
    strings: YtokStrings,
    onOpenDiscover: () -> Unit,
    onOpenCreate: () -> Unit,
) {
    val feedState by vm.feedPosts.collectAsStateWithLifecycle()
    val followingRefs by vm.followingRefs.collectAsStateWithLifecycle()
    val savedRefs by vm.savedRefs.collectAsStateWithLifecycle()
    val localReactions by vm.localReactions.collectAsStateWithLifecycle()
    val ads by vm.ads.collectAsStateWithLifecycle()

    val followingIds = remember(followingRefs) { followingRefs.map { it.targetId }.toSet() }
    val savedIds = remember(savedRefs) { savedRefs.map { it.targetId }.toSet() }

    var selectedTab by remember { mutableStateOf(0) } // 0 = For You, 1 = Trending, 2 = Following
    var commentsTarget by remember { mutableStateOf<Post?>(null) }
    var reportTarget by remember { mutableStateOf<Post?>(null) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(YtokObsidian),
    ) {
        when (val state = feedState) {
            UiState.Loading -> {
                CircularProgressIndicator(
                    color = YtokPink,
                    modifier = Modifier.align(Alignment.Center),
                )
            }
            is UiState.Error -> {
                Column(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    EmptyStateCard(
                        icon = Icons.Rounded.Videocam,
                        title = "Feed unavailable",
                        subtitle = state.message,
                        actionLabel = "Create a Post",
                        onAction = onOpenCreate,
                    )
                }
            }
            is UiState.Success -> {
                val filteredPosts = remember(state.data, selectedTab, followingIds) {
                    when (selectedTab) {
                        1 -> state.data.sortedByDescending { it.likesCount * 2 + it.commentsCount + it.viewsCount }
                        2 -> state.data.filter { it.authorId in followingIds }
                        else -> state.data
                    }
                }

                if (filteredPosts.isEmpty()) {
                    Column(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        EmptyStateCard(
                            icon = Icons.Rounded.Videocam,
                            title = if (selectedTab == 2) "No followed creators yet" else "No videos on Ytok yet",
                            subtitle = if (selectedTab == 2) {
                                "Discover Nepal & global creators and follow them to build your feed."
                            } else {
                                "Be the first creator! Record or pick a short video, photo, or slideshow to publish live."
                            },
                            actionLabel = if (selectedTab == 2) "Explore Discover" else "Create First Video",
                            onAction = if (selectedTab == 2) onOpenDiscover else onOpenCreate,
                        )
                    }
                } else {
                    val pagerState = rememberPagerState(pageCount = { filteredPosts.size })
                    VerticalPager(
                        state = pagerState,
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("home_vertical_pager"),
                    ) { page ->
                        val post = filteredPosts[page]
                        val adSlot = if (ads.isNotEmpty() && page % 4 == 2) ads[page % ads.size] else null
                        FeedPostPage(
                            post = post,
                            isCurrentPage = pagerState.currentPage == page,
                            isSelf = post.authorId == vm.currentUserId,
                            isFollowing = post.authorId in followingIds,
                            isSaved = post.id in savedIds,
                            reaction = localReactions[post.id],
                            adSlot = adSlot,
                            strings = strings,
                            onLike = { vm.reactToPost(post, "LIKE") },
                            onDislike = { vm.reactToPost(post, "DISLIKE") },
                            onComment = { commentsTarget = post },
                            onSave = { vm.toggleSavePost(post, post.id in savedIds) },
                            onFollow = { vm.toggleFollow(post.authorId, post.authorUsername, post.authorId in followingIds) },
                            onShare = { vm.recordShare(post) },
                            onReport = { reportTarget = post },
                        )
                    }
                }
            }
        }

        // Top overlay header tabs (For You / Trending / Following) + Search
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.statusBars)
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                listOf(strings.tabFollowing to 2, strings.tabTrending to 1, strings.tabForYou to 0).forEach { (label, idx) ->
                    val active = selectedTab == idx
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { selectedTab = idx }
                            .padding(horizontal = 6.dp, vertical = 6.dp),
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontWeight = if (active) FontWeight.ExtraBold else FontWeight.Medium,
                            ),
                            color = if (active) YtokWhite else YtokWhite.copy(alpha = 0.65f),
                        )
                        if (active) {
                            Spacer(modifier = Modifier.height(3.dp))
                            Box(
                                modifier = Modifier
                                    .width(22.dp)
                                    .height(3.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(YtokPink),
                            )
                        }
                    }
                }
            }

            IconButton(
                onClick = onOpenDiscover,
                modifier = Modifier.testTag("home_search_button"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = "Search",
                    tint = YtokWhite,
                    modifier = Modifier.size(26.dp),
                )
            }
        }
    }

    commentsTarget?.let { post ->
        CommentsBottomSheet(
            post = post,
            vm = vm,
            onDismiss = { commentsTarget = null },
        )
    }

    reportTarget?.let { post ->
        ReportPostDialog(
            onDismiss = { reportTarget = null },
            onSubmit = { reason, details ->
                vm.submitReport("POST", post.id, reason, details)
                reportTarget = null
            },
        )
    }
}

@Composable
private fun FeedPostPage(
    post: Post,
    isCurrentPage: Boolean,
    isSelf: Boolean,
    isFollowing: Boolean,
    isSaved: Boolean,
    reaction: String?,
    adSlot: AdSlot?,
    strings: YtokStrings,
    onLike: () -> Unit,
    onDislike: () -> Unit,
    onComment: () -> Unit,
    onSave: () -> Unit,
    onFollow: () -> Unit,
    onShare: () -> Unit,
    onReport: () -> Unit,
) {
    val context = LocalContext.current
    var paused by remember(post.id) { mutableStateOf(false) }
    var showPlayIndicator by remember(post.id) { mutableStateOf(false) }
    val accent = remember(post.coverColorHex) { parseHexColor(post.coverColorHex) }

    LaunchedEffect(showPlayIndicator) {
        if (showPlayIndicator) {
            delay(850)
            showPlayIndicator = false
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .clickable {
                paused = !paused
                showPlayIndicator = true
            },
    ) {
        // Media layer: real video URI, photo/slideshow, or expressive gradient poster
        when {
            post.postType == "VIDEO" && post.mediaUri.isNotBlank() -> {
                var isBuffering by remember(post.id, post.mediaUri) { mutableStateOf(true) }
                var videoFailed by remember(post.id, post.mediaUri) { mutableStateOf(false) }
                var videoViewRef by remember(post.id) { mutableStateOf<VideoView?>(null) }

                DisposableEffect(post.id) {
                    onDispose {
                        runCatching { videoViewRef?.stopPlayback() }
                        videoViewRef = null
                    }
                }

                Box(modifier = Modifier.fillMaxSize()) {
                    AndroidView(
                        factory = { ctx ->
                            VideoView(ctx).apply {
                                videoViewRef = this
                                setOnPreparedListener { mp ->
                                    isBuffering = false
                                    videoFailed = false
                                    mp.isLooping = true
                                    mp.setOnInfoListener { _, what, _ ->
                                        when (what) {
                                            MediaPlayer.MEDIA_INFO_BUFFERING_START -> isBuffering = true
                                            MediaPlayer.MEDIA_INFO_BUFFERING_END,
                                            MediaPlayer.MEDIA_INFO_VIDEO_RENDERING_START -> isBuffering = false
                                        }
                                        false
                                    }
                                    if (isCurrentPage && !paused) start()
                                }
                                setOnErrorListener { _, _, _ ->
                                    isBuffering = false
                                    videoFailed = true
                                    true
                                }
                            }
                        },
                        update = { view ->
                            val parsed = runCatching { Uri.parse(post.mediaUri) }.getOrNull()
                            if (parsed != null && view.tag != post.mediaUri) {
                                isBuffering = true
                                videoFailed = false
                                view.tag = post.mediaUri
                                view.setVideoURI(parsed)
                            }
                            if (isCurrentPage && !paused && !videoFailed) {
                                if (!view.isPlaying) runCatching { view.start() }
                            } else {
                                if (view.isPlaying) runCatching { view.pause() }
                            }
                        },
                        modifier = Modifier.fillMaxSize(),
                    )

                    if (isBuffering && !videoFailed) {
                        CircularProgressIndicator(
                            color = YtokPink,
                            strokeWidth = 3.dp,
                            modifier = Modifier
                                .size(38.dp)
                                .align(Alignment.Center),
                        )
                    }

                    if (videoFailed) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.linearGradient(
                                        listOf(accent.copy(alpha = 0.72f), YtokObsidian)
                                    )
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.padding(24.dp),
                            ) {
                                Icon(Icons.Rounded.Videocam, contentDescription = null, tint = YtokWhite, modifier = Modifier.size(40.dp))
                                Text(
                                    text = "Video stream unavailable on this device",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = YtokWhite,
                                )
                                TextButton(
                                    onClick = {
                                        videoFailed = false
                                        isBuffering = true
                                        videoViewRef?.let { v ->
                                            v.tag = null
                                            runCatching { v.setVideoURI(Uri.parse(post.mediaUri)) }
                                        }
                                    },
                                ) {
                                    Text("Retry", color = YtokPinkSoft)
                                }
                            }
                        }
                    }
                }
            }
            (post.postType == "SLIDESHOW" && post.mediaUris.isNotEmpty()) -> {
                val slidePager = rememberPagerState(pageCount = { post.mediaUris.size })
                HorizontalPager(state = slidePager, modifier = Modifier.fillMaxSize()) { idx ->
                    AsyncImage(
                        model = post.mediaUris[idx],
                        contentDescription = post.caption,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
            post.mediaUri.isNotBlank() -> {
                AsyncImage(
                    model = post.mediaUri,
                    contentDescription = post.caption,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            else -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.linearGradient(
                                colors = listOf(
                                    accent.copy(alpha = 0.85f),
                                    Color(0xFF17121E),
                                    YtokObsidian,
                                )
                            )
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 36.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Surface(
                            shape = RoundedCornerShape(50.dp),
                            color = YtokWhite.copy(alpha = 0.14f),
                        ) {
                            Text(
                                text = "${post.postType} • ${post.filterName}",
                                style = MaterialTheme.typography.labelSmall,
                                color = YtokWhite,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            )
                        }
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = post.caption.ifBlank { "Ytok Short Video" },
                            style = MaterialTheme.typography.headlineMedium,
                            color = YtokWhite,
                        )
                    }
                }
            }
        }

        // Bottom readability scrim
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.0f to YtokObsidian.copy(alpha = 0.35f),
                        0.45f to Color.Transparent,
                        0.72f to YtokObsidian.copy(alpha = 0.55f),
                        1.0f to YtokObsidian.copy(alpha = 0.92f),
                    )
                ),
        )

        // Subtle center play/pause feedback
        AnimatedVisibility(
            visible = showPlayIndicator || paused,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.Center),
        ) {
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .clip(CircleShape)
                    .background(YtokObsidian.copy(alpha = 0.58f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (paused) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = if (paused) "Paused" else "Playing",
                    tint = YtokWhite,
                    modifier = Modifier.size(40.dp),
                )
            }
        }

        // Right-side social action rail
        Column(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 10.dp, bottom = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            GradientAvatar(
                imageUrl = post.authorAvatarUrl,
                fallbackText = post.authorDisplayName.ifBlank { post.authorUsername },
                size = 48.dp,
            )
            RailAction(
                icon = Icons.Rounded.Favorite,
                label = formatCompactCount(post.likesCount),
                tint = if (reaction == "LIKE") YtokPink else YtokWhite,
                contentDesc = "Like video",
                onClick = onLike,
            )
            RailAction(
                icon = Icons.Rounded.ThumbDown,
                label = formatCompactCount(post.dislikesCount),
                tint = if (reaction == "DISLIKE") YtokPinkSoft else YtokWhite.copy(alpha = 0.85f),
                contentDesc = "Dislike video",
                onClick = onDislike,
            )
            RailAction(
                icon = Icons.Rounded.ChatBubble,
                label = formatCompactCount(post.commentsCount),
                tint = YtokWhite,
                contentDesc = "Open comments",
                onClick = onComment,
            )
            RailAction(
                icon = if (isSaved) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                label = formatCompactCount(post.savesCount),
                tint = if (isSaved) Color(0xFFFFD54F) else YtokWhite,
                contentDesc = "Save video",
                onClick = onSave,
            )
            RailAction(
                icon = Icons.Rounded.Share,
                label = formatCompactCount(post.sharesCount),
                tint = YtokWhite,
                contentDesc = "Share video",
                onClick = {
                    onShare()
                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, "Watch @${post.authorUsername} on Ytok: ${post.caption}")
                    }
                    context.startActivity(Intent.createChooser(shareIntent, "Share via"))
                },
            )
            IconButton(onClick = onReport) {
                Icon(
                    imageVector = Icons.Rounded.Flag,
                    contentDescription = "Report post",
                    tint = YtokWhite.copy(alpha = 0.72f),
                    modifier = Modifier.size(20.dp),
                )
            }
        }

        // Bottom-left caption & creator info
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth(0.78f)
                .padding(start = 16.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (adSlot != null) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = YtokPink.copy(alpha = 0.25f),
                ) {
                    Text(
                        text = "SPONSORED • ${adSlot.sponsor}: ${adSlot.title}",
                        style = MaterialTheme.typography.labelSmall,
                        color = YtokWhite,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = "@${post.authorUsername}",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = YtokWhite,
                )
                VerifiedBadge(post.authorVerified, size = 16.dp)
                if (!isSelf) {
                    Surface(
                        shape = RoundedCornerShape(50.dp),
                        color = if (isFollowing) YtokWhite.copy(alpha = 0.18f) else YtokPink,
                        modifier = Modifier
                            .clip(RoundedCornerShape(50.dp))
                            .clickable(onClick = onFollow),
                    ) {
                        Text(
                            text = if (isFollowing) strings.following else strings.follow,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = YtokWhite,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        )
                    }
                }
            }

            if (post.caption.isNotBlank()) {
                Text(
                    text = post.caption,
                    style = MaterialTheme.typography.bodyLarge,
                    color = YtokWhite.copy(alpha = 0.94f),
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            if (post.hashtags.isNotEmpty()) {
                Text(
                    text = post.hashtags.joinToString(" ") { "#$it" },
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = YtokPinkSoft,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.MusicNote,
                    contentDescription = "Sound",
                    tint = YtokWhite,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = "${post.musicTitle} • ${post.country}",
                    style = MaterialTheme.typography.labelMedium,
                    color = YtokWhite.copy(alpha = 0.85f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun RailAction(
    icon: ImageVector,
    label: String,
    tint: Color,
    contentDesc: String,
    onClick: () -> Unit,
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        IconButton(onClick = onClick) {
            Icon(
                imageVector = icon,
                contentDescription = contentDesc,
                tint = tint,
                modifier = Modifier.size(30.dp),
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = YtokWhite,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CommentsBottomSheet(
    post: Post,
    vm: YtokViewModel,
    onDismiss: () -> Unit,
) {
    val comments by vm.observeComments(post.id).collectAsStateWithLifecycle(initialValue = emptyList())
    val isAdmin by vm.isAdmin.collectAsStateWithLifecycle()
    var draftText by remember { mutableStateOf("") }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
        ) {
            Text(
                text = "Comments (${post.commentsCount})",
                style = MaterialTheme.typography.titleLarge,
            )
            Spacer(modifier = Modifier.height(12.dp))
            if (comments.isEmpty()) {
                Text(
                    text = "No comments yet. Start the conversation!",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 24.dp),
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(260.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(comments, key = { it.id }) { comment ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(
                                        text = "@${comment.authorUsername}",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    )
                                    VerifiedBadge(comment.authorVerified, size = 14.dp)
                                    Text(
                                        text = formatRelativeTime(comment.createdAt),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Text(
                                    text = comment.text,
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                            }
                            if (comment.authorId == vm.currentUserId || isAdmin) {
                                IconButton(onClick = { vm.deleteComment(post, comment.id) }) {
                                    Icon(
                                        imageVector = Icons.Rounded.Delete,
                                        contentDescription = "Delete comment",
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = draftText,
                    onValueChange = { draftText = it },
                    placeholder = { Text("Add a comment...") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
                IconButton(
                    onClick = {
                        if (draftText.isNotBlank()) {
                            vm.addComment(post, draftText)
                            draftText = ""
                        }
                    },
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Send,
                        contentDescription = "Send comment",
                        tint = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }
    }
}

@Composable
private fun ReportPostDialog(
    onDismiss: () -> Unit,
    onSubmit: (String, String) -> Unit,
) {
    var reason by remember { mutableStateOf("Community Guidelines") }
    var details by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Report Content") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Select or describe why this content violates Ytok policies.", style = MaterialTheme.typography.bodySmall)
                OutlinedTextField(value = reason, onValueChange = { reason = it }, label = { Text("Reason") }, singleLine = true)
                OutlinedTextField(value = details, onValueChange = { details = it }, label = { Text("Details (optional)") })
            }
        },
        confirmButton = {
            Button(
                onClick = { onSubmit(reason, details) },
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
            ) {
                Text("Submit Report")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}
