package io.github.sudodiego.g9control

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import java.io.File

/**
 * La última imagen de cada app, como las miniaturas de una partida en suspensión (Switch, Wii U). Se toma sola al abrir el
 * panel o el selector de apps (solo la ventana de la app, sin lo que está encima: Android 14+) y se guarda chica en la
 * caché. La usan el selector de apps (tocar dos veces la guía) e Inicio → En suspensión.
 */
object AppThumbs {
    private const val WIDTH = 640
    private val mem = mutableMapOf<String, ImageBitmap>()

    private fun file(ctx: Context, pkg: String) = File(File(ctx.cacheDir, "thumbs"), "$pkg.jpg")

    /** La miniatura guardada de [pkg], o null si nunca se tomó. */
    fun get(ctx: Context, pkg: String): ImageBitmap? = mem[pkg] ?: runCatching {
        // Las guardadas antes del recorte pueden tener franjas negras: se cortan también al leerlas.
        file(ctx, pkg).takeIf { it.exists() }?.let { BitmapFactory.decodeFile(it.path) }?.let { trimBars(it) }?.asImageBitmap()
    }.getOrNull()?.also { mem[pkg] = it }

    /**
     * Las franjas negras alrededor de la imagen (un juego 16:9 en la pantalla 16:10 de la tablet deja bandas arriba y
     * abajo, o a los lados): se buscan desde cada borde las filas y columnas casi negras y se cortan. Si sobraría muy poco
     * (una pantalla de carga negra), se deja como está.
     */
    private fun trimBars(b: Bitmap): Bitmap {
        val w = b.width; val h = b.height
        val px = IntArray(w * h).also { b.getPixels(it, 0, w, 0, 0, w, h) }
        fun dark(c: Int) = ((c shr 16 and 0xFF) + (c shr 8 and 0xFF) + (c and 0xFF)) < 36
        // Una línea cuenta como franja si casi todos sus píxeles (98 %), muestreando cada 4, son casi negros.
        fun rowDark(y: Int): Boolean { var n = 0; var d = 0; var x = 0; while (x < w) { n++; if (dark(px[y * w + x])) d++; x += 4 }; return d >= n * 0.98 }
        fun colDark(x: Int): Boolean { var n = 0; var d = 0; var y = 0; while (y < h) { n++; if (dark(px[y * w + x])) d++; y += 4 }; return d >= n * 0.98 }
        var top = 0; while (top < h / 3 && rowDark(top)) top++
        var bottom = h - 1; while (bottom > h * 2 / 3 && rowDark(bottom)) bottom--
        var left = 0; while (left < w / 3 && colDark(left)) left++
        var right = w - 1; while (right > w * 2 / 3 && colDark(right)) right--
        val cw = right - left + 1; val ch = bottom - top + 1
        if (cw < w / 2 || ch < h / 2 || (cw == w && ch == h)) return b
        return Bitmap.createBitmap(b, left, top, cw, ch)
    }

    /** Guarda [shot] como la imagen de [pkg] (sin franjas negras y achicada). Llamar fuera del hilo principal. */
    fun save(ctx: Context, pkg: String, shot: Bitmap) {
        if (shot.width <= 0 || shot.height <= 0) return
        val img = trimBars(shot)
        val h = (img.height * WIDTH.toFloat() / img.width).toInt().coerceAtLeast(1)
        val small = Bitmap.createScaledBitmap(img, WIDTH, h, true)
        mem[pkg] = small.asImageBitmap()
        runCatching {
            val f = file(ctx, pkg).also { it.parentFile?.mkdirs() }
            f.outputStream().use { small.compress(Bitmap.CompressFormat.JPEG, 80, it) }
        }
    }

    /** Se cerró o se olvidó la app: sin su imagen. */
    fun forget(ctx: Context, pkg: String) {
        mem.remove(pkg)
        runCatching { file(ctx, pkg).delete() }
    }
}
