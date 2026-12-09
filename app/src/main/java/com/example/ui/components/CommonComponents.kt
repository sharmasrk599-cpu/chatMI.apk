package com.example.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Done
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.DeviceContactsHelper
import com.example.data.MediaStorageHelper
import com.example.data.QrCodeHelper
import com.example.data.ReadTickState
import com.example.ui.theme.AnnouncementAmber
import com.example.ui.theme.ReceiptGrey
import com.example.ui.theme.ReceiptReadBlue
import com.example.ui.theme.VerifiedEmerald
import com.google.firebase.Timestamp
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun InitialsAvatar(
    name: String,
    photoUrl: String = "",
    size: Dp = 44.dp,
    containerColor: Color = MaterialTheme.colorScheme.primaryContainer,
    contentColor: Color = MaterialTheme.colorScheme.onPrimaryContainer
) {
    val initials = name.trim()
        .split(" ")
        .filter { it.isNotBlank() }
        .take(2)
        .joinToString("") { it.first().uppercase() }
        .ifBlank { "C" }

    val decodedBitmap = remember(photoUrl) {
        if (photoUrl.startsWith("data:image", ignoreCase = true)) {
            MediaStorageHelper.decodeBase64Bitmap(photoUrl)?.asImageBitmap()
        } else null
    }

    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(containerColor),
        contentAlignment = Alignment.Center
    ) {
        when {
            decodedBitmap != null -> {
                Image(
                    bitmap = decodedBitmap,
                    contentDescription = "$name avatar",
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )
            }
            photoUrl.startsWith("http", ignoreCase = true) -> {
                AsyncImage(
                    model = photoUrl,
                    contentDescription = "$name avatar",
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )
            }
            else -> {
                Text(
                    text = initials,
                    style = MaterialTheme.typography.titleMedium,
                    color = contentColor,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

fun dialContactNumber(
    context: Context,
    rawPhone: String,
    onError: (String) -> Unit = {}
) {
    val dialable = rawPhone.filter { it.isDigit() || it == '+' }
    if (dialable.count { it.isDigit() } < 4) {
        onError("No valid phone number available")
        return
    }
    try {
        val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$dialable")).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    } catch (_: Exception) {
        onError("Unable to open phone dialer")
    }
}

fun copyContactNumber(
    context: Context,
    label: String,
    rawPhone: String,
    onCopied: (String) -> Unit
) {
    if (rawPhone.isBlank()) return
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    cm.setPrimaryClip(ClipData.newPlainText(label, rawPhone))
    onCopied("Copied $rawPhone")
}

@Composable
fun ContactNumberActionButtons(
    memberName: String,
    phoneNumber: String,
    onFeedback: (String) -> Unit
) {
    val context = LocalContext.current
    val hasDialableNumber = phoneNumber.count { it.isDigit() } >= 4 && !phoneNumber.contains('•')
    if (phoneNumber.isBlank()) return
    Row(verticalAlignment = Alignment.CenterVertically) {
        if (hasDialableNumber) {
            IconButton(
                onClick = { dialContactNumber(context, phoneNumber, onFeedback) }
            ) {
                Icon(
                    imageVector = Icons.Default.Call,
                    contentDescription = "Call $memberName",
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        }
        IconButton(
            onClick = { copyContactNumber(context, "$memberName Contact", phoneNumber, onFeedback) }
        ) {
            Icon(
                imageVector = Icons.Default.ContentCopy,
                contentDescription = "Copy $memberName number",
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun RoleBadge(role: String) {
    val (bg, fg, label) = when (role) {
        "SUPER_ADMIN" -> Triple(MaterialTheme.colorScheme.errorContainer, MaterialTheme.colorScheme.onErrorContainer, "Super Admin")
        "OWNER" -> Triple(MaterialTheme.colorScheme.tertiaryContainer, MaterialTheme.colorScheme.onTertiaryContainer, "Owner")
        "ADMIN" -> Triple(MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer, "Admin")
        "MODERATOR" -> Triple(MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.colorScheme.onSecondaryContainer, "Moderator")
        else -> Triple(MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.onSurfaceVariant, "Member")
    }
    Surface(
        color = bg,
        shape = RoundedCornerShape(8.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = fg,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun StatusPill(
    text: String,
    containerColor: Color = VerifiedEmerald.copy(alpha = 0.14f),
    contentColor: Color = VerifiedEmerald
) {
    Surface(
        color = containerColor,
        shape = RoundedCornerShape(999.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = contentColor,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
        )
    }
}

/**
 * Displays accurate read receipt ticks:
 * - Single grey tick: Sent
 * - Double grey ticks: Delivered
 * - Double blue ticks: Read / Viewed
 */
@Composable
fun ReadReceiptTicks(
    tickState: ReadTickState,
    modifier: Modifier = Modifier
) {
    val (icon, tint, desc) = when (tickState) {
        ReadTickState.SENT_GREY -> Triple(Icons.Default.Done, ReceiptGrey, "Sent")
        ReadTickState.DELIVERED_GREY -> Triple(Icons.Default.DoneAll, ReceiptGrey, "Delivered")
        ReadTickState.READ_BLUE -> Triple(Icons.Default.DoneAll, ReceiptReadBlue, "Read")
    }
    Icon(
        imageVector = icon,
        contentDescription = desc,
        tint = tint,
        modifier = modifier.size(16.dp)
    )
}

@Composable
fun EmptyStateCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)),
        shape = MaterialTheme.shapes.large
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                shape = CircleShape,
                modifier = Modifier.size(56.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = title,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(28.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }
}

/**
 * Real scannable ISO/IEC 18004 QR Code generated via ZXing for the group's invite link.
 */
@Composable
fun InviteQrCodeCard(
    inviteCode: String,
    groupName: String,
    modifier: Modifier = Modifier,
    showShareButton: Boolean = true,
    onFeedback: ((String) -> Unit)? = null
) {
    val context = LocalContext.current
    val inviteUrl = remember(inviteCode) { QrCodeHelper.buildInviteUrl(inviteCode) }
    val qrMatrix = remember(inviteUrl) { QrCodeHelper.generateQrBitMatrix(inviteUrl, quietZoneModules = 2) }

    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        color = Color.White,
        tonalElevation = 2.dp
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (qrMatrix != null) {
                Canvas(
                    modifier = Modifier
                        .size(188.dp)
                        .background(Color.White)
                        .testTag("group_qr_code_canvas")
                ) {
                    val cols = qrMatrix.width
                    val rows = qrMatrix.height
                    val cellW = size.width / cols
                    val cellH = size.height / rows
                    // Slight overlap (+0.5f) prevents subpixel anti-aliasing gaps between dark modules
                    for (r in 0 until rows) {
                        for (c in 0 until cols) {
                            if (qrMatrix.get(c, r)) {
                                drawRect(
                                    color = Color.Black,
                                    topLeft = Offset(c * cellW, r * cellH),
                                    size = Size(cellW + 0.5f, cellH + 0.5f)
                                )
                            }
                        }
                    }
                }
            } else {
                Text(
                    text = "Unable to generate QR code",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFFB91C1C),
                    modifier = Modifier.padding(16.dp)
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = inviteUrl,
                style = MaterialTheme.typography.labelMedium,
                color = Color(0xFF1E3A8A),
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
            Text(
                text = groupName,
                style = MaterialTheme.typography.bodySmall,
                color = Color(0xFF475569),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (showShareButton && inviteCode.isNotBlank()) {
                Spacer(modifier = Modifier.height(10.dp))
                FilledTonalButton(
                    onClick = {
                        val shared = QrCodeHelper.shareQrCodeImage(context, groupName, inviteCode)
                        if (!shared) {
                            onFeedback?.invoke("Could not share QR code image.")
                        }
                    },
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                    modifier = Modifier.testTag("share_qr_image_button")
                ) {
                    Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Share QR Image")
                }
            }
        }
    }
}

fun formatTimestampShort(timestamp: Timestamp?): String {
    val date = timestamp?.toDate() ?: return "Just now"
    return SimpleDateFormat("hh:mm a", Locale.getDefault()).format(date)
}

fun formatTimestampFull(timestamp: Timestamp?): String {
    val date = timestamp?.toDate() ?: return "Pending sync"
    return SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()).format(date)
}

fun formatCompactCount(count: Long): String {
    return NumberFormat.getNumberInstance(Locale.getDefault()).format(count)
}

@Composable
fun AnnouncementBannerChip(urgent: Boolean) {
    val bg = if (urgent) AnnouncementAmber.copy(alpha = 0.2f) else MaterialTheme.colorScheme.primaryContainer
    val fg = if (urgent) Color(0xFFB45309) else MaterialTheme.colorScheme.onPrimaryContainer
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(bg)
            .padding(horizontal = 8.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = if (urgent) "URGENT ANNOUNCEMENT" else "ANNOUNCEMENT",
            style = MaterialTheme.typography.labelSmall,
            color = fg,
            fontWeight = FontWeight.Bold
        )
    }
}

fun buildGroupInviteLink(inviteCode: String): String {
    return QrCodeHelper.buildInviteUrl(inviteCode)
}

@Composable
fun GroupInviteCodeLinkCard(
    groupName: String,
    inviteCode: String,
    inviterName: String,
    compact: Boolean = false,
    collapsible: Boolean = false,
    onFeedback: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    if (inviteCode.isBlank()) return
    val context = LocalContext.current
    val inviteLink = buildGroupInviteLink(inviteCode)
    var expanded by remember(inviteCode) { mutableStateOf(true) }

    fun copyText(label: String, value: String) {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText(label, value))
        onFeedback("$label copied: $value")
    }

    Card(
        modifier = modifier.fillMaxWidth().testTag("auto_invite_code_link_card"),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = if (compact) 0.92f else 0.45f)
        ),
        shape = MaterialTheme.shapes.medium
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = if (compact) 8.dp else 12.dp),
            verticalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Default.Link,
                        contentDescription = "Invite link",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = if (expanded) "Invite Code & Link" else "Invite Code: $inviteCode",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (collapsible) {
                    IconButton(
                        onClick = { expanded = !expanded },
                        modifier = Modifier.size(32.dp).testTag("toggle_invite_banner_button")
                    ) {
                        Icon(
                            imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                            contentDescription = if (expanded) "Hide invite details" else "Show invite details",
                            tint = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
            }

            if (expanded) {
                Surface(
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "INVITE CODE",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = inviteCode,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.testTag("displayed_invite_code")
                                )
                            }
                            FilledTonalButton(
                                onClick = { copyText("Invite Code", inviteCode) },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                modifier = Modifier.testTag("copy_code_only_button")
                            ) {
                                Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(14.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Copy Code", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                        Text(
                            text = inviteLink,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.testTag("displayed_invite_link")
                        )
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OutlinedButton(
                        onClick = { copyText("Invite Link", inviteLink) },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier.weight(1f).testTag("copy_invite_link_auto_button")
                    ) {
                        Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(5.dp))
                        Text("Copy Link", maxLines = 1)
                    }
                    Button(
                        onClick = {
                            val msg = DeviceContactsHelper.buildInviteMessage(
                                inviterName = inviterName,
                                groupName = groupName,
                                inviteCode = inviteCode
                            )
                            DeviceContactsHelper.shareInviteText(
                                context = context,
                                title = "Invite to $groupName",
                                message = msg,
                                onError = onFeedback
                            )
                        },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier.weight(1f).testTag("share_invite_link_auto_button")
                    ) {
                        Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(5.dp))
                        Text("Share Link", maxLines = 1)
                    }
                }
            }
        }
    }
}
