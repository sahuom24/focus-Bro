package dev.breakmode.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.breakmode.R
import dev.breakmode.session.Wallpaper

internal data class WallpaperStyle(
    val base: Color,
    val primaryGlow: Color,
    val secondaryGlow: Color,
    val accent: Color,
    val ringTrack: Color,
    val subtitle: String,
)

internal fun Wallpaper.style(): WallpaperStyle = when (this) {
    Wallpaper.AMOLED -> WallpaperStyle(
        base = Color(0xFF000000),
        primaryGlow = Color(0xFF080A0E),
        secondaryGlow = Color.Transparent,
        accent = Color(0xFFD6E8FF),
        ringTrack = Color(0x18FFFFFF),
        subtitle = "Zero glow",
    )
    Wallpaper.NIGHT -> WallpaperStyle(
        base = Color(0xFF080B10),
        primaryGlow = Color(0xFF283C58),
        secondaryGlow = Color(0xFF131B28),
        accent = Color(0xFFB6D9FF),
        ringTrack = Color(0x16FFFFFF),
        subtitle = "Cool slate",
    )
    Wallpaper.DUSK -> WallpaperStyle(
        base = Color(0xFF0C0914),
        primaryGlow = Color(0xFF5A2E4D),
        secondaryGlow = Color(0xFF26183D),
        accent = Color(0xFFFFC5A1),
        ringTrack = Color(0x18FFDCC8),
        subtitle = "Warm horizon",
    )
    Wallpaper.FOREST -> WallpaperStyle(
        base = Color(0xFF06100C),
        primaryGlow = Color(0xFF164234),
        secondaryGlow = Color(0xFF0B241D),
        accent = Color(0xFF9BE3C4),
        ringTrack = Color(0x18C8FFE6),
        subtitle = "Deep pine",
    )
    Wallpaper.AURORA -> WallpaperStyle(
        base = Color(0xFF060C14),
        primaryGlow = Color(0xFF13485E),
        secondaryGlow = Color(0xFF2B2054),
        accent = Color(0xFF8CE8FF),
        ringTrack = Color(0x18B8F2FF),
        subtitle = "Arctic light",
    )
}

// Draw once per size. Layered studio light keeps the material available on Android 8+.
internal fun Modifier.studioBackdrop() = wallpaperBackdrop(Wallpaper.NIGHT)

internal fun Modifier.wallpaperBackdrop(wallpaper: Wallpaper) = drawWithCache {
    val palette = wallpaper.style()
    val upperGlow = Brush.radialGradient(
        listOf(palette.primaryGlow, palette.secondaryGlow, Color.Transparent),
        center = Offset(size.width * .88f, size.height * .13f),
        radius = size.width * 1.15f,
    )
    val lowerGlow = if (palette.secondaryGlow != Color.Transparent) {
        Brush.radialGradient(
            listOf(palette.secondaryGlow.copy(alpha = 0.65f), Color.Transparent),
            center = Offset(size.width * .15f, size.height * .85f),
            radius = size.width * 0.95f,
        )
    } else {
        null
    }
    onDrawBehind {
        drawRect(palette.base)
        if (wallpaper != Wallpaper.AMOLED) {
            drawRect(upperGlow)
            if (lowerGlow != null) drawRect(lowerGlow)
        }
    }
}

internal fun Modifier.glass(
    radius: Dp = 24.dp,
    active: Boolean = false,
    accent: Color = Color(0xFFB6D9FF),
): Modifier {
    val shape = RoundedCornerShape(radius)
    val body = Brush.linearGradient(
        listOf(
            if (active) accent.copy(alpha = 0.24f) else Color(0x46526378),
            Color(0x9E141B24),
            Color(0x88242F3E),
        ),
    )
    val edge = Brush.linearGradient(
        listOf(
            if (active) accent.copy(alpha = 0.72f) else Color(0x88DCEBFF),
            Color(0x20566679),
            Color(0x14566679),
            if (active) accent.copy(alpha = 0.45f) else Color(0x558EA5BE),
        ),
    )
    return clip(shape).background(body).border(1.dp, edge, shape)
}

@Composable
internal fun BucketEmblem(bucketId: String?, modifier: Modifier) {
    val asset = when (bucketId) {
        "study" -> R.drawable.emblem_book
        "travel" -> R.drawable.emblem_compass
        else -> R.drawable.emblem_moon
    }
    Image(painterResource(asset), contentDescription = null, modifier = modifier)
}
