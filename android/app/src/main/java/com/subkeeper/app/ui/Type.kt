package com.subkeeper.app.ui

import android.content.Context
import android.graphics.Typeface
import android.graphics.fonts.FontStyle
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.subkeeper.app.R
import kotlin.math.roundToInt

/**
 * Figures and Latin letters are set in Inter, the open typeface closest to the iPhone's. Chinese comes from the phone's
 * own font, in the same weight.
 */
object Fonts {
    private lateinit var appContext: Context
    private val made = HashMap<Int, FontFamily>()

    fun init(context: Context) { appContext = context.applicationContext }

    fun family(weight: Int, size: Float): FontFamily {
        // Letters are drawn a little differently at large sizes: tighter and with finer details.
        val optical = size.roundToInt().coerceIn(14, 32).let { if (it >= 26) 32 else if (it >= 19) 22 else 16 }
        return made.getOrPut(weight * 100 + optical) {
            if (Build.VERSION.SDK_INT >= 29) runCatching { FontFamily(typeface(weight, optical)) }.getOrElse { variable(weight, optical) }
            else variable(weight, optical)
        }
    }

    /** Built by hand, because a plain font resource would fetch its Chinese characters in regular weight only. */
    @RequiresApi(29)
    private fun typeface(weight: Int, optical: Int): Typeface {
        val font = android.graphics.fonts.Font.Builder(appContext.resources, R.font.inter)
            .setWeight(weight).setFontVariationSettings("'wght' $weight, 'opsz' $optical").build()
        return Typeface.CustomFallbackBuilder(android.graphics.fonts.FontFamily.Builder(font).build())
            .setStyle(FontStyle(weight, FontStyle.FONT_SLANT_UPRIGHT)).setSystemFallback("sans-serif").build()
    }

    private fun FontFamily(typeface: Typeface) = FontFamily(androidx.compose.ui.text.font.Typeface(typeface))

    @OptIn(ExperimentalTextApi::class)
    private fun variable(weight: Int, optical: Int) = FontFamily(
        Font(R.font.inter, FontWeight(weight), variationSettings = FontVariation.Settings(FontVariation.weight(weight), FontVariation.Setting("opsz", optical.toFloat()))),
    )
}

/** The text sizes of iOS. */
object Type {
    private val made = HashMap<String, TextStyle>()

    fun style(size: Float, weight: Int = 400, line: Float = size * 1.3f, tracking: Float = -0.011f, digits: Boolean = false): TextStyle =
        made.getOrPut("$size/$weight/$line/$tracking/$digits") {
            TextStyle(
                fontFamily = Fonts.family(weight, size), fontWeight = FontWeight(weight), fontSize = size.sp, lineHeight = line.sp, letterSpacing = tracking.em,
                fontFeatureSettings = if (digits) "tnum" else null,
                platformStyle = PlatformTextStyle(includeFontPadding = false),
                lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None),
            )
        }

    val pageTitle get() = style(38f, 600, 46f, -0.012f)
    val largeName get() = style(32f, 600, 40f, -0.012f)
    val title get() = style(28f, 600, 35f, -0.01f)
    val title2 get() = style(22f, 600, 28f, -0.01f)
    val title3 get() = style(20f, 600, 25f, -0.01f)
    val headline get() = style(17f, 600, 23f)
    val body get() = style(17f, 400, 22f)
    val bodyMedium get() = style(17f, 500, 22f)
    val callout get() = style(16f, 400, 21f)
    val calloutMedium get() = style(16f, 500, 21f)
    val calloutBold get() = style(16f, 600, 21f)
    val subhead get() = style(15f, 400, 20f)
    val subheadMedium get() = style(15f, 500, 20f)
    val subheadBold get() = style(15f, 600, 20f)
    val footnote get() = style(13f, 400, 18f, -0.004f)
    val footnoteMedium get() = style(13f, 500, 18f, -0.004f)
    val footnoteBold get() = style(13f, 600, 18f, -0.004f)
    val captionMedium get() = style(12f, 500, 16f, 0f)
    val tab get() = style(11f, 600, 14f, 0f)
}

/** Lines up figures in columns. */
val TextStyle.tabular: TextStyle get() = copy(fontFeatureSettings = "tnum")

/** One line unless told otherwise. [shrinksTo] lets long text get smaller before it is cut off. */
@Composable
fun Label(
    text: String, style: TextStyle, modifier: Modifier = Modifier, color: Color = AppTheme.palette.label,
    lines: Int = 1, align: TextAlign? = null, shrinksTo: Float = 1f,
) = Label(AnnotatedString(text), style, modifier, color, lines, align, shrinksTo)

@Composable
fun Label(
    text: AnnotatedString, style: TextStyle, modifier: Modifier = Modifier, color: Color = AppTheme.palette.label,
    lines: Int = 1, align: TextAlign? = null, shrinksTo: Float = 1f,
) {
    BasicText(
        text, if (shrinksTo < 1f) modifier.shrinksToFit(shrinksTo) else modifier, if (align != null) style.copy(textAlign = align) else style,
        overflow = TextOverflow.Ellipsis, softWrap = lines != 1, maxLines = lines,
        color = { color },
    )
}
