package io.github.sudodiego.g9control

import androidx.compose.foundation.relocation.bringIntoViewRequester

import androidx.compose.ui.graphics.asComposeRenderEffect
import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.provider.Settings
import android.graphics.Bitmap
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.Point
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.util.Log
import android.view.Gravity
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.WindowManager
import android.view.accessibility.AccessibilityWindowInfo
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import kotlin.math.roundToInt
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.VolumeOff
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.AspectRatio
import androidx.compose.material.icons.outlined.Mouse
import androidx.compose.material.icons.outlined.PowerSettingsNew
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.Wifi
import androidx.compose.material.icons.outlined.WifiOff
import androidx.compose.material.icons.outlined.Bluetooth
import androidx.compose.material.icons.outlined.BluetoothDisabled
import androidx.compose.material.icons.outlined.BrightnessAuto
import androidx.compose.material.icons.outlined.BrightnessMedium
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.DisplaySettings
import androidx.compose.material.icons.outlined.QueryStats
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.ToggleOn
import androidx.compose.material.icons.outlined.TabletAndroid
import androidx.compose.material.icons.outlined.Balance
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.Thermostat
import androidx.compose.material.icons.outlined.EnergySavingsLeaf
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Power
import androidx.compose.material.icons.outlined.Screenshot
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.SportsEsports
import androidx.compose.material.icons.outlined.VideogameAsset
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import java.text.SimpleDateFormat
import kotlin.coroutines.resume
import java.util.Date
import java.util.Locale

/**
 * Cómo se ve el panel de juego: colores según el tema (claro u oscuro), medidas según la forma y el tamaño elegidos,
 * la tarjeta y sus piezas (mosaicos, barras, mini monitor, ícono de batería). La lógica está en [GamePanel].
 */

/** Dónde va un ítem del panel: las barras arriba, después el juego, la pantalla y conexiones, y abajo Android. */
internal enum class PanelRow { SLIDER, GAME, RECENT, SCREEN, SYSTEM, MENU }

/**
 * Una acción del panel de juego, como un mosaico de los ajustes rápidos: [sub] es su estado o un detalle y
 * [active] lo pinta como encendido. Las barras ([PanelRow.SLIDER], brillo y volumen) tienen [level] (0..1): A entra
 * a ajustarlas (← → llaman a [adjust] con −1 o +1, Y llama a [alt], A o B salen), y con el dedo [set] fija el nivel;
 * [hint] dice qué hace cada botón mientras se ajusta.
 */
internal class PanelItem(
    val label: String, val icon: ImageVector, val section: PanelRow = PanelRow.GAME,
    val sub: String? = null, val active: Boolean = false,
    /** Atenuado: no funciona ahora (falta Shizuku); elegirlo lleva a arreglarlo. */
    val enabled: Boolean = true,
    val adjust: ((Int) -> Unit)? = null, val level: Float? = null, val alt: (() -> Unit)? = null,
    val set: ((Float) -> Unit)? = null, val hint: String? = null,
    /** Ícono de una app (recientes) en vez del de [icon]. */
    val appIcon: androidx.compose.ui.graphics.ImageBitmap? = null,
    /** La última imagen de la app (selector de apps), si se tomó alguna. */
    val thumb: androidx.compose.ui.graphics.ImageBitmap? = null,
    /** El paquete, si el ítem es una app (selector de apps: para saber si Android la cerró). */
    val pkg: String? = null,
    /** En rojo: lo que va a pasar no se deshace (cerrar una reciente, a la espera de confirmar). */
    val danger: Boolean = false,
    /** Línea de abajo mientras está elegido (qué hacen A e Y): así [sub] dice solo el estado y no se corta. */
    val foot: String? = null,
    /** Cuál es, para poder ocultarlo (Panel → Qué se muestra). Null: siempre (avisos como "Activar Shizuku"). */
    var tile: PanelTile? = null,
    val run: () -> Unit = {}
)

/**
 * Los mosaicos que se pueden ocultar, en el orden y grupo en que aparecen en el panel. La clave se guarda (no cambiarla).
 */
internal enum class PanelTile(val group: Int) {
    BRIGHTNESS(0), VOLUME(0), RECENTS(0),
    SHOT(1), RECORD(1), SHADOW(1), ACHIEVEMENTS(1), GAME_ASSISTANT(1), PERFORMANCE(1), BYPASS(1), MONITOR(1), REFRESH(1), LOCK_GESTURES(1),
    WIDE(2), ASPECT(2), ROTATE(2), DARK_SCREEN(2), WIFI(2), BLUETOOTH(2), AIRPLANE(2), NIGHT_LIGHT(2), READING(2), MOUSE(2),
    BACK(3), HOME(3), RECENTS_KEY(3), QUICK_SETTINGS(3), SLEEP(3), SETTINGS(3), G9_MODE(3), APP(3);
    val label get() = when (this) {
        BRIGHTNESS -> tr("Brillo", "Brightness"); VOLUME -> tr("Volumen", "Volume"); RECENTS -> tr("Apps recientes", "Recent apps")
        SHOT -> tr("Captura", "Screenshot"); RECORD -> tr("Grabar", "Record"); SHADOW -> "Shadow Rec"; ACHIEVEMENTS -> tr("Logros", "Achievements")
        GAME_ASSISTANT -> "Game Assistant"; PERFORMANCE -> tr("Rendimiento", "Performance"); BYPASS -> "Bypass"; MONITOR -> tr("Monitor", "Monitor")
        REFRESH -> tr("Frecuencia", "Refresh rate"); LOCK_GESTURES -> tr("Bloquear gestos", "Lock gestures")
        WIDE -> "16:9"; ASPECT -> tr("Proporción", "Aspect"); ROTATE -> tr("Rotar", "Rotate"); DARK_SCREEN -> tr("Pantalla oscura", "Dark screen"); WIFI -> "WiFi"; BLUETOOTH -> "Bluetooth"
        AIRPLANE -> tr("Modo avión", "Airplane mode"); NIGHT_LIGHT -> tr("Luz nocturna", "Night light"); READING -> tr("Modo lectura", "Reading mode"); MOUSE -> tr("Mouse", "Mouse")
        BACK -> tr("Atrás", "Back"); HOME -> tr("Inicio", "Home"); RECENTS_KEY -> tr("Recientes", "Recents"); QUICK_SETTINGS -> tr("Ajustes rápidos", "Quick settings")
        SLEEP -> tr("Bloquear", "Sleep"); SETTINGS -> tr("Ajustes", "Settings"); G9_MODE -> tr("Modo del G9", "G9 mode"); APP -> "Consolize"
    }
    /** La sección del panel en que sale. */
    val section: PanelRow get() = when {
        this == BRIGHTNESS || this == VOLUME -> PanelRow.SLIDER
        this == RECENTS -> PanelRow.RECENT
        group == 1 -> PanelRow.GAME
        group == 2 -> PanelRow.SCREEN
        else -> PanelRow.SYSTEM
    }
    companion object {
        fun groupLabel(g: Int) = when (g) { 0 -> tr("Arriba", "Top"); 1 -> tr("Juego", "Game"); 2 -> tr("Pantalla y conexión", "Screen and connection"); else -> tr("Sistema", "System") }
    }
}

/** Las secciones que se pueden ordenar (Panel → Orden), en su orden de siempre. */
internal val PANEL_SECTIONS = listOf(PanelRow.SLIDER, PanelRow.GAME, PanelRow.RECENT, PanelRow.SCREEN, PanelRow.SYSTEM)
internal val PanelRow.label get() = when (this) {
    PanelRow.SLIDER -> tr("Brillo y volumen", "Brightness and volume"); PanelRow.GAME -> tr("Juego", "Game")
    PanelRow.RECENT -> tr("Recientes", "Recent"); PanelRow.SCREEN -> tr("Pantalla y conexión", "Screen and connection")
    PanelRow.SYSTEM -> "Android"; PanelRow.MENU -> ""
}
/** El ícono de cada sección (Ajustes → Panel de juego → Qué se muestra). */
internal val PanelRow.icon: ImageVector get() = when (this) {
    PanelRow.SLIDER -> androidx.compose.material.icons.Icons.Outlined.BrightnessMedium
    PanelRow.GAME -> androidx.compose.material.icons.Icons.Outlined.SportsEsports
    PanelRow.RECENT -> androidx.compose.material.icons.Icons.Outlined.Layers
    PanelRow.SCREEN -> androidx.compose.material.icons.Icons.Outlined.Wifi
    PanelRow.SYSTEM, PanelRow.MENU -> androidx.compose.material.icons.Icons.Outlined.TabletAndroid
}

/**
 * Los ítems en el orden elegido para los mosaicos (Panel → Orden). Los que no se pueden ocultar (como "Activar Shizuku")
 * van primero en su sección. Sin cambiar el orden de lo que es del mismo mosaico (las dos piezas del brillo, las recientes).
 */
internal fun arrangePanel(items: List<PanelItem>, tileOf: (PanelItem) -> PanelTile? = { it.tile }): List<PanelItem> {
    val order = ThemeState.panelTileOrder
    return items.sortedBy { tileOf(it)?.let { t -> order.indexOf(t) } ?: -1 }
}

/** Datos del mini monitor (se eligen cuáles; la clave se guarda). */
internal enum class PanelStat { RAM, POWER, CPU, TEMP, HZ;
    val label get() = when (this) { RAM -> tr("RAM libre", "Free RAM"); POWER -> tr("Consumo", "Draw"); CPU -> "CPU"; TEMP -> tr("Temperatura", "Temperature"); HZ -> "Hz" }
    companion object { val DEFAULT = setOf(RAM, POWER, CPU, TEMP) }
}

/** Columnas de mosaicos: las de la forma elegida. */
internal val COLUMNS get() = if (ThemeState.panelSide) 2 else ThemeState.panelShape.cols

/**
 * Las filas del panel (índices de [items]): las barras juntas y los mosaicos de cada sección repartidos parejo, de a
 * [COLUMNS] como mucho (6 quedan en 3 + 3, no en 4 + 2). Cada fila llena el ancho: sin huecos.
 */
internal fun panelRows(items: List<PanelItem>): List<List<Int>> {
    val by = items.indices.groupBy { items[it].section }
    fun even(list: List<Int>): List<List<Int>> {
        val rows = (list.size + COLUMNS - 1) / COLUMNS
        return list.chunked((list.size + rows - 1) / rows)
    }
    return buildList {
        // Submenús de pocas opciones (rendimiento, proporción, modo lectura): al centro todas en una fila; en el
        // lateral, angosto, una debajo de otra (repartidas de a 2 quedaba una sola abajo). Con más, como siempre.
        by[PanelRow.MENU]?.let { if (it.size <= 4) { if (ThemeState.panelSide) addAll(it.chunked(1)) else add(it) } else addAll(even(it)) }
        // Las secciones en el orden elegido (Panel → Orden).
        ThemeState.panelSections.forEach { sec ->
            val list = by[sec] ?: return@forEach
            when (sec) {
                // Lateral (2 columnas): brillo y volumen uno debajo del otro, cada uno con su botón.
                PanelRow.SLIDER -> if (ThemeState.panelSide) addAll(list.chunked(2)) else add(list)
                // Recientes en una sola fila (las que quepan; las demás se ven pasando de página con ← → o deslizando).
                PanelRow.RECENT -> add(list.take(COLUMNS))
                else -> addAll(even(list))
            }
        }
    }
}

/** Estado que dibuja el panel. */
internal class PanelUi {
    var items by mutableStateOf(listOf<PanelItem>())
    var sel by mutableIntStateOf(0)
    /** Ajustando el ítem elegido (brillo, volumen). */
    var editing by mutableStateOf(false)
    /** Encabezado: la app al frente (o el submenú), la batería (−1 = no mostrar) y el estado y la hora. */
    var title by mutableStateOf("")
    var battery by mutableIntStateOf(-1)
    var charging by mutableStateOf(false)
    var bypass by mutableStateOf(false)
    /** Texto de abajo en un submenú (en vez de "A elegir · B volver"). */
    var footer by mutableStateOf<String?>(null)
    /** Enchufada sin cargar (límite de carga, llena): el ícono lleva enchufe en vez de rayo. */
    var held by mutableStateOf(false)
    /** Cargando: lo que falta para la carga completa ("1 h 20 min"), a la izquierda de la batería. */
    var chargeLeft by mutableStateOf<String?>(null)
    var status by mutableStateOf("")
    /** La hora, para la píldora del encabezado. */
    var clock by mutableStateOf("")
    /** Modo del G9 ahora (Android, X-Input, DS5), como recordatorio; null si no está conectado. */
    var mode by mutableStateOf<String?>(null)
    /** Con la forma automática, el alto de la ventana queda fijo al entrar a un submenú (si se achicara, ZUI la desliza). */
    var lockedHeight by mutableStateOf(false)
    /** Opacidad del contenido (0..1): baja y sube al pasar a un submenú o volver (fundido). */
    var fade by androidx.compose.runtime.mutableFloatStateOf(1f)
    /** Mini monitor (RAM, W, CPU, temperatura) debajo del encabezado. */
    var stats by mutableStateOf(true)
    /** En un submenú (rendimiento): encabezado sin batería ni hora, y B vuelve. */
    var sub by mutableStateOf(false)
    /** Recientes: cuáles se ven de cuántas ("1–2 de 5"), null si caben todas; [page] pasa a las siguientes (±1). */
    var recentInfo by mutableStateOf<String?>(null)
    /** Selector de apps: cómo está la memoria (texto y nivel) para avisar antes de que Android cierre una en suspensión. */
    var memNote by mutableStateOf<String?>(null)
    var memLevel by mutableStateOf(Memory.Level.OK)
    /** Cuánta memoria está en uso (0 a 1), para la barra del selector. */
    var memUsed by mutableStateOf(0f)
    /** Selector de apps mostrando la cuadrícula de todas las apps. */
    var allApps by mutableStateOf(false)
    /** Panel lateral: la pestaña abierta (ver [quickTabs]). */
    var tab by mutableIntStateOf(0)
    /** Panel lateral: el foco está en las pestañas (← desde la lista), no en las filas. */
    var onTabs by mutableStateOf(false)
    /** Arriba, el % junto al ícono de la batería. */
    var batteryPct by mutableStateOf(true)
    /** Selector: apps abiertas que Android ya cerró (se ve con Shizuku). */
    var closed by mutableStateOf(setOf<String>())
    var page: ((Int) -> Unit)? = null
}


// Colores del panel, como los ajustes rápidos de Android: en oscuro, azul marino con lo encendido en celeste (la
// paleta de la app, los fondos de la Y700); en claro, blanco azulado con lo encendido en azul y el texto marino.
// Dependen del tema del panel ([ThemeState.panelLight]), así sirven para todos los fondos.
internal val light get() = ThemeState.panelLight
internal val PANEL_BG get() = if (light) Color(0xF2F3F6FB) else Color(0xF00E1424)
internal val TILE get() = if (light) Color(0xFFE1E7F1) else Color(0xFF1F2A42)
// Encendido y acento: el color elegido para el panel (Celeste, el de siempre).
internal val TILE_ON get() = ThemeState.panelAccent.color(light)
internal val ON_TILE_ON get() = if (light) Color.White else if (ThemeState.panelAccent.base == null) Color(0xFF052238) else ThemeState.panelAccent.box(false)
internal val PANEL_ACCENT get() = ThemeState.panelAccent.color(light)
internal val PANEL_MUTED get() = if (light) Color(0xFF56607A) else Color(0xFF9AA6BF)
/** Texto e íconos sobre los mosaicos apagados y el fondo. */
internal val PANEL_FG get() = if (light) Color(0xFF14203A) else Color.White
internal val SELECTED get() = if (light) Color(0xFF14203A) else Color.White
// Con fondo (degradado o imagen) los mosaicos son de vidrio: translúcidos con un borde claro, como en la app.
internal val TILE_GLASS get() = if (light) Color(0x99FFFFFF) else Color(0x2EFFFFFF)
internal val GLASS_EDGE get() = if (light) Color(0x80FFFFFF) else Color(0x24FFFFFF)
// Lateral con cabecera: el resto es liso, mosaicos sólidos.
internal val glassPanel get() = ThemeState.panelBackground != PanelBackground.PLAIN && !ThemeState.sideBanner
// Transparente: los mosaicos llevan más cuerpo para leerse sobre cualquier juego.
internal val TILE_CLEAR get() = if (light) Color(0xD0F4F7FC) else Color(0xB8141C30)
/** Halo de los textos sueltos (secciones, hora, la línea de abajo): se leen sobre cualquier imagen o juego. */
internal val LABEL_STYLE get() = androidx.compose.ui.text.TextStyle(fontFamily = Nunito, shadow = androidx.compose.ui.graphics.Shadow(
    if (light) Color(0xE6FFFFFF) else Color(0xB3000000), blurRadius = 8f))
/** Velo sobre el degradado o la imagen, para que se lea el texto. */
internal val PANEL_VEIL get() = if (light) Color(0x99EEF2F8) else Color(0x660A0F1F)
internal val tileColor get() = when {
    ThemeState.panelBackground == PanelBackground.PLAIN -> TILE
    // Lateral con cabecera: el resto es liso; con transparencia, mosaicos con más cuerpo para leerse sobre el juego.
    ThemeState.sideBanner -> if (ThemeState.panelSeeThrough) TILE_CLEAR else TILE
    ThemeState.panelSeeThrough -> TILE_CLEAR
    else -> TILE_GLASS
}

/** Medidas de la tarjeta según la forma y el tamaño elegidos, ajustadas a la pantalla (con margen). */
internal class PanelDims(val cols: Int, val tileW: Dp, val width: Dp, val height: Dp?)

/** Escala del panel (el "Tamaño" en Ajustes): se aplica a toda la tarjeta con una densidad propia. */
internal val panelScale get() = ThemeState.panelScale.coerceIn(60, 120) / 100f

/** En dp sin escalar (los de la tarjeta); la pantalla se mide en esas mismas unidades. */
internal fun panelDims(ctx: android.content.Context): PanelDims {
    val conf = ctx.resources.configuration
    val shape = ThemeState.panelShape
    val cols = shape.cols
    val screenW = conf.screenWidthDp / panelScale
    val screenH = conf.screenHeightDp / panelScale
    val maxTile = (screenW * 0.94f - CARD_PAD.value * 2 - GAP.value * (cols - 1)) / cols
    val tileW = minOf(172f, maxTile).dp
    val width = tileW * cols + GAP * (cols - 1) + CARD_PAD * 2
    // Lateral: dos mosaicos de ancho y alto completo (la ventana ocupa el alto).
    if (ThemeState.panelSide) return PanelDims(2, 172.dp, 172.dp * 2 + GAP + CARD_PAD * 2, null)
    val height = shape.ratio?.let { minOf(width.value / it, screenH * 0.92f).dp }
    return PanelDims(cols, tileW, width, height)
}

internal val TILE_H = 68.dp
internal val GAP = 10.dp
internal val CARD_PAD = 22.dp

/**
 * El panel, como los ajustes rápidos de Android: encabezado (la app al frente, batería y hora), brillo y volumen
 * como barras, y los mosaicos del juego y de Android en una grilla. El elegido lleva borde. Al centro es una tarjeta
 * (con forma y tamaño a elección); lateral ([ThemeState.panelSide]) va pegado a la derecha y de alto completo, con la
 * imagen o el GIF como cabecera y el resto desplazable (lo elegido siempre a la vista).
 */
@Composable
internal fun PanelCard(ui: PanelUi, modifier: Modifier = Modifier, onPick: (Int) -> Unit, onSet: (Int, Float) -> Unit) {
    if (ThemeState.panelSide) { QuickPanelCard(ui, modifier, onPick, onSet); return }
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val dims = panelDims(ctx)
    val width = dims.width - CARD_PAD * 2
    // Con forma fija el alto es el de la proporción y las filas de mosaicos se reparten lo que queda.
    val fixed = dims.height != null
    val shape = RoundedCornerShape(28.dp)
    // Como mucho el alto de la pantalla (en las unidades de la tarjeta, que vienen escaladas por el tamaño): con tamaños
    // grandes se salía por arriba y por abajo. Si no cabe, la grilla se desplaza (hasta lo elegido, ver bringSelected).
    val maxH = (ctx.resources.configuration.screenHeightDp / panelScale * 0.94f).dp
    val scroll = androidx.compose.foundation.rememberScrollState()
    val rowTops = remember { androidx.compose.runtime.mutableStateMapOf<Int, Pair<Int, Int>>() }
    BringSelected(ui, scroll, rowTops)
    Surface(color = if (ThemeState.panelSeeThrough) Color.Transparent else PANEL_BG, shape = shape,
        modifier = modifier.then(dims.height?.let { Modifier.height(it) } ?: Modifier.heightIn(max = maxH)),
        border = if (glassPanel) BorderStroke(1.dp, GLASS_EDGE) else null) {
      val gl = androidx.compose.ui.graphics.rememberGraphicsLayer()
      val pg = remember(gl) { PanelGlass(gl) }.takeIf { ThemeState.panelLiquid && glassPanel && android.os.Build.VERSION.SDK_INT >= 31 }
      androidx.compose.runtime.CompositionLocalProvider(LocalPanelGlass provides pg) {
      Box {
        // Fondo propio del panel (degradado, imagen o GIF) con un velo para que se lea sobre cualquier imagen.
        if (glassPanel) Box(Modifier.matchParentSize().clip(shape).recordPanelGlass(pg)) {
            PanelBackdrop()
            if (!ThemeState.panelSeeThrough) Box(Modifier.matchParentSize().background(PANEL_VEIL))
            // En claro el fondo se aclara siempre (si no, las partes oscuras de la imagen o del juego dejaban el texto
            // marino sin contraste); con transparencia, menos mientras más se vea el juego.
            else if (light && ThemeState.panelBackground != PanelBackground.CLEAR)
                Box(Modifier.matchParentSize().background(PANEL_VEIL.copy(alpha = 0.6f * (1f - ThemeState.panelSee / 160f))))
        }
        Column(Modifier.padding(horizontal = CARD_PAD, vertical = 20.dp).width(width).then(if (fixed) Modifier.fillMaxHeight() else Modifier)
            .graphicsLayer { alpha = ui.fade; val s = 0.97f + 0.03f * ui.fade; scaleX = s; scaleY = s }) {
            PanelHeader(ui)
            if (!ui.sub && ui.stats) { Spacer(Modifier.height(12.dp)); PanelStats() }
            Spacer(Modifier.height(16.dp))
            PanelGrid(ui, fixed, if (fixed) Modifier.weight(1f).fillMaxWidth() else Modifier.weight(1f, fill = false).fillMaxWidth().verticalScroll(scroll),
                onPick, onSet) { r, top, h -> rowTops[r] = top to h }
            Spacer(Modifier.height(14.dp))
            PanelFooter(ui, Modifier.align(Alignment.CenterHorizontally))
        }
      }
      }
    }
}

/**
 * Panel lateral (estilo Steam): pegado a la derecha, de alto completo. Arriba la imagen o el GIF elegido como cabecera
 * (con degradado o liso, una franja del color del tema); abajo, fondo liso del tema. Los mosaicos van en 2 columnas y
 * la lista se desplaza sola para que lo elegido quede a la vista.
 */
@Composable
private fun SidePanelCard(ui: PanelUi, modifier: Modifier, onPick: (Int) -> Unit, onSet: (Int, Float) -> Unit) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val dims = panelDims(ctx)
    val shape = RoundedCornerShape(topStart = 28.dp, bottomStart = 28.dp)
    val scroll = androidx.compose.foundation.rememberScrollState()
    // Dónde empieza cada fila dentro de la lista, para desplazarla hasta lo elegido.
    val rowTops = remember { androidx.compose.runtime.mutableStateMapOf<Int, Pair<Int, Int>>() }
    BringSelected(ui, scroll, rowTops)
    // Dos formas (Ajustes → Imagen en): de cabecera (arriba la imagen o el degradado, fundida al fondo liso del tema)
    // o de fondo de todo el panel, como al centro (con su transparencia, velo y mosaicos de vidrio).
    val banner = ThemeState.sideBanner
    // Con cabecera, lo de abajo es el color del tema con la transparencia elegida (se ve el juego).
    val body = if (banner && ThemeState.panelSeeThrough) PANEL_BG.copy(alpha = 1f - ThemeState.panelSee / 100f * 0.85f) else PANEL_BG
    Surface(color = if (ThemeState.panelSeeThrough) Color.Transparent else PANEL_BG, shape = shape,
        // Borde solo del lado que mira al juego (las curvas y la línea izquierda): con un marco completo, arriba, abajo y
        // a la derecha se veía el contorno contra el borde de la pantalla y parecía flotar en vez de salir del lado.
        modifier = modifier.width(dims.width).fillMaxHeight().then(if (glassPanel) Modifier.drawWithContent {
            drawContent()
            val r = 28.dp.toPx(); val w = 1.dp.toPx()
            val path = androidx.compose.ui.graphics.Path().apply {
                moveTo(r, w / 2)
                arcTo(androidx.compose.ui.geometry.Rect(w / 2, w / 2, 2 * r, 2 * r), -90f, -90f, false)
                lineTo(w / 2, size.height - r)
                arcTo(androidx.compose.ui.geometry.Rect(w / 2, size.height - 2 * r, 2 * r, size.height - w / 2), 180f, -90f, false)
            }
            drawPath(path, GLASS_EDGE, style = androidx.compose.ui.graphics.drawscope.Stroke(w))
        } else Modifier)) {
      val gl = androidx.compose.ui.graphics.rememberGraphicsLayer()
      // Vidrio líquido: con fondo (el del panel) o con cabecera (el reflejo de la imagen debajo, ver abajo).
      val pg = remember(gl) { PanelGlass(gl) }.takeIf { ThemeState.panelLiquid && (glassPanel || banner) && android.os.Build.VERSION.SDK_INT >= 31 }
      androidx.compose.runtime.CompositionLocalProvider(LocalPanelGlass provides pg) {
      Box {
        if (glassPanel) Box(Modifier.matchParentSize().clip(shape).recordPanelGlass(pg)) {
            PanelBackdrop()
            if (!ThemeState.panelSeeThrough) Box(Modifier.matchParentSize().background(PANEL_VEIL))
            else if (light && ThemeState.panelBackground != PanelBackground.CLEAR)
                Box(Modifier.matchParentSize().background(PANEL_VEIL.copy(alpha = 0.6f * (1f - ThemeState.panelSee / 160f))))
        }
        // Con cabecera, debajo de ella: el juego congelado y desenfocado si se congela al abrir (así el vidrio líquido
        // tiene algo detrás), con el color del panel encima; si no, solo el color. (Antes iba un reflejo de la imagen:
        // la imagen dos veces no quedaba bien.)
        val frozen = PanelFreeze.frame != null && ThemeState.freezesGame
        if (banner && (ThemeState.panelSeeThrough || pg != null || frozen)) Box(Modifier.matchParentSize().clip(shape).recordPanelGlass(pg)) {
            if (frozen) FrozenGame(ThemeState.panelBlur)
            Box(Modifier.matchParentSize().background(if (frozen) body.copy(alpha = body.alpha * 0.55f) else body))
        }
        Column(Modifier.fillMaxSize().graphicsLayer { alpha = ui.fade }) {
            // Cabecera: la imagen o el GIF, fundida hacia abajo. De fondo, sin ese espacio arriba.
            // La imagen misma se vuelve transparente hacia abajo (máscara DstIn): así lo de abajo es exactamente el
            // fondo del panel. Antes se le pintaba encima el color del panel y, con transparencia, la imagen se
            // seguía viendo y quedaba un borde. Hasta 100 el fundido empieza más arriba; de 100 a 200 termina antes.
            if (banner && !ui.sub) {
                val f = ThemeState.panelFade.coerceIn(0, 200)
                val start = if (f <= 100) 1f - f / 100f else 0f
                val end = if (f <= 100) 1f else 1f - (f - 100) / 100f * 0.55f
                Box(Modifier.fillMaxWidth().height(ThemeState.panelHeaderH.dp).clip(RoundedCornerShape(topStart = 28.dp))
                    .graphicsLayer { compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.Offscreen }
                    .drawWithContent {
                        drawContent()
                        if (f > 0) drawRect(androidx.compose.ui.graphics.Brush.verticalGradient(
                            0f to Color.Black, start to Color.Black, (start + (end - start) * 0.5f) to Color.Black.copy(alpha = 0.45f), end to Color.Transparent),
                            blendMode = androidx.compose.ui.graphics.BlendMode.DstIn)
                    }) {
                    // Dibujada por Compose: la máscara del fundido no le llega a una vista nativa (ImageView).
                    PanelImage(Modifier.fillMaxSize().graphicsLayer {
                        alpha = if (ThemeState.panelSeeImage) 1f - ThemeState.panelSee / 100f * 0.85f else 1f
                    })
                }
            }
            // Un poco de aire entre la cabecera y el nombre (antes quedaban pegados).
            Column(Modifier.padding(horizontal = CARD_PAD).padding(top = if (banner && !ui.sub) 14.dp else 24.dp)) {
                PanelHeader(ui)
                if (!ui.sub && ui.stats) { Spacer(Modifier.height(12.dp)); PanelStats() }
                Spacer(Modifier.height(14.dp))
            }
            PanelGrid(ui, false, Modifier.weight(1f).fillMaxWidth().verticalScroll(scroll).padding(horizontal = CARD_PAD).padding(bottom = 12.dp),
                onPick, onSet) { r, top, h -> rowTops[r] = top to h }
            PanelFooter(ui, Modifier.align(Alignment.CenterHorizontally).padding(vertical = 12.dp))
        }
      }
      }
    }
}

/**
 * Las pestañas del panel lateral (índices de [items] por pestaña): lo rápido (brillo, volumen y lo del juego), pantalla y
 * conexión, recientes y Android. Solo las que tienen algo. En un submenú, una sola con todo.
 */
internal fun quickTabs(items: List<PanelItem>, sub: Boolean): List<List<Int>> = quickTabsMeta(items, sub).map { it.second }

/** Qué es cada pestaña del panel lateral (su nombre y su ícono en el riel). */
internal enum class QuickTab { PINNED, GAME, SCREEN, RECENT, SYSTEM, SUB }

/**
 * Primero "Fijados": el brillo, el volumen y lo que se fijó con X desde cualquier pestaña (así lo que más se usa está
 * siempre en el mismo lugar; también sigue en su pestaña). Después Juego, Pantalla, Recientes y Sistema. Solo las que
 * tienen algo. En un submenú, una sola con todo.
 */
internal fun quickTabsMeta(items: List<PanelItem>, sub: Boolean): List<Pair<QuickTab, List<Int>>> {
    if (sub) return listOf(QuickTab.SUB to items.indices.toList())
    val pinned = ThemeState.panelPinned
    val first = items.indices.filter { items[it].section == PanelRow.SLIDER || (items[it].tile in pinned && items[it].section != PanelRow.RECENT) }
    val groups = listOf(QuickTab.GAME to setOf(PanelRow.GAME), QuickTab.SCREEN to setOf(PanelRow.SCREEN),
        QuickTab.RECENT to setOf(PanelRow.RECENT), QuickTab.SYSTEM to setOf(PanelRow.SYSTEM, PanelRow.MENU))
    return (listOf(QuickTab.PINNED to first) + groups.map { (k, g) -> k to items.indices.filter { items[it].section in g } })
        .filter { it.second.isNotEmpty() }
}

/**
 * La pestaña abierta: la que se eligió ([PanelUi.tab]) si la fila elegida está en ella (lo fijado está en dos), o la
 * primera que la tenga.
 */
internal fun quickTabOf(ui: PanelUi, tabs: List<List<Int>>): Int =
    ui.tab.takeIf { it in tabs.indices && ui.sel in tabs[it] } ?: tabs.indexOfFirst { ui.sel in it }.coerceAtLeast(0)

/** ¿Se puede fijar en "Fijados"? (lo que tiene mosaico; no las barras ni las recientes, que van solas). */
internal fun PanelItem.pinnable() = tile != null && section != PanelRow.SLIDER && section != PanelRow.RECENT

/**
 * Las líneas de una pestaña: casi siempre una fila por ítem, pero una barra (brillo, volumen) y el botón que la sigue
 * (brillo automático, silencio) van juntos en la misma línea. ← → pasan de la barra a su botón.
 */
internal fun quickLines(items: List<PanelItem>, tab: List<Int>): List<List<Int>> = buildList {
    var k = 0
    while (k < tab.size) {
        val i = tab[k]; val next = tab.getOrNull(k + 1)
        if (items[i].level != null && next != null && items[next].section == PanelRow.SLIDER && items[next].level == null) { add(listOf(i, next)); k += 2 }
        else { add(listOf(i)); k++ }
    }
}

/** El ícono y el nombre de cada pestaña. */
private fun quickTabIcon(k: QuickTab): ImageVector = when (k) {
    QuickTab.PINNED -> DuoIcons.Pin
    QuickTab.GAME -> DuoIcons.Pad
    QuickTab.SCREEN -> DuoIcons.Tablet
    QuickTab.RECENT -> DuoIcons.Layers
    QuickTab.SYSTEM -> DuoIcons.Home
    QuickTab.SUB -> DuoIcons.Sliders
}

/**
 * Panel lateral, mezcla de las listas rápidas de Switch y Steam Deck (docs/maquetas/v6.html): arriba la imagen o el GIF
 * con la app, la hora, la batería y los datos fijados; a la izquierda pestañas con íconos (LB/RB las cambian, como en
 * toda la app) y a la derecha las filas de la pestaña (ícono en su pastilla, nombre y su estado: barra, interruptor o
 * valor). Sin títulos de sección. Abajo, los botones.
 */
@Composable
private fun QuickPanelCard(ui: PanelUi, modifier: Modifier, onPick: (Int) -> Unit, onSet: (Int, Float) -> Unit) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val dims = panelDims(ctx)
    val shape = RoundedCornerShape(topStart = 28.dp, bottomStart = 28.dp)
    val meta = quickTabsMeta(ui.items, ui.sub)
    val tabs = meta.map { it.second }
    val cur = quickTabOf(ui, tabs)
    if (ui.tab != cur) ui.tab = cur
    val rows = tabs.getOrNull(cur).orEmpty()
    val scroll = androidx.compose.foundation.rememberScrollState()
    // Al cambiar de pestaña, la lista vuelve arriba (cada fila elegida se trae a la vista sola: ver QuickRow).
    LaunchedEffect(cur) { scroll.scrollTo(0) }
    Surface(color = PANEL_BG, shape = shape, modifier = modifier.width(dims.width).fillMaxHeight()) {
        Column(Modifier.fillMaxSize().graphicsLayer { alpha = ui.fade }) {
            // Cabecera: la imagen o el GIF (si no es un submenú) con la app, la batería y la hora encima, arriba.
            Box(Modifier.fillMaxWidth().height(if (ui.sub) 70.dp else ThemeState.panelHeaderH.coerceIn(96, 150).dp)) {
                if (!ui.sub) {
                    PanelImage(Modifier.matchParentSize())
                    Box(Modifier.matchParentSize().background(androidx.compose.ui.graphics.Brush.verticalGradient(
                        0f to Color.Black.copy(alpha = 0.35f), 0.45f to Color.Transparent, 1f to PANEL_BG)))
                }
                Row(Modifier.fillMaxWidth().padding(horizontal = 22.dp, vertical = 16.dp), verticalAlignment = Alignment.Top) {
                    val ink = if (ui.sub) PANEL_FG else Color.White
                    // El nombre se corta con "…" y deja aire antes de la batería (un nombre largo llegaba hasta el %).
                    Text(ui.title, color = ink, fontSize = 20.sp, fontWeight = FontWeight.SemiBold, maxLines = 1,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, softWrap = false,
                        modifier = Modifier.weight(1f).padding(end = 14.dp))
                    if (!ui.sub) Column(horizontalAlignment = Alignment.End) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (ui.battery >= 0) {
                                BatteryGlyph(ui.battery, ui.charging, ui.bypass, ui.held, ink = Color.White); Spacer(Modifier.width(6.dp))
                                // El % solo si se quiere (Ajustes → Panel de juego → Qué se muestra).
                                if (ui.batteryPct) { Text("${ui.battery} %", color = ink, fontSize = 16.sp, fontWeight = FontWeight.Medium, maxLines = 1); Spacer(Modifier.width(12.dp)) }
                                else Spacer(Modifier.width(4.dp))
                            }
                            Text(ui.clock, color = ink, fontSize = 18.sp, fontWeight = FontWeight.Medium, maxLines = 1)
                        }
                        // Cuánto queda (o cuánto falta para llenarse), chico debajo de la batería.
                        ui.chargeLeft?.let {
                            Spacer(Modifier.height(2.dp))
                            Text(it, color = Color.White.copy(alpha = 0.8f), fontSize = 13.sp, maxLines = 1)
                        }
                    }
                }
            }
            // Los datos fijados (RAM, W…), en su propia fila debajo de la imagen y con aire (antes iban pegados o encima).
            if (!ui.sub && ui.stats) Box(Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(top = 12.dp, bottom = 8.dp)) { PanelStats() }
            Row(Modifier.weight(1f).fillMaxWidth()) {
                // Pestañas: íconos en pastillas; la abierta, rellena del acento. LB arriba y RB abajo: con ellos se cambian.
                // Pestañas: solo íconos en pastillas (con nombres quedaba muy ancho); la abierta, rellena del acento.
                if (tabs.size > 1) Column(Modifier.width(70.dp).fillMaxHeight().background(Color.Black.copy(alpha = if (light) 0.04f else 0.18f))
                    .padding(vertical = 12.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    KeyBadge("LB")
                    meta.forEachIndexed { t, (kind, idx) ->
                        val on = t == cur
                        // Con el foco en las pestañas (← desde la lista), la abierta lleva además un aro.
                        Box(Modifier.size(50.dp).clip(RoundedCornerShape(18.dp)).background(if (on) PANEL_ACCENT else Color.Transparent)
                            .then(if (on && ui.onTabs) Modifier.border(3.dp, PANEL_FG, RoundedCornerShape(18.dp)) else Modifier)
                            .clickable { idx.firstOrNull()?.let { ui.tab = t; ui.sel = it } }, contentAlignment = Alignment.Center) {
                            Icon(quickTabIcon(kind), null, Modifier.size(26.dp), tint = if (on) ON_TILE_ON else PANEL_MUTED)
                        }
                    }
                    KeyBadge("RB")
                }
                Column(Modifier.weight(1f).fillMaxHeight().verticalScroll(scroll).padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    quickLines(ui.items, rows).forEach { line ->
                        val i = line[0]
                        val selRow = !ui.onTabs && i == ui.sel
                        if (line.size == 1) QuickRow(ui.items[i], selRow, ui.editing && selRow, { onPick(i) }) { onSet(i, it) }
                        else Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Box(Modifier.weight(1f)) { QuickRow(ui.items[i], selRow, ui.editing && selRow, { onPick(i) }) { onSet(i, it) } }
                            val j = line[1]
                            QuickSideButton(ui.items[j], !ui.onTabs && j == ui.sel) { onPick(j) }
                        }
                    }
                    // "Fijados" sin nada fijado todavía: cómo se fija.
                    if (meta.getOrNull(cur)?.first == QuickTab.PINNED && rows.none { ui.items[it].pinnable() }) {
                        Spacer(Modifier.height(10.dp))
                        Row(Modifier.padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(DuoIcons.Pin, null, Modifier.size(18.dp), tint = PANEL_MUTED)
                            Spacer(Modifier.width(8.dp))
                            ButtonHints(tr("X en cualquier botón lo fija aquí", "X on any button pins it here"), PANEL_MUTED, fontSize = 13)
                        }
                    }
                }
            }
            PanelFooter(ui, Modifier.align(Alignment.End).padding(horizontal = 22.dp, vertical = 14.dp), compact = true)
        }
    }
}

/**
 * Una fila del panel lateral: el ícono en su pastilla redondeada, el nombre y a la derecha su estado: una barra (brillo,
 * volumen), un interruptor si está encendido o apagado, o un valor corto. Elegida: fondo suave con el borde del acento.
 */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun QuickRow(item: PanelItem, selected: Boolean, editing: Boolean, onClick: () -> Unit, onSet: (Float) -> Unit) {
    val shape = RoundedCornerShape(20.dp)
    val edge = if (item.danger) Color(0xFFE5484D) else PANEL_ACCENT
    // La elegida se trae a la vista (antes la lista no seguía al cursor y la última de una pestaña quedaba cortada).
    val bring = remember { androidx.compose.foundation.relocation.BringIntoViewRequester() }
    LaunchedEffect(selected) { if (selected) runCatching { bring.bringIntoView() } }
    // Filas un poco más bajas (antes 58): caben más sin bajar.
    Row(Modifier.fillMaxWidth().height(50.dp).bringIntoViewRequester(bring).clip(shape)
        .background(if (selected) PANEL_FG.copy(alpha = 0.08f) else Color.Transparent)
        .then(if (selected) Modifier.border(if (editing) 3.dp else 2.5.dp, edge, shape) else Modifier)
        .clickable(enabled = item.enabled, onClick = onClick).padding(start = 8.dp, end = 12.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(36.dp).clip(RoundedCornerShape(12.dp)).background(if (item.active) PANEL_ACCENT else PANEL_FG.copy(alpha = 0.08f)),
            contentAlignment = Alignment.Center) {
            if (item.appIcon != null) androidx.compose.foundation.Image(item.appIcon, null, Modifier.size(30.dp).clip(RoundedCornerShape(9.dp)))
            else Icon(DuoIcons.duo(item.icon), null, Modifier.size(24.dp), tint = if (item.active) ON_TILE_ON else PANEL_FG)
        }
        Spacer(Modifier.width(14.dp))
        if (item.level != null) {
            // Brillo, volumen: la barra ocupa la fila (A entra y ← → la mueven; con el dedo se arrastra). Con el brillo
            // automático, Android no dice el nivel real (el ajuste guardado queda bajo y la barra se iba al mínimo): la
            // barra lleva al lado una pastilla "Auto" (sin atenuarla: atenuada parecía que no se podía mover); moverla
            // apaga el automático y la pastilla se va.
            val auto = item.sub?.startsWith("Auto") == true
            QuickSlider(item.level, Modifier.weight(1f), onSet)
            if (auto) {
                Spacer(Modifier.width(10.dp))
                Text("Auto", Modifier.clip(RoundedCornerShape(10.dp)).background(PANEL_ACCENT.copy(alpha = 0.22f))
                    .padding(horizontal = 8.dp, vertical = 3.dp), color = PANEL_FG, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            }
        } else {
            Text(item.label, color = PANEL_FG.copy(alpha = if (item.enabled) 1f else 0.5f), fontSize = 17.sp, fontWeight = FontWeight.Medium,
                maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            // El valor solo si es corto y es un estado (no las combinaciones tipo "Guía + LT": esas van en la línea de abajo).
            // Fijado: una chinche chica al lado del estado.
            if (item.pinnable() && item.tile in ThemeState.panelPinned) {
                Icon(DuoIcons.Pin, null, Modifier.size(15.dp), tint = PANEL_MUTED); Spacer(Modifier.width(8.dp))
            }
            val value = item.sub?.takeIf { it.length <= 16 && '+' !in it && !item.danger }
            if (value != null) Text(value, color = PANEL_MUTED, fontSize = 15.sp, maxLines = 1)
            else if (item.danger) Text(item.sub.orEmpty(), color = Color(0xFFE5484D), fontSize = 14.sp, maxLines = 1)
            else if (item.active) Box(Modifier.size(10.dp).clip(RoundedCornerShape(5.dp)).background(PANEL_ACCENT))
        }
    }
}

/**
 * Barra horizontal gruesa con perilla (brillo, volumen). La perilla se ubica por posición (de 0 a 1 en lo que mide la
 * barra menos la perilla): antes iba al final de un tramo del ancho del nivel y en el mínimo se aplastaba en una raya.
 */
@Composable
private fun QuickSlider(level: Float, modifier: Modifier, onSet: (Float) -> Unit) {
    var w by remember { mutableIntStateOf(1) }
    val knob = 26.dp
    BoxWithConstraints(modifier.height(30.dp).onSizeChanged { w = it.width.coerceAtLeast(1) }
        .pointerInput(Unit) { detectTapGestures { onSet(it.x / w) } }
        .pointerInput(Unit) { detectHorizontalDragGestures { ch, _ -> onSet(ch.position.x / w) } },
        contentAlignment = Alignment.CenterStart) {
        val l = level.coerceIn(0f, 1f)
        Box(Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(5.dp)).background(PANEL_FG.copy(alpha = 0.15f)))
        Box(Modifier.width(knob / 2 + (maxWidth - knob) * l).height(10.dp).clip(RoundedCornerShape(5.dp)).background(PANEL_ACCENT))
        Box(Modifier.offset(x = (maxWidth - knob) * l).size(knob).clip(RoundedCornerShape(13.dp)).background(Color.White)
            .border(4.dp, PANEL_ACCENT, RoundedCornerShape(13.dp)))
    }
}

/** El botón al lado de una barra (brillo automático, silencio): solo su ícono, relleno del acento si está encendido. */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun QuickSideButton(item: PanelItem, selected: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(20.dp)
    val bring = remember { androidx.compose.foundation.relocation.BringIntoViewRequester() }
    LaunchedEffect(selected) { if (selected) runCatching { bring.bringIntoView() } }
    Box(Modifier.size(58.dp).bringIntoViewRequester(bring).clip(shape)
        .background(if (item.active) PANEL_ACCENT else PANEL_FG.copy(alpha = 0.08f))
        .then(if (selected) Modifier.border(2.5.dp, PANEL_ACCENT.takeIf { !item.active } ?: PANEL_FG, shape) else Modifier)
        .clickable(onClick = onClick), contentAlignment = Alignment.Center) {
        Icon(DuoIcons.duo(item.icon), item.label, Modifier.size(26.dp), tint = if (item.active) ON_TILE_ON else PANEL_FG)
    }
}

/** Insignia de un botón del control (LB, RB) en el panel. */
@Composable
private fun KeyBadge(k: String) {
    Box(Modifier.height(24.dp).widthIn(min = 38.dp).clip(RoundedCornerShape(12.dp)).background(PANEL_FG.copy(alpha = 0.85f))
        .padding(horizontal = 6.dp), contentAlignment = Alignment.Center) {
        Text(k, color = PANEL_BG.copy(alpha = 1f), fontSize = 12.sp, fontWeight = FontWeight.Bold)
    }
}

/**
 * Encabezado, igual al centro y en el lateral. Arriba: la app al frente (o el submenú), que se corta con "…" si es
 * larga, y a la derecha una píldora con la batería y la hora (siempre a la vista). Abajo, más chico: el modo del G9 y
 * lo que queda de batería o falta para cargar. En un submenú, solo el título.
 */
@Composable
private fun PanelHeader(ui: PanelUi) {
    Column(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(ui.title, color = PANEL_FG, fontSize = 19.sp, style = LABEL_STYLE, fontWeight = FontWeight.SemiBold, maxLines = 1,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            if (!ui.sub) {
                Spacer(Modifier.width(10.dp))
                Row(Modifier.clip(RoundedCornerShape(12.dp)).glassBg(tileColor, 12.dp).padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    if (ui.battery >= 0) {
                        BatteryGlyph(ui.battery, ui.charging, ui.bypass, ui.held)
                        Spacer(Modifier.width(6.dp))
                        Text("${ui.battery} %", color = PANEL_FG, fontSize = 14.sp, fontWeight = FontWeight.Medium, maxLines = 1)
                        Spacer(Modifier.width(10.dp))
                    }
                    Text(ui.clock, color = PANEL_FG, fontSize = 14.sp, fontWeight = FontWeight.Medium, maxLines = 1)
                }
            }
        }
        if (!ui.sub && (ui.mode != null || ui.chargeLeft != null)) {
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                ui.mode?.let { m ->
                    Row(Modifier.clip(RoundedCornerShape(8.dp)).background(tileColor).padding(horizontal = 7.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.VideogameAsset, null, Modifier.size(13.dp), tint = PANEL_MUTED)
                        Spacer(Modifier.width(4.dp))
                        Text(m, color = PANEL_MUTED, fontSize = 12.sp, maxLines = 1)
                    }
                    Spacer(Modifier.width(8.dp))
                }
                ui.chargeLeft?.let { Text(it, color = PANEL_MUTED, fontSize = 13.sp, style = LABEL_STYLE, maxLines = 1,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis) }
            }
        }
    }
}
/**
 * Desplaza la grilla para que lo elegido quede a la vista, solo cuando cambia lo elegido (no con cada actualización:
 * si no, al deslizar con el dedo volvía a lo elegido). [rowTops]: dónde empieza y cuánto mide cada fila.
 */
@Composable
private fun BringSelected(ui: PanelUi, scroll: androidx.compose.foundation.ScrollState, rowTops: Map<Int, Pair<Int, Int>>) {
    LaunchedEffect(ui.sel) {
        val r = panelRows(ui.items).indexOfFirst { ui.sel in it }
        val (top, h) = rowTops[r] ?: return@LaunchedEffect
        val view = scroll.viewportSize
        val margin = 40
        when {
            top - margin < scroll.value -> scroll.animateScrollTo((top - margin).coerceAtLeast(0))
            top + h + margin > scroll.value + view -> scroll.animateScrollTo(top + h + margin - view)
        }
    }
}

/**
 * La grilla: barras y mosaicos por sección, con su nombre chico. [fixed]: forma fija, las filas se reparten el alto.
 * [onRow] avisa dónde quedó cada fila (el panel lateral la usa para desplazarse hasta lo elegido).
 */
@Composable
private fun PanelGrid(ui: PanelUi, fixed: Boolean, modifier: Modifier, onPick: (Int) -> Unit, onSet: (Int, Float) -> Unit,
                      onRow: ((Int, Int, Int) -> Unit)? = null) {
    val rows = panelRows(ui.items)
    Column(modifier, verticalArrangement = if (fixed) Arrangement.Center else Arrangement.Top) {
        rows.forEachIndexed { r, row ->
            val section = ui.items[row[0]].section
            // Un poco más de aire entre secciones (barras, juego, Android) que entre filas, y su nombre chico (no en
            // los submenús, que tienen una sola sección).
            val newSection = r == 0 || ui.items[rows[r - 1][0]].section != section
            if (r > 0) Spacer(Modifier.height(if (newSection) 14.dp else GAP))
            if (newSection && !ui.sub && section != PanelRow.SLIDER) {
                Text(when (section) {
                    PanelRow.GAME -> tr("Juego", "Game")
                    PanelRow.RECENT -> tr("Recientes", "Recent") + (ui.recentInfo?.let { "   ‹ $it ›" } ?: "")
                    PanelRow.SCREEN -> tr("Pantalla y conexión", "Screen and connection")
                    else -> "Android"
                }.let { if (ThemeState.panelClassic) it else it.uppercase() }, color = PANEL_MUTED, fontSize = if (ThemeState.panelClassic) 12.sp else 11.sp,
                    fontWeight = FontWeight.SemiBold, letterSpacing = if (ThemeState.panelClassic) 0.sp else 1.2.sp, style = LABEL_STYLE,
                    modifier = Modifier.padding(start = 6.dp, bottom = 6.dp))
            }
            // Cada fila llena el ancho: los mosaicos se reparten el espacio (sin huecos al final). Con forma fija,
            // las filas de mosaicos se reparten también el alto.
            val stretch = fixed && !ui.sub && section != PanelRow.SLIDER
            Row(Modifier.fillMaxWidth().then(if (stretch) Modifier.weight(1f, fill = false).heightIn(min = 48.dp, max = 92.dp) else Modifier)
                .then(if (onRow != null) Modifier.onGloballyPositioned { onRow(r, it.positionInParent().y.toInt(), it.size.height) } else Modifier)
                // Recientes: deslizar a los lados pasa a las siguientes.
                .then(if (section == PanelRow.RECENT && ui.recentInfo != null) Modifier.pointerInput(Unit) {
                    var acc = 0f
                    detectHorizontalDragGestures(onDragStart = { acc = 0f }, onDragEnd = {
                        if (kotlin.math.abs(acc) > 60f) ui.page?.invoke(if (acc < 0) 1 else -1)
                    }) { _, d -> acc += d }
                } else Modifier),
                horizontalArrangement = Arrangement.spacedBy(GAP)) {
                row.forEach { i ->
                    val item = ui.items[i]
                    when {
                        section != PanelRow.SLIDER -> PanelTile(item, i == ui.sel,
                            Modifier.weight(1f).then(if (stretch) Modifier.fillMaxHeight() else Modifier.height(TILE_H))) { onPick(i) }
                        item.level != null -> PanelSlider(item, i == ui.sel, ui.editing && i == ui.sel, Modifier.weight(1f)) { onSet(i, it) }
                        else -> PanelToggle(item, i == ui.sel) { onPick(i) }
                    }
                }
                // Recientes con menos que las columnas: los mosaicos quedan del ancho de los demás.
                if (section == PanelRow.RECENT && row.size < COLUMNS) Spacer(Modifier.weight((COLUMNS - row.size).toFloat()))
            }
        }
    }
}

/** La línea de abajo: qué hace cada botón ahora (o lo propio del submenú). */
@Composable
private fun PanelFooter(ui: PanelUi, modifier: Modifier, compact: Boolean = false) {
    // Los botones dibujados (como la barra de abajo de la app), no escritos: "A elegir · B cerrar" → insignias A y B.
    // [compact] (panel lateral): solo los botones con una o dos palabras; las frases largas se cortaban.
    // Panel lateral: X fija o quita lo elegido de "Fijados". Va antes de B (al final se cortaba y no se veía).
    val cur = ui.items.getOrNull(ui.sel)
    val pin = if (compact && !ui.onTabs && !ui.editing && !ui.sub && cur?.pinnable() == true)
        (if (cur.tile in ThemeState.panelPinned) tr("X quitar", "X unpin") else tr("X fijar", "X pin")) else null
    val base = (if (ui.onTabs) tr("A entrar · B cerrar", "A enter · B close")
        else ui.items.getOrNull(ui.sel)?.takeIf { ui.editing }?.hint
            ?: ui.items.getOrNull(ui.sel)?.takeIf { !ui.sub }?.foot
            // En el selector de apps (encabezado corto) va lo suyo: X cierra, no Y.
            ?: ui.items.getOrNull(ui.sel)?.takeIf { it.section == PanelRow.RECENT && !ui.sub }?.let {
                tr("A volver · Y cerrar · B salir", "A resume · Y close · B exit") }
            ?: ui.footer ?: if (ui.sub) tr("A elegir · B volver", "A select · B back")
            else tr("A elegir · B cerrar", "A select · B close"))
    // A, Y, luego X y al final B (así B, que siempre es igual, es lo que se corta si no cabe).
    val text = if (pin == null) base else base.split(" · ").let { ps ->
        val b = ps.filter { it.trim().startsWith("B ") }
        (ps - b.toSet() + pin + b).joinToString(" · ")
    }
    ButtonHints(text, PANEL_FG, modifier, fontSize = if (compact) 14 else 12, compact = compact)
}

/**
 * Mini monitor del panel: RAM libre, consumo (ahora y el promedio del último minuto), la CPU y la temperatura de la
 * batería. Se actualiza cada 2 s mientras el panel está abierto (el resto del panel, cada 1,5 s: ver `live`).
 */
@Composable
internal fun PanelStats() {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    var tick by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) { while (true) { kotlinx.coroutines.delay(2000); tick++ } }
    val ram = remember(tick) { Memory.info(ctx) }
    val w = remember(tick) { ZuiBattery.watts(ctx) }
    val plugged = remember(tick) { ZuiBattery.plugged(ctx) }
    val cpu = remember(tick) { Stats.cpuMhz() }
    val temp = remember(tick) { Stats.batteryTemp(ctx) }
    if (ThemeState.panelStatItems.isEmpty()) return
    // Lateral (angosto): en 2 × 2.
    @OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
    FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(GAP), verticalArrangement = Arrangement.spacedBy(GAP),
        maxItemsInEachRow = if (ThemeState.panelSide) 2 else 4) {
        // Solo lo elegido (Panel → Qué se muestra), en este orden.
        val show = ThemeState.panelStatItems
        if (PanelStat.RAM in show) StatChip(Icons.Outlined.Memory, Memory.gb(ram.freeBytes), tr("RAM libre", "Free RAM"), Modifier.weight(1f))
        // En bypass la batería casi no da ni recibe nada (los watts saldrían ~0): el enchufe y "Bypass".
        val bypass = plugged && ZuiBattery.bypassNow == true && Shell.state == Shell.State.READY
        // Enchufada sin cargar (límite de ZUI o el propio, llena): lo que entra es ~0, se dice por qué.
        val status = remember(tick) { ctx.registerReceiver(null, android.content.IntentFilter(android.content.Intent.ACTION_BATTERY_CHANGED)) }
        val held = plugged && !bypass && status?.getIntExtra(android.os.BatteryManager.EXTRA_STATUS, 0) != android.os.BatteryManager.BATTERY_STATUS_CHARGING
        if (PanelStat.POWER !in show) Unit
        else if (bypass) StatChip(Icons.Outlined.Power, "Bypass", tr("Activo", "On"), Modifier.weight(1f))
        else if (held) StatChip(Icons.Outlined.Power, ZuiBattery.heldLabel(ctx, status?.getIntExtra(android.os.BatteryManager.EXTRA_LEVEL, 0) ?: 0),
            tr("Sin cargar", "Not charging"), Modifier.weight(1f))
        else StatChip(Icons.Outlined.Bolt, w?.let { (if (plugged) "+" else "") + "%.1f W".format(it) } ?: "—",
            PowerLog.recentAvg?.takeIf { !plugged }?.let { tr("prom. %.1f W", "avg %.1f W").format(it) } ?: if (plugged) tr("Entra", "Charging") else tr("Consumo", "Draw"),
            Modifier.weight(1f))
        if (PanelStat.CPU in show) StatChip(Icons.Outlined.Speed, Stats.cpuText(cpu), "CPU", Modifier.weight(1f))
        if (PanelStat.TEMP in show) StatChip(Icons.Outlined.Thermostat, temp?.let { "%.0f °C".format(it) } ?: "—", tr("Batería", "Battery"), Modifier.weight(1f))
        if (PanelStat.HZ in show) StatChip(Icons.Outlined.DisplaySettings, RefreshRate.current(ctx)?.let { "$it Hz" } ?: "—", tr("Pantalla", "Screen"), Modifier.weight(1f))
    }
}

@Composable
internal fun StatChip(icon: ImageVector, value: String, label: String, modifier: Modifier) {
    Row(modifier.clip(RoundedCornerShape(16.dp)).glassBg(tileColor, 16.dp).padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, Modifier.size(18.dp), tint = PANEL_ACCENT)
        Spacer(Modifier.width(10.dp))
        Column {
            Text(value, color = PANEL_FG, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
            Text(label, color = PANEL_MUTED, fontSize = 11.sp, maxLines = 1)
        }
    }
}

/** Ícono de batería como el de la barra de Android: se llena con el nivel; rayo si carga, enchufe si está enchufada sin cargar (límite, bypass). */
@Composable
internal fun BatteryGlyph(level: Int, charging: Boolean, bypass: Boolean, held: Boolean = false,
    /** En la app (fuera del panel): el color del contorno y del relleno, y el acento de la app. */
    ink: Color? = null, accent: Color? = null) {
    val low = level <= 15 && !charging && !bypass
    val muted = ink?.copy(alpha = 0.7f) ?: PANEL_MUTED
    val fill = ink ?: PANEL_FG
    val on = accent ?: TILE_ON
    androidx.compose.foundation.Canvas(Modifier.size(width = 26.dp, height = 13.dp)) {
        val stroke = 1.5.dp.toPx()
        val nub = 2.5.dp.toPx()
        val body = androidx.compose.ui.geometry.Size(size.width - nub, size.height)
        val r = androidx.compose.ui.geometry.CornerRadius(3.dp.toPx())
        drawRoundRect(muted, size = body, cornerRadius = r, style = androidx.compose.ui.graphics.drawscope.Stroke(stroke))
        drawRoundRect(muted, topLeft = androidx.compose.ui.geometry.Offset(body.width, size.height * 0.3f),
            size = androidx.compose.ui.geometry.Size(nub, size.height * 0.4f), cornerRadius = androidx.compose.ui.geometry.CornerRadius(1.dp.toPx()))
        val pad = stroke + 1.dp.toPx()
        val inner = androidx.compose.ui.geometry.Size((body.width - 2 * pad) * level.coerceIn(0, 100) / 100f, body.height - 2 * pad)
        drawRoundRect(if (low) Color(0xFFFF6B6B) else if (charging || bypass) on else fill,
            topLeft = androidx.compose.ui.geometry.Offset(pad, pad), size = inner, cornerRadius = androidx.compose.ui.geometry.CornerRadius(1.5.dp.toPx()))
        if (charging) {
            // Rayo al centro, con borde oscuro para que se vea sobre el relleno.
            val cx = body.width / 2; val h = body.height
            val bolt = androidx.compose.ui.graphics.Path().apply {
                moveTo(cx + h * 0.10f, h * 0.12f); lineTo(cx - h * 0.22f, h * 0.56f); lineTo(cx - h * 0.02f, h * 0.56f)
                lineTo(cx - h * 0.10f, h * 0.88f); lineTo(cx + h * 0.22f, h * 0.44f); lineTo(cx + h * 0.02f, h * 0.44f); close()
            }
            drawPath(bolt, PANEL_BG, style = androidx.compose.ui.graphics.drawscope.Stroke(stroke))
            drawPath(bolt, Color.White)
        } else if (held || bypass) {
            // Enchufe al centro (como la barra de Android con el límite de carga): dos patas y el cuerpo.
            val cx = body.width / 2; val h = body.height
            val plug = androidx.compose.ui.graphics.Path().apply {
                addRect(androidx.compose.ui.geometry.Rect(cx - h * 0.18f, h * 0.14f, cx - h * 0.08f, h * 0.38f))
                addRect(androidx.compose.ui.geometry.Rect(cx + h * 0.08f, h * 0.14f, cx + h * 0.18f, h * 0.38f))
                addRoundRect(androidx.compose.ui.geometry.RoundRect(cx - h * 0.28f, h * 0.36f, cx + h * 0.28f, h * 0.70f,
                    androidx.compose.ui.geometry.CornerRadius(h * 0.10f)))
                addRect(androidx.compose.ui.geometry.Rect(cx - h * 0.06f, h * 0.68f, cx + h * 0.06f, h * 0.88f))
            }
            drawPath(plug, PANEL_BG, style = androidx.compose.ui.graphics.drawscope.Stroke(stroke))
            drawPath(plug, Color.White)
        }
    }
}

/** Botón pequeño al lado de una barra (brillo automático, silencio): encendido = en color de acento. */
@Composable
internal fun PanelToggle(item: PanelItem, selected: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(26.dp)
    Box(
        Modifier.size(52.dp).clip(shape).then(if (item.active) Modifier.background(TILE_ON) else Modifier.glassBg(tileColor, 26.dp))
            .then(if (selected) Modifier.border(2.5.dp, SELECTED, shape) else Modifier).clickable(enabled = !LocalPanelInert.current, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(item.icon, item.label, Modifier.size(22.dp), tint = if (item.active) ON_TILE_ON else PANEL_FG)
    }
}

/** Mosaico: ícono, nombre y estado; encendido = en color de acento. Toma el ancho que le da su fila. Mantenerlo con
 *  el dedo hace lo mismo que Y (la otra acción: cerrar una reciente, encender o apagar el WiFi). */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
internal fun PanelTile(item: PanelItem, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    if (!ThemeState.panelClassic) return BadgeTile(item, selected, modifier, onClick)
    val fg = if (item.danger) Color.White else if (item.active) ON_TILE_ON else PANEL_FG
    Surface(
        color = if (item.danger) Color(0xFFE5484D) else if (item.active) TILE_ON else tileColor, shape = RoundedCornerShape(22.dp),
        border = if (selected) BorderStroke(2.5.dp, SELECTED) else if (glassPanel && !item.active) BorderStroke(1.dp, GLASS_EDGE) else null,
        modifier = modifier.clip(RoundedCornerShape(22.dp))
            .combinedClickable(enabled = !LocalPanelInert.current, onClick = onClick, onLongClick = item.alt)
            .graphicsLayer { alpha = if (item.enabled) 1f else 0.45f }
    ) {
        Row(Modifier.padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            if (item.appIcon != null) androidx.compose.foundation.Image(item.appIcon, null, Modifier.size(30.dp).clip(RoundedCornerShape(8.dp)))
            else Icon(item.icon, null, Modifier.size(24.dp), tint = fg)
            Spacer(Modifier.width(12.dp))
            Column {
                Text(item.label, color = fg, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                item.sub?.let {
                    Text(it, color = fg.copy(alpha = 0.72f), fontSize = 12.sp, maxLines = 1,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                }
            }
        }
    }
}

/**
 * Mosaico nuevo, más de consola (como el centro de control de la PS5 o el acceso rápido del Steam Deck): el
 * mosaico queda sobrio y el ícono va en una insignia; encendido, solo la insignia toma el color de acento (y el
 * estado se tiñe); en rojo lo que espera confirmación. Texto en peso medio.
 */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun BadgeTile(item: PanelItem, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(16.dp)
    val danger = item.danger
    val liquid = LocalPanelGlass.current != null && !danger
    Surface(
        color = if (danger) Color(0xFFE5484D).copy(alpha = 0.9f) else if (liquid) Color.Transparent else tileColor, shape = shape,
        border = if (selected) BorderStroke(2.dp, SELECTED) else if (glassPanel) BorderStroke(1.dp, GLASS_EDGE) else null,
        modifier = modifier.clip(shape)
            .combinedClickable(enabled = !LocalPanelInert.current, onClick = onClick, onLongClick = item.alt)
            .graphicsLayer { alpha = if (item.enabled) 1f else 0.45f }
    ) {
      Box {
        // Vidrio líquido: el fondo del panel desenfocado detrás, con el tinte del mosaico más suave encima.
        if (liquid) { LiquidBehind(16.dp); Box(Modifier.matchParentSize().background(tileColor.copy(alpha = tileColor.alpha * ThemeState.panelLiquidParams.tint / 100f))) }
        Row(Modifier.fillMaxSize().padding(horizontal = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            if (item.appIcon != null) androidx.compose.foundation.Image(item.appIcon, null, Modifier.size(36.dp).clip(RoundedCornerShape(10.dp)))
            else Box(
                Modifier.size(36.dp).clip(RoundedCornerShape(11.dp))
                    .background(when { danger -> Color.White.copy(alpha = 0.2f); item.active -> TILE_ON; else -> PANEL_FG.copy(alpha = 0.13f) }),
                contentAlignment = Alignment.Center
            ) { Icon(item.icon, null, Modifier.size(20.dp), tint = when { danger -> Color.White; item.active -> ON_TILE_ON; else -> PANEL_FG.copy(alpha = 0.85f) }) }
            Spacer(Modifier.width(10.dp))
            Column {
                Text(item.label, color = if (danger) Color.White else PANEL_FG, fontSize = 14.sp, fontWeight = FontWeight.Medium, maxLines = 1,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                item.sub?.let {
                    Text(it, color = if (danger) Color.White.copy(alpha = 0.85f) else if (item.active) TILE_ON else PANEL_MUTED, fontSize = 12.sp, maxLines = 1,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                }
            }
        }
      }
    }
}

/**
 * Barra de brillo o volumen, como la de los ajustes rápidos: se llena con el nivel. Con el dedo se toca o se
 * arrastra; con el control, A la activa (se ve más intensa) y ← → la mueven.
 */
@Composable
internal fun PanelSlider(item: PanelItem, selected: Boolean, editing: Boolean, modifier: Modifier, onSet: (Float) -> Unit) {
    val shape = RoundedCornerShape(26.dp)
    Box(
        modifier.height(52.dp).clip(shape).glassBg(tileColor, 26.dp)
            .then(if (selected) Modifier.border(2.5.dp, SELECTED, shape) else Modifier)
            .pointerInput(Unit) { detectTapGestures { onSet(it.x / size.width) } }
            .pointerInput(Unit) { detectHorizontalDragGestures { change, _ -> onSet(change.position.x / size.width) } }
    ) {
        // En 0 la barra queda vacía (antes quedaba un trozo pintado, como si no hubiera bajado del todo).
        val lv = (item.level ?: 0f).coerceIn(0f, 1f)
        if (lv > 0f) Box(Modifier.fillMaxHeight().fillMaxWidth(lv.coerceAtLeast(0.08f)).clip(shape)
            .background(if (editing) PANEL_ACCENT else TILE_ON.copy(alpha = 0.55f)))
        Row(Modifier.fillMaxSize().padding(horizontal = 18.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(item.icon, null, Modifier.size(22.dp), tint = PANEL_FG)
            Spacer(Modifier.width(10.dp))
            Text(item.label, color = PANEL_FG, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            item.sub?.let { Text(it, color = PANEL_FG.copy(alpha = 0.85f), fontSize = 13.sp) }
        }
    }
}

