package com.example.auth

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CurrencyRupee
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import com.example.R
import com.example.core.YtokGlobalConfig
import com.example.core.YtokLocalizer
import com.example.ui.components.YtokLogoMark
import com.example.ui.theme.YtokObsidian
import com.example.ui.theme.YtokPink
import com.example.ui.theme.YtokPinkSoft
import com.example.ui.theme.YtokWhite

private enum class AuthMethod {
    NEPAL_PHONE,
    GOOGLE,
}

@Composable
fun AuthScreen(
    languageCode: String,
    onLanguageSelected: (String) -> Unit,
    onAuthSuccess: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val strings = YtokLocalizer.strings(languageCode)
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var selectedMethod by remember { mutableStateOf(AuthMethod.NEPAL_PHONE) }

    LaunchedEffect(Unit) {
        val cm = CredentialManager.create(context)
        attemptAutoSignIn(
            context = context,
            credentialManager = cm,
            onAuthSuccess = onAuthSuccess,
            onUnauthenticated = {},
            scope = scope,
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(YtokObsidian),
    ) {
        Image(
            painter = painterResource(id = R.drawable.ytok_auth_bg),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            YtokObsidian.copy(alpha = 0.25f),
                            YtokObsidian.copy(alpha = 0.72f),
                            YtokObsidian.copy(alpha = 0.96f),
                        )
                    )
                ),
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 20.dp)
                .widthIn(max = 480.dp)
                .align(Alignment.Center),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            // Language selector row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    shape = RoundedCornerShape(50.dp),
                    color = YtokWhite.copy(alpha = 0.1f),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Language,
                            contentDescription = "Region",
                            tint = YtokPinkSoft,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = "Nepal & Global",
                            style = MaterialTheme.typography.labelMedium,
                            color = YtokWhite,
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    YtokGlobalConfig.languages.forEach { lang ->
                        val selected = languageCode.equals(lang.code, ignoreCase = true)
                        Surface(
                            shape = RoundedCornerShape(50.dp),
                            color = if (selected) YtokPink else YtokWhite.copy(alpha = 0.12f),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(50.dp))
                                .clickable { onLanguageSelected(lang.code) }
                                .testTag("lang_chip_${lang.code.lowercase()}"),
                        ) {
                            Text(
                                text = lang.nativeLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = YtokWhite,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            )
                        }
                    }
                }
            }

            // Center Brand Identity
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(vertical = 22.dp),
            ) {
                YtokLogoMark(size = 82.dp)
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = "Ytok",
                    style = MaterialTheme.typography.displayLarge.copy(fontWeight = FontWeight.ExtraBold),
                    color = YtokWhite,
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = if (languageCode.equals("NE", ignoreCase = true)) {
                        "नेपाल र विश्वभरका क्रिएटरहरूका लागि छोटो भिडियो र LIVE प्लेटफर्म।"
                    } else {
                        "Short video & LIVE streaming built for Nepal and creators worldwide."
                    },
                    style = MaterialTheme.typography.bodyLarge,
                    color = YtokWhite.copy(alpha = 0.82f),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 12.dp),
                )
                Spacer(modifier = Modifier.height(22.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    FeaturePill(Icons.Rounded.LiveTv, "LIVE & Gifts", Modifier.weight(1f))
                    FeaturePill(Icons.Rounded.CurrencyRupee, "NPR Wallet", Modifier.weight(1f))
                    FeaturePill(Icons.Rounded.AutoAwesome, "Creator Pay", Modifier.weight(1f))
                }
            }

            // Bottom Sign-In Card with Nepal Phone (+977) & Google Sign-In
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = Color(0xFF16131C).copy(alpha = 0.94f),
                tonalElevation = 8.dp,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    // Method switcher
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = YtokWhite.copy(alpha = 0.08f),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(4.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            AuthMethodTab(
                                label = strings.signInPhone,
                                icon = Icons.Rounded.PhoneAndroid,
                                selected = selectedMethod == AuthMethod.NEPAL_PHONE,
                                onClick = {
                                    selectedMethod = AuthMethod.NEPAL_PHONE
                                    errorMessage = null
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("auth_tab_nepal_phone"),
                            )
                            AuthMethodTab(
                                label = "Google",
                                icon = Icons.Rounded.AccountCircle,
                                selected = selectedMethod == AuthMethod.GOOGLE,
                                onClick = {
                                    selectedMethod = AuthMethod.GOOGLE
                                    errorMessage = null
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("auth_tab_google"),
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    AnimatedContent(
                        targetState = selectedMethod,
                        label = "auth_method_content",
                    ) { method ->
                        when (method) {
                            AuthMethod.NEPAL_PHONE -> {
                                NepalPhoneSignInPanel(
                                    languageCode = languageCode,
                                    strings = strings,
                                    onAuthSuccess = {
                                        errorMessage = null
                                        onAuthSuccess()
                                    },
                                    onAuthError = { errorMessage = it },
                                )
                            }
                            AuthMethod.GOOGLE -> {
                                GoogleSignInButton(
                                    label = strings.signInGoogle,
                                    onAuthSuccess = {
                                        errorMessage = null
                                        onAuthSuccess()
                                    },
                                    onAuthError = { errorMessage = it },
                                )
                            }
                        }
                    }

                    if (!errorMessage.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = errorMessage.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                            textAlign = TextAlign.Center,
                        )
                    }

                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = if (selectedMethod == AuthMethod.NEPAL_PHONE) {
                            strings.authNoticePhone
                        } else {
                            "Secured by Google Sign-In & Firebase Auth."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = YtokWhite.copy(alpha = 0.6f),
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }
}

@Composable
private fun AuthMethodTab(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (selected) YtokPink else Color.Transparent,
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (selected) YtokWhite else YtokWhite.copy(alpha = 0.7f),
                modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.size(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                ),
                color = if (selected) YtokWhite else YtokWhite.copy(alpha = 0.75f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun FeaturePill(
    icon: ImageVector,
    label: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = YtokWhite.copy(alpha = 0.08f),
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.padding(vertical = 12.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = YtokPinkSoft,
                modifier = Modifier.size(20.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = YtokWhite,
                maxLines = 1,
            )
        }
    }
}
