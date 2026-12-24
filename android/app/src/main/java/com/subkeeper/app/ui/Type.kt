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

    fun style(size: Float, weight: Int = 400, line: Float = size * 1.3f, tracking: Float = -0.005f, digits: Boolean = false): TextStyle =
        made.getOrPut("$size/$weight/$line/$tracking/$digits") {
            TextStyle(
                fontFamily = Fonts.family(weight, size), fontWeight = FontWeight(weight), fontSize = size.sp, lineHeight = line.sp, letterSpacing = tracking.em,
                fontFeatureSettings = if (digits) "tnum" else null,
                platformStyle = PlatformTextStyle(includeFontPadding = false),
                lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None),
            )
        }

    val pageTitle by lazy { style(38f, 600, 46f, -0.004f) }
    val largeName by lazy { style(32f, 600, 40f, -0.004f) }
    val title by lazy { style(28f, 600, 35f, 0f) }
    val title2 by lazy { style(22f, 600, 28f, -0.004f) }
    val title3 by lazy { style(20f, 600, 25f, -0.004f) }
    val headline by lazy { style(17f, 600, 23f) }
    val body by lazy { style(17f, 400, 22f) }
    val bodyMedium by lazy { style(17f, 500, 22f) }
    val callout by lazy { style(16f, 400, 21f) }
    val calloutMedium by lazy { style(16f, 500, 21f) }
    val calloutBold by lazy { style(16f, 600, 21f) }
    val subhead by lazy { style(15f, 400, 20f) }
    val subheadMedium by lazy { style(15f, 500, 20f) }
    val subheadBold by lazy { style(15f, 600, 20f) }
    val footnote by lazy { style(13f, 400, 18f, 0f) }
    val footnoteMedium by lazy { style(13f, 500, 18f, 0f) }
    val footnoteBold by lazy { style(13f, 600, 18f, 0f) }
    val captionMedium by lazy { style(12f, 500, 16f, 0f) }
    val tab by lazy { style(11f, 600, 14f, 0f) }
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
