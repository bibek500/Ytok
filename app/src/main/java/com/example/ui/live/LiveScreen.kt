package com.example.ui.live

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Cameraswitch
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.VideocamOff
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.YtokViewModel
import com.example.core.YtokStrings
import com.example.core.formatCompactCount
import com.example.core.parseHexColor
import com.example.live.AgoraChannelSession
import com.example.live.AgoraLiveConfig
import com.example.model.GiftItem
import com.example.model.LiveStream
import com.example.model.UiState
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.GradientAvatar
import com.example.ui.components.StatusBadge
import com.example.ui.components.VerifiedBadge
import com.example.ui.components.YtokHeaderRow
import com.example.ui.theme.YtokAmber
import com.example.ui.theme.YtokLiveRed
import com.example.ui.theme.YtokObsidian
import com.example.ui.theme.YtokPink
import com.example.ui.theme.YtokPinkSoft
import com.example.ui.theme.YtokWhite
import kotlinx.coroutines.delay

@Composable
fun LiveScreen(
    vm: YtokViewModel,
    strings: YtokStrings,
    onOpenWallet: () -> Unit,
) {
    val liveState by vm.liveStreams.collectAsStateWithLifecycle()
    val wallet by vm.wallet.collectAsStateWithLifecycle()
    val profileState by vm.profileState.collectAsStateWithLifecycle()
    val profile = (profileState as? UiState.Success)?.data
    val settings by vm.platformSettings.collectAsStateWithLifecycle()
    val isAdmin by vm.isAdmin.collectAsStateWithLifecycle()

    val followers = profile?.followersCount ?: 0L
    val views = profile?.totalViews ?: 0L
    val meetsThresholds = followers >= settings.minFollowers && views >= settings.minViews
    val canGoLive = isAdmin || profile?.monetized == true || meetsThresholds
    val followersProgress = (followers.toFloat() / settings.minFollowers.coerceAtLeast(1L).toFloat()).coerceIn(0f, 1f)
    val viewsProgress = (views.toFloat() / settings.minViews.coerceAtLeast(1L).toFloat()).coerceIn(0f, 1f)

    var activeStream by remember { mutableStateOf<LiveStream?>(null) }
    var showGoLiveDialog by remember { mutableStateOf(false) }
    var showLockedDialog by remember { mutableStateOf(false) }

    val active = activeStream
    if (active != null) {
        BackHandler { activeStream = null }
        LiveRoomScreen(
            stream = active,
            vm = vm,
            isAdmin = isAdmin,
            onClose = { activeStream = null },
            onOpenWallet = onOpenWallet,
        )
        return
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.statusBars),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            YtokHeaderRow(
                title = strings.liveRoomsTitle,
                subtitle = "${wallet.coinBalance} coins ready for LIVE gifts",
                trailing = {
                    Button(
                        onClick = { if (canGoLive) showGoLiveDialog = true else showLockedDialog = true },
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (canGoLive) YtokLiveRed else MaterialTheme.colorScheme.surfaceContainerHighest,
                            contentColor = if (canGoLive) YtokWhite else MaterialTheme.colorScheme.onSurfaceVariant,
                        ),
                        modifier = Modifier.testTag("go_live_button"),
                    ) {
                        Icon(
                            imageVector = if (canGoLive) Icons.Rounded.LiveTv else Icons.Rounded.Lock,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.size(6.dp))
                        Text(if (canGoLive) strings.goLive else strings.liveLocked, fontWeight = FontWeight.Bold)
                    }
                },
            )
        }

        if (!canGoLive) {
            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.Lock, contentDescription = null, tint = YtokAmber)
                                Text("Go LIVE Locked", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            }
                            StatusBadge("LOCKED", YtokAmber)
                        }
                        Text(
                            "Watching LIVE, chatting, hearts, and sending gifts are open to everyone. Reach both goals below to unlock starting LIVE:",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Followers", style = MaterialTheme.typography.labelMedium)
                            Text("$followers / ${settings.minFollowers}", style = MaterialTheme.typography.labelSmall)
                        }
                        LinearProgressIndicator(progress = { followersProgress }, modifier = Modifier.fillMaxWidth())
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Eligible Views", style = MaterialTheme.typography.labelMedium)
                            Text("${formatCompactCount(views)} / ${formatCompactCount(settings.minViews)}", style = MaterialTheme.typography.labelSmall)
                        }
                        LinearProgressIndicator(progress = { viewsProgress }, modifier = Modifier.fillMaxWidth())
                    }
                }
            }
        } else if (isAdmin) {
            item {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            "Admin Control Active • Bypass threshold & end any LIVE",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                        StatusBadge("ADMIN", YtokPink)
                    }
                }
            }
        }

        // Honest Agora RTC provider status
        item {
            val agoraReady = remember { AgoraLiveConfig.isAppIdConfigured() }
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Rounded.Info, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text(
                        if (agoraReady) {
                            "Agora App ID configured! Real-time chat, viewer counts, gifts, and /agora/token channel sessions are ready."
                        } else {
                            "Real-time chat, viewer counts, reactions, moderation & gifts run live on Cloud Firestore. Set AGORA_APP_ID in AI Studio Secrets & deploy payment-backend/ (/agora/token) to enable live video broadcast."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
            }
        }

        when (val state = liveState) {
            UiState.Loading -> {
                item {
                    Box(modifier = Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = YtokPink)
                    }
                }
            }
            is UiState.Error -> {
                item {
                    EmptyStateCard(
                        icon = Icons.Rounded.LiveTv,
                        title = "Could not load LIVE rooms",
                        subtitle = state.message,
                    )
                }
            }
            is UiState.Success -> {
                val streams = state.data
                // Creator gift ranking leaderboard
                if (streams.isNotEmpty()) {
                    item {
                        Text("LIVE Creator Ranking", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Spacer(modifier = Modifier.height(8.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            items(streams.sortedByDescending { it.giftsTotalCoins }.take(5)) { s ->
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainer,
                                    modifier = Modifier.clickable { activeStream = s },
                                ) {
                                    Row(
                                        modifier = Modifier.padding(10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        GradientAvatar(s.hostAvatarUrl, s.hostDisplayName, size = 38.dp)
                                        Column {
                                            Text("@${s.hostUsername}", style = MaterialTheme.typography.labelLarge)
                                            Text("${s.giftsTotalCoins} gift coins", style = MaterialTheme.typography.labelSmall, color = YtokAmber)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                item {
                    Text("Live Now (${streams.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
                if (streams.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = if (canGoLive) Icons.Rounded.LiveTv else Icons.Rounded.Lock,
                            title = "No active LIVE sessions",
                            subtitle = if (canGoLive) {
                                "Start a solo or multi-guest LIVE room to chat, earn gifts, and connect with viewers."
                            } else {
                                "When creators with ${settings.minFollowers}+ followers & ${formatCompactCount(settings.minViews)}+ views go LIVE, you can watch, chat, and send gifts here."
                            },
                            actionLabel = if (canGoLive) strings.goLive else null,
                            onAction = if (canGoLive) ({ showGoLiveDialog = true }) else null,
                        )
                    }
                } else {
                    items(streams, key = { it.id }) { stream ->
                        val accent = parseHexColor(stream.accentColorHex)
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { activeStream = stream },
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(Brush.horizontalGradient(listOf(accent.copy(alpha = 0.85f), YtokObsidian)))
                                    .padding(16.dp),
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                            StatusBadge("LIVE", YtokWhite)
                                            if (stream.multiGuest) {
                                                StatusBadge("MULTI-GUEST", YtokAmber)
                                            }
                                        }
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Icon(Icons.Rounded.Visibility, contentDescription = null, tint = YtokWhite, modifier = Modifier.size(16.dp))
                                            Text(formatCompactCount(stream.viewerCount), style = MaterialTheme.typography.labelSmall, color = YtokWhite)
                                        }
                                    }
                                    Text(stream.title, style = MaterialTheme.typography.titleLarge, color = YtokWhite)
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        GradientAvatar(stream.hostAvatarUrl, stream.hostDisplayName, size = 34.dp)
                                        Text("@${stream.hostUsername}", style = MaterialTheme.typography.labelLarge, color = YtokWhite)
                                        VerifiedBadge(stream.hostVerified, size = 14.dp)
                                        Text("• ${stream.category} • ${stream.country}", style = MaterialTheme.typography.bodySmall, color = YtokWhite.copy(alpha = 0.78f), modifier = Modifier.weight(1f))
                                        if (isAdmin) {
                                            OutlinedButton(onClick = { vm.adminEndLiveStream(stream.id) }) {
                                                Text("End", color = YtokWhite)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        item { Spacer(modifier = Modifier.height(24.dp)) }
    }

    if (showGoLiveDialog) {
        var title by remember { mutableStateOf("") }
        var category by remember { mutableStateOf("Music") }
        var multiGuest by remember { mutableStateOf(true) }
        AlertDialog(
            onDismissRequest = { showGoLiveDialog = false },
            title = { Text("Start LIVE Session") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("LIVE Title") },
                        placeholder = { Text("Late night Q&A from Kathmandu!") },
                        singleLine = true,
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(listOf("Chat", "Music", "Gaming", "Dance", "Talent")) { cat ->
                            FilterChip(selected = category == cat, onClick = { category = cat }, label = { Text(cat) })
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Allow Multi-Guest slots", style = MaterialTheme.typography.bodyMedium)
                        Switch(checked = multiGuest, onCheckedChange = { multiGuest = it })
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        vm.startLiveStream(title.ifBlank { "Live on Ytok!" }, category, multiGuest) { started ->
                            showGoLiveDialog = false
                            activeStream = started
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = YtokLiveRed),
                ) { Text("Go LIVE") }
            },
            dismissButton = {
                TextButton(onClick = { showGoLiveDialog = false }) { Text("Cancel") }
            },
        )
    }
    if (showLockedDialog) {
        AlertDialog(
            onDismissRequest = { showLockedDialog = false },
            icon = { Icon(Icons.Rounded.Lock, contentDescription = null, tint = YtokAmber) },
            title = { Text("Go LIVE is Locked") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("You need at least ${settings.minFollowers} followers and ${formatCompactCount(settings.minViews)} eligible views to start a LIVE stream on Ytok.")
                    Text(
                        "Current progress:\n• Followers: $followers / ${settings.minFollowers}\n• Views: ${formatCompactCount(views)} / ${formatCompactCount(settings.minViews)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        "Note: Only the Ytok Admin can adjust thresholds or manually unlock creator access.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            },
            confirmButton = {
                Button(onClick = { showLockedDialog = false }) { Text("Got it") }
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LiveRoomScreen(
    stream: LiveStream,
    vm: YtokViewModel,
    isAdmin: Boolean,
    onClose: () -> Unit,
    onOpenWallet: () -> Unit,
) {
    val comments by vm.observeLiveComments(stream.id).collectAsStateWithLifecycle(initialValue = emptyList())
    val gifts by vm.gifts.collectAsStateWithLifecycle()
    val wallet by vm.wallet.collectAsStateWithLifecycle()
    val isHost = stream.hostId == vm.currentUserId || isAdmin

    var chatText by remember { mutableStateOf("") }
    var showGiftTray by remember { mutableStateOf(false) }
    var burstGift by remember { mutableStateOf<GiftItem?>(null) }
    var micMuted by remember { mutableStateOf(false) }
    var cameraOff by remember { mutableStateOf(false) }
    var frontCamera by remember { mutableStateOf(true) }
    var agoraSession by remember(stream.id) { mutableStateOf<AgoraChannelSession?>(null) }

    LaunchedEffect(stream.id, vm.currentUserId, isHost) {
        agoraSession = AgoraLiveConfig.prepareSession(stream.id, vm.currentUserId, isHost)
    }

    LaunchedEffect(burstGift) {
        if (burstGift != null) {
            delay(1800)
            burstGift = null
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF2B0B1E), YtokObsidian, Color(0xFF0A0810))
                )
            )
            .windowInsetsPadding(WindowInsets.statusBars)
            .windowInsetsPadding(WindowInsets.navigationBars),
    ) {
        // Top Host Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Surface(shape = RoundedCornerShape(50.dp), color = YtokObsidian.copy(alpha = 0.65f)) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    GradientAvatar(stream.hostAvatarUrl, stream.hostDisplayName, size = 34.dp)
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("@${stream.hostUsername}", style = MaterialTheme.typography.labelLarge, color = YtokWhite)
                            VerifiedBadge(stream.hostVerified, size = 14.dp)
                        }
                        Text("${stream.viewerCount} watching • ${stream.heartsCount} hearts", style = MaterialTheme.typography.labelSmall, color = YtokPinkSoft)
                    }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (isHost) {
                    Button(
                        onClick = { vm.endLiveStream(stream.id) { onClose() } },
                        colors = ButtonDefaults.buttonColors(containerColor = YtokLiveRed),
                        shape = RoundedCornerShape(12.dp),
                    ) { Text("End") }
                }
                IconButton(onClick = onClose) {
                    Icon(Icons.Rounded.Close, contentDescription = "Leave LIVE", tint = YtokWhite)
                }
            }
        }

        // Center Stage Info + Agora RTC Session + Multi-Guest Slots
        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .padding(horizontal = 20.dp)
                .padding(bottom = 140.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            val session = agoraSession
            StatusBadge(
                text = if (session?.rtcToken?.isNotBlank() == true) "AGORA RTC READY" else "LIVE STREAM STAGE",
                color = YtokPink,
            )
            Text(stream.title, style = MaterialTheme.typography.headlineMedium, color = YtokWhite)
            Text(
                text = session?.let { "Channel: ${it.channelName} • ${it.statusMessage}" }
                    ?: "Preparing Agora RTC channel...",
                style = MaterialTheme.typography.bodySmall,
                color = YtokWhite.copy(alpha = 0.72f),
            )
            if (isHost) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    IconButton(
                        onClick = { micMuted = !micMuted },
                        modifier = Modifier.clip(CircleShape).background(YtokWhite.copy(alpha = 0.14f)),
                    ) {
                        Icon(
                            imageVector = if (micMuted) Icons.Rounded.MicOff else Icons.Rounded.Mic,
                            contentDescription = if (micMuted) "Unmute microphone" else "Mute microphone",
                            tint = if (micMuted) YtokLiveRed else YtokWhite,
                        )
                    }
                    IconButton(
                        onClick = { cameraOff = !cameraOff },
                        modifier = Modifier.clip(CircleShape).background(YtokWhite.copy(alpha = 0.14f)),
                    ) {
                        Icon(
                            imageVector = if (cameraOff) Icons.Rounded.VideocamOff else Icons.Rounded.Videocam,
                            contentDescription = if (cameraOff) "Enable camera" else "Disable camera",
                            tint = if (cameraOff) YtokLiveRed else YtokWhite,
                        )
                    }
                    IconButton(
                        onClick = { frontCamera = !frontCamera },
                        modifier = Modifier.clip(CircleShape).background(YtokWhite.copy(alpha = 0.14f)),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Cameraswitch,
                            contentDescription = "Switch camera",
                            tint = YtokWhite,
                        )
                    }
                }
            }
            if (stream.multiGuest) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(top = 6.dp)) {
                    repeat(3) { idx ->
                        Surface(shape = RoundedCornerShape(14.dp), color = YtokWhite.copy(alpha = 0.08f)) {
                            Column(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Icon(Icons.Rounded.Groups, contentDescription = null, tint = YtokPinkSoft, modifier = Modifier.size(18.dp))
                                Text("Guest ${idx + 1}", style = MaterialTheme.typography.labelSmall, color = YtokWhite)
                            }
                        }
                    }
                }
            }
        }

        // Animated Gift Burst Overlay
        AnimatedVisibility(
            visible = burstGift != null,
            enter = fadeIn() + scaleIn(spring(dampingRatio = 0.55f)),
            exit = fadeOut() + scaleOut(),
            modifier = Modifier.align(Alignment.Center),
        ) {
            burstGift?.let { gift ->
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = YtokPink.copy(alpha = 0.92f),
                    tonalElevation = 12.dp,
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 28.dp, vertical = 18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Icon(Icons.Rounded.CardGiftcard, contentDescription = null, tint = YtokWhite, modifier = Modifier.size(44.dp))
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(gift.name, style = MaterialTheme.typography.headlineSmall, color = YtokWhite)
                        Text("${gift.coinCost} Coins Gift Sent!", style = MaterialTheme.typography.labelSmall, color = YtokWhite.copy(alpha = 0.9f))
                    }
                }
            }
        }

        // Bottom Live Comments & Input
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxWidth().height(170.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                items(comments, key = { it.id }) { c ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (c.kind == "GIFT") YtokPink.copy(alpha = 0.45f) else YtokObsidian.copy(alpha = 0.55f),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                "@${c.senderUsername}: ",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = YtokPinkSoft,
                            )
                            Text(c.text, style = MaterialTheme.typography.bodySmall, color = YtokWhite, modifier = Modifier.weight(1f))
                            if (isHost && c.senderId != vm.currentUserId) {
                                Text(
                                    "Ban",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = YtokLiveRed,
                                    modifier = Modifier.clickable { vm.banViewerInLive(stream.id, c.senderId, c.senderUsername) }.padding(4.dp),
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                OutlinedTextField(
                    value = chatText,
                    onValueChange = { chatText = it },
                    placeholder = { Text("Say hi...", color = YtokWhite.copy(alpha = 0.5f)) },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = {
                    if (chatText.isNotBlank()) {
                        vm.sendLiveComment(stream.id, chatText)
                        chatText = ""
                    }
                }) {
                    Icon(Icons.Rounded.Send, contentDescription = "Send live chat", tint = YtokWhite)
                }
                IconButton(
                    onClick = { showGiftTray = true },
                    modifier = Modifier.clip(CircleShape).background(YtokPink),
                ) {
                    Icon(Icons.Rounded.CardGiftcard, contentDescription = "Send gift", tint = YtokWhite)
                }
                IconButton(onClick = { vm.sendLiveHeart(stream) }) {
                    Icon(Icons.Rounded.Favorite, contentDescription = "Send heart", tint = YtokLiveRed)
                }
            }
        }
    }

    if (showGiftTray) {
        ModalBottomSheet(onDismissRequest = { showGiftTray = false }) {
            Column(modifier = Modifier.padding(horizontal = 16.dp).padding(bottom = 24.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Send LIVE Gift", style = MaterialTheme.typography.titleLarge)
                    TextButton(onClick = {
                        showGiftTray = false
                        onOpenWallet()
                    }) {
                        Text("${wallet.coinBalance} Coins • Get More")
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                if (gifts.isEmpty()) {
                    Text(
                        "No active gifts yet. Admins can seed or configure gift items from the Admin Dashboard.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(gifts, key = { it.id }) { gift ->
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                modifier = Modifier.clickable {
                                    vm.sendLiveGift(stream, gift) { sent ->
                                        showGiftTray = false
                                        burstGift = sent
                                    }
                                },
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Icon(Icons.Rounded.CardGiftcard, contentDescription = gift.name, tint = parseHexColor(gift.colorHex), modifier = Modifier.size(32.dp))
                                    Text(gift.name, style = MaterialTheme.typography.labelLarge)
                                    Text("${gift.coinCost} coins", style = MaterialTheme.typography.labelSmall, color = YtokAmber)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
