package io.github.sudodiego.g9control

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.outlined.*
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.animation.core.animateFloat
import androidx.compose.ui.draw.drawBehind
import androidx.compose.foundation.border
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.animation.togetherWith
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Una cosa de la app que se puede abrir: una página entera o solo sus partes [parts] (los títulos de sus secciones).
 * [id] es fijo (se guarda en lo fijado en Inicio o en el dock); [icon], el de su mosaico.
 */
class Entry(val label: () -> String, val page: Page, val id: String, val icon: ImageVector, val parts: (() -> Set<String>)? = null)

private fun part(es: String, en: String): () -> Set<String> = { setOf(tr(es, en)) }

/**
 * Lo que tiene cada categoría, en orden. Cada línea abre una sola cosa. Lo del G9, solo si la app vio uno.
 */
fun entriesFor(s: AppState, sec: Section): List<Entry> = when (sec) {
    Section.HOME -> emptyList()
    Section.GAMES -> listOf(
        Entry({ tr("Biblioteca", "Library") }, Page.GAMES, "library", Icons.Outlined.SportsEsports),
        Entry({ tr("Hz en juegos", "Refresh rate in games") }, Page.GAMEPANEL, "hz", Icons.Outlined.DisplaySettings, part("Hz en juegos", "Refresh rate in games")),
        Entry({ "Game Assistant" }, Page.GAMEPANEL, "ga", Icons.Outlined.Tune) { setOf("Game Assistant") },
        Entry({ tr("Logros sin internet", "Offline achievements") }, Page.GAMEPANEL, "achievements", Icons.Outlined.Star, part("Logros sin internet", "Offline achievements")),
    )
    Section.PANEL -> listOf(
        Entry({ tr("Panel de juego", "Game panel") }, Page.PANEL, "panel", Icons.Outlined.Dashboard),
        Entry({ tr("Capturas y monitor", "Screenshots and monitor") }, Page.CAPTURES, "captures", Icons.Outlined.Screenshot),
    )
    Section.CONTROLS -> listOf(
        Entry({ tr("Botón guía", "Guide button") }, Page.CONTROLS, "guide", Icons.Outlined.Home, part("Botón guía", "Guide button")),
        Entry({ tr("Combinaciones", "Button combos") }, Page.CONTROLS, "combos", Icons.Outlined.Gamepad, part("Combinaciones", "Button combos")),
        Entry({ tr("Botones de volumen", "Volume buttons") }, Page.CONTROLS, "volume", Icons.AutoMirrored.Outlined.VolumeUp, part("Botones de volumen", "Volume buttons")),
        Entry({ tr("Probar control", "Test controller") }, Page.TEST, "test", Icons.Outlined.TouchApp),
    ) + (if (PadLights.devices().isEmpty()) emptyList() else listOf(
        // Solo con un control que deje cambiar su luz (el G8+ y otros tipo DualShock) conectado.
        Entry({ tr("Luz del control", "Controller light") }, Page.CONTROLS, "pad_light", Icons.Outlined.Lightbulb, part("Luz del control", "Controller light")),
    )) + if (!s.g9Known) emptyList() else listOf(
        Entry({ "Legion G9" }, Page.HOME, "g9", Icons.Outlined.VideogameAsset),
        Entry({ tr("Cambio de modo", "Mode switching") }, Page.AUTO, "g9_auto", Icons.Outlined.SwapHoriz),
        Entry({ tr("Luces", "Lights") }, Page.LIGHTS, "g9_lights", Icons.Outlined.Lightbulb),
        Entry({ tr("Sticks", "Sticks") }, Page.STICKS, "g9_sticks", Icons.Outlined.OpenWith),
        Entry({ tr("Vibración", "Vibration") }, Page.VIBRATION, "g9_vibration", Icons.Outlined.Vibration),
        Entry({ tr("Traseros", "Paddles") }, Page.BACK, "g9_back", Icons.Outlined.FlipToBack),
        Entry({ tr("Preferencias del G9", "G9 preferences") }, Page.G9_PREFS, "g9_prefs", Icons.Outlined.SettingsSuggest),
    )
    Section.SYSTEM -> listOf(
        Entry({ tr("Batería", "Battery") }, Page.BATTERY, "battery", Icons.Outlined.BatteryFull) { setOf(tr("Batería", "Battery"), tr("Ahora", "Now")) },
        Entry({ tr("Avisos de batería", "Battery notices") }, Page.BATTERY, "battery_notices", Icons.Outlined.Notifications, part("Avisos de batería", "Battery notices")),
        Entry({ tr("Uso", "Usage") }, Page.USAGE, "usage", Icons.Outlined.Insights),
        Entry({ tr("Pantalla", "Screen") }, Page.SCREEN, "screen", Icons.Outlined.TabletAndroid),
    )
    Section.SETTINGS -> listOf(
        Entry({ tr("Apariencia", "Appearance") }, Page.DIAGNOSTICS, "appearance", Icons.Outlined.Palette, part("Apariencia", "Appearance")),
        Entry({ tr("General", "General") }, Page.DIAGNOSTICS, "general", Icons.Outlined.Settings, part("General", "General")),
        Entry({ tr("Permisos", "Permissions") }, Page.DIAGNOSTICS, "permissions", Icons.Outlined.VerifiedUser, part("Permisos", "Permissions")),
    )
}

/** Todo lo que se puede abrir, para buscar por [Entry.id]. */
fun allEntries(s: AppState): List<Entry> = Section.entries.flatMap { entriesFor(s, it) }

/** Una parte de Ajustes: la página y, si es solo una parte de ella, los títulos de esas secciones (null = toda). */
class SettingsItem(val page: Page, val parts: (() -> Set<String>)? = null)

/** Un tema de Ajustes (la lista de la izquierda): su nombre, su ícono y lo que muestra a la derecha, en orden. */
class SettingsGroup(val id: String, val label: () -> String, val icon: ImageVector, val items: List<SettingsItem>)

/**
 * Ajustes, como los de la Switch: una lista a la izquierda y sus opciones a la derecha. Cada cosa en un solo lugar
 * (antes había cuatro temas en Más, accesos repetidos en Inicio y el Panel o la Biblioteca en el dock).
 */
fun settingsGroups(): List<SettingsGroup> = listOf(
    SettingsGroup("panel", { tr("Panel de juego", "Game panel") }, Icons.Outlined.Dashboard, listOf(SettingsItem(Page.PANEL))),
    SettingsGroup("battery", { tr("Batería", "Battery") }, Icons.Outlined.BatteryFull, listOf(SettingsItem(Page.BATTERY), SettingsItem(Page.USAGE))),
    SettingsGroup("screen", { tr("Pantalla", "Screen") }, Icons.Outlined.TabletAndroid, listOf(SettingsItem(Page.SCREEN),
        SettingsItem(Page.GAMEPANEL, part("Hz en juegos", "Refresh rate in games")))),
    SettingsGroup("captures", { tr("Capturas y monitor", "Screenshots and monitor") }, Icons.Outlined.Screenshot, listOf(SettingsItem(Page.CAPTURES))),
    // Game Assistant estaba en Pantalla (no tiene que ver): va con los logros, lo otro de los juegos.
    SettingsGroup("achievements", { tr("Game Assistant y logros", "Game Assistant and achievements") }, Icons.Outlined.SportsEsports,
        listOf(SettingsItem(Page.GAMEPANEL) { setOf("Game Assistant", tr("Logros sin internet", "Offline achievements")) })),
    // Todos los avisos juntos (siguen también en su lugar: el cambio de modo en Control y los de batería en Batería).
    SettingsGroup("notices", { tr("Avisos", "Notices") }, Icons.Outlined.Notifications, listOf(
        SettingsItem(Page.AUTO, part("Avisos de cambio de modo", "Mode change notices")),
        SettingsItem(Page.BATTERY, part("Avisos de batería", "Battery notices")),
        SettingsItem(Page.CAPTURES, part("Capturas y grabación", "Screenshots and recording")))),
    SettingsGroup("appearance", { tr("Apariencia", "Appearance") }, Icons.Outlined.Palette, listOf(SettingsItem(Page.DIAGNOSTICS, part("Apariencia", "Appearance")))),
    SettingsGroup("permissions", { tr("Permisos", "Permissions") }, Icons.Outlined.VerifiedUser, listOf(SettingsItem(Page.DIAGNOSTICS, part("Permisos", "Permissions")))),
    SettingsGroup("general", { tr("General", "General") }, Icons.Outlined.Settings, listOf(SettingsItem(Page.DIAGNOSTICS, part("General", "General")))),
)

/** Los cuatro destinos del dock, fijos. LIBRARY, PANEL y MORE son de antes (se guardaban): llevan a su lugar nuevo. */
object Dest {
    const val HOME = "home"; const val GAMES = "games"; const val CONTROL = "control"; const val SETTINGS = "settings"
    const val LIBRARY = "library"; const val PANEL = "panel"; const val MORE = "more"
}

/** Lo que hay en el dock, en orden: Inicio, Juegos, Control y Ajustes. */
fun dockItems(@Suppress("UNUSED_PARAMETER") s: AppState): List<Triple<String, String, ImageVector>> = listOf(
    Triple(Dest.HOME, tr("Inicio", "Home"), Icons.Outlined.Home),
    Triple(Dest.GAMES, tr("Juegos", "Games"), Icons.Outlined.SportsEsports),
    Triple(Dest.CONTROL, tr("Control", "Controller"), Icons.Outlined.VideogameAsset),
    Triple(Dest.SETTINGS, tr("Ajustes", "Settings"), Icons.Outlined.Settings),
)

fun sectionName(sec: Section) = when (sec) {
    Section.HOME -> tr("Inicio", "Home")
    Section.GAMES -> tr("Juegos", "Games")
    Section.PANEL -> tr("Panel", "Panel")
    Section.CONTROLS -> tr("Control", "Controller")   // como en el dock
    Section.SYSTEM -> tr("Tablet", "Tablet")
    Section.SETTINGS -> tr("Ajustes", "Settings")
}


/**
 * Lo de en medio de la app: sin marco (lo de adentro va directo sobre el fondo, como en una consola) y abajo el dock.
 */
@Composable
fun CategoryFrame(s: AppState, content: @Composable () -> Unit) {
    Box(Modifier.fillMaxSize()) { content() }
}

/**
 * La raíz de un destino del dock: Inicio (el resumen), Control (lo de los controles) o Más (los cuatro temas). A abre una
 * cosa; B (en lo abierto) vuelve aquí.
 */
@Composable
fun CategoryHub(s: AppState, dest: String = s.dest) {
    val a = LocalContext.current as MainActivity
    Box(Modifier.fillMaxSize().padding(horizontal = 40.dp, vertical = 12.dp), contentAlignment = Alignment.Center) {
        // El destino de ESTA pantalla (no el actual): mientras se va con su animación sigue mostrando lo suyo (antes, al
        // ir de Control a Panel se veía Inicio un instante y de Control a Más, Más dos veces).
        when (dest) {
            Dest.SETTINGS -> SettingsHub(s)
            Dest.CONTROL -> ControlHub(s)
            else -> HomeSummary(s, a)
        }
    }
}

/**
 * Control: a la izquierda el dibujo del control conectado (el del G9 con sus luces; para los demás, uno en líneas), su
 * nombre y debajo "conexión · batería" (lo que se sepa: la batería solo si Android la informa; el modo, solo del G9). A
 * la derecha, en dos columnas, lo de los controles (y lo del G9 si la app vio uno).
 */
@Composable
private fun ControlHub(s: AppState) {
    val c = MaterialTheme.colorScheme
    var tick by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) { while (true) { kotlinx.coroutines.delay(3000); tick++ } }
    val pad = remember(tick) {
        android.view.InputDevice.getDeviceIds().toList().mapNotNull { android.view.InputDevice.getDevice(it) }
            .firstOrNull { !it.isVirtual && it.isExternal && (it.sources and android.view.InputDevice.SOURCE_GAMEPAD) == android.view.InputDevice.SOURCE_GAMEPAD }
    }
    val g9 = pad?.name?.let { it.contains("G9", true) || it.contains("x-box 360", true) } == true || s.padMode != null
    val battery = remember(tick, pad?.id) {
        if (android.os.Build.VERSION.SDK_INT >= 31) pad?.batteryState?.takeIf { it.isPresent }?.capacity?.takeIf { it in 0f..1f }?.let { (it * 100).toInt() } else null
    }
    val padCharging = remember(tick, pad?.id) {
        android.os.Build.VERSION.SDK_INT >= 31 && pad?.batteryState?.status == android.hardware.BatteryState.STATUS_CHARGING
    }
    val info = listOfNotNull(if (g9) s.padMode?.label else null)
    val entries = entriesFor(s, Section.CONTROLS)
    Row(Modifier.widthIn(max = 1200.dp).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.width(400.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            if (g9 && s.g9Known) ControllerPreview(s, Modifier.width(340.dp))
            else PadLineArt(Modifier.width(320.dp).graphicsLayer { alpha = if (pad == null) 0.35f else 1f })
            Spacer(Modifier.height(14.dp))
            Text(when { g9 -> "Legion G9"; pad != null -> pad.name; else -> tr("Sin control", "No controller") },
                fontSize = 28.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, color = backdropOn())
            // El modo (del G9) y la batería del control dibujada, como la de la tablet: con poca, parpadea.
            if (info.isNotEmpty() || battery != null) Row(verticalAlignment = Alignment.CenterVertically) {
                if (info.isNotEmpty()) Text(info.joinToString("  ·  "), fontSize = 15.sp, color = backdropMuted())
                if (info.isNotEmpty() && battery != null) Spacer(Modifier.width(14.dp))
                battery?.let { lv ->
                    val low = lv <= 20 && !padCharging
                    val blink = if (low) androidx.compose.animation.core.rememberInfiniteTransition(label = "bat").animateFloat(1f, 0.25f,
                        androidx.compose.animation.core.infiniteRepeatable(androidx.compose.animation.core.tween(600),
                            androidx.compose.animation.core.RepeatMode.Reverse), label = "parpadeo").value else 1f
                    Box(Modifier.graphicsLayer { alpha = blink; scaleX = 1.2f; scaleY = 1.2f }) {
                        BatteryGlyph(lv, padCharging, false, ink = backdropOn(), accent = MaterialTheme.colorScheme.primary)
                    }
                    Spacer(Modifier.width(10.dp))
                    Text("$lv %", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = if (low) MaterialTheme.colorScheme.error else backdropOn())
                }
            }
            else if (pad == null) Text(tr("Conecta uno para probarlo", "Connect one to test it"), fontSize = 15.sp, color = backdropMuted())
        }
        Spacer(Modifier.width(40.dp))
        // Todo lo del control en una lista: los botones (sirven con cualquier control) y, aparte, lo del G9.
        val shape = RoundedCornerShape(24.dp)
        Column(Modifier.weight(1f).bump(shape).clip(shape).background(cardColor())
            .verticalScroll(androidx.compose.foundation.rememberScrollState()).padding(horizontal = 14.dp, vertical = 10.dp)) {
            val g9Ids = setOf("g9", "g9_auto", "g9_lights", "g9_sticks", "g9_vibration", "g9_back", "g9_prefs")
            GroupLabel(tr("Botones", "Buttons"))
            entries.filter { it.id !in g9Ids }.forEach { EntryRow(s, it) }
            val g9Entries = entries.filter { it.id in g9Ids }
            if (g9Entries.isNotEmpty()) {
                GroupLabel("Legion G9")
                g9Entries.forEach { EntryRow(s, it) }
            }
        }
    }
}

/** El título chico de un grupo de filas (en mayúsculas espaciadas). */
@Composable
fun GroupLabel(text: String) {
    Text(text.uppercase(), Modifier.padding(start = 8.dp, top = 14.dp, bottom = 4.dp), fontSize = 12.sp,
        fontWeight = FontWeight.Bold, letterSpacing = 1.sp, color = cardMuted())
}

/** Una fila de una lista (Control): el ícono del acento, el nombre y una flecha. A la abre. */
@Composable
fun EntryRow(s: AppState, e: Entry) {
    val src = remember { MutableInteractionSource() }
    val focused by src.collectIsFocusedAsState()
    val focus = remember { FocusRequester() }
    val label = e.label()
    // Al volver de lo que se abrió, el foco vuelve a su fila.
    LaunchedEffect(Unit) { if (s.lastSub == label) { kotlinx.coroutines.delay(60); runCatching { focus.requestFocus() }; s.lastSub = null } }
    val shape = RoundedCornerShape(14.dp)
    val bg by androidx.compose.animation.animateColorAsState(
        if (focused) MaterialTheme.colorScheme.primary.copy(alpha = 0.12f) else Color.Transparent, label = "fila")
    Row(Modifier.fillMaxWidth().focusRequester(focus).clip(shape).background(bg).focusHalo(focused, shape)
        .clickable(interactionSource = src, indication = null) { s.enter(e.page, e.parts?.invoke(), label) }
        .padding(horizontal = 10.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(e.icon, null, Modifier.size(22.dp), tint = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.width(14.dp))
        Text(label, Modifier.weight(1f), fontSize = 16.sp, fontWeight = FontWeight.Medium, color = cardOn(), maxLines = 1, overflow = TextOverflow.Ellipsis)
        Icon(Icons.Filled.ChevronRight, null, Modifier.size(20.dp), tint = cardMuted())
    }
}

/** Un control dibujado en líneas finas (para cualquier control que no sea el G9); el botón guía, del color de acento. */
@Composable
fun PadLineArt(modifier: Modifier) {
    val line = backdropOn().copy(alpha = 0.75f)
    val bumper = backdropOn().copy(alpha = 0.45f)
    val accent = MaterialTheme.colorScheme.primary
    val paths = remember {
        fun p(d: String) = androidx.compose.ui.graphics.vector.PathParser().parsePathString(d).toPath()
        listOf(
            // Cuerpo más lleno al centro (antes el borde de abajo subía hasta casi los sticks y los mangos se veían enormes).
            p("M88 44 C124 36 196 36 232 44 C262 50 280 66 290 100 C300 136 302 166 287 178 C272 189 254 182 242 167 C232 155 222 152 208 154 C188 158 132 158 112 154 C98 152 88 155 78 167 C66 182 48 189 33 178 C18 166 20 136 30 100 C40 66 58 50 88 44Z"),
            p("M128 112v18M119 121h18"), p("M146 84h8M166 84h8"),
        ) to listOf(
            p("M60 51 C68 36 84 29 102 27 C113 26 121 28 127 32"), p("M260 51 C252 36 236 29 218 27 C207 26 199 28 193 32"),
        )
    }
    androidx.compose.foundation.Canvas(modifier.aspectRatio(320f / 190f)) {
        val k = size.width / 320f
        withTransform({ translate(0f, -10f * k); scale(k, k, androidx.compose.ui.geometry.Offset.Zero) }) {
            val thin = androidx.compose.ui.graphics.drawscope.Stroke(2.2f, cap = androidx.compose.ui.graphics.StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round)
            paths.first.forEach { drawPath(it, line, style = thin) }
            paths.second.forEach { drawPath(it, bumper, style = androidx.compose.ui.graphics.drawscope.Stroke(5.3f, cap = androidx.compose.ui.graphics.StrokeCap.Round)) }
            fun ring(x: Float, y: Float, r: Float, col: androidx.compose.ui.graphics.Color = line) = drawCircle(col, r, androidx.compose.ui.geometry.Offset(x, y), style = thin)
            ring(104f, 90f, 17f); ring(104f, 90f, 7f); ring(196f, 118f, 17f); ring(196f, 118f, 7f)
            ring(230f, 74f, 6f); ring(246f, 90f, 6f); ring(214f, 90f, 6f); ring(230f, 106f, 6f)
            ring(160f, 62f, 8f, accent)
        }
    }
}

/**
 * Ajustes, como los de la Switch: a la izquierda los temas y a la derecha lo del tema elegido (se ve al pasar por él).
 * A o → entran a sus opciones; B vuelve a la lista. Se recuerda el último tema.
 */
@OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
@Composable
private fun SettingsHub(s: AppState) {
    val a = LocalContext.current as MainActivity
    val groups = settingsGroups()
    val sideFocus = remember { List(groups.size) { FocusRequester() } }
    val paneFocus = remember { FocusRequester() }
    var sel by remember { mutableIntStateOf(s.settingsCat.coerceIn(0, groups.size - 1)) }
    var inPane by remember { mutableStateOf(false) }
    LaunchedEffect(sel) { s.settingsCat = sel }
    DisposableEffect(inPane) {
        s.backOverride = if (inPane) ({ inPane = false; runCatching { sideFocus[sel].requestFocus() }; true }) else null
        onDispose { s.backOverride = null }
    }
    Row(Modifier.widthIn(max = 1400.dp).fillMaxSize()) {
        val sideShape = RoundedCornerShape(24.dp)
        // Con el foco en las opciones, la lista se achica a sus íconos y el contenido usa todo el ancho (Panel de juego
        // quedaba apretado). Al volver a la lista, se abre de nuevo.
        val sideW by androidx.compose.animation.core.animateDpAsState(if (inPane) 76.dp else 290.dp, androidx.compose.animation.core.tween(180), label = "lista")
        Column(Modifier.width(sideW).fillMaxHeight().bump(sideShape).clip(sideShape).background(cardColor())
            .verticalScroll(androidx.compose.foundation.rememberScrollState()).padding(10.dp)
            .focusProperties { enter = { sideFocus[sel] } }.focusGroup(),
            verticalArrangement = Arrangement.spacedBy(2.dp)) {
            groups.forEachIndexed { i, g ->
                val src = remember { MutableInteractionSource() }
                val focused by src.collectIsFocusedAsState()
                LaunchedEffect(focused) { if (focused) { sel = i; inPane = false } }
                val on = i == sel
                val shape = RoundedCornerShape(14.dp)
                val acc = MaterialTheme.colorScheme.primary
                val bg by androidx.compose.animation.animateColorAsState(if (on) acc.copy(alpha = 0.14f) else Color.Transparent, label = "tema")
                Row(Modifier.fillMaxWidth().focusRequester(sideFocus[i]).clip(shape).background(bg).focusHalo(focused, shape)
                    .clickable(interactionSource = src, indication = null) { sel = i; runCatching { paneFocus.requestFocus() } }
                    .padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(DuoIcons.duo(g.icon), null, Modifier.size(24.dp), tint = if (on) acc else cardMuted())
                    if (!inPane) {
                        Spacer(Modifier.width(12.dp))
                        Text(g.label(), fontSize = 16.sp, fontWeight = if (on) FontWeight.Bold else FontWeight.Medium,
                            color = if (on) acc else cardOn(), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
        Spacer(Modifier.width(20.dp))
        val scroll = rememberScrollState()
        Column(Modifier.weight(1f).fillMaxHeight().focusRequester(paneFocus)
            .onFocusChanged { if (it.hasFocus) inPane = true }.focusGroup()
            .verticalScroll(scroll).padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)) {
            val g = groups[sel]
            Text(g.label(), fontSize = 26.sp, fontWeight = FontWeight.Bold, color = backdropOn(), modifier = Modifier.padding(start = 6.dp, top = 4.dp))
            key(g.id) {
                g.items.forEach { item ->
                    CompositionLocalProvider(LocalOnlyPanels provides item.parts?.invoke(), LocalPageScroll provides scroll) {
                        PageBody(s, a, item.page)
                    }
                }
            }
        }
    }
}

/**
 * Texto y dibujos directo sobre el fondo de la app (no sobre una tarjeta): con imagen o fondo de pantalla, claros (se
 * leen sobre cualquier foto); con degradado o liso, los del tema. Se puede fijar en Apariencia.
 */
@Composable
fun backdropOn(): Color = when (ThemeState.backdropText) {
    BackdropText.LIGHT -> Color.White
    BackdropText.DARK -> Color(0xFF14203A)
    BackdropText.AUTO -> when {
        ThemeState.background == AppBackground.IMAGE || ThemeState.background == AppBackground.WALLPAPER -> Color.White
        ThemeState.consoleLook -> if (Color(ThemeState.stripeBase).luminance() > 0.4f) Color(0xFF2B3340) else Color.White
        else -> MaterialTheme.colorScheme.onBackground
    }
}
@Composable
fun backdropMuted(): Color = backdropOn().copy(alpha = 0.72f)

/**
 * Consola: las tarjetas "abultadas", con un borde sólido abajo un poco más oscuro (como un botón). Con otros fondos, nada.
 */
@Composable
fun Modifier.bump(shape: androidx.compose.ui.graphics.Shape): Modifier {
    if (!ThemeState.consoleLook) return this
    val lip = androidx.compose.ui.graphics.lerp(cardBase(), Color.Black, 0.16f)
    return drawBehind {
        val o = shape.createOutline(size, layoutDirection, this)
        translate(0f, 3.dp.toPx()) { drawOutline(o, lip) }
    }
}

/** El color base de las tarjetas: la superficie del tema, que ya lleva lo elegido en Apariencia → Tarjetas. */
@Composable
fun cardBase(): Color = MaterialTheme.colorScheme.surfaceContainerHigh
/** El color de las tarjetas (mosaicos, temas, datos, dock): un poco translúcido sobre el fondo. */
@Composable
fun cardColor(): Color = cardBase().copy(alpha = if (ThemeState.glass) 0.88f else 1f)
/** Texto e íconos sobre las tarjetas: oscuros si la tarjeta es clara. */
@Composable
fun cardOn(): Color = MaterialTheme.colorScheme.onSurface
@Composable
fun cardMuted(): Color = cardOn().copy(alpha = 0.66f)

/**
 * Crecer con el foco (con un rebote suave, como en RomSync) y hundirse un poco al tocarlo: más vivo que cambiar de golpe.
 */
@Composable
fun Modifier.focusLift(focused: Boolean, src: androidx.compose.foundation.interaction.InteractionSource, grow: Float): Modifier {
    val pressed by src.collectIsPressedAsState()
    val k by androidx.compose.animation.core.animateFloatAsState(if (pressed) 0.96f else if (focused) grow else 1f,
        androidx.compose.animation.core.spring(dampingRatio = 0.6f, stiffness = 500f), label = "lift")
    return graphicsLayer { scaleX = k; scaleY = k }
}

/**
 * El foco de un mosaico: borde blanco (oscuro sobre tarjetas claras) y, si se eligió, un halo del color de acento que
 * sube y baja (Apariencia → Halo del foco).
 */
@Composable
fun Modifier.focusHalo(focused: Boolean, shape: androidx.compose.ui.graphics.Shape): Modifier {
    val accent = MaterialTheme.colorScheme.primary
    val edge = cardOn()
    val halo = ThemeState.halo
    val pulse = if (focused && halo != Halo.OFF) {
        val t = androidx.compose.animation.core.rememberInfiniteTransition(label = "halo")
        t.animateFloat(0f, 1f, androidx.compose.animation.core.infiniteRepeatable(
            androidx.compose.animation.core.tween(if (halo == Halo.FAST) 650 else 1300), androidx.compose.animation.core.RepeatMode.Reverse), label = "pulse").value
    } else 0f
    return this
        .then(if (focused && halo != Halo.OFF) Modifier.drawBehind {
            val o = outlineFor(shape)
            for (i in 1..3) drawOutline(o, accent.copy(alpha = 0.16f * pulse / i), style = androidx.compose.ui.graphics.drawscope.Stroke(width = (4 + i * 5).dp.toPx()))
        } else Modifier)
        .then(if (focused) Modifier.border(2.dp, edge, shape) else Modifier)
}
private fun androidx.compose.ui.graphics.drawscope.DrawScope.outlineFor(shape: androidx.compose.ui.graphics.Shape) = shape.createOutline(size, layoutDirection, this)

/**
 * Un mosaico de una cosa de la app (como los del panel): el ícono en su insignia y el nombre. Con [pins], Y lo fija en
 * Inicio y X en el dock (y lo dice con una etiqueta).
 */
@Composable
fun EntryTile(s: AppState, e: Entry, modifier: Modifier, pins: Boolean = false) {
    val c = MaterialTheme.colorScheme
    val src = remember { MutableInteractionSource() }
    val focused by src.collectIsFocusedAsState()
    val ctx = LocalContext.current
    val focus = remember { FocusRequester() }
    val label = e.label()
    // Al volver de lo que se abrió, el foco vuelve a su mosaico.
    LaunchedEffect(Unit) { if (s.lastSub == label) { kotlinx.coroutines.delay(60); runCatching { focus.requestFocus() }; s.lastSub = null } }
    Surface(
        onClick = { s.enter(e.page, e.parts?.invoke(), label) }, interactionSource = src,
        shape = RoundedCornerShape(18.dp), color = cardColor(), contentColor = cardOn(),
        modifier = modifier.height(72.dp).focusRequester(focus)
            .focusLift(focused, src, 1.03f).bump(RoundedCornerShape(18.dp)).focusHalo(focused, RoundedCornerShape(18.dp))
            .then(if (pins) Modifier.onPreviewKeyEvent { k ->
                if (k.type != KeyEventType.KeyUp) return@onPreviewKeyEvent k.key == Key.ButtonY || k.key == Key.ButtonX
                when (k.key) {
                    Key.ButtonY -> { s.toggleHomePin(ctx, e.id); UiSounds.play(ctx, UiSounds.Kind.SELECT); true }
                    Key.ButtonX -> { s.toggleDockPin(ctx, e.id); UiSounds.play(ctx, UiSounds.Kind.SELECT); true }
                    else -> false
                }
            } else Modifier)
    ) {
        Row(Modifier.padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            // Los mismos íconos de la ventanita del tema: del acento, sobre un tinte del acento.
            Box(Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)), contentAlignment = Alignment.Center) {
                Icon(e.icon, null, Modifier.size(22.dp), tint = MaterialTheme.colorScheme.primary)
            }
            Spacer(Modifier.width(12.dp))
            Text(label, Modifier.weight(1f), fontSize = 15.sp, fontWeight = FontWeight.Medium, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (pins) Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                if (e.id in s.homePins) PinTag(tr("Inicio", "Home"))
                if (e.id in s.dockMid) PinTag("Dock")
            }
        }
    }
}

@Composable
private fun PinTag(text: String) {
    val c = MaterialTheme.colorScheme
    Text(text, Modifier.clip(RoundedCornerShape(6.dp)).background(c.primary.copy(alpha = 0.16f)).padding(horizontal = 5.dp, vertical = 1.dp),
        fontSize = 10.sp, color = c.primary)
}

/**
 * El dock, abajo y flotando: Inicio, lo elegido (hasta 4) y Más, con LB y RB en los extremos (cambian de destino).
 * Se toca con el dedo; con el control se usa LB/RB (no toma el foco).
 */
@Composable
fun DockBar(s: AppState) {
    val c = MaterialTheme.colorScheme
    Surface(shape = RoundedCornerShape(22.dp), color = cardBase().copy(alpha = if (ThemeState.consoleLook) 1f else 0.92f), contentColor = cardOn(),
        shadowElevation = if (ThemeState.consoleLook) 0.dp else 8.dp, modifier = Modifier.bump(RoundedCornerShape(22.dp))) {
        Row(Modifier.padding(7.dp), verticalAlignment = Alignment.CenterVertically) {
            PadBadge("LB"); Spacer(Modifier.width(4.dp))
            dockItems(s).forEach { (id, label, icon) ->
                val cur = s.dest == id
                val bg by androidx.compose.animation.animateColorAsState(if (cur) c.primary else Color.Transparent, label = "dock")
                Row(Modifier.clip(RoundedCornerShape(15.dp)).background(bg).focusProperties { canFocus = false }
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { s.goDest(id) }
                    .padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    val fg = if (cur) c.onPrimary else cardMuted()
                    Icon(icon, null, Modifier.size(20.dp), tint = fg)
                    Spacer(Modifier.width(8.dp))
                    Text(label, fontSize = 15.sp, fontWeight = FontWeight.Medium, color = fg, maxLines = 1)
                }
            }
            Spacer(Modifier.width(4.dp)); PadBadge("RB")
        }
    }
}

/** Arriba a la derecha, chico (como la versión en la Wii U): la batería y la hora. */
@Composable
fun TopStatus(showBattery: Boolean = true) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    var tick by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) { while (true) { kotlinx.coroutines.delay(5_000); tick++ } }
    // Cada 5 s: nivel, si carga y si está enchufada sin cargar (límite); el bypass, el que lee el servicio.
    val bat = remember(tick) { ctx.registerReceiver(null, android.content.IntentFilter(android.content.Intent.ACTION_BATTERY_CHANGED)) }
    val level = bat?.let { it.getIntExtra(android.os.BatteryManager.EXTRA_LEVEL, 0) * 100 / it.getIntExtra(android.os.BatteryManager.EXTRA_SCALE, 100).coerceAtLeast(1) }
    val charging = bat?.getIntExtra(android.os.BatteryManager.EXTRA_STATUS, -1) == android.os.BatteryManager.BATTERY_STATUS_CHARGING
    val plugged = (bat?.getIntExtra(android.os.BatteryManager.EXTRA_PLUGGED, 0) ?: 0) != 0
    val bypass = ZuiBattery.bypassNow == true && plugged
    val time = remember(tick) { java.text.SimpleDateFormat("HH:mm", java.util.Locale.getDefault()).format(java.util.Date()) }
    Row(Modifier.fillMaxWidth().padding(start = 24.dp, end = 28.dp, top = 14.dp), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
        // Con el mismo ícono de batería que el panel y el inicio.
        if (showBattery && level != null) { BatteryGlyph(level, charging = charging && !bypass, bypass = bypass, held = plugged && !charging && !bypass,
            ink = backdropOn(), accent = MaterialTheme.colorScheme.primary); Spacer(Modifier.width(8.dp)) }
        Text(listOfNotNull(level?.takeIf { showBattery }?.let { "$it %" }, time).joinToString("   "), fontSize = 22.sp, fontWeight = FontWeight.Medium,
            color = backdropMuted())
    }
}
