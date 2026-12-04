package io.github.sudodiego.g9control

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.animation.core.animateFloat
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val SW_RED = Color(0xFFE5484D)
private val SW_OK = Color(0xFF4CC38A)
private val SW_WARN = Color(0xFFF0A445)
private val SW_BAD = Color(0xFFFF6B6B)

/**
 * El selector de apps (tocar dos veces la guía), con ideas de las consolas:
 * - Arriba (como el cambiador de tareas de Xbox): LB y RB a los lados de los íconos de las apps abiertas, con la
 *   elegida marcada; a la derecha, la batería y la hora (como la barra de la Wii U).
 * - Al centro: una sola tarjeta grande (encabezado con el ícono y el nombre, la última imagen de la app debajo y los
 *   botones A y X dentro), con la anterior y la siguiente asomándose a los lados.
 * - Debajo (como el menú HOME de la Wii U): íconos grandes para abrir otra app, y al final "Todas las apps".
 * - Abajo, una barra con la memoria a la izquierda y "B Volver al juego" al centro.
 */
@Composable
internal fun SwitcherStrip(ui: PanelUi, onPick: (Int) -> Unit, onOutside: () -> Unit) {
    val appear = remember { androidx.compose.animation.core.Animatable(0f) }
    // La entrada empieza cuando la ventana ya se dibujó (antes a veces corría mientras se armaba y no se veía).
    LaunchedEffect(Unit) {
        withFrameNanos { }; withFrameNanos { }
        appear.animateTo(1f, tween(220, easing = androidx.compose.animation.core.FastOutSlowInEasing))
    }
    val recent = ui.items.indices.filter { ui.items[it].section == PanelRow.RECENT }
    val apps = ui.items.indices.filter { ui.items[it].section != PanelRow.RECENT }
    // La tarjeta del centro: la elegida o, si se está en la fila de abajo, la última abierta que se eligió.
    var lastRecent by remember { mutableIntStateOf(recent.firstOrNull() ?: -1) }
    if (ui.sel in recent) lastRecent = ui.sel
    if (lastRecent !in recent) lastRecent = recent.firstOrNull() ?: -1
    val onCards = ui.sel in recent
    Box(Modifier.fillMaxSize().graphicsLayer { alpha = appear.value }
        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onOutside() }) {
        // La imagen de la app (si se pidió que se vea aquí) y encima el velo oscuro: más suave con imagen, para que se note.
        val img = ThemeState.imageOnSwitcher && ThemeState.backgroundUri != null
        if (img) SwitcherImage(Modifier.matchParentSize())
        Box(Modifier.matchParentSize().background(Brush.verticalGradient(
            if (img) listOf(Color(0xCC0B0F18), Color(0x99141A26), Color(0xD90B0F18))
            else listOf(Color(0xE60B0F18), Color(0xD9141A26), Color(0xEB0B0F18)))))
        Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
            TopStrip(ui, recent, lastRecent, onCards, onPick)
            if (ui.allApps) Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) { AllAppsGrid(ui, onPick) }
            else Column(Modifier.weight(1f).fillMaxWidth().graphicsLayer { translationY = (1f - appear.value) * 30f },
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                ShelfRow(ui, recent, onPick)
                // Debajo de las abiertas, las favoritas (más chicas), para abrir otra.
                if (apps.isNotEmpty()) { Spacer(Modifier.height(26.dp)); AppsRow(ui, apps, onPick) }
                // Sin favoritas (solo está "Inicio"): cómo se fijan.
                if (apps.none { ui.items[it].pkg != null }) {
                    Spacer(Modifier.height(30.dp))
                    ButtonHints(tr("Y Fija tus favoritas aquí", "Y Pin your favorites here"), Color.White.copy(alpha = 0.55f), fontSize = 15)
                }
            }
            BottomBar(ui, onCards)
        }
    }
}

/** Arriba, solo la batería y la hora (a la derecha). Las abiertas se recorren con LB/RB o la cruceta; los puntos van bajo la tarjeta. */
@Composable
private fun TopStrip(ui: PanelUi, @Suppress("UNUSED_PARAMETER") recent: List<Int>, @Suppress("UNUSED_PARAMETER") current: Int,
    @Suppress("UNUSED_PARAMETER") onCards: Boolean, @Suppress("UNUSED_PARAMETER") onPick: (Int) -> Unit) {
    Box(Modifier.fillMaxWidth().padding(horizontal = 28.dp, vertical = 18.dp)) {
        Row(Modifier.align(Alignment.CenterEnd), verticalAlignment = Alignment.CenterVertically) {
            if (ui.battery >= 0) {
                BatteryGlyph(ui.battery, ui.charging, ui.bypass, ui.held, ink = Color.White, accent = PANEL_ACCENT)
                Spacer(Modifier.width(8.dp))
                Text("${ui.battery} %", fontSize = 18.sp, color = Color.White.copy(alpha = 0.85f))
                Spacer(Modifier.width(22.dp))
            }
            Text(ui.clock, fontSize = 26.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
        }
    }
}

/**
 * El mismo estante de Inicio: las abiertas como cartuchos y las ranuras libres (la memoria). Debajo el nombre de la
 * elegida (o la pregunta de cerrar) y, con poca memoria, cuál se cerraría primero.
 */
@Composable
private fun ShelfRow(ui: PanelUi, recent: List<Int>, onPick: (Int) -> Unit) {
    val p = remember(ui.items) { Memory.pressure() }
    val oldest = recent.lastOrNull { ui.items[it].pkg !in ui.closed }.takeIf { p.level != Memory.Level.OK && recent.size > 1 }
    val sel = ui.items.getOrNull(ui.sel)?.takeIf { ui.sel in recent }
    // Sin ranuras vacías aquí (no se puede hacer nada con ellas): la memoria se avisa abajo solo si queda poca.
    // Una fila perezosa que solo se mueve cuando la elegida queda fuera de la vista (antes seguía corriéndose a la
    // derecha con cada paso). Si caben todas, quedan al centro.
    val row = androidx.compose.foundation.lazy.rememberLazyListState()
    val pos = recent.indexOf(ui.sel)
    LaunchedEffect(pos) {
        if (pos < 0) return@LaunchedEffect
        runCatching {
            // Si no está a la vista, primero se trae; después se corre justo lo que falta para que se vea entera
            // (con el margen), así la última de la derecha queda completa con un solo paso.
            if (row.layoutInfo.visibleItemsInfo.none { it.index == pos }) row.scrollToItem(pos)
            val info = row.layoutInfo
            val it = info.visibleItemsInfo.firstOrNull { v -> v.index == pos } ?: return@runCatching
            val end = info.viewportEndOffset - info.afterContentPadding
            val delta = when {
                it.offset + it.size > end -> (it.offset + it.size - end).toFloat()
                it.offset < 0 -> it.offset.toFloat()
                else -> 0f
            }
            if (delta != 0f) row.animateScrollBy(delta, tween(200))
        }
    }
    androidx.compose.foundation.lazy.LazyRow(Modifier.fillMaxWidth(), state = row,
        horizontalArrangement = Arrangement.spacedBy(20.dp, Alignment.CenterHorizontally), verticalAlignment = Alignment.Bottom,
        contentPadding = PaddingValues(horizontal = 40.dp, vertical = 18.dp)) {
        items(recent.size) { k ->
            val i = recent[k]
            val it = ui.items[i]
            Box(Modifier.clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onPick(i) }) {
                Cartridge(it.thumb, it.appIcon, i == ui.sel, PANEL_ACCENT, height = 150.dp, closed = it.pkg in ui.closed, oldest = i == oldest,
                    danger = it.danger, favorite = it.active, tag = it.sub?.takeIf { s -> s == tr("Ahora", "Now") })
            }
        }
    }
    when {
        recent.isEmpty() -> Text(tr("No hay otras apps abiertas", "No other apps open"), fontSize = 22.sp, color = Color.White.copy(alpha = 0.6f))
        sel?.danger == true -> Text(tr("¿Cerrar ${sel.label}?", "Close ${sel.label}?"), fontSize = 28.sp, fontWeight = FontWeight.SemiBold, color = SW_RED)
        else -> Text((sel ?: ui.items[recent.first()]).label, fontSize = 28.sp, fontWeight = FontWeight.SemiBold, color = Color.White, maxLines = 1)
    }
    if (oldest != null) {
        Spacer(Modifier.height(10.dp))
        Text(tr("Si abres otra, se cierra ${ui.items[oldest].label}", "Open another and ${ui.items[oldest].label} closes"),
            Modifier.clip(RoundedCornerShape(14.dp)).background(Shelf.WARN).padding(horizontal = 14.dp, vertical = 6.dp),
            fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFF2B1503))
    }
}

/** Una insignia de botón (LB, RB) como las del control. */
@Composable
private fun KeyChip(k: String) {
    Box(Modifier.height(26.dp).widthIn(min = 40.dp).clip(RoundedCornerShape(13.dp)).background(Color.White.copy(alpha = 0.9f))
        .padding(horizontal = 8.dp), contentAlignment = Alignment.Center) {
        Text(k, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color(0xFF14203A))
    }
}

/** La elegida grande al centro; la anterior y la siguiente más chicas y tenues, asomándose a los lados. */
@Composable
private fun Carousel(ui: PanelUi, recent: List<Int>, current: Int, onCards: Boolean, onPick: (Int) -> Unit) {
    val screenW = LocalConfiguration.current.screenWidthDp
    val w = (screenW * 0.46f).coerceIn(420f, 760f).dp
    val pos = recent.indexOf(current).coerceAtLeast(0)
    val gap = 36.dp
    val side = w * 0.62f
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        recent.getOrNull(pos - 1)?.let { i ->
            SwitcherCard(ui.items[i], selected = false, focused = false, width = side, closed = ui.items[i].pkg in ui.closed,
                modifier = Modifier.offset(x = -(w / 2 + gap + side / 2)).graphicsLayer { alpha = 0.55f }) { onPick(i) }
        }
        recent.getOrNull(pos + 1)?.let { i ->
            SwitcherCard(ui.items[i], selected = false, focused = false, width = side, closed = ui.items[i].pkg in ui.closed,
                modifier = Modifier.offset(x = w / 2 + gap + side / 2).graphicsLayer { alpha = 0.55f }) { onPick(i) }
        }
        SwitcherCard(ui.items[current], selected = true, focused = onCards, width = w, closed = ui.items[current].pkg in ui.closed, modifier = Modifier) { onPick(current) }
    }
}

/**
 * Una app abierta: encabezado con su ícono y su nombre, y debajo su última imagen (16:9; si todavía no hay, su ícono
 * grande). La elegida lleva el borde del acento y, dentro, los botones A y X. A punto de cerrarse se tiñe de rojo.
 */
@Composable
private fun SwitcherCard(item: PanelItem, selected: Boolean, focused: Boolean, width: Dp, closed: Boolean = false, modifier: Modifier, onClick: () -> Unit) {
    val accent = PANEL_ACCENT
    val edge by animateColorAsState(if (item.danger) SW_RED else if (focused) accent else Color.White.copy(alpha = 0.10f), label = "borde")
    val scale by animateFloatAsState(if (focused) 1f else 0.97f, spring(dampingRatio = 0.7f, stiffness = 500f), label = "carta")
    val shape = RoundedCornerShape(18.dp)
    Column(modifier.width(width).graphicsLayer { scaleX = scale; scaleY = scale }.clip(shape)
        .border(if (selected) 4.dp else 2.dp, edge, shape).background(Color(0xFF11151F))
        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick)) {
        // Como una carátula: la imagen llena la tarjeta y el ícono y el nombre van encima, abajo, sobre una sombra.
        Box(Modifier.fillMaxWidth().aspectRatio(16f / 9f)
            .background(Brush.linearGradient(listOf(accent.copy(alpha = 0.45f), Color(0xFF151B2E)))), contentAlignment = Alignment.Center) {
            // Android la cerró (se ve con Shizuku): la imagen apagada y en gris, con la marca arriba; abrirla la empieza de nuevo.
            val dim = if (closed) Modifier.graphicsLayer { alpha = 0.45f } else Modifier
            val gray = if (closed) androidx.compose.ui.graphics.ColorFilter.colorMatrix(androidx.compose.ui.graphics.ColorMatrix().apply { setToSaturation(0f) }) else null
            if (item.thumb != null) Image(item.thumb, null, Modifier.fillMaxSize().then(dim), contentScale = ContentScale.Crop, colorFilter = gray)
            else item.appIcon?.let { Image(it, null, Modifier.size(if (selected) 110.dp else 70.dp).clip(RoundedCornerShape(26.dp)).then(dim), colorFilter = gray) }
            if (closed) Row(Modifier.align(Alignment.TopStart).padding(12.dp).clip(RoundedCornerShape(12.dp)).background(Color.Black.copy(alpha = 0.7f))
                .padding(horizontal = 10.dp, vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(DuoIcons.Moon, null, Modifier.size(16.dp), tint = Color.White)
                Spacer(Modifier.width(6.dp))
                Text(tr("Se cerró", "Closed"), fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
            }
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomStart) {
                Row(Modifier.fillMaxWidth().background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.75f))))
                    .padding(start = 18.dp, end = 18.dp, top = 28.dp, bottom = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                    item.appIcon?.let { Image(it, null, Modifier.size(if (selected) 40.dp else 28.dp).clip(RoundedCornerShape(10.dp))); Spacer(Modifier.width(12.dp)) }
                    Column(Modifier.weight(1f)) {
                        Text(item.label, fontSize = if (selected) 24.sp else 16.sp, fontWeight = FontWeight.SemiBold,
                            color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        if (selected) item.sub?.let { Text(it, fontSize = 13.sp, color = Color.White.copy(alpha = 0.65f)) }
                    }
                    // Los botones, a la derecha de la misma franja (solo en la elegida).
                    if (focused && !item.danger) ButtonHints(tr("A abrir · X cerrar", "A open · X close"), Color.White, fontSize = 16)
                }
            }
            // A punto de cerrarse: la imagen se tiñe de rojo y la pregunta va encima.
            androidx.compose.animation.AnimatedVisibility(item.danger, Modifier.matchParentSize(),
                enter = androidx.compose.animation.fadeIn(tween(140)), exit = androidx.compose.animation.fadeOut(tween(140))) {
                Box(Modifier.fillMaxSize().background(Color(0xD9B4232A)), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(tr("¿Cerrar ${item.label}?", "Close ${item.label}?"), fontSize = 24.sp, fontWeight = FontWeight.Bold,
                            color = Color.White, maxLines = 2, textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                            modifier = Modifier.padding(horizontal = 16.dp))
                        Spacer(Modifier.height(10.dp))
                        ButtonHints(tr("X cerrar · B no", "X close · B no"), Color.White, fontSize = 16)
                    }
                }
            }
        }
    }
}

/** Debajo, como el menú HOME de la Wii U: íconos grandes para abrir otra app (y "Todas las apps" al final). */
@Composable
private fun AppsRow(ui: PanelUi, apps: List<Int>, onPick: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 40.dp), horizontalArrangement = Arrangement.spacedBy(18.dp, Alignment.CenterHorizontally)) {
        apps.forEach { i -> SwitcherApp(ui.items[i], i == ui.sel) { onPick(i) } }
    }
}

/** Abajo, una barra: la memoria a la izquierda (barra verde, naranja o roja; texto solo si está justa) y B al centro. */
@Composable
private fun BottomBar(ui: PanelUi, onCards: Boolean) {
    // Como la barra de Inicio: al centro las secciones con LB y RB a los lados (Abiertas, Todas las apps); a la derecha,
    // lo que hacen los botones donde está el foco. La memoria la dicen las ranuras del estante (sin barra con frase).
    // Tres partes que no se pisan: un espacio igual a cada lado de las secciones (así quedan al centro) y los botones en
    // el de la derecha, que se achican si no caben (antes iban encima de la barra de secciones).
    // Las secciones a la izquierda y los botones con todo el resto del ancho (al centro, la B quedaba cortada).
    Row(Modifier.fillMaxWidth().padding(horizontal = 28.dp, vertical = 20.dp), verticalAlignment = Alignment.CenterVertically) {
        Row(Modifier.clip(RoundedCornerShape(30.dp)).background(Color.White.copy(alpha = 0.14f)).padding(8.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            KeyChip("LB")
            listOf(false to tr("Abiertas", "Open"), true to tr("Todas las apps", "All apps")).forEach { (all, label) ->
                val on = ui.allApps == all
                Text(label, Modifier.clip(RoundedCornerShape(22.dp)).background(if (on) Color.White else Color.Transparent)
                    .padding(horizontal = 22.dp, vertical = 12.dp), fontSize = 18.sp, fontWeight = FontWeight.SemiBold,
                    color = if (on) Color(0xFF14203A) else Color.White.copy(alpha = 0.75f))
            }
            KeyChip("RB")
        }
        // Según lo elegido: Y (favorita) solo sobre una app, no sobre "Añadir".
        val cur = ui.items.getOrNull(ui.sel)
        val fav = if (cur?.pkg != null) (if (cur.active) tr(" · Y quitar", " · Y unpin") else tr(" · Y fijar", " · Y pin")) else ""
        Box(Modifier.weight(1f).padding(start = 20.dp), contentAlignment = Alignment.CenterEnd) {
            ButtonHints(when {
                cur?.danger == true -> tr("X cerrar · B no", "X close · B no")
                ui.allApps -> tr("A abrir", "A open") + fav + tr(" · B volver", " · B back")
                onCards -> tr("A volver · X cerrar", "A resume · X close") + fav + tr(" · B salir", " · B exit")
                else -> tr("A abrir", "A open") + fav + tr(" · B salir", " · B exit")
            }, Color.White, fontSize = 15)
        }
    }
}

/** Todas las apps instaladas en una cuadrícula (desde "Todas las apps" del selector); B vuelve a la fila corta. */
@Composable
private fun AllAppsGrid(ui: PanelUi, onPick: (Int) -> Unit) {
    val grid = androidx.compose.foundation.lazy.grid.rememberLazyGridState()
    // Solo se desplaza si la elegida quedó fuera de la vista (antes se movía con cada paso y al subir daba saltos).
    LaunchedEffect(ui.sel) {
        val vis = grid.layoutInfo.visibleItemsInfo
        val first = vis.firstOrNull { it.offset.y >= 0 }?.index ?: return@LaunchedEffect
        val lastFull = vis.lastOrNull { it.offset.y + it.size.height <= grid.layoutInfo.viewportEndOffset }?.index ?: first
        runCatching {
            when {
                ui.sel < first -> grid.animateScrollToItem(ui.sel - ui.sel % SWITCHER_COLS)
                ui.sel > lastFull -> grid.animateScrollToItem((ui.sel - ui.sel % SWITCHER_COLS - (lastFull - first + 1 - SWITCHER_COLS)).coerceAtLeast(0))
            }
        }
    }
    Column(Modifier.fillMaxWidth(0.86f).fillMaxHeight(0.86f), horizontalAlignment = Alignment.CenterHorizontally) {
        androidx.compose.foundation.lazy.grid.LazyVerticalGrid(
            androidx.compose.foundation.lazy.grid.GridCells.Fixed(SWITCHER_COLS), state = grid,
            modifier = Modifier.weight(1f).fillMaxWidth(), contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            if (ui.items.isEmpty()) items(SWITCHER_COLS * 3) {
                // Mientras cargan: la forma de los íconos, latiendo suave (en vez de trabarse esperando).
                val t = androidx.compose.animation.core.rememberInfiniteTransition(label = "esqueleto")
                val a by t.animateFloat(0.06f, 0.16f, androidx.compose.animation.core.infiniteRepeatable(tween(700),
                    androidx.compose.animation.core.RepeatMode.Reverse), label = "late")
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.size(84.dp).clip(RoundedCornerShape(22.dp)).background(Color.White.copy(alpha = a)))
                    Spacer(Modifier.height(10.dp))
                    Box(Modifier.size(width = 60.dp, height = 10.dp).clip(RoundedCornerShape(5.dp)).background(Color.White.copy(alpha = a)))
                }
            }
            else items(ui.items.size) { i -> Box(contentAlignment = Alignment.Center) { SwitcherApp(ui.items[i], i == ui.sel) { onPick(i) } } }
        }
    }
}

/** Botones del control que se dibujan como insignia en las pistas (el resto de cada parte es lo que hacen). */
private val HINT_KEYS = setOf("A", "B", "X", "Y", "LB", "RB", "LT", "RT", "L3", "R3", "Start", "Select", "←", "→", "↑", "↓")

/**
 * Pistas de botones dibujadas, como la barra de abajo de la app: "A abrir · X cerrar · B volver" se ve como tres
 * insignias redondas (A, X, B) con su palabra al lado. Lo que no empieza con un botón queda como texto. "A o B listo"
 * pone las dos insignias.
 */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
internal fun ButtonHints(text: String, ink: Color, modifier: Modifier = Modifier, fontSize: Int = 14, compact: Boolean = false) {
    if (text.isBlank()) return
    val badge = (fontSize + 10).dp
    // [compact]: solo las partes que empiezan con un botón, y de cada una el botón con sus dos primeras palabras.
    val parts = text.split(" · ").let { ps ->
        if (!compact) ps else ps.mapNotNull { p ->
            val w = p.trim().split(' ')
            val k = w.takeWhile { it in HINT_KEYS || it == "o" }
            // Sin lo que va entre paréntesis ni combinaciones ("(Guía + RT)"): eso alargaba la línea y empujaba fuera
            // de la vista a los demás botones.
            // Una sola palabra por botón ("A Guardar", "X Fijar"): con cuatro botones, dos palabras ya no cabían.
            val words = w.drop(k.size).takeWhile { !it.startsWith("(") && !it.contains('+') }.take(1)
            if (k.none { it in HINT_KEYS }) null else (k + words).joinToString(" ")
        }
    }
    // Si aun así no caben, pasan a una segunda línea (antes se salían por la derecha y no se veían).
    FlowRow(modifier, horizontalArrangement = Arrangement.spacedBy(if (fontSize < 14 || compact) 12.dp else 18.dp, Alignment.End),
        verticalArrangement = Arrangement.spacedBy(6.dp)) {
        parts.forEach { part ->
            val words = part.trim().split(' ')
            val keys = mutableListOf<String>()
            var i = 0
            while (i < words.size) {
                val w = words[i]
                if (w in HINT_KEYS) { keys += w; i++ }
                else if (w == "o" && keys.isNotEmpty() && words.getOrNull(i + 1) in HINT_KEYS) i++
                else break
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                keys.forEach { k ->
                    val round = k.length == 1
                    Box(Modifier.height(badge).widthIn(min = badge).clip(RoundedCornerShape(if (round) badge / 2 else 7.dp))
                        .background(ink.copy(alpha = 0.92f)).padding(horizontal = if (round) 0.dp else 6.dp),
                        contentAlignment = Alignment.Center) {
                        // Sin el relleno de la fuente arriba y abajo: así la letra queda al centro del círculo.
                        Text(k, fontSize = (fontSize - 2).sp, fontWeight = FontWeight.Bold, color = if (ink.luminanceIsLight()) Color(0xFF14203A) else Color.White,
                            style = androidx.compose.ui.text.TextStyle(
                                platformStyle = androidx.compose.ui.text.PlatformTextStyle(includeFontPadding = false),
                                lineHeightStyle = androidx.compose.ui.text.style.LineHeightStyle(
                                    androidx.compose.ui.text.style.LineHeightStyle.Alignment.Center, androidx.compose.ui.text.style.LineHeightStyle.Trim.Both)))
                    }
                    Spacer(Modifier.width(4.dp))
                }
                // Con mayúscula inicial ("A Abrir", "B Volver").
                val rest = words.drop(i).joinToString(" ").replaceFirstChar { it.uppercase() }
                if (rest.isNotEmpty()) { Spacer(Modifier.width(3.dp)); Text(rest, fontSize = fontSize.sp, color = ink.copy(alpha = 0.85f), maxLines = 1) }
            }
        }
    }
}

private fun Color.luminanceIsLight() = (0.299f * red + 0.587f * green + 0.114f * blue) > 0.5f

/** Una app para abrir (fila de abajo): ícono grande en un cuadrado redondeado y su nombre; la elegida crece con el borde del acento. */
@Composable
private fun SwitcherApp(item: PanelItem, selected: Boolean, onClick: () -> Unit) {
    val accent = PANEL_ACCENT
    val scale by animateFloatAsState(if (selected) 1.12f else 1f, spring(dampingRatio = 0.65f, stiffness = 500f), label = "app")
    val shape = RoundedCornerShape(22.dp)
    Column(Modifier.width(104.dp).graphicsLayer { scaleX = scale; scaleY = scale; alpha = if (selected) 1f else 0.8f }
        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(84.dp).clip(shape).background(Color.White.copy(alpha = if (selected) 0.18f else 0.08f))
            .border(3.dp, if (selected) accent else Color.Transparent, shape), contentAlignment = Alignment.Center) {
            // Sin ícono de app: es "Todas las apps" (su propio ícono).
            item.appIcon?.let { Image(it, null, Modifier.size(58.dp).clip(RoundedCornerShape(14.dp))) }
                ?: Icon(item.icon, null, Modifier.size(38.dp), tint = Color.White)
            // Favorita (fijada con Y): una estrella en la esquina.
            if (item.active) Box(Modifier.align(Alignment.TopEnd).padding(5.dp).size(20.dp).clip(RoundedCornerShape(10.dp))
                .background(accent), contentAlignment = Alignment.Center) {
                Icon(DuoIcons.Star, null, Modifier.size(14.dp), tint = Color(0xFF14203A))
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(item.label, fontSize = 13.sp, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal)
    }
}
