package org.skepsun.kototoro.desktop.app

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import org.skepsun.kototoro.core.ui.text.LocalUiStrings
import org.skepsun.kototoro.core.ui.theme.*
import java.util.concurrent.TimeUnit

/** The label is resolved per access, so a language switch relabels the buttons without a restart. */
enum class DesktopAppearance {
    SYSTEM, LIGHT, DARK;

    val title: String get() = when (this) {
        SYSTEM -> desktopText("appearance.system")
        LIGHT -> desktopText("appearance.light")
        DARK -> desktopText("appearance.dark")
    }
}

enum class DesktopInterfaceStyle {
    MATERIAL, IOS;

    val title: String get() = when (this) {
        MATERIAL -> desktopText("interfaceStyle.material")
        IOS -> desktopText("interfaceStyle.glass")
    }
}

internal val LocalDesktopInterfaceStyle = staticCompositionLocalOf { DesktopInterfaceStyle.MATERIAL }

internal val LocalDesktopWindowWidth = staticCompositionLocalOf { 0.dp }

/** Material 3 has no `isLight`, and every dark/light branch here wants the chosen appearance, not a luminance guess. */
internal val LocalDesktopDark = staticCompositionLocalOf { false }

internal val Accent: Color @Composable get() = MaterialTheme.colorScheme.primary
internal val Canvas: Color @Composable get() = MaterialTheme.colorScheme.background
internal val Ink: Color @Composable get() = MaterialTheme.colorScheme.onSurface
internal val Muted: Color @Composable get() = MaterialTheme.colorScheme.onSurface.copy(alpha = .7f)

/** Android's `R.color.warning` (#E65100), lifted for dark surfaces so the warn-list tint stays readable. */
internal val Warn: Color @Composable get() = if (LocalDesktopDark.current) Color(0xFFFFB74D) else Color(0xFFE65100)

private const val PersonalizeKey = "HKCU\\Software\\Microsoft\\Windows\\CurrentVersion\\Themes\\Personalize"
private const val AccentKey = "HKCU\\Software\\Microsoft\\Windows\\DWM"

private val RegistryHexValue = Regex("0x([0-9a-fA-F]+)")

/**
 * Reads a REG_DWORD from the registry through `reg query`, because jna-platform is not a desktop dependency.
 * Any failure, timeout or unparseable output yields null, so callers fall back to their defaults.
 */
private fun registryInt(path: String, name: String): Int? = runCatching {
    val process = ProcessBuilder("reg", "query", path, "/v", name)
        .redirectErrorStream(true)
        .start()
    val finished = process.waitFor(3, TimeUnit.SECONDS)
    if (!finished) {
        process.destroyForcibly()
        return@runCatching null
    }
    val output = process.inputStream.bufferedReader().use { it.readText() }
    if (process.exitValue() != 0) return@runCatching null
    RegistryHexValue.find(output)?.groupValues?.get(1)?.toLongOrNull(16)?.toInt()
}.getOrNull()

internal fun resolveDark(mode: DesktopAppearance): Boolean = when (mode) {
    DesktopAppearance.SYSTEM -> registryInt(PersonalizeKey, "AppsUseLightTheme") == 0
    DesktopAppearance.LIGHT -> false
    DesktopAppearance.DARK -> true
}

internal fun systemAccentColor(): Color? {
    val value = registryInt(AccentKey, "AccentColor") ?: return null
    val red = value and 0xFF
    val green = (value shr 8) and 0xFF
    val blue = (value shr 16) and 0xFF
    return Color(0xFF000000.toInt() or (red shl 16) or (green shl 8) or blue)
}

@Composable
internal fun DesktopAppearance.isDark(): Boolean = resolveDark(this)

/** The window frame (DesktopWindowChrome) resolves the scheme outside the theme's own composition. */
@Composable
internal fun desktopColorScheme(dark: Boolean, dynamicColor: Boolean = false): ColorScheme {
    val scheme = if (dark) darkColorScheme(
        primary = Color(0xFFA9C7FF), onPrimary = Color(0xFF003062),
        secondary = Color(0xFF82D3EB), onSecondary = Color(0xFF003441),
        background = Color(0xFF10131B), onBackground = Color(0xFFE8E6EF),
        surface = Color(0xFF242733), onSurface = Color(0xFFE8E6EF),
    ) else lightColorScheme(
        // Android's iOS primary is #007AFF. The darker blue keeps small desktop labels legible on light surfaces.
        primary = Color(0xFF0066D6), onPrimary = Color.White,
        secondary = Color(0xFF007C9E), onSecondary = Color.Black,
        background = Color(0xFFFFF8FF), onBackground = Color(0xFF1C1B20),
        surface = Color(0xFFFCF9FF), onSurface = Color(0xFF1C1B20),
    )
    val accent = if (dynamicColor) systemAccentColor() else null
    return if (accent == null) scheme else scheme.copy(
        primary = accent,
        onPrimary = if (accent.luminance() > .5f) Color.Black else Color.White,
    )
}

/** Shared Android colour scheme, typography and shapes, so desktop screens and core-ui components agree. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun DesktopTheme(appearance: DesktopAppearance = DesktopAppearance.SYSTEM,
    interfaceStyle: DesktopInterfaceStyle = DesktopInterfaceStyle.MATERIAL, content: @Composable () -> Unit) {
    val dark = resolveDark(appearance)
    val colorScheme = desktopColorScheme(dark, dynamicColor = appearance == DesktopAppearance.SYSTEM)
    val typography = kototoroTypography(isExpressiveStyle = true, defaultFontFamily = null)
    val tokens = if (interfaceStyle == DesktopInterfaceStyle.IOS) InterfaceStyleTokens.Ios
        else InterfaceStyleTokens.Material3Expressive
    val shapes = kototoroShapes(tokens)
    val body: @Composable () -> Unit = {
        CompositionLocalProvider(LocalContentColor provides colorScheme.onSurface,
            LocalDesktopDark provides dark,
            LocalDesktopInterfaceStyle provides interfaceStyle, LocalInterfaceStyleTokens provides tokens,
            // The shared components' style switches: the desktop's Material style is Android's Expressive one.
            org.skepsun.kototoro.core.ui.theme.LocalIsIosInterfaceStyle provides
                (interfaceStyle == DesktopInterfaceStyle.IOS),
            org.skepsun.kototoro.core.ui.theme.LocalMaterialExpressiveComponentsEnabled provides
                (interfaceStyle == DesktopInterfaceStyle.MATERIAL),
            // Android's own catalog for the screens both hosts share (see DesktopUiStrings).
            LocalUiStrings provides DesktopUiStrings, content = content)
    }
    // Android's root: the Expressive style renders through the Expressive theme and its springier motion scheme.
    if (interfaceStyle == DesktopInterfaceStyle.MATERIAL) {
        MaterialExpressiveTheme(colorScheme = colorScheme, motionScheme = remember { MotionScheme.expressive() },
            shapes = shapes, typography = typography, content = body)
    } else {
        MaterialTheme(colorScheme = colorScheme, typography = typography, shapes = shapes, content = body)
    }
}

/** A quiet, theme-derived wash like the Android shelf; all content and controls retain stable surface colours. */
@Composable
internal fun desktopCanvasBrush(): Brush = Brush.verticalGradient(listOf(
    MaterialTheme.colorScheme.secondary.copy(alpha = if (LocalDesktopDark.current) .04f else .08f),
    Canvas,
), endY = 420f)

@Composable
internal fun DesktopSearchField(value: String, onValueChange: (String) -> Unit, placeholder: String,
    modifier: Modifier = Modifier, enabled: Boolean = true, tag: String? = null, onCard: Boolean = false) {
    val height = LocalInterfaceStyleTokens.current.topBarButtonSize
    val shape = RoundedCornerShape(percent = 50)
    org.skepsun.kototoro.core.ui.settings.SettingsSearchField(
        query = value, onQueryChange = onValueChange, placeholder = placeholder, enabled = enabled,
        modifier = modifier, height = height,
        inputModifier = if (tag != null) Modifier.testTag(tag) else Modifier,
        surface = { bounds, content ->
            if (onCard) DesktopOutlinedControlSurface(bounds, shape) { content() }
            else DesktopControlSurface(bounds, shape) { content() }
        },
    )
}
