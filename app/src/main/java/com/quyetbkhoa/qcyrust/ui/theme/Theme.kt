package com.quyetbkhoa.qcyrust.ui.theme

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.quyetbkhoa.qcyrust.core.AppThemeMode

@Immutable
data class FlatColors(
    val background: Color,
    val surface: Color,
    val surfaceMuted: Color,
    val border: Color,
    val borderStrong: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val accent: Color,
    val accentSurface: Color,
    val onAccent: Color,
    val positive: Color,
    val warning: Color,
    val danger: Color,
    val isDark: Boolean,
)

private val LightFlatColors = FlatColors(
    background = Color(0xFFF5F7FA),
    surface = Color(0xFFFFFFFF),
    surfaceMuted = Color(0xFFEDF1F5),
    border = Color(0xFFE1E6EE),
    borderStrong = Color(0xFFCBD4E1),
    textPrimary = Color(0xFF101828),
    textSecondary = Color(0xFF5A677A),
    accent = Color(0xFF00897B),
    accentSurface = Color(0xFFE0F4F1),
    onAccent = Color(0xFFFFFFFF),
    positive = Color(0xFF16A34A),
    warning = Color(0xFFD97706),
    danger = Color(0xFFDC2626),
    isDark = false,
)

private val DarkFlatColors = FlatColors(
    background = Color(0xFF0D1015),
    surface = Color(0xFF151A22),
    surfaceMuted = Color(0xFF1D2430),
    border = Color(0xFF262F3D),
    borderStrong = Color(0xFF364255),
    textPrimary = Color(0xFFF2F5F9),
    textSecondary = Color(0xFF93A1B5),
    accent = Color(0xFF00C8B5),
    accentSurface = Color(0xFF0D2E2C),
    onAccent = Color(0xFF061614),
    positive = Color(0xFF22C55E),
    warning = Color(0xFFF59E0B),
    danger = Color(0xFFEF4444),
    isDark = true,
)

val LocalFlatColors = staticCompositionLocalOf { DarkFlatColors }

object FlatTheme {
    val colors: FlatColors
        @Composable
        get() = LocalFlatColors.current
}

@Composable
fun QcyRustTheme(
    themeMode: AppThemeMode,
    content: @Composable () -> Unit,
) {
    val useDark = when (themeMode) {
        AppThemeMode.SYSTEM -> isSystemInDarkTheme()
        AppThemeMode.LIGHT -> false
        AppThemeMode.DARK -> true
    }
    val flat = if (useDark) DarkFlatColors else LightFlatColors
    val m3 = if (useDark) {
        darkColorScheme(
            primary = flat.accent,
            onPrimary = flat.onAccent,
            background = flat.background,
            onBackground = flat.textPrimary,
            surface = flat.surface,
            onSurface = flat.textPrimary,
            surfaceVariant = flat.surfaceMuted,
            onSurfaceVariant = flat.textSecondary,
            outline = flat.border,
            error = flat.danger,
        )
    } else {
        lightColorScheme(
            primary = flat.accent,
            onPrimary = flat.onAccent,
            background = flat.background,
            onBackground = flat.textPrimary,
            surface = flat.surface,
            onSurface = flat.textPrimary,
            surfaceVariant = flat.surfaceMuted,
            onSurfaceVariant = flat.textSecondary,
            outline = flat.border,
            error = flat.danger,
        )
    }

    CompositionLocalProvider(LocalFlatColors provides flat) {
        MaterialTheme(
            colorScheme = m3,
            content = content,
        )
    }
}

@Composable
fun FlatCard(
    modifier: Modifier = Modifier,
    radius: Dp = 14.dp,
    backgroundColor: Color = FlatTheme.colors.surface,
    borderColor: Color = FlatTheme.colors.border,
    padding: Dp = 16.dp,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = RoundedCornerShape(radius)
    val base = modifier
        .clip(shape)
        .background(backgroundColor)
        .border(BorderStroke(1.dp, borderColor), shape)
        .let { if (onClick != null) it.clickable(onClick = onClick) else it }
        .padding(padding)
    Column(modifier = base, content = content)
}

@Composable
fun FlatSectionLabel(
    text: String,
    modifier: Modifier = Modifier,
) {
    Text(
        text = text.uppercase(),
        color = FlatTheme.colors.textSecondary,
        fontSize = 11.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 1.1.sp,
        modifier = modifier.padding(horizontal = 2.dp),
    )
}

@Composable
fun FlatSegmentedBar(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = FlatTheme.colors
    val outerShape = RoundedCornerShape(12.dp)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(outerShape)
            .background(colors.surfaceMuted)
            .border(1.dp, colors.border, outerShape)
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        options.forEachIndexed { idx, label ->
            val selected = idx == selectedIndex
            val itemShape = RoundedCornerShape(9.dp)
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(itemShape)
                    .background(if (selected) colors.accent else Color.Transparent)
                    .clickable { onSelect(idx) }
                    .padding(vertical = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = label,
                    color = if (selected) colors.onAccent else colors.textSecondary,
                    fontSize = 13.sp,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
fun FlatBadge(
    text: String,
    color: Color = FlatTheme.colors.accent,
    backgroundColor: Color = FlatTheme.colors.accentSurface,
) {
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = backgroundColor,
    ) {
        Text(
            text = text,
            color = color,
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
        )
    }
}
