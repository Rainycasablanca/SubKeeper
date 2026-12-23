package com.subkeeper.app.ui

import android.content.Context
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DirectionsRun
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.subkeeper.app.util.DateText
import com.subkeeper.app.util.colorFromHex
import java.time.LocalDate

object Artwork {
    private val cache = LruCache<String, ImageBitmap>(160)
    private val missing = HashSet<String>()

    fun load(context: Context, path: String): ImageBitmap? {
        cache.get(path)?.let { return it }
        if (path in missing) return null
        val bitmap = runCatching { context.assets.open(path).use { BitmapFactory.decodeStream(it) } }.getOrNull()
        return if (bitmap == null) { missing += path; null } else bitmap.asImageBitmap().also { cache.put(path, it) }
    }

    fun cardPath(icon: String) = if (icon.startsWith("card:")) "cards/${icon.removePrefix("card:")}.png" else null
    fun logoPath(icon: String) = if (icon.startsWith("logo:")) "logos/${icon.removePrefix("logo:")}.png" else null
}

/** Material stand-ins for the SF Symbols the iOS app uses. */
fun symbolVector(name: String): ImageVector? = when (name) {
    "creditcard.fill" -> Icons.Filled.CreditCard
    "play.rectangle.fill" -> Icons.Filled.SmartDisplay
    "tv.fill" -> Icons.Filled.Tv
    "film.fill" -> Icons.Filled.Movie
    "music.note" -> Icons.Filled.MusicNote
    "headphones" -> Icons.Filled.Headphones
    "sparkles" -> Icons.Filled.AutoAwesome
    "brain.head.profile" -> Icons.Filled.Psychology
    "cpu.fill" -> Icons.Filled.Memory
    "terminal.fill" -> Icons.Filled.Terminal
    "chevron.left.forwardslash.chevron.right" -> Icons.Filled.Code
    "paintbrush.pointed.fill" -> Icons.Filled.Brush
    "icloud.fill" -> Icons.Filled.Cloud
    "externaldrive.fill" -> Icons.Filled.Storage
    "lock.shield.fill" -> Icons.Filled.Security
    "key.fill" -> Icons.Filled.Key
    "gamecontroller.fill" -> Icons.Filled.SportsEsports
    "trophy.fill" -> Icons.Filled.EmojiEvents
    "book.fill" -> Icons.AutoMirrored.Filled.MenuBook
    "newspaper.fill" -> Icons.Filled.Newspaper
    "graduationcap.fill" -> Icons.Filled.School
    "character.book.closed.fill" -> Icons.Filled.Translate
    "heart.fill" -> Icons.Filled.Favorite
    "figure.run" -> Icons.AutoMirrored.Filled.DirectionsRun
    "dumbbell.fill" -> Icons.Filled.FitnessCenter
    "leaf.fill" -> Icons.Filled.Eco
    "cart.fill" -> Icons.Filled.ShoppingCart
    "bag.fill" -> Icons.Filled.ShoppingBag
    "car.fill" -> Icons.Filled.DirectionsCar
    "fork.knife" -> Icons.Filled.Restaurant
    "house.fill" -> Icons.Filled.Home
    "bolt.fill" -> Icons.Filled.Bolt
    "wifi" -> Icons.Filled.Wifi
    "phone.fill" -> Icons.Filled.Phone
    "envelope.fill" -> Icons.Filled.Email
    "camera.fill" -> Icons.Filled.PhotoCamera
    "photo.fill" -> Icons.Filled.Photo
    "globe" -> Icons.Filled.Public
    "airplane" -> Icons.Filled.Flight
    "pawprint.fill" -> Icons.Filled.Pets
    "gift.fill" -> Icons.Filled.CardGiftcard
    "star.fill" -> Icons.Filled.Star
    "briefcase.fill" -> Icons.Filled.Work
    "antenna.radiowaves.left.and.right" -> Icons.Filled.CellTower
    "shield.lefthalf.filled" -> Icons.Filled.Shield
    "square.grid.2x2.fill" -> Icons.Filled.GridView
    else -> null
}

fun isSymbol(icon: String) = !icon.startsWith("logo:") && !icon.startsWith("card:") && icon.length > 2 && symbolVector(icon) != null

private val grayscale = ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) })

/** Rounded app-icon tile showing a card face, a brand logo, a symbol or a short monogram. */
@Composable
fun IconTile(icon: String, colorHex: String, size: Dp = 44.dp, desaturate: Boolean = false, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val color = colorFromHex(colorHex)
    val filter = if (desaturate) grayscale else null
    val card = remember(icon) { Artwork.cardPath(icon)?.let { Artwork.load(context, it) } }
    if (card != null) {
        // Cards are a bit wider than the square tile but centered on the same point,
        // so in lists they line up with the app icons above and below.
        val aspect = card.width.toFloat() / maxOf(card.height, 1)
        val w = if (aspect < 1) size * 1.05f * aspect else size * 1.3f
        val h = w / aspect
        Box(modifier.size(size), contentAlignment = Alignment.Center) {
            Image(
                card, null, colorFilter = filter, contentScale = ContentScale.Fit,
                modifier = Modifier.size(w, h)
                    .shadow(size * 0.1f, RoundedCornerShape(minOf(w, h) * 0.08f), ambientColor = Color.Black.copy(0.3f))
                    .clip(RoundedCornerShape(minOf(w, h) * 0.08f)),
            )
        }
        return
    }
    val shape = RoundedCornerShape(size * 0.28f)
    val logo = remember(icon) { Artwork.logoPath(icon)?.let { Artwork.load(context, it) } }
    Box(
        modifier.size(size)
            .shadow(size * 0.12f, shape, ambientColor = color, spotColor = color.copy(0.5f))
            .clip(shape)
            .background(if (logo != null) Color.Transparent else color),
        contentAlignment = Alignment.Center,
    ) {
        if (logo != null) {
            Image(logo, null, colorFilter = filter, contentScale = ContentScale.Crop, modifier = Modifier.size(size))
        } else {
            Box(Modifier.size(size).background(Brush.verticalGradient(listOf(Color.White.copy(0.28f), Color.Transparent))))
            val vector = symbolVector(icon)
            if (vector != null && icon.length > 2) {
                Icon(vector, null, tint = Color.White, modifier = Modifier.size(size * 0.5f))
            } else {
                val text = icon.take(2)
                Text(
                    text, color = Color.White, fontWeight = FontWeight.Black, maxLines = 1,
                    fontSize = (size.value * if (text.length > 1) 0.36f else 0.5f).sp,
                )
            }
        }
    }
}

@Composable
fun SymbolIcon(name: String, tint: Color, size: Dp = 18.dp) {
    Icon(symbolVector(name) ?: Icons.Filled.Circle, null, tint = tint, modifier = Modifier.size(size))
}

@Composable
fun CardBox(
    modifier: Modifier = Modifier,
    padding: PaddingValues = PaddingValues(16.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(AppTheme.palette.card).padding(padding),
        content = content,
    )
}

@Composable
fun SectionHeader(title: String, subtitle: String? = null, trailing: @Composable RowScope.() -> Unit = {}) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.Bottom) {
        Text(title, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = AppTheme.palette.label)
        if (subtitle != null) {
            Spacer(Modifier.width(8.dp))
            Text(subtitle, fontSize = 15.sp, color = AppTheme.palette.secondary, modifier = Modifier.padding(bottom = 2.dp))
        }
        Spacer(Modifier.weight(1f))
        trailing()
    }
}

@Composable
fun TextAction(title: String, onClick: () -> Unit) {
    Text(
        title, color = AppTheme.accent, fontSize = 15.sp, fontWeight = FontWeight.Medium,
        modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable(onClick = onClick).padding(horizontal = 6.dp, vertical = 2.dp),
    )
}

@Composable
fun Badge(text: String, color: Color = AppTheme.accent, icon: ImageVector? = null) {
    Row(
        Modifier.clip(CircleShape).background(color.copy(alpha = 0.14f)).padding(horizontal = 7.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        if (icon != null) Icon(icon, null, tint = color, modifier = Modifier.size(11.dp))
        Text(text, color = color, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
fun FilterChip(title: String, symbol: String? = null, color: Color = AppTheme.accent, selected: Boolean, onClick: () -> Unit) {
    val bg by animateColorAsState(if (selected) color else AppTheme.palette.card, label = "chip")
    val fg = if (selected) Color.White else AppTheme.palette.label
    Row(
        Modifier.clip(CircleShape).background(bg).clickable(onClick = onClick).padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        if (symbol != null) SymbolIcon(symbol, fg, 14.dp)
        Text(title, color = fg, fontSize = 15.sp, fontWeight = FontWeight.Medium)
    }
}

/** Days-until label that turns orange, then red, as the payment approaches. */
@Composable
fun DueLabel(date: LocalDate) {
    val days = DateText.daysBetween(LocalDate.now(), date)
    val color = when {
        days <= 1 -> Color(0xFFFF3B30)
        days <= 3 -> Color(0xFFFF9500)
        else -> AppTheme.palette.secondary
    }
    Text(DateText.relative(date), color = color, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
}

@Composable
fun Divider(start: Dp = 0.dp, end: Dp = 0.dp) {
    HorizontalDivider(Modifier.padding(start = start, end = end), thickness = 0.5.dp, color = AppTheme.palette.separator)
}

@Composable
fun SingleLine(text: String, modifier: Modifier = Modifier, color: Color = AppTheme.palette.label, size: Int = 15, weight: FontWeight = FontWeight.Normal) {
    Text(text, modifier, color = color, fontSize = size.sp, fontWeight = weight, maxLines = 1, overflow = TextOverflow.Ellipsis)
}

@Composable
fun Gap(height: Dp) = Spacer(Modifier.height(height))

val Orange = Color(0xFFFF9500)
val Red = Color(0xFFFF3B30)
val Green = Color(0xFF34C759)
val Blue = Color(0xFF007AFF)
val Purple = Color(0xFFAF52DE)
val Indigo = Color(0xFF5856D6)
val Pink = Color(0xFFFF2D55)
