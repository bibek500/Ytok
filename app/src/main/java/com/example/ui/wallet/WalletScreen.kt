package com.example.ui.wallet

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.YtokViewModel
import com.example.core.YtokGlobalConfig
import com.example.core.YtokStrings
import com.example.core.formatShortDate
import com.example.payments.NepalPaymentConfig
import com.example.payments.NepalPaymentGateway
import com.example.payments.validatePayoutAccount
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.MetricCard
import com.example.ui.components.StatusBadge
import com.example.ui.theme.YtokAmber
import com.example.ui.theme.YtokEmerald
import com.example.ui.theme.YtokObsidian
import com.example.ui.theme.YtokPink
import com.example.ui.theme.YtokPinkDeep
import com.example.ui.theme.YtokWhite

@Composable
fun WalletScreen(
    vm: YtokViewModel,
    strings: YtokStrings,
    onBack: () -> Unit,
    onOpenMonetization: () -> Unit,
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    val wallet by vm.wallet.collectAsStateWithLifecycle()
    val settings by vm.platformSettings.collectAsStateWithLifecycle()
    val countryName by vm.countryName.collectAsStateWithLifecycle()
    val transactions by vm.myTransactions.collectAsStateWithLifecycle()
    val withdrawals by vm.myWithdrawals.collectAsStateWithLifecycle()
    val latestCheckout by vm.latestCheckout.collectAsStateWithLifecycle()

    val backendConnected = remember { NepalPaymentConfig.isBackendConfigured() }

    var showWithdrawDialog by remember { mutableStateOf(false) }
    var withdrawPresetGateway by remember { mutableStateOf(NepalPaymentGateway.ESEWA) }
    var showBuyCoinsDialog by remember { mutableStateOf(false) }
    var buyCoinsPresetGateway by remember { mutableStateOf(NepalPaymentGateway.ESEWA) }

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
                    Text(strings.walletTitle, style = MaterialTheme.typography.headlineMedium)
                    Text(
                        "Default currency: NPR (indicative FX shown for $countryName)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        // Hero Balance Card
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(Brush.linearGradient(listOf(YtokPink, YtokPinkDeep, YtokObsidian)))
                    .padding(20.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Available Verified Balance", style = MaterialTheme.typography.labelLarge, color = YtokWhite.copy(alpha = 0.85f))
                        StatusBadge("${wallet.coinBalance} COINS", YtokAmber)
                    }
                    Text(
                        text = YtokGlobalConfig.formatNpr(wallet.availableNpr),
                        style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.ExtraBold),
                        color = YtokWhite,
                    )
                    if (!countryName.equals("Nepal", ignoreCase = true)) {
                        Text(
                            text = "≈ ${YtokGlobalConfig.formatMoney(wallet.availableNpr, countryName)} (indicative rate)",
                            style = MaterialTheme.typography.labelSmall,
                            color = YtokWhite.copy(alpha = 0.8f),
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = {
                                withdrawPresetGateway = NepalPaymentGateway.ESEWA
                                showWithdrawDialog = true
                            },
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = YtokWhite, contentColor = YtokObsidian),
                            modifier = Modifier.weight(1f).testTag("wallet_withdraw_button"),
                        ) {
                            Text(strings.withdrawLabel, fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(
                            onClick = {
                                buyCoinsPresetGateway = NepalPaymentGateway.ESEWA
                                showBuyCoinsDialog = true
                            },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f).testTag("wallet_buy_coins_button"),
                        ) {
                            Text(strings.buyCoinsLabel, color = YtokWhite, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }

        // Nepal Payment Gateways (eSewa & Khalti highlight)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Nepal Payment Gateways", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                StatusBadge(
                    text = if (backendConnected) "GATEWAY CONNECTED" else "GATEWAY READY",
                    color = if (backendConnected) YtokEmerald else YtokAmber,
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                GatewayTile(
                    gateway = NepalPaymentGateway.ESEWA,
                    subtitle = if (backendConnected) "Tap to pay / top up" else "ePay v2 • Sandbox ready",
                    onClick = {
                        buyCoinsPresetGateway = NepalPaymentGateway.ESEWA
                        showBuyCoinsDialog = true
                    },
                    modifier = Modifier.weight(1f).testTag("wallet_gateway_esewa"),
                )
                GatewayTile(
                    gateway = NepalPaymentGateway.KHALTI,
                    subtitle = if (backendConnected) "Tap to pay / top up" else "KPG-2 • Sandbox ready",
                    onClick = {
                        buyCoinsPresetGateway = NepalPaymentGateway.KHALTI
                        showBuyCoinsDialog = true
                    },
                    modifier = Modifier.weight(1f).testTag("wallet_gateway_khalti"),
                )
            }
        }

        // Earnings Breakdown
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MetricCard(strings.totalEarnings, YtokGlobalConfig.formatNpr(wallet.totalEarningsNpr), YtokEmerald, Modifier.weight(1f))
                MetricCard(strings.pendingLabel, YtokGlobalConfig.formatNpr(wallet.pendingNpr), YtokAmber, Modifier.weight(1f))
            }
            Spacer(modifier = Modifier.height(8.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MetricCard(strings.videoIncome, YtokGlobalConfig.formatNpr(wallet.videoEarningsNpr), MaterialTheme.colorScheme.primary, Modifier.weight(1f))
                MetricCard(strings.giftIncome, YtokGlobalConfig.formatNpr(wallet.giftEarningsNpr), Color(0xFFA855F7), Modifier.weight(1f))
            }
        }

        // Min Withdrawal & Gateway Notice
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(Icons.Rounded.Info, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Minimum Withdrawal: NPR ${settings.minWithdrawalNpr}", style = MaterialTheme.typography.titleSmall)
                        Text(
                            "Payouts support eSewa, Khalti, Fonepay, Bank Transfer, and International accounts. Orders and withdrawals are never auto-paid or auto-credited without verified payment server confirmation.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        TextButton(onClick = onOpenMonetization, contentPadding = PaddingValues(0.dp)) {
                            Text("View Creator Monetization Rules →")
                        }
                    }
                }
            }
        }

        // Withdrawal History
        item {
            Text("Withdrawal Requests (${withdrawals.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }
        if (withdrawals.isEmpty()) {
            item {
                Text("No withdrawal requests yet.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else {
            items(withdrawals, key = { it.id }) { w ->
                val gw = NepalPaymentGateway.fromCode(w.method)
                val statusColor = when (w.status) {
                    "PAID_CONFIRMED" -> YtokEmerald
                    "REJECTED" -> MaterialTheme.colorScheme.error
                    else -> YtokAmber
                }
                Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${YtokGlobalConfig.formatDualCurrency(w.amountNpr, countryName)} • ${gw.displayName}", style = MaterialTheme.typography.titleSmall)
                            Text("${w.accountLabel} • ${formatShortDate(w.createdAt)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        StatusBadge(w.status.replace("_", " "), statusColor)
                    }
                }
            }
        }

        // Wallet Transactions & Receipts
        item {
            Text("Wallet Statement & Receipts (${transactions.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }
        if (transactions.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Rounded.ReceiptLong,
                    title = "No transactions yet",
                    subtitle = "eSewa & Khalti coin orders, LIVE gift receipts, verified creator earnings, and withdrawal statements appear here.",
                )
            }
        } else {
            items(transactions, key = { it.id }) { tx ->
                Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(tx.title, style = MaterialTheme.typography.titleSmall)
                            Text("${tx.subtitle} • ${formatShortDate(tx.createdAt)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            val badgeLabel = if (tx.coins != 0L) "${tx.coins} coins" else YtokGlobalConfig.formatNpr(tx.amountNpr)
                            Text(badgeLabel, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                            StatusBadge(tx.status.replace("_", " "), if (tx.status == "COMPLETED") YtokEmerald else YtokAmber)
                        }
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(24.dp)) }
    }

    if (showWithdrawDialog) {
        var selectedGateway by remember(withdrawPresetGateway) { mutableStateOf(withdrawPresetGateway) }
        var account by remember { mutableStateOf("") }
        var amountRaw by remember { mutableStateOf(settings.minWithdrawalNpr.toString()) }
        var validationError by remember { mutableStateOf<String?>(null) }

        AlertDialog(
            onDismissRequest = { showWithdrawDialog = false },
            title = { Text("Request Payout (NPR)") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Minimum: NPR ${settings.minWithdrawalNpr}. Available: ${YtokGlobalConfig.formatNpr(wallet.availableNpr)}. All payouts require manual/gateway verification.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(NepalPaymentGateway.entries) { gw ->
                            FilterChip(
                                selected = selectedGateway == gw,
                                onClick = {
                                    selectedGateway = gw
                                    validationError = null
                                },
                                label = { Text(gw.displayName) },
                            )
                        }
                    }
                    OutlinedTextField(
                        value = account,
                        onValueChange = {
                            account = it
                            validationError = null
                        },
                        label = { Text(selectedGateway.accountHint) },
                        isError = validationError != null,
                        supportingText = validationError?.let { msg -> { Text(msg) } },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("withdraw_account_input"),
                    )
                    OutlinedTextField(
                        value = amountRaw,
                        onValueChange = { amountRaw = it },
                        label = { Text("Amount (NPR)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("withdraw_amount_input"),
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val err = validatePayoutAccount(selectedGateway.code, account)
                        if (err != null) {
                            validationError = err
                        } else {
                            val amt = amountRaw.toDoubleOrNull() ?: 0.0
                            vm.requestWithdrawal(selectedGateway.code, account, amt) {
                                showWithdrawDialog = false
                            }
                        }
                    },
                    modifier = Modifier.testTag("withdraw_submit_button"),
                ) { Text("Submit Request") }
            },
            dismissButton = {
                TextButton(onClick = { showWithdrawDialog = false }) { Text("Cancel") }
            },
        )
    }

    if (showBuyCoinsDialog) {
        var selectedGateway by remember(buyCoinsPresetGateway) { mutableStateOf(buyCoinsPresetGateway) }
        val basePrice = settings.coinPriceNprPer100.toDouble()
        val packs = listOf(100L to basePrice, 500L to basePrice * 4.8, 1000L to basePrice * 9.5, 2500L to basePrice * 22.5)
        AlertDialog(
            onDismissRequest = { showBuyCoinsDialog = false },
            title = { Text("Buy Ytok Coins (${selectedGateway.displayName})") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        if (backendConnected) {
                            "Choose a pack to open ${selectedGateway.displayName} checkout. Coins are added only after verified payment confirmation."
                        } else {
                            "Select eSewa or Khalti to create a secure coin checkout order (Ref ID). Live charging turns on once PAYMENT_BACKEND_BASE_URL is connected."
                        },
                        style = MaterialTheme.typography.bodySmall,
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(
                            listOf(
                                NepalPaymentGateway.ESEWA,
                                NepalPaymentGateway.KHALTI,
                                NepalPaymentGateway.FONEPAY,
                                NepalPaymentGateway.INTERNATIONAL,
                            )
                        ) { gw ->
                            val active = selectedGateway == gw
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (active) gw.brandColor.copy(alpha = 0.22f) else MaterialTheme.colorScheme.surfaceContainer,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(12.dp))
                                    .border(
                                        width = if (active) 2.dp else 1.dp,
                                        color = if (active) gw.brandColor else Color.Transparent,
                                        shape = RoundedCornerShape(12.dp),
                                    )
                                    .clickable { selectedGateway = gw },
                            ) {
                                Text(
                                    text = gw.displayName,
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = if (active) gw.brandColor else MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                )
                            }
                        }
                    }
                    packs.forEach { (coins, npr) ->
                        val paisa = (npr * 100).toLong()
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    vm.requestCoinPurchase(context, coins, npr, selectedGateway)
                                    showBuyCoinsDialog = false
                                }
                                .testTag("coin_pack_$coins"),
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column {
                                    Text("$coins Coins", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    if (selectedGateway == NepalPaymentGateway.KHALTI) {
                                        Text("$paisa paisa via Khalti KPG-2", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    } else if (selectedGateway == NepalPaymentGateway.ESEWA) {
                                        Text("via eSewa ePay v2", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                                Text(
                                    YtokGlobalConfig.formatDualCurrency(npr, countryName),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = selectedGateway.brandColor,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showBuyCoinsDialog = false }) { Text("Close") }
            },
        )
    }

    latestCheckout?.let { outcome ->
        AlertDialog(
            onDismissRequest = { vm.clearLatestCheckout() },
            title = { Text("${outcome.gateway.displayName} Checkout Order") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatusBadge(
                        text = if (outcome.launchedExternalCheckout) "REDIRECTED" else "REQUIRES GATEWAY",
                        color = outcome.gateway.brandColor,
                    )
                    Text("Order Ref: ${outcome.referenceId}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text(
                        "Amount: ${YtokGlobalConfig.formatNpr(outcome.amountNpr)} (${outcome.amountPaisa} paisa) • ${outcome.coins} Coins",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Text(
                        outcome.message,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OutlinedButton(
                        onClick = {
                            val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                            cb?.setPrimaryClip(ClipData.newPlainText("Ytok Order Ref", outcome.referenceId))
                            vm.showToast("Order reference copied")
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.size(6.dp))
                        Text("Copy Order Ref")
                    }
                }
            },
            confirmButton = {
                Button(onClick = { vm.clearLatestCheckout() }) { Text("Done") }
            },
        )
    }
}

@Composable
private fun GatewayTile(
    gateway: NepalPaymentGateway,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = gateway.brandColor.copy(alpha = 0.14f),
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .border(1.dp, gateway.brandColor.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(gateway.brandColor),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = when (gateway) {
                        NepalPaymentGateway.ESEWA -> Icons.Rounded.AccountBalanceWallet
                        NepalPaymentGateway.KHALTI -> Icons.Rounded.Payments
                        else -> Icons.Rounded.AccountBalance
                    },
                    contentDescription = gateway.displayName,
                    tint = YtokWhite,
                    modifier = Modifier.size(20.dp),
                )
            }
            Column {
                Text(gateway.displayName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
                Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            }
        }
    }
}
