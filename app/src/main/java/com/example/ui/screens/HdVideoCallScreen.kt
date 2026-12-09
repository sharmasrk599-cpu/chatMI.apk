package com.example.ui.screens

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioManager
import android.net.Uri
import android.util.Log
import android.util.Size
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.AspectRatioStrategy
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.Cameraswitch
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Hd
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.VideoCall
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.VideocamOff
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.ui.components.InitialsAvatar
import kotlinx.coroutines.delay

object HdVideoCallHelper {
    const val CALL_MARKER = "[CHATMI_HD_CALL]"

    fun buildRoomId(groupId: String): String {
        val clean = groupId.replace(Regex("[^A-Za-z0-9]"), "").take(28).ifBlank { "Room" }
        return "ChatmiHD_$clean"
    }

    fun buildRoomUrl(groupId: String, fullHd1080p: Boolean = true): String {
        val res = if (fullHd1080p) 1080 else 720
        return "https://meet.jit.si/${buildRoomId(groupId)}#config.resolution=$res&config.constraints.video.height.ideal=$res"
    }

    fun buildCallInviteMessage(callerName: String, roomTitle: String, groupId: String): String {
        val roomUrl = buildRoomUrl(groupId, fullHd1080p = true)
        return "$CALL_MARKER $callerName started an HD Video Call in $roomTitle\n$roomUrl"
    }

    fun extractCallRoomUrl(messageText: String): String? {
        if (!messageText.startsWith(CALL_MARKER)) return null
        val urlLine = messageText.lines().firstOrNull { it.trim().startsWith("https://") }?.trim()
        return urlLine?.takeIf { it.isNotBlank() }
    }

    fun openLiveHdRoom(context: Context, roomUrl: String): Result<Unit> = runCatching {
        val clean = roomUrl.trim()
        require(clean.startsWith("https://", ignoreCase = true)) { "Invalid HD call room link" }
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(clean)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    fun shareCallInvite(
        context: Context,
        roomTitle: String,
        callerName: String,
        roomUrl: String,
        onFeedback: (String) -> Unit
    ) {
        val text = "$callerName invited you to join a Chatmi HD Video Call ($roomTitle):\n$roomUrl"
        runCatching {
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_SUBJECT, "Chatmi HD Video Call - $roomTitle")
                putExtra(Intent.EXTRA_TEXT, text)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            val chooser = Intent.createChooser(intent, "Share HD Video Call Invite").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
        }.onFailure {
            onFeedback(it.localizedMessage ?: "Unable to share call link")
        }
    }
}

@Composable
fun HdVideoCallScreen(
    groupId: String,
    roomTitle: String,
    callerName: String,
    callerPhotoUrl: String = "",
    isDirectCall: Boolean = false,
    onEndCall: () -> Unit,
    onShowFeedback: (String) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var hasCameraPerm by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        )
    }
    var hasAudioPerm by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        )
    }

    var micMuted by remember { mutableStateOf(false) }
    var cameraEnabled by remember { mutableStateOf(true) }
    var useFrontCamera by remember { mutableStateOf(true) }
    var speakerOn by remember { mutableStateOf(true) }
    var fullHd1080p by remember { mutableStateOf(true) }
    var elapsedSeconds by remember { mutableIntStateOf(0) }
    var cameraError by remember { mutableStateOf<String?>(null) }

    val roomUrl = remember(groupId, fullHd1080p) {
        HdVideoCallHelper.buildRoomUrl(groupId, fullHd1080p)
    }

    val permLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        hasCameraPerm = grants[Manifest.permission.CAMERA] == true ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        hasAudioPerm = grants[Manifest.permission.RECORD_AUDIO] == true ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        if (!hasCameraPerm) {
            onShowFeedback("Camera permission is required for HD video preview")
        }
    }

    // Request Camera & Microphone permissions on entering HD Video Call
    LaunchedEffect(Unit) {
        val needed = mutableListOf<String>()
        if (!hasCameraPerm) needed.add(Manifest.permission.CAMERA)
        if (!hasAudioPerm) needed.add(Manifest.permission.RECORD_AUDIO)
        if (needed.isNotEmpty()) {
            permLauncher.launch(needed.toTypedArray())
        }
    }

    // Call duration timer
    LaunchedEffect(Unit) {
        while (true) {
            delay(1000L)
            elapsedSeconds += 1
        }
    }

    // Manage real Android voice-call audio routing & speakerphone cleanly
    val audioManager = remember(context) {
        context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    }
    DisposableEffect(audioManager) {
        val prevMode = audioManager?.mode ?: AudioManager.MODE_NORMAL
        runCatching {
            audioManager?.mode = AudioManager.MODE_IN_COMMUNICATION
            @Suppress("DEPRECATION")
            audioManager?.isSpeakerphoneOn = true
            audioManager?.isMicrophoneMute = false
        }
        onDispose {
            runCatching {
                audioManager?.isMicrophoneMute = false
                @Suppress("DEPRECATION")
                audioManager?.isSpeakerphoneOn = false
                audioManager?.mode = prevMode
            }
        }
    }

    LaunchedEffect(speakerOn) {
        runCatching {
            @Suppress("DEPRECATION")
            audioManager?.isSpeakerphoneOn = speakerOn
        }
    }

    LaunchedEffect(micMuted) {
        runCatching {
            audioManager?.isMicrophoneMute = micMuted
        }
    }

    BackHandler {
        onEndCall()
    }

    val minutes = elapsedSeconds / 60
    val seconds = elapsedSeconds % 60
    val formattedDuration = String.format("%02d:%02d", minutes, seconds)

    var previewViewRef by remember { mutableStateOf<PreviewView?>(null) }

    LaunchedEffect(previewViewRef, hasCameraPerm, cameraEnabled, useFrontCamera, fullHd1080p) {
        val cameraProviderFuture = ProcessCameraProvider.getInstance(context)
        cameraProviderFuture.addListener({
            runCatching {
                val cameraProvider = cameraProviderFuture.get()
                val previewView = previewViewRef
                if (!hasCameraPerm || !cameraEnabled || previewView == null) {
                    cameraProvider.unbindAll()
                    return@runCatching
                }
                val targetSize = if (fullHd1080p) Size(1920, 1080) else Size(1280, 720)
                val resolutionSelector = ResolutionSelector.Builder()
                    .setAspectRatioStrategy(AspectRatioStrategy.RATIO_16_9_FALLBACK_AUTO_STRATEGY)
                    .setResolutionStrategy(
                        ResolutionStrategy(
                            targetSize,
                            ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER
                        )
                    )
                    .build()
                val preview = Preview.Builder()
                    .setResolutionSelector(resolutionSelector)
                    .build()
                    .also { it.surfaceProvider = previewView.surfaceProvider }

                val preferredSelector = if (useFrontCamera) {
                    CameraSelector.DEFAULT_FRONT_CAMERA
                } else {
                    CameraSelector.DEFAULT_BACK_CAMERA
                }
                val selector = if (cameraProvider.hasCamera(preferredSelector)) {
                    preferredSelector
                } else {
                    CameraSelector.DEFAULT_BACK_CAMERA
                }
                cameraProvider.unbindAll()
                cameraProvider.bindToLifecycle(lifecycleOwner, selector, preview)
                cameraError = null
            }.onFailure { err ->
                Log.w("HdVideoCall", "Camera bind error: ${err.localizedMessage}")
                cameraError = err.localizedMessage ?: "Camera preview unavailable"
            }
        }, ContextCompat.getMainExecutor(context))
    }

    DisposableEffect(Unit) {
        onDispose {
            runCatching {
                val providerFuture = ProcessCameraProvider.getInstance(context)
                if (providerFuture.isDone) {
                    providerFuture.get().unbindAll()
                }
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0A0F1A))
            .testTag("hd_video_call_screen")
    ) {
        // 1. Live Full-Screen HD CameraX Feed (or Avatar Backdrop when camera is OFF / denied)
        if (hasCameraPerm && cameraEnabled) {
            AndroidView(
                factory = { ctx ->
                    PreviewView(ctx).apply {
                        scaleType = PreviewView.ScaleType.FILL_CENTER
                        implementationMode = PreviewView.ImplementationMode.COMPATIBLE
                    }.also { previewViewRef = it }
                },
                update = { view ->
                    if (previewViewRef !== view) {
                        previewViewRef = view
                    }
                },
                modifier = Modifier.fillMaxSize().testTag("hd_camera_preview")
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color(0xFF0F172A), Color(0xFF1E293B), Color(0xFF0A0F1A))
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier.padding(28.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(116.dp)
                            .clip(CircleShape)
                            .border(3.dp, Color(0xFF38BDF8), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        InitialsAvatar(name = callerName, photoUrl = callerPhotoUrl, size = 108.dp)
                    }
                    Text(
                        text = if (!hasCameraPerm) {
                            "Camera permission needed for HD Video"
                        } else {
                            "Your Camera is Paused"
                        },
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )
                    if (!hasCameraPerm) {
                        Button(
                            onClick = {
                                permLauncher.launch(
                                    arrayOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO)
                                )
                            },
                            modifier = Modifier.testTag("hd_call_grant_permissions_button")
                        ) {
                            Icon(Icons.Default.Videocam, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Enable Camera & Mic")
                        }
                    }
                }
            }
        }

        // Top & Bottom Cinematic Gradient Scrims for crisp readability
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(170.dp)
                .align(Alignment.TopCenter)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Color.Black.copy(alpha = 0.78f), Color.Transparent)
                    )
                )
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(260.dp)
                .align(Alignment.BottomCenter)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.88f))
                    )
                )
        )

        // 2. Top Call Header Bar (Room Name, HD Quality Toggle, Encrypted Timer, Share)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Surface(
                            color = Color(0xFF10B981),
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Icon(
                                    Icons.Default.Hd,
                                    contentDescription = "HD",
                                    tint = Color.White,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = if (fullHd1080p) "1080p HD" else "720p HD",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color.White
                                )
                            }
                        }
                        Surface(
                            color = Color.White.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Icon(
                                    Icons.Default.Lock,
                                    contentDescription = "Encrypted",
                                    tint = Color(0xFF93C5FD),
                                    modifier = Modifier.size(11.dp)
                                )
                                Text(
                                    text = formattedDuration,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color.White
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = roomTitle,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (isDirectCall) "Chatmi Direct HD Video Call" else "Chatmi Group HD Video Room",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.8f)
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Surface(
                        onClick = {
                            fullHd1080p = !fullHd1080p
                            onShowFeedback(if (fullHd1080p) "Switched to 1080p Full HD" else "Switched to 720p HD (Data Saver)")
                        },
                        color = Color.White.copy(alpha = 0.18f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.testTag("hd_quality_toggle_button")
                    ) {
                        Text(
                            text = if (fullHd1080p) "1080p" else "720p",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                        )
                    }
                    Surface(
                        onClick = {
                            HdVideoCallHelper.shareCallInvite(context, roomTitle, callerName, roomUrl, onShowFeedback)
                        },
                        color = Color.White.copy(alpha = 0.18f),
                        shape = CircleShape,
                        modifier = Modifier.size(40.dp).testTag("hd_call_share_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                Icons.Default.Share,
                                contentDescription = "Share HD call invite",
                                tint = Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }

            if (!cameraError.isNullOrBlank()) {
                Surface(
                    color = Color(0xFFB91C1C).copy(alpha = 0.85f),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = cameraError!!,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }
        }

        // 3. Bottom Multi-User Live HD Room Connect Card + Floating Call Controls Dock
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Live Multi-User HD Video Room Connect Strip
            Surface(
                color = Color(0xFF111827).copy(alpha = 0.84f),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(18.dp))
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            Icons.Default.VideoCall,
                            contentDescription = null,
                            tint = Color(0xFF34D399),
                            modifier = Modifier.size(20.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Live Multi-User HD Room Ready",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                            Text(
                                text = "Invite sent to chat • Tap below to connect live audio & HD video with members",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.78f),
                                maxLines = 2
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                HdVideoCallHelper.openLiveHdRoom(context, roomUrl)
                                    .onFailure { err ->
                                        onShowFeedback(err.localizedMessage ?: "Unable to launch HD video room")
                                    }
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xFF10B981),
                                contentColor = Color.White
                            ),
                            modifier = Modifier.weight(1f).testTag("hd_call_connect_live_room_button")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Join Live HD Room", maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                cm.setPrimaryClip(ClipData.newPlainText("Chatmi HD Call Link", roomUrl))
                                onShowFeedback("HD Video Call link copied!")
                            },
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                            modifier = Modifier.testTag("hd_call_copy_link_button")
                        ) {
                            Icon(Icons.Default.ContentCopy, contentDescription = "Copy call link", modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }

            // Floating Glassmorphic Call Control Buttons Dock
            Surface(
                color = Color(0xFF0F172A).copy(alpha = 0.88f),
                shape = RoundedCornerShape(32.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(32.dp))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CallControlCircleButton(
                        icon = if (micMuted) Icons.Default.MicOff else Icons.Default.Mic,
                        label = if (micMuted) "Unmute" else "Mute",
                        active = !micMuted,
                        containerColor = if (micMuted) Color.White else Color.White.copy(alpha = 0.18f),
                        iconTint = if (micMuted) Color(0xFF0F172A) else Color.White,
                        testTag = "hd_call_mic_button",
                        onClick = { micMuted = !micMuted }
                    )
                    CallControlCircleButton(
                        icon = if (cameraEnabled) Icons.Default.Videocam else Icons.Default.VideocamOff,
                        label = if (cameraEnabled) "Video" else "Off",
                        active = cameraEnabled,
                        containerColor = if (!cameraEnabled) Color.White else Color.White.copy(alpha = 0.18f),
                        iconTint = if (!cameraEnabled) Color(0xFF0F172A) else Color.White,
                        testTag = "hd_call_camera_button",
                        onClick = { cameraEnabled = !cameraEnabled }
                    )
                    CallControlCircleButton(
                        icon = Icons.Default.Cameraswitch,
                        label = "Flip",
                        active = true,
                        containerColor = Color.White.copy(alpha = 0.18f),
                        iconTint = Color.White,
                        testTag = "hd_call_flip_camera_button",
                        onClick = { useFrontCamera = !useFrontCamera }
                    )
                    CallControlCircleButton(
                        icon = if (speakerOn) Icons.Default.VolumeUp else Icons.Default.VolumeOff,
                        label = if (speakerOn) "Speaker" else "Earpiece",
                        active = speakerOn,
                        containerColor = if (speakerOn) Color(0xFF0284C7) else Color.White.copy(alpha = 0.18f),
                        iconTint = Color.White,
                        testTag = "hd_call_speaker_button",
                        onClick = { speakerOn = !speakerOn }
                    )
                    CallControlCircleButton(
                        icon = Icons.Default.CallEnd,
                        label = "End",
                        active = false,
                        containerColor = Color(0xFFDC2626),
                        iconTint = Color.White,
                        testTag = "hd_call_end_button",
                        onClick = onEndCall
                    )
                }
            }
        }
    }
}

@Composable
private fun CallControlCircleButton(
    icon: ImageVector,
    label: String,
    active: Boolean,
    containerColor: Color,
    iconTint: Color,
    testTag: String,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Surface(
            onClick = onClick,
            color = containerColor,
            shape = CircleShape,
            modifier = Modifier
                .size(52.dp)
                .testTag(testTag)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = iconTint,
                    modifier = Modifier.size(24.dp)
                )
            }
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = Color.White.copy(alpha = if (active) 0.92f else 0.78f),
            maxLines = 1
        )
    }
}
