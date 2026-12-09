package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.auth.authStateFlow
import com.example.data.BulkMessageRateLimitStore
import com.example.data.ChatmiRepository
import com.example.data.GroupRepository
import com.example.data.LocalNotificationHelper
import com.example.data.QrCodeHelper
import com.example.data.WallpaperPreferencesStore
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.MainShellScreen
import com.example.ui.theme.ChatmiTheme
import com.example.ui.viewmodel.ChatmiViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

class MainActivity : ComponentActivity() {

    private var pendingInviteCode by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        LocalNotificationHelper.createChannels(applicationContext)
        captureDeepLinkInvite(intent)
        setContent {
            ChatmiAppRoot(
                pendingInviteCode = pendingInviteCode,
                onConsumeInviteCode = { pendingInviteCode = null }
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        captureDeepLinkInvite(intent)
    }

    private fun captureDeepLinkInvite(intent: Intent?) {
        val dataString = intent?.dataString ?: return
        val extracted = QrCodeHelper.extractInviteCode(dataString)
        if (extracted.length >= 4) {
            pendingInviteCode = extracted
        }
    }
}

@Composable
fun ChatmiAppRoot(
    pendingInviteCode: String? = null,
    onConsumeInviteCode: () -> Unit = {}
) {
    val auth = Firebase.auth
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)
    var preAuthLanguage by remember { mutableStateOf("en") }

    val user = currentUser
    if (user == null) {
        ChatmiTheme(themeMode = "SYSTEM", isHindi = preAuthLanguage == "hi") {
            AuthScreen(
                language = preAuthLanguage,
                onLanguageChange = { preAuthLanguage = it },
                onAuthSuccess = { /* AuthStateListener automatically transitions UI */ }
            )
        }
    } else {
        val uid = user.uid
        // Key composition and ViewModel by uid so signing out or switching accounts disposes old listeners cleanly
        key(uid) {
            val chatmiVm: ChatmiViewModel = viewModel(
                key = uid,
                factory = viewModelFactory {
                    initializer {
                        val app = checkNotNull(this[APPLICATION_KEY]) {
                            "APPLICATION_KEY missing from CreationExtras"
                        }
                        val databaseId = app.getString(R.string.firestore_database_id)
                        val db = FirebaseFirestore.getInstance(databaseId)
                        ChatmiViewModel(
                            chatmiRepo = ChatmiRepository(db),
                            groupRepo = GroupRepository(db),
                            wallpaperStore = WallpaperPreferencesStore(app.applicationContext),
                            bulkRateLimitStore = BulkMessageRateLimitStore(app.applicationContext),
                            currentUserId = uid
                        )
                    }
                }
            )
            val settings by chatmiVm.settingsState.collectAsStateWithLifecycle()
            ChatmiTheme(
                themeMode = settings.themeMode,
                isHindi = settings.language == "hi"
            ) {
                MainShellScreen(
                    chatmiVm = chatmiVm,
                    pendingInviteCode = pendingInviteCode,
                    onConsumeInviteCode = onConsumeInviteCode,
                    onSignedOut = { /* AuthStateListener returns to AuthScreen */ }
                )
            }
        }
    }
}
