package dev.herbert.gamez

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.material3.Typography
import androidx.compose.material3.Shapes
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * GameZ Material 3 Theme — tonal dark palette with orange primary, cyan secondary, green tertiary.
 * Matches DESIGN.md exactly.
 */
object GameZColors {

    /** Dark color scheme — exact palette from DESIGN.md */
    val darkScheme = darkColorScheme(
        // Primary — orange for boost actions
        primary = Color(0xFFFF6B1A),
        onPrimary = Color.White,
        primaryContainer = Color(0xFFFF8A4B),
        onPrimaryContainer = Color(0xFF2A1200),

        // Secondary — cyan for live status/data
        secondary = Color(0xFF37C8D9),
        onSecondary = Color(0xFF06222A),
        secondaryContainer = Color(0xFF1A4D52),
        onSecondaryContainer = Color(0xFFA6EEF8),

        // Tertiary — muted green for success/granted
        tertiary = Color(0xFFA8D08D),
        onTertiary = Color(0xFF0D2004),
        tertiaryContainer = Color(0xFF2E4825),
        onTertiaryContainer = Color(0xFFCDECC2),

        // Error
        error = Color(0xFFFFB4AB),
        onError = Color(0xFF690005),
        errorContainer = Color(0xFF93000A),
        onErrorContainer = Color(0xFFFFDAD6),

        // Background & surfaces
        background = Color(0xFF101418),
        onBackground = Color(0xFFF2EFE6),

        surface = Color(0xFF1B222B),
        onSurface = Color(0xFFF2EFE6),

        surfaceVariant = Color(0xFF232D3A),
        onSurfaceVariant = Color(0xFFB8B3A8),

        outline = Color(0xFF3E4A59),
        outlineVariant = Color(0xFF2E3A48),

        // Scrim
        scrim = Color.Black,

        // Inverse
        inverseSurface = Color(0xFFF2EFE6),
        inverseOnSurface = Color(0xFF101418),
        inversePrimary = Color(0xFFFF6B1A),
    )

    /** Minimal light scheme — inverted bg/surface for system light theme fallback */
    val lightScheme = lightColorScheme(
        primary = Color(0xFFE65100),
        onPrimary = Color.White,
        primaryContainer = Color(0xFFFF8A4B),
        onPrimaryContainer = Color(0xFF2A1200),

        secondary = Color(0xFF006A71),
        onSecondary = Color.White,
        secondaryContainer = Color(0xFFA6EEF8),
        onSecondaryContainer = Color(0xFF06222A),

        tertiary = Color(0xFF4A7C3E),
        onTertiary = Color.White,
        tertiaryContainer = Color(0xFFCDECC2),
        onTertiaryContainer = Color(0xFF0D2004),

        error = Color(0xFFBA1A1A),
        onError = Color.White,
        errorContainer = Color(0xFFFFDAD6),
        onErrorContainer = Color(0xFF410002),

        background = Color(0xFFF2EFE6),
        onBackground = Color(0xFF101418),

        surface = Color(0xFFF2EFE6),
        onSurface = Color(0xFF101418),

        surfaceVariant = Color(0xFFE8E6DF),
        onSurfaceVariant = Color(0xFF4A4842),

        outline = Color(0xFF8A8881),
        outlineVariant = Color(0xFFD2D0C9),

        scrim = Color.Black,

        inverseSurface = Color(0xFF101418),
        inverseOnSurface = Color(0xFFF2EFE6),
        inversePrimary = Color(0xFFFF8A4B),
    )
}

/** Material 3 Typography scale — Inter for UI, JetBrains Mono for technical data */
object GameZTypography {

    val typography = Typography(
        // Display
        displayLarge = TextStyle(
            fontFamily = FontFamily.Default,
            fontWeight = FontWeight.Black,
            fontSize = 57.sp,
            lineHeight = 64.sp,
            letterSpacing = -0.25.sp,
        ),
        displayMedium = TextStyle(
            fontFamily = FontFamily.Default,
            fontWeight = FontWeight.Bold,
            fontSize = 45.sp,
            lineHeight = 52.sp,
            letterSpacing = 0.sp,
        ),
        displaySmall = TextStyle(
            fontFamily = FontFamily.Default,
            fontWeight = FontWeight.Bold,
            fontSize = 36.sp,
            lineHeight = 44.sp,
            letterSpacing = 0.sp,
        ),

        // Headline
        headlineLarge = TextStyle(
            fontFamily = FontFamily.Default,
            fontWeight = FontWeight.Bold,
            fontSize = 32.sp,
            lineHeight = 40.sp,
            letterSpacing = 0.sp,
        ),
        headlineMedium = TextStyle(
            fontFamily = FontFamily.Default,
            fontWeight = FontWeight.Bold,
            fontSize = 28.sp,
            lineHeight = 36.sp,
            letterSpacing = 0.sp,
        ),
        headlineSmall = TextStyle(
            fontFamily = FontFamily.Default,
            fontWeight = FontWeight.Bold,
            fontSize = 24.sp,
            lineHeight = 32.sp,
            letterSpacing = 0.sp,
        ),

        // Title
        titleLarge = TextStyle(
            fontFamily = FontFamily.Default,
            fontWeight = FontWeight.Bold,
            fontSize = 22.sp,
            lineHeight = 28.sp,
            letterSpacing = 0.sp,
        ),
        titleMedium = TextStyle(
            fontFamily = FontFamily.Default,
            fontWeight = FontWeight.Medium,
            fontSize = 16.sp,
            lineHeight = 24.sp,
            letterSpacing = 0.15.sp,
        ),
        titleSmall = TextStyle(
            fontFamily = FontFamily.Default,
            fontWeight = FontWeight.Medium,
            fontSize = 14.sp,
            lineHeight = 20.sp,
            letterSpacing = 0.1.sp,
        ),

        // Body
        bodyLarge = TextStyle(
            fontFamily = FontFamily.Default,
            fontWeight = FontWeight.Normal,
            fontSize = 16.sp,
            lineHeight = 24.sp,
            letterSpacing = 0.5.sp,
        ),
        bodyMedium = TextStyle(
            fontFamily = FontFamily.Default,
            fontWeight = FontWeight.Normal,
            fontSize = 14.sp,
            lineHeight = 20.sp,
            letterSpacing = 0.25.sp,
        ),
        bodySmall = TextStyle(
            fontFamily = FontFamily.Default,
            fontWeight = FontWeight.Normal,
            fontSize = 12.sp,
            lineHeight = 16.sp,
            letterSpacing = 0.4.sp,
        ),

        // Label
        labelLarge = TextStyle(
            fontFamily = FontFamily.Monospace, // JetBrains Mono for technical data
            fontWeight = FontWeight.Medium,
            fontSize = 14.sp,
            lineHeight = 20.sp,
            letterSpacing = 0.1.sp,
        ),
        labelMedium = TextStyle(
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Medium,
            fontSize = 12.sp,
            lineHeight = 16.sp,
            letterSpacing = 0.5.sp,
        ),
        labelSmall = TextStyle(
            fontFamily = FontFamily.Default,
            fontWeight = FontWeight.Medium,
            fontSize = 11.sp,
            lineHeight = 16.sp,
            letterSpacing = 0.5.sp,
        ),
    )
}

/** Shapes — rounded corners for cards, full pill for nav */
object GameZShapes {
    val shapes = Shapes(
        extraSmall = RoundedCornerShape(4.dp),
        small = RoundedCornerShape(8.dp),       // chips, badges
        medium = RoundedCornerShape(14.dp),     // cards, buttons
        large = RoundedCornerShape(24.dp),      // sheets, dialogs
        extraLarge = RoundedCornerShape(50.dp), // nav pill, full-rounded
    )
}

/** Main theme composable — wraps MaterialTheme with GameZ tokens */
@Composable
fun GameZTheme(
    darkTheme: Boolean = true, // GameZ is dark-only for now
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) GameZColors.darkScheme else GameZColors.lightScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = GameZTypography.typography,
        shapes = GameZShapes.shapes,
        content = content,
    )
}