package com.example.ui.profile

import android.content.Intent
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.YtokViewModel
import com.example.auth.signOutUser
import com.example.core.YtokGlobalConfig
import com.example.core.YtokStrings
import com.example.model.UiState
import org.json.JSONObject

@Composable
fun SettingsScreen(
    vm: YtokViewModel,
    strings: YtokStrings,
    onBack: () -> Unit,
    onSignedOut: () -> Unit,
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val profileState by vm.profileState.collectAsStateWithLifecycle()
    val profile = (profileState as? UiState.Success)?.data
    val privateInfo by vm.privateInfo.collectAsStateWithLifecycle()
    val languageCode by vm.languageCode.collectAsStateWithLifecycle()
    val countryName by vm.countryName.collectAsStateWithLifecycle()
    val themeMode by vm.themeMode.collectAsStateWithLifecycle()
    val blockedRefs by vm.blockedRefs.collectAsStateWithLifecycle()
    val wallet by vm.wallet.collectAsStateWithLifecycle()

    var notifyLikes by remember(privateInfo) { mutableStateOf(privateInfo?.notifyLikes ?: true) }
    var notifyComments by remember(privateInfo) { mutableStateOf(privateInfo?.notifyComments ?: true) }
    var notifyFollowers by remember(privateInfo) { mutableStateOf(privateInfo?.notifyFollowers ?: true) }
    var notifyLive by remember(privateInfo) { mutableStateOf(privateInfo?.notifyLive ?: true) }
    var notifyGifts by remember(privateInfo) { mutableStateOf(privateInfo?.notifyGifts ?: true) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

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
                Text(strings.settings, style = MaterialTheme.typography.headlineMedium)
            }
        }

        // Language
        item {
            SettingSection(strings.languageSection) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(YtokGlobalConfig.languages) { l ->
                        FilterChip(
                            selected = languageCode.equals(l.code, ignoreCase = true),
                            onClick = { vm.setLanguage(l.code) },
                            label = { Text("${l.label} (${l.nativeLabel})") },
                        )
                    }
                }
            }
        }

        // Country & Currency
        item {
            SettingSection(strings.countrySection) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(YtokGlobalConfig.countries) { c ->
                        FilterChip(
                            selected = countryName.equals(c.name, ignoreCase = true),
                            onClick = { vm.setCountry(c.name) },
                            label = { Text("${c.name} (${c.currency})") },
                        )
                    }
                }
                val selectedCountry = YtokGlobalConfig.countryByNameOrCode(countryName)
                Text("Timezone: ${selectedCountry.timezone}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        // Appearance
        item {
            SettingSection(strings.appearanceSection) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("DARK" to "Obsidian Dark", "LIGHT" to "Crisp Light", "SYSTEM" to "System").forEach { (code, label) ->
                        FilterChip(selected = themeMode == code, onClick = { vm.setThemeMode(code) }, label = { Text(label) })
                    }
                }
            }
        }

        // Privacy & Security
        item {
            SettingSection(strings.privacySection) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Private Account", style = MaterialTheme.typography.titleSmall)
                        Text("Restrict profile visibility to approved followers.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(
                        checked = profile?.privateAccount == true,
                        onCheckedChange = { next ->
                            profile?.let {
                                vm.updateProfile(it.displayName, it.username, it.bio, it.avatarUrl, it.country, it.language, next)
                            }
                        },
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Rounded.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    val linkedPhone = privateInfo?.phone.orEmpty()
                    val securityNote = if (linkedPhone.isNotBlank()) {
                        "Secured via Firebase Phone OTP ($linkedPhone) or linked Google account."
                    } else {
                        "Sign-in security is managed via your linked Google account or Nepali phone OTP."
                    }
                    Text(securityNote, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }

        // Notifications
        item {
            SettingSection("Notification Preferences") {
                ToggleRow("Likes", notifyLikes) { notifyLikes = it }
                ToggleRow("Comments", notifyComments) { notifyComments = it }
                ToggleRow("New Followers", notifyFollowers) { notifyFollowers = it }
                ToggleRow("LIVE Invitations", notifyLive) { notifyLive = it }
                ToggleRow("Gifts & Wallet Alerts", notifyGifts) { notifyGifts = it }
                Spacer(modifier = Modifier.height(6.dp))
                Button(
                    onClick = {
                        vm.updatePrivateSettings(
                            phone = privateInfo?.phone.orEmpty(),
                            timezone = YtokGlobalConfig.countryByNameOrCode(countryName).timezone,
                            themeModeValue = themeMode,
                            notifyLikes = notifyLikes,
                            notifyComments = notifyComments,
                            notifyFollowers = notifyFollowers,
                            notifyLive = notifyLive,
                            notifyGifts = notifyGifts,
                        )
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("Save Notification Preferences") }
            }
        }

        // Blocked Accounts
        item {
            SettingSection("Blocked Accounts (${blockedRefs.size})") {
                if (blockedRefs.isEmpty()) {
                    Text("No blocked accounts.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    blockedRefs.forEach { b ->
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(b.label.ifBlank { b.targetId }, style = MaterialTheme.typography.bodyMedium)
                            TextButton(onClick = { vm.toggleBlockUser(b.targetId, b.label, unblock = true) }) {
                                Text("Unblock")
                            }
                        }
                    }
                }
            }
        }

        // Export Data & Delete Account & Logout
        item {
            SettingSection("Data & Account Actions") {
                OutlinedButton(
                    onClick = {
                        val json = JSONObject().apply {
                            put("ytokId", profile?.ytokId)
                            put("username", profile?.username)
                            put("displayName", profile?.displayName)
                            put("country", profile?.country)
                            put("language", profile?.language)
                            put("followersCount", profile?.followersCount ?: 0L)
                            put("walletAvailableNpr", wallet.availableNpr)
                            put("coinBalance", wallet.coinBalance)
                        }.toString(2)
                        val shareIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "application/json"
                            putExtra(Intent.EXTRA_TEXT, json)
                            putExtra(Intent.EXTRA_SUBJECT, "Ytok Account Data Export")
                        }
                        context.startActivity(Intent.createChooser(shareIntent, "Export Ytok Data"))
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(Icons.Rounded.Download, contentDescription = null)
                    Spacer(modifier = Modifier.padding(horizontal = 4.dp))
                    Text(strings.exportData)
                }
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedButton(
                    onClick = { showDeleteConfirm = true },
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(Icons.Rounded.DeleteForever, contentDescription = null)
                    Spacer(modifier = Modifier.padding(horizontal = 4.dp))
                    Text(strings.deleteAccountData)
                }
                Spacer(modifier = Modifier.height(8.dp))
                Button(
                    onClick = { signOutUser(credentialManager, scope, onSignedOut) },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                    modifier = Modifier.fillMaxWidth().testTag("settings_logout_button"),
                ) {
                    Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null)
                    Spacer(modifier = Modifier.padding(horizontal = 4.dp))
                    Text(strings.signOut, fontWeight = FontWeight.Bold)
                }
            }
        }
        item { Spacer(modifier = Modifier.height(24.dp)) }
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Delete Account Data?") },
            text = { Text("This deletes your Ytok public profile and private settings from Cloud Firestore and signs you out. This action cannot be undone.") },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteConfirm = false
                        vm.deleteAccountData {
                            signOutUser(credentialManager, scope, onSignedOut)
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                ) { Text("Delete & Sign Out") }
            },
            dismissButton = { TextButton(onClick = { showDeleteConfirm = false }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun SettingSection(title: String, content: @Composable () -> Unit) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            content()
        }
    }
}

@Composable
private fun ToggleRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodyMedium)
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
