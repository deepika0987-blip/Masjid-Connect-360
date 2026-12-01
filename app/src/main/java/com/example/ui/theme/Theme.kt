package com.example.ui.theme

import android.view.View
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.localization.AppLanguage
import com.example.localization.LocalAppLanguage
import com.example.localization.LocalAppStrings
import com.example.localization.stringsFor

private val MasjidLightColorScheme = lightColorScheme(
    primary = Emerald800,
    onPrimary = PureWhite,
    primaryContainer = Emerald100,
    onPrimaryContainer = Emerald900,
    secondary = Gold600,
    onSecondary = PureWhite,
    secondaryContainer = Gold100,
    onSecondaryContainer = Emerald900,
    tertiary = Emerald600,
    onTertiary = PureWhite,
    background = Alabaster,
    onBackground = TextPrimaryLight,
    surface = PureWhite,
    onSurface = TextPrimaryLight,
    surfaceVariant = SoftSageSurface,
    onSurfaceVariant = TextSecondaryLight,
    outline = OutlineLight,
    error = StatusRejected,
    onError = PureWhite,
    errorContainer = StatusRejectedBg,
    onErrorContainer = StatusRejected
)

private val MasjidDarkColorScheme = darkColorScheme(
    primary = Emerald600,
    onPrimary = PureWhite,
    primaryContainer = Emerald800,
    onPrimaryContainer = Emerald100,
    secondary = Gold500,
    onSecondary = Emerald900,
    secondaryContainer = DarkSurfaceVariant,
    onSecondaryContainer = Gold300,
    tertiary = Gold300,
    onTertiary = Emerald900,
    background = ObsidianEmerald,
    onBackground = TextPrimaryDark,
    surface = DarkSurface,
    onSurface = TextPrimaryDark,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = TextSecondaryDark,
    outline = OutlineDark,
    error = StatusRejectedBg,
    onError = StatusRejected,
    errorContainer = StatusRejected,
    onErrorContainer = PureWhite
)

private val MasjidShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun MasjidConnectTheme(
    language: AppLanguage = AppLanguage.ENGLISH,
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) MasjidDarkColorScheme else MasjidLightColorScheme
    val layoutDirection = if (language.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr
    val strings = stringsFor(language)
    val view = LocalView.current

    if (!view.isInEditMode) {
        SideEffect {
            val targetDir = if (language.isRtl) View.LAYOUT_DIRECTION_RTL else View.LAYOUT_DIRECTION_LTR
            if (view.layoutDirection != targetDir) {
                view.layoutDirection = targetDir
            }
        }
    }

    CompositionLocalProvider(
        LocalLayoutDirection provides layoutDirection,
        LocalAppLanguage provides language,
        LocalAppStrings provides strings
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = MasjidTypography,
            shapes = MasjidShapes,
            content = content
        )
    }
}
