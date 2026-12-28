package com.example.ui.wallet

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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.HourglassEmpty
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.YtokViewModel
import com.example.core.YtokGlobalConfig
import com.example.core.formatCompactCount
import com.example.model.UiState
import com.example.ui.components.MetricCard
import com.example.ui.components.StatusBadge
import com.example.ui.theme.YtokAmber
import com.example.ui.theme.YtokEmerald
import com.example.ui.theme.YtokVerifiedBlue

@Composable
fun MonetizationScreen(
    vm: YtokViewModel,
    initialTab: Int = 0,
    onBack: () -> Unit,
) {
    BackHandler { onBack() }

    val profileState by vm.profileState.collectAsStateWithLifecycle()
    val profile = (profileState as? UiState.Success)?.data
    val settings by vm.platformSettings.collectAsStateWithLifecycle()
    val isAdmin by vm.isAdmin.collectAsStateWithLifecycle()
    val wallet by vm.wallet.collectAsStateWithLifecycle()
    val monoApps by vm.myMonetizationApps.collectAsStateWithLifecycle()
    val verApps by vm.myVerificationApps.collectAsStateWithLifecycle()

    var selectedTab by remember { mutableStateOf(initialTab) } // 0 = Monetization, 1 = Blue Tick
    var identityNote by remember { mutableStateOf("") }
    var paymentMethod by remember { mutableStateOf("ESEWA") }
    var guidelinesAccepted by remember { mutableStateOf(false) }

    var verCategory by remember { mutableStateOf("Creator") }
    var verReason by remember { mutableStateOf("") }
    var verPortfolio by remember { mutableStateOf("") }

    val followers = profile?.followersCount ?: 0L
    val views = profile?.totalViews ?: 0L
    val followersProgress = (followers.toFloat() / settings.minFollowers.coerceAtLeast(1L).toFloat()).coerceIn(0f, 1f)
    val viewsProgress = (views.toFloat() / settings.minViews.coerceAtLeast(1L).toFloat()).coerceIn(0f, 1f)
    val meetsThresholds = followers >= settings.minFollowers && views >= settings.minViews
    val canApply = isAdmin || meetsThresholds

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.statusBars),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                }
                Column {
                    Text("Creator Center", style = MaterialTheme.typography.headlineMedium)
                    Text("Monetization eligibility & Blue Verified Badge", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = selectedTab == 0, onClick = { selectedTab = 0 }, label = { Text("Monetization") })
                FilterChip(selected = selectedTab == 1, onClick = { selectedTab = 1 }, label = { Text("Blue Verified Badge") })
            }
        }

        if (selectedTab == 0) {
            item {
                val statusLabel = when {
                    profile?.monetized == true -> "APPROVED"
                    monoApps.any { it.status == "PENDING" } -> "PENDING REVIEW"
                    meetsThresholds -> "ELIGIBLE TO APPLY"
                    else -> "NOT ELIGIBLE YET"
                }
                val statusColor = when {
                    profile?.monetized == true -> YtokEmerald
                    monoApps.any { it.status == "PENDING" } -> YtokAmber
                    meetsThresholds -> YtokVerifiedBlue
                    else -> MaterialTheme.colorScheme.primary
                }
                Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("Monetization Status", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            StatusBadge(statusLabel, statusColor)
                        }
                        Text(
                            "Admin-configured revenue rate: ${if (settings.revenueRatePer1kViewsNpr > 0.0) "NPR ${settings.revenueRatePer1kViewsNpr} / 1K eligible views" else "Pending admin configuration (no automatic rate assumed)"}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            item {
                Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("Eligibility Requirements (Admin Configurable)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        ProgressRow("Followers", "$followers / ${settings.minFollowers}", followersProgress, followers >= settings.minFollowers)
                        ProgressRow("Eligible Video Views", "${formatCompactCount(views)} / ${formatCompactCount(settings.minViews)}", viewsProgress, views >= settings.minViews)
                        Text(
                            "• Account must follow Ytok community guidelines\n• Identity & payment verification required\n• Admin reviews every monetization application",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            item {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    MetricCard("Video Earnings", YtokGlobalConfig.formatNpr(wallet.videoEarningsNpr), YtokEmerald, Modifier.weight(1f))
                    MetricCard("LIVE Gifts", YtokGlobalConfig.formatNpr(wallet.giftEarningsNpr), MaterialTheme.colorScheme.primary, Modifier.weight(1f))
                }
            }

            if (profile?.monetized != true) {
                if (!canApply) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            modifier = Modifier.fillMaxWidth().testTag("monetization_locked_card"),
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Icon(Icons.Rounded.Lock, contentDescription = null, tint = YtokAmber)
                                    Text("Monetization Option Locked", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                }
                                Text(
                                    "Reach ${settings.minFollowers} followers and ${formatCompactCount(settings.minViews)} eligible views to unlock the Monetization application and Go LIVE studio.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    "Remaining: ${(settings.minFollowers - followers).coerceAtLeast(0L)} followers • ${formatCompactCount((settings.minViews - views).coerceAtLeast(0L))} views",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = YtokAmber,
                                )
                            }
                        }
                    }
                } else {
                    item {
                        Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text("Apply for Monetization", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                OutlinedTextField(
                                    value = identityNote,
                                    onValueChange = { identityNote = it },
                                    label = { Text("Identity / Citizenship / KYC Note") },
                                    placeholder = { Text("e.g., Ready to verify with govt ID") },
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                Text("Preferred Payout Method", style = MaterialTheme.typography.labelLarge)
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    items(listOf("ESEWA", "KHALTI", "FONEPAY", "BANK_TRANSFER", "INTERNATIONAL")) { m ->
                                        FilterChip(selected = paymentMethod == m, onClick = { paymentMethod = m }, label = { Text(m.replace("_", " ")) })
                                    }
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Checkbox(checked = guidelinesAccepted, onCheckedChange = { guidelinesAccepted = it })
                                    Text("I agree to Ytok Community Guidelines & original content rules.", style = MaterialTheme.typography.bodySmall)
                                }
                                Button(
                                    onClick = {
                                        if (!guidelinesAccepted) {
                                            vm.showToast("Please accept community guidelines first")
                                        } else {
                                            vm.applyMonetization(identityNote, paymentMethod) { identityNote = "" }
                                        }
                                    },
                                    enabled = identityNote.isNotBlank(),
                                    modifier = Modifier.fillMaxWidth().testTag("apply_monetization_button"),
                                ) {
                                    Text("Submit Application for Admin Review")
                                }
                            }
                        }
                    }
                }
            }

            if (monoApps.isNotEmpty()) {
                item {
                    Text("Your Applications", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                }
                items(monoApps, key = { it.id }) { app ->
                    Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.fillMaxWidth()) {
                        Row(modifier = Modifier.padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Payment: ${app.paymentMethod}", style = MaterialTheme.typography.titleSmall)
                                Text(app.adminNote.ifBlank { "Awaiting admin decision" }, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            StatusBadge(app.status, if (app.status == "APPROVED") YtokEmerald else YtokAmber)
                        }
                    }
                }
            }
        } else {
            // Blue Verified Badge Tab
            item {
                Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Rounded.Verified, contentDescription = null, tint = YtokVerifiedBlue)
                            Text("Blue Verified Badge", style = MaterialTheme.typography.titleLarge)
                        }
                        Text(
                            if (profile?.verified == true) "Your account is verified! The blue tick appears beside @${profile.username} across Ytok."
                            else "Apply for authenticity verification. Ytok admins review every request based on authenticity, notable presence, and guideline compliance.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            if (profile?.verified != true) {
                item {
                    Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("Verification Application", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(listOf("Creator", "Artist", "Journalist", "Business", "Educator", "Public Figure")) { c ->
                                    FilterChip(selected = verCategory == c, onClick = { verCategory = c }, label = { Text(c) })
                                }
                            }
                            OutlinedTextField(
                                value = verReason,
                                onValueChange = { verReason = it },
                                label = { Text("Why should this account be verified?") },
                                minLines = 2,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            OutlinedTextField(
                                value = verPortfolio,
                                onValueChange = { verPortfolio = it },
                                label = { Text("Reference link / press / website (optional)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Button(
                                onClick = {
                                    vm.applyVerification(verCategory, verReason, verPortfolio) {
                                        verReason = ""
                                        verPortfolio = ""
                                    }
                                },
                                modifier = Modifier.fillMaxWidth().testTag("apply_verification_button"),
                            ) {
                                Text("Submit Blue Tick Request")
                            }
                        }
                    }
                }
            }
            if (verApps.isNotEmpty()) {
                items(verApps, key = { it.id }) { app ->
                    Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.fillMaxWidth()) {
                        Row(modifier = Modifier.padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("${app.category} • @${app.username}", style = MaterialTheme.typography.titleSmall)
                                Text(app.adminNote.ifBlank { app.reason }, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2)
                            }
                            StatusBadge(app.status, if (app.status == "APPROVED") YtokVerifiedBlue else YtokAmber)
                        }
                    }
                }
            }
        }
        item { Spacer(modifier = Modifier.height(24.dp)) }
    }
}

@Composable
private fun ProgressRow(
    label: String,
    valueText: String,
    progress: Float,
    met: Boolean,
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(
                    imageVector = if (met) Icons.Rounded.CheckCircle else Icons.Rounded.HourglassEmpty,
                    contentDescription = null,
                    tint = if (met) YtokEmerald else YtokAmber,
                )
                Text(label, style = MaterialTheme.typography.titleSmall)
            }
            Text(valueText, style = MaterialTheme.typography.labelSmall)
        }
        LinearProgressIndicator(
            progress = { progress },
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
