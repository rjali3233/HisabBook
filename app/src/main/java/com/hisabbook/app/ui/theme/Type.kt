package com.hisabbook.app.ui.theme

import android.content.res.AssetManager
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.sp

/**
 * FONTS
 *
 *  - English: Inter, loaded from assets/fonts/inter_{regular,medium,bold}.ttf (already bundled; the PDF renderer uses
 *    the same files). There is no SemiBold file, so SemiBold requests resolve to the nearest bundled weight.
 *  - Urdu: Noto Nastaliq Urdu (OFL) is expected at assets/fonts/urdu_regular.ttf (+ optional urdu_bold.ttf), the same
 *    place the PDF renderer looks. THE FILE IS NOT IN THE REPOSITORY. While it is missing, Urdu screens keep Inter
 *    for Latin text and let Android's system Arabic-script font draw the Urdu letters. Nothing crashes either way.
 *
 * Nastaliq is a very tall script: its ascenders and descenders need a line height of about 2 x the font size or they
 * are clipped by neighbouring lines. So with the Nastaliq file present Urdu text gets 2.0 x, with the system fallback
 * 1.6 x. Figures (amounts, balances) are Latin digits and always keep the compact Latin metrics.
 */
@Immutable
class HisabFonts(
    val latin: FontFamily,
    val urdu: FontFamily?,
) {
    val nastaliqBundled: Boolean get() = urdu != null
}

private fun AssetManager.hasFont(name: String): Boolean =
    runCatching { list("fonts")?.contains(name) == true }.getOrDefault(false)

fun loadHisabFonts(assets: AssetManager): HisabFonts {
    val latin = if (assets.hasFont("inter_regular.ttf")) {
        FontFamily(
            Font("fonts/inter_regular.ttf", assets, FontWeight.Normal),
            Font("fonts/inter_medium.ttf", assets, FontWeight.Medium),
            Font("fonts/inter_bold.ttf", assets, FontWeight.Bold)
        )
    } else FontFamily.Default

    val urdu = if (assets.hasFont("urdu_regular.ttf")) {
        val fonts = buildList<Font> {
            add(Font("fonts/urdu_regular.ttf", assets, FontWeight.Normal))
            if (assets.hasFont("urdu_bold.ttf")) add(Font("fonts/urdu_bold.ttf", assets, FontWeight.Bold))
        }
        FontFamily(fonts)
    } else null
    return HisabFonts(latin = latin, urdu = urdu)
}

/** Tabular figures so money columns do not shift. */
private const val TABULAR = "tnum"

/**
 * One complete set of text styles for a language. [lineHeightFactor] is null for Latin (the designed line heights are
 * used) and a multiple of the font size for Urdu.
 */
@Immutable
class HisabTypeScale(
    private val textFamily: FontFamily,
    private val latinFamily: FontFamily,
    private val lineHeightFactor: Float?
) {
    private fun text(weight: FontWeight, size: Int, latinLineHeight: Int) = TextStyle(
        fontFamily = textFamily,
        fontWeight = weight,
        fontSize = size.sp,
        lineHeight = if (lineHeightFactor == null) latinLineHeight.sp else (size * lineHeightFactor).sp,
        // Trim.None keeps the extra space above and below the first and last line, so tall Urdu glyphs are not cut.
        lineHeightStyle = if (lineHeightFactor == null) null
        else LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None)
    )

    /** Figures: Latin digits, compact metrics in every language. */
    private fun figures(weight: FontWeight, size: Int, lineHeight: Int) = TextStyle(
        fontFamily = latinFamily,
        fontWeight = weight,
        fontSize = size.sp,
        lineHeight = lineHeight.sp,
        fontFeatureSettings = TABULAR
    )

    val dashboardBalance = figures(FontWeight.Bold, 32, 40)
    val screenTitle = text(FontWeight.SemiBold, 25, 32)
    val sectionHeading = text(FontWeight.SemiBold, 18, 26)
    val body = text(FontWeight.Normal, 15, 22)
    val supporting = text(FontWeight.Normal, 13, 18)
    val metadata = text(FontWeight.Normal, 12, 16)
    /** Use for any currency or quantity figure. */
    val money = figures(FontWeight.Medium, 15, 22)

    /** Material components (text fields, dialogs, buttons) read their text from this. */
    fun materialTypography() = Typography(
        displayLarge = dashboardBalance, displayMedium = dashboardBalance, displaySmall = dashboardBalance,
        headlineLarge = screenTitle, headlineMedium = screenTitle, headlineSmall = sectionHeading,
        titleLarge = sectionHeading,
        titleMedium = body.copy(fontWeight = FontWeight.Medium),
        titleSmall = supporting.copy(fontWeight = FontWeight.Medium),
        bodyLarge = body, bodyMedium = body, bodySmall = supporting,
        labelLarge = body.copy(fontWeight = FontWeight.Medium),
        labelMedium = supporting,
        labelSmall = metadata
    )

    companion object {
        fun latin(fonts: HisabFonts) = HisabTypeScale(fonts.latin, fonts.latin, null)

        fun urdu(fonts: HisabFonts) =
            if (fonts.urdu != null) HisabTypeScale(fonts.urdu, fonts.latin, 2.0f)
            else HisabTypeScale(fonts.latin, fonts.latin, 1.6f)
    }
}

val LocalHisabTypeScale = staticCompositionLocalOf { HisabTypeScale(FontFamily.Default, FontFamily.Default, null) }

/**
 * Text styles. Same call syntax as before (`HisabText.body`), but each read now follows the language chosen in
 * [HisabBookTheme]: family and, for Urdu, line height. Reads are only possible inside composition.
 */
object HisabText {
    val dashboardBalance: TextStyle @Composable @ReadOnlyComposable get() = LocalHisabTypeScale.current.dashboardBalance
    val screenTitle: TextStyle @Composable @ReadOnlyComposable get() = LocalHisabTypeScale.current.screenTitle
    val sectionHeading: TextStyle @Composable @ReadOnlyComposable get() = LocalHisabTypeScale.current.sectionHeading
    val body: TextStyle @Composable @ReadOnlyComposable get() = LocalHisabTypeScale.current.body
    val supporting: TextStyle @Composable @ReadOnlyComposable get() = LocalHisabTypeScale.current.supporting
    val metadata: TextStyle @Composable @ReadOnlyComposable get() = LocalHisabTypeScale.current.metadata
    val money: TextStyle @Composable @ReadOnlyComposable get() = LocalHisabTypeScale.current.money
}
