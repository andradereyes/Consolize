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
    // La elegida siempre a la vista, con un poco de lo que sigue a cada lado.
    LaunchedEffect(ui.sel) { runCatching { list.animateScrollToItem((ui.sel - 1).coerceAtLeast(0)) } }
    val screenW = LocalConfiguration.current.screenWidthDp
    val cardW = (screenW * 0.26f).coerceIn(240f, 380f).dp
    Box(Modifier.fillMaxSize().graphicsLayer { alpha = appear.value }
        .background(Color.Black.copy(alpha = 0.62f))
        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onOutside() },
        contentAlignment = Alignment.Center) {
        Column(Modifier.fillMaxWidth().graphicsLayer { translationY = (1f - appear.value) * 40f },
            horizontalAlignment = Alignment.CenterHorizontally) {
            Text(ui.title, fontSize = 26.sp, fontWeight = FontWeight.Bold, color = Color.White)
            Spacer(Modifier.height(26.dp))
            LazyRow(state = list, modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 64.dp, vertical = 24.dp),
                horizontalArrangement = Arrangement.spacedBy(28.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically) {
                itemsIndexed(ui.items) { i, item -> SwitcherCard(item, i == ui.sel, cardW) { onPick(i) } }
            }
            Spacer(Modifier.height(18.dp))
            Text(ui.footer.orEmpty(), fontSize = 15.sp, color = Color.White.copy(alpha = 0.75f))
        }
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
        }
        Spacer(Modifier.height(14.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (item.thumb != null) item.appIcon?.let {
                Image(it, null, Modifier.size(34.dp).clip(RoundedCornerShape(9.dp))); Spacer(Modifier.width(10.dp))
            }
            Column(Modifier.weight(1f)) {
                Text(item.label, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                item.sub?.let {
                    Text(it, fontSize = 14.sp, color = if (item.danger) Color(0xFFFF8A8E) else Color.White.copy(alpha = 0.7f), maxLines = 1)
                }
            }
        }
    }
}
