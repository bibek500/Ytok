package com.example

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.auth.AuthScreen
import com.example.core.YtokLocalizer
import com.example.data.YtokCommerceRepository
import com.example.data.YtokMediaStorageRepository
import com.example.data.YtokPreferences
import com.example.data.YtokRepository
import com.example.notifications.YtokMessagingService
import com.example.ui.admin.AdminDashboardScreen
import com.example.ui.components.YtokBottomBar
import com.example.ui.components.YtokNavRail
import com.example.ui.components.YtokTab
import com.example.ui.create.CreatePostScreen
import com.example.ui.discover.DiscoverScreen
import com.example.ui.feed.HomeFeedScreen
import com.example.ui.live.LiveScreen
import com.example.ui.profile.MessagesScreen
import com.example.ui.profile.NotificationsScreen
import com.example.ui.profile.ProfileScreen
import com.example.ui.profile.SettingsScreen
import com.example.ui.theme.YtokTheme
import com.example.ui.wallet.MonetizationScreen
import com.example.ui.wallet.WalletScreen
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

private sealed interface YtokOverlayRoute {
    data object None : YtokOverlayRoute
    data object Wallet : YtokOverlayRoute
    data class Monetization(val initialTab: Int = 0) : YtokOverlayRoute
    data class Messages(val peerUid: String? = null, val peerName: String? = null) : YtokOverlayRoute
    data object Notifications : YtokOverlayRoute
    data object Settings : YtokOverlayRoute
    data object Admin : YtokOverlayRoute
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            YtokRoot()
        }
    }
}

@Composable
private fun YtokRoot() {
    val context = LocalContext.current
    val prefs = remember(context) { YtokPreferences(context.applicationContext) }
    val scope = rememberCoroutineScope()
    val themeMode by prefs.themeModeFlow.collectAsStateWithLifecycle(initialValue = "DARK")
    val languageCode by prefs.languageFlow.collectAsStateWithLifecycle(initialValue = "EN")

    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    YtokTheme(themeMode = themeMode) {
        val user = currentUser
        if (user == null) {
            AuthScreen(
                languageCode = languageCode,
                onLanguageSelected = { code -> scope.launch { prefs.setLanguage(code) } },
                onAuthSuccess = { currentUser = Firebase.auth.currentUser },
            )
        } else {
            key(user.uid) {
                YtokAuthenticatedShell(
                    currentUserId = user.uid,
                    onSignedOut = { currentUser = null },
                )
            }
        }
    }
}

@Composable
private fun YtokAuthenticatedShell(
    currentUserId: String,
    onSignedOut: () -> Unit,
) {
    val vm: YtokViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                YtokViewModel(
                    repo = YtokRepository(db),
                    commerceRepo = YtokCommerceRepository(db),
                    storageRepo = YtokMediaStorageRepository(),
                    prefs = YtokPreferences(app),
                    currentUserId = currentUserId,
                )
            }
        },
    )

    val context = LocalContext.current
    val languageCode by vm.languageCode.collectAsStateWithLifecycle()
    val strings = remember(languageCode) { YtokLocalizer.strings(languageCode) }
    val toastMessage by vm.toastMessage.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { _ ->
        YtokMessagingService.subscribeUserTopics(context.applicationContext, currentUserId)
    }

    LaunchedEffect(currentUserId) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
            if (granted) {
                YtokMessagingService.subscribeUserTopics(context.applicationContext, currentUserId)
            } else {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        } else {
            YtokMessagingService.subscribeUserTopics(context.applicationContext, currentUserId)
        }
    }

    var currentTab by remember { mutableStateOf(YtokTab.HOME) }
    var overlayRoute by remember { mutableStateOf<YtokOverlayRoute>(YtokOverlayRoute.None) }

    LaunchedEffect(toastMessage) {
        val msg = toastMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            vm.clearToast()
        }
    }

    val isImmersiveFeed = overlayRoute is YtokOverlayRoute.None && currentTab == YtokTab.HOME

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { _ ->
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useRail = maxWidth >= 840.dp

            Row(modifier = Modifier.fillMaxSize()) {
                if (useRail && overlayRoute is YtokOverlayRoute.None) {
                    YtokNavRail(
                        currentTab = currentTab,
                        strings = strings,
                        onSelectTab = { currentTab = it },
                    )
                }

                Column(modifier = Modifier.weight(1f).fillMaxSize()) {
                    Box(modifier = Modifier.weight(1f)) {
                        when (val route = overlayRoute) {
                            YtokOverlayRoute.Wallet -> WalletScreen(
                                vm = vm,
                                strings = strings,
                                onBack = { overlayRoute = YtokOverlayRoute.None },
                                onOpenMonetization = { overlayRoute = YtokOverlayRoute.Monetization(0) },
                            )
                            is YtokOverlayRoute.Monetization -> MonetizationScreen(
                                vm = vm,
                                initialTab = route.initialTab,
                                onBack = { overlayRoute = YtokOverlayRoute.None },
                            )
                            is YtokOverlayRoute.Messages -> MessagesScreen(
                                vm = vm,
                                initialPeerUid = route.peerUid,
                                initialPeerName = route.peerName,
                                onBack = { overlayRoute = YtokOverlayRoute.None },
                            )
                            YtokOverlayRoute.Notifications -> NotificationsScreen(
                                vm = vm,
                                onBack = { overlayRoute = YtokOverlayRoute.None },
                            )
                            YtokOverlayRoute.Settings -> SettingsScreen(
                                vm = vm,
                                strings = strings,
                                onBack = { overlayRoute = YtokOverlayRoute.None },
                                onSignedOut = onSignedOut,
                            )
                            YtokOverlayRoute.Admin -> AdminDashboardScreen(
                                vm = vm,
                                onBack = { overlayRoute = YtokOverlayRoute.None },
                            )
                            YtokOverlayRoute.None -> {
                                when (currentTab) {
                                    YtokTab.HOME -> HomeFeedScreen(
                                        vm = vm,
                                        strings = strings,
                                        onOpenDiscover = { currentTab = YtokTab.DISCOVER },
                                        onOpenCreate = { currentTab = YtokTab.CREATE },
                                    )
                                    YtokTab.DISCOVER -> DiscoverScreen(
                                        vm = vm,
                                        strings = strings,
                                        onOpenMessageWith = { uid, name ->
                                            overlayRoute = YtokOverlayRoute.Messages(uid, name)
                                        },
                                        onOpenCreate = { currentTab = YtokTab.CREATE },
                                    )
                                    YtokTab.CREATE -> CreatePostScreen(
                                        vm = vm,
                                        strings = strings,
                                        onPublished = { currentTab = YtokTab.HOME },
                                    )
                                    YtokTab.LIVE -> LiveScreen(
                                        vm = vm,
                                        strings = strings,
                                        onOpenWallet = { overlayRoute = YtokOverlayRoute.Wallet },
                                    )
                                    YtokTab.PROFILE -> ProfileScreen(
                                        vm = vm,
                                        strings = strings,
                                        onOpenWallet = { overlayRoute = YtokOverlayRoute.Wallet },
                                        onOpenMonetization = { tab -> overlayRoute = YtokOverlayRoute.Monetization(tab) },
                                        onOpenMessages = { overlayRoute = YtokOverlayRoute.Messages() },
                                        onOpenNotifications = { overlayRoute = YtokOverlayRoute.Notifications },
                                        onOpenSettings = { overlayRoute = YtokOverlayRoute.Settings },
                                        onOpenAdmin = { overlayRoute = YtokOverlayRoute.Admin },
                                        onOpenCreate = { currentTab = YtokTab.CREATE },
                                    )
                                }
                            }
                        }
                    }

                    if (!useRail && overlayRoute is YtokOverlayRoute.None) {
                        YtokBottomBar(
                            currentTab = currentTab,
                            strings = strings,
                            immersiveDark = isImmersiveFeed,
                            onSelectTab = { currentTab = it },
                        )
                    }
                }
            }
        }
    }
}
