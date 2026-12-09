package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import coil.compose.AsyncImage
import com.example.data.WallpaperCatalog
import com.example.data.WallpaperCategory
import com.example.data.WallpaperPreset
import java.io.File
import kotlin.math.PI
import kotlin.math.sin

fun isWallpaperDarkTone(wallpaperId: String, fallbackIsDarkTheme: Boolean): Boolean {
    if (wallpaperId == WallpaperCatalog.THEME_DEFAULT_ID) return fallbackIsDarkTheme
    if (wallpaperId == WallpaperCatalog.CUSTOM_PHOTO_ID) return true
    return WallpaperCatalog.findById(wallpaperId)?.isDarkSurface ?: fallbackIsDarkTheme
}

fun hasRichPhotoOrPatternWallpaper(wallpaperId: String): Boolean {
    if (wallpaperId == WallpaperCatalog.CUSTOM_PHOTO_ID) return true
    val preset = WallpaperCatalog.findById(wallpaperId) ?: return false
    return preset.category == WallpaperCategory.PHOTO || preset.isDarkSurface
}

@Composable
fun WallpaperBackdrop(
    wallpaperId: String,
    customPhotoPath: String,
    dimOpacity: Float,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val preset = remember(wallpaperId) { WallpaperCatalog.findById(wallpaperId) }
    val defaultBg = MaterialTheme.colorScheme.background

    Box(modifier = modifier) {
        WallpaperLayer(
            wallpaperId = wallpaperId,
            preset = preset,
            customPhotoPath = customPhotoPath,
            dimOpacity = dimOpacity,
            defaultBackground = defaultBg,
            modifier = Modifier.matchParentSize()
        )
        content()
    }
}

@Composable
fun WallpaperLayer(
    wallpaperId: String,
    preset: WallpaperPreset?,
    customPhotoPath: String,
    dimOpacity: Float,
    defaultBackground: Color,
    modifier: Modifier = Modifier
) {
    val customFile = remember(customPhotoPath) {
        if (customPhotoPath.isNotBlank()) File(customPhotoPath).takeIf { it.exists() } else null
    }

    Box(modifier = modifier.background(defaultBackground)) {
        when {
            wallpaperId == WallpaperCatalog.CUSTOM_PHOTO_ID && customFile != null -> {
                AsyncImage(
                    model = customFile,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
            preset == null || preset.id == WallpaperCatalog.THEME_DEFAULT_ID -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(defaultBackground)
                )
            }
            preset.category == WallpaperCategory.PHOTO && preset.drawableRes != null -> {
                Image(
                    painter = painterResource(id = preset.drawableRes),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
            preset.category == WallpaperCategory.GRADIENT && preset.colors.size >= 2 -> {
                val gradientColors = remember(preset.id) { preset.colors.map { Color(it) } }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Brush.linearGradient(colors = gradientColors))
                )
            }
            preset.category == WallpaperCategory.SOLID && preset.colors.isNotEmpty() -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(preset.colors.first()))
                )
            }
            preset.category == WallpaperCategory.PATTERN -> {
                PatternWallpaperCanvas(
                    preset = preset,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        // Subtle readability scrim overlay (user-adjustable softness/dimmer)
        if (dimOpacity > 0.005f) {
            val isDark = preset?.isDarkSurface == true || wallpaperId == WallpaperCatalog.CUSTOM_PHOTO_ID
            val scrimColor = if (isDark) {
                Color.Black.copy(alpha = dimOpacity.coerceIn(0f, 0.72f))
            } else {
                Color.White.copy(alpha = (dimOpacity * 0.85f).coerceIn(0f, 0.65f))
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(scrimColor)
            )
        }
    }
}

@Composable
private fun PatternWallpaperCanvas(
    preset: WallpaperPreset,
    modifier: Modifier = Modifier
) {
    val baseColors = remember(preset.id) {
        if (preset.colors.size >= 2) preset.colors.map { Color(it) }
        else listOf(Color(0xFFEDF6F1), Color(0xFFE2F1EC))
    }

    Canvas(modifier = modifier) {
        drawRect(
            brush = Brush.verticalGradient(colors = baseColors),
            size = size
        )
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas

        when (preset.patternKey) {
            "BUBBLES" -> {
                val accent = Color(0xFF0D9488)
                val softCircles = listOf(
                    Triple(0.14f, 0.12f, 0.16f),
                    Triple(0.84f, 0.18f, 0.22f),
                    Triple(0.28f, 0.44f, 0.12f),
                    Triple(0.76f, 0.56f, 0.19f),
                    Triple(0.18f, 0.80f, 0.24f),
                    Triple(0.86f, 0.88f, 0.15f)
                )
                softCircles.forEachIndexed { idx, (fx, fy, fr) ->
                    val r = minOf(w, h) * fr
                    val center = Offset(w * fx, h * fy)
                    drawCircle(
                        color = accent.copy(alpha = if (idx % 2 == 0) 0.06f else 0.045f),
                        radius = r,
                        center = center
                    )
                    drawCircle(
                        color = accent.copy(alpha = 0.09f),
                        radius = r * 0.68f,
                        center = center,
                        style = Stroke(width = 2f)
                    )
                }
            }
            "ARCHES" -> {
                val strokeColor = Color(0xFFB48A5A).copy(alpha = 0.12f)
                val fillColor = Color(0xFFD4A373).copy(alpha = 0.06f)
                val step = (minOf(w, h) * 0.28f).coerceAtLeast(80f)
                var y = 0f
                var row = 0
                while (y < h + step) {
                    var x = if (row % 2 == 0) 0f else -step * 0.5f
                    while (x < w + step) {
                        drawArc(
                            color = fillColor,
                            startAngle = 180f,
                            sweepAngle = 180f,
                            useCenter = true,
                            topLeft = Offset(x, y),
                            size = Size(step, step)
                        )
                        drawArc(
                            color = strokeColor,
                            startAngle = 180f,
                            sweepAngle = 180f,
                            useCenter = false,
                            topLeft = Offset(x, y),
                            size = Size(step, step),
                            style = Stroke(width = 2.2f)
                        )
                        x += step
                    }
                    y += step * 0.55f
                    row++
                }
            }
            "WAVES" -> {
                val waveColor = Color(0xFF0284C7)
                val waveCount = 7
                for (i in 0 until waveCount) {
                    val baseY = h * (0.10f + i * 0.14f)
                    val amp = minOf(w, h) * 0.032f
                    val path = Path().apply {
                        moveTo(0f, baseY)
                        val segments = 32
                        for (s in 1..segments) {
                            val px = w * (s.toFloat() / segments)
                            val angle = (s.toFloat() / segments) * 2.0 * PI + i * 0.85
                            val py = baseY + (sin(angle) * amp).toFloat()
                            lineTo(px, py)
                        }
                    }
                    drawPath(
                        path = path,
                        color = waveColor.copy(alpha = 0.09f - (i % 3) * 0.015f),
                        style = Stroke(width = if (i % 2 == 0) 3f else 2f)
                    )
                }
            }
            "STARS" -> {
                val starColor = Color(0xFF93C5FD)
                val glowColor = Color(0xFF5EEAD4)
                // Soft nebula halos
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(glowColor.copy(alpha = 0.14f), Color.Transparent),
                        center = Offset(w * 0.82f, h * 0.18f),
                        radius = minOf(w, h) * 0.52f
                    ),
                    radius = minOf(w, h) * 0.52f,
                    center = Offset(w * 0.82f, h * 0.18f)
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(starColor.copy(alpha = 0.12f), Color.Transparent),
                        center = Offset(w * 0.18f, h * 0.78f),
                        radius = minOf(w, h) * 0.48f
                    ),
                    radius = minOf(w, h) * 0.48f,
                    center = Offset(w * 0.18f, h * 0.78f)
                )
                // Deterministic delicate constellation stars
                for (i in 0 until 42) {
                    val fx = ((i * 37 + 13) % 97) / 97f
                    val fy = ((i * 53 + 29) % 97) / 97f
                    val r = if (i % 5 == 0) 3.2f else if (i % 2 == 0) 2.1f else 1.4f
                    val alpha = if (i % 5 == 0) 0.52f else 0.28f
                    drawCircle(
                        color = if (i % 7 == 0) glowColor.copy(alpha = alpha) else starColor.copy(alpha = alpha),
                        radius = r,
                        center = Offset(w * fx, h * fy)
                    )
                }
            }
        }
    }
}
