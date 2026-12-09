package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.annotation.DrawableRes
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

private val Context.wallpaperDataStore: DataStore<Preferences> by preferencesDataStore(name = "chatmi_wallpapers")

enum class WallpaperTarget {
    HOME,
    CHAT
}

enum class WallpaperCategory(val labelEn: String, val labelHi: String) {
    ALL("All", "सभी"),
    PHOTO("Photos", "फ़ोटो"),
    GRADIENT("Gradients", "ग्रेडिएंट"),
    PATTERN("Patterns", "पैटर्न"),
    SOLID("Colors", "रंग")
}

data class WallpaperPreset(
    val id: String,
    val nameEn: String,
    val nameHi: String,
    val category: WallpaperCategory,
    @DrawableRes val drawableRes: Int? = null,
    val colors: List<Long> = emptyList(),
    val patternKey: String = "",
    val isDarkSurface: Boolean = false,
    val recommendedDim: Float = 0.14f
)

data class WallpaperConfig(
    val homeWallpaperId: String = WallpaperCatalog.DEFAULT_HOME_ID,
    val homeDimOpacity: Float = 0.10f,
    val homeCustomPhotoPath: String = "",
    val chatWallpaperId: String = WallpaperCatalog.DEFAULT_CHAT_ID,
    val chatDimOpacity: Float = 0.14f,
    val chatCustomPhotoPath: String = ""
)

object WallpaperCatalog {
    const val THEME_DEFAULT_ID = "solid_theme_default"
    const val CUSTOM_PHOTO_ID = "custom_gallery_photo"
    const val DEFAULT_HOME_ID = "grad_pearl_sky"
    const val DEFAULT_CHAT_ID = "pattern_sage_bubbles"

    val presets: List<WallpaperPreset> = listOf(
        // 5 Curated Scenic & Artistic HD Photos
        WallpaperPreset(
            id = "photo_himalayan_dawn",
            nameEn = "Himalayan Dawn",
            nameHi = "हिमालय भोर",
            category = WallpaperCategory.PHOTO,
            drawableRes = R.drawable.img_wp_himalayan_dawn,
            isDarkSurface = false,
            recommendedDim = 0.16f
        ),
        WallpaperPreset(
            id = "photo_emerald_botanical",
            nameEn = "Emerald Leaves",
            nameHi = "हरित पत्तियाँ",
            category = WallpaperCategory.PHOTO,
            drawableRes = R.drawable.img_wp_emerald_botanical,
            isDarkSurface = true,
            recommendedDim = 0.22f
        ),
        WallpaperPreset(
            id = "photo_ocean_twilight",
            nameEn = "Ocean Twilight",
            nameHi = "सागर संध्या",
            category = WallpaperCategory.PHOTO,
            drawableRes = R.drawable.img_wp_ocean_twilight,
            isDarkSurface = false,
            recommendedDim = 0.16f
        ),
        WallpaperPreset(
            id = "photo_midnight_aurora",
            nameEn = "Midnight Aurora",
            nameHi = "तारों भरी रात",
            category = WallpaperCategory.PHOTO,
            drawableRes = R.drawable.img_wp_midnight_aurora,
            isDarkSurface = true,
            recommendedDim = 0.20f
        ),
        WallpaperPreset(
            id = "photo_silk_sand",
            nameEn = "Silk Dunes",
            nameHi = "सुनहरी रेत",
            category = WallpaperCategory.PHOTO,
            drawableRes = R.drawable.img_wp_silk_sand_gold,
            isDarkSurface = false,
            recommendedDim = 0.14f
        ),

        // 8 Curated Designer Gradients (Light & Luxury Dark)
        WallpaperPreset(
            id = "grad_pearl_sky",
            nameEn = "Pearl Sky",
            nameHi = "मोती आकाश",
            category = WallpaperCategory.GRADIENT,
            colors = listOf(0xFFF3F7FD, 0xFFE3EEFA, 0xFFEAF6F4),
            isDarkSurface = false,
            recommendedDim = 0.0f
        ),
        WallpaperPreset(
            id = "grad_warm_linen",
            nameEn = "Warm Linen",
            nameHi = "गर्म रेशम",
            category = WallpaperCategory.GRADIENT,
            colors = listOf(0xFFFDF8F1, 0xFFF5E9D8, 0xFFEEE2CF),
            isDarkSurface = false,
            recommendedDim = 0.0f
        ),
        WallpaperPreset(
            id = "grad_mint_breeze",
            nameEn = "Mint Breeze",
            nameHi = "मिंट ब्रीज़",
            category = WallpaperCategory.GRADIENT,
            colors = listOf(0xFFECFDF5, 0xFFD4F5E9, 0xFFE0F2FE),
            isDarkSurface = false,
            recommendedDim = 0.0f
        ),
        WallpaperPreset(
            id = "grad_rose_petal",
            nameEn = "Rose Petal",
            nameHi = "गुलाब पंखुड़ी",
            category = WallpaperCategory.GRADIENT,
            colors = listOf(0xFFFFF1F2, 0xFFFCE7F3, 0xFFFEF3E2),
            isDarkSurface = false,
            recommendedDim = 0.0f
        ),
        WallpaperPreset(
            id = "grad_saffron_glow",
            nameEn = "Saffron Glow",
            nameHi = "केसरिया आभा",
            category = WallpaperCategory.GRADIENT,
            colors = listOf(0xFFFFFBEB, 0xFFFEF0D4, 0xFFFFE4D6),
            isDarkSurface = false,
            recommendedDim = 0.0f
        ),
        WallpaperPreset(
            id = "grad_deep_ocean",
            nameEn = "Deep Ocean",
            nameHi = "गहरा सागर",
            category = WallpaperCategory.GRADIENT,
            colors = listOf(0xFF0A192F, 0xFF10374A, 0xFF0C2636),
            isDarkSurface = true,
            recommendedDim = 0.0f
        ),
        WallpaperPreset(
            id = "grad_obsidian_indigo",
            nameEn = "Royal Indigo",
            nameHi = "रॉयल इंडिगो",
            category = WallpaperCategory.GRADIENT,
            colors = listOf(0xFF0B1024, 0xFF1A2652, 0xFF0E1730),
            isDarkSurface = true,
            recommendedDim = 0.0f
        ),
        WallpaperPreset(
            id = "grad_forest_velvet",
            nameEn = "Forest Velvet",
            nameHi = "गहरा वन",
            category = WallpaperCategory.GRADIENT,
            colors = listOf(0xFF0A1D19, 0xFF13362D, 0xFF0B221D),
            isDarkSurface = true,
            recommendedDim = 0.0f
        ),

        // 4 Subtle Artistic Patterns
        WallpaperPreset(
            id = "pattern_sage_bubbles",
            nameEn = "Sage Mist",
            nameHi = "सेज बबल्स",
            category = WallpaperCategory.PATTERN,
            colors = listOf(0xFFEDF6F1, 0xFFE2F1EC),
            patternKey = "BUBBLES",
            isDarkSurface = false,
            recommendedDim = 0.0f
        ),
        WallpaperPreset(
            id = "pattern_warm_geo",
            nameEn = "Ivory Arch",
            nameHi = "आइवरी आर्च",
            category = WallpaperCategory.PATTERN,
            colors = listOf(0xFFFAF5EC, 0xFFF2E8D8),
            patternKey = "ARCHES",
            isDarkSurface = false,
            recommendedDim = 0.0f
        ),
        WallpaperPreset(
            id = "pattern_teal_waves",
            nameEn = "Aqua Waves",
            nameHi = "एक्वा लहरें",
            category = WallpaperCategory.PATTERN,
            colors = listOf(0xFFEAF4FB, 0xFFDDF0F2),
            patternKey = "WAVES",
            isDarkSurface = false,
            recommendedDim = 0.0f
        ),
        WallpaperPreset(
            id = "pattern_starlight_navy",
            nameEn = "Starlight",
            nameHi = "स्टारलाइट",
            category = WallpaperCategory.PATTERN,
            colors = listOf(0xFF0C1428, 0xFF15223E),
            patternKey = "STARS",
            isDarkSurface = true,
            recommendedDim = 0.0f
        ),

        // 6 Clean Designer Solid Colors
        WallpaperPreset(
            id = THEME_DEFAULT_ID,
            nameEn = "Theme Classic",
            nameHi = "डिफ़ॉल्ट थीम",
            category = WallpaperCategory.SOLID,
            colors = emptyList(),
            isDarkSurface = false,
            recommendedDim = 0.0f
        ),
        WallpaperPreset(
            id = "solid_warm_ivory",
            nameEn = "Warm Ivory",
            nameHi = "हल्का क्रीम",
            category = WallpaperCategory.SOLID,
            colors = listOf(0xFFF8F4EC),
            isDarkSurface = false,
            recommendedDim = 0.0f
        ),
        WallpaperPreset(
            id = "solid_mist_sage",
            nameEn = "Soft Sage",
            nameHi = "सॉफ्ट हरा",
            category = WallpaperCategory.SOLID,
            colors = listOf(0xFFEBF4EE),
            isDarkSurface = false,
            recommendedDim = 0.0f
        ),
        WallpaperPreset(
            id = "solid_arctic_blue",
            nameEn = "Arctic Mist",
            nameHi = "हल्का नीला",
            category = WallpaperCategory.SOLID,
            colors = listOf(0xFFECF3FB),
            isDarkSurface = false,
            recommendedDim = 0.0f
        ),
        WallpaperPreset(
            id = "solid_charcoal_slate",
            nameEn = "Charcoal Dark",
            nameHi = "चारकोल डार्क",
            category = WallpaperCategory.SOLID,
            colors = listOf(0xFF131A24),
            isDarkSurface = true,
            recommendedDim = 0.0f
        ),
        WallpaperPreset(
            id = "solid_espresso_noir",
            nameEn = "Warm Noir",
            nameHi = "वॉर्म डार्क",
            category = WallpaperCategory.SOLID,
            colors = listOf(0xFF1C1714),
            isDarkSurface = true,
            recommendedDim = 0.0f
        )
    )

    fun findById(id: String): WallpaperPreset? = presets.firstOrNull { it.id == id }
}

class WallpaperPreferencesStore(private val appContext: Context) {

    private object Keys {
        val HOME_ID = stringPreferencesKey("home_wallpaper_id")
        val HOME_DIM = floatPreferencesKey("home_dim_opacity")
        val HOME_CUSTOM_PATH = stringPreferencesKey("home_custom_photo_path")
        val CHAT_ID = stringPreferencesKey("chat_wallpaper_id")
        val CHAT_DIM = floatPreferencesKey("chat_dim_opacity")
        val CHAT_CUSTOM_PATH = stringPreferencesKey("chat_custom_photo_path")
    }

    val wallpaperConfigFlow: Flow<WallpaperConfig> = appContext.wallpaperDataStore.data
        .catch { emit(androidx.datastore.preferences.core.emptyPreferences()) }
        .map { prefs ->
            WallpaperConfig(
                homeWallpaperId = prefs[Keys.HOME_ID] ?: WallpaperCatalog.DEFAULT_HOME_ID,
                homeDimOpacity = prefs[Keys.HOME_DIM] ?: 0.10f,
                homeCustomPhotoPath = prefs[Keys.HOME_CUSTOM_PATH] ?: "",
                chatWallpaperId = prefs[Keys.CHAT_ID] ?: WallpaperCatalog.DEFAULT_CHAT_ID,
                chatDimOpacity = prefs[Keys.CHAT_DIM] ?: 0.14f,
                chatCustomPhotoPath = prefs[Keys.CHAT_CUSTOM_PATH] ?: ""
            )
        }

    suspend fun selectPreset(target: WallpaperTarget, preset: WallpaperPreset) {
        appContext.wallpaperDataStore.edit { prefs ->
            when (target) {
                WallpaperTarget.HOME -> {
                    prefs[Keys.HOME_ID] = preset.id
                    prefs[Keys.HOME_DIM] = preset.recommendedDim
                }
                WallpaperTarget.CHAT -> {
                    prefs[Keys.CHAT_ID] = preset.id
                    prefs[Keys.CHAT_DIM] = preset.recommendedDim
                }
            }
        }
    }

    suspend fun updateDimOpacity(target: WallpaperTarget, opacity: Float) {
        val clamped = opacity.coerceIn(0f, 0.72f)
        appContext.wallpaperDataStore.edit { prefs ->
            when (target) {
                WallpaperTarget.HOME -> prefs[Keys.HOME_DIM] = clamped
                WallpaperTarget.CHAT -> prefs[Keys.CHAT_DIM] = clamped
            }
        }
    }

    suspend fun applyToBoth(wallpaperId: String, customPhotoPath: String, dimOpacity: Float) {
        val clamped = dimOpacity.coerceIn(0f, 0.72f)
        appContext.wallpaperDataStore.edit { prefs ->
            prefs[Keys.HOME_ID] = wallpaperId
            prefs[Keys.HOME_DIM] = clamped
            prefs[Keys.CHAT_ID] = wallpaperId
            prefs[Keys.CHAT_DIM] = clamped
            if (wallpaperId == WallpaperCatalog.CUSTOM_PHOTO_ID && customPhotoPath.isNotBlank()) {
                prefs[Keys.HOME_CUSTOM_PATH] = customPhotoPath
                prefs[Keys.CHAT_CUSTOM_PATH] = customPhotoPath
            }
        }
    }

    suspend fun resetDefaults() {
        appContext.wallpaperDataStore.edit { prefs ->
            prefs[Keys.HOME_ID] = WallpaperCatalog.DEFAULT_HOME_ID
            prefs[Keys.HOME_DIM] = 0.0f
            prefs[Keys.CHAT_ID] = WallpaperCatalog.DEFAULT_CHAT_ID
            prefs[Keys.CHAT_DIM] = 0.0f
        }
    }

    suspend fun saveCustomPhoto(target: WallpaperTarget, sourceUri: Uri): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val dir = File(appContext.filesDir, "chatmi_wallpapers").apply { mkdirs() }
            val prefix = if (target == WallpaperTarget.HOME) "home_wp_" else "chat_wp_"
            val outFile = File(dir, "${prefix}${System.currentTimeMillis()}.jpg")

            val rawBytes = appContext.contentResolver.openInputStream(sourceUri)?.use { it.readBytes() }
                ?: error("Unable to read selected photo")

            val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, boundsOpts)
            val maxDim = maxOf(boundsOpts.outWidth, boundsOpts.outHeight)
            var sampleSize = 1
            while (maxDim / sampleSize > 1600) {
                sampleSize *= 2
            }

            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val bitmap = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, decodeOpts)
                ?: error("Unsupported image format")

            FileOutputStream(outFile).use { fos ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, 88, fos)
            }
            bitmap.recycle()

            // Remove stale files for this target so internal storage stays tiny
            dir.listFiles()?.forEach { existing ->
                if (existing.name.startsWith(prefix) && existing.absolutePath != outFile.absolutePath) {
                    runCatching { existing.delete() }
                }
            }

            appContext.wallpaperDataStore.edit { prefs ->
                when (target) {
                    WallpaperTarget.HOME -> {
                        prefs[Keys.HOME_ID] = WallpaperCatalog.CUSTOM_PHOTO_ID
                        prefs[Keys.HOME_CUSTOM_PATH] = outFile.absolutePath
                        prefs[Keys.HOME_DIM] = 0.22f
                    }
                    WallpaperTarget.CHAT -> {
                        prefs[Keys.CHAT_ID] = WallpaperCatalog.CUSTOM_PHOTO_ID
                        prefs[Keys.CHAT_CUSTOM_PATH] = outFile.absolutePath
                        prefs[Keys.CHAT_DIM] = 0.24f
                    }
                }
            }

            outFile.absolutePath
        }
    }
}
