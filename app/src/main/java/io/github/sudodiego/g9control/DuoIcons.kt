package io.github.sudodiego.g9control

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp

/**
 * Íconos propios de Consolize: trazo redondeado con un relleno suave (duotono), los de la maqueta v6
 * (docs/maquetas/v6.html). Se pintan con el color que se les dé (el relleno queda al 22 % de ese color).
 * [duo] cambia un ícono de Material por el suyo si hay; si no, deja el de Material.
 */
object DuoIcons {
    private fun circle(cx: Float, cy: Float, r: Float) = "M${cx - r},$cy a$r,$r 0 1,0 ${2 * r},0 a$r,$r 0 1,0 ${-2 * r},0z"
    private fun rrect(x: Float, y: Float, w: Float, h: Float, r: Float) =
        "M${x + r},$y h${w - 2 * r} a$r,$r 0 0,1 $r,$r v${h - 2 * r} a$r,$r 0 0,1 ${-r},$r h${-(w - 2 * r)} a$r,$r 0 0,1 ${-r},${-r} v${-(h - 2 * r)} a$r,$r 0 0,1 $r,${-r}z"

    /**
     * Los arcos con las banderas pegadas (forma corta de SVG: "a2 2 0 01-2 2") no los entiende el lector de Android y el
     * ícono salía roto: se separan ("0 0 1 -2 2").
     */
    private fun nodes(d: String) = PathParser().parsePathString(
        Regex("""(?<=\s)0 ([01])([01])(?=[-.\d])""").replace(d) { "0 ${it.groupValues[1]} ${it.groupValues[2]} " }).toNodes()

    /** [soft]: formas con relleno suave (y su contorno); [lines]: solo trazo; [solid]: rellenas del todo (puntos). */
    private fun icon(name: String, soft: List<String>, lines: List<String> = emptyList(), solid: List<String> = emptyList()): ImageVector =
        ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).apply {
            val ink = SolidColor(Color.Black)
            soft.forEach { addPath(nodes(it), fill = ink, fillAlpha = 0.22f) }
            (soft + lines).forEach {
                addPath(nodes(it), stroke = ink, strokeLineWidth = 2f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round)
            }
            solid.forEach { addPath(nodes(it), fill = ink) }
        }.build()

    val Home = icon("duo.home", listOf("M4.5 11.2L12 4.8l7.5 6.4V19a1.5 1.5 0 01-1.5 1.5H6A1.5 1.5 0 014.5 19z"), listOf("M10 20.5v-5h4v5"))
    val Games = icon("duo.games", listOf(rrect(4f, 4f, 7f, 7f, 2.5f), rrect(13f, 13f, 7f, 7f, 2.5f)), listOf(rrect(13f, 4f, 7f, 7f, 3.5f), rrect(4f, 13f, 7f, 7f, 3.5f)))
    val Pad = icon("duo.pad", listOf("M7.5 7h9c3 0 4.6 2.6 5 6.2.3 2.9-.9 4.8-2.8 4.8-1.5 0-2.3-1.4-3.4-2.6H8.7C7.6 16.6 6.8 18 5.3 18c-1.9 0-3.1-1.9-2.8-4.8C2.9 9.6 4.5 7 7.5 7z"),
        listOf("M7.5 10.5v3M6 12h3"), listOf(circle(15.5f, 11f, 1.2f), circle(17.5f, 13f, 1.2f)))
    val Gear = icon("duo.gear", listOf("M12 3.5l1.6 2.1 2.6-.5.7 2.6 2.4 1.2-1 2.4 1 2.4-2.4 1.2-.7 2.6-2.6-.5L12 20.5l-1.6-2.1-2.6.5-.7-2.6-2.4-1.2 1-2.4-1-2.4 2.4-1.2.7-2.6 2.6.5z"),
        listOf(circle(12f, 12f, 2.8f)))
    val Camera = icon("duo.cam", listOf("M5.5 7h2.2l1.4-2h5.8l1.4 2h2.2A2.5 2.5 0 0121 9.5v7a2.5 2.5 0 01-2.5 2.5h-13A2.5 2.5 0 013 16.5v-7A2.5 2.5 0 015.5 7z"),
        listOf(circle(12f, 12.8f, 3.3f)))
    val Record = icon("duo.rec", listOf(rrect(3f, 6.5f, 13f, 11f, 3f)), listOf("M16 10.5l4.2-2.4a.6.6 0 01.8.5v6.8a.6.6 0 01-.8.5L16 13.5"))
    val Speed = icon("duo.speed", listOf("M3.5 16.5a8.5 8.5 0 0117 0z"), listOf("M12 16.5l3.6-4.6"), listOf(circle(12f, 16.5f, 1.5f)))
    val Wifi = icon("duo.wifi", emptyList(), listOf("M3.5 9.5a12.5 12.5 0 0117 0M6.5 13a8 8 0 0111 0M9.5 16.5a3.6 3.6 0 015 0"), listOf(circle(12f, 19.4f, 1.3f)))
    val Bluetooth = icon("duo.bt", emptyList(), listOf("M7 7.5l9.5 9-4.5 4V3.5l4.5 4L7 16.5"))
    // Rotar: una tablet chica al centro y una flecha que la rodea, con la punta justo donde termina la curva.
    val Rotate = icon("duo.rot", listOf(rrect(8.5f, 8f, 7f, 10f, 1.8f)),
        listOf("M4 12.5a8 8 0 0 1 13.4-6.6", "M17.6 2.6v3.6h-3.6", "M20 11.5a8 8 0 0 1-13.4 6.6", "M6.4 21.4v-3.6h3.6"))
    // La tablet (la pestaña de pantalla y conexión): de pie, con su cámara arriba.
    val Tablet = icon("duo.tablet", listOf(rrect(5f, 2.5f, 14f, 19f, 3f)), listOf("M10.5 18.5h3"), listOf(circle(12f, 5.5f, 0.9f)))
    val Moon = icon("duo.moon", listOf("M19.5 14.5A8 8 0 019.5 4.5a8 8 0 1010 10z"), listOf("M17 4.5v3M15.5 6h3"))
    val Sun = icon("duo.sun", listOf(circle(12f, 12f, 4.2f)), listOf("M12 2.8v1.6M12 19.6v1.6M2.8 12h1.6M19.6 12h1.6M5.5 5.5l1.1 1.1M17.4 17.4l1.1 1.1M5.5 18.5l1.1-1.1M17.4 6.6l1.1-1.1"))
    val Volume = icon("duo.vol", listOf("M4 9.5h3.5L12 5.5v13l-4.5-4H4z"), listOf("M15.5 9a4.2 4.2 0 010 6M18 6.5a8 8 0 010 11"))
    val Memory = icon("duo.ram", listOf(rrect(3.5f, 7f, 17f, 10f, 2.5f)), listOf("M8 17v2.5M12 17v2.5M16 17v2.5"), listOf(rrect(7f, 10f, 3f, 4f, 1f), rrect(14f, 10f, 3f, 4f, 1f)))
    val Bolt = icon("duo.bolt", listOf("M13.5 2.8L5.5 13.6h5.8l-.8 7.6 8-10.8h-5.8z"))
    val Temp = icon("duo.temp", listOf("M9.8 13.6V5.2a2.2 2.2 0 014.4 0v8.4a4.2 4.2 0 11-4.4 0z"), solid = listOf(circle(12f, 17f, 1.8f)))
    val Sliders = icon("duo.sliders", listOf(circle(16f, 7.5f, 2.6f), circle(10f, 16.5f, 2.6f)), listOf("M4 7.5h9M19 7.5h1M4 16.5h3M13 16.5h7"))
    val Layers = icon("duo.layers", listOf("M12 3.5l8.5 4.6L12 12.7 3.5 8.1z"), listOf("M3.5 12.2l8.5 4.6 8.5-4.6M3.5 16.2l8.5 4.6 8.5-4.6"))
    val Back = icon("duo.back", listOf(circle(12f, 12f, 8.5f)), listOf("M13.5 8.5L10 12l3.5 3.5"))
    // Favorita: una estrella redondeada, centrada en su cuadro (el carácter ★ quedaba descuadrado según la fuente).
    val Star = icon("duo.star", listOf("M12 3.6l2.5 5.1 5.6.8-4.05 3.95.95 5.6L12 16.4l-5 2.65.95-5.6L3.9 9.5l5.6-.8z"))
    // Fijado: una chinche (la pestaña de lo que se fija en el panel).
    val Pin = icon("duo.pin", listOf("M9 3.5h6l-.9 5.2 3.4 3.8H6.5l3.4-3.8z"), listOf("M12 12.5v8"))
    val Lock = icon("duo.lock", listOf(rrect(5f, 10.5f, 14f, 10f, 2.5f)), listOf("M8.5 10.5V8a3.5 3.5 0 017 0v2.5"))

    /** El ícono propio para uno de Material (por su nombre), o el mismo si no hay. */
    fun duo(v: ImageVector): ImageVector = when (v.name.substringAfterLast('.')) {
        "Screenshot", "PhotoCamera", "CameraAlt" -> Camera
        "Videocam" -> Record
        "Speed" -> Speed
        "Wifi" -> Wifi
        "Bluetooth" -> Bluetooth
        "ScreenRotation" -> Rotate
        "TabletAndroid" -> Tablet
        "NightsStay", "Bedtime", "DarkMode" -> Moon
        "BrightnessMedium", "BrightnessAuto", "LightMode" -> Sun
        "VolumeUp" -> Volume
        "Home" -> Home
        "Settings" -> Gear
        "VideogameAsset", "SportsEsports" -> Pad
        "Layers" -> Layers
        "Bolt" -> Bolt
        "Memory" -> Memory
        "Thermostat" -> Temp
        "Tune" -> Sliders
        "Dashboard", "Apps" -> Games
        "ArrowBack" -> Back
        "Lock" -> Lock
        else -> v
    }
}
