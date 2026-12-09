package com.example.ui.components

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.SurfaceTexture
import android.graphics.pdf.PdfRenderer
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.os.ParcelFileDescriptor
import android.view.Surface
import android.view.TextureView
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.VideoFile
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.ZoomOut
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.data.GroupMessage
import com.example.data.MediaStorageHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream

@Composable
fun DocumentAttachmentCard(
    message: GroupMessage,
    allowDownloads: Boolean,
    onOpenDocument: () -> Unit,
    onDownloadDocument: () -> Unit
) {
    val isPdf = message.attachmentMimeType.contains("pdf", ignoreCase = true) ||
        message.attachmentName.endsWith(".pdf", ignoreCase = true)

    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .clickable(onClick = onOpenDocument)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (isPdf) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.size(44.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (isPdf) Icons.Default.PictureAsPdf else Icons.Default.Description,
                            contentDescription = if (isPdf) "PDF Document" else "Document",
                            tint = if (isPdf) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                        )
                    }
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = message.attachmentName.ifBlank { "Shared Document" },
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    val ext = message.attachmentName.substringAfterLast('.', if (isPdf) "PDF" else "DOC").uppercase()
                    Text(
                        text = "$ext • ${MediaStorageHelper.formatFileSize(message.attachmentSizeBytes)} • ${formatTimestampFull(message.createdAt)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "Opened by ${message.readCount} • Downloaded ${message.downloadCount}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilledTonalButton(
                    onClick = onOpenDocument,
                    modifier = Modifier.weight(1f).testTag("open_doc_${message.id}")
                ) {
                    Icon(Icons.Default.OpenInNew, contentDescription = "Open document", modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (isPdf) "Open PDF" else "Open & Read")
                }
                if (allowDownloads) {
                    OutlinedButton(
                        onClick = onDownloadDocument,
                        modifier = Modifier.weight(1f).testTag("download_doc_${message.id}")
                    ) {
                        Icon(Icons.Default.Download, contentDescription = "Download document", modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Download")
                    }
                }
            }
        }
    }
}

@Composable
fun InAppDocumentViewerDialog(
    message: GroupMessage,
    allowDownloads: Boolean,
    onEnsureFile: suspend (GroupMessage, (Float) -> Unit) -> Result<File>,
    onDownloadFile: (File) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var loading by remember(message.id) { mutableStateOf(true) }
    var loadProgress by remember(message.id) { mutableFloatStateOf(0f) }
    var resolvedFile by remember(message.id) { mutableStateOf<File?>(null) }
    var errorText by remember(message.id) { mutableStateOf<String?>(null) }
    var zoomScale by remember(message.id) { mutableFloatStateOf(1f) }

    val isPdf = message.attachmentMimeType.contains("pdf", ignoreCase = true) ||
        message.attachmentName.endsWith(".pdf", ignoreCase = true)
    val isText = message.attachmentMimeType.startsWith("text/", ignoreCase = true) ||
        listOf(".txt", ".csv", ".json", ".md", ".log").any { message.attachmentName.endsWith(it, ignoreCase = true) }

    LaunchedEffect(message.id) {
        loading = true
        errorText = null
        val res = onEnsureFile(message) { frac -> loadProgress = frac }
        res.onSuccess { file ->
            resolvedFile = file
        }.onFailure { err ->
            errorText = err.localizedMessage ?: "Unable to load document."
        }
        loading = false
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .padding(8.dp),
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surface
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Top Bar
                Surface(
                    tonalElevation = 3.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (isPdf) Icons.Default.PictureAsPdf else Icons.Default.Description,
                            contentDescription = null,
                            tint = if (isPdf) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = message.attachmentName.ifBlank { "Document Viewer" },
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${MediaStorageHelper.formatFileSize(message.attachmentSizeBytes)} • ${message.senderName}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (isPdf && resolvedFile != null) {
                            IconButton(onClick = { zoomScale = (zoomScale - 0.5f).coerceAtLeast(1f) }) {
                                Icon(Icons.Default.ZoomOut, contentDescription = "Zoom out")
                            }
                            IconButton(onClick = { zoomScale = (zoomScale + 0.5f).coerceAtMost(2.5f) }) {
                                Icon(Icons.Default.ZoomIn, contentDescription = "Zoom in")
                            }
                        }
                        if (resolvedFile != null) {
                            IconButton(
                                onClick = {
                                    MediaStorageHelper.openFileExternally(context, resolvedFile!!, message.attachmentMimeType)
                                        .onFailure {
                                            errorText = "No external app installed for this file type."
                                        }
                                }
                            ) {
                                Icon(Icons.Default.OpenInNew, contentDescription = "Open in external app")
                            }
                            if (allowDownloads) {
                                IconButton(onClick = { onDownloadFile(resolvedFile!!) }) {
                                    Icon(Icons.Default.Download, contentDescription = "Save document")
                                }
                            }
                        }
                        IconButton(onClick = onDismiss, modifier = Modifier.testTag("close_document_viewer")) {
                            Icon(Icons.Default.Close, contentDescription = "Close viewer")
                        }
                    }
                }

                // Body
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)),
                    contentAlignment = Alignment.Center
                ) {
                    when {
                        loading -> {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.padding(24.dp)
                            ) {
                                CircularProgressIndicator()
                                Spacer(modifier = Modifier.height(12.dp))
                                Text(
                                    text = if (loadProgress > 0f && loadProgress < 1f) {
                                        "Downloading document (${(loadProgress * 100).toInt()}%)..."
                                    } else {
                                        "Opening document..."
                                    },
                                    style = MaterialTheme.typography.bodyMedium
                                )
                                if (loadProgress > 0f) {
                                    Spacer(modifier = Modifier.height(8.dp))
                                    LinearProgressIndicator(
                                        progress = { loadProgress },
                                        modifier = Modifier.fillMaxWidth(0.7f)
                                    )
                                }
                            }
                        }
                        errorText != null -> {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.padding(24.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = errorText!!,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.error
                                )
                                if (resolvedFile != null) {
                                    Button(onClick = {
                                        MediaStorageHelper.shareLocalFile(
                                            context,
                                            resolvedFile!!,
                                            message.attachmentMimeType,
                                            message.attachmentName
                                        )
                                    }) {
                                        Text("Share / Open with Another App")
                                    }
                                }
                            }
                        }
                        resolvedFile != null && isPdf -> {
                            PdfDocumentCanvas(
                                file = resolvedFile!!,
                                zoomScale = zoomScale,
                                onOpenExternal = {
                                    MediaStorageHelper.openFileExternally(context, resolvedFile!!, message.attachmentMimeType)
                                }
                            )
                        }
                        resolvedFile != null && isText -> {
                            TextDocumentCanvas(file = resolvedFile!!)
                        }
                        resolvedFile != null -> {
                            OfficeDocumentFallbackCard(
                                message = message,
                                allowDownloads = allowDownloads,
                                onOpenExternal = {
                                    MediaStorageHelper.openFileExternally(context, resolvedFile!!, message.attachmentMimeType)
                                        .onFailure {
                                            MediaStorageHelper.shareLocalFile(
                                                context,
                                                resolvedFile!!,
                                                message.attachmentMimeType,
                                                message.attachmentName
                                            )
                                        }
                                },
                                onDownload = { onDownloadFile(resolvedFile!!) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PdfDocumentCanvas(
    file: File,
    zoomScale: Float,
    onOpenExternal: () -> Unit
) {
    var renderer by remember(file.absolutePath) { mutableStateOf<PdfRenderer?>(null) }
    var pfd by remember(file.absolutePath) { mutableStateOf<ParcelFileDescriptor?>(null) }
    var pageCount by remember(file.absolutePath) { mutableIntStateOf(0) }
    var pdfError by remember(file.absolutePath) { mutableStateOf<String?>(null) }
    val renderMutex = remember(file.absolutePath) { Mutex() }

    DisposableEffect(file.absolutePath) {
        try {
            val descriptor = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
            val pdfRenderer = PdfRenderer(descriptor)
            pfd = descriptor
            renderer = pdfRenderer
            pageCount = pdfRenderer.pageCount
        } catch (e: Exception) {
            pdfError = e.localizedMessage ?: "Unable to render PDF pages."
        }
        onDispose {
            try {
                renderer?.close()
            } catch (_: Exception) {
            }
            try {
                pfd?.close()
            } catch (_: Exception) {
            }
            renderer = null
            pfd = null
        }
    }

    if (pdfError != null || pageCount == 0) {
        Column(
            modifier = Modifier.padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = pdfError ?: "PDF file has no readable pages.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error
            )
            Button(onClick = onOpenExternal) {
                Icon(Icons.Default.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Open in External PDF App")
            }
        }
        return
    }

    val currentRenderer = renderer ?: return
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        items(count = pageCount, key = { it }) { pageIndex ->
            PdfPageItem(
                renderer = currentRenderer,
                mutex = renderMutex,
                pageIndex = pageIndex,
                pageCount = pageCount,
                zoomScale = zoomScale
            )
        }
    }
}

@Composable
private fun PdfPageItem(
    renderer: PdfRenderer,
    mutex: Mutex,
    pageIndex: Int,
    pageCount: Int,
    zoomScale: Float
) {
    var bitmap by remember(pageIndex, zoomScale) { mutableStateOf<Bitmap?>(null) }

    LaunchedEffect(pageIndex, zoomScale) {
        val rendered = withContext(Dispatchers.IO) {
            mutex.withLock {
                try {
                    renderer.openPage(pageIndex).use { page ->
                        val targetWidth = (1080 * zoomScale).toInt().coerceIn(720, 2200)
                        val ratio = page.height.toFloat() / page.width.toFloat().coerceAtLeast(1f)
                        val targetHeight = (targetWidth * ratio).toInt().coerceAtLeast(100)
                        val bmp = Bitmap.createBitmap(targetWidth, targetHeight, Bitmap.Config.ARGB_8888)
                        val canvas = Canvas(bmp)
                        canvas.drawColor(android.graphics.Color.WHITE)
                        page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        bmp
                    }
                } catch (_: Exception) {
                    null
                }
            }
        }
        bitmap = rendered
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            val bmp = bitmap
            if (bmp != null) {
                val horizontalScroll = rememberScrollState()
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .let { if (zoomScale > 1f) it.horizontalScroll(horizontalScroll) else it }
                ) {
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = "PDF page ${pageIndex + 1}",
                        modifier = if (zoomScale > 1f) {
                            Modifier.width((360 * zoomScale).dp)
                        } else {
                            Modifier.fillMaxWidth()
                        },
                        contentScale = ContentScale.FillWidth
                    )
                }
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(340.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(28.dp))
                }
            }
            Text(
                text = "Page ${pageIndex + 1} of $pageCount",
                style = MaterialTheme.typography.labelSmall,
                color = Color(0xFF475569),
                modifier = Modifier
                    .align(Alignment.End)
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            )
        }
    }
}

@Composable
private fun TextDocumentCanvas(file: File) {
    var content by remember(file.absolutePath) { mutableStateOf("Loading text...") }
    LaunchedEffect(file.absolutePath) {
        content = withContext(Dispatchers.IO) {
            try {
                val maxRead = 200_000
                val text = file.readText()
                if (text.length > maxRead) text.take(maxRead) + "\n\n... (truncated for preview)" else text
            } catch (e: Exception) {
                "Unable to read text file: ${e.localizedMessage}"
            }
        }
    }
    SelectionContainer {
        Text(
            text = content,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
        )
    }
}

@Composable
private fun OfficeDocumentFallbackCard(
    message: GroupMessage,
    allowDownloads: Boolean,
    onOpenExternal: () -> Unit,
    onDownload: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Description,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(56.dp)
            )
            Text(
                text = message.attachmentName.ifBlank { "Shared Document" },
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "${message.attachmentMimeType} • ${MediaStorageHelper.formatFileSize(message.attachmentSizeBytes)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "File downloaded and ready. Open it in your device's document reader app (Word / Excel / PowerPoint / WPS).",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Button(
                onClick = onOpenExternal,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Default.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Open in Document App")
            }
            if (allowDownloads) {
                OutlinedButton(
                    onClick = onDownload,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Save Copy to Downloads")
                }
            }
        }
    }
}

@Composable
fun ImageAttachmentCard(
    message: GroupMessage,
    onViewed: () -> Unit
) {
    val decodedBitmap = remember(message.previewBase64) {
        MediaStorageHelper.decodeBase64Bitmap(message.previewBase64)
    }
    var showFullScreen by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(190.dp)
                .clip(MaterialTheme.shapes.medium)
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .clickable {
                    onViewed()
                    showFullScreen = true
                }
                .testTag("image_attachment_${message.id}"),
            contentAlignment = Alignment.Center
        ) {
            when {
                decodedBitmap != null -> {
                    Image(
                        bitmap = decodedBitmap.asImageBitmap(),
                        contentDescription = message.attachmentName.ifBlank { "Shared image" },
                        modifier = Modifier.fillMaxWidth().height(190.dp),
                        contentScale = ContentScale.Crop
                    )
                }
                message.attachmentLocalPath.isNotBlank() && File(message.attachmentLocalPath).exists() -> {
                    AsyncImage(
                        model = File(message.attachmentLocalPath),
                        contentDescription = message.attachmentName.ifBlank { "Shared image" },
                        modifier = Modifier.fillMaxWidth().height(190.dp),
                        contentScale = ContentScale.Crop
                    )
                }
                message.attachmentUrl.startsWith("http") -> {
                    AsyncImage(
                        model = message.attachmentUrl,
                        contentDescription = message.attachmentName.ifBlank { "Shared image" },
                        modifier = Modifier.fillMaxWidth().height(190.dp),
                        contentScale = ContentScale.Crop
                    )
                }
                else -> {
                    Text(
                        text = message.attachmentName.ifBlank { "Image attachment" },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        if (message.attachmentName.isNotBlank()) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "${message.attachmentName} • ${MediaStorageHelper.formatFileSize(message.attachmentSizeBytes)}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }

    if (showFullScreen) {
        Dialog(onDismissRequest = { showFullScreen = false }) {
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surface
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = message.attachmentName.ifBlank { "Image Preview" },
                            style = MaterialTheme.typography.titleSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = { showFullScreen = false }) {
                            Icon(Icons.Default.Close, contentDescription = "Close preview")
                        }
                    }
                    if (decodedBitmap != null) {
                        Image(
                            bitmap = decodedBitmap.asImageBitmap(),
                            contentDescription = "Full image",
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(360.dp)
                                .clip(MaterialTheme.shapes.medium),
                            contentScale = ContentScale.Fit
                        )
                    } else if (message.attachmentUrl.startsWith("http")) {
                        AsyncImage(
                            model = message.attachmentUrl,
                            contentDescription = "Full image",
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(360.dp)
                                .clip(MaterialTheme.shapes.medium),
                            contentScale = ContentScale.Fit
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun AudioAttachmentCard(
    message: GroupMessage,
    allowDownloads: Boolean,
    onEnsureFile: suspend (GroupMessage, (Float) -> Unit) -> Result<File>,
    onPlayStarted: (Int) -> Unit,
    onCompletedListening: () -> Unit,
    onDownloadAudio: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var isPlaying by remember { mutableStateOf(false) }
    var isFetching by remember { mutableStateOf(false) }
    var durationMs by remember { mutableIntStateOf((message.mediaDurationSec * 1000L).toInt().coerceAtLeast(1000)) }
    var positionMs by remember { mutableIntStateOf(0) }
    var sliderFraction by remember { mutableFloatStateOf(0f) }
    var reportedStart by remember { mutableStateOf(false) }
    var reportedComplete by remember { mutableStateOf(false) }
    var mediaPlayer by remember { mutableStateOf<MediaPlayer?>(null) }
    var activeInputStream by remember { mutableStateOf<FileInputStream?>(null) }
    var playbackError by remember { mutableStateOf<String?>(null) }

    DisposableEffect(message.id) {
        onDispose {
            try {
                mediaPlayer?.stop()
                mediaPlayer?.release()
            } catch (_: Exception) {
            }
            try {
                activeInputStream?.close()
            } catch (_: Exception) {
            }
            mediaPlayer = null
            activeInputStream = null
        }
    }

    LaunchedEffect(isPlaying, mediaPlayer) {
        while (isPlaying && mediaPlayer != null) {
            val mp = mediaPlayer ?: break
            try {
                if (mp.isPlaying) {
                    positionMs = mp.currentPosition
                    val dur = mp.duration.coerceAtLeast(1)
                    durationMs = dur
                    sliderFraction = (positionMs.toFloat() / dur.toFloat()).coerceIn(0f, 1f)
                    val pct = (sliderFraction * 100f).toInt()
                    if (pct >= 80 && !reportedComplete) {
                        reportedComplete = true
                        onCompletedListening()
                    }
                } else {
                    isPlaying = false
                }
            } catch (_: Exception) {
                isPlaying = false
            }
            delay(400L)
        }
    }

    fun startFromFile(file: File) {
        try {
            playbackError = null
            val fis = FileInputStream(file)
            activeInputStream = fis
            val mp = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                setDataSource(fis.fd)
                setOnPreparedListener { prepared ->
                    durationMs = prepared.duration.coerceAtLeast(1000)
                    prepared.start()
                    isPlaying = true
                    if (!reportedStart) {
                        reportedStart = true
                        onPlayStarted(10)
                    }
                }
                setOnCompletionListener {
                    isPlaying = false
                    sliderFraction = 1f
                    if (!reportedComplete) {
                        reportedComplete = true
                        onCompletedListening()
                    }
                }
                setOnErrorListener { _, _, _ ->
                    isPlaying = false
                    playbackError = "Could not play audio file."
                    true
                }
                prepareAsync()
            }
            mediaPlayer = mp
        } catch (e: Exception) {
            playbackError = e.localizedMessage ?: "Audio playback failed"
        }
    }

    fun togglePlayback() {
        val current = mediaPlayer
        if (isPlaying && current != null) {
            current.pause()
            isPlaying = false
            return
        }
        if (current != null) {
            current.start()
            isPlaying = true
            return
        }
        if (isFetching) return
        scope.launch {
            isFetching = true
            playbackError = null
            val res = onEnsureFile(message) {}
            isFetching = false
            res.onSuccess { file ->
                startFromFile(file)
            }.onFailure { err ->
                playbackError = err.localizedMessage ?: "Audio source unavailable."
            }
        }
    }

    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = { togglePlayback() },
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.secondary)
                        .testTag("play_audio_${message.id}")
                ) {
                    if (isFetching) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            color = MaterialTheme.colorScheme.onSecondary,
                            strokeWidth = 2.dp
                        )
                    } else {
                        Icon(
                            imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                            contentDescription = if (isPlaying) "Pause audio" else "Play audio",
                            tint = MaterialTheme.colorScheme.onSecondary
                        )
                    }
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.AudioFile,
                            contentDescription = "Audio",
                            modifier = Modifier.size(16.dp),
                            tint = MaterialTheme.colorScheme.secondary
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = message.attachmentName.ifBlank { "Audio Message" },
                            style = MaterialTheme.typography.titleSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Slider(
                        value = sliderFraction,
                        onValueChange = { fraction ->
                            sliderFraction = fraction
                            val targetMs = (fraction * durationMs).toInt()
                            positionMs = targetMs
                            try {
                                mediaPlayer?.seekTo(targetMs)
                            } catch (_: Exception) {
                            }
                        }
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "${MediaStorageHelper.formatDuration(positionMs / 1000L)} / ${MediaStorageHelper.formatDuration(durationMs / 1000L)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "Listened ${message.listenedCount} • Done ${message.completedListenCount}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                }
                if (allowDownloads) {
                    IconButton(
                        onClick = onDownloadAudio,
                        modifier = Modifier.testTag("download_audio_${message.id}")
                    ) {
                        Icon(Icons.Default.Download, contentDescription = "Download audio")
                    }
                }
            }
            if (playbackError != null) {
                Text(
                    text = playbackError!!,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.error
                )
            }
        }
    }
}

@Composable
fun VideoAttachmentCard(
    message: GroupMessage,
    allowDownloads: Boolean,
    onEnsureFile: suspend (GroupMessage, (Float) -> Unit) -> Result<File>,
    onWatchStarted: (Int) -> Unit,
    onCompletedWatching: () -> Unit,
    onDownloadVideo: () -> Unit
) {
    val thumb = remember(message.previewBase64) {
        MediaStorageHelper.decodeBase64Bitmap(message.previewBase64)
    }
    var openPlayer by remember { mutableStateOf(false) }

    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .clickable { openPlayer = true }
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(175.dp)
                    .clip(MaterialTheme.shapes.small)
                    .background(Color(0xFF0F172A))
                    .clickable { openPlayer = true }
                    .testTag("play_video_${message.id}"),
                contentAlignment = Alignment.Center
            ) {
                if (thumb != null) {
                    Image(
                        bitmap = thumb.asImageBitmap(),
                        contentDescription = "Video thumbnail",
                        modifier = Modifier.fillMaxWidth().height(175.dp),
                        contentScale = ContentScale.Crop
                    )
                }
                Surface(
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.65f),
                    modifier = Modifier.size(56.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.PlayArrow,
                            contentDescription = "Play video",
                            tint = Color.White,
                            modifier = Modifier.size(34.dp)
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = Color.Black.copy(alpha = 0.72f),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(8.dp)
                ) {
                    Text(
                        text = MediaStorageHelper.formatDuration(message.mediaDurationSec.coerceAtLeast(1L)),
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.VideoFile, contentDescription = "Video", tint = MaterialTheme.colorScheme.primary)
                Spacer(modifier = Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = message.attachmentName.ifBlank { "Video Clip" },
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${MediaStorageHelper.formatFileSize(message.attachmentSizeBytes)} • Watched ${message.watchedCount} • Completed ${message.completedWatchCount}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (allowDownloads) {
                    IconButton(
                        onClick = onDownloadVideo,
                        modifier = Modifier.testTag("download_video_${message.id}")
                    ) {
                        Icon(Icons.Default.Download, contentDescription = "Download video")
                    }
                }
            }
        }
    }

    if (openPlayer) {
        VideoPlayerDialog(
            message = message,
            onEnsureFile = onEnsureFile,
            onDismiss = { openPlayer = false },
            onWatchStarted = onWatchStarted,
            onCompletedWatching = onCompletedWatching
        )
    }
}

@Composable
fun VideoPlayerDialog(
    message: GroupMessage,
    onEnsureFile: suspend (GroupMessage, (Float) -> Unit) -> Result<File>,
    onDismiss: () -> Unit,
    onWatchStarted: (Int) -> Unit,
    onCompletedWatching: () -> Unit
) {
    val context = LocalContext.current
    var loading by remember(message.id) { mutableStateOf(true) }
    var downloadProgress by remember(message.id) { mutableFloatStateOf(0f) }
    var videoFile by remember(message.id) { mutableStateOf<File?>(null) }
    var errorMsg by remember(message.id) { mutableStateOf<String?>(null) }

    var isPlaying by remember(message.id) { mutableStateOf(false) }
    var isPrepared by remember(message.id) { mutableStateOf(false) }
    var isCompleted by remember(message.id) { mutableStateOf(false) }
    var isMuted by remember(message.id) { mutableStateOf(false) }
    var durationMs by remember(message.id) { mutableIntStateOf((message.mediaDurationSec * 1000L).toInt().coerceAtLeast(1000)) }
    var positionMs by remember(message.id) { mutableIntStateOf(0) }
    var progress by remember(message.id) { mutableFloatStateOf(0f) }
    var videoAspectRatio by remember(message.id) { mutableFloatStateOf(16f / 9f) }

    var mediaPlayerRef by remember(message.id) { mutableStateOf<MediaPlayer?>(null) }
    var fileStreamRef by remember(message.id) { mutableStateOf<FileInputStream?>(null) }
    var surfaceRef by remember(message.id) { mutableStateOf<Surface?>(null) }
    var startedReported by remember(message.id) { mutableStateOf(false) }
    var completedReported by remember(message.id) { mutableStateOf(false) }

    LaunchedEffect(message.id) {
        loading = true
        errorMsg = null
        val res = onEnsureFile(message) { frac -> downloadProgress = frac }
        res.onSuccess { file ->
            videoFile = file
        }.onFailure { err ->
            errorMsg = err.localizedMessage ?: "Video file could not be loaded."
        }
        loading = false
    }

    DisposableEffect(message.id) {
        onDispose {
            try {
                mediaPlayerRef?.stop()
                mediaPlayerRef?.release()
            } catch (_: Exception) {
            }
            try {
                surfaceRef?.release()
            } catch (_: Exception) {
            }
            try {
                fileStreamRef?.close()
            } catch (_: Exception) {
            }
            mediaPlayerRef = null
            surfaceRef = null
            fileStreamRef = null
        }
    }

    LaunchedEffect(isPlaying, isPrepared, mediaPlayerRef) {
        while (isPlaying && isPrepared) {
            val mp = mediaPlayerRef ?: break
            try {
                val dur = mp.duration.coerceAtLeast(1)
                val pos = mp.currentPosition.coerceAtLeast(0)
                durationMs = dur
                positionMs = pos
                val p = (pos.toFloat() / dur.toFloat()).coerceIn(0f, 1f)
                progress = p
                if (p >= 0.8f && !completedReported) {
                    completedReported = true
                    onCompletedWatching()
                }
            } catch (_: Exception) {
                break
            }
            delay(300L)
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 24.dp),
            shape = MaterialTheme.shapes.large,
            color = Color(0xFF0B1120)
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = message.attachmentName.ifBlank { "Video Player" },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (videoFile != null) {
                        IconButton(
                            onClick = {
                                MediaStorageHelper.openFileExternally(context, videoFile!!, message.attachmentMimeType.ifBlank { "video/mp4" })
                            }
                        ) {
                            Icon(Icons.Default.OpenInNew, contentDescription = "Open in external player", tint = Color.White)
                        }
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.testTag("close_video_player")) {
                        Icon(Icons.Default.Close, contentDescription = "Close video", tint = Color.White)
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                when {
                    loading -> {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(260.dp)
                                .clip(MaterialTheme.shapes.medium)
                                .background(Color.Black),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.padding(20.dp)
                            ) {
                                CircularProgressIndicator(color = Color.White)
                                Spacer(modifier = Modifier.height(12.dp))
                                Text(
                                    text = if (downloadProgress > 0f && downloadProgress < 1f) {
                                        "Loading video (${(downloadProgress * 100).toInt()}%)..."
                                    } else {
                                        "Preparing video..."
                                    },
                                    color = Color.White,
                                    style = MaterialTheme.typography.bodyMedium
                                )
                                if (downloadProgress > 0f) {
                                    Spacer(modifier = Modifier.height(8.dp))
                                    LinearProgressIndicator(
                                        progress = { downloadProgress },
                                        modifier = Modifier.fillMaxWidth(0.75f)
                                    )
                                }
                            }
                        }
                    }
                    errorMsg != null -> {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 24.dp, horizontal = 12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(
                                text = errorMsg!!,
                                color = Color(0xFFFCA5A5),
                                style = MaterialTheme.typography.bodyMedium
                            )
                            if (videoFile != null) {
                                Button(
                                    onClick = {
                                        MediaStorageHelper.openFileExternally(context, videoFile!!, message.attachmentMimeType.ifBlank { "video/mp4" })
                                    }
                                ) {
                                    Icon(Icons.Default.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Play in External Video App")
                                }
                            }
                        }
                    }
                    videoFile != null -> {
                        val readyFile = videoFile!!
                        // TextureView works reliably inside Compose Dialogs with zero SurfaceView z-order issues
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 210.dp, max = 420.dp)
                                .clip(MaterialTheme.shapes.medium)
                                .background(Color.Black)
                                .clickable {
                                    val mp = mediaPlayerRef
                                    if (mp != null && isPrepared) {
                                        if (mp.isPlaying) {
                                            mp.pause()
                                            isPlaying = false
                                        } else {
                                            if (isCompleted) {
                                                mp.seekTo(0)
                                                isCompleted = false
                                            }
                                            mp.start()
                                            isPlaying = true
                                        }
                                    }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            AndroidView(
                                factory = { ctx ->
                                    TextureView(ctx).apply {
                                        isOpaque = false
                                        surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                                            override fun onSurfaceTextureAvailable(
                                                st: SurfaceTexture,
                                                width: Int,
                                                height: Int
                                            ) {
                                                try {
                                                    val surface = Surface(st)
                                                    surfaceRef = surface
                                                    val fis = FileInputStream(readyFile)
                                                    fileStreamRef = fis
                                                    val mp = MediaPlayer().apply {
                                                        setAudioAttributes(
                                                            AudioAttributes.Builder()
                                                                .setUsage(AudioAttributes.USAGE_MEDIA)
                                                                .setContentType(AudioAttributes.CONTENT_TYPE_MOVIE)
                                                                .build()
                                                        )
                                                        setSurface(surface)
                                                        setDataSource(fis.fd)
                                                        setOnVideoSizeChangedListener { _, vw, vh ->
                                                            if (vw > 0 && vh > 0) {
                                                                videoAspectRatio = (vw.toFloat() / vh.toFloat()).coerceIn(0.55f, 2.2f)
                                                            }
                                                        }
                                                        setOnPreparedListener { prepared ->
                                                            isPrepared = true
                                                            durationMs = prepared.duration.coerceAtLeast(1000)
                                                            if (prepared.videoWidth > 0 && prepared.videoHeight > 0) {
                                                                videoAspectRatio = (prepared.videoWidth.toFloat() / prepared.videoHeight.toFloat()).coerceIn(0.55f, 2.2f)
                                                            }
                                                            prepared.start()
                                                            isPlaying = true
                                                            if (!startedReported) {
                                                                startedReported = true
                                                                onWatchStarted(15)
                                                            }
                                                        }
                                                        setOnCompletionListener {
                                                            isPlaying = false
                                                            isCompleted = true
                                                            progress = 1f
                                                            positionMs = durationMs
                                                            if (!completedReported) {
                                                                completedReported = true
                                                                onCompletedWatching()
                                                            }
                                                        }
                                                        setOnErrorListener { _, what, extra ->
                                                            isPlaying = false
                                                            errorMsg = "Video codec error ($what/$extra). Tap below to play in external video player."
                                                            true
                                                        }
                                                        prepareAsync()
                                                    }
                                                    mediaPlayerRef = mp
                                                } catch (e: Exception) {
                                                    errorMsg = e.localizedMessage ?: "Unable to initialize video playback."
                                                }
                                            }

                                            override fun onSurfaceTextureSizeChanged(st: SurfaceTexture, w: Int, h: Int) {}
                                            override fun onSurfaceTextureDestroyed(st: SurfaceTexture): Boolean {
                                                try {
                                                    mediaPlayerRef?.stop()
                                                    mediaPlayerRef?.release()
                                                } catch (_: Exception) {
                                                }
                                                try {
                                                    surfaceRef?.release()
                                                } catch (_: Exception) {
                                                }
                                                try {
                                                    fileStreamRef?.close()
                                                } catch (_: Exception) {
                                                }
                                                mediaPlayerRef = null
                                                surfaceRef = null
                                                fileStreamRef = null
                                                return true
                                            }

                                            override fun onSurfaceTextureUpdated(st: SurfaceTexture) {}
                                        }
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(videoAspectRatio)
                            )

                            if (!isPrepared) {
                                CircularProgressIndicator(color = Color.White)
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        Slider(
                            value = progress,
                            onValueChange = { fraction ->
                                progress = fraction
                                val targetMs = (fraction * durationMs).toInt()
                                positionMs = targetMs
                                try {
                                    if (isPrepared) {
                                        mediaPlayerRef?.seekTo(targetMs)
                                    }
                                } catch (_: Exception) {
                                }
                            }
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${MediaStorageHelper.formatDuration(positionMs / 1000L)} / ${MediaStorageHelper.formatDuration(durationMs / 1000L)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.85f)
                            )
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                IconButton(
                                    onClick = {
                                        val mp = mediaPlayerRef
                                        if (mp != null && isPrepared) {
                                            isMuted = !isMuted
                                            val vol = if (isMuted) 0f else 1f
                                            mp.setVolume(vol, vol)
                                        }
                                    }
                                ) {
                                    Icon(
                                        imageVector = if (isMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                                        contentDescription = if (isMuted) "Unmute" else "Mute",
                                        tint = Color.White
                                    )
                                }
                                FilledTonalButton(
                                    onClick = {
                                        val mp = mediaPlayerRef
                                        if (mp != null && isPrepared) {
                                            if (mp.isPlaying) {
                                                mp.pause()
                                                isPlaying = false
                                            } else {
                                                if (isCompleted) {
                                                    mp.seekTo(0)
                                                    isCompleted = false
                                                }
                                                mp.start()
                                                isPlaying = true
                                            }
                                        }
                                    }
                                ) {
                                    Icon(
                                        imageVector = when {
                                            isCompleted -> Icons.Default.Replay
                                            isPlaying -> Icons.Default.Pause
                                            else -> Icons.Default.PlayArrow
                                        },
                                        contentDescription = if (isPlaying) "Pause video" else "Play video"
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        when {
                                            isCompleted -> "Replay"
                                            isPlaying -> "Pause"
                                            else -> "Play"
                                        }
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
