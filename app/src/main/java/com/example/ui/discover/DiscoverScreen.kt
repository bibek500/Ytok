package com.example.ui.discover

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Tag
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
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
import com.example.ui.components.YtokHeaderRow
import com.example.ui.theme.YtokCyan
import com.example.ui.theme.YtokEmerald
import com.example.ui.theme.YtokObsidian
import com.example.ui.theme.YtokPink
import com.example.ui.theme.YtokWhite

@Composable
fun DiscoverScreen(
    vm: YtokViewModel,
    strings: YtokStrings,
    onOpenMessageWith: (uid: String, displayName: String) -> Unit,
    onOpenCreate: () -> Unit,
) {
    val countryName by vm.countryName.collectAsStateWithLifecycle()
    val feedState by vm.feedPosts.collectAsStateWithLifecycle()
    val users by vm.discoverUsers.collectAsStateWithLifecycle()
    val followingRefs by vm.followingRefs.collectAsStateWithLifecycle()
    val tracks by vm.musicTracks.collectAsStateWithLifecycle()

    val followingIds = remember(followingRefs) { followingRefs.map { it.targetId }.toSet() }
    val posts = (feedState as? UiState.Success)?.data ?: emptyList()

    var query by remember { mutableStateOf("") }
    var selectedSection by remember { mutableStateOf(0) } // 0 = All, 1 = Creators, 2 = Music, 3 = Tags
    var selectedMusicLang by remember { mutableStateOf("All") }
    var showCountryDialog by remember { mutableStateOf(false) }
    var showAddSoundDialog by remember { mutableStateOf(false) }

    val filteredUsers = remember(users, query) {
        val q = query.trim().lowercase()
        users.filter { it.userId != vm.currentUserId && (q.isEmpty() || it.username.lowercase().contains(q) || it.displayName.lowercase().contains(q)) }
    }
    val filteredPosts = remember(posts, query, countryName) {
        val q = query.trim().lowercase()
        posts.filter {
            q.isEmpty() ||
                it.caption.lowercase().contains(q) ||
                it.authorUsername.lowercase().contains(q) ||
                it.hashtags.any { t -> t.contains(q) } ||
                it.musicTitle.lowercase().contains(q)
        }
    }
    val filteredTracks = remember(tracks, query, selectedMusicLang) {
        val q = query.trim().lowercase()
        tracks.filter {
            (selectedMusicLang == "All" || it.language.equals(selectedMusicLang, ignoreCase = true) || (selectedMusicLang == "Original" && it.licenseType == "ORIGINAL_SOUND")) &&
                (q.isEmpty() || it.title.lowercase().contains(q) || it.artist.lowercase().contains(q))
        }
    }
    val topHashtags = remember(posts) {
        posts.flatMap { it.hashtags }
            .groupingBy { it }
            .eachCount()
            .entries
            .sortedByDescending { it.value }
            .take(12)
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.statusBars),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            YtokHeaderRow(
                title = strings.navDiscover,
                subtitle = "Explore $countryName & global trends",
                trailing = {
                    Surface(
                        shape = RoundedCornerShape(50.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier
                            .clip(RoundedCornerShape(50.dp))
                            .clickable { showCountryDialog = true }
                            .testTag("discover_country_chip"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(Icons.Rounded.Language, contentDescription = "Select country", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                            Text(countryName, style = MaterialTheme.typography.labelMedium)
                        }
                    }
                },
            )
        }

        item {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text(strings.searchPlaceholder) },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = "Search") },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("discover_search_input"),
            )
        }

        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val tabs = listOf("All" to 0, "Creators" to 1, strings.musicLibrary to 2, "Hashtags" to 3)
                items(tabs) { (label, idx) ->
                    FilterChip(
                        selected = selectedSection == idx,
                        onClick = { selectedSection = idx },
                        label = { Text(label) },
                    )
                }
            }
        }

        // Trending Hashtags / Challenges
        if (selectedSection == 0 || selectedSection == 3) {
            item {
                Text("Trending Challenges & Tags", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(8.dp))
                val defaultTags = listOf("ytoknepal" to 0, "kathmandu" to 0, "everest" to 0, "nepalidance" to 0, "globalcreators" to 0)
                val showTags = if (topHashtags.isNotEmpty()) topHashtags.map { it.key to it.value } else defaultTags
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(showTags) { (tag, count) ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { query = tag },
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(Icons.Rounded.Tag, contentDescription = null, tint = YtokPink, modifier = Modifier.size(16.dp))
                                Text(tag, style = MaterialTheme.typography.labelLarge)
                                if (count > 0) {
                                    Text(formatCompactCount(count.toLong()), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Suggested Creators
        if (selectedSection == 0 || selectedSection == 1) {
            item {
                Text("Creators", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
            if (filteredUsers.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Rounded.VerifiedUser,
                        title = "No matching creators yet",
                        subtitle = "As creators sign up with Google on Ytok, they appear here for discovery and messaging.",
                    )
                }
            } else {
                items(filteredUsers, key = { it.userId }) { creator ->
                    val isFollowing = creator.userId in followingIds
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier.weight(1f),
                            ) {
                                GradientAvatar(
                                    imageUrl = creator.avatarUrl,
                                    fallbackText = creator.displayName.ifBlank { creator.username },
                                    size = 46.dp,
                                )
                                Column {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text(creator.displayName, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        VerifiedBadge(creator.verified, size = 14.dp)
                                    }
                                    Text(
                                        "@${creator.username} • ${formatCompactCount(creator.followersCount)} followers",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                TextButton(onClick = { onOpenMessageWith(creator.userId, creator.displayName) }) {
                                    Text("Msg")
                                }
                                Button(
                                    onClick = { vm.toggleFollow(creator.userId, creator.username, isFollowing) },
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (isFollowing) MaterialTheme.colorScheme.surfaceContainerHigh else MaterialTheme.colorScheme.primary,
                                        contentColor = if (isFollowing) MaterialTheme.colorScheme.onSurface else YtokWhite,
                                    ),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                ) {
                                    Text(if (isFollowing) strings.following else strings.follow, style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Licensed Music Library
        if (selectedSection == 0 || selectedSection == 2) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text(strings.musicLibrary, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(
                            "Licensed, royalty-free & original sounds only",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    IconButton(onClick = { showAddSoundDialog = true }) {
                        Icon(Icons.Rounded.Add, contentDescription = "Add original sound", tint = MaterialTheme.colorScheme.primary)
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(listOf("All", "Nepali", "Hindi", "English", "International", "Original")) { lang ->
                        FilterChip(
                            selected = selectedMusicLang == lang,
                            onClick = { selectedMusicLang = lang },
                            label = { Text(lang) },
                        )
                    }
                }
            }
            if (filteredTracks.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Rounded.LibraryMusic,
                        title = "Music catalog ready",
                        subtitle = "Add your own original sound above or configure licensed tracks via the Admin Dashboard. Commercial songs require proper licensing and territory rights.",
                        actionLabel = "Add Original Sound",
                        onAction = { showAddSoundDialog = true },
                    )
                }
            } else {
                items(filteredTracks, key = { it.id }) { track ->
                    val badgeColor = when (track.licenseType) {
                        "ROYALTY_FREE" -> YtokEmerald
                        "LICENSED" -> YtokCyan
                        else -> YtokPink
                    }
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(46.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(parseHexColor(track.accentColorHex)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(Icons.Rounded.MusicNote, contentDescription = null, tint = YtokWhite)
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(track.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("${track.artist} • ${track.language} • ${track.territories}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            StatusBadge(track.licenseType.replace("_", " "), badgeColor)
                        }
                    }
                }
            }
        }

        // Video & Photo Results
        if (selectedSection == 0) {
            item {
                Text("Recent Posts (${filteredPosts.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
            if (filteredPosts.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Rounded.Search,
                        title = "No posts found",
                        subtitle = "Publish a video, photo, or slideshow to populate Discover.",
                        actionLabel = strings.navCreate,
                        onAction = onOpenCreate,
                    )
                }
            } else {
                items(filteredPosts.chunked(2)) { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        pair.forEach { post ->
                            val c = parseHexColor(post.coverColorHex)
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(170.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(Brush.verticalGradient(listOf(c.copy(alpha = 0.85f), YtokObsidian)))
                                        .padding(12.dp),
                                ) {
                                    StatusBadge(post.postType, YtokWhite, modifier = Modifier.align(Alignment.TopStart))
                                    Column(modifier = Modifier.align(Alignment.BottomStart)) {
                                        Text(
                                            post.caption.ifBlank { "Ytok creation" },
                                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                            color = YtokWhite,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Icon(Icons.Rounded.Favorite, contentDescription = null, tint = YtokPink, modifier = Modifier.size(13.dp))
                                            Text("${formatCompactCount(post.likesCount)} • @${post.authorUsername}", style = MaterialTheme.typography.labelSmall, color = YtokWhite.copy(alpha = 0.8f), maxLines = 1)
                                        }
                                    }
                                }
                            }
                        }
                        if (pair.size == 1) Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(24.dp)) }
    }

    if (showCountryDialog) {
        AlertDialog(
            onDismissRequest = { showCountryDialog = false },
            title = { Text("Select Country & Currency") },
            text = {
                LazyColumn(modifier = Modifier.height(280.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(YtokGlobalConfig.countries) { c ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (c.name == countryName) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    vm.setCountry(c.name)
                                    showCountryDialog = false
                                },
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column {
                                    Text("${c.name} (${c.currency})", style = MaterialTheme.typography.titleSmall)
                                    Text(c.timezone, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Text(c.symbol, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showCountryDialog = false }) { Text("Close") }
            },
        )
    }

    if (showAddSoundDialog) {
        var title by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddSoundDialog = false },
            title = { Text("Create Original Sound") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Only submit sounds you own the rights to distribute.", style = MaterialTheme.typography.bodySmall)
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Sound Title") }, singleLine = true)
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (title.isNotBlank()) {
                            vm.createOriginalSound(title)
                            showAddSoundDialog = false
                        }
                    },
                ) { Text("Add Sound") }
            },
            dismissButton = {
                TextButton(onClick = { showAddSoundDialog = false }) { Text("Cancel") }
            },
        )
    }
}
