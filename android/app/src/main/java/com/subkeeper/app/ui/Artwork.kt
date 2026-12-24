package com.subkeeper.app.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.util.LruCache
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DirectionsRun
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.subkeeper.app.util.colorFromHex
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap

/** Logos and card faces from the app's assets, each kept in the size it is needed in. */
object Artwork {
    private val cache = object : LruCache<String, ImageBitmap>((Runtime.getRuntime().maxMemory() / 5).coerceAtMost(96L shl 20).toInt()) {
        override fun sizeOf(key: String, value: ImageBitmap) = value.width * value.height * 4
    }
    private val sizes = ConcurrentHashMap<String, Size>()
    private val missing: MutableSet<String> = ConcurrentHashMap.newKeySet()

    /** Screenshot tests can't wait for pictures that arrive a moment later. */
    var loadsAtOnce = false

    fun path(icon: String): String? = when {
        icon.startsWith("card:") -> "cards/${icon.removePrefix("card:")}.png"
        icon.startsWith("logo:") -> "logos/${icon.removePrefix("logo:")}.png"
        else -> null
    }

    /** The picture's own size in pixels, without loading it. */
    fun size(context: Context, path: String): Size? {
        if (path in missing) return null
        return sizes[path] ?: runCatching {
            val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.assets.open(path).use { BitmapFactory.decodeStream(it, null, options) }
            Size(options.outWidth.toFloat(), options.outHeight.toFloat())
        }.getOrNull().also { if (it != null) sizes[path] = it else missing += path }
    }

    /** How often the picture can be halved and still fill [width]. Halving first keeps small icons free of jagged edges. */
    private fun halvings(size: Size, width: Int): Int {
        var steps = 0
        while (width > 0 && size.width / (2 shl steps) >= width) steps++
        return steps
    }

    fun peek(context: Context, path: String, width: Int): ImageBitmap? = size(context, path)?.let { cache.get("$path/${halvings(it, width)}") }

    fun load(context: Context, path: String, width: Int): ImageBitmap? {
        val steps = halvings(size(context, path) ?: return null, width)
        cache.get("$path/$steps")?.let { return it }
        var bitmap = runCatching { context.assets.open(path).use { BitmapFactory.decodeStream(it) } }.getOrNull() ?: return null
        repeat(steps) { bitmap = Bitmap.createScaledBitmap(bitmap, maxOf(bitmap.width / 2, 1), maxOf(bitmap.height / 2, 1), true) }
        return bitmap.asImageBitmap().also { cache.put("$path/$steps", it) }
    }

    /**
     * A breath of the picture's colors: blurred until nothing but light is left, and fading out downwards.
     * Small enough to be made in no time, soft enough to be stretched across the page.
     */
    fun haze(context: Context, icon: String, colorHex: String): ImageBitmap {
        val key = "haze/$icon/$colorHex"
        cache.get(key)?.let { return it }
        val n = 48
        val pixels = IntArray(n * n)
        val image = path(icon)?.let { load(context, it, n) }
        if (image == null) pixels.fill(android.graphics.Color.parseColor(colorHex))
        else Bitmap.createScaledBitmap(image.asAndroidBitmap(), n, n, true).getPixels(pixels, 0, n, 0, 0, n, n)
        val channels = Array(3) { c -> FloatArray(n * n) { ((pixels[it] shr (16 - 8 * c)) and 0xFF).toFloat() } }
        // Transparent corners would turn black.
        for (i in pixels.indices) if ((pixels[i] ushr 24) < 128) for (c in 0..2) channels[c][i] = 255f
        for (channel in channels) repeat(3) { blur(channel, n, 5) }
        for (y in 0 until n) for (x in 0 until n) {
            val i = y * n + x
            val fade = ((1 - y / (n - 1f)) / 0.6f).coerceIn(0f, 1f)
            pixels[i] = ((fade * fade * (3 - 2 * fade) * 255).toInt() shl 24) or
                (channels[0][i].toInt() shl 16) or (channels[1][i].toInt() shl 8) or channels[2][i].toInt()
        }
        val small = Bitmap.createBitmap(pixels, n, n, Bitmap.Config.ARGB_8888)
        return small.asImageBitmap().also { cache.put(key, it) }
    }

    private fun blur(values: FloatArray, n: Int, radius: Int) {
        val line = FloatArray(n)
        for (vertical in listOf(false, true)) for (row in 0 until n) {
            fun at(i: Int) = if (vertical) i * n + row else row * n + i
            for (i in 0 until n) line[i] = values[at(i)]
            for (i in 0 until n) {
                var sum = 0f
                for (d in -radius..radius) sum += line[(i + d).coerceIn(0, n - 1)]
                values[at(i)] = sum / (2 * radius + 1)
            }
        }
    }
}

/** The picture for [icon], large enough for [width]. With [patient], it may arrive a moment later instead of holding up scrolling. */
@Composable
fun rememberArt(icon: String, width: Dp, patient: Boolean = false): ImageBitmap? {
    val context = LocalContext.current
    val pixels = with(LocalDensity.current) { width.roundToPx() }
    val path = Artwork.path(icon) ?: return null
    if (!patient || Artwork.loadsAtOnce) return remember(path, pixels) { Artwork.load(context, path, pixels) }
    var image by remember(path, pixels) { mutableStateOf(Artwork.peek(context, path, pixels)) }
    LaunchedEffect(path, pixels) { if (image == null) image = withContext(Dispatchers.IO) { Artwork.load(context, path, pixels) } }
    return image
}

/** Material stand-ins for the SF Symbols the iOS app uses. */
fun symbolVector(name: String): ImageVector? = when (name) {
    "creditcard.fill" -> Icons.Rounded.CreditCard
    "play.rectangle.fill" -> Icons.Rounded.SmartDisplay
    "tv.fill" -> Icons.Rounded.Tv
    "film.fill" -> Icons.Rounded.Movie
    "music.note" -> Icons.Rounded.MusicNote
    "headphones" -> Icons.Rounded.Headphones
    "sparkles" -> Glyphs.sparkles
    "brain.head.profile" -> Icons.Rounded.Psychology
    "cpu.fill" -> Icons.Rounded.Memory
    "terminal.fill" -> Icons.Rounded.Terminal
    "chevron.left.forwardslash.chevron.right" -> Icons.Rounded.Code
    "paintbrush.pointed.fill" -> Icons.Rounded.Brush
    "icloud.fill" -> Icons.Rounded.Cloud
    "externaldrive.fill" -> Icons.Rounded.Storage
    "lock.shield.fill" -> Icons.Rounded.Security
    "key.fill" -> Icons.Rounded.Key
    "gamecontroller.fill" -> Icons.Rounded.SportsEsports
    "trophy.fill" -> Icons.Rounded.EmojiEvents
    "book.fill" -> Icons.AutoMirrored.Rounded.MenuBook
    "newspaper.fill" -> Icons.Rounded.Newspaper
    "graduationcap.fill" -> Icons.Rounded.School
    "character.book.closed.fill" -> Icons.Rounded.Translate
    "heart.fill" -> Icons.Rounded.Favorite
    "figure.run" -> Icons.AutoMirrored.Rounded.DirectionsRun
    "dumbbell.fill" -> Icons.Rounded.FitnessCenter
    "leaf.fill" -> Icons.Rounded.Eco
    "cart.fill" -> Icons.Rounded.ShoppingCart
    "bag.fill" -> Icons.Rounded.ShoppingBag
    "car.fill" -> Icons.Rounded.DirectionsCar
    "fork.knife" -> Icons.Rounded.Restaurant
    "house.fill" -> Icons.Rounded.Home
    "bolt.fill" -> Icons.Rounded.Bolt
    "wifi" -> Icons.Rounded.Wifi
    "phone.fill" -> Icons.Rounded.Phone
    "envelope.fill" -> Icons.Rounded.Email
    "camera.fill" -> Icons.Rounded.PhotoCamera
    "photo.fill" -> Icons.Rounded.Photo
    "globe" -> Icons.Rounded.Public
    "airplane" -> Icons.Rounded.Flight
    "pawprint.fill" -> Icons.Rounded.Pets
    "gift.fill" -> Icons.Rounded.CardGiftcard
    "star.fill" -> Icons.Rounded.Star
    "briefcase.fill" -> Icons.Rounded.Work
    "antenna.radiowaves.left.and.right" -> Icons.Rounded.CellTower
    "shield.lefthalf.filled" -> Icons.Rounded.Shield
    "square.grid.2x2.fill" -> Icons.Rounded.GridView
    else -> null
}

fun isSymbol(icon: String) = !icon.startsWith("logo:") && !icon.startsWith("card:") && icon.length > 2 && symbolVector(icon) != null

private val grayscale = ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) })

private fun shadow(alpha: Float, softness: Float) = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
    color = android.graphics.Color.argb((alpha * 255).toInt(), 0, 0, 0)
    maskFilter = android.graphics.BlurMaskFilter(softness * 1.732f, android.graphics.BlurMaskFilter.Blur.NORMAL)
}

/** Fills the element with [image] cut to rounded corners, on a soft shadow. Upright pictures show their upper part. */
private fun Modifier.picture(image: ImageBitmap, corner: Float, gray: Boolean, shade: Float, softness: Float, drop: Float, rim: Float = 0f) = drawWithCache {
    val path = squirclePath(size, corner * size.width)
    val scale = maxOf(size.width / image.width, size.height / image.height)
    val shader = ImageShader(image).apply { setLocalMatrix(Matrix().apply { setScale(scale, scale); postTranslate((size.width - image.width * scale) / 2, 0f) }) }
    val brush = ShaderBrush(shader)
    val paint = if (shade > 0 && drawsSoftShadows) shadow(shade, softness * size.width) else null
    val r = minOf(corner * size.width, size.minDimension / 2)
    onDrawBehind {
        if (paint != null) drawIntoCanvas { it.nativeCanvas.drawRoundRect(0f, drop * size.width, size.width, size.height + drop * size.width, r, r, paint) }
        drawPath(path, brush, colorFilter = if (gray) grayscale else null)
        if (rim > 0) clipPath(path) { drawPath(path, Color.White.copy(alpha = rim), style = Stroke(1.4.dp.toPx())) }
    }
}

/** Rounded app-icon tile showing a card face, a brand logo, a symbol or a short monogram. */
@Composable
fun IconTile(
    icon: String, colorHex: String, size: Dp = 44.dp, modifier: Modifier = Modifier, gray: Boolean = false, patient: Boolean = false,
    /** Off where something else throws the shadow. */
    hasShadow: Boolean = true,
) {
    val context = LocalContext.current
    if (icon.startsWith("card:")) {
        // Cards are a bit wider than the square tile but centered on the same point,
        // so in lists they line up with the app icons above and below.
        val own = remember(icon) { Artwork.path(icon)?.let { Artwork.size(context, it) } }
        if (own != null) {
            val aspect = own.width / maxOf(own.height, 1f)
            val width = if (aspect < 1) size * 1.05f * aspect else size * 1.3f
            val image = rememberArt(icon, width, patient)
            Box(modifier.size(size), Alignment.Center) {
                if (image != null) Box(Modifier.requiredSize(width, width / aspect).picture(image, 0.08f * minOf(1f, 1 / aspect), gray, 0.16f, 0.062f, 0.031f))
            }
            return
        }
    }
    val isLogo = icon.startsWith("logo:")
    val logo = if (isLogo) rememberArt(icon, size, patient) else null
    if (logo != null) return Box(modifier.size(size).picture(logo, 0.226f, gray, if (hasShadow) 0.13f else 0f, 0.11f, 0.07f))
    val color = colorFromHex(colorHex)
    Box(
        modifier.size(size).drawWithCache {
            val path = squirclePath(this.size, 0.226f * this.size.width)
            val paint = if (hasShadow && drawsSoftShadows) shadow(0.13f, 0.11f * this.size.width) else null
            val light = Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.28f), Color.Transparent))
            val r = 0.226f * this.size.width
            onDrawBehind {
                val drop = 0.07f * this.size.width
                if (paint != null) drawIntoCanvas { it.nativeCanvas.drawRoundRect(0f, drop, this.size.width, this.size.height + drop, r, r, paint) }
                // A logo that is still on its way leaves a quiet place, not a colored one.
                drawPath(path, if (isLogo) Color(0x14808080) else color, colorFilter = if (gray) grayscale else null)
                if (!isLogo) drawPath(path, light)
            }
        },
        Alignment.Center,
    ) {
        if (isLogo) return@Box
        val vector = if (icon.length > 2) symbolVector(icon) else null
        if (vector != null) Symbol(vector, Color.White, size * 0.52f)
        else {
            val text = icon.take(2)
            BasicText(text, style = Type.style(size.value * if (text.length > 1) 0.36f else 0.5f, 800), color = { Color.White }, maxLines = 1, softWrap = false)
        }
    }
}

/** A card face that always fills the given width, for the wallet and the detail page. */
object CardArt {
    const val ASPECT = 1.586f
    const val CORNER = 0.046f

    /** Never larger than the issuer's own picture can take without going soft. */
    fun displayWidth(context: Context, icon: String): Dp {
        val size = Artwork.path(icon)?.let { Artwork.size(context, it) } ?: return 0.dp
        return (size.width / 1.6f).coerceIn(190f, 256f).dp
    }
}

@Composable
fun CardArt(icon: String, width: Dp, modifier: Modifier = Modifier, gray: Boolean = false, shade: Float = 0f, softness: Dp = 0.dp, drop: Dp = 0.dp) {
    val image = rememberArt(icon, width)
    Box(modifier.size(width, width / CardArt.ASPECT).then(
        if (image == null) Modifier else Modifier.picture(image, CardArt.CORNER, gray, shade, softness / width, drop / width, rim = 0.28f),
    ))
}

/** A real card face in the catalog. Every face gets the same height, so upright cards sit beside the others without jumping. */
@Composable
fun CardFace(icon: String, width: Dp, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val own = remember(icon) { Artwork.path(icon)?.let { Artwork.size(context, it) } }
    val height = width / CardArt.ASPECT
    Box(modifier.size(width, height), Alignment.Center) {
        if (own == null) return@Box
        val aspect = own.width / maxOf(own.height, 1f)
        val faceWidth = if (aspect < 1) height * aspect else minOf(width, height * aspect)
        val image = rememberArt(icon, faceWidth, patient = true)
        val shown = remember(icon) { Animatable(if (image != null) 1f else 0f) }
        LaunchedEffect(image != null) { if (image != null) shown.animateTo(1f, tween(180)) }
        Box(Modifier.size(faceWidth, faceWidth / aspect).graphicsLayer { alpha = shown.value }.then(
            if (image == null) Modifier else Modifier.picture(image, 0.045f * (width / faceWidth), false, 0.20f, 0.055f, 0.035f, rim = 0.3f),
        ))
    }
}
