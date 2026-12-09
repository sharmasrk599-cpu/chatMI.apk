package com.example.ui.components

import android.Manifest
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat

enum class VoiceTypingLanguage(
    val bcp47Tag: String,
    val shortLabel: String,
    val displayName: String,
    val promptText: String
) {
    HINDI(
        bcp47Tag = "hi-IN",
        shortLabel = "हिंदी",
        displayName = "Hindi (हिंदी)",
        promptText = "अपना संदेश बोलें..."
    ),
    ENGLISH_INDIA(
        bcp47Tag = "en-IN",
        shortLabel = "EN",
        displayName = "English (India)",
        promptText = "Speak your message..."
    );

    fun toggle(): VoiceTypingLanguage =
        if (this == HINDI) ENGLISH_INDIA else HINDI
}

object VoiceTypingHelper {

    /**
     * Cleanly merges newly recognized speech text with any text already present in the input box
     * before voice typing started, avoiding duplicated spaces or lost existing text.
     */
    fun mergeSpokenText(existingPrefix: String, spokenSegment: String): String {
        val cleanSpoken = spokenSegment.trim()
        if (cleanSpoken.isEmpty()) return existingPrefix
        val trimmedPrefix = existingPrefix.trimEnd()
        return if (trimmedPrefix.isEmpty()) {
            cleanSpoken
        } else {
            "$trimmedPrefix $cleanSpoken"
        }
    }

    /**
     * Builds the Android RecognizerIntent configured for free-form chat dictation with live partial results.
     */
    fun buildSpeechIntent(language: VoiceTypingLanguage, packageName: String): Intent {
        return Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, language.bcp47Tag)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, language.bcp47Tag)
            putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, packageName)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            putExtra(RecognizerIntent.EXTRA_PROMPT, language.promptText)
        }
    }

    fun normalizeRmsToFraction(rmsdB: Float): Float {
        // Android SpeechRecognizer rmsdB typically spans -2f..10f
        return ((rmsdB + 2f) / 12f).coerceIn(0.12f, 1f)
    }

    fun describeSpeechError(errorCode: Int, isHindi: Boolean): String = when (errorCode) {
        SpeechRecognizer.ERROR_AUDIO ->
            if (isHindi) "माइक से ऑडियो रिकॉर्ड नहीं हो सका।" else "Audio recording error. Check microphone."
        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS ->
            if (isHindi) "बोलकर टाइप करने के लिए माइक की अनुमति दें।" else "Microphone permission is required for voice typing."
        SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
            if (isHindi) "नेटवर्क धीमा है, दोबारा बोलने की कोशिश करें।" else "Network error during speech recognition. Try again."
        SpeechRecognizer.ERROR_NO_MATCH ->
            if (isHindi) "आवाज़ साफ़ समझ नहीं आई, कृपया फिर से बोलें।" else "Didn't catch that. Tap mic and speak clearly."
        SpeechRecognizer.ERROR_SPEECH_TIMEOUT ->
            if (isHindi) "कोई आवाज़ नहीं सुनी गई।" else "No speech heard. Tap mic to try again."
        SpeechRecognizer.ERROR_RECOGNIZER_BUSY ->
            if (isHindi) "वॉइस टाइपिंग व्यस्त है, 1 सेकंड बाद कोशिश करें।" else "Voice recognizer is busy. Try again in a moment."
        else ->
            if (isHindi) "वॉइस टाइपिंग शुरू नहीं हो सकी।" else "Voice typing unavailable on this device."
    }
}

class VoiceTypingController(
    val isListening: Boolean,
    val rmsFraction: Float,
    val language: VoiceTypingLanguage,
    val statusHint: String,
    val startOrToggle: (currentText: String) -> Unit,
    val stop: () -> Unit,
    val toggleLanguage: (currentText: String) -> Unit,
    val launchSystemVoiceDialog: (currentText: String) -> Unit
)

/**
 * Remembered Compose controller for real-time Voice-to-Text chat typing.
 * Uses Android's built-in SpeechRecognizer with live partial results streaming into the composer,
 * plus an automatic RecognizerIntent fallback if the background recognition service isn't available.
 */
@Composable
fun rememberVoiceTypingController(
    defaultHindi: Boolean,
    onTextUpdated: (String) -> Unit,
    onFeedback: (String) -> Unit
): VoiceTypingController {
    val context = LocalContext.current
    val latestOnTextUpdated by rememberUpdatedState(onTextUpdated)
    val latestOnFeedback by rememberUpdatedState(onFeedback)

    var selectedLanguage by remember(defaultHindi) {
        mutableStateOf(if (defaultHindi) VoiceTypingLanguage.HINDI else VoiceTypingLanguage.ENGLISH_INDIA)
    }
    var isListening by remember { mutableStateOf(false) }
    var rmsFraction by remember { mutableFloatStateOf(0.2f) }
    var statusHint by remember { mutableStateOf("") }
    var baseTextPrefix by remember { mutableStateOf("") }
    var pendingTextAfterPermission by remember { mutableStateOf<String?>(null) }

    val speechRecognizerHolder = remember { mutableStateOf<SpeechRecognizer?>(null) }

    fun releaseRecognizer() {
        runCatching {
            speechRecognizerHolder.value?.stopListening()
            speechRecognizerHolder.value?.cancel()
            speechRecognizerHolder.value?.destroy()
        }
        speechRecognizerHolder.value = null
        isListening = false
        rmsFraction = 0.2f
        statusHint = ""
    }

    // Fallback system speech recognition activity (works even when inline SpeechRecognizer is unavailable)
    val systemVoiceLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        isListening = false
        rmsFraction = 0.2f
        if (result.resultCode == Activity.RESULT_OK) {
            val spoken = result.data
                ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull()
                .orEmpty()
            if (spoken.isNotBlank()) {
                latestOnTextUpdated(VoiceTypingHelper.mergeSpokenText(baseTextPrefix, spoken))
            }
        }
    }

    fun launchSystemDialogInternal(currentText: String, lang: VoiceTypingLanguage) {
        releaseRecognizer()
        baseTextPrefix = currentText
        val intent = VoiceTypingHelper.buildSpeechIntent(lang, context.packageName)
        try {
            systemVoiceLauncher.launch(intent)
        } catch (_: ActivityNotFoundException) {
            latestOnFeedback(
                if (lang == VoiceTypingLanguage.HINDI) {
                    "इस फोन में वॉइस टाइपिंग सर्विस उपलब्ध नहीं है।"
                } else {
                    "No speech recognition service found on this device."
                }
            )
        }
    }

    fun startLiveRecognition(currentText: String, lang: VoiceTypingLanguage) {
        baseTextPrefix = currentText
        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            launchSystemDialogInternal(currentText, lang)
            return
        }

        releaseRecognizer()
        val recognizer = try {
            SpeechRecognizer.createSpeechRecognizer(context)
        } catch (_: Exception) {
            launchSystemDialogInternal(currentText, lang)
            return
        }

        speechRecognizerHolder.value = recognizer
        isListening = true
        rmsFraction = 0.25f
        statusHint = if (lang == VoiceTypingLanguage.HINDI) "सुन रहा है... बोलिए" else "Listening... Speak now"

        recognizer.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                isListening = true
                statusHint = if (lang == VoiceTypingLanguage.HINDI) "अब बोलिए..." else "Speak now..."
            }

            override fun onBeginningOfSpeech() {
                statusHint = if (lang == VoiceTypingLanguage.HINDI) "टाइप हो रहा है..." else "Typing your voice..."
            }

            override fun onRmsChanged(rmsdB: Float) {
                rmsFraction = VoiceTypingHelper.normalizeRmsToFraction(rmsdB)
            }

            override fun onBufferReceived(buffer: ByteArray?) = Unit

            override fun onEndOfSpeech() {
                statusHint = if (lang == VoiceTypingLanguage.HINDI) "पूरा हो रहा है..." else "Finishing..."
            }

            override fun onError(error: Int) {
                val shouldFallbackToSystem = error == SpeechRecognizer.ERROR_CLIENT ||
                    error == SpeechRecognizer.ERROR_SERVER
                releaseRecognizer()
                if (shouldFallbackToSystem) {
                    launchSystemDialogInternal(baseTextPrefix, lang)
                } else {
                    latestOnFeedback(
                        VoiceTypingHelper.describeSpeechError(error, lang == VoiceTypingLanguage.HINDI)
                    )
                }
            }

            override fun onResults(results: Bundle?) {
                val spoken = results
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()
                    .orEmpty()
                if (spoken.isNotBlank()) {
                    latestOnTextUpdated(VoiceTypingHelper.mergeSpokenText(baseTextPrefix, spoken))
                }
                releaseRecognizer()
            }

            override fun onPartialResults(partialResults: Bundle?) {
                val partial = partialResults
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()
                    .orEmpty()
                if (partial.isNotBlank()) {
                    latestOnTextUpdated(VoiceTypingHelper.mergeSpokenText(baseTextPrefix, partial))
                }
            }

            override fun onEvent(eventType: Int, params: Bundle?) = Unit
        })

        try {
            recognizer.startListening(VoiceTypingHelper.buildSpeechIntent(lang, context.packageName))
        } catch (_: Exception) {
            launchSystemDialogInternal(currentText, lang)
        }
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        val pendingText = pendingTextAfterPermission
        pendingTextAfterPermission = null
        if (granted) {
            startLiveRecognition(pendingText.orEmpty(), selectedLanguage)
        } else {
            latestOnFeedback(
                if (selectedLanguage == VoiceTypingLanguage.HINDI) {
                    "बोलकर टाइप करने के लिए Microphone की अनुमति ज़रूरी है।"
                } else {
                    "Microphone permission is required for voice typing."
                }
            )
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            releaseRecognizer()
        }
    }

    fun requestAndStart(currentText: String, lang: VoiceTypingLanguage) {
        val hasMicPermission = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (hasMicPermission) {
            startLiveRecognition(currentText, lang)
        } else {
            pendingTextAfterPermission = currentText
            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    return VoiceTypingController(
        isListening = isListening,
        rmsFraction = rmsFraction,
        language = selectedLanguage,
        statusHint = statusHint,
        startOrToggle = { currentText ->
            if (isListening) {
                releaseRecognizer()
            } else {
                requestAndStart(currentText, selectedLanguage)
            }
        },
        stop = { releaseRecognizer() },
        toggleLanguage = { currentText ->
            val nextLang = selectedLanguage.toggle()
            selectedLanguage = nextLang
            if (isListening) {
                requestAndStart(currentText, nextLang)
            } else {
                latestOnFeedback("Voice language: ${nextLang.displayName}")
            }
        },
        launchSystemVoiceDialog = { currentText ->
            launchSystemDialogInternal(currentText, selectedLanguage)
        }
    )
}

/**
 * Live Voice Typing indicator strip displayed right above the chat composer when active.
 * Displays animated sound bars, language toggle chip (हिंदी / EN), and Stop button.
 */
@Composable
fun VoiceTypingActiveBanner(
    controller: VoiceTypingController,
    currentText: String,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = controller.isListening,
        enter = fadeIn(tween(180)) + expandVertically(),
        exit = fadeOut(tween(150)) + shrinkVertically(),
        modifier = modifier
    ) {
        Surface(
            color = MaterialTheme.colorScheme.errorContainer,
            contentColor = MaterialTheme.colorScheme.onErrorContainer,
            shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp),
            tonalElevation = 4.dp,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("voice_typing_active_banner")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Live pulsing microphone emblem + animated 4-bar waveform
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.error)
                ) {
                    Icon(
                        imageVector = Icons.Default.Mic,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onError,
                        modifier = Modifier.size(20.dp)
                    )
                }

                // Live audio-reactive equalizer bars
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                    modifier = Modifier.height(24.dp)
                ) {
                    val multipliers = listOf(0.55f, 1.0f, 0.78f, 0.45f)
                    multipliers.forEach { mult ->
                        val barHeight by animateDpAsState(
                            targetValue = (6f + (controller.rmsFraction * 18f * mult)).dp,
                            animationSpec = tween(durationMillis = 90),
                            label = "voice_bar_height"
                        )
                        Box(
                            modifier = Modifier
                                .width(3.dp)
                                .height(barHeight)
                                .clip(RoundedCornerShape(2.dp))
                                .background(MaterialTheme.colorScheme.error)
                        )
                    }
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = controller.statusHint.ifBlank {
                            if (controller.language == VoiceTypingLanguage.HINDI) {
                                "सुन रहा है... बोलिए"
                            } else {
                                "Listening... Speak now"
                            }
                        },
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (controller.language == VoiceTypingLanguage.HINDI) {
                            "बोलकर टाइप करें • ${controller.language.displayName}"
                        } else {
                            "Voice Typing • ${controller.language.displayName}"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.8f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // One-tap Hindi / English language switch chip
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                    modifier = Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { controller.toggleLanguage(currentText) }
                        .testTag("voice_typing_language_chip")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Translate,
                            contentDescription = "Switch voice language",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = controller.language.shortLabel,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                // Stop voice typing button
                FilledTonalButton(
                    onClick = { controller.stop() },
                    modifier = Modifier.testTag("voice_typing_stop_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Stop,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = if (controller.language == VoiceTypingLanguage.HINDI) "रोकें" else "Stop",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

/**
 * Compact badge button for dialogs (e.g. Announcement composer) to speak text directly into a field.
 */
@Composable
fun VoiceTypingChipButton(
    isListening: Boolean,
    languageLabel: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = if (isListening) {
            MaterialTheme.colorScheme.errorContainer
        } else {
            MaterialTheme.colorScheme.primaryContainer
        },
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = if (isListening) Icons.Default.GraphicEq else Icons.Default.Mic,
                contentDescription = if (isListening) "Stop voice typing" else "Speak to type",
                tint = if (isListening) {
                    MaterialTheme.colorScheme.error
                } else {
                    MaterialTheme.colorScheme.primary
                },
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = if (isListening) "Listening ($languageLabel)..." else "Speak ($languageLabel)",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = if (isListening) {
                    MaterialTheme.colorScheme.onErrorContainer
                } else {
                    MaterialTheme.colorScheme.onPrimaryContainer
                }
            )
        }
    }
}
