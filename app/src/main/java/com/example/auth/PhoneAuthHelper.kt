package com.example.auth

import android.content.Context
import android.util.Log
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.core.YtokStrings
import com.example.ui.theme.YtokPink
import com.example.ui.theme.YtokPinkSoft
import com.example.ui.theme.YtokWhite
import com.google.firebase.Firebase
import com.google.firebase.FirebaseException
import com.google.firebase.FirebaseTooManyRequestsException
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.PhoneAuthCredential
import com.google.firebase.auth.PhoneAuthOptions
import com.google.firebase.auth.PhoneAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import java.util.concurrent.TimeUnit

private const val PHONE_AUTH_TAG = "PhoneAuth"
private const val NEPAL_COUNTRY_CODE = "+977"
private const val OTP_RESEND_TIMEOUT_SEC = 60

/**
 * Normalizes a Nepali mobile phone number into E.164 format (+97798XXXXXXXX).
 * Accepts inputs like "9841234567", "09841234567", "9779841234567", or "+977 9841-234567".
 * Returns null if the input is not a valid 10-digit Nepali mobile number (96/97/98 prefix).
 */
fun normalizeNepalPhone(rawInput: String): String? {
    var digits = rawInput.filter { it.isDigit() }
    if (digits.startsWith("00977")) {
        digits = digits.removePrefix("00977")
    } else if (digits.startsWith("977") && digits.length >= 13) {
        digits = digits.removePrefix("977")
    }
    if (digits.startsWith("0") && digits.length == 11) {
        digits = digits.removePrefix("0")
    }
    val validNepalMobile = digits.length == 10 &&
        (digits.startsWith("98") || digits.startsWith("97") || digits.startsWith("96"))
    return if (validNepalMobile) "$NEPAL_COUNTRY_CODE$digits" else null
}

private fun formatNepalDisplay(e164: String): String {
    val local = e164.removePrefix(NEPAL_COUNTRY_CODE)
    return if (local.length == 10) {
        "+977 ${local.substring(0, 4)}-${local.substring(4)}"
    } else {
        e164
    }
}

private fun mapPhoneAuthError(exception: FirebaseException, languageCode: String): String {
    val code = (exception as? FirebaseAuthException)?.errorCode.orEmpty()
    val raw = exception.localizedMessage.orEmpty()
    val isNepali = languageCode.equals("NE", ignoreCase = true)

    return when {
        exception is FirebaseTooManyRequestsException || code == "ERROR_QUOTA_EXCEEDED" || code == "ERROR_TOO_MANY_REQUESTS" -> {
            if (isNepali) "धेरै पटक प्रयास गरियो। कृपया केही समयपछि पुनः प्रयास गर्नुहोस्।"
            else "Too many OTP requests right now. Please try again later."
        }
        code == "ERROR_OPERATION_NOT_ALLOWED" || raw.contains("SMS unable to be sent", ignoreCase = true) || raw.contains("region", ignoreCase = true) -> {
            if (isNepali) "Firebase Console मा Phone Sign-In र Nepal (+977) SMS अनुमति अन गरिएको छैन। कृपया Console बाट अन गर्नुहोस्।"
            else "Phone Sign-In or Nepal (+977) SMS region is not enabled in the Firebase Console yet."
        }
        code == "ERROR_INVALID_PHONE_NUMBER" -> {
            if (isNepali) "अमान्य नेपाली फोन नम्बर। कृपया ९८ वा ९७ बाट सुरु हुने १० अङ्कको नम्बर राख्नुहोस्।"
            else "Invalid Nepali phone number. Please enter a 10-digit number starting with 98, 97, or 96."
        }
        code == "ERROR_INVALID_VERIFICATION_CODE" -> {
            if (isNepali) "OTP कोड मिलेन। कृपया सही ६ अङ्कको कोड राख्नुहोस्।"
            else "Incorrect OTP code. Please check the SMS and try again."
        }
        code == "ERROR_SESSION_EXPIRED" -> {
            if (isNepali) "OTP को म्याद सकियो। कृपया पुनः OTP पठाउनुहोस्।"
            else "OTP expired. Please request a new code."
        }
        code == "ERROR_APP_NOT_AUTHORIZED" || code == "ERROR_CAPTCHA_CHECK_FAILED" || raw.contains("authorized", ignoreCase = true) -> {
            if (isNepali) "एपको SHA-1/SHA-256 वा Play Integrity सेटअप Firebase Console मा जाँच गर्नुहोस्।"
            else "App verification failed. Verify SHA-1/SHA-256 fingerprints and Play Integrity in Firebase Console."
        }
        exception is FirebaseAuthInvalidCredentialsException -> {
            if (isNepali) "अमान्य नम्बर वा OTP कोड। कृपया फेरि जाँच गर्नुहोस्।"
            else "Invalid phone number or verification code. Please check and try again."
        }
        else -> {
            raw.ifBlank {
                if (isNepali) "फोन प्रमाणीकरण असफल भयो। कृपया पुनः प्रयास गर्नुहोस्।"
                else "Phone verification failed. Please try again."
            }
        }
    }
}

fun startNepalPhoneVerification(
    context: Context,
    e164Phone: String,
    languageCode: String,
    resendToken: PhoneAuthProvider.ForceResendingToken? = null,
    scope: CoroutineScope,
    onCodeSent: (verificationId: String, token: PhoneAuthProvider.ForceResendingToken) -> Unit,
    onAuthSuccess: () -> Unit,
    onAuthError: (String) -> Unit,
) {
    val activity = context.findActivity() ?: run {
        onAuthError("Unable to start phone verification without an Activity.")
        return
    }

    val callbacks = object : PhoneAuthProvider.OnVerificationStateChangedCallbacks() {
        override fun onVerificationCompleted(credential: PhoneAuthCredential) {
            scope.launch {
                try {
                    Firebase.auth.signInWithCredential(credential).await()
                    onAuthSuccess()
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.e(PHONE_AUTH_TAG, "Auto phone sign-in failed", e)
                    val fbEx = e as? FirebaseException
                    onAuthError(
                        if (fbEx != null) mapPhoneAuthError(fbEx, languageCode)
                        else e.localizedMessage ?: "Phone sign-in failed."
                    )
                }
            }
        }

        override fun onVerificationFailed(e: FirebaseException) {
            Log.e(PHONE_AUTH_TAG, "Phone verification failed", e)
            onAuthError(mapPhoneAuthError(e, languageCode))
        }

        override fun onCodeSent(
            verificationId: String,
            token: PhoneAuthProvider.ForceResendingToken,
        ) {
            Log.i(PHONE_AUTH_TAG, "OTP code sent to $e164Phone")
            onCodeSent(verificationId, token)
        }
    }

    val optionsBuilder = PhoneAuthOptions.newBuilder(Firebase.auth)
        .setPhoneNumber(e164Phone)
        .setTimeout(OTP_RESEND_TIMEOUT_SEC.toLong(), TimeUnit.SECONDS)
        .setActivity(activity)
        .setCallbacks(callbacks)

    if (resendToken != null) {
        optionsBuilder.setForceResendingToken(resendToken)
    }

    try {
        PhoneAuthProvider.verifyPhoneNumber(optionsBuilder.build())
    } catch (e: Exception) {
        Log.e(PHONE_AUTH_TAG, "verifyPhoneNumber threw", e)
        val fbEx = e as? FirebaseException
        onAuthError(
            if (fbEx != null) mapPhoneAuthError(fbEx, languageCode)
            else e.localizedMessage ?: "Unable to request OTP right now."
        )
    }
}

fun verifyNepalPhoneOtp(
    verificationId: String,
    smsCode: String,
    languageCode: String,
    scope: CoroutineScope,
    onAuthSuccess: () -> Unit,
    onAuthError: (String) -> Unit,
) {
    scope.launch {
        try {
            val credential = PhoneAuthProvider.getCredential(verificationId, smsCode.trim())
            Firebase.auth.signInWithCredential(credential).await()
            onAuthSuccess()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(PHONE_AUTH_TAG, "OTP verification failed", e)
            val fbEx = e as? FirebaseException
            onAuthError(
                if (fbEx != null) mapPhoneAuthError(fbEx, languageCode)
                else e.localizedMessage ?: "Invalid OTP code."
            )
        }
    }
}

@Composable
fun NepalPhoneSignInPanel(
    languageCode: String,
    strings: YtokStrings,
    onAuthSuccess: () -> Unit,
    onAuthError: (String?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var phoneInput by remember { mutableStateOf("") }
    var otpInput by remember { mutableStateOf("") }
    var verifiedPhoneE164 by remember { mutableStateOf<String?>(null) }
    var verificationId by remember { mutableStateOf<String?>(null) }
    var resendToken by remember { mutableStateOf<PhoneAuthProvider.ForceResendingToken?>(null) }
    var isLoading by remember { mutableStateOf(false) }
    var resendSecondsLeft by remember { mutableIntStateOf(0) }
    var statusNotice by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(resendSecondsLeft) {
        if (resendSecondsLeft > 0) {
            delay(1000L)
            resendSecondsLeft -= 1
        }
    }

    val isNepali = languageCode.equals("NE", ignoreCase = true)
    val inOtpStep = verificationId != null && verifiedPhoneE164 != null

    val triggerSendOtp: (PhoneAuthProvider.ForceResendingToken?) -> Unit = { token ->
        val normalized = normalizeNepalPhone(phoneInput)
        if (normalized == null) {
            onAuthError(
                if (isNepali) "कृपया ९८, ९७ वा ९६ बाट सुरु हुने १० अङ्कको नेपाली मोबाइल नम्बर हाल्नुहोस्।"
                else "Enter a valid 10-digit Nepali mobile number (starting with 98, 97, or 96)."
            )
        } else {
            onAuthError(null)
            statusNotice = null
            isLoading = true
            startNepalPhoneVerification(
                context = context,
                e164Phone = normalized,
                languageCode = languageCode,
                resendToken = token,
                scope = scope,
                onCodeSent = { vId, newToken ->
                    isLoading = false
                    verifiedPhoneE164 = normalized
                    verificationId = vId
                    resendToken = newToken
                    resendSecondsLeft = OTP_RESEND_TIMEOUT_SEC
                    statusNotice = if (isNepali) {
                        "${formatNepalDisplay(normalized)} मा ६ अङ्कको OTP पठाइयो।"
                    } else {
                        "6-digit OTP sent to ${formatNepalDisplay(normalized)}."
                    }
                },
                onAuthSuccess = {
                    isLoading = false
                    onAuthError(null)
                    onAuthSuccess()
                },
                onAuthError = { msg ->
                    isLoading = false
                    onAuthError(msg)
                },
            )
        }
    }

    val triggerVerifyOtp: () -> Unit = {
        val vId = verificationId
        val cleanOtp = otpInput.filter { it.isDigit() }
        if (vId == null || cleanOtp.length < 6) {
            onAuthError(
                if (isNepali) "कृपया पूरा ६ अङ्कको OTP कोड हाल्नुहोस्।"
                else "Please enter the complete 6-digit OTP code."
            )
        } else {
            onAuthError(null)
            isLoading = true
            verifyNepalPhoneOtp(
                verificationId = vId,
                smsCode = cleanOtp,
                languageCode = languageCode,
                scope = scope,
                onAuthSuccess = {
                    isLoading = false
                    onAuthError(null)
                    onAuthSuccess()
                },
                onAuthError = { msg ->
                    isLoading = false
                    onAuthError(msg)
                },
            )
        }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (!inOtpStep) {
            OutlinedTextField(
                value = phoneInput,
                onValueChange = { raw ->
                    val filtered = raw.filter { it.isDigit() || it == '+' || it == ' ' || it == '-' }.take(15)
                    phoneInput = filtered
                    onAuthError(null)
                },
                label = { Text(strings.phoneLoginTitle) },
                placeholder = { Text(strings.phonePlaceholder) },
                singleLine = true,
                enabled = !isLoading,
                leadingIcon = {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = YtokPink.copy(alpha = 0.22f),
                        modifier = Modifier.padding(start = 8.dp),
                    ) {
                        Text(
                            text = "NP +977",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = YtokPinkSoft,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                        )
                    }
                },
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Phone,
                    imeAction = ImeAction.Done,
                ),
                keyboardActions = KeyboardActions(onDone = { triggerSendOtp(null) }),
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = YtokPink,
                    unfocusedBorderColor = YtokWhite.copy(alpha = 0.24f),
                    focusedTextColor = YtokWhite,
                    unfocusedTextColor = YtokWhite,
                    focusedLabelColor = YtokPinkSoft,
                    unfocusedLabelColor = YtokWhite.copy(alpha = 0.65f),
                    focusedPlaceholderColor = YtokWhite.copy(alpha = 0.42f),
                    unfocusedPlaceholderColor = YtokWhite.copy(alpha = 0.42f),
                    cursorColor = YtokPink,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("nepal_phone_input"),
            )

            Button(
                onClick = { triggerSendOtp(null) },
                enabled = !isLoading,
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = YtokPink,
                    contentColor = YtokWhite,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("send_otp_button"),
            ) {
                if (isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(22.dp),
                        color = YtokWhite,
                        strokeWidth = 2.5.dp,
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.PhoneAndroid,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = strings.sendOtp,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    )
                }
            }
        } else {
            if (!statusNotice.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xFF10B981).copy(alpha = 0.16f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            tint = Color(0xFF34D399),
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = statusNotice.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = YtokWhite,
                        )
                    }
                }
            }

            OutlinedTextField(
                value = otpInput,
                onValueChange = { raw ->
                    otpInput = raw.filter { it.isDigit() }.take(6)
                    onAuthError(null)
                },
                label = { Text(strings.otpTitle) },
                placeholder = { Text("123456") },
                singleLine = true,
                enabled = !isLoading,
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Sms,
                        contentDescription = null,
                        tint = YtokPinkSoft,
                    )
                },
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Number,
                    imeAction = ImeAction.Done,
                ),
                keyboardActions = KeyboardActions(onDone = { triggerVerifyOtp() }),
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = YtokPink,
                    unfocusedBorderColor = YtokWhite.copy(alpha = 0.24f),
                    focusedTextColor = YtokWhite,
                    unfocusedTextColor = YtokWhite,
                    focusedLabelColor = YtokPinkSoft,
                    unfocusedLabelColor = YtokWhite.copy(alpha = 0.65f),
                    focusedPlaceholderColor = YtokWhite.copy(alpha = 0.42f),
                    unfocusedPlaceholderColor = YtokWhite.copy(alpha = 0.42f),
                    cursorColor = YtokPink,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("otp_code_input"),
            )

            Button(
                onClick = triggerVerifyOtp,
                enabled = !isLoading,
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = YtokPink,
                    contentColor = YtokWhite,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("verify_otp_button"),
            ) {
                if (isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(22.dp),
                        color = YtokWhite,
                        strokeWidth = 2.5.dp,
                    )
                } else {
                    Text(
                        text = strings.verifyOtp,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(
                    onClick = {
                        verificationId = null
                        verifiedPhoneE164 = null
                        otpInput = ""
                        statusNotice = null
                        onAuthError(null)
                    },
                    enabled = !isLoading,
                    modifier = Modifier.testTag("change_phone_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Edit,
                        contentDescription = null,
                        tint = YtokWhite.copy(alpha = 0.78f),
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = strings.changeNumber,
                        color = YtokWhite.copy(alpha = 0.85f),
                        style = MaterialTheme.typography.labelLarge,
                    )
                }

                TextButton(
                    onClick = { triggerSendOtp(resendToken) },
                    enabled = !isLoading && resendSecondsLeft == 0,
                    modifier = Modifier.testTag("resend_otp_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = null,
                        tint = if (resendSecondsLeft == 0) YtokPinkSoft else YtokWhite.copy(alpha = 0.45f),
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = if (resendSecondsLeft > 0) "${strings.resendOtp} (${resendSecondsLeft}s)" else strings.resendOtp,
                        color = if (resendSecondsLeft == 0) YtokPinkSoft else YtokWhite.copy(alpha = 0.45f),
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
        }
    }
}
