package io.github.sudodiego.g9control

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * El selector de apps (tocar dos veces la guía), como volver a un juego en suspensión en una consola: el juego queda
 * oscurecido detrás y al centro una fila de tarjetas grandes, cada una con la última imagen de su app (o su ícono, si
 * todavía no hay), su ícono chico y su nombre. La elegida crece y lleva el borde del acento. Abajo, qué hace cada botón.
 */
@Composable
internal fun SwitcherStrip(ui: PanelUi, onPick: (Int) -> Unit, onOutside: () -> Unit) {
    val appear = remember { androidx.compose.animation.core.Animatable(0f) }
    LaunchedEffect(Unit) { appear.animateTo(1f, tween(180)) }
    val list = rememberLazyListState()
    val appsList = rememberLazyListState()
    // Arriba las abiertas (tarjetas grandes) y abajo todas las apps (íconos), cada fila con su propio desplazamiento.
    val recent = ui.items.indices.filter { ui.items[it].section == PanelRow.RECENT }
    val apps = ui.items.indices.filter { ui.items[it].section != PanelRow.RECENT }
    // La elegida siempre a la vista, con un poco de lo que sigue a cada lado.
    LaunchedEffect(ui.sel) {
        recent.indexOf(ui.sel).takeIf { it >= 0 }?.let { runCatching { list.animateScrollToItem((it - 1).coerceAtLeast(0)) } }
        apps.indexOf(ui.sel).takeIf { it >= 0 }?.let { runCatching { appsList.animateScrollToItem((it - 3).coerceAtLeast(0)) } }
    }
    val screenW = LocalConfiguration.current.screenWidthDp
    val cardW = (screenW * 0.24f).coerceIn(220f, 360f).dp
    Box(Modifier.fillMaxSize().graphicsLayer { alpha = appear.value }
        .background(Color.Black.copy(alpha = 0.62f))
        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onOutside() },
        contentAlignment = Alignment.Center) {
        if (ui.allApps) { AllAppsGrid(ui, onPick); return@Box }
        Column(Modifier.fillMaxWidth().graphicsLayer { translationY = (1f - appear.value) * 40f },
            horizontalAlignment = Alignment.CenterHorizontally) {
            // Sin título: las tarjetas ya dicen qué es.
            if (recent.isEmpty()) Text(tr("No hay otras apps abiertas", "No other apps open"), fontSize = 18.sp,
                color = Color.White.copy(alpha = 0.7f), modifier = Modifier.padding(vertical = 24.dp))
            else LazyRow(state = list, modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 64.dp, vertical = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(28.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically) {
                itemsIndexed(recent) { _, i -> SwitcherCard(ui.items[i], i == ui.sel, cardW) { onPick(i) } }
            }
            if (apps.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                Text(tr("Abrir otra app", "Open another app"), fontSize = 15.sp, fontWeight = FontWeight.SemiBold,
                    color = Color.White.copy(alpha = 0.7f))
                LazyRow(state = appsList, modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = 64.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    itemsIndexed(apps) { _, i -> SwitcherApp(ui.items[i], i == ui.sel) { onPick(i) } }
                }
            }
            Spacer(Modifier.height(10.dp))
            // La memoria: verde si sobra, naranja si está justa, rojo si abrir otra app va a cerrar una en suspensión.
            // Siempre una barra chica de memoria (verde, naranja o roja); solo si está justa, además dice qué puede pasar.
            run {
                val col = when (ui.memLevel) { Memory.Level.OK -> Color(0xFF4CC38A); Memory.Level.LOW -> Color(0xFFF0A445); Memory.Level.CRITICAL -> Color(0xFFFF6B6B) }
                Row(Modifier.clip(RoundedCornerShape(14.dp)).background(Color.White.copy(alpha = 0.08f)).padding(horizontal = 14.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Text("RAM", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.White.copy(alpha = 0.7f))
                    Spacer(Modifier.width(10.dp))
                    Box(Modifier.width(160.dp).height(8.dp).clip(RoundedCornerShape(4.dp)).background(Color.White.copy(alpha = 0.15f))) {
                        Box(Modifier.fillMaxWidth(ui.memUsed.coerceIn(0.02f, 1f)).fillMaxHeight().clip(RoundedCornerShape(4.dp)).background(col))
                    }
                    ui.memNote?.let { note ->
                        Spacer(Modifier.width(12.dp))
                        Text(note, fontSize = 14.sp, color = col, fontWeight = FontWeight.SemiBold)
                    }
                }
                Spacer(Modifier.height(14.dp))
            }
            // Qué hace cada botón, dibujado como en el resto de la app (sin texto de más).
            ButtonHints(ui.footer.orEmpty(), Color.White)
        }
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
        ButtonHints(tr("A abrir · B volver", "A open · B back"), Color.White)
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
internal fun ButtonHints(text: String, ink: Color, modifier: Modifier = Modifier, fontSize: Int = 14) {
    if (text.isBlank()) return
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(if (fontSize < 14) 12.dp else 18.dp)) {
        text.split(" · ").forEach { part ->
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
                    Box(Modifier.height(24.dp).widthIn(min = 24.dp).clip(RoundedCornerShape(if (round) 12.dp else 7.dp))
                        .background(ink.copy(alpha = 0.92f)).padding(horizontal = if (round) 0.dp else 6.dp),
                        contentAlignment = Alignment.Center) {
                        Text(k, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = if (ink.luminanceIsLight()) Color(0xFF14203A) else Color.White)
                    }
                    Spacer(Modifier.width(4.dp))
                }
                val rest = words.drop(i).joinToString(" ")
                if (rest.isNotEmpty()) { Spacer(Modifier.width(3.dp)); Text(rest, fontSize = fontSize.sp, color = ink.copy(alpha = 0.8f), maxLines = 1) }
            }
        }
    }
}

private fun Color.luminanceIsLight() = (0.299f * red + 0.587f * green + 0.114f * blue) > 0.5f

/** Una app para abrir (fila de abajo): su ícono y su nombre; la elegida crece y lleva el borde del acento. */
@Composable
private fun SwitcherApp(item: PanelItem, selected: Boolean, onClick: () -> Unit) {
    val accent = PANEL_ACCENT
    val scale by animateFloatAsState(if (selected) 1.12f else 1f, spring(dampingRatio = 0.65f, stiffness = 500f), label = "app")
    val shape = RoundedCornerShape(20.dp)
    Column(Modifier.width(96.dp).graphicsLayer { scaleX = scale; scaleY = scale; alpha = if (selected) 1f else 0.75f }
        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(76.dp).clip(shape).background(Color.White.copy(alpha = if (selected) 0.18f else 0.08f))
            .border(3.dp, if (selected) accent else Color.Transparent, shape), contentAlignment = Alignment.Center) {
            // Sin ícono de app: es "Todas las apps" (su propio ícono).
            item.appIcon?.let { Image(it, null, Modifier.size(52.dp).clip(RoundedCornerShape(12.dp))) }
                ?: androidx.compose.material3.Icon(item.icon, null, Modifier.size(36.dp), tint = Color.White)
        }
        Spacer(Modifier.height(6.dp))
        Text(item.label, fontSize = 12.sp, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal)
    }
}

@Composable
private fun SwitcherCard(item: PanelItem, selected: Boolean, width: androidx.compose.ui.unit.Dp, onClick: () -> Unit) {
    val accent = PANEL_ACCENT
    val scale by animateFloatAsState(if (selected) 1.08f else 0.94f, spring(dampingRatio = 0.65f, stiffness = 500f), label = "carta")
    val edge by animateColorAsState(if (item.danger) Color(0xFFE5484D) else if (selected) accent else Color.Transparent, label = "borde")
    val shape = RoundedCornerShape(22.dp)
    Column(Modifier.width(width).graphicsLayer { scaleX = scale; scaleY = scale; alpha = if (selected) 1f else 0.72f }
        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick)) {
        // La imagen, 16:9 (la de la app, o su ícono grande sobre un degradado del acento si todavía no hay una).
        Box(Modifier.fillMaxWidth().aspectRatio(16f / 9f).clip(shape).border(4.dp, edge, shape)
            .background(Brush.linearGradient(listOf(accent.copy(alpha = 0.55f), Color(0xFF151B2E)))),
            contentAlignment = Alignment.Center) {
            if (item.thumb != null) Image(item.thumb, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            else item.appIcon?.let { Image(it, null, Modifier.size(96.dp).clip(RoundedCornerShape(24.dp))) }
            // A punto de cerrarse: la imagen se tiñe de rojo y la pregunta va encima (no en letra chica abajo).
            androidx.compose.animation.AnimatedVisibility(item.danger, Modifier.matchParentSize(),
                enter = androidx.compose.animation.fadeIn(tween(140)), exit = androidx.compose.animation.fadeOut(tween(140))) {
                Box(Modifier.fillMaxSize().background(Color(0xD9B4232A)), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(tr("¿Cerrar ${item.label}?", "Close ${item.label}?"), fontSize = 20.sp, fontWeight = FontWeight.Bold,
                            color = Color.White, maxLines = 2, textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                            modifier = Modifier.padding(horizontal = 16.dp))
                        Spacer(Modifier.height(6.dp))
                        Text(tr("Pulsa X otra vez para cerrarla", "Press X again to close it"), fontSize = 14.sp, color = Color.White.copy(alpha = 0.9f))
                    }
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (item.thumb != null) item.appIcon?.let {
                Image(it, null, Modifier.size(34.dp).clip(RoundedCornerShape(9.dp))); Spacer(Modifier.width(10.dp))
            }
            Column(Modifier.weight(1f)) {
                Text(item.label, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                // Hace cuánto se dejó (la pregunta de cerrar va sobre la imagen).
                item.sub?.takeIf { !item.danger }?.let { Text(it, fontSize = 14.sp, color = Color.White.copy(alpha = 0.7f), maxLines = 1) }
            }
        }
    }
}
