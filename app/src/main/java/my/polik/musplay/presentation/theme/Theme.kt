package my.polik.musplay.presentation.theme

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.wear.compose.material3.ColorScheme
import androidx.wear.compose.material3.MaterialTheme

/**
 * Key colors — from the logo: accent #FFA506 (orange), everything else is
 * near-black neutrals, so the liquid background shows through and doesn't
 * compete with the content.
 *
 * Roles (exhaustive list, so the palette doesn't sprawl):
 *  - primary / onPrimary        — the main accent: play/pause, active toggles,
 *                                 key CTAs (orange, black text/icons);
 *  - surfaceContainer           — neutral list buttons (artists, menu items)
 *                                 over the liquid background;
 *  - secondaryContainer         — secondary actions (a second neutral tier,
 *                                 slightly lighter);
 *  - background / onBackground  — black + white text;
 *  - onSurfaceVariant           — muted captions (artist, time).
 */
private val MusplayColors = ColorScheme(
    primary = Color(0xFFFFA506),
    primaryDim = Color(0xFFC98204),
    primaryContainer = Color(0xFF4A3000),
    onPrimary = Color(0xFF000000),
    onPrimaryContainer = Color(0xFFFFD699),
    secondary = Color(0xFFE0E0E0),
    secondaryDim = Color(0xFFB0B0B0),
    secondaryContainer = Color(0xFF2A2A2D),
    onSecondary = Color(0xFF000000),
    onSecondaryContainer = Color(0xFFE6E6E6),
    tertiary = Color(0xFFFFC766),
    tertiaryDim = Color(0xFFCC9F52),
    tertiaryContainer = Color(0xFF3A2A10),
    onTertiary = Color(0xFF000000),
    onTertiaryContainer = Color(0xFFFFE2B3),
    surfaceContainerLow = Color(0xFF141416),
    surfaceContainer = Color(0xFF1C1C1F),
    surfaceContainerHigh = Color(0xFF26262A),
    onSurface = Color(0xFFF2F2F2),
    onSurfaceVariant = Color(0xFFB8B8BC),
    background = Color(0xFF000000),
    onBackground = Color(0xFFF2F2F2),
    outline = Color(0xFF4A4A4F),
    outlineVariant = Color(0xFF2E2E32),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6)
)

@Composable
fun MusplayTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = MusplayColors,
        content = content
    )
}
