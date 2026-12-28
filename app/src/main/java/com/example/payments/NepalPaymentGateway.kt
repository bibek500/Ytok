package com.example.payments

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import androidx.compose.ui.graphics.Color
import com.example.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import java.util.UUID

private const val PAYMENT_TAG = "YtokPayments"

enum class NepalPaymentGateway(
    val code: String,
    val displayName: String,
    val nepaliName: String,
    val brandColor: Color,
    val accountHint: String,
    val supportsInstantCheckout: Boolean,
) {
    ESEWA(
        code = "ESEWA",
        displayName = "eSewa",
        nepaliName = "ई-सेवा (eSewa)",
        brandColor = Color(0xFF60BB46),
        accountHint = "eSewa ID (98XXXXXXXX)",
        supportsInstantCheckout = true,
    ),
    KHALTI(
        code = "KHALTI",
        displayName = "Khalti",
        nepaliName = "खल्ती (Khalti)",
        brandColor = Color(0xFF5C2D91),
        accountHint = "Khalti Mobile (98XXXXXXXX)",
        supportsInstantCheckout = true,
    ),
    FONEPAY(
        code = "FONEPAY",
        displayName = "Fonepay",
        nepaliName = "फोनपे (Fonepay)",
        brandColor = Color(0xFFE11D48),
        accountHint = "Fonepay Phone / QR ID",
        supportsInstantCheckout = false,
    ),
    BANK_TRANSFER(
        code = "BANK_TRANSFER",
        displayName = "Bank Transfer",
        nepaliName = "बैंक ट्रान्सफर",
        brandColor = Color(0xFF2563EB),
        accountHint = "Bank Name + Account Number",
        supportsInstantCheckout = false,
    ),
    INTERNATIONAL(
        code = "INTERNATIONAL",
        displayName = "International",
        nepaliName = "अन्तर्राष्ट्रिय भुक्तानी",
        brandColor = Color(0xFF0D9488),
        accountHint = "PayPal / Wise / IBAN",
        supportsInstantCheckout = false,
    );

    companion object {
        fun fromCode(value: String): NepalPaymentGateway =
            entries.firstOrNull {
                it.code.equals(value, ignoreCase = true) ||
                    it.displayName.equals(value, ignoreCase = true)
            } ?: ESEWA
    }
}

data class CoinCheckoutOutcome(
    val gateway: NepalPaymentGateway,
    val referenceId: String,
    val coins: Long,
    val amountNpr: Double,
    val amountPaisa: Long,
    val backendConfigured: Boolean,
    val launchedExternalCheckout: Boolean,
    val message: String,
)

object NepalPaymentConfig {
    val esewaProductCode: String
        get() = runCatching { BuildConfig.ESEWA_PRODUCT_CODE }.getOrDefault("EPAYTEST")

    val khaltiPublicKey: String
        get() = runCatching { BuildConfig.KHALTI_PUBLIC_KEY }.getOrDefault("")

    val paymentEnv: String
        get() = runCatching { BuildConfig.PAYMENT_ENV }.getOrDefault("SANDBOX")

    val backendBaseUrl: String
        get() = runCatching { BuildConfig.PAYMENT_BACKEND_BASE_URL }
            .getOrDefault("")
            .trim()
            .trimEnd('/')

    fun isBackendConfigured(): Boolean {
        val url = backendBaseUrl
        return url.isNotBlank() &&
            !url.startsWith("MY_", ignoreCase = true) &&
            (url.startsWith("https://", ignoreCase = true) || url.startsWith("http://", ignoreCase = true))
    }

    fun isSandbox(): Boolean = !paymentEnv.equals("LIVE", ignoreCase = true)
}

fun generatePaymentReference(gateway: NepalPaymentGateway): String {
    val shortId = UUID.randomUUID().toString().replace("-", "").take(10).uppercase(Locale.ROOT)
    return "YTK-${gateway.code}-$shortId"
}

/**
 * Validates payout destination ID for Nepali wallets (eSewa / Khalti) and bank/international rails.
 * Returns null if valid, or a user-facing error message if invalid.
 */
fun validatePayoutAccount(methodCode: String, rawAccount: String): String? {
    val clean = rawAccount.trim()
    return when (NepalPaymentGateway.fromCode(methodCode)) {
        NepalPaymentGateway.ESEWA, NepalPaymentGateway.KHALTI -> {
            val digits = clean.filter { it.isDigit() }
            val normalizedDigits = when {
                digits.startsWith("977") && digits.length >= 13 -> digits.removePrefix("977")
                digits.startsWith("0") && digits.length == 11 -> digits.removePrefix("0")
                else -> digits
            }
            val validPhone = normalizedDigits.length == 10 &&
                (normalizedDigits.startsWith("98") || normalizedDigits.startsWith("97") || normalizedDigits.startsWith("96"))
            val validEmail = clean.contains("@") && clean.contains(".")
            if (validPhone || validEmail) null
            else "Enter a valid 10-digit Nepali ${NepalPaymentGateway.fromCode(methodCode).displayName} mobile ID (e.g. 98XXXXXXXX)."
        }
        NepalPaymentGateway.FONEPAY -> {
            if (clean.length >= 6) null else "Enter a valid Fonepay mobile number or merchant QR ID."
        }
        NepalPaymentGateway.BANK_TRANSFER -> {
            if (clean.length >= 8) null else "Enter bank name, account holder name, and account number."
        }
        NepalPaymentGateway.INTERNATIONAL -> {
            if (clean.length >= 5) null else "Enter a valid international payout account (PayPal, Wise, or IBAN)."
        }
    }
}

/**
 * Requests a signed/initiated checkout URL from the configured secure payment backend
 * (keeping eSewa/Khalti secret keys strictly off the Android device).
 *
 * Expected backend endpoints:
 *  - POST {PAYMENT_BACKEND_BASE_URL}/payments/esewa/initiate -> { "checkoutUrl": "https://..." }
 *  - POST {PAYMENT_BACKEND_BASE_URL}/payments/khalti/initiate -> { "payment_url": "https://..." }
 */
suspend fun initiateSecureGatewayCheckout(
    context: Context,
    gateway: NepalPaymentGateway,
    referenceId: String,
    userId: String,
    coins: Long,
    amountNpr: Double,
): CoinCheckoutOutcome {
    val amountPaisa = (amountNpr * 100.0).toLong()
    val configured = NepalPaymentConfig.isBackendConfigured()

    if (!configured || !gateway.supportsInstantCheckout) {
        val envNote = if (gateway.supportsInstantCheckout) {
            "Order logged securely as REQUIRES_GATEWAY. Connect PAYMENT_BACKEND_BASE_URL (Cloud Functions) with your ${gateway.displayName} merchant secret key to open live ${gateway.displayName} checkout and auto-verify payments."
        } else {
            "Order logged securely as REQUIRES_GATEWAY. ${gateway.displayName} checkout requires merchant backend verification before coins are credited."
        }
        return CoinCheckoutOutcome(
            gateway = gateway,
            referenceId = referenceId,
            coins = coins,
            amountNpr = amountNpr,
            amountPaisa = amountPaisa,
            backendConfigured = false,
            launchedExternalCheckout = false,
            message = envNote,
        )
    }

    val endpoint = when (gateway) {
        NepalPaymentGateway.ESEWA -> "${NepalPaymentConfig.backendBaseUrl}/payments/esewa/initiate"
        NepalPaymentGateway.KHALTI -> "${NepalPaymentConfig.backendBaseUrl}/payments/khalti/initiate"
        else -> return CoinCheckoutOutcome(
            gateway, referenceId, coins, amountNpr, amountPaisa, true, false,
            "Instant checkout is available for eSewa and Khalti. This order is saved as pending.",
        )
    }

    val checkoutUrlResult = withContext(Dispatchers.IO) {
        runCatching {
            val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 12_000
                readTimeout = 12_000
                doOutput = true
                setRequestProperty("Content-Type", "application/json")
            }
            val body = JSONObject().apply {
                put("transactionUuid", referenceId)
                put("userId", userId)
                put("coins", coins)
                put("amountNpr", amountNpr)
                put("amountPaisa", amountPaisa)
                put("gateway", gateway.code)
                put("productCode", NepalPaymentConfig.esewaProductCode)
                put("environment", NepalPaymentConfig.paymentEnv)
            }.toString()
            OutputStreamWriter(conn.outputStream).use { it.write(body) }
            val code = conn.responseCode
            val responseText = (if (code in 200..299) conn.inputStream else conn.errorStream)
                ?.bufferedReader()?.use { it.readText() }.orEmpty()
            conn.disconnect()
            if (code !in 200..299) {
                error("Payment server returned HTTP $code")
            }
            val json = JSONObject(responseText)
            json.optString("checkoutUrl")
                .ifBlank { json.optString("payment_url") }
                .ifBlank { error("Payment server response missing checkoutUrl/payment_url.") }
        }
    }

    return checkoutUrlResult.fold(
        onSuccess = { url ->
            val opened = runCatching {
                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
            }.onFailure {
                Log.e(PAYMENT_TAG, "Failed to open checkout URL", it)
            }.isSuccess
            CoinCheckoutOutcome(
                gateway = gateway,
                referenceId = referenceId,
                coins = coins,
                amountNpr = amountNpr,
                amountPaisa = amountPaisa,
                backendConfigured = true,
                launchedExternalCheckout = opened,
                message = if (opened) {
                    "Redirected to ${gateway.displayName} checkout. Coins are credited only after verified payment callback."
                } else {
                    "Checkout session created, but no browser app was found to open ${gateway.displayName}."
                },
            )
        },
        onFailure = { err ->
            Log.e(PAYMENT_TAG, "Backend checkout initiate failed", err)
            CoinCheckoutOutcome(
                gateway = gateway,
                referenceId = referenceId,
                coins = coins,
                amountNpr = amountNpr,
                amountPaisa = amountPaisa,
                backendConfigured = true,
                launchedExternalCheckout = false,
                message = "Order saved as pending. Unable to reach payment server: ${err.localizedMessage ?: "connection error"}.",
            )
        },
    )
}
