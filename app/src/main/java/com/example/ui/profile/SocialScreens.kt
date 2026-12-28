package com.example.ui.profile

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Chat
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.YtokViewModel
import com.example.core.formatRelativeTime
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.StatusBadge
import com.example.ui.theme.YtokPink
import com.example.ui.theme.YtokWhite

@Composable
fun NotificationsScreen(
    vm: YtokViewModel,
    onBack: () -> Unit,
) {
    BackHandler { onBack() }
    val notifs by vm.notifications.collectAsStateWithLifecycle()

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.statusBars),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                }
                Text("Notifications", style = MaterialTheme.typography.headlineMedium)
            }
        }
        if (notifs.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Rounded.Notifications,
                    title = "You're all caught up",
                    subtitle = "New followers, likes, comments, LIVE alerts, gifts, and admin updates appear here in real time.",
                )
            }
        } else {
            items(notifs, key = { it.id }) { n ->
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = if (n.read) MaterialTheme.colorScheme.surfaceContainer else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                    modifier = Modifier.fillMaxWidth().clickable {
                        if (!n.read) vm.markNotificationRead(n.id)
                    },
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text(n.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            StatusBadge(n.type, MaterialTheme.colorScheme.primary)
                        }
                        Text(n.body, style = MaterialTheme.typography.bodyMedium)
                        Text(formatRelativeTime(n.createdAt), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

@Composable
fun MessagesScreen(
    vm: YtokViewModel,
    initialPeerUid: String? = null,
    initialPeerName: String? = null,
    onBack: () -> Unit,
) {
    val convs by vm.conversations.collectAsStateWithLifecycle()
    var activePeerUid by remember(initialPeerUid) { mutableStateOf(initialPeerUid) }
    var activePeerName by remember(initialPeerName) { mutableStateOf(initialPeerName ?: "Creator") }

    val peerUid = activePeerUid
    if (peerUid != null) {
        BackHandler {
            if (initialPeerUid != null) onBack() else activePeerUid = null
        }
        ChatThreadScreen(
            vm = vm,
            otherUid = peerUid,
            otherName = activePeerName,
            onBack = { if (initialPeerUid != null) onBack() else activePeerUid = null },
        )
        return
    }

    BackHandler { onBack() }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.statusBars),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                }
                Text("Direct Messages", style = MaterialTheme.typography.headlineMedium)
            }
        }
        if (convs.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Rounded.Chat,
                    title = "No messages yet",
                    subtitle = "Tap Msg on any creator in Discover to start a private real-time conversation.",
                )
            }
        } else {
            items(convs, key = { it.id }) { conv ->
                val other = conv.participantUids.firstOrNull { it != vm.currentUserId } ?: ""
                val otherDisplay = conv.participantNames[other] ?: "Ytok Creator"
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth().clickable {
                        activePeerUid = other
                        activePeerName = otherDisplay
                    },
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(otherDisplay, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text(formatRelativeTime(conv.updatedAt), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text(conv.lastMessage, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                    }
                }
            }
        }
    }
}

@Composable
private fun ChatThreadScreen(
    vm: YtokViewModel,
    otherUid: String,
    otherName: String,
    onBack: () -> Unit,
) {
    val convId = remember(vm.currentUserId, otherUid) {
        val sorted = listOf(vm.currentUserId, otherUid).sorted()
        "${sorted[0]}_${sorted[1]}"
    }
    val messages by vm.observeMessages(convId).collectAsStateWithLifecycle(initialValue = emptyList())
    var input by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.statusBars)
            .windowInsetsPadding(WindowInsets.navigationBars),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
            }
            Text(otherName, style = MaterialTheme.typography.titleLarge)
        }
        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth().padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(vertical = 8.dp),
        ) {
            items(messages, key = { it.id }) { m ->
                val mine = m.senderId == vm.currentUserId
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = if (mine) Arrangement.End else Arrangement.Start) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = if (mine) YtokPink else MaterialTheme.colorScheme.surfaceContainer,
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                            Text(m.text, color = if (mine) YtokWhite else MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.bodyMedium)
                            Text(formatRelativeTime(m.createdAt), color = (if (mine) YtokWhite else MaterialTheme.colorScheme.onSurfaceVariant).copy(alpha = 0.72f), style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedTextField(
                value = input,
                onValueChange = { input = it },
                placeholder = { Text("Write a message...") },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = {
                if (input.isNotBlank()) {
                    vm.sendMessage(otherUid, otherName, input)
                    input = ""
                }
            }) {
                Icon(Icons.Rounded.Send, contentDescription = "Send message", tint = MaterialTheme.colorScheme.primary)
            }
        }
    }
}
