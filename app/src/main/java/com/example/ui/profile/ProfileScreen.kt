package com.example.ui.profile

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Chat
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.YtokViewModel
import com.example.core.YtokGlobalConfig
import com.example.core.YtokStrings
import com.example.core.formatCompactCount
import com.example.core.parseHexColor
import com.example.model.UiState
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.GradientAvatar
import com.example.ui.components.StatusBadge
import com.example.ui.components.VerifiedBadge
import com.example.ui.theme.YtokObsidian
import com.example.ui.theme.YtokPink
import com.example.ui.theme.YtokVerifiedBlue
import com.example.ui.theme.YtokWhite

@Composable
fun ProfileScreen(
    vm: YtokViewModel,
    strings: YtokStrings,
    onOpenWallet: () -> Unit,
    onOpenMonetization: (initialTab: Int) -> Unit,
    onOpenMessages: () -> Unit,
    onOpenNotifications: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenAdmin: () -> Unit,
    onOpenCreate: () -> Unit,
) {
    val context = LocalContext.current
    val profileState by vm.profileState.collectAsStateWithLifecycle()
    val profile = (profileState as? UiState.Success)?.data
    val myPostsState by vm.myPosts.collectAsStateWithLifecycle()
    val myPosts = (myPostsState as? UiState.Success)?.data ?: emptyList()
    val feedState by vm.feedPosts.collectAsStateWithLifecycle()
    val allPosts = (feedState as? UiState.Success)?.data ?: emptyList()
    val savedRefs by vm.savedRefs.collectAsStateWithLifecycle()
    val drafts by vm.drafts.collectAsStateWithLifecycle()
    val liveHistory by vm.myLiveHistory.collectAsStateWithLifecycle()
    val notifications by vm.notifications.collectAsStateWithLifecycle()
    val wallet by vm.wallet.collectAsStateWithLifecycle()
    val isAdmin by vm.isAdmin.collectAsStateWithLifecycle()
    val settings by vm.platformSettings.collectAsStateWithLifecycle()
    val meetsThresholds = (profile?.followersCount ?: 0L) >= settings.minFollowers && (profile?.totalViews ?: 0L) >= settings.minViews

    val savedPosts = remember(savedRefs, allPosts) {
        val ids = savedRefs.map { it.targetId }.toSet()
        allPosts.filter { it.id in ids }
    }
    val unreadCount = remember(notifications) { notifications.count { !it.read } }

    var selectedTab by remember { mutableStateOf(0) } // 0=Videos, 1=Photos, 2=Saved, 3=Drafts, 4=LIVE History
    var showEditDialog by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.statusBars),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Top Utility Bar
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "@${profile?.username ?: "ytok"}",
                    style = MaterialTheme.typography.titleLarge,
                    maxLines = 1,
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onOpenNotifications, modifier = Modifier.testTag("profile_notifications_button")) {
                        Icon(Icons.Rounded.Notifications, contentDescription = strings.notifications, tint = if (unreadCount > 0) YtokPink else MaterialTheme.colorScheme.onBackground)
                    }
                    IconButton(onClick = onOpenMessages, modifier = Modifier.testTag("profile_messages_button")) {
                        Icon(Icons.Rounded.Chat, contentDescription = strings.messages)
                    }
                    IconButton(onClick = onOpenSettings, modifier = Modifier.testTag("profile_settings_button")) {
                        Icon(Icons.Rounded.Settings, contentDescription = strings.settings)
                    }
                }
            }
        }

        // Identity Header
        item {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                GradientAvatar(
                    imageUrl = profile?.avatarUrl.orEmpty(),
                    fallbackText = profile?.displayName ?: "YT",
                    size = 86.dp,
                )
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = profile?.displayName ?: "Ytok Creator",
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                    )
                    VerifiedBadge(profile?.verified == true, size = 20.dp)
                }
                Text(
                    text = "ID: ${profile?.ytokId ?: "YT-000000"} • ${profile?.country ?: "Nepal"}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (!profile?.bio.isNullOrBlank()) {
                    Text(
                        text = profile?.bio.orEmpty(),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                }
                // Followers / Following / Likes
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                ) {
                    StatColumn(strings.followersLabel, formatCompactCount(profile?.followersCount ?: 0L))
                    StatColumn(strings.followingLabel, formatCompactCount(profile?.followingCount ?: 0L))
                    StatColumn(strings.likesLabel, formatCompactCount(profile?.likesCount ?: 0L))
                }

                // Edit & Share Profile buttons
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = { showEditDialog = true },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f).testTag("edit_profile_button"),
                    ) {
                        Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.size(6.dp))
                        Text(strings.editProfile)
                    }
                    OutlinedButton(
                        onClick = {
                            val intent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_TEXT, "Follow @${profile?.username} on Ytok (ID: ${profile?.ytokId})")
                            }
                            context.startActivity(Intent.createChooser(intent, "Share profile"))
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.size(6.dp))
                        Text("Share")
                    }
                }
            }
        }

        // Prominent Admin Control Center banner for app owner
        if (isAdmin) {
            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = YtokPink.copy(alpha = 0.16f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onOpenAdmin)
                        .testTag("admin_control_banner"),
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Rounded.AdminPanelSettings, contentDescription = null, tint = YtokPink, modifier = Modifier.size(28.dp))
                            Column {
                                Text("Admin Control Center", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text("Manage users, LIVE/Monetize locks, payouts, music, gifts & ads", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        StatusBadge("OWNER", YtokPink)
                    }
                }
            }
        }

        // Creator / Wallet / Blue Tick / Admin Quick Hub
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                item {
                    QuickHubCard(Icons.Rounded.AccountBalanceWallet, strings.wallet, YtokGlobalConfig.formatNpr(wallet.availableNpr), onOpenWallet, "hub_wallet")
                }
                item {
                    val monoSubtitle = when {
                        profile?.monetized == true -> "Approved"
                        isAdmin || meetsThresholds -> "Apply"
                        else -> "Locked (${settings.minFollowers}/${formatCompactCount(settings.minViews)})"
                    }
                    QuickHubCard(Icons.Rounded.AutoAwesome, strings.monetization, monoSubtitle, { onOpenMonetization(0) }, "hub_monetization")
                }
                item {
                    QuickHubCard(Icons.Rounded.Verified, strings.verifiedApply, if (profile?.verified == true) "Verified" else "Request", { onOpenMonetization(1) }, "hub_verification")
                }
                if (isAdmin) {
                    item {
                        QuickHubCard(Icons.Rounded.AdminPanelSettings, strings.adminPanel, "Dashboard", onOpenAdmin, "hub_admin")
                    }
                }
            }
        }

        // Content Tabs
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val tabs = listOf("Videos" to 0, "Photos" to 1, "Saved" to 2, "Drafts (${drafts.size})" to 3, "LIVE (${liveHistory.size})" to 4)
                items(tabs) { (label, idx) ->
                    FilterChip(selected = selectedTab == idx, onClick = { selectedTab = idx }, label = { Text(label) })
                }
            }
        }

        when (selectedTab) {
            0 -> {
                val videos = myPosts.filter { it.postType == "VIDEO" }
                if (videos.isEmpty()) {
                    item { EmptyStateCard(Icons.Rounded.Videocam, "No videos uploaded", "Publish your first short video from Create (+).", "Create Video", onOpenCreate) }
                } else {
                    items(videos, key = { it.id }) { p ->
                        PostManageRow(p.caption, "${p.postType} • ${p.filterName} • ${p.likesCount} likes", p.coverColorHex) {
                            vm.deletePost(p.id)
                        }
                    }
                }
            }
            1 -> {
                val photos = myPosts.filter { it.postType != "VIDEO" }
                if (photos.isEmpty()) {
                    item { EmptyStateCard(Icons.Rounded.Videocam, "No photo posts yet", "Share single photos or slideshows from Create (+).", "Create Photo", onOpenCreate) }
                } else {
                    items(photos, key = { it.id }) { p ->
                        PostManageRow(p.caption, "${p.postType} • ${p.likesCount} likes", p.coverColorHex) {
                            vm.deletePost(p.id)
                        }
                    }
                }
            }
            2 -> {
                if (savedPosts.isEmpty()) {
                    item { EmptyStateCard(Icons.Rounded.Videocam, "No saved videos", "Tap the bookmark icon on any post to save it here.") }
                } else {
                    items(savedPosts, key = { it.id }) { p ->
                        PostManageRow(p.caption, "@${p.authorUsername} • ${p.likesCount} likes", p.coverColorHex, onDelete = null)
                    }
                }
            }
            3 -> {
                if (drafts.isEmpty()) {
                    item { EmptyStateCard(Icons.Rounded.Videocam, "No drafts saved", "Save works-in-progress inside the Create studio.") }
                } else {
                    items(drafts, key = { it.id }) { d ->
                        PostManageRow(d.caption, "${d.postType} • ${d.durationSec}s draft", d.coverColorHex) {
                            vm.deleteDraft(d.id)
                        }
                    }
                }
            }
            4 -> {
                if (liveHistory.isEmpty()) {
                    item { EmptyStateCard(Icons.Rounded.Videocam, "No LIVE history yet", "Start your first LIVE room from the LIVE tab.") }
                } else {
                    items(liveHistory, key = { it.id }) { s ->
                        Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.fillMaxWidth()) {
                            Row(modifier = Modifier.padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Column {
                                    Text(s.title, style = MaterialTheme.typography.titleSmall)
                                    Text("${s.category} • ${s.giftsTotalCoins} gift coins", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                StatusBadge(s.status, if (s.status == "LIVE") YtokPink else MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }
        item { Spacer(modifier = Modifier.height(24.dp)) }
    }

    if (showEditDialog && profile != null) {
        var displayName by remember { mutableStateOf(profile.displayName) }
        var username by remember { mutableStateOf(profile.username) }
        var bio by remember { mutableStateOf(profile.bio) }
        var avatarUrl by remember { mutableStateOf(profile.avatarUrl) }
        var privateAcc by remember { mutableStateOf(profile.privateAccount) }

        val avatarPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
            if (uri != null) avatarUrl = uri.toString()
        }

        AlertDialog(
            onDismissRequest = { showEditDialog = false },
            title = { Text(strings.editProfile) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { avatarPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("Pick Profile Photo") }
                    OutlinedTextField(value = displayName, onValueChange = { displayName = it }, label = { Text("Display Name") }, singleLine = true)
                    OutlinedTextField(value = username, onValueChange = { username = it }, label = { Text("Username") }, singleLine = true)
                    OutlinedTextField(value = bio, onValueChange = { bio = it }, label = { Text("Bio") }, maxLines = 3)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Private Account")
                        Switch(checked = privateAcc, onCheckedChange = { privateAcc = it })
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    vm.updateProfile(
                        displayName = displayName,
                        username = username,
                        bio = bio,
                        avatarUrl = avatarUrl,
                        country = profile.country,
                        language = profile.language,
                        privateAccount = privateAcc,
                        context = context,
                    ) {
                        showEditDialog = false
                    }
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showEditDialog = false }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun StatColumn(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold))
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun QuickHubCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    testTag: String,
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.clickable(onClick = onClick).testTag(testTag),
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Icon(icon, contentDescription = title, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun PostManageRow(
    caption: String,
    meta: String,
    colorHex: String,
    onDelete: (() -> Unit)?,
) {
    Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .background(Brush.linearGradient(listOf(parseHexColor(colorHex), YtokObsidian)), RoundedCornerShape(10.dp)),
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(caption.ifBlank { "Ytok creation" }, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(meta, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (onDelete != null) {
                IconButton(onClick = onDelete) {
                    Icon(Icons.Rounded.Delete, contentDescription = "Delete", tint = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}
