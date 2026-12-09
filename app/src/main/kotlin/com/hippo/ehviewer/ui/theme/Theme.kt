package com.hippo.ehviewer.ui.theme

import android.app.WallpaperManager
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.scrollbar.LocalScrollbarStyle
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.expressiveLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import com.ehviewer.core.ui.component.scrollbarStyle
import com.ehviewer.core.util.isAtLeastOMR1
import com.ehviewer.core.util.isAtLeastS
import com.hippo.ehviewer.Settings
import com.hippo.ehviewer.collectAsState
import com.materialkolor.dynamicColorScheme

fun ColorScheme.amoled(amoled: Boolean) = if (amoled) {
    copy(
        surface = Color.Black,
        onSurface = Color.White,
        background = Color.Black,
        onBackground = Color.White,
    )
} else {
    this
}

@Composable
fun EhTheme(
    useDarkTheme: Boolean,
    allowFestivalBackdrop: Boolean = true,
    content: @Composable () -> Unit,
) {
    val amoled by Settings.blackDarkTheme.collectAsState()
    val festivalSkinMode by Settings.festivalSkinMode.collectAsState()
    val resolvedFestival = androidx.compose.runtime.remember(festivalSkinMode) {
        FestivalCalendar.resolveActiveFestival(festivalSkinMode)
    }
    // 进入阅读器（allowFestivalBackdrop = false）时彻底退出节日皮肤配色，确保漫画底色与工具栏 100% 纯净无干扰
    val activeFestival = if (allowFestivalBackdrop) resolvedFestival else null
    val context = LocalContext.current
    val effectiveDarkTheme = when {
        activeFestival != null && FestivalSkins.specOf(activeFestival).forcesDarkChrome -> true
        else -> useDarkTheme
    }
    val colors = if (activeFestival != null) {
        val spec = FestivalSkins.specOf(activeFestival)
        val base = when {
            spec.forcesDarkChrome -> spec.darkColors
            useDarkTheme -> spec.darkColors.amoled(amoled)
            else -> spec.lightColors
        }
        base.withFestivalBackdrop(allowBackdrop = true, festival = activeFestival)
    } else if (isAtLeastS) {
        if (useDarkTheme) {
            dynamicDarkColorScheme(context).amoled(amoled)
        } else {
            dynamicLightColorScheme(context)
        }
    } else {
        val color = if (isAtLeastOMR1) extractWallPaperPalette() else null
        if (color != null) {
            dynamicColorScheme(
                primary = color.first,
                isDark = useDarkTheme,
                isAmoled = amoled,
                secondary = color.second,
                tertiary = color.third,
            )
        } else {
            if (useDarkTheme) {
                darkColorScheme().amoled(amoled)
            } else {
                expressiveLightColorScheme()
            }
        }
    }

    MaterialTheme(
        colorScheme = colors,
        shapes = if (activeFestival != null) PixelFestivalShapes else MaterialTheme.shapes,
        motionScheme = CustomMotionScheme,
    ) {
        val scrollbarStyle = scrollbarStyle(color = MaterialTheme.colorScheme.primary)
        CompositionLocalProvider(
            LocalActiveFestival provides activeFestival,
            LocalFestivalUseDarkTheme provides effectiveDarkTheme,
            LocalContentColor provides MaterialTheme.colorScheme.onBackground,
            LocalScrollbarStyle provides scrollbarStyle,
            content = content,
        )
    }
}

@Composable
fun Color.scrim() = copy(alpha = if (isSystemInDarkTheme()) 0.5f else 0.9f)

typealias WallPaperPalette = Triple<Color, Color?, Color?>

@Composable
@RequiresApi(Build.VERSION_CODES.O_MR1)
fun extractWallPaperPalette(): WallPaperPalette? {
    val colors = WallpaperManager.getInstance(LocalContext.current)?.getWallpaperColors(WallpaperManager.FLAG_SYSTEM) ?: return null
    val primary = colors.primaryColor.toArgb().let { Color(it) }
    val secondary = colors.secondaryColor?.toArgb()?.let { Color(it) }
    val tertiary = colors.tertiaryColor?.toArgb()?.let { Color(it) }
    return WallPaperPalette(primary, secondary, tertiary)
}

// https://issuetracker.google.com/363892346
object CustomMotionScheme : MotionScheme by MotionScheme.expressive() {
    override fun <T> defaultSpatialSpec() = defaultEffectsSpec<T>()
}
