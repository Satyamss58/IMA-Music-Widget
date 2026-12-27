package com.music.spotui.ui.immersive

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.ColorUtils
import com.music.spotui.ui.look.ImmersiveDisplay
import com.music.spotui.ui.look.ImmersiveSans

object Immersive {
    val Page: Color get() = if (app.myspoti.power.EnergySettings.oledBlack) Color.Black
        else com.music.spotui.extensions.ExtensionLook.color(app.myspoti.extensions.UiStyle.BACKGROUND) ?: Color(0xFF0B0D11)
    val PageFill: Color get() =
        if (com.music.spotui.data.preferences.WallpaperPref.active) Color.Transparent else Page
    val PageFade: Color get() =
        if (com.music.spotui.data.preferences.WallpaperPref.active) Page.copy(alpha = 0f) else Page
    val Raised: Color get() = com.music.spotui.extensions.ExtensionLook.color(app.myspoti.extensions.UiStyle.SURFACE) ?: Color(0xFF151921)
    val Separator = Color.White.copy(alpha = 0.09f)
    val Text: Color get() = com.music.spotui.extensions.ExtensionLook.themeColor("text") ?: Color(0xFFF5F6F8)
    val TextSecondary: Color get() = com.music.spotui.extensions.ExtensionLook.themeColor("muted") ?: Color.White.copy(alpha = 0.62f)
    val TextTertiary: Color get() = com.music.spotui.extensions.ExtensionLook.themeColor("muted")?.copy(alpha = 0.65f) ?: Color.White.copy(alpha = 0.40f)
    var trackAccent by mutableStateOf<Color?>(null)

    fun accentFromPalette(colors: List<Color>): Color? {
        val best = colors
            .filter { maxOf(it.red, it.green, it.blue) - minOf(it.red, it.green, it.blue) >= 0.06f }
            .maxByOrNull { maxOf(it.red, it.green, it.blue) - minOf(it.red, it.green, it.blue) }
            ?: return null
        val hsl = FloatArray(3)
        ColorUtils.colorToHSL(best.toArgb(), hsl)
        hsl[1] = (hsl[1] * 1.25f).coerceIn(0.52f, 0.84f)
        hsl[2] = hsl[2].coerceIn(0.56f, 0.68f)
        return Color(ColorUtils.HSLToColor(hsl))
    }

    val Accent: Color get() = com.music.spotui.extensions.ExtensionLook.color(app.myspoti.extensions.UiStyle.ACCENT)
        ?: com.music.spotui.data.api.SupportReminder.run { if (immersiveAccentChosen) immersiveAccent.color else (trackAccent ?: Color(0xFFD97736)) }
    val GlassFill = Color(0xFF171B24).copy(alpha = 0.94f)
    val GlassEdge = Color.White.copy(alpha = 0.10f)
    val Destructive = Color(0xFFE5534B)

    val CoverSmall: Shape = RoundedCornerShape(8.dp)
    val CoverMedium: Shape = RoundedCornerShape(14.dp)
    val CoverLarge: Shape = RoundedCornerShape(18.dp)
    val Card = RoundedCornerShape(18.dp)
    val Button: Shape = RoundedCornerShape(14.dp)

    private class Type(val sans: androidx.compose.ui.text.font.FontFamily, display: androidx.compose.ui.text.font.FontFamily) {
        private val base = TextStyle(fontFamily = sans, color = Text)
        private val shown = TextStyle(fontFamily = display, color = Text)
        val largeTitle = shown.copy(fontSize = 30.sp, lineHeight = 36.sp, fontWeight = FontWeight.Bold)
        val title = shown.copy(fontSize = 21.sp, lineHeight = 26.sp, fontWeight = FontWeight.Bold)
        val headline = shown.copy(fontSize = 19.sp, lineHeight = 24.sp, fontWeight = FontWeight.SemiBold)
        val body = base.copy(fontSize = 15.sp, lineHeight = 20.sp)
        val bodyStrong = body.copy(fontWeight = FontWeight.SemiBold)
        val subhead = base.copy(fontSize = 13.sp, lineHeight = 18.sp, color = TextSecondary)
        val caption = base.copy(fontSize = 12.sp, lineHeight = 16.sp, color = TextSecondary)
        val lyric = shown.copy(fontSize = 30.sp, lineHeight = 36.sp, fontWeight = FontWeight.Bold)
    }
    @Volatile private var type: Type? = null
    private fun type(): Type {
        val sans = ImmersiveSans
        return type?.takeIf { it.sans === sans } ?: Type(sans, ImmersiveDisplay).also { type = it }
    }
    val LargeTitle: TextStyle get() = type().largeTitle
    val Title: TextStyle get() = type().title
    val Headline: TextStyle get() = type().headline
    val Body: TextStyle get() = type().body
    val BodyStrong: TextStyle get() = type().bodyStrong
    val Subhead: TextStyle get() = type().subhead
    val Caption: TextStyle get() = type().caption
    val Lyric: TextStyle get() = type().lyric

    val Gutter = 18.dp
    val RowHeight = 60.dp
    val BottomChrome = 176.dp
}

fun Modifier.glass(shape: Shape = CircleShape): Modifier =
    this.background(Immersive.GlassFill, shape).border(1.dp, Immersive.GlassEdge, shape)
