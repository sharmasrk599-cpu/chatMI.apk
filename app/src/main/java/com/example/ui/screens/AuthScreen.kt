package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Login
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.LockReset
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.auth.LocalPinAuthStore
import com.example.auth.PendingSignUpHolder
import com.example.auth.PendingSignUpProfile
import com.example.auth.attemptAutoSignIn
import com.example.auth.isValidSixDigitPin
import com.example.auth.normalizeAsciiDigits
import com.example.auth.onGoogleSignInClicked
import com.example.auth.recoverAndResetSixDigitPin
import com.example.auth.resolveAuthIdentifier
import com.example.auth.signInWithEmailOrPhone
import com.example.auth.signUpWithEmailOrPhone
import com.example.data.TermsAcceptanceState
import com.example.data.TermsAndConditionsStore
import com.example.i18n.stringsFor
import com.example.ui.components.TermsAndConditionsDialog
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private enum class AuthMode {
    SIGN_IN,
    SIGN_UP,
    FORGOT
}

private enum class ActiveAuthAction {
    NONE,
    PRIMARY,
    GOOGLE
}

private const val GOOGLE_ACCOUNT_RECOVERY_URL = "https://accounts.google.com/signin/recovery"

@Composable
fun AuthScreen(
    language: String,
    onLanguageChange: (String) -> Unit,
    onAuthSuccess: () -> Unit
) {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val pinStore = remember(context) { LocalPinAuthStore(context.applicationContext) }
    val termsStore = remember(context) { TermsAndConditionsStore(context.applicationContext) }
    val termsState by termsStore.acceptanceFlow.collectAsStateWithLifecycle(initialValue = TermsAcceptanceState())
    val strings = stringsFor(language)
    val isHindi = language == "hi"

    var authMode by remember { mutableStateOf(AuthMode.SIGN_IN) }
    var isLoading by remember { mutableStateOf(false) }
    var activeAuthAction by remember { mutableStateOf(ActiveAuthAction.NONE) }
    var autoSignInJob by remember { mutableStateOf<Job?>(null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var errorEventId by remember { mutableIntStateOf(0) }
    var successMessage by remember { mutableStateOf<String?>(null) }
    val scrollState = rememberScrollState()
    var acceptedTerms by remember { mutableStateOf(true) }
    LaunchedEffect(termsState.isCurrentVersionAccepted) {
        if (termsState.isCurrentVersionAccepted) {
            acceptedTerms = true
        }
    }
    var showTermsDialog by remember { mutableStateOf(false) }
    var pendingAfterTerms by remember { mutableStateOf<(() -> Unit)?>(null) }
    var showPrivacyPolicy by remember { mutableStateOf(false) }

    // Sign In fields: Username, Email ID, or Mobile Number + 6-digit numeric password
    var signInIdentifier by remember { mutableStateOf("") }
    var signInPin by remember { mutableStateOf("") }
    var showSignInPin by remember { mutableStateOf(false) }
    var signInIdentifierError by remember { mutableStateOf<String?>(null) }
    var signInPinError by remember { mutableStateOf<String?>(null) }

    // Sign Up fields: ONLY Username/Email/Mobile + 6-digit numeric password
    var signUpIdentifier by remember { mutableStateOf("") }
    var signUpPin by remember { mutableStateOf("") }
    var showSignUpPin by remember { mutableStateOf(false) }
    var signUpIdentifierError by remember { mutableStateOf<String?>(null) }
    var signUpPinError by remember { mutableStateOf<String?>(null) }

    // Forgot Password / Account Recovery fields
    var forgotIdentifier by remember { mutableStateOf("") }
    var forgotNewPin by remember { mutableStateOf("") }
    var showForgotNewPin by remember { mutableStateOf(false) }

    fun reportError(message: String) {
        errorMessage = message
        errorEventId++
    }

    fun clearFieldErrors() {
        signInIdentifierError = null
        signInPinError = null
        signUpIdentifierError = null
        signUpPinError = null
    }

    fun cancelAutoSignIn() {
        autoSignInJob?.cancel()
        autoSignInJob = null
    }

    if (showPrivacyPolicy) {
        BackHandler { showPrivacyPolicy = false }
        PrivacyPolicyScreen(
            initialHindi = isHindi,
            onBack = { showPrivacyPolicy = false },
            onShowFeedback = { msg ->
                Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
            }
        )
        return
    }

    if (authMode != AuthMode.SIGN_IN) {
        BackHandler {
            authMode = AuthMode.SIGN_IN
            errorMessage = null
            successMessage = null
            clearFieldErrors()
        }
    }

    LaunchedEffect(Unit) {
        autoSignInJob = attemptAutoSignIn(
            context = context,
            credentialManager = credentialManager,
            onAuthSuccess = {
                autoSignInJob = null
                onAuthSuccess()
            },
            onUnauthenticated = {
                autoSignInJob = null
            },
            scope = scope
        )
    }

    LaunchedEffect(errorEventId) {
        if (errorEventId > 0 && errorMessage != null && scrollState.maxValue > 0) {
            scrollState.animateScrollTo(scrollState.maxValue)
        }
    }

    fun launchExternalUrl(url: String, fallbackMsg: String) {
        try {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        } catch (_: Exception) {
            if (url.startsWith("mailto:", ignoreCase = true)) {
                runCatching {
                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    cm.setPrimaryClip(
                        ClipData.newPlainText("ChatMI Support Email", ChatmiPrivacyPolicyCatalog.CONTACT_EMAIL)
                    )
                }
                successMessage = if (isHindi) {
                    "सहायता ईमेल कॉपी हो गया: ${ChatmiPrivacyPolicyCatalog.CONTACT_EMAIL}"
                } else {
                    "Support email copied: ${ChatmiPrivacyPolicyCatalog.CONTACT_EMAIL}"
                }
            } else {
                errorMessage = fallbackMsg
            }
        }
    }

    fun dismissKeyboard() {
        focusManager.clearFocus(force = true)
        keyboardController?.hide()
    }

    fun cancelledFeedbackMessage(): String = if (isHindi) {
        "खाता पूरा करने के लिए Google अकाउंट चुनना आवश्यक है। यदि Google साइन-इन विंडो नहीं खुली, तो कृपया जाँचें कि डिवाइस में Google खाता लॉगिन है और पुनः प्रयास करें।"
    } else {
        "Please select a Google account to complete this step. If the Google picker didn't appear, check that a Google account is signed in on this device and try again."
    }

    fun ensureTermsAccepted(onContinue: () -> Unit): Boolean {
        if (!acceptedTerms) {
            pendingAfterTerms = onContinue
            reportError(
                if (isHindi) "आगे बढ़ने के लिए नियम एवं शर्तें स्वीकार करें।"
                else "Please accept the Terms & Conditions to continue."
            )
            showTermsDialog = true
            return false
        }
        return true
    }

    fun executePinSignIn() {
        cancelAutoSignIn()
        dismissKeyboard()
        errorMessage = null
        successMessage = null
        clearFieldErrors()
        isLoading = true
        activeAuthAction = ActiveAuthAction.PRIMARY
        scope.launch { termsStore.recordAcceptance() }
        signInWithEmailOrPhone(
            context = context,
            credentialManager = credentialManager,
            pinStore = pinStore,
            identifier = signInIdentifier,
            sixDigitPassword = signInPin,
            isHindi = isHindi,
            onAuthSuccess = {
                isLoading = false
                activeAuthAction = ActiveAuthAction.NONE
                onAuthSuccess()
            },
            onAuthError = { msg ->
                isLoading = false
                activeAuthAction = ActiveAuthAction.NONE
                reportError(msg)
            },
            onAuthCancelled = {
                isLoading = false
                activeAuthAction = ActiveAuthAction.NONE
                reportError(cancelledFeedbackMessage())
            },
            scope = scope
        )
    }

    fun startPinSignIn() {
        cancelAutoSignIn()
        dismissKeyboard()
        errorMessage = null
        successMessage = null
        clearFieldErrors()
        if (resolveAuthIdentifier(signInIdentifier) == null) {
            val msg = if (isHindi) {
                "कृपया मान्य यूज़रनेम, ईमेल आईडी या 10 अंकों का मोबाइल नंबर दर्ज करें।"
            } else {
                "Please enter a valid Username, Email ID, or 10-digit Mobile Number."
            }
            signInIdentifierError = msg
            reportError(msg)
            return
        }
        if (!isValidSixDigitPin(signInPin)) {
            val msg = if (isHindi) {
                "कृपया अपना 6 अंकों का संख्यात्मक पासवर्ड दर्ज करें।"
            } else {
                "Please enter your 6-digit numeric password."
            }
            signInPinError = msg
            reportError(msg)
            return
        }
        if (!ensureTermsAccepted { executePinSignIn() }) return
        executePinSignIn()
    }

    fun executePinSignUp() {
        cancelAutoSignIn()
        dismissKeyboard()
        errorMessage = null
        successMessage = null
        clearFieldErrors()
        isLoading = true
        activeAuthAction = ActiveAuthAction.PRIMARY
        scope.launch { termsStore.recordAcceptance() }
        signUpWithEmailOrPhone(
            context = context,
            credentialManager = credentialManager,
            pinStore = pinStore,
            identifier = signUpIdentifier,
            sixDigitPassword = signUpPin,
            language = language,
            isHindi = isHindi,
            onAuthSuccess = {
                isLoading = false
                activeAuthAction = ActiveAuthAction.NONE
                onAuthSuccess()
            },
            onAuthError = { msg ->
                isLoading = false
                activeAuthAction = ActiveAuthAction.NONE
                reportError(msg)
            },
            onAuthCancelled = {
                isLoading = false
                activeAuthAction = ActiveAuthAction.NONE
                reportError(cancelledFeedbackMessage())
            },
            scope = scope
        )
    }

    fun startPinSignUp() {
        cancelAutoSignIn()
        dismissKeyboard()
        errorMessage = null
        successMessage = null
        clearFieldErrors()
        if (resolveAuthIdentifier(signUpIdentifier) == null) {
            val trimmed = signUpIdentifier.trim()
            val msg = when {
                trimmed.isEmpty() -> if (isHindi) {
                    "कृपया अपना यूज़रनेम, ईमेल आईडी या 10 अंकों का मोबाइल नंबर दर्ज करें।"
                } else {
                    "Please enter your Username, Email ID, or 10-digit Mobile Number."
                }
                trimmed.contains("@") -> if (isHindi) {
                    "कृपया सही ईमेल आईडी दर्ज करें (जैसे name@gmail.com)।"
                } else {
                    "Please enter a valid Email ID (e.g. name@gmail.com)."
                }
                !trimmed.any { it.isLetter() } -> if (isHindi) {
                    "कृपया पूरा 10 अंकों का मोबाइल नंबर दर्ज करें।"
                } else {
                    "Please enter a complete 10-digit Mobile Number."
                }
                else -> if (isHindi) {
                    "यूज़रनेम कम से कम 3 अक्षरों का होना चाहिए।"
                } else {
                    "Username must be at least 3 characters long."
                }
            }
            signUpIdentifierError = msg
            reportError(msg)
            return
        }
        if (!isValidSixDigitPin(signUpPin)) {
            val msg = if (isHindi) {
                "कृपया ठीक 6 अंकों का संख्यात्मक पासवर्ड (0–9) दर्ज करें। अभी ${signUpPin.length}/6 अंक हैं।"
            } else {
                "Please enter an exact 6-digit numeric password (0–9). Currently ${signUpPin.length}/6 digits."
            }
            signUpPinError = msg
            reportError(msg)
            return
        }
        if (!ensureTermsAccepted { executePinSignUp() }) return
        executePinSignUp()
    }

    fun executeGoogleAuthentication(fromSignUpTab: Boolean = false) {
        cancelAutoSignIn()
        dismissKeyboard()
        clearFieldErrors()
        val optionalResolved = if (fromSignUpTab) resolveAuthIdentifier(signUpIdentifier) else null
        val optionalPin = if (fromSignUpTab) normalizeAsciiDigits(signUpPin).takeIf { it.length == 6 } else null
        if (optionalResolved != null) {
            PendingSignUpHolder.save(
                PendingSignUpProfile(
                    displayName = optionalResolved.defaultDisplayName,
                    countryCode = "+91",
                    phoneNumber = optionalResolved.normalizedPhone,
                    about = "",
                    language = language
                )
            )
        } else {
            PendingSignUpHolder.clear()
        }
        errorMessage = null
        successMessage = null
        isLoading = true
        activeAuthAction = ActiveAuthAction.GOOGLE
        scope.launch { termsStore.recordAcceptance() }
        onGoogleSignInClicked(
            context = context,
            credentialManager = credentialManager,
            onAuthSuccess = {
                isLoading = false
                activeAuthAction = ActiveAuthAction.NONE
                onAuthSuccess()
            },
            onAuthError = { msg ->
                isLoading = false
                activeAuthAction = ActiveAuthAction.NONE
                PendingSignUpHolder.clear()
                reportError(msg)
            },
            scope = scope,
            onAuthCancelled = {
                isLoading = false
                activeAuthAction = ActiveAuthAction.NONE
                PendingSignUpHolder.clear()
                reportError(cancelledFeedbackMessage())
            },
            isHindi = isHindi,
            onPostSignInPersist = { user ->
                if (optionalResolved != null && optionalPin != null) {
                    pinStore.savePinAccount(
                        normalizedIdentifier = optionalResolved.normalizedKey,
                        sixDigitPin = optionalPin,
                        linkedGoogleEmail = user?.email.orEmpty()
                    )
                }
            }
        )
    }

    fun startGoogleAuthentication(fromSignUpTab: Boolean = false) {
        cancelAutoSignIn()
        dismissKeyboard()
        if (!ensureTermsAccepted { executeGoogleAuthentication(fromSignUpTab = fromSignUpTab) }) return
        executeGoogleAuthentication(fromSignUpTab = fromSignUpTab)
    }

    fun startPinRecovery() {
        cancelAutoSignIn()
        dismissKeyboard()
        errorMessage = null
        successMessage = null
        if (resolveAuthIdentifier(forgotIdentifier) == null) {
            errorMessage = if (isHindi) {
                "कृपया अपना पंजीकृत ईमेल आईडी या 10 अंकों का मोबाइल नंबर दर्ज करें।"
            } else {
                "Please enter your registered Email ID or 10-digit Mobile Number."
            }
            return
        }
        if (!isValidSixDigitPin(forgotNewPin)) {
            errorMessage = if (isHindi) {
                "कृपया नया ठीक 6 अंकों का संख्यात्मक पासवर्ड (0–9) दर्ज करें।"
            } else {
                "Please enter a new exact 6-digit numeric password (0–9)."
            }
            return
        }
        isLoading = true
        activeAuthAction = ActiveAuthAction.PRIMARY
        recoverAndResetSixDigitPin(
            context = context,
            credentialManager = credentialManager,
            pinStore = pinStore,
            identifier = forgotIdentifier,
            newSixDigitPassword = forgotNewPin,
            isHindi = isHindi,
            onSuccess = { msg ->
                isLoading = false
                activeAuthAction = ActiveAuthAction.NONE
                successMessage = msg
                onAuthSuccess()
            },
            onError = { msg ->
                isLoading = false
                activeAuthAction = ActiveAuthAction.NONE
                errorMessage = msg
            },
            onCancelled = {
                isLoading = false
                activeAuthAction = ActiveAuthAction.NONE
                errorMessage = cancelledFeedbackMessage()
            },
            scope = scope
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.08f),
                        MaterialTheme.colorScheme.background,
                        MaterialTheme.colorScheme.background
                    )
                )
            )
            .safeDrawingPadding(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 520.dp)
                .fillMaxSize()
                .verticalScroll(scrollState)
                .padding(horizontal = 20.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Left-to-Right Brand Header: Chatmi (left) + Made in India (right)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_chatmi_cm_logo),
                        contentDescription = stringResource(R.string.cd_app_logo),
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .testTag("auth_chatmi_cm_logo"),
                        contentScale = ContentScale.Crop
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = strings.appName,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        softWrap = false
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = RoundedCornerShape(50),
                    modifier = Modifier.testTag("auth_made_in_india_label")
                ) {
                    Text(
                        text = "Made in India",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = strings.subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(
                        selected = language == "en",
                        onClick = { onLanguageChange("en") },
                        label = { Text("EN") },
                        leadingIcon = if (language == "en") {
                            { Icon(Icons.Default.Language, contentDescription = null, modifier = Modifier.size(15.dp)) }
                        } else null,
                        modifier = Modifier.testTag("lang_en_chip")
                    )
                    FilterChip(
                        selected = language == "hi",
                        onClick = { onLanguageChange("hi") },
                        label = { Text("हिंदी") },
                        modifier = Modifier.testTag("lang_hi_chip")
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Compact Hero Banner
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(144.dp)
                    .clip(MaterialTheme.shapes.extraLarge)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_welcome_hero),
                    contentDescription = stringResource(R.string.cd_welcome_banner),
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Transparent, Color(0xD90F172A))
                            )
                        )
                )
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(14.dp)
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.tertiary,
                        shape = RoundedCornerShape(999.dp)
                    ) {
                        Text(
                            text = "20,000+ Member Groups",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(5.dp))
                    Text(
                        text = strings.signInTitle,
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Interactive Auth Portal Card: Sign In / Sign Up / Forgot Password
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Single-row, equal-size 3-button Auth Mode Switcher: Sign In | Create Account | Forgot Password
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("auth_mode_button_row"),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AuthModeTabButton(
                            selected = authMode == AuthMode.SIGN_IN,
                            icon = Icons.AutoMirrored.Filled.Login,
                            label = if (isHindi) "साइन इन" else "Sign In",
                            tag = "auth_tab_signin",
                            modifier = Modifier.weight(1f)
                        ) {
                            cancelAutoSignIn()
                            authMode = AuthMode.SIGN_IN
                            errorMessage = null
                            successMessage = null
                        }
                        AuthModeTabButton(
                            selected = authMode == AuthMode.SIGN_UP,
                            icon = Icons.Default.PersonAdd,
                            label = if (isHindi) "नया खाता बनाएँ" else "Create Account",
                            tag = "auth_tab_signup",
                            modifier = Modifier.weight(1f)
                        ) {
                            cancelAutoSignIn()
                            authMode = AuthMode.SIGN_UP
                            errorMessage = null
                            successMessage = null
                        }
                        AuthModeTabButton(
                            selected = authMode == AuthMode.FORGOT,
                            icon = Icons.Default.LockReset,
                            label = if (isHindi) "पासवर्ड भूल गए" else "Forgot Password",
                            tag = "auth_tab_forgot",
                            modifier = Modifier.weight(1f)
                        ) {
                            cancelAutoSignIn()
                            authMode = AuthMode.FORGOT
                            errorMessage = null
                            successMessage = null
                        }
                    }

                    AnimatedContent(
                        targetState = authMode,
                        transitionSpec = { fadeIn() togetherWith fadeOut() },
                        label = "auth_mode_transition"
                    ) { mode ->
                        when (mode) {
                            AuthMode.SIGN_IN -> {
                                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text(
                                            text = if (isHindi) "ChatMI में लॉगिन करें" else "Sign In to ChatMI",
                                            style = MaterialTheme.typography.titleLarge,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = if (isHindi) {
                                                "अपनी ईमेल आईडी या मोबाइल नंबर और 6 अंकों के पासवर्ड से लॉगिन करें।"
                                            } else {
                                                "Log in with your Email ID or Mobile Number and 6-digit numeric password."
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }

                                    OutlinedTextField(
                                        value = signInIdentifier,
                                        onValueChange = {
                                            signInIdentifier = it.take(160)
                                            signInIdentifierError = null
                                            errorMessage = null
                                        },
                                        label = { Text(if (isHindi) "यूज़रनेम, ईमेल या मोबाइल नंबर" else "Username, Email ID, or Mobile") },
                                        placeholder = { Text(if (isHindi) "name@gmail.com या 9876543210" else "name@gmail.com or 9876543210") },
                                        leadingIcon = { Icon(Icons.Default.Person, contentDescription = null) },
                                        isError = signInIdentifierError != null,
                                        supportingText = signInIdentifierError?.let { err -> { Text(err) } },
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(
                                            keyboardType = KeyboardType.Text,
                                            imeAction = ImeAction.Next
                                        ),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("signin_identifier_input")
                                    )

                                    OutlinedTextField(
                                        value = signInPin,
                                        onValueChange = { raw ->
                                            signInPin = normalizeAsciiDigits(raw).take(6)
                                            signInPinError = null
                                            errorMessage = null
                                        },
                                        label = { Text(if (isHindi) "6 अंकों का पासवर्ड" else "6-Digit Numeric Password") },
                                        placeholder = { Text("••••••") },
                                        leadingIcon = { Icon(Icons.Default.Key, contentDescription = null) },
                                        isError = signInPinError != null,
                                        trailingIcon = {
                                            IconButton(onClick = { showSignInPin = !showSignInPin }) {
                                                Icon(
                                                    imageVector = if (showSignInPin) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                                    contentDescription = if (showSignInPin) "Hide password" else "Show password"
                                                )
                                            }
                                        },
                                        supportingText = {
                                            Text(
                                                text = signInPinError ?: if (isHindi) "${signInPin.length}/6 अंक (केवल 0–9 संख्या)" else "${signInPin.length}/6 digits (numbers 0–9 only)"
                                            )
                                        },
                                        visualTransformation = if (showSignInPin) VisualTransformation.None else PasswordVisualTransformation(),
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(
                                            keyboardType = KeyboardType.NumberPassword,
                                            imeAction = ImeAction.Done
                                        ),
                                        keyboardActions = KeyboardActions(
                                            onDone = { if (!isLoading) startPinSignIn() }
                                        ),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("signin_pin_input")
                                    )

                                    TermsAndPrivacyConsentCard(
                                        isHindi = isHindi,
                                        acceptedTerms = acceptedTerms,
                                        onToggleAccepted = { checked ->
                                            acceptedTerms = checked
                                            if (checked) errorMessage = null
                                        },
                                        onOpenTerms = { showTermsDialog = true },
                                        onOpenPrivacy = { showPrivacyPolicy = true }
                                    )

                                    AuthStatusBanners(
                                        errorMessage = errorMessage,
                                        successMessage = successMessage
                                    )

                                    Button(
                                        onClick = { startPinSignIn() },
                                        enabled = !isLoading,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(52.dp)
                                            .testTag("signin_submit_button"),
                                        shape = RoundedCornerShape(14.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = MaterialTheme.colorScheme.primary
                                        )
                                    ) {
                                        if (isLoading && activeAuthAction == ActiveAuthAction.PRIMARY) {
                                            CircularProgressIndicator(
                                                modifier = Modifier.size(20.dp),
                                                color = MaterialTheme.colorScheme.onPrimary,
                                                strokeWidth = 2.5.dp
                                            )
                                            Spacer(modifier = Modifier.width(10.dp))
                                            Text(if (isHindi) "लॉगिन हो रहा है..." else "Signing in...")
                                        } else {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Filled.Login,
                                                contentDescription = null,
                                                modifier = Modifier.size(20.dp)
                                            )
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text(
                                                text = if (isHindi) "साइन इन करें" else "Sign In",
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        HorizontalDivider(modifier = Modifier.weight(1f))
                                        Text(
                                            text = if (isHindi) "या" else "OR",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        HorizontalDivider(modifier = Modifier.weight(1f))
                                    }

                                    OutlinedButton(
                                        onClick = { startGoogleAuthentication(fromSignUpTab = false) },
                                        enabled = !isLoading,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(50.dp)
                                            .testTag("google_sign_in_button"),
                                        shape = RoundedCornerShape(14.dp)
                                    ) {
                                        if (isLoading && activeAuthAction == ActiveAuthAction.GOOGLE) {
                                            CircularProgressIndicator(
                                                modifier = Modifier.size(18.dp),
                                                strokeWidth = 2.dp
                                            )
                                            Spacer(modifier = Modifier.width(10.dp))
                                            Text(
                                                text = if (isHindi) "Google से जुड़ रहा है..." else "Connecting with Google...",
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold
                                            )
                                        } else {
                                            Icon(
                                                imageVector = Icons.Default.VerifiedUser,
                                                contentDescription = null,
                                                modifier = Modifier.size(20.dp)
                                            )
                                            Spacer(modifier = Modifier.width(10.dp))
                                            Text(
                                                text = strings.signInWithGoogle,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }
                            }

                            AuthMode.SIGN_UP -> {
                                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                        Text(
                                            text = if (isHindi) "नया ChatMI खाता बनाएँ" else "Create Your ChatMI Account",
                                            style = MaterialTheme.typography.titleLarge,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = if (isHindi) {
                                                "केवल ईमेल आईडी या मोबाइल नंबर और 6 अंकों का संख्यात्मक पासवर्ड दर्ज करें।"
                                            } else {
                                                "Enter only your Email ID or Mobile Number and a 6-digit numeric password."
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }

                                    OutlinedTextField(
                                        value = signUpIdentifier,
                                        onValueChange = {
                                            signUpIdentifier = it.take(160)
                                            signUpIdentifierError = null
                                            errorMessage = null
                                        },
                                        label = { Text(if (isHindi) "यूज़रनेम, ईमेल या मोबाइल नंबर *" else "Username, Email ID, or Mobile *") },
                                        placeholder = { Text(if (isHindi) "name@gmail.com या 9876543210" else "name@gmail.com or 9876543210") },
                                        leadingIcon = { Icon(Icons.Default.Person, contentDescription = null) },
                                        isError = signUpIdentifierError != null,
                                        supportingText = signUpIdentifierError?.let { err -> { Text(err) } },
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(
                                            keyboardType = KeyboardType.Text,
                                            imeAction = ImeAction.Next
                                        ),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("signup_identifier_input")
                                    )

                                    OutlinedTextField(
                                        value = signUpPin,
                                        onValueChange = { raw ->
                                            signUpPin = normalizeAsciiDigits(raw).take(6)
                                            signUpPinError = null
                                            errorMessage = null
                                        },
                                        label = { Text(if (isHindi) "6 अंकों का पासवर्ड (केवल संख्या) *" else "6-Digit Numeric Password *") },
                                        placeholder = { Text("••••••") },
                                        leadingIcon = { Icon(Icons.Default.Key, contentDescription = null) },
                                        isError = signUpPinError != null,
                                        trailingIcon = {
                                            IconButton(onClick = { showSignUpPin = !showSignUpPin }) {
                                                Icon(
                                                    imageVector = if (showSignUpPin) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                                    contentDescription = if (showSignUpPin) "Hide password" else "Show password"
                                                )
                                            }
                                        },
                                        supportingText = {
                                            Text(
                                                text = signUpPinError ?: if (signUpPin.length == 6) {
                                                    if (isHindi) "✓ 6 अंकों का पासवर्ड तैयार है" else "✓ 6-digit password ready"
                                                } else {
                                                    if (isHindi) "${signUpPin.length}/6 अंक (केवल 0–9 संख्या)" else "${signUpPin.length}/6 digits (numbers 0–9 only)"
                                                },
                                                color = when {
                                                    signUpPinError != null -> MaterialTheme.colorScheme.error
                                                    signUpPin.length == 6 -> MaterialTheme.colorScheme.primary
                                                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                                                }
                                            )
                                        },
                                        visualTransformation = if (showSignUpPin) VisualTransformation.None else PasswordVisualTransformation(),
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(
                                            keyboardType = KeyboardType.NumberPassword,
                                            imeAction = ImeAction.Done
                                        ),
                                        keyboardActions = KeyboardActions(
                                            onDone = { if (!isLoading) startPinSignUp() }
                                        ),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("signup_pin_input")
                                    )

                                    TermsAndPrivacyConsentCard(
                                        isHindi = isHindi,
                                        acceptedTerms = acceptedTerms,
                                        onToggleAccepted = { checked ->
                                            acceptedTerms = checked
                                            if (checked) errorMessage = null
                                        },
                                        onOpenTerms = { showTermsDialog = true },
                                        onOpenPrivacy = { showPrivacyPolicy = true }
                                    )

                                    AuthStatusBanners(
                                        errorMessage = errorMessage,
                                        successMessage = successMessage
                                    )

                                    Button(
                                        onClick = { startPinSignUp() },
                                        enabled = !isLoading,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(52.dp)
                                            .testTag("signup_create_account_button"),
                                        shape = RoundedCornerShape(14.dp)
                                    ) {
                                        if (isLoading && activeAuthAction == ActiveAuthAction.PRIMARY) {
                                            CircularProgressIndicator(
                                                modifier = Modifier.size(20.dp),
                                                color = MaterialTheme.colorScheme.onPrimary,
                                                strokeWidth = 2.5.dp
                                            )
                                            Spacer(modifier = Modifier.width(10.dp))
                                            Text(if (isHindi) "खाता बन रहा है..." else "Creating Account...")
                                        } else {
                                            Icon(
                                                imageVector = Icons.Default.PersonAdd,
                                                contentDescription = null,
                                                modifier = Modifier.size(20.dp)
                                            )
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text(
                                                text = if (isHindi) "नया खाता बनाएँ" else "Create Account",
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        HorizontalDivider(modifier = Modifier.weight(1f))
                                        Text(
                                            text = if (isHindi) "या" else "OR",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        HorizontalDivider(modifier = Modifier.weight(1f))
                                    }

                                    OutlinedButton(
                                        onClick = { startGoogleAuthentication(fromSignUpTab = true) },
                                        enabled = !isLoading,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(50.dp)
                                            .testTag("signup_google_button"),
                                        shape = RoundedCornerShape(14.dp)
                                    ) {
                                        if (isLoading && activeAuthAction == ActiveAuthAction.GOOGLE) {
                                            CircularProgressIndicator(
                                                modifier = Modifier.size(18.dp),
                                                strokeWidth = 2.dp
                                            )
                                            Spacer(modifier = Modifier.width(10.dp))
                                            Text(
                                                text = if (isHindi) "Google से साइन अप हो रहा है..." else "Signing up with Google...",
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold
                                            )
                                        } else {
                                            Icon(
                                                imageVector = Icons.Default.VerifiedUser,
                                                contentDescription = null,
                                                modifier = Modifier.size(20.dp)
                                            )
                                            Spacer(modifier = Modifier.width(10.dp))
                                            Text(
                                                text = if (isHindi) "Google से साइन अप करें" else "Sign Up with Google",
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }
                            }

                            AuthMode.FORGOT -> {
                                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        IconButton(
                                            onClick = {
                                                authMode = AuthMode.SIGN_IN
                                                errorMessage = null
                                                successMessage = null
                                            },
                                            modifier = Modifier.testTag("forgot_back_to_signin_button")
                                        ) {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                                contentDescription = "Back to Sign In"
                                            )
                                        }
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = if (isHindi) "पासवर्ड रिकवर करें" else "Forgot Password & Recovery",
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(
                                                text = if (isHindi) {
                                                    "अपना पंजीकृत ईमेल या मोबाइल नंबर दर्ज करें और पासवर्ड रिकवर करें।"
                                                } else {
                                                    "Enter your registered Email ID or Mobile Number to recover your 6-digit password."
                                                },
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }

                                    OutlinedTextField(
                                        value = forgotIdentifier,
                                        onValueChange = {
                                            forgotIdentifier = it.take(160)
                                            errorMessage = null
                                            successMessage = null
                                        },
                                        label = { Text(if (isHindi) "पंजीकृत ईमेल आईडी या मोबाइल नंबर" else "Registered Email ID or Mobile Number") },
                                        placeholder = { Text(if (isHindi) "name@gmail.com या 9876543210" else "name@gmail.com or 9876543210") },
                                        leadingIcon = { Icon(Icons.Default.Email, contentDescription = null) },
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(
                                            keyboardType = KeyboardType.Email,
                                            imeAction = ImeAction.Next
                                        ),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("forgot_email_input")
                                    )

                                    OutlinedTextField(
                                        value = forgotNewPin,
                                        onValueChange = { raw ->
                                            forgotNewPin = normalizeAsciiDigits(raw).take(6)
                                            errorMessage = null
                                            successMessage = null
                                        },
                                        label = { Text(if (isHindi) "नया 6 अंकों का पासवर्ड (केवल संख्या) *" else "New 6-Digit Numeric Password *") },
                                        placeholder = { Text("••••••") },
                                        leadingIcon = { Icon(Icons.Default.Key, contentDescription = null) },
                                        trailingIcon = {
                                            IconButton(onClick = { showForgotNewPin = !showForgotNewPin }) {
                                                Icon(
                                                    imageVector = if (showForgotNewPin) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                                    contentDescription = if (showForgotNewPin) "Hide password" else "Show password"
                                                )
                                            }
                                        },
                                        supportingText = {
                                            Text(
                                                text = if (isHindi) "${forgotNewPin.length}/6 अंक (केवल 0–9 संख्या)" else "${forgotNewPin.length}/6 digits (numbers 0–9 only)"
                                            )
                                        },
                                        visualTransformation = if (showForgotNewPin) VisualTransformation.None else PasswordVisualTransformation(),
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(
                                            keyboardType = KeyboardType.NumberPassword,
                                            imeAction = ImeAction.Done
                                        ),
                                        keyboardActions = KeyboardActions(
                                            onDone = { if (!isLoading) startPinRecovery() }
                                        ),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("forgot_new_pin_input")
                                    )

                                    AuthStatusBanners(
                                        errorMessage = errorMessage,
                                        successMessage = successMessage
                                    )

                                    Button(
                                        onClick = { startPinRecovery() },
                                        enabled = !isLoading,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(50.dp)
                                            .testTag("forgot_send_reset_button"),
                                        shape = RoundedCornerShape(14.dp)
                                    ) {
                                        if (isLoading) {
                                            CircularProgressIndicator(
                                                modifier = Modifier.size(20.dp),
                                                color = MaterialTheme.colorScheme.onPrimary,
                                                strokeWidth = 2.dp
                                            )
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text(if (isHindi) "सत्यापित हो रहा है..." else "Verifying...")
                                        } else {
                                            Icon(Icons.Default.LockReset, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text(
                                                text = if (isHindi) "सत्यापित करें और नया पासवर्ड सेट करें" else "Verify & Reset 6-Digit Password",
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }

                                    HorizontalDivider()

                                    Surface(
                                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(12.dp),
                                            verticalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Text(
                                                text = if (isHindi) "Google खाते से लॉगिन करते हैं?" else "Signed in with Google?",
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(
                                                text = if (isHindi) {
                                                    "ChatMI Google पहचान का उपयोग करता है। अपना Google पासवर्ड या ईमेल तुरंत रिकवर करने के लिए नीचे क्लिक करें।"
                                                } else {
                                                    "ChatMI uses Google Sign-In for account security. Use Google's official recovery page to reset your Google password or find your email."
                                                },
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            FilledTonalButton(
                                                onClick = {
                                                    launchExternalUrl(
                                                        url = GOOGLE_ACCOUNT_RECOVERY_URL,
                                                        fallbackMsg = if (isHindi) "रिकवरी पेज नहीं खुल सका।" else "Unable to open Google Account Recovery."
                                                    )
                                                },
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .testTag("forgot_google_recovery_button")
                                            ) {
                                                Icon(Icons.Default.VerifiedUser, contentDescription = null, modifier = Modifier.size(18.dp))
                                                Spacer(modifier = Modifier.width(8.dp))
                                                Text(
                                                    text = if (isHindi) "Google खाता / पासवर्ड रिकवर करें" else "Recover Google Account / Password",
                                                    fontWeight = FontWeight.SemiBold
                                                )
                                            }
                                            OutlinedButton(
                                                onClick = {
                                                    launchExternalUrl(
                                                        url = "mailto:${ChatmiPrivacyPolicyCatalog.CONTACT_EMAIL}?subject=ChatMI%20Account%20Recovery",
                                                        fallbackMsg = "Support email: ${ChatmiPrivacyPolicyCatalog.CONTACT_EMAIL}"
                                                    )
                                                },
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .testTag("forgot_support_email_button")
                                            ) {
                                                Icon(Icons.Default.Email, contentDescription = null, modifier = Modifier.size(18.dp))
                                                Spacer(modifier = Modifier.width(8.dp))
                                                Text(
                                                    text = if (isHindi) "सहायता ईमेल (${ChatmiPrivacyPolicyCatalog.CONTACT_EMAIL})" else "Email Support (${ChatmiPrivacyPolicyCatalog.CONTACT_EMAIL})"
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FeatureHighlightTile(
                    icon = Icons.Default.Groups,
                    title = "Scalable",
                    subtitle = "20k+ members",
                    modifier = Modifier.weight(1f)
                )
                FeatureHighlightTile(
                    icon = Icons.Default.DoneAll,
                    title = "Read Receipts",
                    subtitle = "Docs & media",
                    modifier = Modifier.weight(1f)
                )
                FeatureHighlightTile(
                    icon = Icons.Default.Campaign,
                    title = "Broadcasts",
                    subtitle = "Pin & alerts",
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            Text(
                text = if (isHindi) {
                    "Google Identity और Cloud Firestore Zero-Trust सुरक्षा नियमों द्वारा सुरक्षित।"
                } else {
                    "Secured by Google Identity & Cloud Firestore Zero-Trust Security Rules."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }

    if (showTermsDialog) {
        TermsAndConditionsDialog(
            isHindi = isHindi,
            requireAcceptance = false,
            primaryAcceptAction = pendingAfterTerms != null,
            onAccept = {
                acceptedTerms = true
                errorMessage = null
                showTermsDialog = false
                scope.launch { termsStore.recordAcceptance() }
                val action = pendingAfterTerms
                pendingAfterTerms = null
                if (action != null) {
                    scope.launch {
                        // Let AlertDialog dismiss so Activity regains focus before Credential Manager opens
                        delay(220L)
                        action.invoke()
                    }
                }
            },
            onDismiss = {
                pendingAfterTerms = null
                showTermsDialog = false
            }
        )
    }
}

@Composable
private fun AuthStatusBanners(
    errorMessage: String?,
    successMessage: String?
) {
    if (successMessage != null) {
        Surface(
            color = MaterialTheme.colorScheme.primaryContainer,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("forgot_success_banner")
        ) {
            Row(
                modifier = Modifier.padding(12.dp),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.CheckCircle,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = successMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
        }
    }

    if (errorMessage != null) {
        Surface(
            color = MaterialTheme.colorScheme.errorContainer,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("auth_error_banner")
        ) {
            Text(
                text = errorMessage,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onErrorContainer,
                modifier = Modifier.padding(12.dp)
            )
        }
    }
}

@Composable
private fun AuthModeTabButton(
    selected: Boolean,
    icon: ImageVector,
    label: String,
    tag: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
        contentColor = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(
            width = 1.dp,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
        ),
        shadowElevation = if (selected) 2.dp else 0.dp,
        modifier = modifier
            .height(58.dp)
            .testTag(tag)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 6.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = label,
                fontSize = 11.5.sp,
                lineHeight = 13.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                maxLines = 2,
                softWrap = true
            )
        }
    }
}

@Composable
private fun TermsAndPrivacyConsentCard(
    isHindi: Boolean,
    acceptedTerms: Boolean,
    onToggleAccepted: (Boolean) -> Unit,
    onOpenTerms: () -> Unit,
    onOpenPrivacy: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onToggleAccepted(!acceptedTerms) }
                    .testTag("auth_terms_checkbox_row"),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Checkbox(
                    checked = acceptedTerms,
                    onCheckedChange = onToggleAccepted,
                    modifier = Modifier.testTag("auth_terms_checkbox")
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = if (isHindi) {
                        "मैं ChatMI नियम एवं शर्तें और गोपनीयता नीति से सहमत हूँ।"
                    } else {
                        "I agree to the ChatMI Terms & Conditions and Privacy Policy."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.weight(1f)
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(
                    onClick = onOpenPrivacy,
                    modifier = Modifier.testTag("auth_read_privacy_button")
                ) {
                    Icon(Icons.Default.PrivacyTip, contentDescription = null, modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = if (isHindi) "गोपनीयता नीति" else "Privacy Policy",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold
                    )
                }
                TextButton(
                    onClick = onOpenTerms,
                    modifier = Modifier.testTag("auth_read_terms_button")
                ) {
                    Icon(Icons.Default.Gavel, contentDescription = null, modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = if (isHindi) "नियम व शर्तें" else "Terms",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun FeatureHighlightTile(
    icon: ImageVector,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        shape = MaterialTheme.shapes.medium
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }
}
