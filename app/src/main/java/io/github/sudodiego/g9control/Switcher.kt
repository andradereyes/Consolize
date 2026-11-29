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
            ui.memNote?.let { note ->
                val col = when (ui.memLevel) { Memory.Level.OK -> Color(0xFF4CC38A); Memory.Level.LOW -> Color(0xFFF0A445); Memory.Level.CRITICAL -> Color(0xFFFF6B6B) }
                Row(Modifier.clip(RoundedCornerShape(14.dp)).background(Color.White.copy(alpha = 0.08f)).padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(10.dp).clip(RoundedCornerShape(5.dp)).background(col))
                    Spacer(Modifier.width(10.dp))
                    Text(note, fontSize = 14.sp, color = if (ui.memLevel == Memory.Level.OK) Color.White.copy(alpha = 0.8f) else col,
                        fontWeight = if (ui.memLevel == Memory.Level.OK) FontWeight.Normal else FontWeight.SemiBold)
                }
                Spacer(Modifier.height(10.dp))
            }
            Text(ui.footer.orEmpty(), fontSize = 15.sp, color = Color.White.copy(alpha = 0.75f))
        }
    }
}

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
            item.appIcon?.let { Image(it, null, Modifier.size(52.dp).clip(RoundedCornerShape(12.dp))) }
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
