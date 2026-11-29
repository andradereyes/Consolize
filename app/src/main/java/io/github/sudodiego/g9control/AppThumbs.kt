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
        file(ctx, pkg).takeIf { it.exists() }?.let { BitmapFactory.decodeFile(it.path) }?.asImageBitmap()
    }.getOrNull()?.also { mem[pkg] = it }

    /** Guarda [shot] como la imagen de [pkg] (achicada). Llamar fuera del hilo principal. */
    fun save(ctx: Context, pkg: String, shot: Bitmap) {
        if (shot.width <= 0 || shot.height <= 0) return
        val h = (shot.height * WIDTH.toFloat() / shot.width).toInt().coerceAtLeast(1)
        val small = Bitmap.createScaledBitmap(shot, WIDTH, h, true)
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
