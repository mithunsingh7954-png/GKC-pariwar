package com.example.data

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Log
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.GetCredentialProviderConfigurationException
import androidx.credentials.exceptions.GetCredentialUnsupportedException
import androidx.credentials.exceptions.NoCredentialException
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.android.libraries.identity.googleid.GoogleIdTokenParsingException
import com.google.firebase.Firebase
import com.google.firebase.FirebaseException
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.PhoneAuthCredential
import com.google.firebase.auth.PhoneAuthOptions
import com.google.firebase.auth.PhoneAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit

tailrec fun Context?.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

fun normalizeIndianPhone(raw: String): String {
    val trimmed = raw.trim().replace(" ", "").replace("-", "")
    if (trimmed.startsWith("+") && trimmed.length >= 11) return trimmed
    val digits = trimmed.filter(Char::isDigit)
    return when {
        digits.length == 10 -> "+91$digits"
        digits.length == 12 && digits.startsWith("91") -> "+$digits"
        digits.isNotEmpty() && !trimmed.startsWith("+") -> "+91$digits"
        else -> trimmed
    }
}

fun startPhoneOtpVerification(
    context: Context,
    rawPhoneNumber: String,
    resendToken: PhoneAuthProvider.ForceResendingToken? = null,
    onCodeSent: (verificationId: String, token: PhoneAuthProvider.ForceResendingToken) -> Unit,
    onInstantVerified: () -> Unit,
    onVerificationFailed: (String) -> Unit
) {
    val activity = context.findActivity() ?: run {
        onVerificationFailed("Phone OTP requires an active Android Activity.")
        return
    }
    val e164Phone = normalizeIndianPhone(rawPhoneNumber)
    if (!e164Phone.matches(Regex("^\\+[1-9][0-9]{9,14}$"))) {
        onVerificationFailed("Enter a valid 10-digit mobile number or +91 format.")
        return
    }

    val auth = safeFirebaseAuth(context) ?: run {
        onVerificationFailed("Firebase is not configured in this build (missing google-services.json).")
        return
    }

    val callbacks = object : PhoneAuthProvider.OnVerificationStateChangedCallbacks() {
        override fun onVerificationCompleted(credential: PhoneAuthCredential) {
            auth.signInWithCredential(credential)
                .addOnSuccessListener { onInstantVerified() }
                .addOnFailureListener { err ->
                    onVerificationFailed(err.localizedMessage ?: "OTP sign-in failed.")
                }
        }

        override fun onVerificationFailed(e: FirebaseException) {
            Log.w("PhoneAuth", "Phone OTP verification failed", e)
            val msg = when {
                e is FirebaseAuthException && e.errorCode.contains("OPERATION_NOT_ALLOWED", ignoreCase = true) ->
                    "Phone OTP is not yet enabled in Firebase Console (Authentication -> Sign-in method -> Phone). You can enable it in Firebase Console or use Google Sign-In below."
                e.message?.contains("app-not-authorized", ignoreCase = true) == true ->
                    "Play Integrity / reCAPTCHA SHA verification is pending in Firebase Console for Phone Auth. Use Google Sign-In or add release/debug SHA in Firebase Console."
                else -> e.localizedMessage ?: "Phone OTP verification failed."
            }
            onVerificationFailed(msg)
        }

        override fun onCodeSent(
            verificationId: String,
            token: PhoneAuthProvider.ForceResendingToken
        ) {
            onCodeSent(verificationId, token)
        }
    }

    val builder = PhoneAuthOptions.newBuilder(auth)
        .setPhoneNumber(e164Phone)
        .setTimeout(60L, TimeUnit.SECONDS)
        .setActivity(activity)
        .setCallbacks(callbacks)
    if (resendToken != null) {
        builder.setForceResendingToken(resendToken)
    }
    PhoneAuthProvider.verifyPhoneNumber(builder.build())
}

fun verifyPhoneOtpCode(
    verificationId: String,
    otpCode: String,
    scope: CoroutineScope,
    onSuccess: () -> Unit,
    onError: (String) -> Unit
) {
    val cleanOtp = otpCode.trim().filter(Char::isDigit)
    if (cleanOtp.length != 6) {
        onError("Enter the 6-digit OTP code.")
        return
    }
    scope.launch {
        try {
            val credential = PhoneAuthProvider.getCredential(verificationId, cleanOtp)
            Firebase.auth.signInWithCredential(credential).await()
            onSuccess()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("PhoneAuth", "Invalid OTP code", e)
            onError(e.localizedMessage ?: "Invalid or expired OTP code.")
        }
    }
}

@SuppressLint("DiscouragedApi")
private fun resolveDefaultWebClientId(context: Context): String? {
    val resId = context.resources.getIdentifier(
        "default_web_client_id",
        "string",
        context.packageName
    )
    if (resId == 0) return null
    return runCatching { context.getString(resId) }
        .getOrNull()
        ?.trim()
        ?.takeIf { it.isNotEmpty() }
}

fun attemptAutoSignIn(
    context: Context,
    credentialManager: CredentialManager,
    onAuthSuccess: () -> Unit,
    onUnauthenticated: () -> Unit,
    scope: CoroutineScope
) {
    val auth = safeFirebaseAuth(context) ?: run {
        onUnauthenticated()
        return
    }
    if (auth.currentUser != null) {
        onAuthSuccess()
        return
    }
    val activity = context.findActivity() ?: run {
        onUnauthenticated()
        return
    }
    val clientId = resolveDefaultWebClientId(context) ?: run {
        onUnauthenticated()
        return
    }
    val googleIdOption = GetGoogleIdOption.Builder()
        .setFilterByAuthorizedAccounts(true)
        .setServerClientId(clientId)
        .setAutoSelectEnabled(true)
        .build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(googleIdOption)
        .build()

    scope.launch {
        try {
            val cred = credentialManager.getCredential(activity, request).credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
                onAuthSuccess()
            } else {
                onUnauthenticated()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            onUnauthenticated()
        }
    }
}

@Composable
fun GoogleSignInButton(
    label: String,
    modifier: Modifier = Modifier,
    onAuthSuccess: () -> Unit,
    onAuthError: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    var isLoading by remember { mutableStateOf(false) }

    Button(
        onClick = {
            isLoading = true
            onGoogleSignInClicked(
                context = context,
                credentialManager = credentialManager,
                onAuthSuccess = {
                    isLoading = false
                    onAuthSuccess()
                },
                onAuthError = { msg ->
                    isLoading = false
                    onAuthError(msg)
                },
                scope = scope,
                onAuthCancelled = { isLoading = false }
            )
        },
        enabled = !isLoading,
        modifier = modifier
            .fillMaxWidth()
            .height(52.dp)
            .testTag("google_sign_in_button"),
        colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary
        )
    ) {
        if (isLoading) {
            CircularProgressIndicator(
                modifier = Modifier.size(22.dp),
                color = MaterialTheme.colorScheme.onPrimary,
                strokeWidth = 2.dp
            )
        } else {
            Icon(
                imageVector = Icons.Filled.AccountCircle,
                contentDescription = null,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(text = label, style = MaterialTheme.typography.labelLarge)
        }
    }
}

fun formatGoogleSignInError(error: Throwable, packageName: String = ""): String {
    val pkgHint = if (packageName.isNotBlank()) " (package: $packageName)" else ""
    return when (error) {
        is NoCredentialException ->
            "No Google account is available on this device or emulator. Add a Google account in Android Settings -> Accounts, then tap Sign in with Google again."
        is GetCredentialCancellationException ->
            "Google Sign-In was cancelled or blocked by Google Play Services$pkgHint. If you did not cancel, verify a Google account is signed into this device and that this app's SHA-1 signing certificate matches Firebase Console."
        is GetCredentialProviderConfigurationException ->
            "Google Play Services Credential Manager is not configured or needs an update on this device/emulator."
        is GetCredentialUnsupportedException ->
            "Google Sign-In (Credential Manager) is not supported on this device or emulator image. Please test on a Google Play Services enabled device/emulator."
        is GoogleIdTokenParsingException ->
            "Could not parse the Google ID token returned by Google Play Services. Please try again."
        is FirebaseNetworkException ->
            "Network error while contacting Firebase Authentication. Check your internet connection and retry."
        is FirebaseAuthException -> {
            val code = error.errorCode.uppercase()
            when {
                code.contains("OPERATION_NOT_ALLOWED") ->
                    "Google Sign-In is disabled in Firebase Console (Authentication -> Sign-in method -> Google). Enable it and retry."
                code.contains("INVALID_API_KEY") || code.contains("API_KEY") ->
                    "Invalid Firebase API key configuration$pkgHint. Re-download google-services.json from Firebase Console."
                code.contains("NETWORK") ->
                    "Network request failed during Firebase sign-in. Check Wi-Fi or mobile data and retry."
                code.contains("INVALID_CREDENTIAL") || code.contains("INVALID_ID_TOKEN") ->
                    "The Google sign-in credential was rejected or expired. Please select your Google account again."
                code.contains("USER_DISABLED") ->
                    "This Google account has been disabled in Firebase Authentication. Contact the administrator."
                code.contains("UNAUTHORIZED") ->
                    "This app or domain is not authorized for Firebase Authentication$pkgHint."
                else ->
                    "Firebase Authentication failed ($code): ${error.localizedMessage ?: "Please try again."}"
            }
        }
        is GetCredentialException ->
            "Google Sign-In could not complete (${error.type}): ${error.errorMessage ?: error.localizedMessage ?: "Please retry."}"
        else -> {
            val raw = error.localizedMessage ?: error.message.orEmpty()
            when {
                raw.contains("unauthorized-domain", ignoreCase = true) || raw.contains("UNAUTHORIZED", ignoreCase = true) ->
                    "Firebase Auth authorization error$pkgHint. Verify the SHA-1 fingerprint and OAuth clients in Firebase Console."
                raw.contains("operation-not-allowed", ignoreCase = true) ->
                    "Google Sign-In provider is disabled in Firebase Console (Authentication -> Sign-in method -> Google)."
                raw.contains("invalid-api-key", ignoreCase = true) ->
                    "Invalid Firebase API key. Check google-services.json in app/."
                raw.contains("network", ignoreCase = true) ->
                    "Network error during Google Sign-In. Check your internet connection and try again."
                else -> raw.ifBlank { "Google Sign-In failed. Please try again." }
            }
        }
    }
}

fun onGoogleSignInClicked(
    context: Context,
    credentialManager: CredentialManager,
    onAuthSuccess: () -> Unit,
    onAuthError: (String) -> Unit,
    scope: CoroutineScope,
    onAuthCancelled: () -> Unit = {}
) {
    val activity = context.findActivity() ?: run {
        Log.e("Auth", "Google Sign-In aborted: no Activity found in context chain")
        onAuthError("Unable to launch Google Sign-In without an active Android screen.")
        return
    }
    val auth = safeFirebaseAuth(context) ?: run {
        Log.e("Auth", "Google Sign-In aborted: FirebaseApp is not initialized (missing google-services.json)")
        onAuthError("Firebase configuration (google-services.json) is missing in this build. Configure GOOGLE_SERVICES_JSON_BASE64 or include app/google-services.json.")
        return
    }
    val clientId = resolveDefaultWebClientId(context)
    if (clientId.isNullOrBlank()) {
        Log.e("Auth", "Google Sign-In aborted: missing or blank default_web_client_id resource")
        onAuthError("Google Sign-In configuration missing: default_web_client_id not found in google-services.json.")
        return
    }
    Log.i(
        "Auth",
        "Launching Credential Manager Google Sign-In (pkg=${context.packageName}, webClientSuffix=${clientId.takeLast(24)})"
    )
    val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(signInOption)
        .build()

    scope.launch {
        try {
            val cred = credentialManager.getCredential(activity, request).credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val googleIdCred = GoogleIdTokenCredential.createFrom(cred.data)
                val token = googleIdCred.idToken
                Log.i("Auth", "Google ID token received; exchanging with Firebase Auth")
                val authResult = auth
                    .signInWithCredential(GoogleAuthProvider.getCredential(token, null))
                    .await()
                val signedInUser = authResult.user
                Log.i(
                    "Auth",
                    "Firebase Google Sign-In succeeded (uid=${signedInUser?.uid}, emailVerified=${signedInUser?.isEmailVerified})"
                )
                onAuthSuccess()
            } else {
                Log.e("Auth", "Unexpected credential type returned: ${cred.type}")
                onAuthError("Unexpected credential type (${cred.type}). Please select a Google account.")
            }
        } catch (e: GetCredentialCancellationException) {
            Log.w(
                "Auth",
                "Google Sign-In cancelled/dismissed (pkg=${context.packageName}, msg=${e.message}). " +
                    "Note: On Android emulators/debug builds, Play Services also cancels if SHA-1 is missing or no Google account is signed in.",
                e
            )
            onAuthCancelled()
            onAuthError(formatGoogleSignInError(e, context.packageName))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(
                "Auth",
                "Google Sign-In failed (type=${e::class.java.simpleName}, pkg=${context.packageName}, msg=${e.message})",
                e
            )
            onAuthError(formatGoogleSignInError(e, context.packageName))
        }
    }
}

fun performSignOut(
    credentialManager: CredentialManager,
    scope: CoroutineScope,
    onSignOutComplete: () -> Unit = {}
) {
    scope.launch {
        withContext(NonCancellable) {
            try {
                credentialManager.clearCredentialState(ClearCredentialStateRequest())
            } catch (e: Exception) {
                Log.w("Auth", "Failed to clear credential state: ${e.message}")
            } finally {
                runCatching { Firebase.auth.signOut() }
                onSignOutComplete()
            }
        }
    }
}
