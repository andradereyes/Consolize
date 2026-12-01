package io.github.sudodiego.g9control

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * El estante (docs/maquetas/v6.html), el mismo en Inicio y en el selector de apps: cada app en suspensión es un cartucho
 * con su imagen, y las ranuras vacías son la memoria que queda (cuántas apps más caben antes de que Android empiece a
 * cerrar). Con poca memoria la última ranura se pone naranja, y la app que se cerraría primero lleva un "!".
 */
object Shelf {
    val WARN = Color(0xFFFFB35C)
    /** Lo que ocupa una app típica en suspensión (un juego, un navegador), para contar cuántas caben todavía. */
    private const val APP_GB = 1.2

    /** Cuántas ranuras libres mostrar (0 a [max]): las apps que caben en la memoria disponible, sin pasar el límite. */
    fun freeSlots(p: Memory.Pressure, max: Int): Int = when (p.level) {
        Memory.Level.CRITICAL -> 0
        Memory.Level.LOW -> 1
        Memory.Level.OK -> (p.availBytes / 1_073_741_824.0 / APP_GB).toInt().coerceIn(1, max)
    }
}

/**
 * Un cartucho: la imagen de la app (o su ícono grande sobre un degradado) y su ícono chico abajo a la izquierda.
 * [selected]: sube un poco, crece y lleva un aro blanco. [closed]: Android la cerró (gris y apagado, con una luna).
 * [oldest]: con poca memoria, la que se cerraría primero (un "!" naranja).
 */
@Composable
fun Cartridge(thumb: ImageBitmap?, icon: ImageBitmap?, selected: Boolean, accent: Color, modifier: Modifier = Modifier,
              height: Dp = 170.dp, closed: Boolean = false, oldest: Boolean = false, danger: Boolean = false, favorite: Boolean = false,
              tag: String? = null) {
    // Sube y crece apenas, sin rebote (antes saltaba demasiado al pasar de una a otra).
    val lift by animateFloatAsState(if (selected) 1f else 0f, androidx.compose.animation.core.tween(160), label = "cartucho")
    val shape = RoundedCornerShape(22.dp)
    val gray = if (closed) ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) }) else null
    // Horizontal y con la proporción de su imagen, así se ve completa (antes era vertical y solo se veía el centro).
    // Todas del mismo tamaño (la de la pantalla, 16:10): con la proporción de cada imagen, una app con la imagen más
    // ancha (la galería) salía más alargada que las demás. La imagen se recorta un poco si no calza.
    val ratio = 1.6f
    Box(modifier.height(height).aspectRatio(ratio)
        .graphicsLayer { translationY = -6.dp.toPx() * lift; scaleX = 1f + 0.03f * lift; scaleY = 1f + 0.03f * lift }) {
        Box(Modifier.matchParentSize().clip(shape)
            .background(Brush.linearGradient(listOf(accent.copy(alpha = 0.55f), Color(0xFF1A2032))))
            .graphicsLayer { alpha = if (closed) 0.5f else 1f }, contentAlignment = Alignment.Center) {
            if (thumb != null) Image(thumb, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop, colorFilter = gray)
            else icon?.let { Image(it, null, Modifier.size(height * 0.45f).clip(RoundedCornerShape(20.dp)), colorFilter = gray) }
            // El ícono chico abajo a la izquierda (como la etiqueta de un cartucho).
            if (thumb != null) icon?.let {
                Box(Modifier.align(Alignment.BottomStart).padding(12.dp).size(44.dp).clip(RoundedCornerShape(13.dp))
                    .background(Color.Black.copy(alpha = 0.35f)), contentAlignment = Alignment.Center) {
                    Image(it, null, Modifier.size(34.dp).clip(RoundedCornerShape(10.dp)), colorFilter = gray)
                }
            }
            if (danger) Box(Modifier.matchParentSize().background(Color(0xD9B4232A)), contentAlignment = Alignment.Center) {
                Text("✕", fontSize = 44.sp, color = Color.White, fontWeight = FontWeight.Bold)
            }
        }
        if (selected) Box(Modifier.matchParentSize().border(4.dp, Color.White, shape))
        // Una etiqueta arriba a la izquierda ("Ahora" en el selector), dentro del cartucho: sube y crece con él.
        if (tag != null) Text(tag, Modifier.align(Alignment.TopStart).padding(10.dp).clip(RoundedCornerShape(10.dp)).background(accent)
            .padding(horizontal = 10.dp, vertical = 4.dp), fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color(0xFF14203A))
        if (closed && tag == null) Box(Modifier.align(Alignment.TopStart).padding(10.dp).size(30.dp).clip(RoundedCornerShape(15.dp))
            .background(Color.Black.copy(alpha = 0.7f)), contentAlignment = Alignment.Center) {
            Icon(DuoIcons.Moon, null, Modifier.size(18.dp), tint = Color.White)
        }
        // Favorita: una estrella abajo a la derecha.
        if (favorite) Box(Modifier.align(Alignment.BottomEnd).padding(10.dp).size(30.dp).clip(RoundedCornerShape(15.dp))
            .background(accent), contentAlignment = Alignment.Center) {
            Icon(DuoIcons.Star, null, Modifier.size(18.dp), tint = Color.White)
        }
        if (oldest && !closed) Box(Modifier.align(Alignment.TopEnd).padding(10.dp).size(30.dp).clip(RoundedCornerShape(15.dp))
            .background(Shelf.WARN), contentAlignment = Alignment.Center) {
            Text("!", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Color(0xFF2B1503))
        }
    }
}

/** Una ranura vacía del estante (memoria libre): borde punteado; naranja si es la última antes de que Android cierre apps. */
@Composable
fun ShelfSlot(warn: Boolean, modifier: Modifier = Modifier, height: Dp = 170.dp, selected: Boolean = false, plus: Boolean = false) {
    val col = if (warn) Shelf.WARN else Color.White
    Box(modifier.height(height).aspectRatio(1.6f).clip(RoundedCornerShape(22.dp)).background(col.copy(alpha = if (warn) 0.12f else 0.07f))
        .then(Modifier.androidxDashed(col.copy(alpha = if (selected) 1f else 0.45f), if (selected) 4.dp else 3.dp)), contentAlignment = Alignment.Center) {
        if (plus) Text("+", fontSize = 40.sp, color = col.copy(alpha = if (selected) 1f else 0.6f), fontWeight = FontWeight.Light)
    }
}

/** Borde punteado redondeado. */
private fun Modifier.androidxDashed(color: Color, width: Dp): Modifier = this.drawWithContent {
    drawContent()
    val w = width.toPx()
    drawRoundRect(color, topLeft = androidx.compose.ui.geometry.Offset(w / 2, w / 2),
        size = androidx.compose.ui.geometry.Size(size.width - w, size.height - w),
        cornerRadius = androidx.compose.ui.geometry.CornerRadius(22.dp.toPx() - w / 2),
        style = Stroke(w, pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 10f))))
}
