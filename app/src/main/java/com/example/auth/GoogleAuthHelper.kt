package com.example.auth

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Log
import android.util.Patterns
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.GetCredentialUnsupportedException
import androidx.credentials.exceptions.NoCredentialException
import com.example.R
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicReference

private const val AUTH_TAG = "Auth"

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

fun FirebaseAuth.authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
    val listener = FirebaseAuth.AuthStateListener { auth ->
        trySend(auth.currentUser)
    }
    addAuthStateListener(listener)
    awaitClose { removeAuthStateListener(listener) }
}

/**
 * Silent Auto-Sign-In on Startup using GetGoogleIdOption (single option per GetCredentialRequest).
 */
fun attemptAutoSignIn(
    context: Context,
    credentialManager: CredentialManager,
    onAuthSuccess: () -> Unit,
    onUnauthenticated: () -> Unit,
    scope: CoroutineScope
) {
    if (Firebase.auth.currentUser != null) {
        onAuthSuccess()
        return
    }
    val clientId = try {
        context.getString(R.string.default_web_client_id)
    } catch (_: Exception) {
        onUnauthenticated()
        return
    }
    val activityContext = context.findActivity() ?: context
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
            val cred = credentialManager.getCredential(activityContext, request).credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
                onAuthSuccess()
            } else {
                onUnauthenticated()
            }
        } catch (_: Exception) {
            onUnauthenticated()
        }
    }
}

/**
 * Interactive Google Sign-In using GetSignInWithGoogleOption (single option per GetCredentialRequest).
 */
fun onGoogleSignInClicked(
    context: Context,
    credentialManager: CredentialManager,
    onAuthSuccess: () -> Unit,
    onAuthError: (String) -> Unit,
    scope: CoroutineScope,
    onAuthCancelled: () -> Unit = {},
    isHindi: Boolean = false,
    onPostSignInPersist: suspend (FirebaseUser?) -> Unit = {}
) {
    val clientId = try {
        context.getString(R.string.default_web_client_id)
    } catch (_: Exception) {
        onAuthError(
            if (isHindi) "Google साइन-इन कॉन्फ़िगरेशन उपलब्ध नहीं है (default_web_client_id)।"
            else "Google Sign-In configuration missing: default_web_client_id not found."
        )
        return
    }
    val activity = context.findActivity()
    if (activity == null) {
        onAuthError(
            if (isHindi) "Google साइन-इन विंडो लॉन्च नहीं हो सकी। कृपया ऐप पुनः खोलें।"
            else "Unable to launch Google Sign-In from this screen. Please reopen the app."
        )
        return
    }
    val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(signInOption)
        .build()

    scope.launch {
        try {
            val cred = credentialManager.getCredential(activity, request).credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                val authResult = Firebase.auth
                    .signInWithCredential(GoogleAuthProvider.getCredential(token, null))
                    .await()
                withContext(NonCancellable) {
                    onPostSignInPersist(authResult.user ?: Firebase.auth.currentUser)
                }
                onAuthSuccess()
            } else {
                onAuthError(
                    if (isHindi) "अमान्य क्रेडेंशियल प्राप्त हुआ। कृपया पुनः प्रयास करें।"
                    else "Unexpected credential type received. Please try again."
                )
            }
        } catch (e: GetCredentialCancellationException) {
            Log.w(AUTH_TAG, "Google Sign-In flow cancelled or dismissed: ${e.message}", e)
            onAuthCancelled()
        } catch (e: NoCredentialException) {
            Log.w(AUTH_TAG, "No Google credential available on device: ${e.message}", e)
            onAuthError(
                if (isHindi) {
                    "इस डिवाइस पर कोई Google खाता नहीं मिला। कृपया फ़ोन की Settings > Accounts में Google खाता जोड़ें और फिर प्रयास करें।"
                } else {
                    "No Google account found on this device. Please add a Google account in device Settings > Accounts and try again."
                }
            )
        } catch (e: GetCredentialUnsupportedException) {
            Log.e(AUTH_TAG, "Credential Manager unsupported: ${e.message}", e)
            onAuthError(
                if (isHindi) {
                    "इस डिवाइस पर Google Play Services अपडेट करें ताकि खाता बनाया जा सके।"
                } else {
                    "Please update Google Play Services on this device to create your account."
                }
            )
        } catch (e: GetCredentialException) {
            Log.e(AUTH_TAG, "Google Sign-In credential error: ${e.type} - ${e.errorMessage}", e)
            val detail = e.errorMessage?.toString()?.takeIf { it.isNotBlank() } ?: e.localizedMessage
            onAuthError(
                if (!detail.isNullOrBlank()) detail
                else if (isHindi) "Google सत्यापन विफल रहा। कृपया इंटरनेट और Google Play Services जाँचें।"
                else "Google verification failed. Please check your internet connection and Google Play Services."
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(AUTH_TAG, "Google Sign-In failed", e)
            onAuthError(
                e.localizedMessage?.takeIf { it.isNotBlank() }
                    ?: if (isHindi) "खाता बनाना विफल रहा। कृपया पुनः प्रयास करें।"
                    else "Sign in failed. Please try again."
            )
        }
    }
}

/**
 * Profile fields captured on the Sign Up tab before completing Firebase Google Sign-In,
 * applied once during ChatmiRepository.ensureUserBootstrap().
 */
data class PendingSignUpProfile(
    val displayName: String,
    val countryCode: String = "+91",
    val phoneNumber: String = "",
    val about: String = "",
    val language: String = "en"
)

object PendingSignUpHolder {
    private val pendingRef = AtomicReference<PendingSignUpProfile?>(null)

    fun save(profile: PendingSignUpProfile) {
        pendingRef.set(profile)
    }

    fun consume(): PendingSignUpProfile? = pendingRef.getAndSet(null)

    fun clear() {
        pendingRef.set(null)
    }
}

/**
 * Normalized username identifier supporting either an Email ID or a 10-15 digit Mobile Number.
 */
data class ResolvedAuthIdentifier(
    val normalizedKey: String,
    val isPhone: Boolean,
    val normalizedPhone: String,
    val defaultDisplayName: String
)

fun resolveAuthIdentifier(rawInput: String): ResolvedAuthIdentifier? {
    val trimmed = rawInput.trim()
    if (trimmed.isEmpty()) return null

    if (Patterns.EMAIL_ADDRESS.matcher(trimmed).matches()) {
        val cleanEmail = trimmed.lowercase()
        val localName = cleanEmail.substringBefore("@").ifBlank { "Chatmi Member" }
        return ResolvedAuthIdentifier(
            normalizedKey = cleanEmail,
            isPhone = false,
            normalizedPhone = "",
            defaultDisplayName = localName.take(80)
        )
    }

    // Check if input is a mobile number (allow +, spaces, dashes, parentheses; disallow letters)
    if (trimmed.any { it.isLetter() }) return null
    val digitsOnly = trimmed.filter { it.isDigit() }
    if (digitsOnly.length !in 10..15) return null

    val canonicalDigits = when {
        digitsOnly.length == 10 -> "91$digitsOnly"
        digitsOnly.length == 11 && digitsOnly.startsWith("0") -> "91${digitsOnly.drop(1)}"
        else -> digitsOnly
    }
    val localPhone10 = if (canonicalDigits.startsWith("91") && canonicalDigits.length == 12) {
        canonicalDigits.drop(2)
    } else {
        canonicalDigits
    }
    return ResolvedAuthIdentifier(
        normalizedKey = "phone:$canonicalDigits",
        isPhone = true,
        normalizedPhone = localPhone10.take(15),
        defaultDisplayName = "Member ${localPhone10.takeLast(4)}"
    )
}

fun isValidSixDigitPin(pin: String): Boolean = pin.length == 6 && pin.all { it.isDigit() }

/**
 * Creates a Chatmi account using ONLY Email ID or Mobile Number + a 6-digit numeric password (0-9),
 * completing Firebase authentication via the provisioned Google Sign-In provider (Credential Manager)
 * and securely storing the salted 6-digit PIN hash for fast verified sign-in.
 */
fun signUpWithEmailOrPhone(
    context: Context,
    credentialManager: CredentialManager,
    pinStore: LocalPinAuthStore,
    identifier: String,
    sixDigitPassword: String,
    language: String,
    isHindi: Boolean,
    onAuthSuccess: () -> Unit,
    onAuthError: (String) -> Unit,
    onAuthCancelled: () -> Unit,
    scope: CoroutineScope
) {
    val resolved = resolveAuthIdentifier(identifier)
    if (resolved == null) {
        onAuthError(
            if (isHindi) "कृपया मान्य ईमेल आईडी या 10 अंकों का मोबाइल नंबर दर्ज करें।"
            else "Please enter a valid Email ID or 10-digit Mobile Number."
        )
        return
    }
    if (!isValidSixDigitPin(sixDigitPassword)) {
        onAuthError(
            if (isHindi) "कृपया ठीक 6 अंकों का संख्यात्मक पासवर्ड (0-9) दर्ज करें।"
            else "Please enter an exact 6-digit numeric password (0–9)."
        )
        return
    }

    PendingSignUpHolder.save(
        PendingSignUpProfile(
            displayName = resolved.defaultDisplayName,
            countryCode = "+91",
            phoneNumber = resolved.normalizedPhone,
            about = "",
            language = language
        )
    )

    onGoogleSignInClicked(
        context = context,
        credentialManager = credentialManager,
        onAuthSuccess = onAuthSuccess,
        onAuthError = { msg ->
            PendingSignUpHolder.clear()
            onAuthError(msg)
        },
        scope = scope,
        onAuthCancelled = {
            PendingSignUpHolder.clear()
            onAuthCancelled()
        },
        isHindi = isHindi,
        onPostSignInPersist = { user ->
            val googleEmail = user?.email.orEmpty()
            pinStore.savePinAccount(
                normalizedIdentifier = resolved.normalizedKey,
                sixDigitPin = sixDigitPassword,
                linkedGoogleEmail = googleEmail
            )
        }
    )
}

/**
 * Signs in an existing user by verifying their Email ID or Mobile Number + 6-digit numeric password,
 * then completing the Firebase session via Credential Manager Google Sign-In.
 */
fun signInWithEmailOrPhone(
    context: Context,
    credentialManager: CredentialManager,
    pinStore: LocalPinAuthStore,
    identifier: String,
    sixDigitPassword: String,
    isHindi: Boolean,
    onAuthSuccess: () -> Unit,
    onAuthError: (String) -> Unit,
    onAuthCancelled: () -> Unit,
    scope: CoroutineScope
) {
    val resolved = resolveAuthIdentifier(identifier)
    if (resolved == null) {
        onAuthError(
            if (isHindi) "कृपया मान्य ईमेल आईडी या 10 अंकों का मोबाइल नंबर दर्ज करें।"
            else "Please enter a valid Email ID or 10-digit Mobile Number."
        )
        return
    }
    if (!isValidSixDigitPin(sixDigitPassword)) {
        onAuthError(
            if (isHindi) "कृपया अपना 6 अंकों का संख्यात्मक पासवर्ड दर्ज करें।"
            else "Please enter your 6-digit numeric password."
        )
        return
    }

    PendingSignUpHolder.clear()
    scope.launch {
        val existsLocally = pinStore.hasAccount(resolved.normalizedKey)
        if (!existsLocally) {
            onAuthError(
                if (isHindi) {
                    "इस ईमेल या मोबाइल नंबर से अभी खाता नहीं बना है। कृपया पहले 'नया खाता बनाएँ' पर जाएँ या नीचे Google से साइन इन करें।"
                } else {
                    "No account registered with this Email/Mobile on this device yet. Tap 'Create Account' to sign up or use Google Sign-In below."
                }
            )
            return@launch
        }

        val pinMatches = pinStore.verifyPin(resolved.normalizedKey, sixDigitPassword)
        if (!pinMatches) {
            onAuthError(
                if (isHindi) {
                    "ईमेल/मोबाइल नंबर या 6 अंकों का पासवर्ड गलत है। कृपया पुनः जाँचें या 'पासवर्ड भूल गए' चुनें।"
                } else {
                    "Incorrect Email/Mobile Number or 6-digit password. Please check or tap Forgot Password."
                }
            )
            return@launch
        }

        onGoogleSignInClicked(
            context = context,
            credentialManager = credentialManager,
            onAuthSuccess = onAuthSuccess,
            onAuthError = onAuthError,
            scope = scope,
            onAuthCancelled = onAuthCancelled,
            isHindi = isHindi
        )
    }
}

/**
 * Verifies account ownership via Google Sign-In and resets the user's 6-digit numeric password
 * for their Email ID or Mobile Number.
 */
fun recoverAndResetSixDigitPin(
    context: Context,
    credentialManager: CredentialManager,
    pinStore: LocalPinAuthStore,
    identifier: String,
    newSixDigitPassword: String,
    isHindi: Boolean,
    onSuccess: (String) -> Unit,
    onError: (String) -> Unit,
    onCancelled: () -> Unit,
    scope: CoroutineScope
) {
    val resolved = resolveAuthIdentifier(identifier)
    if (resolved == null) {
        onError(
            if (isHindi) "कृपया अपना पंजीकृत ईमेल आईडी या 10 अंकों का मोबाइल नंबर दर्ज करें।"
            else "Please enter your registered Email ID or 10-digit Mobile Number."
        )
        return
    }
    if (!isValidSixDigitPin(newSixDigitPassword)) {
        onError(
            if (isHindi) "कृपया नया 6 अंकों का संख्यात्मक पासवर्ड (0-9) दर्ज करें।"
            else "Please enter a new exact 6-digit numeric password (0–9)."
        )
        return
    }

    onGoogleSignInClicked(
        context = context,
        credentialManager = credentialManager,
        onAuthSuccess = {
            onSuccess(
                if (isHindi) {
                    "आपका नया 6 अंकों का पासवर्ड सफलतापूर्वक सेट हो गया है और आप लॉगिन हो गए हैं।"
                } else {
                    "Your new 6-digit numeric password has been saved and you are now signed in."
                }
            )
        },
        onAuthError = onError,
        scope = scope,
        onAuthCancelled = onCancelled,
        isHindi = isHindi,
        onPostSignInPersist = { user ->
            val googleEmail = user?.email.orEmpty()
            pinStore.savePinAccount(
                normalizedIdentifier = resolved.normalizedKey,
                sixDigitPin = newSixDigitPassword,
                linkedGoogleEmail = googleEmail
            )
        }
    )
}

/**
 * Safe sign-out wrapping credential state clear and Firebase.auth.signOut inside NonCancellable.
 */
fun performSignOut(
    credentialManager: CredentialManager,
    scope: CoroutineScope,
    onSignOutComplete: () -> Unit = {}
) {
    PendingSignUpHolder.clear()
    scope.launch {
        withContext(NonCancellable) {
            try {
                credentialManager.clearCredentialState(ClearCredentialStateRequest())
            } catch (e: Exception) {
                Log.w(AUTH_TAG, "Failed to clear credential state: ${e.message}")
            } finally {
                Firebase.auth.signOut()
                onSignOutComplete()
            }
        }
    }
}
