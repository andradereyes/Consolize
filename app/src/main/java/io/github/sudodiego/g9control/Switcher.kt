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
    LaunchedEffect(Unit) { appear.animateTo(1f, tween(180)) }
    val recent = ui.items.indices.filter { ui.items[it].section == PanelRow.RECENT }
    val apps = ui.items.indices.filter { ui.items[it].section != PanelRow.RECENT }
    // La tarjeta del centro: la elegida o, si se está en la fila de abajo, la última abierta que se eligió.
    var lastRecent by remember { mutableIntStateOf(recent.firstOrNull() ?: -1) }
    if (ui.sel in recent) lastRecent = ui.sel
    if (lastRecent !in recent) lastRecent = recent.firstOrNull() ?: -1
    val onCards = ui.sel in recent
    Box(Modifier.fillMaxSize().graphicsLayer { alpha = appear.value }
        .background(Brush.verticalGradient(listOf(Color(0xE60B0F18), Color(0xD9141A26), Color(0xEB0B0F18))))
        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onOutside() }) {
        if (ui.allApps) { Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { AllAppsGrid(ui, onPick) }; return@Box }
        Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
            TopStrip(ui, recent, lastRecent, onCards, onPick)
            // Las abiertas: la del centro grande y las vecinas a los lados.
            Box(Modifier.weight(1f).fillMaxWidth().graphicsLayer { translationY = (1f - appear.value) * 30f }, contentAlignment = Alignment.Center) {
                if (recent.isEmpty()) Text(tr("No hay otras apps abiertas", "No other apps open"), fontSize = 20.sp, color = Color.White.copy(alpha = 0.6f))
                else Carousel(ui, recent, lastRecent, onCards, onPick)
            }
            // Dónde se está entre las abiertas: un punto por app, el de la elegida alargado.
            if (recent.size > 1) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    recent.forEach { i ->
                        val on = i == lastRecent
                        val w by animateDpAsState(if (on) 28.dp else 8.dp, label = "punto")
                        Box(Modifier.width(w).height(8.dp).clip(RoundedCornerShape(4.dp))
                            .background(if (on) PANEL_ACCENT else Color.White.copy(alpha = 0.3f)))
                    }
                }
                Spacer(Modifier.height(18.dp))
            }
            // Los botones van abajo, en la barra (encima de la fila se pisaban con la app agrandada).
            if (apps.isNotEmpty()) { Spacer(Modifier.height(16.dp)); AppsRow(ui, apps, onPick) }
            Spacer(Modifier.height(22.dp))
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
    val col = when (ui.memLevel) { Memory.Level.OK -> SW_OK; Memory.Level.LOW -> SW_WARN; Memory.Level.CRITICAL -> SW_BAD }
    // La memoria (con su aviso, que puede ser largo) ocupa lo que haya a la izquierda; B va a la derecha. Antes B iba al
    // centro y el aviso le pasaba por encima.
    Row(Modifier.fillMaxWidth().background(Color.White.copy(alpha = 0.06f)).padding(horizontal = 28.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
            Text("RAM", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color.White.copy(alpha = 0.7f))
            Spacer(Modifier.width(10.dp))
            Box(Modifier.width(140.dp).height(8.dp).clip(RoundedCornerShape(4.dp)).background(Color.White.copy(alpha = 0.15f))) {
                Box(Modifier.fillMaxWidth(ui.memUsed.coerceIn(0.02f, 1f)).fillMaxHeight().clip(RoundedCornerShape(4.dp)).background(col))
            }
            ui.memNote?.let { Spacer(Modifier.width(12.dp)); Text(it, fontSize = 14.sp, color = col, fontWeight = FontWeight.SemiBold,
                maxLines = 1, overflow = TextOverflow.Ellipsis) }
        }
        Spacer(Modifier.width(24.dp))
        // Lo que hacen los botones donde está el foco: en las abiertas, B al juego (A y X van en la tarjeta); abajo, A, Y y B.
        ButtonHints(if (onCards) tr("B volver al juego", "B back to the game")
            else tr("A abrir · Y favorita · B al juego", "A open · Y favorite · B to the game"), Color.White, fontSize = 17)
    }
}

/** Todas las apps instaladas en una cuadrícula (desde "Todas las apps" del selector); B vuelve a la fila corta. */
@Composable
private fun AllAppsGrid(ui: PanelUi, onPick: (Int) -> Unit) {
    val grid = androidx.compose.foundation.lazy.grid.rememberLazyGridState()
    LaunchedEffect(ui.sel) { runCatching { grid.animateScrollToItem((ui.sel - SWITCHER_COLS).coerceAtLeast(0)) } }
    Column(Modifier.fillMaxWidth(0.86f).fillMaxHeight(0.86f), horizontalAlignment = Alignment.CenterHorizontally) {
        androidx.compose.foundation.lazy.grid.LazyVerticalGrid(
            androidx.compose.foundation.lazy.grid.GridCells.Fixed(SWITCHER_COLS), state = grid,
            modifier = Modifier.weight(1f).fillMaxWidth(), contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            items(ui.items.size) { i -> Box(contentAlignment = Alignment.Center) { SwitcherApp(ui.items[i], i == ui.sel) { onPick(i) } } }
        }
        Spacer(Modifier.height(12.dp))
        ButtonHints(tr("A abrir · Y favorita · B volver", "A open · Y favorite · B back"), Color.White)
    }
}

/** Botones del control que se dibujan como insignia en las pistas (el resto de cada parte es lo que hacen). */
private val HINT_KEYS = setOf("A", "B", "X", "Y", "LB", "RB", "LT", "RT", "L3", "R3", "Start", "Select", "←", "→", "↑", "↓")

/**
 * Pistas de botones dibujadas, como la barra de abajo de la app: "A abrir · X cerrar · B volver" se ve como tres
 * insignias redondas (A, X, B) con su palabra al lado. Lo que no empieza con un botón queda como texto. "A o B listo"
 * pone las dos insignias.
 */
@Composable
internal fun ButtonHints(text: String, ink: Color, modifier: Modifier = Modifier, fontSize: Int = 14, compact: Boolean = false) {
    if (text.isBlank()) return
    val badge = (fontSize + 10).dp
    // [compact]: solo las partes que empiezan con un botón, y de cada una el botón con sus dos primeras palabras.
    val parts = text.split(" · ").let { ps ->
        if (!compact) ps else ps.mapNotNull { p ->
            val w = p.trim().split(' ')
            val k = w.takeWhile { it in HINT_KEYS || it == "o" }
            if (k.none { it in HINT_KEYS }) null else (k + w.drop(k.size).take(2)).joinToString(" ")
        }
    }
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(if (fontSize < 14) 12.dp else 18.dp)) {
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
                Text("★", fontSize = 12.sp, color = Color(0xFF14203A))
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(item.label, fontSize = 13.sp, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal)
    }
}
