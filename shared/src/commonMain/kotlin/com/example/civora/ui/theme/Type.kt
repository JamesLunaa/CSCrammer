package com.example.civora.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.example.civora.resources.Res
import com.example.civora.resources.archivo
import org.jetbrains.compose.resources.Font

/** Archivo (variable font) at normal width, and narrow (wdth 68) for amounts, scores and timers. */
@Immutable
class CivoraFonts(val archivo: FontFamily, val narrow: FontFamily)

// Compose resource fonts load inside composition, so CivoraTheme builds these and provides them.
val LocalCivoraFonts = staticCompositionLocalOf { CivoraFonts(FontFamily.Default, FontFamily.Default) }

@Composable
private fun archivo(weight: Int, width: Float = 100f) = Font(
    resource = Res.font.archivo,
    weight = FontWeight(weight),
    style = FontStyle.Normal,
    variationSettings = FontVariation.Settings(
        FontVariation.weight(weight),
        FontVariation.width(width),
    ),
)

@Composable
internal fun rememberCivoraFonts(): CivoraFonts = CivoraFonts(
    archivo = FontFamily(archivo(400), archivo(500), archivo(600), archivo(700), archivo(800)),
    narrow = FontFamily(archivo(600, 68f), archivo(700, 68f), archivo(800, 68f)),
)

private const val TABULAR = "tnum"

/** Hero score: 64 / 800. */
val HeroNumber: TextStyle
    @Composable @ReadOnlyComposable get() = TextStyle(
        fontFamily = LocalCivoraFonts.current.narrow, fontWeight = FontWeight.ExtraBold,
        fontSize = 64.sp, lineHeight = 68.sp, fontFeatureSettings = TABULAR,
    )

/** Totals: 24 / 700. */
val TotalNumber: TextStyle
    @Composable @ReadOnlyComposable get() = TextStyle(
        fontFamily = LocalCivoraFonts.current.narrow, fontWeight = FontWeight.Bold,
        fontSize = 24.sp, lineHeight = 30.sp, fontFeatureSettings = TABULAR,
    )

internal fun civoraTypography(archivo: FontFamily) = Typography(
    displayLarge = TextStyle(fontFamily = archivo, fontWeight = FontWeight.ExtraBold, fontSize = 48.sp, lineHeight = 52.sp),
    headlineLarge = TextStyle(fontFamily = archivo, fontWeight = FontWeight.Bold, fontSize = 32.sp, lineHeight = 38.sp),
    headlineMedium = TextStyle(fontFamily = archivo, fontWeight = FontWeight.Bold, fontSize = 26.sp, lineHeight = 32.sp),
    titleLarge = TextStyle(fontFamily = archivo, fontWeight = FontWeight.Bold, fontSize = 22.sp, lineHeight = 28.sp),
    titleMedium = TextStyle(fontFamily = archivo, fontWeight = FontWeight.SemiBold, fontSize = 18.sp, lineHeight = 24.sp),
    bodyLarge = TextStyle(fontFamily = archivo, fontWeight = FontWeight.Normal, fontSize = 17.sp, lineHeight = 26.sp),
    bodyMedium = TextStyle(fontFamily = archivo, fontWeight = FontWeight.Normal, fontSize = 15.sp, lineHeight = 22.sp),
    labelLarge = TextStyle(fontFamily = archivo, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, lineHeight = 20.sp),
    labelMedium = TextStyle(fontFamily = archivo, fontWeight = FontWeight.Medium, fontSize = 13.sp, lineHeight = 18.sp),
)
