package com.example.ui.admin

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material3.Button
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.YtokViewModel
import com.example.model.PlatformSettings

@Composable
internal fun PlatformSettingsEditor(
    settings: PlatformSettings,
    onSave: (PlatformSettings) -> Unit,
) {
    var minFollowers by remember(settings) { mutableStateOf(settings.minFollowers.toString()) }
    var minViews by remember(settings) { mutableStateOf(settings.minViews.toString()) }
    var minWithdraw by remember(settings) { mutableStateOf(settings.minWithdrawalNpr.toString()) }
    var ratePer1k by remember(settings) { mutableStateOf(settings.revenueRatePer1kViewsNpr.toString()) }
    var coinPrice by remember(settings) { mutableStateOf(settings.coinPriceNprPer100.toString()) }

    Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("LIVE & Monetization Thresholds", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(
                "Regular users cannot start LIVE or apply for monetization until they hit BOTH goals below.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            OutlinedTextField(minFollowers, { minFollowers = it }, label = { Text("Min Followers (default 500)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(minViews, { minViews = it }, label = { Text("Min Eligible Views (default 10000)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(minWithdraw, { minWithdraw = it }, label = { Text("Min Withdrawal (NPR)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(ratePer1k, { ratePer1k = it }, label = { Text("Revenue Rate NPR / 1K Views") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(coinPrice, { coinPrice = it }, label = { Text("Coin Price (NPR per 100)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.fillMaxWidth())
            Button(
                onClick = {
                    onSave(
                        settings.copy(
                            minFollowers = minFollowers.toLongOrNull() ?: 500L,
                            minViews = minViews.toLongOrNull() ?: 10_000L,
                            minWithdrawalNpr = minWithdraw.toLongOrNull() ?: 1_000L,
                            revenueRatePer1kViewsNpr = ratePer1k.toDoubleOrNull() ?: 0.0,
                            coinPriceNprPer100 = coinPrice.toLongOrNull() ?: 150L,
                        )
                    )
                },
                modifier = Modifier.fillMaxWidth().testTag("admin_save_settings_button"),
            ) { Text("Save Global Rules") }
        }
    }
}

@Composable
internal fun AdminCatalogManager(vm: YtokViewModel) {
    val tracks by vm.musicTracks.collectAsStateWithLifecycle()
    val gifts by vm.gifts.collectAsStateWithLifecycle()
    val ads by vm.ads.collectAsStateWithLifecycle()

    var trackTitle by remember { mutableStateOf("") }
    var trackArtist by remember { mutableStateOf("") }
    var giftName by remember { mutableStateOf("") }
    var giftCost by remember { mutableStateOf("20") }
    var adTitle by remember { mutableStateOf("") }
    var adSponsor by remember { mutableStateOf("") }

    Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Licensed Music Library (${tracks.size})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            OutlinedTextField(trackTitle, { trackTitle = it }, label = { Text("Track Title") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(trackArtist, { trackArtist = it }, label = { Text("Artist / Label") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            Button(onClick = {
                if (trackTitle.isNotBlank()) {
                    vm.adminAddMusicTrack(trackTitle, trackArtist.ifBlank { "Ytok Studio" }, "Nepali", "LICENSED", "Global")
                    trackTitle = ""; trackArtist = ""
                }
            }) { Text("Add Licensed Track") }
            tracks.take(6).forEach { t ->
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("${t.title} — ${t.artist}", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                    IconButton(onClick = { vm.adminDeleteMusicTrack(t.id) }) {
                        Icon(Icons.Rounded.Delete, contentDescription = "Delete track", tint = MaterialTheme.colorScheme.error)
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
            Text("Virtual Gifts (${gifts.size})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(giftName, { giftName = it }, label = { Text("Gift Name") }, singleLine = true, modifier = Modifier.weight(1f))
                OutlinedTextField(giftCost, { giftCost = it }, label = { Text("Coins") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(0.5f))
            }
            Button(onClick = {
                if (giftName.isNotBlank()) {
                    vm.adminAddGift(giftName, "Global", giftCost.toLongOrNull() ?: 20L)
                    giftName = ""
                }
            }) { Text("Add Gift") }
            gifts.take(8).forEach { g ->
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("${g.name} (${g.coinCost} coins)", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                    IconButton(onClick = { vm.adminDeleteGift(g.id) }) {
                        Icon(Icons.Rounded.Delete, contentDescription = "Delete gift", tint = MaterialTheme.colorScheme.error)
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
            Text("Sponsored Ads (${ads.size})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(adTitle, { adTitle = it }, label = { Text("Headline") }, singleLine = true, modifier = Modifier.weight(1f))
                OutlinedTextField(adSponsor, { adSponsor = it }, label = { Text("Sponsor") }, singleLine = true, modifier = Modifier.weight(1f))
            }
            Button(onClick = {
                if (adTitle.isNotBlank() && adSponsor.isNotBlank()) {
                    vm.adminAddAd(adTitle, adSponsor, "Explore", "Global")
                    adTitle = ""; adSponsor = ""
                }
            }) { Text("Publish Ad Slot") }
            ads.forEach { a ->
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("${a.title} — ${a.sponsor}", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                    IconButton(onClick = { vm.adminDeleteAd(a.id) }) {
                        Icon(Icons.Rounded.Delete, contentDescription = "Delete ad", tint = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }
}
