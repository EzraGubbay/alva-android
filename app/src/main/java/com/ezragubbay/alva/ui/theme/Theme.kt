package com.ezragubbay.alva.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.ezragubbay.alva.R

/** Background and ink of a callout or term label. */
data class Tint(val fill: Color, val ink: Color)

/** The Folio palette, as in Alva for the desktop. */
data class AlvaColors(
    val dark: Boolean,
    val bg: Color,
    val surface: Color,
    val surface2: Color,
    val rule: Color,
    val rule2: Color,
    val text: Color,
    val text2: Color,
    val muted: Color,
    val accent: Color,
    val accentInk: Color,
    val accentSoft: Color,
    val accentText: Color,
    val mark: Color,
    val theorem: Tint,
    val definition: Tint,
    val claim: Tint,
    val lemma: Tint,
    val proof: Tint,
    val example: Tint,
    val remark: Tint,
    val question: Tint,
) {
    fun tint(kind: String): Tint =
        when (kind) {
            "theorem", "corollary", "proposition" -> theorem
            "definition", "info", "abstract", "summary" -> definition
            "claim", "warning", "caution", "important", "danger", "bug", "failure" -> claim
            "lemma" -> lemma
            "proof", "quote" -> proof
            "example", "tip", "success", "hint" -> example
            "question", "faq", "help" -> question
            else -> remark
        }
}

private fun c(hex: Long) = Color(0xFF000000 or hex)

val LightColors =
    AlvaColors(
        dark = false,
        bg = c(0xf6f1e7), surface = c(0xfbf8f1), surface2 = c(0xefe8da), rule = c(0xddd4c4), rule2 = c(0xeae2d3),
        text = c(0x1f1b16), text2 = c(0x4b443b), muted = c(0x6e665a),
        accent = c(0x6e1e2b), accentInk = c(0xf6f1e7), accentSoft = c(0xf3e3e4), accentText = c(0x6e1e2b),
        mark = c(0xfbe7a2),
        theorem = Tint(c(0xe6d9f5), c(0x5b3a9a)),
        definition = Tint(c(0xd6e4f7), c(0x2a5aa0)),
        claim = Tint(c(0xf9dcc4), c(0xa3530f)),
        lemma = Tint(c(0xe2e8f0), c(0x3f4c5c)),
        proof = Tint(c(0xe8e4dc), c(0x4b443b)),
        example = Tint(c(0xdcebe0), c(0x2b5e3a)),
        remark = Tint(c(0xefe8da), c(0x6e665a)),
        question = Tint(c(0xf6d2e2), c(0xa1245c)),
    )

val DarkColors =
    AlvaColors(
        dark = true,
        bg = c(0x1c1915), surface = c(0x221e19), surface2 = c(0x17140f), rule = c(0x3a342b), rule2 = c(0x2e2923),
        text = c(0xeee7da), text2 = c(0xc9c0b2), muted = c(0x948a7c),
        accent = c(0xe28a93), accentInk = c(0x1c1915), accentSoft = c(0x452028), accentText = c(0xefa3ab),
        mark = c(0x5c4b16),
        theorem = Tint(c(0x3a2a5c), c(0xcdb6f2)),
        definition = Tint(c(0x1f3a5e), c(0xa9c8f2)),
        claim = Tint(c(0x5a3313), c(0xf2bf8f)),
        lemma = Tint(c(0x2b3440), c(0xb8c4d1)),
        proof = Tint(c(0x2e2923), c(0xc9c0b2)),
        example = Tint(c(0x1f3a28), c(0xa9d8b5)),
        remark = Tint(c(0x2e2923), c(0xb3a898)),
        question = Tint(c(0x5a1f42), c(0xf3b5d3)),
    )

val LocalAlvaColors = staticCompositionLocalOf { LightColors }

/** The Source fonts are variable: one file holds every weight, picked by the weight axis. */
@OptIn(ExperimentalTextApi::class)
private fun variable(file: Int, weight: FontWeight, style: FontStyle = FontStyle.Normal) =
    Font(file, weight, style, variationSettings = FontVariation.Settings(FontVariation.weight(weight.weight)))

val Serif =
    FontFamily(
        variable(R.font.source_serif, FontWeight.Normal),
        variable(R.font.source_serif, FontWeight.SemiBold),
        variable(R.font.source_serif, FontWeight.Bold),
        variable(R.font.source_serif_italic, FontWeight.Normal, FontStyle.Italic),
        variable(R.font.source_serif_italic, FontWeight.SemiBold, FontStyle.Italic),
        variable(R.font.source_serif_italic, FontWeight.Bold, FontStyle.Italic),
    )

val Sans =
    FontFamily(
        variable(R.font.source_sans, FontWeight.Normal),
        variable(R.font.source_sans, FontWeight.Medium),
        variable(R.font.source_sans, FontWeight.SemiBold),
        variable(R.font.source_sans, FontWeight.Bold),
        variable(R.font.source_sans_italic, FontWeight.Normal, FontStyle.Italic),
    )

val Mono =
    FontFamily(
        Font(R.font.plex_mono, FontWeight.Normal),
        Font(R.font.plex_mono_semibold, FontWeight.SemiBold),
        Font(R.font.plex_mono_semibold, FontWeight.Bold),
        Font(R.font.plex_mono_italic, FontWeight.Normal, FontStyle.Italic),
    )

private fun typography(): Typography {
    val base = Typography()

    fun TextStyle.sans() = copy(fontFamily = Sans)

    fun TextStyle.serif() = copy(fontFamily = Serif, fontWeight = FontWeight.SemiBold)
    return Typography(
        displayLarge = base.displayLarge.serif(),
        displayMedium = base.displayMedium.serif(),
        displaySmall = base.displaySmall.serif(),
        headlineLarge = base.headlineLarge.serif(),
        headlineMedium = base.headlineMedium.serif(),
        headlineSmall = base.headlineSmall.serif(),
        titleLarge = base.titleLarge.serif(),
        titleMedium = base.titleMedium.sans().copy(fontSize = 17.sp),
        titleSmall = base.titleSmall.sans(),
        bodyLarge = base.bodyLarge.sans(),
        bodyMedium = base.bodyMedium.sans(),
        bodySmall = base.bodySmall.sans(),
        labelLarge = base.labelLarge.sans().copy(fontSize = 15.sp),
        labelMedium = base.labelMedium.sans(),
        labelSmall = base.labelSmall.sans(),
    )
}

@Composable
fun AlvaTheme(dark: Boolean, content: @Composable () -> Unit) {
    val colors = if (dark) DarkColors else LightColors
    val scheme =
        (if (dark) darkColorScheme() else lightColorScheme()).copy(
            primary = colors.accent,
            onPrimary = colors.accentInk,
            primaryContainer = colors.accentSoft,
            onPrimaryContainer = colors.accentText,
            secondary = colors.accent,
            onSecondary = colors.accentInk,
            secondaryContainer = colors.accentSoft,
            onSecondaryContainer = colors.accentText,
            tertiary = colors.accent,
            onTertiary = colors.accentInk,
            tertiaryContainer = colors.accentSoft,
            onTertiaryContainer = colors.accentText,
            background = colors.bg,
            onBackground = colors.text,
            surface = colors.bg,
            onSurface = colors.text,
            surfaceVariant = colors.surface2,
            onSurfaceVariant = colors.text2,
            surfaceTint = colors.accent,
            surfaceContainerLowest = colors.surface,
            surfaceContainerLow = colors.surface,
            surfaceContainer = colors.surface,
            surfaceContainerHigh = colors.surface2,
            surfaceContainerHighest = colors.surface2,
            surfaceBright = colors.surface,
            surfaceDim = colors.surface2,
            outline = colors.muted,
            outlineVariant = colors.rule,
            inverseSurface = colors.text,
            inverseOnSurface = colors.bg,
            inversePrimary = colors.accentSoft,
        )
    CompositionLocalProvider(LocalAlvaColors provides colors) {
        MaterialTheme(colorScheme = scheme, typography = typography(), content = content)
    }
}
