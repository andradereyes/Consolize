package io.github.sudodiego.g9control

import android.graphics.Bitmap

/**
 * Filtro de Kuwahara: cada píxel toma el color promedio del cuadrante (de los cuatro que lo rodean) con menos variación.
 * Los bordes quedan nítidos y las zonas parejas se vuelven pinceladas planas, como un óleo. Con tablas de sumas
 * acumuladas cada promedio sale en tiempo constante: una imagen de 720 px tarda una fracción de segundo.
 */
object OilPaint {
    fun apply(src: Bitmap, radius: Int): Bitmap {
        val w = src.width; val h = src.height
        val px = IntArray(w * h)
        src.getPixels(px, 0, w, 0, 0, w, h)
        val sw = w + 1
        // Sumas acumuladas de r, g, b, luminancia y luminancia²; con un borde de ceros arriba y a la izquierda.
        val sr = LongArray(sw * (h + 1)); val sg = LongArray(sw * (h + 1)); val sb = LongArray(sw * (h + 1))
        val sl = LongArray(sw * (h + 1)); val sl2 = DoubleArray(sw * (h + 1))
        for (y in 0 until h) {
            var rr = 0L; var gg = 0L; var bb = 0L; var ll = 0L; var l2 = 0.0
            for (x in 0 until w) {
                val c = px[y * w + x]
                val r = (c shr 16) and 0xFF; val g = (c shr 8) and 0xFF; val b = c and 0xFF
                val l = (r * 299 + g * 587 + b * 114) / 1000
                rr += r; gg += g; bb += b; ll += l; l2 += (l * l).toDouble()
                val i = (y + 1) * sw + x + 1; val up = y * sw + x + 1
                sr[i] = sr[up] + rr; sg[i] = sg[up] + gg; sb[i] = sb[up] + bb; sl[i] = sl[up] + ll; sl2[i] = sl2[up] + l2
            }
        }
        fun rect(a: LongArray, x0: Int, y0: Int, x1: Int, y1: Int) = a[y1 * sw + x1] - a[y0 * sw + x1] - a[y1 * sw + x0] + a[y0 * sw + x0]
        fun rectD(a: DoubleArray, x0: Int, y0: Int, x1: Int, y1: Int) = a[y1 * sw + x1] - a[y0 * sw + x1] - a[y1 * sw + x0] + a[y0 * sw + x0]
        val out = IntArray(w * h)
        for (y in 0 until h) for (x in 0 until w) {
            var best = Double.MAX_VALUE; var br = 0L; var bg = 0L; var bbv = 0L; var bn = 1
            // Los cuatro cuadrantes (esquinas incluidas el píxel), recortados al borde de la imagen.
            for (q in 0 until 4) {
                val x0 = if (q and 1 == 0) (x - radius).coerceAtLeast(0) else x
                val x1 = if (q and 1 == 0) x + 1 else (x + radius + 1).coerceAtMost(w)
                val y0 = if (q < 2) (y - radius).coerceAtLeast(0) else y
                val y1 = if (q < 2) y + 1 else (y + radius + 1).coerceAtMost(h)
                val n = (x1 - x0) * (y1 - y0)
                val mean = rect(sl, x0, y0, x1, y1).toDouble() / n
                val v = rectD(sl2, x0, y0, x1, y1) / n - mean * mean
                if (v < best) { best = v; br = rect(sr, x0, y0, x1, y1); bg = rect(sg, x0, y0, x1, y1); bbv = rect(sb, x0, y0, x1, y1); bn = n }
            }
            out[y * w + x] = (0xFF shl 24) or ((br / bn).toInt() shl 16) or ((bg / bn).toInt() shl 8) or (bbv / bn).toInt()
        }
        return Bitmap.createBitmap(out, w, h, Bitmap.Config.ARGB_8888)
    }
}
