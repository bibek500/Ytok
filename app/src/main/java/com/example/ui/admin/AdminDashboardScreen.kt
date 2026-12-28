package com.example.ui.admin

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.YtokViewModel
import com.example.core.YtokGlobalConfig
import com.example.model.UiState
import com.example.model.UserProfile
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.MetricCard
import com.example.ui.components.StatusBadge
import com.example.ui.components.VerifiedBadge
import com.example.ui.theme.YtokAmber
import com.example.ui.theme.YtokEmerald
import com.example.ui.theme.YtokLiveRed
import com.example.ui.theme.YtokPink
import com.example.ui.theme.YtokVerifiedBlue

@Composable
fun AdminDashboardScreen(
    vm: YtokViewModel,
    onBack: () -> Unit,
) {
    BackHandler { onBack() }

    val isAdmin by vm.isAdmin.collectAsStateWithLifecycle()
    val users by vm.adminAllUsers.collectAsStateWithLifecycle()
    val posts by vm.adminAllPosts.collectAsStateWithLifecycle()
    val liveState by vm.liveStreams.collectAsStateWithLifecycle()
    val liveRooms = (liveState as? UiState.Success)?.data ?: emptyList()
    val reports by vm.adminReports.collectAsStateWithLifecycle()
    val withdrawals by vm.adminWithdrawals.collectAsStateWithLifecycle()
    val monoApps by vm.adminMonetizationApps.collectAsStateWithLifecycle()
    val verApps by vm.adminVerificationApps.collectAsStateWithLifecycle()
    val settings by vm.platformSettings.collectAsStateWithLifecycle()

    var section by remember { mutableStateOf(0) } // 0=Overview, 1=Users, 2=Apps, 3=Payouts, 4=Moderation & LIVE, 5=Settings & Catalog
    var walletTargetUser by remember { mutableStateOf<UserProfile?>(null) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.statusBars),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                }
                Column {
                    Text("Admin Control Center", style = MaterialTheme.typography.headlineMedium)
                    Text("Full owner control • Enforced server-side", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }

        if (!isAdmin) {
            item {
                EmptyStateCard(
                    icon = Icons.Rounded.AdminPanelSettings,
                    title = "Admin access required",
                    subtitle = "Only verified platform administrators can view or modify global settings, approvals, payouts, and moderation queues.",
                )
            }
            return@LazyColumn
        }

        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val tabs = listOf(
                    "Overview" to 0,
                    "Users (${users.size})" to 1,
                    "Apps (${monoApps.count { it.status == "PENDING" } + verApps.count { it.status == "PENDING" }})" to 2,
                    "Payouts (${withdrawals.size})" to 3,
                    "LIVE & Mod (${liveRooms.size + reports.count { it.status == "OPEN" }})" to 4,
                    "Rules & Catalog" to 5,
                )
                items(tabs) { (label, idx) ->
                    FilterChip(selected = section == idx, onClick = { section = idx }, label = { Text(label) })
                }
            }
        }

        when (section) {
            0 -> {
                item {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        MetricCard("Total Users", users.size.toString(), YtokPink, Modifier.weight(1f))
                        MetricCard("All Posts", posts.size.toString(), YtokVerifiedBlue, Modifier.weight(1f))
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        MetricCard("Active LIVE", liveRooms.size.toString(), YtokLiveRed, Modifier.weight(1f))
                        MetricCard("Open Reports", reports.count { it.status == "OPEN" }.toString(), YtokAmber, Modifier.weight(1f))
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        MetricCard("Pending Apps", (monoApps.count { it.status == "PENDING" } + verApps.count { it.status == "PENDING" }).toString(), YtokVerifiedBlue, Modifier.weight(1f))
                        MetricCard("Pending Payouts", withdrawals.count { it.status == "PENDING_REVIEW" }.toString(), YtokEmerald, Modifier.weight(1f))
                    }
                }
                item {
                    Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("LIVE & Monetization Lock Rules", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text("Min Followers: ${settings.minFollowers} • Min Eligible Views: ${settings.minViews}", style = MaterialTheme.typography.bodySmall)
                            Text("Min Withdrawal: NPR ${settings.minWithdrawalNpr} • Rate / 1K Views: NPR ${settings.revenueRatePer1kViewsNpr}", style = MaterialTheme.typography.bodySmall)
                            Text("Coin Price: NPR ${settings.coinPriceNprPer100} / 100 coins", style = MaterialTheme.typography.bodySmall)
                            OutlinedButton(onClick = { section = 5 }, modifier = Modifier.fillMaxWidth()) {
                                Text("Edit Rules, Music, Gifts & Ads")
                            }
                        }
                    }
                }
            }

            1 -> {
                items(users, key = { it.userId }) { u ->
                    Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("${u.displayName} (@${u.username})", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                                VerifiedBadge(u.verified, size = 15.dp)
                                if (u.monetized) StatusBadge("UNLOCKED", YtokEmerald)
                                if (u.suspended) StatusBadge("SUSPENDED", MaterialTheme.colorScheme.error)
                            }
                            Text(
                                "ID: ${u.ytokId} • ${u.followersCount} followers • ${u.totalViews} views • ${u.country}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                item {
                                    OutlinedButton(onClick = { vm.adminSetUserMonetized(u.userId, !u.monetized) }) {
                                        Text(if (u.monetized) "Lock LIVE/Monetize" else "Unlock LIVE/Monetize")
                                    }
                                }
                                item {
                                    OutlinedButton(onClick = { vm.adminSetUserVerified(u.userId, !u.verified) }) {
                                        Text(if (u.verified) "Remove Tick" else "Blue Tick")
                                    }
                                }
                                item {
                                    OutlinedButton(onClick = { vm.adminSetUserSuspended(u.userId, !u.suspended) }) {
                                        Text(if (u.suspended) "Restore" else "Suspend")
                                    }
                                }
                                item {
                                    OutlinedButton(onClick = { walletTargetUser = u }) {
                                        Text("Adjust Wallet")
                                    }
                                }
                            }
                        }
                    }
                }
            }

            2 -> {
                item { Text("Monetization Applications", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }
                if (monoApps.isEmpty()) {
                    item { Text("No monetization applications yet.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                }
                items(monoApps, key = { it.id }) { a ->
                    Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("@${a.username} • ${a.paymentMethod}", style = MaterialTheme.typography.titleSmall)
                                StatusBadge(a.status, if (a.status == "APPROVED") YtokEmerald else YtokAmber)
                            }
                            Text("Followers: ${a.followersAtApply} • Views: ${a.viewsAtApply} • KYC: ${a.identityNote}", style = MaterialTheme.typography.bodySmall)
                            if (a.status == "PENDING") {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(onClick = { vm.adminReviewMonetization(a, "APPROVED", "Approved by Ytok Admin") }) { Text("Approve") }
                                    OutlinedButton(onClick = { vm.adminReviewMonetization(a, "REJECTED", "Does not meet requirements yet") }) { Text("Reject") }
                                }
                            }
                        }
                    }
                }
                item { Text("Blue Badge Applications", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }
                if (verApps.isEmpty()) {
                    item { Text("No blue tick applications yet.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                }
                items(verApps, key = { it.id }) { v ->
                    Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("@${v.username} • ${v.category}", style = MaterialTheme.typography.titleSmall)
                                StatusBadge(v.status, if (v.status == "APPROVED") YtokVerifiedBlue else YtokAmber)
                            }
                            Text(v.reason, style = MaterialTheme.typography.bodySmall)
                            if (v.status == "PENDING") {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(onClick = { vm.adminReviewVerification(v, "APPROVED", "Verified authentic account") }) { Text("Grant Blue Tick") }
                                    OutlinedButton(onClick = { vm.adminReviewVerification(v, "REJECTED", "Insufficient verification info") }) { Text("Reject") }
                                }
                            }
                        }
                    }
                }
            }

            3 -> {
                if (withdrawals.isEmpty()) {
                    item { Text("No withdrawal requests yet.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                }
                items(withdrawals, key = { it.id }) { w ->
                    Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("@${w.username} • ${YtokGlobalConfig.formatNpr(w.amountNpr)}", style = MaterialTheme.typography.titleSmall)
                                StatusBadge(w.status.replace("_", " "), YtokAmber)
                            }
                            Text("${w.method} • ${w.accountLabel}", style = MaterialTheme.typography.bodySmall)
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                OutlinedButton(onClick = { vm.adminReviewWithdrawal(w, "APPROVED_AWAITING_PAYOUT", "Queued for gateway payout") }) { Text("Approve") }
                                Button(onClick = { vm.adminReviewWithdrawal(w, "PAID_CONFIRMED", "Gateway payout confirmed") }) { Text("Mark Paid") }
                                OutlinedButton(onClick = { vm.adminReviewWithdrawal(w, "REJECTED", "Rejected by Admin") }) { Text("Reject") }
                            }
                        }
                    }
                }
            }

            4 -> {
                item { Text("Active LIVE Streams (${liveRooms.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }
                if (liveRooms.isEmpty()) {
                    item { Text("No active LIVE streams right now.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                }
                items(liveRooms, key = { it.id }) { s ->
                    Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.fillMaxWidth()) {
                        Row(modifier = Modifier.padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("${s.title} (@${s.hostUsername})", style = MaterialTheme.typography.titleSmall, maxLines = 1)
                                Text("${s.viewerCount} watching • ${s.giftsTotalCoins} gift coins", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            OutlinedButton(onClick = { vm.adminEndLiveStream(s.id) }) { Text("End LIVE") }
                        }
                    }
                }

                item { Text("Reports Queue", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }
                items(reports, key = { it.id }) { r ->
                    Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("${r.targetType}: ${r.reason}", style = MaterialTheme.typography.titleSmall)
                                StatusBadge(r.status, if (r.status == "OPEN") YtokAmber else YtokEmerald)
                            }
                            Text("Target ID: ${r.targetId} ${r.details}", style = MaterialTheme.typography.bodySmall)
                            if (r.status == "OPEN") {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(onClick = {
                                        if (r.targetType == "POST") vm.adminRemovePost(r.targetId, true)
                                        if (r.targetType == "LIVE") vm.adminEndLiveStream(r.targetId)
                                        vm.adminResolveReport(r, "RESOLVED")
                                    }) { Text("Action & Resolve") }
                                    OutlinedButton(onClick = { vm.adminResolveReport(r, "DISMISSED") }) { Text("Dismiss") }
                                }
                            }
                        }
                    }
                }

                item { Text("All Posts (${posts.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }
                items(posts, key = { it.id }) { p ->
                    Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.fillMaxWidth()) {
                        Row(modifier = Modifier.padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Text("@${p.authorUsername}: ${p.caption}", style = MaterialTheme.typography.bodyMedium, maxLines = 1, modifier = Modifier.weight(1f))
                                    if (p.removed) StatusBadge("REMOVED", MaterialTheme.colorScheme.error)
                                }
                            }
                            OutlinedButton(onClick = { vm.adminRemovePost(p.id, !p.removed) }) {
                                Text(if (p.removed) "Restore" else "Remove")
                            }
                        }
                    }
                }
            }

            5 -> {
                item { PlatformSettingsEditor(settings = settings, onSave = { vm.adminSaveSettings(it) }) }
                item { AdminCatalogManager(vm = vm) }
            }
        }
        item { Spacer(modifier = Modifier.height(24.dp)) }
    }

    walletTargetUser?.let { target ->
        var nprText by remember(target.userId) { mutableStateOf("0") }
        var coinsText by remember(target.userId) { mutableStateOf("100") }
        var reasonText by remember(target.userId) { mutableStateOf("Admin bonus / adjustment") }
        AlertDialog(
            onDismissRequest = { walletTargetUser = null },
            title = { Text("Adjust Wallet: @${target.username}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(nprText, { nprText = it }, label = { Text("Add NPR") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
                    OutlinedTextField(coinsText, { coinsText = it }, label = { Text("Add Coins") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true)
                    OutlinedTextField(reasonText, { reasonText = it }, label = { Text("Note / Reason") }, singleLine = true)
                }
            },
            confirmButton = {
                Button(onClick = {
                    val addNpr = nprText.toDoubleOrNull() ?: 0.0
                    val addCoins = coinsText.toLongOrNull() ?: 0L
                    vm.adminCreditWallet(target.userId, addNpr, addCoins, reasonText)
                    walletTargetUser = null
                }) { Text("Apply") }
            },
            dismissButton = { TextButton(onClick = { walletTargetUser = null }) { Text("Cancel") } },
        )
    }
}
