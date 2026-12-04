package io.github.sudodiego.g9control

import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.sync.withLock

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
import androidx.compose.material.icons.outlined.Crop
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ScreenRotation
import androidx.compose.material.icons.outlined.Fullscreen
import androidx.compose.material.icons.outlined.AirplanemodeActive
import androidx.compose.material.icons.outlined.AirplanemodeInactive
import androidx.compose.material.icons.outlined.NightsStay
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Contrast
import androidx.compose.material.icons.automirrored.outlined.MenuBook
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
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material.icons.outlined.History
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onSizeChanged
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

/** Selector de apps: cuántas apps van en la fila corta de "Abrir otra app" y las columnas de "Todas las apps". */
internal const val SWITCHER_APPS = 9
/** Cuántas favoritas como mucho en la fila de abajo del selector. */
internal const val SWITCHER_FAVS = 8
internal const val SWITCHER_COLS = 8

/**
 * Panel de juego: menú flotante sobre cualquier app (mantener la guía, L3 + R3, el botón de accesibilidad o "Abrir el
 * panel" en la app). Se maneja con el control sin quitarle el foco al juego: el servicio se queda con los botones y,
 * con el panel abierto, con los sticks y la cruceta (`motionEventSources`, que en X-Input y DS5 llega como eje):
 * se mueve con stick o cruceta, A elige, B cierra o vuelve, Y hace la otra acción. También se puede tocar. Además
 * maneja los avisos (captura, batería baja, logros), la imagen congelada del rendimiento y la alerta roja de logros.
 */
class GamePanel(private val svc: AutoModeService) {
    private val wm = svc.getSystemService(WindowManager::class.java)
    private val main = Handler(Looper.getMainLooper())
    private val ui = PanelUi()
    private var view: ComposeView? = null
    private var owner: OverlayOwner? = null
    /** Se cierra solo si no se usa. */
    private val timeout = Runnable { hide() }

    val isOpen get() = view != null

    /** Cuándo se abrió o cerró por última vez (uptime): un toque de la guía justo después no es "Atrás". */
    var changedAt = 0L
        private set

    fun toggle() = if (isOpen || freezing) hide() else show()

    /** Fondo "Juego en pausa": la imagen del juego a pantalla completa mientras el panel está abierto. */
    private var freezeView: android.widget.ImageView? = null
    private var freezing = false

    /**
     * Con el fondo "Juego en pausa": primero una imagen del juego (antes de que exista la ventana del panel, para que no
     * salga en ella), que se pone a pantalla completa y un poco oscura, como un juego en pausa; detrás del panel va la
     * misma, desenfocada. El juego sigue corriendo debajo (otra app no se puede pausar). Si no hay imagen, panel normal.
     */
    /**
     * Abierto como selector de apps (tocar dos veces la guía): solo las recientes, la última primero, para cambiar de una a
     * otra como con Alt-Tab. A cambia, X la cierra (dos veces, para no cerrar un juego sin querer), B vuelve al juego.
     */
    var switcher = false
        private set

    /** El selector de apps: las recientes y, abajo, todas las apps para abrir otra (aunque no haya ninguna abierta). */
    fun showSwitcher() {
        // Con el panel abierto, se cierra primero: el selector tiene su propia ventana (ancha, con tarjetas grandes).
        if (isOpen && !switcher) hide()
        switcher = true
        changedAt = android.os.SystemClock.uptimeMillis()
        ui.closed = emptySet()
        showNow()   // sin "juego en pausa": tiene que abrir al instante
        // Con Shizuku: cuáles de las abiertas ya no están corriendo (Android las cerró por memoria, como Dusklight una
        // noche). Sin Shizuku Android no deja saber si otra app sigue viva.
        if (Shell.state == Shell.State.READY) scope.launch {
            // Primero lo que de verdad está en Recientes de Android, y después cuáles de esas ya no corren.
            RecentApps.refreshSystem(svc)
            if (switcher && isOpen && !allApps) {
                val sel = ui.sel; val pkg = ui.items.getOrNull(sel)?.pkg
                ui.items = items()
                ui.sel = ui.items.indexOfFirst { pkg != null && it.pkg == pkg }.takeIf { it >= 0 } ?: sel.coerceIn(0, (ui.items.size - 1).coerceAtLeast(0))
            }
            val pkgs = ui.items.mapNotNull { it.pkg }
            val dead = pkgs.filter { Shell.run(Shell.pidof(it)).isNullOrBlank() }.toSet()
            if (switcher && isOpen) ui.closed = dead
        }
    }

    fun show() {
        if (switcher && isOpen) hide()
        switcher = false
        changedAt = android.os.SystemClock.uptimeMillis()
        if (!ThemeState.freezesGame || isOpen) return showNow()
        if (freezing) return
        freezing = true
        // 1) Al instante, una ventana vacía (sin foco: con el foco, el juego no recibía el stick al soltarlo; ver
        //    settle en AutoModeService).
        // 2) Recién ahí la imagen (así es de ahora y no de antes de pausar; la ventana vacía no sale en ella).
        // 3) La imagen en esa ventana, un poco oscura, y el panel encima.
        val iv = android.widget.ImageView(svc).apply { scaleType = android.widget.ImageView.ScaleType.FIT_XY }
        val lp = WindowManager.LayoutParams(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT).apply { gravity = Gravity.TOP or Gravity.START; windowAnimations = 0 }
        runCatching { wm.addView(iv, lp) }.onSuccess { freezeView = iv }
        scope.launch {
            delay(60)   // que el juego alcance a pausarse
            val t0 = android.os.SystemClock.uptimeMillis()
            val shot = screenshotDisplay(whole = true)
            android.util.Log.i("G9Auto", "juego en pausa: captura en ${android.os.SystemClock.uptimeMillis() - t0} ms")
            if (!freezing) return@launch   // se cerró mientras tanto
            freezing = false
            if (shot != null) {
                PanelFreeze.frame = shot.asImageBitmap()
                freezeView?.apply { alpha = 0f; setImageBitmap(shot); setColorFilter(android.graphics.Color.argb(Prefs.panelPauseDim(svc) * 255 / 100, 0, 0, 0)); animate().alpha(1f).setDuration(140).start() }
            }
            showNow()
        }
    }
    private fun dropFreeze() {
        freezing = false
        // Después de que se fue el panel (160 ms) y suave: al mismo tiempo, parpadeaba.
        freezeView?.let { v -> v.animate().alpha(0f).setStartDelay(170).setDuration(220).withEndAction {
            // Vacía primero y se quita dos cuadros después: quitarla de una mostraba un cuadro con la imagen oscura otra vez.
            v.setImageDrawable(null); v.visibility = android.view.View.INVISIBLE
            main.postDelayed({ runCatching { wm.removeView(v) }; if (!isOpen && !freezing) PanelFreeze.frame = null }, 50)
        }.start() }
        // La imagen de detrás del panel se borra recién al final: borrarla al cerrar dejaba un fondo oscuro mientras el panel
        // se desvanecía (el parpadeo).
        freezeView = null
    }

    private fun showNow() {
        // Para el tema "Sistema" del panel.
        ThemeState.systemDark = (svc.resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK) ==
            android.content.res.Configuration.UI_MODE_NIGHT_YES
        grabThumb()
        allApps = false; ui.allApps = false; ui.onTabs = false
        inPerfMenu = false
        ui.editing = false
        recentStart = 0
        navX = null
        ui.page = { if (pageRecents(it)) poke() }
        ui.items = items()
        // Empieza arriba de todo (el brillo, si las barras van primero): así la tarjeta no se abre ya desplazada.
        // El selector empieza en la app anterior (la segunda ficha; la primera es la de ahora): A cambia al tiro, como Alt-Tab.
        // En el selector, elegida la app de ahora (la primera ficha).
        ui.sel = if (switcher) 0 else firstSel()
        ui.tab = 0   // el panel lateral abre en "Fijados"
        header()
        if (view == null) { create(); UiSounds.play(svc, UiSounds.Kind.OPEN, panel = true) }
        svc.setPanelSticks(true)
        duckOn()
        poke()
        main.removeCallbacks(live); main.postDelayed(live, LIVE_MS)
        scope.launch { readShadow() }
        if (RaProxy.isEmulator(svc.foregroundApp) && RaProxy.installed(svc)) scope.launch {
            val before = RaProxy.activeNow to RaProxy.setupNow
            RaProxy.stranded(svc)   // también lee si está encendido
            if (RaProxy.activeNow == true && Shell.state == Shell.State.READY) RaProxy.setupNow = RaProxy.setup(svc.foregroundApp)
            if ((RaProxy.activeNow to RaProxy.setupNow) != before && isOpen) refresh()
        }
        // Bypass: igual, lo que se sabe al instante y se confirma en segundo plano (también fuera de los juegos).
        if (Shell.state == Shell.State.READY) scope.launch {
            val before = ZuiBattery.bypassNow
            ZuiBattery.readBypass()
            if (ZuiBattery.bypassNow != before && isOpen && !inPerfMenu) {
                val sel = ui.sel
                ui.items = items()
                ui.sel = sel.coerceAtMost(ui.items.size - 1)
                header()
            }
        }
        // Lo que ya se sabe (Game Assistant visible, modo de rendimiento) se usa al instante; en segundo plano se
        // confirma con Shizuku y solo si cambió se corrige. Así los ítems no aparecen ni se mueven un momento después.
        if (ZuiGame.inGame(svc) && Shell.state == Shell.State.READY) scope.launch {
            val before = ZuiGame.hiddenNow
            ZuiGame.hidden()
            if (ZuiGame.hiddenNow != before && isOpen && !inPerfMenu) {
                val sel = ui.sel
                ui.items = items()
                ui.sel = sel.coerceAtMost(ui.items.size - 1)
            }
            val app = svc.foregroundApp
            val mode = ZuiGame.perfOf(ZuiGame.lastPerfLine()) ?: return@launch
            val changed = mode != ZuiGame.knownPerf(app)
            ZuiGame.rememberPerf(app, mode)
            if (changed && isOpen && inPerfMenu) showPerfMenu()
        }
    }

    /**
     * La imagen de la app de ahora para el selector y para Inicio (se ve la próxima vez que se quiera volver a ella).
     * Solo la ventana de la app (Android 14+): así no sale el panel que se está abriendo encima.
     */
    /** Desde el servicio (cada minuto con la app al frente): la imagen de la app de ahora, sin abrir nada. */
    fun captureThumb() = grabThumb()

    private fun grabThumb() {
        val pkg = svc.foregroundApp ?: return
        if (Build.VERSION.SDK_INT < 34 || pkg == svc.packageName) return
        scope.launch {
            val shot = screenshotDisplay() ?: return@launch
            withContext(Dispatchers.IO) { AppThumbs.save(svc, pkg, shot) }
            // Con el selector abierto, la ficha de la app de ahora toma su imagen recién sacada.
            if (switcher && isOpen && !allApps) {
                val sel = ui.sel; val pkg = ui.items.getOrNull(sel)?.pkg
                ui.items = items()
                ui.sel = ui.items.indexOfFirst { pkg != null && it.pkg == pkg }.takeIf { it >= 0 } ?: sel.coerceIn(0, (ui.items.size - 1).coerceAtLeast(0))
            }
        }
    }

    /** Nombre de la app al frente, para el encabezado. */
    private fun appLabel(pkg: String?): String = pkg?.let {
        runCatching { svc.packageManager.getApplicationLabel(svc.packageManager.getApplicationInfo(it, 0)).toString() }.getOrNull()
    } ?: "Consolize"

    /** Encabezado del panel: la app al frente, la batería (ícono con su nivel), "Bypass" o "Cargando" y la hora. */
    private fun header() {
        ui.sub = false; ui.footer = null
        ui.title = appLabel(svc.foregroundApp)
        ui.stats = Prefs.panelStats(svc)
        ui.batteryPct = Prefs.panelBatteryPct(svc)
        if (switcher) {
            // Encabezado corto (sin batería ni monitor) y qué hace cada botón.
            ui.sub = true; ui.stats = false
            ui.title = tr("Cambiar de app", "Switch app")
            ui.footer = tr("A abrir · X cerrar · B volver", "A open · X close · B back")
            // La memoria: si abrir otra app puede hacer que Android cierre una en suspensión, y cuál primero (la más
            // antigua; la de ahora queda protegida un rato como "anterior").
            val p = Memory.pressure()
            val waiting = RecentApps.list(svc).filter { it != svc.foregroundApp && it != RaProxy.PACKAGE && it != Shell.PACKAGE }
            val oldest = waiting.lastOrNull()?.let { RecentApps.label(svc, it) }
            val free = Memory.gb(p.availBytes)
            ui.memLevel = p.level
            ui.memUsed = if (p.totalBytes > 0) 1f - p.availBytes.toFloat() / p.totalBytes else 0f
            // Con memoria de sobra no hace falta decir nada: lo dice la barra verde.
            ui.memNote = when (p.level) {
                Memory.Level.OK -> null
                Memory.Level.LOW -> if (oldest != null) tr("Memoria justa ($free): si abres otra app, Android podría cerrar $oldest",
                    "Memory is tight ($free): opening another app may close $oldest")
                    else tr("Memoria justa ($free)", "Memory is tight ($free)")
                Memory.Level.CRITICAL -> if (oldest != null) tr("Memoria casi llena ($free): abrir otra app probablemente cierre $oldest. Guarda antes.",
                    "Memory almost full ($free): opening another app will likely close $oldest. Save first.")
                    else tr("Memoria casi llena ($free)", "Memory almost full ($free)")
            }
        } else ui.memNote = null
        ui.mode = ModeSwitcher.detect()?.label
        val i = svc.registerReceiver(null, android.content.IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        ui.battery = i?.let { it.getIntExtra(android.os.BatteryManager.EXTRA_LEVEL, -1) * 100 / it.getIntExtra(android.os.BatteryManager.EXTRA_SCALE, 100).coerceAtLeast(1) } ?: -1
        // Cargando: rayo en la batería. Bypass: un enchufe al lado y la batería en celeste (no carga, pero está enchufada).
        // Sin Shizuku no se puede leer: lo último que se supo puede ser viejo (se detuvo Shizuku, lo apagó otro).
        ui.bypass = Shell.state == Shell.State.READY && ZuiBattery.bypassNow == true && ZuiBattery.plugged(svc)
        ui.charging = !ui.bypass && i?.getIntExtra(android.os.BatteryManager.EXTRA_STATUS, 0) == android.os.BatteryManager.BATTERY_STATUS_CHARGING
        ui.held = !ui.bypass && !ui.charging && (i?.getIntExtra(android.os.BatteryManager.EXTRA_PLUGGED, 0) ?: 0) != 0
        // Lo calcula Android (−1 si todavía no sabe, recién enchufada).
        // Hasta el límite de carga si hay (el de ZUI o el propio), si no hasta 100.
        ui.chargeLeft = when {
            ui.charging -> ZuiBattery.chargeTimeLeft(svc)?.let {
                val target = ZuiBattery.chargeTarget(svc)
                val t = ZuiBattery.formatTime(it)
                if (target < 100) tr("Llega a $target % en $t", "Reaches $target % in $t") else tr("Llena en $t", "Full in $t")
            }
            // A batería: cuánto dura al ritmo del último minuto (o al de ahora si todavía no hay promedio).
            !ZuiBattery.plugged(svc) -> ZuiBattery.estimatedLeft(svc)?.let { tr("Quedan ${ZuiBattery.formatTime(it)}", "${ZuiBattery.formatTime(it)} left") }
            else -> null
        }
        val time = android.text.format.DateFormat.getTimeFormat(svc).format(Date())
        ui.status = listOfNotNull(ui.battery.takeIf { it >= 0 }?.let { "$it %" }, time).joinToString(" · ")
        ui.clock = time
    }

    /** Shizuku no está listo: pedirle el permiso, o abrir su app para iniciarlo. */
    private fun fixShizuku() {
        hide()
        if (Shell.state == Shell.State.NO_PERMISSION) Shell.requestPermission()
        else Shell.launchIntent(svc)?.let { runCatching { svc.startActivity(it) } }
            ?: toast(tr("Shizuku no está instalado", "Shizuku isn't installed"), kind = NoteKind.FAIL)
    }

    /** Del submenú (rendimiento, frecuencia) al panel, con su mosaico elegido. */
    private var fadeAnim: android.animation.Animator? = null

    /**
     * Cambiar lo que muestra el panel con un fundido, como al abrirlo: el contenido se desvanece (110 ms), cambia y
     * vuelve a aparecer (220 ms, desacelerando). Antes el contenido cambiaba de golpe y solo aparecía.
     */
    private fun crossfade(change: () -> Unit) {
        fadeAnim?.cancel()
        val out = android.animation.ValueAnimator.ofFloat(ui.fade, 0f).apply {
            duration = 110
            interpolator = android.view.animation.AccelerateInterpolator()
            addUpdateListener { ui.fade = it.animatedValue as Float }
        }
        val back = android.animation.ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 220
            interpolator = android.view.animation.DecelerateInterpolator()
            addUpdateListener { ui.fade = it.animatedValue as Float }
        }
        out.addListener(object : android.animation.AnimatorListenerAdapter() {
            private var cancelled = false
            override fun onAnimationCancel(a: android.animation.Animator) { cancelled = true }
            override fun onAnimationEnd(a: android.animation.Animator) {
                if (cancelled) return
                change()
                fadeAnim = back.also { it.start() }
            }
        })
        fadeAnim = out.also { it.start() }
    }

    /** Antes de pasar a un submenú: la ventana conserva su alto (y la tarjeta queda al centro). */
    private fun keepHeight() {
        val v = view ?: return
        val lp = params ?: return
        if (lp.height != WindowManager.LayoutParams.WRAP_CONTENT || v.height <= 0) return
        lp.height = v.height
        ui.lockedHeight = true
        runCatching { wm.updateViewLayout(v, lp) }
    }

    private fun backToMain() {
        inPerfMenu = false
        ui.items = items()
        ui.sel = ui.items.indexOfFirst { it.icon == subFrom }.takeIf { it >= 0 }
            ?: firstSel()
        header()
        poke()
    }

    /** El primer ítem de la primera fila, en el orden elegido (Panel → Orden). */
    private fun firstSel() = panelRows(ui.items).firstOrNull()?.firstOrNull() ?: 0

    /** El mosaico desde el que se abrió el submenú (para volver a él). */
    private var subFrom: ImageVector = Icons.Outlined.Speed

    /** Submenú de frecuencia de la pantalla para la app al frente: la del sistema o una fija (se recuerda por app). */
    private fun showHzMenu() {
        keepHeight()
        inPerfMenu = true
        subFrom = Icons.Outlined.DisplaySettings
        val app = svc.foregroundApp
        val chosen = RefreshRate.forApp(svc, app)
        ui.sub = true; ui.footer = null
        ui.title = tr("Frecuencia de la pantalla", "Screen refresh rate")
        // Sin elección propia: la de todos los juegos (si hay) o la del sistema.
        val games = RefreshRate.forGames(svc)?.takeIf { ZuiGame.inGame(svc) }
        val first = if (games != null) PanelItem(tr("Juegos", "Games"), Icons.Outlined.Restore, sub = "$games Hz", active = chosen == null) { pickHz(null) }
            else PanelItem(tr("Sistema", "System"), Icons.Outlined.Restore, sub = "${RefreshRate.systemPeak(svc)} Hz", active = chosen == null) { pickHz(null) }
        ui.items = listOf(first) +
            RefreshRate.supported(svc).map { hz ->
                PanelItem("$hz Hz", Icons.Outlined.DisplaySettings, sub = if (hz == chosen) tr("Esta app", "This app") else null, active = hz == chosen) { pickHz(hz) }
            }
        ui.sel = ui.items.indexOfFirst { it.active }.coerceAtLeast(0)
        poke()
    }

    /** Submenú de pocas opciones (en una fila al centro, una debajo de otra en el lateral). */
    private fun showMenu(title: String, from: ImageVector, items: List<PanelItem>, footer: String? = null) {
        keepHeight()
        inPerfMenu = true
        subFrom = from
        ui.sub = true; ui.footer = footer
        ui.title = title
        ui.items = items
        ui.sel = items.indexOfFirst { it.active }.coerceAtLeast(0)
        poke()
    }

    /** Proporción de este juego: Completa, 16:9 o 4:3 (se ve al volver a abrirlo). */
    private fun showAspectMenu(pkg: String) {
        val cur = GameAspect.get(svc, pkg)
        showMenu(tr("Proporción", "Aspect"), Icons.Outlined.Crop, GameAspect.Ratio.entries.map { r ->
            PanelItem(r.label, if (r == GameAspect.Ratio.FULL) Icons.Outlined.Fullscreen else Icons.Outlined.Crop, PanelRow.MENU,
                sub = if (r == cur) tr("Actual", "Current") else null, active = r == cur) {
                crossfade { backToMain() }
                if (r != cur) scope.launch {
                    if (GameAspect.set(svc, pkg, r)) { refresh(); toast(tr("Proporción: ${r.label}", "Aspect: ${r.label}"), tr("Reabre el juego para verla", "Reopen the game to see it"), NoteKind.OK) }
                    else toast(tr("Falta Shizuku para cambiar la proporción", "Shizuku is needed to change the aspect"), kind = NoteKind.FAIL)
                }
            }
        }, tr("Solo este juego, se ve al volver a abrirlo · A elegir · B volver", "This game only, shows when reopened · A select · B back"))
    }

    /** Modo lectura de ZUI (`Settings.Global readingmode_switch` y `readingmode_type`: 1 color, 2 blanco y negro). */
    private fun showReadingMenu() {
        val cr = svc.contentResolver
        val on = android.provider.Settings.Global.getInt(cr, "readingmode_switch", 0) == 1
        val type = android.provider.Settings.Global.getInt(cr, "readingmode_type", 1)
        fun set(sw: Int, t: Int?) {
            runCatching { t?.let { android.provider.Settings.Global.putInt(cr, "readingmode_type", it) }; android.provider.Settings.Global.putInt(cr, "readingmode_switch", sw) }
            crossfade { backToMain() }
        }
        showMenu(tr("Modo lectura", "Reading mode"), Icons.AutoMirrored.Outlined.MenuBook, listOf(
            PanelItem(tr("Apagado", "Off"), Icons.Outlined.Close, PanelRow.MENU, active = !on) { set(0, null) },
            PanelItem(tr("Color", "Color"), Icons.Outlined.Palette, PanelRow.MENU, active = on && type != 2) { set(1, 1) },
            PanelItem(tr("Blanco y negro", "Black and white"), Icons.Outlined.Contrast, PanelRow.MENU, active = on && type == 2) { set(1, 2) },
        ))
    }

    /** WiFi o Bluetooth: con Shizuku se cambia y el panel queda abierto mostrando el estado nuevo; sin él, el panel de Android. */
    private fun radio(on: Boolean, onCmd: String, offCmd: String) {
        if (Shell.state != Shell.State.READY) return
        scope.launch {
            Shell.run(if (on) onCmd else offCmd)
            main.postDelayed({ refresh() }, 700)
        }
    }

    private fun openSettings(action: String) {
        runCatching { svc.startActivity(Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    }

    private fun pickHz(hz: Int?) {
        val app = svc.foregroundApp ?: return crossfade { backToMain() }
        RefreshRate.setForApp(svc, app, hz)
        crossfade { backToMain() }
        // Cuando la pantalla ya cambió (unos cientos de ms), el mosaico muestra los Hz nuevos.
        RefreshRate.applyFor(svc, app) { main.postDelayed({ refresh() }, 400) }
    }

    /**
     * Mientras está abierto, encabezado y mosaicos se recalculan cada [LIVE_MS]: el brillo automático que va bajando,
     * enchufar (tiempo de carga), el volumen con los botones, WiFi o Bluetooth cambiados por fuera. Antes solo al abrir
     * o al tocar algo. No en el submenú de rendimiento ni durante un fundido; la selección se mantiene (por nombre).
     */
    private val live: Runnable = object : Runnable {
        override fun run() {
            if (!isOpen) return
            if (!inPerfMenu && fadeAnim == null) { header(); refresh(); scope.launch { readShadow() } }
            main.postDelayed(this, LIVE_MS)
        }
    }
    private val LIVE_MS = 1500L

    /** El panel muestra el submenú de rendimiento (no se reemplaza por la lista principal al confirmar algo). */
    private var inPerfMenu = false

    /**
     * Con el panel abierto el juego se oye más bajo, como en la Switch: el panel pide el audio "con permiso para bajar a
     * los demás" (sin sonar nada) y Android baja al resto hasta que lo suelta al cerrarse. No pausa: las apps que
     * manejan el foco solas solo bajan el volumen ([AudioFocusRequest.setWillPauseWhenDucked] es de quien pide).
     */
    private val duckAudio = svc.getSystemService(android.media.AudioManager::class.java)
    private val duck = android.media.AudioFocusRequest.Builder(android.media.AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
        .setAudioAttributes(android.media.AudioAttributes.Builder().setUsage(android.media.AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
            .setContentType(android.media.AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
        .setWillPauseWhenDucked(false).build()
    private var ducking = false
    /** App a la que se le bajó el volumen (uid) y el que tenía en ZUI, para devolvérselo. */
    private var duckedUid: Int? = null
    private var duckedWas = 1f
    private val duckLock = kotlinx.coroutines.sync.Mutex()
    private fun duckOn() {
        if (ducking || !Prefs.panelDuck(svc)) return
        ducking = true
        runCatching { duckAudio.requestAudioFocus(duck) }
        // Los juegos casi nunca piden el audio, así que Android no los baja: con Shizuku, el volumen por app de ZUI.
        val pkg = svc.foregroundApp?.takeIf { it != svc.packageName } ?: return
        if (Shell.state != Shell.State.READY) return
        val uid = runCatching { svc.packageManager.getApplicationInfo(pkg, 0).uid }.getOrNull() ?: return
        val was = zuiAppVolume(uid)
        duckedUid = uid; duckedWas = was
        val to = was * Prefs.panelDuckLevel(svc)
        scope.launch { duckLock.withLock { Shell.run(Shell.appVolume(uid, to)) } }
    }
    private fun duckOff() {
        if (!ducking) return
        ducking = false
        runCatching { duckAudio.abandonAudioFocusRequest(duck) }
        val uid = duckedUid ?: return
        duckedUid = null
        val back = duckedWas
        // En orden con el de abrir (abrir y cerrar rápido no deja el juego bajo).
        scope.launch { duckLock.withLock { if (Shell.run(Shell.appVolume(uid, back)) == null) Log.w(AutoModeService.TAG, "panel: no se pudo devolver el volumen de la app") } }
    }
    /** El volumen de la app en ZUI (`system zui_app_volume` = ";uid/0.6;uid/1.0…"; 1 si no está). */
    private fun zuiAppVolume(uid: Int): Float =
        runCatching { android.provider.Settings.System.getString(svc.contentResolver, "zui_app_volume") }.getOrNull()
            ?.split(';')?.firstOrNull { it.startsWith("$uid/") }?.substringAfter('/')?.toFloatOrNull()?.coerceIn(0f, 1f) ?: 1f

    fun hide() {
        if (isOpen || freezing) changedAt = android.os.SystemClock.uptimeMillis()
        dropFreeze()
        duckOff()
        main.removeCallbacks(live)
        fadeAnim?.cancel(); fadeAnim = null; ui.fade = 1f
        main.removeCallbacks(timeout)
        main.removeCallbacks(stickRepeat)
        stickDir = 0 to 0
        ui.editing = false
        svc.setPanelSticks(false)
        // Se suelta al instante (deja de recibir botones) pero la ventana se va animada: se desvanece, o se desliza a la
        // derecha en el lateral. Antes se quitaba de golpe y a veces no se veía ninguna animación de salida.
        val v = view; val o = owner
        view = null; owner = null
        // El selector de apps solo se desvanece (deslizarse hacia la derecha era del panel lateral y se veía raro).
        if (v != null) v.animate().alpha(0f).translationX(if (ThemeState.panelSide && !switcher) v.width * 0.5f else 0f).setDuration(160)
            .withEndAction { runCatching { wm.removeView(v) }; o?.destroy() }.start()
        else o?.destroy()
    }

    /** Al apagarse el servicio. */
    fun release() {
        hide()
        flash.hide()
        sounds.release()
        io.shutdown()
        scope.cancel()
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    /**
     * Batería baja, como en la Switch: la tarjeta de los avisos con el ícono en rojo, el nivel y cuánto queda. Se queda
     * 6 s (un toast se olvida y la tablet se apagaba).
     */
    fun lowBattery(level: Int, left: String?) {
        if (AutoRules.lowBatterySound(svc)) sounds.play(R.raw.low_battery)
        flash.show(flash.batteryIcon(level), tr("Batería baja · $level %", "Low battery · $level %"),
            listOfNotNull(left?.let { tr("Quedan $it", "$it left") }, tr("Conecta el cargador", "Plug in the charger")).joinToString(" · "), 6000,
            // Sobre el toast de ZUI (abajo al centro), que no se puede quitar: así no se ven los dos.
            if (AutoRules.lowBatteryOverToast(svc)) NoticePos.entries.first { it.h == 0 && it.v == 1 } else null,
            overToast = AutoRules.lowBatteryOverToast(svc))
    }

    /**
     * Al 5 % sin cargador, como la Switch: "La batería se agotó" y la tablet se suspende. En la tarjeta de los avisos (la
     * de las capturas), sin tapar el juego; después el servicio bloquea la pantalla.
     */
    fun lowBatterySleep(level: Int, preview: Boolean = false) {
        if (AutoRules.lowBatterySound(svc)) sounds.play(R.raw.low_battery)
        flash.show(flash.batteryIcon(level), tr("Batería baja · $level %", "Low battery · $level %"),
            if (preview) tr("Así se ve: la pantalla se bloquearía. Conecta el cargador", "Preview: the screen would lock. Plug in the charger")
            else tr("La tablet entrará en suspensión. Conecta el cargador", "The tablet will go to sleep. Plug in the charger"), 6000,
            if (AutoRules.lowBatteryOverToast(svc)) NoticePos.entries.first { it.h == 0 && it.v == 1 } else null,
            overToast = AutoRules.lowBatteryOverToast(svc))
    }

    /** Jingle de carga (al enchufar). */
    fun chargeJingle() = sounds.play(R.raw.charge)

    /** Shizuku no está corriendo y la app que se abrió usa algo que lo necesita (solo entonces, no al encender). */
    fun shizukuHint() = flash.show(flash.appIcon(Shell.PACKAGE), tr("Shizuku está apagado", "Shizuku is off"),
        tr("Esta app usa funciones que lo necesitan. Ábrelo y aprieta Start", "This app uses features that need it. Open it and press Start"), 6000)

    /** Emulador sin internet y RAOfflineProxy apagado: el atajo para encenderlo (el porqué está en la app). */
    fun raProxyHint() = flash.show(flash.appIcon(RaProxy.PACKAGE), tr("Sin internet", "Offline"),
        tr("Para tus logros, enciende RAOfflineProxy", "For your achievements, turn on RAOfflineProxy"), 4500)

    private var alert: RaAlert? = null
    val alertOpen get() = alert != null
    fun alertKey(e: KeyEvent) { alert?.onKey(e) }
    private fun showAlert(a: RaAlert) { alert?.hide(); hide(); alert = a; a.onClose = { if (alert === a) alert = null }; a.show() }

    // Alertas cortas (título, una línea, A/B): mientras se juega no se lee más. Lo que hay que hacer se dice después
    // de apretar A, en un aviso corto, cuando ya se puede hacer.

    /** Proxy apagado con los emuladores apuntándole: A cierra el juego y abre RAOfflineProxy (para Start); B sigue. */
    fun raStrandedAlert(pkg: String) = showAlert(RaAlert(svc,
        tr("RAOfflineProxy está apagado", "RAOfflineProxy is off"),
        tr("Sin él no hay logros.", "Without it there are no achievements."),
        tr("Cerrar y encenderlo", "Close and turn it on")) {
        scope.launch {
            RaProxy.prepare(svc)
            main.postDelayed({ flash.show(flash.appIcon(RaProxy.PACKAGE), tr("Revisa que diga Stop proxy", "Check it says Stop proxy"),
                tr("Si dice Start, apriétalo; después vuelve al juego", "If it says Start, press it; then go back to the game"), 5000) }, 1200)
        }
    })

    /** El emulador no tiene sesión (o no apunta al proxy): A cierra el juego y abre el emulador para iniciar sesión. */
    fun raSetupAlert(pkg: String, s: RaProxy.Setup) = showAlert(RaAlert(svc,
        if (!s.loggedIn) tr("${s.name} sin sesión", "${s.name} not signed in") else tr("${s.name} sin logros", "No achievements in ${s.name}"),
        if (!s.loggedIn) tr("Sin sesión de RetroAchievements no hay logros.", "Without a RetroAchievements session there are no achievements.")
        else s.problem.orEmpty(),
        if (!s.loggedIn) tr("Cerrar e iniciar sesión", "Close and sign in") else tr("Arreglar", "Fix")) {
        scope.launch {
            if (Shell.state == Shell.State.READY) Shell.run(Shell.stopApp(pkg))
            if (s.loggedIn) RaProxy.open(svc)
            else {
                svc.packageManager.getLaunchIntentForPackage(pkg)?.let { runCatching { svc.startActivity(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } }
                // Dónde se inicia sesión, ya en el emulador.
                // Dolphin guarda la sesión recién al salir (con Atrás; cerrado a la fuerza la pierde): decirlo.
                main.postDelayed({ flash.show(flash.appIcon(pkg), tr("Ajustes → RetroAchievements → Iniciar sesión", "Settings → RetroAchievements → Sign in"),
                    tr("Después sal con Atrás hasta cerrar y vuelve a abrir el juego", "Then press Back until it closes and open the game again"), 9000) }, 1500)
                // Y avisar cuando quedó: se mira su configuración cada 3 s (hasta 5 min). Sin esto no había cómo saber
                // que ya estaba y se podía volver al juego. (Relanzarlo solo no se puede: el launcher lo abre con su archivo.)
                if (Shell.state == Shell.State.READY) {
                    repeat(100) {
                        kotlinx.coroutines.delay(3000)
                        if (RaProxy.setup(pkg)?.loggedIn == true) {
                            RaProxy.setupNow = null
                            main.post { flash.show(flash.appIcon(pkg), tr("Sesión guardada", "Session saved"),
                                tr("Ya puedes abrir el juego, con logros", "You can open the game now, with achievements"), 6000) }
                            return@launch
                        }
                    }
                }
            }
        }
    })



    /** Al empezar a transmitir: la guía va al PC, así que las capturas se sacan de otra forma. */
    fun streamTip() {
        // Solo el atajo; la explicación (la guía va al PC) está en Controles.
        val ds5 = ModeSwitcher.detect() == PadMode.DS5
        // Lo que cambia transmitiendo (la guía es del PC): cómo abrir el panel, el menú de la app y las capturas.
        val app = svc.foregroundApp
        fun keys(c: AutoRules.Chord) = AutoRules.chordKeys(svc, c).let { "${it.first.label} + ${it.second.label}" }
        val panelOn = AutoRules.chordActive(svc, AutoRules.Chord.PANEL, app)
        val tapPanel = panelOn && AutoRules.chordPress(svc) == AutoRules.Press.TAP
        val lines = listOfNotNull(
            if (panelOn) tr("Panel: ", "Panel: ") + keys(AutoRules.Chord.PANEL) else null,
            if (AutoRules.chordActive(svc, AutoRules.Chord.BACK, app)) tr("Menú: ", "Menu: ") + keys(AutoRules.Chord.BACK) else null,
            when {
                AutoRules.chordActive(svc, AutoRules.Chord.SHOT, app) -> tr("Capturas: ", "Screenshots: ") + keys(AutoRules.Chord.SHOT)
                ds5 -> tr("Capturas: M dos veces", "Screenshots: M twice")
                tapPanel -> tr("Capturas: mantener ", "Screenshots: hold ") + keys(AutoRules.Chord.PANEL)
                else -> null
            }
        )
        flash.show(flash.appIcon(svc.foregroundApp), tr("Transmitiendo", "Streaming"), lines.joinToString(" · "), 5000)
    }

    /** Ejemplo del aviso de captura (desde Ajustes), con una miniatura de muestra y el sonido elegido. */
    fun previewShot() {
        flash.show(flash.sample())
        sounds.play(AutoRules.shotSound(svc))
    }

    /**
     * Tecla mientras el panel está abierto. Se queda con los botones del control (no llegan al juego);
     * el resto (volumen, encendido) pasa normal.
     */
    fun onKey(e: KeyEvent): Boolean {
        val pad = KeyEvent.isGamepadButton(e.keyCode) || e.isFromSource(InputDevice.SOURCE_GAMEPAD) ||
            e.isFromSource(InputDevice.SOURCE_DPAD)
        if (!pad) return false
        if (e.action != KeyEvent.ACTION_DOWN) return true
        poke()
        val item = ui.items.getOrNull(ui.sel)
        if (ui.editing && item?.adjust != null) {
            when (e.keyCode) {
                KeyEvent.KEYCODE_DPAD_LEFT -> adjustSel(-1)
                KeyEvent.KEYCODE_DPAD_RIGHT -> adjustSel(1)
                KeyEvent.KEYCODE_BUTTON_Y -> if (e.repeatCount == 0) { item.alt?.invoke(); refresh() }
                KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_BACK ->
                    if (e.repeatCount == 0) ui.editing = false
                KeyEvent.KEYCODE_BUTTON_MODE -> if (e.repeatCount == 0) hide()
            }
            return true
        }
        val closeKey = if (switcher) KeyEvent.KEYCODE_BUTTON_X else KeyEvent.KEYCODE_BUTTON_Y
        if (closeArmed != null && e.keyCode != closeKey) {
            closeArmed = null; main.removeCallbacks(disarm); refresh()
            // En el selector, B con la pregunta de cerrar a la vista es "no" (no sale del selector).
            if (switcher && (e.keyCode == KeyEvent.KEYCODE_BUTTON_B || e.keyCode == KeyEvent.KEYCODE_BACK)) return true
        }
        // Panel lateral con el foco en las pestañas: A vuelve a la lista (no corre la fila elegida).
        if (ThemeState.panelSide && !switcher && ui.onTabs && (e.keyCode == KeyEvent.KEYCODE_BUTTON_A || e.keyCode == KeyEvent.KEYCODE_DPAD_CENTER)) {
            if (e.repeatCount == 0) ui.onTabs = false
            return true
        }
        // Panel lateral: LB y RB cambian de pestaña (como en toda la app: LB/RB cambian de sección).
        if (ThemeState.panelSide && !switcher && (e.keyCode == KeyEvent.KEYCODE_BUTTON_L1 || e.keyCode == KeyEvent.KEYCODE_BUTTON_R1)) {
            if (e.repeatCount == 0) {
                val tabs = quickTabs(ui.items, ui.sub)
                val t = quickTabOf(ui, tabs)
                val n = (t + if (e.keyCode == KeyEvent.KEYCODE_BUTTON_R1) 1 else -1).coerceIn(0, (tabs.size - 1).coerceAtLeast(0))
                if (n != t) { ui.tab = n; ui.sel = tabs[n].first(); ui.editing = false; UiSounds.play(svc, UiSounds.Kind.TAB, panel = true) }
            }
            return true
        }
        // Panel lateral: X fija o quita lo elegido de la primera pestaña ("Fijados").
        if (ThemeState.panelSide && !switcher && !ui.sub && !ui.onTabs && e.keyCode == KeyEvent.KEYCODE_BUTTON_X) {
            if (e.repeatCount == 0) item?.takeIf { it.pinnable() }?.tile?.let { tile ->
                val before = quickTabs(ui.items, ui.sub)
                val t = quickTabOf(ui, before)
                val p = before.getOrNull(t)?.indexOf(ui.sel) ?: 0
                val now = ThemeState.panelPinned.let { if (tile in it) it - tile else it + tile }
                ThemeState.panelPinned = now; Prefs.setPanelPinned(svc, now)
                UiSounds.play(svc, UiSounds.Kind.SELECT, panel = true)
                // Que se note: un aviso corto (además de la chinche en la fila).
                if (tile in now) toast(tr("${item.label} en Fijados", "${item.label} pinned"), kind = NoteKind.OK)
                else toast(tr("${item.label} fuera de Fijados", "${item.label} unpinned"), kind = NoteKind.INFO)
                refresh()
                // Si se quitó estando en "Fijados", se queda en esa pestaña (en la fila que ocupa su lugar).
                val after = quickTabs(ui.items, ui.sub)
                after.getOrNull(t)?.takeIf { ui.sel !in it && it.isNotEmpty() }?.let { ui.tab = t; ui.sel = it[p.coerceIn(0, it.size - 1)] }
            }
            return true
        }
        // En el selector, LB y RB cambian de sección (Abiertas ↔ Todas las apps), como en la barra de Inicio. Entre las
        // abiertas se pasa con la cruceta.
        if (switcher && (e.keyCode == KeyEvent.KEYCODE_BUTTON_L1 || e.keyCode == KeyEvent.KEYCODE_BUTTON_R1)) {
            if (e.repeatCount == 0) {
                val toAll = e.keyCode == KeyEvent.KEYCODE_BUTTON_R1
                if (toAll && !allApps) { openAllApps(); UiSounds.play(svc, UiSounds.Kind.TAB, panel = true) }
                else if (!toAll && allApps) { leaveAllApps(); ui.sel = 0; UiSounds.play(svc, UiSounds.Kind.TAB, panel = true) }
            }
            return true
        }
        // En el selector, X cierra la app elegida (como en las consolas); Y no hace nada.
        // En el selector: X cierra una app abierta; Y fija o quita como favorita cualquier app (abierta o de abajo).
        if (switcher && (e.keyCode == KeyEvent.KEYCODE_BUTTON_X || e.keyCode == KeyEvent.KEYCODE_BUTTON_Y)) {
            val open = item?.section == PanelRow.RECENT
            if (e.repeatCount == 0) when {
                e.keyCode == KeyEvent.KEYCODE_BUTTON_X && open -> item?.alt?.invoke()
                e.keyCode == KeyEvent.KEYCODE_BUTTON_Y && open -> item?.pkg?.let { p ->
                    RecentApps.toggleFavorite(svc, p); val sel = ui.sel; ui.items = items(); ui.sel = sel.coerceAtMost(ui.items.size - 1)
                    UiSounds.play(svc, UiSounds.Kind.SELECT, panel = true)
                }
                e.keyCode == KeyEvent.KEYCODE_BUTTON_Y && item?.pkg != null -> item.alt?.invoke()
            }
            return true
        }
        // Sonidos de navegación del panel (si se pidieron también aquí).
        when (e.keyCode) {
            // La cruceta suena en moveGrid, solo si la selección cambió.
            KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_DPAD_CENTER -> if (e.repeatCount == 0) UiSounds.play(svc, UiSounds.Kind.SELECT, panel = true)
            KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_BACK, KeyEvent.KEYCODE_BUTTON_MODE -> if (e.repeatCount == 0) UiSounds.play(svc, UiSounds.Kind.BACK, panel = true)
        }
        when (e.keyCode) {
            KeyEvent.KEYCODE_DPAD_LEFT -> moveGrid(-1, 0)
            KeyEvent.KEYCODE_DPAD_RIGHT -> moveGrid(1, 0)
            KeyEvent.KEYCODE_DPAD_UP -> moveGrid(0, -1)
            KeyEvent.KEYCODE_DPAD_DOWN -> moveGrid(0, 1)
            KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_DPAD_CENTER -> if (e.repeatCount == 0) {
                if (item?.adjust != null) ui.editing = true else item?.run?.invoke()
            }
            // B o tocar el botón Legion lo cierran (mantenerlo es lo que lo abre).
            // En un submenú B vuelve al panel.
            KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_BACK -> if (e.repeatCount == 0) {
                if (inPerfMenu) crossfade { backToMain() } else if (allApps) leaveAllApps() else hide()
            }
            KeyEvent.KEYCODE_BUTTON_MODE -> if (e.repeatCount == 0) hide()
            // Y: la otra acción del mosaico (WiFi y Bluetooth: encender o apagar sin abrir la lista).
            KeyEvent.KEYCODE_BUTTON_Y -> if (e.repeatCount == 0 && item?.alt != null && item.adjust == null) { item.alt.invoke(); refresh() }
        }
        return true
    }

    /**
     * Stick izquierdo o cruceta (en X-Input y DS5 la cruceta llega como eje, no como tecla): ← → dentro de la fila,
     * ↑ ↓ entre filas; ajustando, ← → cambian el valor. Un paso al inclinarlo y, si se mantiene, se repite.
     */
    fun onStick(e: MotionEvent) {
        val hx = e.getAxisValue(MotionEvent.AXIS_HAT_X)
        val hy = e.getAxisValue(MotionEvent.AXIS_HAT_Y)
        val x = if (kotlin.math.abs(hx) > 0.5f) hx else e.getAxisValue(MotionEvent.AXIS_X)
        val y = if (kotlin.math.abs(hy) > 0.5f) hy else e.getAxisValue(MotionEvent.AXIS_Y)
        // El eje más inclinado gana (en diagonal no se mueve en los dos).
        val dir = when {
            kotlin.math.abs(x) >= kotlin.math.abs(y) && kotlin.math.abs(x) > 0.6f -> (if (x > 0) 1 else -1) to 0
            kotlin.math.abs(y) > 0.6f -> 0 to (if (y > 0) 1 else -1)
            kotlin.math.abs(x) < 0.3f && kotlin.math.abs(y) < 0.3f -> 0 to 0
            else -> return   // entre medio: se mantiene lo de antes
        }
        if (dir == stickDir) return
        stickDir = dir
        main.removeCallbacks(stickRepeat)
        if (dir == 0 to 0) return
        stickStep()
        main.postDelayed(stickRepeat, 400)
    }

    private var stickDir = 0 to 0
    private val stickRepeat: Runnable = object : Runnable {
        override fun run() {
            if (stickDir == 0 to 0 || !isOpen) return
            stickStep()
            main.postDelayed(this, 140)
        }
    }

    private fun stickStep() {
        poke()
        val (dx, dy) = stickDir
        val item = ui.items.getOrNull(ui.sel)
        if (ui.editing && item?.adjust != null) {
            if (dx != 0) adjustSel(dx)
            return
        }
        moveGrid(dx, dy)
    }

    /** Ajusta la barra elegida (brillo, volumen); suena solo si el valor cambió (no en 0 ni en el máximo). */
    private fun adjustSel(dir: Int) {
        val before = ui.items.getOrNull(ui.sel)?.level
        ui.items.getOrNull(ui.sel)?.adjust?.invoke(dir)
        refresh()
        if (ui.items.getOrNull(ui.sel)?.level != before) UiSounds.play(svc, UiSounds.Kind.MOVE, panel = true)
    }

    /**
     * Mover en la grilla, sin dar la vuelta. Entre filas de distinto largo se mantiene el lado (cada fila llena el
     * ancho): de la barra de brillo se baja a los mosaicos de la izquierda. Una fila de un solo mosaico (Mouse, una
     * barra) no tiene lado: se sigue por la columna de antes, o por la izquierda.
     */
    private fun moveGrid(dx: Int, dy: Int) {
        val before = ui.sel to recentStart
        moveGridInner(dx, dy)
        // Suena solo si se movió (en el borde, mantener la cruceta o el stick no repite el sonido).
        if ((ui.sel to recentStart) != before) UiSounds.play(svc, UiSounds.Kind.MOVE, panel = true)
    }

    private fun moveGridInner(dx: Int, dy: Int) {
        // El selector son dos filas: las recientes y todas las apps. ← → dentro de la fila; ↑ ↓ de una a la otra (a la
        // misma posición, o la última si la otra es más corta).
        // Panel lateral (pestañas y filas): ↑ ↓ recorren las filas de la pestaña. El brillo y el volumen se mueven
        // entrando con A (← →, y A o B para salir), como en el resto del panel. Las pestañas, con LB/RB (ver onKey).
        // ← desde la primera columna entra a las pestañas: ahí ↑ ↓ las recorren y → (o A) vuelve a la lista. En una línea
        // con barra y botón (brillo y brillo automático), ← → pasan entre los dos.
        if (ThemeState.panelSide && !switcher) {
            val tabs = quickTabs(ui.items, ui.sub)
            val t = quickTabOf(ui, tabs)
            val rows = tabs.getOrNull(t) ?: return
            if (ui.onTabs) {
                if (dy != 0) tabs.getOrNull(t + dy)?.let { ui.tab = t + dy; ui.sel = it.first() }
                else if (dx > 0) ui.onTabs = false
                return
            }
            val lines = quickLines(ui.items, rows)
            val l = lines.indexOfFirst { ui.sel in it }.coerceAtLeast(0)
            val c = lines[l].indexOf(ui.sel).coerceAtLeast(0)
            when {
                dy != 0 -> lines.getOrNull(l + dy)?.let { ui.sel = it[c.coerceAtMost(it.size - 1)] }
                dx < 0 && c == 0 -> { if (tabs.size > 1) ui.onTabs = true }
                dx != 0 -> ui.sel = lines[l][(c + dx).coerceIn(0, lines[l].size - 1)]
            }
            return
        }
        // Todas las apps: una cuadrícula de [SWITCHER_COLS] columnas.
        if (switcher && allApps) {
            val n = ui.items.size; if (n == 0) return
            val c = ui.sel % SWITCHER_COLS
            ui.sel = when {
                dx != 0 && c + dx in 0 until SWITCHER_COLS -> (ui.sel + dx).coerceIn(0, n - 1)
                dy != 0 -> (ui.sel + dy * SWITCHER_COLS).takeIf { it in 0 until n } ?: ui.sel
                else -> ui.sel
            }
            return
        }
        if (switcher) {
            val rows = ui.items.indices.groupBy { ui.items[it].section == PanelRow.RECENT }.let { m -> listOfNotNull(m[true], m[false]) }
            val r = rows.indexOfFirst { ui.sel in it }.takeIf { it >= 0 } ?: return
            val c = rows[r].indexOf(ui.sel)
            if (dx != 0) ui.sel = rows[r][(c + dx).coerceIn(0, rows[r].size - 1)]
            else if (dy != 0) rows.getOrNull(r + dy)?.let { ui.sel = it[c.coerceAtMost(it.size - 1)] }
            return
        }
        val rows = panelRows(ui.items)
        val r = rows.indexOfFirst { ui.sel in it }.takeIf { it >= 0 } ?: return
        val c = rows[r].indexOf(ui.sel)
        if (dy != 0) {
            val nr = (r + dy).coerceIn(0, rows.size - 1)
            if (nr == r) return
            // Posición horizontal de 0 a 1 para pasar entre filas de distinto largo. Desde un mosaico solo en su fila,
            // la columna en que se venía (antes, el centro caía en el de la derecha).
            val x = if (rows[r].size > 1) (c + 0.5f) / rows[r].size else navX ?: 0f
            if (rows[r].size > 1) navX = x
            ui.sel = rows[nr][(x * rows[nr].size).toInt().coerceIn(0, rows[nr].size - 1)]
        } else if (dx != 0) {
            // En el borde de los recientes, pasa a las siguientes (la selección queda en el mismo lugar).
            if (c + dx !in rows[r].indices && ui.items[ui.sel].section == PanelRow.RECENT && pageRecents(dx)) {
                ui.sel = panelRows(ui.items).getOrNull(r)?.let { it[c.coerceAtMost(it.size - 1)] } ?: ui.sel
                return
            }
            ui.sel = rows[r][(c + dx).coerceIn(0, rows[r].size - 1)]
            navX = null
        }
    }

    /** Columna (0 a 1) de la última fila de varios mosaicos por la que se pasó; null = ninguna aún. */
    private var navX: Float? = null

    /** Primera reciente a la vista: se ven de a [COLUMNS] y se pasa de una en una. */
    private var recentStart = 0
    private var recentTotal = 0

    /** Corre los recientes una posición; false si ya estaba en el borde. */
    private fun pageRecents(dx: Int): Boolean {
        val next = (recentStart + dx).coerceIn(0, (recentTotal - COLUMNS).coerceAtLeast(0))
        if (next == recentStart) return false
        recentStart = next
        ui.items = items()
        return true
    }

    /** Con el dedo en una barra: fija el nivel. */
    private fun setLevel(i: Int, f: Float) {
        poke()
        ui.sel = i
        ui.items.getOrNull(i)?.set?.invoke(f.coerceIn(0f, 1f))
        refresh()
    }

    /** Vuelve a armar los ítems (cambió un valor: brillo, volumen) sin mover la selección. */
    private fun refresh() {
        // En "Todas las apps" no hay nada que cambie solo (y armar los ítems de siempre la cerraba).
        if (!isOpen || inPerfMenu || allApps) return
        // La selección sigue en el mismo mosaico aunque la lista cambie (al cerrar una reciente se corría).
        val sel = ui.sel
        val label = ui.items.getOrNull(sel)?.label
        ui.items = items()
        ui.sel = ui.items.indexOfFirst { it.label == label }.takeIf { it >= 0 } ?: sel.coerceAtMost(ui.items.size - 1)
    }

    /** App reciente marcada para cerrar (primer Y); se olvida a los 3 s o al moverse. */
    private var closeArmed: String? = null
    private val disarm = Runnable { if (closeArmed != null) { closeArmed = null; refresh() } }

    /**
     * Cerrar una app reciente desde el panel, como Detener en Memoria: Y la marca y otro Y la cierra (para no cerrar
     * un juego sin querer). Sale de la lista; detenerla de verdad necesita Shizuku (sin él solo se quita de la lista).
     */
    private fun closeRecent(pkg: String) {
        main.removeCallbacks(disarm)
        if (closeArmed != pkg) { closeArmed = pkg; main.postDelayed(disarm, 3000); refresh(); return }
        closeArmed = null
        val name = RecentApps.label(svc, pkg)
        if (pkg == RaProxy.PACKAGE && RaProxy.activeNow == true) {
            toast(tr("Apágalo desde su app", "Turn it off from its app"),
                tr("Toca Stop proxy", "Tap Stop proxy"))
            refresh(); return
        }
        // La app de ahora (primera ficha del selector): se cierra del todo con Shizuku y se vuelve al inicio de Android.
        // Sin Shizuku no se puede cerrar la que está al frente: se avisa.
        if (pkg == svc.foregroundApp) {
            if (Shell.state != Shell.State.READY) {
                toast(tr("Falta Shizuku para cerrar esta app", "Shizuku is needed to close this app"), kind = NoteKind.INFO)
                refresh(); return
            }
            RecentApps.forget(svc, pkg)
            // El selector queda abierto (antes se cerraba con la app): se va al inicio de Android por detrás y el cambio
            // de app que eso provoca no lo cierra (ver keepSwitcher).
            if (switcher) keepSwitcherUntil = android.os.SystemClock.uptimeMillis() + 3000 else hide()
            svc.performGlobalAction(android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_HOME)
            scope.launch {
                Memory.stop(svc, pkg)
                if (switcher && isOpen) {
                    delay(400)   // que el inicio ya esté al frente (la ficha de "Ahora" desaparece)
                    ui.items = items()
                    ui.sel = ui.items.indexOfFirst { it.section == PanelRow.RECENT }.coerceAtLeast(0)
                }
            }
            return
        }
        RecentApps.forget(svc, pkg)
        // En el selector no hace falta el aviso: la tarjeta en rojo ya preguntó y la app desaparece de la fila.
        if (Shell.state == Shell.State.READY) {
            scope.launch { Memory.stop(svc, pkg) }
            if (!switcher) toast(tr("$name cerrada", "$name closed"), kind = NoteKind.OK)
        } else if (switcher) scope.launch(Dispatchers.IO) {
            // Sin Shizuku: que Android detenga sus procesos en segundo plano (es lo que se puede sin permisos especiales).
            runCatching { svc.getSystemService(android.app.ActivityManager::class.java).killBackgroundProcesses(pkg) }
        } else toast(tr("$name sigue abierta (falta Shizuku)", "$name is still running (needs Shizuku)"))
        // En el selector, la selección sigue en la fila de las abiertas: en la que quedó en ese lugar (o la anterior, si
        // era la última). Antes saltaba a "Abrir otra app".
        val at = if (switcher) ui.items.filter { it.section == PanelRow.RECENT }.indexOfFirst { it.label == name } else -1
        refresh()
        if (switcher) {
            val left = ui.items.indices.filter { ui.items[it].section == PanelRow.RECENT }
            if (left.isNotEmpty()) ui.sel = left[at.coerceIn(0, left.size - 1)]
            else if (ui.items.isEmpty()) hide() else ui.sel = 0
            header()   // la memoria y la app que se cerraría primero cambiaron
        }
    }

    /**
     * Con audífonos, Android no deja pasar de ~73 % sin confirmar su aviso de volumen alto (volumen seguro), y sin su
     * interfaz el panel solo se quedaba pegado. Se cierra el panel y se pide subir con la interfaz de Android, que
     * muestra el aviso para aceptarlo (con el dedo o el control). Después ya sube normal (Android lo recuerda ~20 h).
     */
    private fun safeVolumeAsk() {
        hide()
        main.postDelayed({ SystemLevels.raiseWithUi(svc) }, 250)
    }

    /** Prueba desde el PC (receptor de prueba del servicio): mover la selección como la cruceta. */
    internal fun testMove(dx: Int, dy: Int) { if (isOpen) { poke(); moveGrid(dx, dy) } }
    /** Prueba desde el PC: A sobre lo elegido. */
    internal fun testPick() { if (isOpen) { poke(); ui.items.getOrNull(ui.sel)?.run?.invoke() } }
    /** Prueba desde el PC: Y sobre lo elegido. */
    internal fun testAlt() { if (isOpen) { poke(); ui.items.getOrNull(ui.sel)?.alt?.invoke() } }

    private fun poke() {
        main.removeCallbacks(timeout)
        main.postDelayed(timeout, 10_000)
    }

    /** Agrega el mosaico salvo que se haya ocultado (Panel → Qué se muestra). */
    // El ítem guarda su mosaico (para fijarlo en "Fijados"; antes solo quedaba en tileOf y nada se podía fijar).
    private fun MutableList<PanelItem>.addTile(t: PanelTile, i: PanelItem) { if (t !in ThemeState.panelHidden) { tileOf[i] = t; if (i.tile == null) i.tile = t; add(i) } }
    /** De qué mosaico es cada ítem (para ordenarlos como se eligió en Panel → Editar mosaicos). */
    private val tileOf = java.util.IdentityHashMap<PanelItem, PanelTile>()

    /** Acciones según lo que hay ahora: el panel de ZUI solo en modo juego, los modos según el actual. */
    private fun items(): List<PanelItem> { tileOf.clear(); return arrangePanel(buildItems()) { tileOf[it] ?: it.tile } }

    /** Selector de apps mostrando "Todas las apps" (la cuadrícula completa); B vuelve a la fila corta. */
    private var allApps = false

    /** El selector muestra como primera ficha la app de ahora. */
    private var hereShown = false

    /** Se abre desde el cajón (no un launcher ni una pantalla del sistema): puede ir como ficha en el selector. */
    private fun launchableHere(pkg: String) = svc.packageManager.getLaunchIntentForPackage(pkg) != null && pkg != ZuiGame.PACKAGE &&
        !pkg.startsWith("com.android.systemui") && pkg !in homeApps
    /** Los inicios de Android (el launcher no sale como "Ahora" en el selector). */
    private val homeApps by lazy {
        svc.packageManager.queryIntentActivities(android.content.Intent(android.content.Intent.ACTION_MAIN).addCategory(android.content.Intent.CATEGORY_HOME), 0)
            .map { it.activityInfo.packageName }.toSet()
    }

    /** Una app para abrir en el selector: A la abre; Y la fija como favorita (o la quita), marcada con [PanelItem.active]. */
    private fun appItem(pkg: String) = PanelItem(RecentApps.label(svc, pkg), Icons.Outlined.Layers, PanelRow.MENU,
        appIcon = RecentApps.icon(svc, pkg), active = pkg in RecentApps.favorites(svc), pkg = pkg,
        alt = {
            RecentApps.toggleFavorite(svc, pkg)
            val sel = ui.sel
            if (allApps) refreshAll() else ui.items = items()
            ui.sel = sel.coerceAtMost(ui.items.size - 1)
        }) { hide(); RecentApps.open(svc, pkg) }

    /** Los ítems de la cuadrícula de todas las apps (sin la de ahora), por nombre con los juegos primero. */
    private fun refreshAll() {
        ui.items = RecentApps.launchable(svc).filter { it != svc.foregroundApp }.map { appItem(it) }
    }

    /**
     * Abre "Todas las apps" al instante (vacía: el selector muestra un esqueleto) y carga los nombres y los íconos fuera
     * del hilo principal. Antes se cargaba todo antes de cambiar y se trababa un momento.
     */
    private fun openAllApps() {
        allApps = true; ui.allApps = true; ui.items = emptyList(); ui.sel = 0
        scope.launch {
            val pkgs = withContext(Dispatchers.IO) {
                RecentApps.launchable(svc).filter { it != svc.foregroundApp }.onEach { RecentApps.icon(svc, it) }
            }
            if (allApps && isOpen) { ui.items = pkgs.map { appItem(it) }; ui.sel = 0 }
        }
    }

    /** De "Todas las apps" a la fila corta, con la selección en "Todas las apps". */
    private fun leaveAllApps() {
        allApps = false; ui.allApps = false
        ui.items = items()
        ui.sel = ui.items.indexOfLast { it.appIcon == null && it.section == PanelRow.MENU }.takeIf { it >= 0 } ?: 0
    }

    private fun buildItems(): List<PanelItem> = buildList {
        // Apps usadas hace poco (sin la de ahora): volver a ellas como a un juego en suspensión.
        // Y (o mantener con el dedo) dos veces la cierra: la primera la marca, la segunda confirma.
        // Sin RAOfflineProxy ni Shizuku: son servicios que tienen que quedar abiertos (cerrarlos rompe los logros o
        // lo que usa Shizuku); se abren desde Logros o desde Ajustes.
        val recents = RecentApps.list(svc).filter { it != svc.foregroundApp && it != RaProxy.PACKAGE && it != Shell.PACKAGE }
        recentTotal = recents.size
        recentStart = recentStart.coerceIn(0, (recents.size - COLUMNS).coerceAtLeast(0))
        ui.recentInfo = if (recents.size > COLUMNS) tr("${recentStart + 1}–${minOf(recentStart + COLUMNS, recents.size)} de ${recents.size}",
            "${recentStart + 1}–${minOf(recentStart + COLUMNS, recents.size)} of ${recents.size}") else null
        // En el selector, primero la app en la que estás (como en el modo Xbox: se ve achicada entre las demás y se puede
        // cerrar o volver a ella); A vuelve a ella, X la cierra.
        val here = svc.foregroundApp?.takeIf { switcher && it != svc.packageName && launchableHere(it) }
        hereShown = here != null
        if (here != null) {
            val armed = closeArmed == here
            add(PanelItem(RecentApps.label(svc, here), Icons.Outlined.Layers, PanelRow.RECENT,
                active = here in RecentApps.favorites(svc), sub = tr("Ahora", "Now"), danger = armed,
                appIcon = RecentApps.icon(svc, here), thumb = AppThumbs.get(svc, here), pkg = here,
                alt = { closeRecent(here) }) { hide() })
        }
        // En el selector van todas en una fila (se desplaza sola); en el panel, de a [COLUMNS].
        (if (switcher) recents else recents.drop(recentStart).take(COLUMNS)).forEach { pkg ->
            val armed = closeArmed == pkg
            val item = PanelItem(RecentApps.label(svc, pkg), Icons.Outlined.Layers, PanelRow.RECENT,
                active = switcher && pkg in RecentApps.favorites(svc),   // en el selector: favorita (estrella en su ficha)
                sub = if (switcher) RecentApps.ago(svc, pkg) else if (armed) tr("¿Cerrar? Pulsa Y", "Close? Press Y") else tr("Volver", "Resume"),
                danger = armed, appIcon = RecentApps.icon(svc, pkg), thumb = if (switcher) AppThumbs.get(svc, pkg) else null, pkg = pkg,
                alt = { closeRecent(pkg) }) { hide(); RecentApps.open(svc, pkg) }
            // En el selector salen siempre (aunque se hayan ocultado del panel).
            if (switcher) add(item) else addTile(PanelTile.RECENTS, item)
        }
        // El selector: las recientes y, en otra fila, todas las apps para abrir una nueva (una guía, el navegador…).
        if (switcher) {
            // Abajo tus favoritas, siempre en su lugar: también las que están abiertas (arriba salen como ficha y aquí
            // igual, para que no se muevan de donde uno está acostumbrado a encontrarlas).
            val launch = RecentApps.launchable(svc)
            val favs = RecentApps.favorites(svc).filter { it in launch }.take(SWITCHER_FAVS)
            favs.forEach { add(appItem(it)) }
            // Al final, ir al inicio de Android (como la casita).
            add(PanelItem(tr("Inicio", "Home"), Icons.Outlined.Home, PanelRow.MENU) {
                hide(); svc.performGlobalAction(android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_HOME)
            })
            // Sin "Añadir" ni "Todas las apps" aquí: las dos llevaban a lo mismo que RB en la barra de abajo.
            return@buildList
        }
        // Arriba, brillo y volumen como barras (se arrastran con el dedo o se ajustan con A y ← →).
        // Cada barra con su botón al lado (brillo automático, silencio), que también se toca con el dedo.
        if (SystemLevels.canBrightness(svc)) {
            val auto = SystemLevels.autoBrightness(svc)
            val b = SystemLevels.brightness(svc)
            addTile(PanelTile.BRIGHTNESS, PanelItem(
                tr("Brillo", "Brightness"), Icons.Outlined.BrightnessMedium, PanelRow.SLIDER, sub = if (auto) tr("Auto · $b %", "Auto · $b %") else "$b %",
                adjust = { SystemLevels.stepBrightness(svc, it) }, level = b / 100f, set = { SystemLevels.setBrightness(svc, it) },
                hint = tr("← → ajustar · A o B listo", "← → adjust · A or B done")
            ))
            addTile(PanelTile.BRIGHTNESS, PanelItem(tr("Brillo automático", "Auto brightness"), Icons.Outlined.BrightnessAuto, PanelRow.SLIDER, active = auto) {
                SystemLevels.setAutoBrightness(svc, !auto)
                // En un juego: también lo que hace Game Assistant al entrar a los juegos (apagarlo o no), y se avisa.
                if (ZuiGame.inGame(svc) && SystemLevels.setAutoInGames(svc, !auto).isSuccess)
                    toast(if (!auto) tr("Brillo automático encendido", "Auto brightness on") else tr("Brillo automático apagado", "Auto brightness off"),
                        kind = NoteKind.OK)
                refresh()
            })
        }
        val vol = SystemLevels.volume(svc)
        addTile(PanelTile.VOLUME, PanelItem(
            tr("Volumen", "Volume"), Icons.AutoMirrored.Outlined.VolumeUp, PanelRow.SLIDER, sub = if (vol == 0) tr("Silencio", "Muted") else "$vol %",
            adjust = { if (!SystemLevels.stepVolume(svc, it)) safeVolumeAsk() }, level = vol / 100f,
            set = { if (!SystemLevels.setVolume(svc, it)) safeVolumeAsk() },
            hint = tr("← → ajustar · A o B listo", "← → adjust · A or B done")
        ))
        addTile(PanelTile.VOLUME, PanelItem(tr("Silenciar", "Mute"), Icons.AutoMirrored.Outlined.VolumeOff, PanelRow.SLIDER, active = vol == 0) {
            SystemLevels.toggleMute(svc); refresh()
        })
        // Sin Shizuku lo que lo necesita no sale; en su lugar, un solo mosaico resaltado para activarlo (si la app de
        // Shizuku está instalada y no se apagó ese aviso en Ajustes).
        val ready = Shell.state == Shell.State.READY
        if (!ready && Shell.launchIntent(svc) != null && AutoRules.shizukuTile(svc))
            add(PanelItem(if (Shell.state == Shell.State.NO_PERMISSION) tr("Dar permiso", "Grant permission") else tr("Activar Shizuku", "Start Shizuku"),
                Icons.Outlined.PowerSettingsNew, active = true, sub = tr("Bypass, rendimiento y más", "Bypass, performance and more"), run = ::fixShizuku))
        // El juego. La captura toma solo la ventana del juego: no hace falta esperar a que el panel desaparezca.
        addTile(PanelTile.SHOT, PanelItem(tr("Captura", "Screenshot"), Icons.Outlined.Screenshot, sub = tr("Guía + RB", "Guide + RB")) { hide(); screenshot() })
        // Grabar con la grabadora de Legion (ZUI): empezar o parar.
        val rec = recState() == 1
        addTile(PanelTile.RECORD, PanelItem(if (rec) tr("Parar grabación", "Stop recording") else tr("Grabar", "Record"), Icons.Outlined.Videocam,
            sub = if (rec) tr("Grabando · Guía + LT", "Recording · Guide + LT") else tr("Guía + LT", "Guide + LT"), active = rec, danger = rec) { toggleRecord() })
        // Shadow Rec de Game Assistant (en un juego): encendido, A guarda los últimos segundos e Y lo apaga.
        if (ZuiGame.inGame(svc)) {
            val shadow = shadowOn()
            addTile(PanelTile.SHADOW, PanelItem("Shadow Rec", Icons.Outlined.History, active = shadow,
                sub = if (shadow) tr("Encendido", "On") else tr("Apagado", "Off"),
                foot = if (shadow) tr("A guardar clip (Guía + RT) · Y apagar · B cerrar", "A save clip (Guide + RT) · Y turn off · B close")
                    else tr("A encender (Guía + RT) · B cerrar", "A turn on (Guide + RT) · B close"),
                alt = { if (shadowOn()) { hide(); shadowToggle() } }) { shadowAction() })
        }
        // Logros sin internet (RAOfflineProxy): en un emulador, si está instalado. Encendido = en color; A lo abre.
        if (RaProxy.isEmulator(svc.foregroundApp) && RaProxy.installed(svc)) {
            val on = RaProxy.activeNow
            // Encendido pero al emulador le falta algo (sesión, apuntar al proxy): en rojo y qué falta.
            val problem = RaProxy.setupNow?.takeIf { on == true }?.problem
                ?: if (on == false && RaProxy.strandedNow) tr("RAOfflineProxy está apagado y tus emuladores le apuntan: sin logros ni con internet. Ábrelo: se vuelve a encender solo.",
                    "RAOfflineProxy is off and your emulators point to it: no achievements even online. Open it and press Start (or Stop).") else null
            addTile(PanelTile.ACHIEVEMENTS, PanelItem(tr("Logros", "Achievements"), Icons.Outlined.Star,
                // El nombre y el estado se leen juntos ("Logros · Sin internet: sí"); qué hace A, en la línea de abajo.
                sub = problem?.let { if (on == false) tr("No se guardan", "Not saved") else tr("Falta algo", "Something's missing") } ?: when (on) {
                    true -> tr("Sin internet: sí", "Offline: yes"); false -> tr("Sin internet: no", "Offline: no"); null -> "RAOfflineProxy" },
                foot = if (problem != null && on != false) tr("A ver qué falta · B cerrar", "A see what's missing · B close")
                    else tr("A abrir RAOfflineProxy (logros sin internet) · B cerrar", "A open RAOfflineProxy (offline achievements) · B close"),
                active = on == true && problem == null, danger = problem != null) {
                // Apagado: A lo abre igual (para Start); si falta algo en el emulador, A dice qué.
                if (problem != null && on != false) toast(tr("Logros: falta algo", "Achievements: something's missing"), problem, NoteKind.FAIL)
                else { hide(); RaProxy.open(svc) }
            })
        }
        if (ZuiGame.inGame(svc)) {
            // Oculto: abrirlo. Visible: solo ocultarlo (abrirlo ya está a mano con su pestaña).
            val gaVisible = gaShownByUs || ZuiGame.hiddenNow == false
            if (!gaVisible) addTile(PanelTile.GAME_ASSISTANT, PanelItem("Game Assistant", Icons.Outlined.Tune, sub = tr("Abrir", "Open")) { afterHide { openGameAssistant() } })
            else
                addTile(PanelTile.GAME_ASSISTANT, PanelItem(tr("Ocultar", "Hide"), Icons.Outlined.VisibilityOff, sub = "Game Assistant") {
                    hide()
                    gaShownByUs = false
                    scope.launch {
                        if (!ZuiGame.setHidden(true)) toast(tr("Game Assistant no se ocultó", "Game Assistant didn't hide"), kind = NoteKind.FAIL)
                        else AutoRules.setGaHidden(svc, true)
                    }
                })
            // Cambiar el modo desde aquí necesita Shizuku (mostrar Game Assistant si está oculto y leer su registro).
            // Sin él y con Game Assistant a la vista: abre su panel, que tiene el botón de modo. Oculto y sin Shizuku: no sale.
            if (ready)
                addTile(PanelTile.PERFORMANCE, PanelItem(tr("Rendimiento", "Performance"), Icons.Outlined.Speed,
                    sub = ZuiGame.knownPerf(svc.foregroundApp)?.label ?: tr("Elegir", "Choose")) { crossfade { showPerfMenu() } })
            else if (AutoRules.gaHidden(svc) != true)
                addTile(PanelTile.PERFORMANCE, PanelItem(tr("Rendimiento", "Performance"), Icons.Outlined.Speed, sub = tr("En Game Assistant", "In Game Assistant")) { afterHide { openGameAssistant() } })
        }
        // Bypass (con Shizuku): con la tablet enchufada, o si ya está activo para poder quitarlo.
        val bypassOn = ZuiBattery.bypassNow == true
        if (ready && (bypassOn || ZuiBattery.plugged(svc)))
        {
            // Con algo automático (bypass automático o límite de carga) son tres estados: Automático → Encendido →
            // Apagado → Automático. Así lo manual siempre puede volver a lo de siempre. Sin nada automático, encendido o apagado.
            val hasAuto = svc.bypassHasAuto()
            val isAuto = hasAuto && !ZuiBattery.manualOverride
            addTile(PanelTile.BYPASS, PanelItem("Bypass", Icons.Outlined.Power, active = bypassOn, sub = when {
                isAuto -> if (bypassOn) ZuiBattery.autoWhy?.let { tr("Auto: ", "Auto: ") + it.first } ?: tr("Auto: activo", "Auto: on") else tr("Auto: en espera", "Auto: waiting")
                bypassOn -> tr("Encendido", "On")
                else -> tr("Apagado", "Off")
            }, foot = when {
                // Automático y activo: con los números de por qué (batería, temperatura o límite).
                isAuto && bypassOn -> (ZuiBattery.autoWhy?.second?.let { "$it · " } ?: "") + tr("A encender a mano · B cerrar", "A turn on manually · B close")
                isAuto -> tr("A encender a mano · B cerrar", "A turn on manually · B close")
                bypassOn -> tr("A apagar · B cerrar", "A turn off · B close")
                hasAuto -> tr("A volver al automático · B cerrar", "A back to automatic · B close")
                else -> tr("A encender · B cerrar", "A turn on · B close")
            }) {
                hide()
                if (!isAuto && !bypassOn && hasAuto) {
                    svc.bypassToAuto()
                    toast(tr("Bypass automático", "Automatic bypass"), kind = NoteKind.OK)
                    return@PanelItem
                }
                // Desde el automático, el primer toque siempre lo enciende (aunque ya lo estuviera: pasa a ser tuyo).
                val want = if (isAuto) true else !bypassOn
                scope.launch {
                    if (!ZuiBattery.setBypass(want)) toast(tr("El bypass no cambió", "Bypass didn't change"), kind = NoteKind.FAIL)
                    else if (want) toast(tr("Bypass encendido", "Bypass on"), kind = NoteKind.OK)
                    else toast(tr("Bypass apagado", "Bypass off"), kind = NoteKind.OK)
                }
            })
        }
        // Monitor de rendimiento sobre el juego (FPS con Shizuku; lo demás siempre).
        val hud = AutoRules.perfHud(svc)
        addTile(PanelTile.MONITOR, PanelItem(tr("Monitor", "Monitor"), Icons.Outlined.QueryStats, active = hud,
            sub = AutoRules.hudLabel(svc)) {
            AutoRules.cycleHud(svc); refresh()
        })
        // Frecuencia de la pantalla para esta app (se recuerda por juego).
        val hzNow = RefreshRate.current(svc)
        val hzChosen = RefreshRate.forApp(svc, svc.foregroundApp)
        addTile(PanelTile.REFRESH, PanelItem(tr("Frecuencia", "Refresh rate"), Icons.Outlined.DisplaySettings, active = hzChosen != null,
            sub = run {
                    // La de esta app, la de todos los juegos (Tablet → Juego) o la que haya.
                    val games = RefreshRate.forGames(svc)?.takeIf { hzChosen == null && ZuiGame.inGame(svc) }
                    when {
                        hzChosen != null -> tr("$hzChosen Hz · esta app", "$hzChosen Hz · this app")
                        games != null -> tr("$games Hz · juegos", "$games Hz · games")
                        else -> hzNow?.let { "$it Hz" } ?: "—"
                    }
                }) { crossfade { showHzMenu() } })
        if (Aspect.available(svc)) {
            val wide = Aspect.is169(svc)
            addTile(PanelTile.WIDE, PanelItem("16:9", Icons.Outlined.AspectRatio, PanelRow.SCREEN,
                sub = if (wide) tr("Encendida", "On") else tr("Apagada", "Off"), active = wide) {
                hide()
                scope.launch { if (!Aspect.toggle(svc)) toast(tr("La pantalla no cambió", "The screen didn't change"), kind = NoteKind.FAIL) }
            })
        }
        // Proporción de esta app (WideVision de ZUI): Completa → 16:9 → 4:3, sin tocar la resolución de la tablet. Se
        // aplica al volver a abrir el juego (no se reinicia solo: se perdería la partida).
        svc.foregroundApp?.takeIf { it != svc.packageName && ZuiGame.inGame(svc) }?.let { pkg ->
            val r = GameAspect.get(svc, pkg)
            addTile(PanelTile.ASPECT, PanelItem(tr("Proporción", "Aspect"), Icons.Outlined.Crop, PanelRow.SCREEN,
                sub = r.label, active = r != GameAspect.Ratio.FULL,
                foot = tr("A elegir solo para este juego · B cerrar", "A choose for this game only · B close")) {
                crossfade { showAspectMenu(pkg) }
            })
        }
        // Rotar (con Shizuku): A la siguiente de las elegidas (Tablet → Pantalla); Y vuelve a como estaba. El panel queda
        // abierto y dice a cuál fue.
        addTile(PanelTile.ROTATE, PanelItem(tr("Rotar", "Rotate"), Icons.Outlined.ScreenRotation, PanelRow.SCREEN,
            sub = if (!Rotation.available) tr("Necesita Shizuku", "Needs Shizuku") else Rotation.current?.label ?: tr("Como estaba", "As it was"),
            active = Rotation.current != null, enabled = Rotation.available,
            foot = tr("A rotar · Y orientación original · B cerrar", "A rotate · Y original orientation · B close"),
            alt = { scope.launch { Rotation.restore(); refresh(); toast(tr("Rotación restaurada", "Rotation restored")) } }) {
            scope.launch { Rotation.next(svc)?.let { refresh(); toast(tr("Pantalla: ", "Screen: ") + it.label) } }
        })
        // Con un monitor en espejo y la pantalla de la tablet oscurecida (o encendida a mano): verla un rato o volver.
        if (Monitor.screen(svc) != Monitor.Screen.NORMAL && Monitor.current(svc) != null && Monitor.mirror(svc)) {
            val dark = svc.tabletDark
            addTile(PanelTile.DARK_SCREEN, PanelItem(tr("Pantalla oscura", "Dark screen"), Icons.Outlined.TabletAndroid, PanelRow.SCREEN,
                sub = if (dark) tr("Con el monitor", "With the monitor") else tr("Encendida", "On"), active = dark) {
                hide(); svc.toggleTabletScreen()
            })
        }
        // Abajo, Android: para no tener que tocar la pantalla (con la tablet en un dock, por ejemplo).
        addTile(PanelTile.BACK, PanelItem(tr("Atrás", "Back"), Icons.AutoMirrored.Outlined.ArrowBack, PanelRow.SYSTEM) {
            afterHide { svc.performGlobalAction(AccessibilityService.GLOBAL_ACTION_BACK) }
        })
        addTile(PanelTile.HOME, PanelItem(tr("Inicio", "Home"), Icons.Outlined.Home, PanelRow.SYSTEM) { hide(); svc.performGlobalAction(AccessibilityService.GLOBAL_ACTION_HOME) })
        addTile(PanelTile.RECENTS_KEY, PanelItem(tr("Recientes", "Recents"), Icons.Outlined.Layers, PanelRow.SYSTEM) { hide(); svc.performGlobalAction(AccessibilityService.GLOBAL_ACTION_RECENTS) })
        addTile(PanelTile.QUICK_SETTINGS, PanelItem(tr("Ajustes rápidos", "Quick settings"), Icons.Outlined.ToggleOn, PanelRow.SYSTEM) {
            hide(); svc.performGlobalAction(AccessibilityService.GLOBAL_ACTION_QUICK_SETTINGS)
        })
        // Los ajustes de Android, para no tener que salir del juego a buscarlos.
        // Modo espera, como en una consola: apaga la pantalla y bloquea la tablet.
        addTile(PanelTile.SLEEP, PanelItem(tr("Bloquear", "Sleep"), Icons.Outlined.Bedtime, PanelRow.SYSTEM) {
            afterHide { svc.performGlobalAction(AccessibilityService.GLOBAL_ACTION_LOCK_SCREEN) }
        })
        addTile(PanelTile.SETTINGS, PanelItem(tr("Ajustes", "Settings"), Icons.Outlined.Settings, PanelRow.SYSTEM) {
            hide(); runCatching { svc.startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        })
        // WiFi y Bluetooth: con Shizuku se encienden y apagan aquí mismo; sin él, abre el panel de Android.
        val cr = svc.contentResolver
        val wifi = android.provider.Settings.Global.getInt(cr, "wifi_on", 0) != 0
        val bt = android.provider.Settings.Global.getInt(cr, "bluetooth_on", 0) != 0
        // A abre la lista de Android (redes o dispositivos: elegir una red o conectar un dispositivo solo lo puede
        // hacer el sistema); Y enciende o apaga ahí mismo (con Shizuku).
        val wifiList = { hide(); openSettings(android.provider.Settings.Panel.ACTION_INTERNET_CONNECTIVITY) }
        val btList = { hide(); openSettings(android.provider.Settings.ACTION_BLUETOOTH_SETTINGS) }
        // El mosaico dice si está encendido; qué hacen A e Y va en la línea de abajo (en el mosaico se cortaba).
        val canY = Shell.state == Shell.State.READY
        fun radioFoot(list: String, on: Boolean) = tr("A $list", "A $list") +
            (if (canY) (if (on) tr(" · Y apagar", " · Y turn off") else tr(" · Y encender", " · Y turn on")) else "") + tr(" · B cerrar", " · B close")
        addTile(PanelTile.WIFI, PanelItem("WiFi", if (wifi) Icons.Outlined.Wifi else Icons.Outlined.WifiOff, PanelRow.SCREEN, active = wifi,
            sub = if (wifi) tr("Encendido", "On") else tr("Apagado", "Off"), foot = radioFoot(tr("redes", "networks"), wifi),
            alt = { radio(!wifi, Shell.WIFI_ON, Shell.WIFI_OFF) }, run = wifiList))
        addTile(PanelTile.BLUETOOTH, PanelItem("Bluetooth", if (bt) Icons.Outlined.Bluetooth else Icons.Outlined.BluetoothDisabled, PanelRow.SCREEN, active = bt,
            sub = if (bt) tr("Encendido", "On") else tr("Apagado", "Off"), foot = radioFoot(tr("dispositivos", "devices"), bt),
            alt = { radio(!bt, Shell.BT_ON, Shell.BT_OFF) }, run = btList))
        // Modo avión (con Shizuku: una app no puede cambiarlo).
        if (Shell.state == Shell.State.READY) {
            val plane = android.provider.Settings.Global.getInt(cr, "airplane_mode_on", 0) != 0
            addTile(PanelTile.AIRPLANE, PanelItem(tr("Modo avión", "Airplane mode"), if (plane) Icons.Outlined.AirplanemodeActive else Icons.Outlined.AirplanemodeInactive,
                PanelRow.SCREEN, active = plane, sub = if (plane) tr("Encendido", "On") else tr("Apagado", "Off")) {
                radio(!plane, Shell.PLANE_ON, Shell.PLANE_OFF)
            })
        }
        // Luz nocturna (la "protección de la vista" de ZUI) y modo lectura: ajustes del sistema, con el permiso de pantalla.
        if (Aspect.canWrite(svc)) {
            val night = android.provider.Settings.Secure.getInt(cr, "night_display_activated", 0) == 1
            addTile(PanelTile.NIGHT_LIGHT, PanelItem(tr("Luz nocturna", "Night light"), Icons.Outlined.NightsStay, PanelRow.SCREEN, active = night,
                sub = if (night) tr("Encendida", "On") else tr("Apagada", "Off")) {
                runCatching { android.provider.Settings.Secure.putInt(cr, "night_display_activated", if (night) 0 else 1) }; refresh()
            })
            val read = android.provider.Settings.Global.getInt(cr, "readingmode_switch", 0) == 1
            val readType = android.provider.Settings.Global.getInt(cr, "readingmode_type", 1)
            addTile(PanelTile.READING, PanelItem(tr("Modo lectura", "Reading mode"), Icons.AutoMirrored.Outlined.MenuBook, PanelRow.SCREEN, active = read,
                sub = if (!read) tr("Apagado", "Off") else if (readType == 2) tr("Blanco y negro", "Black and white") else tr("Color", "Color"),
                foot = tr("A elegir · B cerrar", "A choose · B close")) { crossfade { showReadingMenu() } })
        }
        // Bloquear gestos: el "Disable navigation bar and gesture" de Game Assistant (en sus juegos), un ajuste del
        // sistema que se puede cambiar con el permiso de pantalla.
        if (ZuiGame.installed(svc) && Aspect.canWrite(svc)) {
            val locked = ZuiGame.gesturesLocked(svc)
            addTile(PanelTile.LOCK_GESTURES, PanelItem(tr("Bloquear gestos", "Lock gestures"), if (locked) Icons.Outlined.Lock else Icons.Outlined.LockOpen, PanelRow.GAME,
                active = locked, sub = if (locked) tr("En juegos", "In games") else tr("Apagado", "Off")) {
                ZuiGame.setGesturesLocked(svc, !locked); refresh()
            })
        }
        // Mouse virtual: para apps que no usan el control (los sticks dejan de llegar a la app mientras está).
        val mouseOn = svc.isMouseOn
        addTile(PanelTile.MOUSE, PanelItem(tr("Mouse", "Mouse"), Icons.Outlined.Mouse, PanelRow.SCREEN, active = mouseOn,
            sub = if (mouseOn) tr("Encendido", "On") else tr("Apagado", "Off")) {
            hide(); svc.toggleMouse()
            if (!mouseOn) toast(tr("Mouse encendido", "Mouse on"))
        })
        val mode = ModeSwitcher.detect()
        // Un solo mosaico para el modo del G9: dice el actual y pasa al siguiente (Android → X-Input → DS5 → Android).
        if (mode != null) {
            val next = PadMode.entries[(PadMode.entries.indexOf(mode) + 1) % PadMode.entries.size]
            addTile(PanelTile.G9_MODE, PanelItem("G9 · ${mode.label}", Icons.Outlined.VideogameAsset, PanelRow.SYSTEM, sub = "→ ${next.label}") { hide(); svc.manualSwitch(next) })
        }
        // Abrir TBF (no si ya está al frente: el panel se abrió dentro de la app).
        if (svc.foregroundApp != svc.packageName) addTile(PanelTile.APP, PanelItem("Consolize", Icons.AutoMirrored.Outlined.OpenInNew, PanelRow.SYSTEM) {
            hide()
            svc.startActivity(Intent(svc, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        })
    }

    /** Quita el panel y espera a que desaparezca de la pantalla antes de seguir (si no, sale en la captura). */
    private fun afterHide(action: () -> Unit) {
        hide()
        main.postDelayed(action, 300)
    }

    /** La captura la guardó el emulador (sin shaders): solo el sonido, el emulador ya muestra su propio aviso. */
    fun gameShotNotice() = sounds.play(AutoRules.shotSound(svc))

    /** Captura limpia desde fuera del panel (M dos veces en DS5, Legion + RB). */
    fun capture() = screenshot()

    /**
     * La captura la sacó Android (el botón de captura de algunos controles manda encendido + bajar volumen): el mismo
     * aviso y sonido que las de TBF, con una miniatura sacada aquí, sin guardar otra imagen.
     */
    fun systemShotNotice(wait: Long = SYSTEM_SHOT_WAIT, fromKey: Boolean = true) {
        if (fromKey) systemShotKeyAt = android.os.SystemClock.uptimeMillis()
        systemShot = SystemShot()
        main.removeCallbacks(systemShotLate)
        main.postDelayed(systemShotLate, wait)
        // Android da una miniatura por segundo: con dos capturas seguidas, la última si es reciente (casi la misma
        // imagen) en vez de esperar su turno con el toast a la vista.
        val now = android.os.SystemClock.uptimeMillis()
        val recent = lastThumb?.takeIf { now < nextShot && now - lastThumbAt < 2000 }
        if (recent != null) systemShot?.let { it.thumb = recent; showSystemShot() } else screenshot(save = false)
    }
    /** Botón de captura del control: la imagen que Android guarda por él no se avisa otra vez (ver [mediaChanged]). */
    private var systemShotKeyAt = 0L
    /** La última miniatura y cuándo se sacó. */
    private var lastThumb: Bitmap? = null
    private var lastThumbAt = 0L
    /** Última captura propia: la imagen que guarda TBF también aparece en la carpeta. */
    private var ownShotAt = 0L
    /** Capturas de Android ya avisadas (su número en MediaStore): Android avisa al crearla y al terminar de guardarla. */
    private val seenShots = ArrayDeque<Long>()

    /**
     * Cambió algo en las imágenes ("Aviso con cualquier captura"): si es una captura nueva de Android (en una carpeta de
     * capturas, no de TBF), el aviso como con el botón del control. Mientras Android la guarda no se ve (es suya):
     * se avisa cuando termina.
     */
    fun mediaChanged(uri: android.net.Uri) {
        val now = android.os.SystemClock.uptimeMillis()
        if (now - ownShotAt < 3000) return
        val id = runCatching { android.content.ContentUris.parseId(uri) }.getOrDefault(-1L)
        if (id < 0 || id in seenShots) return
        // La del botón del control ya tuvo su aviso: solo esa (la primera que llega después), no las siguientes.
        if (now - systemShotKeyAt < 3000) { systemShotKeyAt = 0; seenShots.addLast(id); return }
        io.execute {
            val path = runCatching {
                svc.contentResolver.query(uri, arrayOf(MediaStore.Images.Media.RELATIVE_PATH), null, null, null)
                    ?.use { if (it.moveToFirst()) it.getString(0) else null }
            }.getOrNull()
            Log.d(AutoModeService.TAG, "imagen nueva $id: ${path ?: "no se ve (guardándose)"}")
            if (path?.contains("screenshot", ignoreCase = true) != true) return@execute
            main.post {
                if (id in seenShots) return@post
                seenShots.addLast(id); while (seenShots.size > 20) seenShots.removeFirst()
                systemShotNotice(wait = 0, fromKey = false)
            }
        }
    }

    /**
     * El aviso sale cuando aparece el toast de Android (ZUI no avisa a accesibilidad, así que se espera): medido en la
     * Y700 con el G8+, su captura queda entre −30 y +90 ms de la tecla y el toast a ~+185 ms. Antes, apenas había
     * miniatura salía en la imagen; con 1 s de espera, el toast se veía solo primero.
     */
    private val SYSTEM_SHOT_WAIT = 180L

    /** El botón de captura del control: [thumb], la miniatura cuando ya está; [toast], ya pasó la espera. */
    private class SystemShot { var thumb: Bitmap? = null; var toast = false; var failed = false }
    private var systemShot: SystemShot? = null
    private val systemShotLate = Runnable { systemShot?.let { it.toast = true; showSystemShot() } }

    private fun showSystemShot() {
        val s = systemShot ?: return
        if (!s.toast || (s.thumb == null && !s.failed)) return
        systemShot = null
        main.removeCallbacks(systemShotLate)
        val thumb = s.thumb
        // Sin miniatura (no se pudo capturar la ventana): solo el sonido.
        if (thumb != null) {
            // Si se pidió, encima del toast de Android, que no se puede quitar.
            // Lo que dura el toast (~2,4 s). Con dos capturas seguidas, en la segunda sale lo que tapa la primera (el
            // aviso, o sin él el toast de Android, que no se puede quitar): quitarlo antes no sirve.
            if (AutoRules.shotOverToast(svc)) flash.show(thumb, tr("Captura guardada", "Screenshot saved"), null, 2400,
                NoticePos.entries.first { it.h == 0 && it.v == 1 }, overToast = true)
            else flash.show(thumb)
        }
        sounds.play(AutoRules.shotSound(svc))
    }

    /** Aviso corto desde el servicio (el mismo de las acciones del panel). */
    internal fun message(title: String, line: String? = null, kind: NoteKind = NoteKind.INFO) = toast(title, line, kind)

    /** Guarda las capturas fuera del hilo principal: codificar un PNG de 2560 × 1600 tarda unos cientos de ms. */
    private val io = java.util.concurrent.Executors.newSingleThreadExecutor()
    private val flash = ShotFlash(svc)
    private val sounds = ShotSounds(svc)

    /**
     * Captura solo la ventana del juego (Android 14+): sin el puntero del mouse ni superposiciones (Game
     * Assistant, este panel). Si Android no la entrega, la captura normal de toda la pantalla.
     */
    private fun screenshot(save: Boolean = true) {
        if (save) ownShotAt = android.os.SystemClock.uptimeMillis()
        // Android da una captura por segundo a los servicios de accesibilidad: más seguido falla (y antes se caía a
        // la captura del sistema). Si es muy pronto, la siguiente espera su turno; como mucho una en espera.
        val now = android.os.SystemClock.uptimeMillis()
        if (now < nextShot) {
            if (!shotQueued) { shotQueued = true; main.postDelayed({ shotQueued = false; screenshot(save) }, nextShot - now) }
            return
        }
        nextShot = now + 1100
        // La ventana con el foco ahora (la del evento puede ser una pasajera que ya no existe).
        val id = focusedAppWindow().takeIf { it >= 0 } ?: svc.appWindowId
        // Un launcher deja ver el fondo de pantalla, que es otra ventana: con solo la suya el
        // fondo sale negro. Ahí, toda la pantalla (el panel ya se quitó; el puntero puede salir).
        // Recién arrancado el servicio (al actualizar la app) no sabe qué app está al frente hasta que se cambia de app:
        // ahí se le pregunta a la ventana con el foco.
        val launcher = isLauncher(svc.foregroundApp ?: focusedAppPackage())
        if (Build.VERSION.SDK_INT >= 34 && (id >= 0 || launcher)) {
            Log.d(AutoModeService.TAG, if (launcher) "captura de la pantalla (launcher)" else "captura de la ventana $id (del evento: ${svc.appWindowId})")
            val callback = object : AccessibilityService.TakeScreenshotCallback {
                override fun onSuccess(r: AccessibilityService.ScreenshotResult) {
                    val saved = runCatching {
                        val bmp = try {
                            val hw = Bitmap.wrapHardwareBuffer(r.hardwareBuffer, r.colorSpace) ?: error("sin imagen")
                            hw.copy(Bitmap.Config.ARGB_8888, false).also { hw.recycle() } ?: error("sin copia")
                        } finally {
                            r.hardwareBuffer.close()
                        }
                        // El aviso (con su miniatura) apenas hay imagen; guardar el PNG sigue en segundo plano.
                        val thumb = flash.thumbnail(bmp)
                        main.post { lastThumb = thumb; lastThumbAt = android.os.SystemClock.uptimeMillis() }
                        // La sacó Android: el aviso espera su toast (ver systemToastShown).
                        if (!save) main.post { systemShot?.let { it.thumb = thumb; showSystemShot() } }
                        else main.post { flash.show(thumb); sounds.play(AutoRules.shotSound(svc)) }
                        try { if (save) saveScreenshot(bmp) } finally { bmp.recycle() }
                    }
                    saved.onFailure {
                        Log.w(AutoModeService.TAG, "no se guardó la captura", it)
                        main.post { flash.hide(); toast(tr("La captura no se guardó", "Screenshot not saved"), kind = NoteKind.FAIL) }
                    }
                }
                override fun onFailure(code: Int) {
                    Log.w(AutoModeService.TAG, "captura de la ventana $id falló (código $code)")
                    // Muy seguido: se reintenta en su turno, no con la captura del sistema (que sale distinta).
                    // Solo el aviso (la captura ya la sacó Android): sin miniatura, el sonido.
                    if (!save) main.post { systemShot?.let { it.failed = true; showSystemShot() } }
                    else if (code == AccessibilityService.ERROR_TAKE_SCREENSHOT_INTERVAL_TIME_SHORT) main.post {
                        nextShot = android.os.SystemClock.uptimeMillis() + 1100
                        if (!shotQueued) { shotQueued = true; main.postDelayed({ shotQueued = false; screenshot() }, 1100) }
                    } else main.post { fullScreenshot() }
                }
            }
            if (launcher) svc.takeScreenshot(android.view.Display.DEFAULT_DISPLAY, io, callback)
            else svc.takeScreenshotOfWindow(id, io, callback)
            return
        }
        Log.w(AutoModeService.TAG, "sin ventana para capturar (id $id)")
        if (save) fullScreenshot() else systemShot?.let { it.failed = true; showSystemShot() }
    }

    /** La app es un launcher (responde a Inicio): su fondo es el fondo de pantalla del sistema. */
    private val launchers: Set<String> by lazy {
        svc.packageManager.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), 0)
            .map { it.activityInfo.packageName }.toSet()
    }
    private fun isLauncher(pkg: String?) = pkg != null && pkg in launchers

    /** Cuándo se puede sacar la próxima captura, y si ya hay una esperando su turno. */
    private var nextShot = 0L
    private var shotQueued = false

    /** Ventana de app con el foco (o activa), de la lista de ventanas; solo su número, no su contenido. */
    private fun focusedAppWindow(): Int {
        val all = runCatching { svc.windows }.getOrDefault(emptyList())
        Log.d(AutoModeService.TAG, "ventanas: " + all.joinToString { "${it.id}/t${it.type}/f${if (it.isFocused) 1 else 0}a${if (it.isActive) 1 else 0}" })
        val apps = all.filter { it.type == AccessibilityWindowInfo.TYPE_APPLICATION }
        return (apps.firstOrNull { it.isFocused } ?: apps.firstOrNull { it.isActive } ?: apps.firstOrNull())?.id ?: -1
    }

    /** Paquete de la ventana de app con el foco (null si no se sabe). */
    private fun focusedAppPackage(): String? = runCatching {
        val apps = svc.windows.filter { it.type == AccessibilityWindowInfo.TYPE_APPLICATION }
        (apps.firstOrNull { it.isFocused } ?: apps.firstOrNull { it.isActive })?.root?.packageName?.toString()
    }.getOrNull()

    private fun fullScreenshot() {
        if (!svc.performGlobalAction(AccessibilityService.GLOBAL_ACTION_TAKE_SCREENSHOT)) toast(tr("La captura falló", "Screenshot failed"), kind = NoteKind.FAIL)
    }

    /** Guarda la captura en Pictures/Screenshots, junto a las del sistema. */
    private fun saveScreenshot(bmp: Bitmap) {
        val name = "Screenshot_" + SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date()) + ".png"
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, name)
            put(MediaStore.Images.Media.MIME_TYPE, "image/png")
            put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/Screenshots")
            put(MediaStore.Images.Media.IS_PENDING, 1)
        }
        val cr = svc.contentResolver
        val uri = cr.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: error("MediaStore no creó el archivo")
        try {
            cr.openOutputStream(uri)!!.use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
            cr.update(uri, ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING, 0) }, null, null)
        } catch (e: Exception) {
            cr.delete(uri, null, null)
            throw e
        }
    }

    // ——— Grabación ———
    // Dos, que no pueden ir juntas (con Shadow Rec encendido la grabadora de Legion dice "Game recording in progress"):
    // la grabadora de Legion (el primer mosaico de los ajustes rápidos; guarda en Pictures/screenrecorder) y Shadow
    // Rec de Game Assistant (graba siempre y guarda los últimos segundos en Movies/Highlight). Ninguna se puede
    // llamar desde otra app (servicios con permisos de sistema): se manejan como lo haría el dedo, buscando sus
    // botones por nombre con la accesibilidad.

    /** Estado de la grabadora de Legion (Settings.System, sin permisos): 0 o -1 nada, 2 su control a la vista, 1 grabando. */
    private fun recState() = runCatching { android.provider.Settings.System.getInt(svc.contentResolver, "screenrecordstate") }.getOrDefault(-1)

    /** Un botón de otra app en pantalla, por id o por texto (el primero que aparezca). */
    private fun findNode(pkg: String, texts: List<String> = emptyList(), id: String? = null): android.view.accessibility.AccessibilityNodeInfo? {
        for (w in runCatching { svc.windows }.getOrDefault(emptyList())) {
            val root = w.root ?: continue
            if (root.packageName?.toString() != pkg) continue
            id?.let { root.findAccessibilityNodeInfosByViewId(it).firstOrNull()?.let { n -> return n } }
            for (t in texts) root.findAccessibilityNodeInfosByText(t).firstOrNull()?.let { return it }
        }
        return null
    }

    private suspend fun tapNode(n: android.view.accessibility.AccessibilityNodeInfo): Boolean {
        val r = android.graphics.Rect().also { n.getBoundsInScreen(it) }
        return tap(r.exactCenterX(), r.exactCenterY())
    }

    /**
     * Shadow Rec encendido: su botón "»" está en el borde. Con Game Assistant oculto no se ve (aunque sigue grabando):
     * entonces vale lo último que se supo (al encenderlo o apagarlo desde aquí, o al verlo).
     */
    private var shadowKnown = false
    private fun shadowOn(): Boolean {
        if (findNode(ZuiGame.PACKAGE, id = SHADOW_FLOAT) != null) shadowKnown = true
        else shadowRecording?.let { shadowKnown = it }
            ?: run { if (ZuiGame.hiddenNow == false || gaShownByUs) shadowKnown = false }
        return shadowKnown
    }

    /** Shadow Rec grabando según el sistema (con Shizuku; null = no se sabe). Se lee al abrir el panel y mientras está. */
    @Volatile private var shadowRecording: Boolean? = null
    private suspend fun readShadow() {
        if (Shell.state != Shell.State.READY || !ZuiGame.inGame(svc)) return
        val now = Shell.run(Shell.MEDIA_PROJ)?.contains("(${ZuiGame.PACKAGE},") ?: return
        if (now != shadowRecording) { shadowRecording = now; if (isOpen && !inPerfMenu) refresh() }
    }

    /**
     * Hace [block] (gestos sobre otra app) detrás de la imagen congelada del juego, como el cambio de rendimiento:
     * así no se ven los ajustes rápidos ni el panel de Game Assistant. Los botones del control no llegan al juego
     * mientras tanto ([busy]). Como mucho 15 s. Lo grabado (la grabadora o Shadow Rec) puede mostrar un instante la
     * imagen congelada al empezar o al terminar.
     */
    private suspend fun covered(label: String, fail: String, hint: String, quick: Boolean = false, block: suspend () -> Boolean): Boolean {
        if (perfBusy) return false
        perfBusy = true
        val cover = FreezeCover(svc)
        var ok = false
        try {
            // Que el panel desaparezca antes de congelar (si estaba abierto; si no, nada que esperar).
            (300 - (android.os.SystemClock.uptimeMillis() - changedAt)).takeIf { it > 0 }?.let { delay(it) }
            cover.show(screenshotDisplay(), label, fail, hint)
            delay(80)
            ok = withTimeoutOrNull(15_000) { block() } ?: false
        } finally {
            cover.done(ok, quick)
            perfBusy = false
        }
        return ok
    }

    /**
     * Grabadora de Legion: grabando, la para con su mosaico de los ajustes rápidos y cierra el control que queda; si
     * no, abre ese mosaico y toca el botón rojo de su control. Todo se busca por nombre o id con la accesibilidad y se
     * toca en el centro de lo que se encontró (no en coordenadas fijas): sirve con otra resolución, en 16:9 o con el
     * control movido. Si ZUI cambia esos nombres, avisa que no lo encontró en vez de tocar al azar.
     */
    fun toggleRecord() {
        hide()
        scope.launch {
            if (shadowOn()) return@launch toast(tr("Apaga Shadow Rec primero", "Turn off Shadow Rec first"), kind = NoteKind.FAIL)
            val was = recState()
            var why: String? = null
            val ok = covered(if (was == 1) tr("Parando la grabación", "Stopping the recording") else tr("Empezando a grabar", "Starting to record"),
                tr("No se pudo grabar", "Couldn't record"), tr("Prueba con la grabadora de los ajustes rápidos", "Try the recorder in Quick Settings"), quick = was != 1) {
                svc.performGlobalAction(AccessibilityService.GLOBAL_ACTION_QUICK_SETTINGS)
                var tile: android.view.accessibility.AccessibilityNodeInfo? = null
                repeat(10) { if (tile == null) { delay(200); tile = findNode("com.android.systemui", REC_TILE) } }
                val t = tile
                if (t == null) {
                    svc.performGlobalAction(AccessibilityService.GLOBAL_ACTION_BACK)
                    why = tr("No encontré Grabar pantalla en los ajustes rápidos", "Couldn't find Screen record in Quick Settings")
                    return@covered false
                }
                if (!t.performAction(android.view.accessibility.AccessibilityNodeInfo.ACTION_CLICK)) tapNode(t)
                delay(500)
                if (Build.VERSION.SDK_INT >= 31) svc.performGlobalAction(AccessibilityService.GLOBAL_ACTION_DISMISS_NOTIFICATION_SHADE)
                // Su control flotante (ajustes · rojo · X): sin nombres por dentro, así que el rojo es su centro y la X
                // su quinto derecho, siempre relativos a dónde esté (se puede mover).
                var ctl: android.view.accessibility.AccessibilityNodeInfo? = null
                repeat(15) { if (ctl == null) { delay(200); ctl = findNode("com.android.systemui", id = REC_FLOAT) } }
                val c = ctl
                if (was == 1) {
                    c?.let { val r = android.graphics.Rect().also { b -> it.getBoundsInScreen(b) }; tap(r.right - r.width() * 0.2f, r.exactCenterY()) }
                    delay(400)
                    return@covered recState() != 1
                }
                if (c == null) { why = tr("La grabadora no se abrió", "The recorder didn't open"); return@covered false }
                delay(1200)   // su animación de entrada: antes no recibe el toque
                tapNode(c)
                var w = 0
                while (recState() != 1 && w++ < 10) delay(200)
                recState() == 1
            }
            if (why != null) toast(tr("La grabación no partió", "Recording didn't start"), why, NoteKind.FAIL)
            else if (ok) {
                if (was == 1) toast(tr("Grabación guardada", "Recording saved"), kind = NoteKind.OK)
                else toast(tr("Grabando", "Recording"))
            }
        }
    }

    /** Shadow Rec: encendido, guarda el clip; apagado, lo enciende. */
    fun shadowAction() {
        hide()
        if (!ZuiGame.inGame(svc)) return toast(tr("Shadow Rec solo va en juegos", "Shadow Rec only works in games"), tr("Agrega la app en Game Assistant → Manage my games", "Add the app in Game Assistant → Manage my games"), NoteKind.FAIL)
        scope.launch {
            var msg: Note? = null
            covered(tr("Shadow Rec", "Shadow Rec"), tr("No se pudo usar Shadow Rec", "Couldn't use Shadow Rec"), tr("Prueba desde el panel de Game Assistant", "Try from Game Assistant's panel"), quick = true) {
                var ok = false
                withGa {
                    val f = findNode(ZuiGame.PACKAGE, id = SHADOW_FLOAT)
                    if (f == null) { ok = shadowToggleShown().also { msg = it.second }.first; return@withGa }
                    // Su "»" se despliega en "Back Rec.", que guarda los últimos segundos.
                    tapNode(f)
                    var b: android.view.accessibility.AccessibilityNodeInfo? = null
                    repeat(8) { if (b == null) { delay(150); b = findNode(ZuiGame.PACKAGE, SHADOW_SAVE) } }
                    val bb = b ?: run { msg = Note(tr("El clip no se guardó", "Clip not saved"), tr("No apareció el botón de Shadow Rec", "Shadow Rec's button didn't show up"), NoteKind.FAIL); return@withGa }
                    tapNode(bb)
                    ok = true
                    msg = Note(tr("Clip guardado", "Clip saved"), kind = NoteKind.OK)
                }
                ok
            }
            msg?.let { toast(it.title, it.line, it.kind) }
        }
    }

    /**
     * "Shadow Rec al abrir un juego": lo enciende solo si todavía no está grabando (así solo hay que apagarlo).
     * No interrumpe si el panel está abierto o ya se está haciendo otra cosa sobre Game Assistant.
     */
    private val shadowUserOff = mutableSetOf<String>()
    @Suppress("UNUSED_PARAMETER")
    fun autoShadow(pkg: String, seenBefore: Long) {
        scope.launch {
            // Cada vez que se llega a un juego (también desde el selector), salvo en uno donde se apagó a mano: ahí
            // queda apagado hasta que se vuelva a encender. Se pide apenas ZUI dice que es juego, durante el cambio.
            if (pkg in shadowUserOff) { android.util.Log.i("G9Auto", "Shadow Rec automático: apagado a mano en $pkg"); return@launch }
            readShadow()
            if (isOpen || perfBusy || !ZuiGame.inGame(svc) || shadowOn()) return@launch
            android.util.Log.i("G9Auto", "Shadow Rec automático: encendiendo")
            shadowToggle()
        }
    }

    /** Enciende o apaga Shadow Rec desde el panel de Game Assistant (su botón, por nombre). */
    private fun shadowToggle() {
        scope.launch {
            var msg: Note? = null
            covered("Shadow Rec", tr("No se pudo usar Shadow Rec", "Couldn't use Shadow Rec"), tr("Prueba desde el panel de Game Assistant", "Try from Game Assistant's panel"), quick = true) {
                var ok = false
                withGa { val (o, m) = shadowToggleShown(); ok = o; msg = m }
                ok
            }
            msg?.let { toast(it.title, it.line, it.kind) }
        }
    }

    /** Toca "Shadow Rec" en el panel de Game Assistant. Devuelve si se pudo y qué decir. */
    private suspend fun shadowToggleShown(): Pair<Boolean, Note> {
        val was = shadowOn()
        val bar = ZuiGame.awaitSideBar(svc) ?: return false to Note(tr("Game Assistant no abrió", "Game Assistant didn't open"), kind = NoteKind.FAIL)
        if (!swipe(bar, open = true)) return false to Note(tr("Game Assistant no abrió", "Game Assistant didn't open"), kind = NoteKind.FAIL)
        var item: android.view.accessibility.AccessibilityNodeInfo? = null
        repeat(16) { if (item == null) { item = findNode(ZuiGame.PACKAGE, listOf("Shadow Rec")); if (item == null) delay(100) } }
        val i = item
        if (i == null) {
            swipe(bar, open = false)
            return false to Note(tr("Falta Shadow Rec en Game Assistant", "Shadow Rec is missing from Game Assistant"), tr("Agrégalo en Shortcut sort", "Add it in Shortcut sort"), NoteKind.FAIL)
        }
        tapNode(i)
        // Apagado a mano en este juego: el automático no lo vuelve a encender aquí (encenderlo a mano lo permite de nuevo).
        svc.foregroundApp?.let { if (was) shadowUserOff += it else shadowUserOff -= it }
        shadowKnown = !was
        shadowRecording = !was
        // Al tocarlo su panel se cierra solo: se espera solo hasta que se vaya (antes, 0,9 s fijos); si quedó abierto, se cierra.
        var open = true
        repeat(9) { if (open) { delay(100); open = findNode(ZuiGame.PACKAGE, listOf("Clean RAM", "Screen shot")) != null } }
        if (open) swipe(bar, open = false)
        return true to if (was) Note(tr("Grabación en segundo plano apagada", "Background recording off"), kind = NoteKind.OK)
            else Note(tr("Grabando en segundo plano", "Recording in the background"), kind = NoteKind.OK)
    }

    /** Un aviso armado antes de mostrarlo (cuando se decide qué decir dentro de otra operación). */
    private class Note(val title: String, val line: String? = null, val kind: NoteKind = NoteKind.INFO)

    /** Con Game Assistant a la vista (si está oculto, se muestra y se vuelve a ocultar al terminar). */
    private suspend fun withGa(block: suspend () -> Unit) {
        val hidden = keepGaHidden() && !gaShownByUs
        if (hidden) {
            if (!ZuiGame.setHidden(false)) return toast(tr("Game Assistant está oculto", "Game Assistant is hidden"), tr("Shizuku no responde", "Shizuku isn't responding"), NoteKind.FAIL)
            delay(250)   // lo que falte lo espera awaitSideBar (antes 0,6 s fijos)
        }
        // Volver a ocultarlo sin esperar aquí: antes la imagen congelada seguía 1,5 s más por esa espera.
        try { block() } finally { if (hidden) scope.launch { delay(1500); ZuiGame.setHidden(true) } }
    }

    /** G9 Control mostró Game Assistant (que el usuario tiene oculto) para abrir su panel: se oculta al cambiar de app. */
    private var gaShownByUs = false
    /** Cambiando el modo de rendimiento (son varios gestos seguidos). */
    private var perfBusy = false
    /** Mientras cambia el rendimiento la imagen está congelada: los botones del control no llegan al juego. */
    val busy get() = perfBusy

    /** Si Game Assistant debe quedar oculto. La primera vez se toma de cómo está ahora y se recuerda. */
    private suspend fun keepGaHidden(): Boolean {
        AutoRules.gaHidden(svc)?.let { return it }
        val now = ZuiGame.hidden() ?: return false
        AutoRules.setGaHidden(svc, now)
        return now
    }

    /**
     * Abre el panel de Game Assistant. Si el usuario lo tiene oculto (appops) y Shizuku está listo, primero lo
     * muestra; se vuelve a ocultar al cambiar de app ([onAppChanged]).
     */
    private fun openGameAssistant() {
        if (!ZuiGame.inGame(svc)) return toast(tr("Game Assistant solo va en juegos", "Game Assistant only works in games"), tr("Agrega la app en Manage my games", "Add the app in Manage my games"), NoteKind.FAIL)
        scope.launch {
            if (keepGaHidden()) {
                // Oculto y sin Shizuku: su panel se abriría invisible y parecería que no pasó nada.
                if (!ZuiGame.setHidden(false))
                    return@launch toast(tr("Game Assistant está oculto", "Game Assistant is hidden"), tr("Shizuku no responde", "Shizuku isn't responding"), NoteKind.FAIL)
                gaShownByUs = true
                delay(400)
            }
            // Con Game Assistant oculto la pestaña a veces no se publica: se espera a que la publique al mostrarlo.
            val bar = ZuiGame.awaitSideBar(svc)
            // Si mientras tanto se volvió a abrir el panel, el deslizamiento caería sobre él: se cancela.
            if (isOpen) return@launch
            if (bar == null || !swipe(bar, open = true)) toast(tr("Game Assistant no abrió", "Game Assistant didn't open"), kind = NoteKind.FAIL)
        }
    }

    /**
     * La app al frente cambió: si G9 Control mostró Game Assistant, lo vuelve a ocultar. Si es un juego, se lee ya
     * (en segundo plano) si Game Assistant se ve y en qué modo quedó, para que el panel lo sepa al abrirse.
     */
    /** Hasta cuándo un cambio de app no cierra el selector (al cerrar la app de detrás se va al inicio). */
    private var keepSwitcherUntil = 0L

    /** Al cambiar de app se cierra el panel o el selector, salvo justo después de cerrar desde el selector la app de detrás. */
    fun hideForAppChange() {
        if (switcher && isOpen && android.os.SystemClock.uptimeMillis() < keepSwitcherUntil) return
        hide()
    }

    fun onAppChanged() {
        if (gaShownByUs && !perfBusy) {
            gaShownByUs = false
            scope.launch { if (keepGaHidden()) ZuiGame.setHidden(true) }
        }
        val app = svc.foregroundApp
        scope.launch {
            delay(2500)   // ZUI decide si es juego y Game Assistant aplica el modo guardado de esa app
            if (svc.foregroundApp != app || !ZuiGame.inGame(svc) || Shell.state != Shell.State.READY) return@launch
            ZuiGame.hidden()
            ZuiGame.rememberPerf(app, ZuiGame.perfOf(ZuiGame.lastPerfLine()))
        }
    }

    /**
     * Submenú de modos de rendimiento. Marca el actual al instante con lo que ya se sabe de esta app (se lee en
     * segundo plano al abrir el panel y se anota al cambiarlo); leerlo del registro de Game Assistant tarda ~1 s.
     * Solo si todavía no se sabe se espera esa lectura.
     */
    private fun showPerfMenu() {
        keepHeight()
        inPerfMenu = true
        subFrom = Icons.Outlined.Speed
        fun build(current: ZuiGame.PerfMode?) = ZuiGame.PerfMode.entries.map { m ->
            val icon = when (m) {
                ZuiGame.PerfMode.SAVER -> Icons.Outlined.EnergySavingsLeaf
                ZuiGame.PerfMode.BALANCED -> Icons.Outlined.Balance
                ZuiGame.PerfMode.BEAST -> Icons.Outlined.Bolt
            }
            // Corto: al centro van los tres en una fila ("Ahorro de energía" se cortaba).
            PanelItem(if (m == ZuiGame.PerfMode.SAVER) tr("Ahorro", "Saver") else m.label, icon, PanelRow.MENU, sub = if (m == current) tr("Actual", "Current") else null, active = m == current) { setPerf(m) }
        }
        val app = svc.foregroundApp
        val known = ZuiGame.knownPerf(app)
        ui.sub = true; ui.footer = null
        ui.title = tr("Rendimiento", "Performance")
        // Cambiarlo pasa por Game Assistant detrás de una imagen fija del juego: que no parezca que se colgó.
        ui.footer = tr("Al cambiar, la imagen queda fija unos segundos · A elegir · B volver",
            "While it changes, the picture freezes for a few seconds · A select · B back")
        ui.items = build(known)
        ui.sel = known?.let { ZuiGame.PerfMode.entries.indexOf(it) } ?: 1
        poke()
        if (known == null) scope.launch {
            val cur = ZuiGame.perfOf(ZuiGame.lastPerfLine()) ?: return@launch
            ZuiGame.rememberPerf(app, cur)
            if (!isOpen || !inPerfMenu) return@launch
            ui.items = build(cur)
            ui.sel = ZuiGame.PerfMode.entries.indexOf(cur)
        }
    }

    /**
     * Cambia el modo de rendimiento como lo haría el dedo, detrás de una imagen congelada del juego (así no se ve
     * Game Assistant): lo muestra si está oculto, abre su panel, toca su botón de modo (que va pasando de uno a
     * otro) hasta que su registro dice el pedido (como mucho tres toques), cierra el panel deslizando hacia el
     * borde y lo vuelve a ocultar.
     */
    private fun setPerf(target: ZuiGame.PerfMode) {
        hide()
        if (!ZuiGame.inGame(svc)) return toast(tr("Game Assistant solo va en juegos", "Game Assistant only works in games"), tr("Agrega la app en Manage my games", "Add the app in Manage my games"), NoteKind.FAIL)
        if (perfBusy) return
        perfBusy = true
        val cover = FreezeCover(svc)
        scope.launch {
            // Shizuku tiene que responder antes de congelar nada (si no, la imagen quedaba mucho rato).
            if (Shell.run(Shell.GA_GET) == null) {
                perfBusy = false
                toast(tr("Shizuku no responde", "Shizuku isn't responding"), tr("Ábrelo e inícialo", "Open it and start it"), NoteKind.FAIL)
                return@launch
            }
            var now: ZuiGame.PerfMode? = null
            var hidden = false
            var opened = false
            var bar: ZuiGame.SideBar? = null
            try {
                delay(300)   // que el panel de G9 Control desaparezca antes de congelar la imagen
                cover.show(screenshotDisplay(), target.label)
                // La imagen aparece recién en el siguiente cuadro: si Game Assistant se muestra antes, su pestaña
                // alcanza a verse unos milisegundos.
                delay(200)
                hidden = keepGaHidden()
                // Como mucho unos segundos con la imagen congelada, pase lo que pase.
                withTimeoutOrNull(12_000) {
                    if (hidden && !ZuiGame.setHidden(false)) return@withTimeoutOrNull
                    delay(400)   // que Game Assistant vuelva a dibujar su pestaña
                    // Con Game Assistant oculto la pestaña a veces no se publica: se espera a que la publique.
                    val b = ZuiGame.awaitSideBar(svc) ?: return@withTimeoutOrNull
                    bar = b
                    if (!swipe(b, open = true)) return@withTimeoutOrNull
                    opened = true
                    delay(900)
                    var line = ZuiGame.lastPerfLine()
                    now = ZuiGame.perfOf(line)
                    val (x, y) = ZuiGame.perfButton(b, screenWidth(), screenHeight())
                    var taps = 0
                    while (now != target && taps < 3) {
                        tap(x, y)
                        taps++
                        // Espera a que Game Assistant escriba el modo nuevo (si no, el siguiente toque se pasaría).
                        var tries = 0
                        var next = ZuiGame.lastPerfLine()
                        // Una lectura fallida (Shizuku tardó, null) no es un cambio: seguir esperando. Si no, se daba un
                        // toque de más y pasaba de largo (pedido Ahorro, quedaba Equilibrado).
                        while ((next == null || next == line) && tries++ < 10) { delay(250); next = ZuiGame.lastPerfLine() }
                        if (next == null) break
                        line = next
                        now = ZuiGame.perfOf(line)
                    }
                    Log.d(AutoModeService.TAG, "modo de rendimiento: pedido $target, quedó $now ($taps toques)")
                    ZuiGame.rememberPerf(svc.foregroundApp, now)
                }
                // Solo si se abrió: si no, el deslizamiento le llegaría al juego.
                bar?.let { if (opened) { swipe(it, open = false); delay(400) } }
            } finally {
                // Aunque algo falle a mitad de camino, Game Assistant vuelve a quedar oculto.
                withContext(NonCancellable) { if (hidden && !gaShownByUs) ZuiGame.setHidden(true) }
                cover.done(now == target)
                perfBusy = false
            }
        }
    }

    /**
     * Imagen del juego ahora, para congelarla: solo su ventana (Android 14+), así no sale el panel mientras se
     * desvanece ni otra superposición; si no se puede, toda la pantalla. Como mucho una por segundo. Null si no se pudo.
     */
    /** [whole]: toda la pantalla (el juego en pausa: con 16:9 la ventana del juego no llena la pantalla y se estiraba). */
    private suspend fun screenshotDisplay(whole: Boolean = false): Bitmap? {
        if (Build.VERSION.SDK_INT < 30) return null
        val id = focusedAppWindow().takeIf { it >= 0 } ?: svc.appWindowId
        return suspendCancellableCoroutine { c ->
            val callback = object : AccessibilityService.TakeScreenshotCallback {
                override fun onSuccess(r: AccessibilityService.ScreenshotResult) {
                    val bmp = runCatching {
                        Bitmap.wrapHardwareBuffer(r.hardwareBuffer, r.colorSpace)?.let { hw -> hw.copy(Bitmap.Config.ARGB_8888, false).also { hw.recycle() } }
                    }.getOrNull()
                    r.hardwareBuffer.close()
                    if (c.isActive) c.resume(bmp)
                }
                override fun onFailure(code: Int) { if (c.isActive) c.resume(null) }
            }
            if (!whole && Build.VERSION.SDK_INT >= 34 && id >= 0) svc.takeScreenshotOfWindow(id, io, callback)
            else svc.takeScreenshot(android.view.Display.DEFAULT_DISPLAY, io, callback)
        }
    }

    /**
     * Deslizamiento sobre la pestaña lateral: abrir (desde el borde hacia el centro, como pide Game Assistant: al
     * menos 100 px y en menos de 500 ms) o cerrar (hacia el borde).
     */
    private suspend fun swipe(bar: ZuiGame.SideBar, open: Boolean): Boolean {
        val w = screenWidth()
        val edge = if (bar.right) w - 8f else 8f
        val inner = if (bar.right) edge - (if (open) 320f else 450f) else edge + (if (open) 320f else 450f)
        val path = Path().apply {
            if (open) { moveTo(edge, bar.centerY); lineTo(inner, bar.centerY) } else { moveTo(inner, bar.centerY); lineTo(edge, bar.centerY) }
        }
        return gesture(path, if (open) 120 else 150)
    }

    private suspend fun tap(x: Float, y: Float) = gesture(Path().apply { moveTo(x, y) }, 50)

    private suspend fun gesture(path: Path, ms: Long): Boolean = suspendCancellableCoroutine { c ->
        val g = GestureDescription.Builder().addStroke(GestureDescription.StrokeDescription(path, 0, ms)).build()
        val sent = svc.dispatchGesture(g, object : AccessibilityService.GestureResultCallback() {
            override fun onCompleted(d: GestureDescription?) { if (c.isActive) c.resume(true) }
            override fun onCancelled(d: GestureDescription?) { if (c.isActive) c.resume(false) }
        }, main)
        if (!sent && c.isActive) c.resume(false)
    }

    private fun screenWidth(): Int =
        if (Build.VERSION.SDK_INT >= 30) wm.currentWindowMetrics.bounds.width()
        else Point().also { @Suppress("DEPRECATION") wm.defaultDisplay.getRealSize(it) }.x

    private fun screenHeight(): Int =
        if (Build.VERSION.SDK_INT >= 30) wm.currentWindowMetrics.bounds.height()
        else Point().also { @Suppress("DEPRECATION") wm.defaultDisplay.getRealSize(it) }.y

    /**
     * Aviso de las acciones del panel: la misma tarjeta que el de captura (posición y animación de Ajustes), con un
     * ícono según [kind], un título corto y, si hace falta, una línea más. Se queda más cuanto más texto tiene
     * (2,5 a 6 s). Es una ventana de accesibilidad: un Toast de Android no siempre se ve sobre un juego en ZUI.
     */
    private fun toast(title: String, line: String? = null, kind: NoteKind = NoteKind.INFO) {
        val ms = (2500L + 40L * (title.length + (line?.length ?: 0))).coerceAtMost(6000L)
        flash.show(flash.noteIcon(kind), title, line, ms)
    }

    private fun create() {
        if (switcher) return createSwitcher()
        val o = OverlayOwner().also { it.start() }
        val cv = ComposeView(svc).apply {
            setViewTreeLifecycleOwner(o)
            setViewTreeSavedStateRegistryOwner(o)
            setContent { AppFont {
                // Aparece desvaneciéndose (la animación de la ventana sola no siempre se ve al abrir).
                val alpha = remember { androidx.compose.animation.core.Animatable(0f) }
                LaunchedEffect(Unit) { alpha.animateTo(1f, androidx.compose.animation.core.tween(160)) }
                // Con alto fijo (forma elegida o submenú) la tarjeta va al centro.
                // Lateral: entra deslizándose desde la derecha (como el acceso rápido del Steam Deck).
                val side = ThemeState.panelSide
                val slide = remember { androidx.compose.animation.core.Animatable(if (side) 1f else 0f) }
                LaunchedEffect(Unit) { if (side) slide.animateTo(0f, androidx.compose.animation.core.tween(220)) }
                Box(Modifier.fillMaxWidth().then(if (side || ui.lockedHeight || ThemeState.panelShape.ratio != null) Modifier.fillMaxHeight() else Modifier)
                    .graphicsLayer { this.alpha = if (side) 1f else alpha.value; translationX = slide.value * size.width }
                    // Con el dedo (deslizar la grilla, tocar) tampoco se cierra solo: antes solo contaban los botones.
                    .pointerInput(Unit) { awaitPointerEventScope { while (true) { awaitPointerEvent(androidx.compose.ui.input.pointer.PointerEventPass.Initial); poke() } } },
                    contentAlignment = if (side) Alignment.CenterEnd else Alignment.Center) {
                    // La tarjeta se mide con el ancho que necesite (sin el límite de la ventana) y la ventana toma
                    // ese ancho: así no tapa el juego a los lados (un gesto o un toque ahí cerraba el panel).
                    val base = androidx.compose.ui.platform.LocalDensity.current
                    androidx.compose.runtime.CompositionLocalProvider(androidx.compose.ui.platform.LocalDensity provides
                        androidx.compose.ui.unit.Density(base.density * panelScale, base.fontScale)) {
                    PanelCard(ui, Modifier.wrapContentWidth(unbounded = true).onSizeChanged { fitWidth(it.width) },
                        onPick = { i ->
                            poke()
                            ui.sel = i
                            ui.editing = false
                            ui.items.getOrNull(i)?.run?.invoke()
                        },
                        onSet = ::setLevel
                    )
                    }
                }
            } }
        }
        // Desde el principio con el ancho de la tarjeta (con WRAP_CONTENT Android la mide con el ancho de un diálogo,
        // ~580 dp, y se cortaba; con todo el ancho y achicándola después, ZUI animaba el cambio como un deslizamiento).
        // Al centro. No toma el foco (el juego lo conserva); tocar fuera lo cierra.
        val dims = panelDims(svc)
        val density = svc.resources.displayMetrics.density * panelScale
        ui.lockedHeight = false
        val lp = WindowManager.LayoutParams(
            (dims.width.value * density).toInt(),
            if (ThemeState.panelSide) WindowManager.LayoutParams.MATCH_PARENT else dims.height?.let { (it.value * density).toInt() } ?: WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH,
            PixelFormat.TRANSLUCENT
        ).apply {
            // Al centro, o pegado a la derecha (lateral; con la ventana sobre la barra de estado, hasta arriba).
            gravity = if (ThemeState.panelSide) Gravity.END or Gravity.TOP else Gravity.CENTER
            if (ThemeState.panelSide) flags = flags or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
            // Aparece y se va desvaneciéndose (sin esto, Android lo desliza).
            windowAnimations = android.R.style.Animation_Toast
        }
        cv.setOnTouchListener { _, ev -> if (ev.action == MotionEvent.ACTION_OUTSIDE) { hide(); true } else false }
        runCatching { wm.addView(cv, lp) }.onSuccess { view = cv; owner = o; params = lp }.onFailure { o.destroy() }
    }

    /**
     * La ventana del selector de apps: todo el ancho y alto (oscurece el juego), con las tarjetas al centro. Tocar fuera
     * de una tarjeta lo cierra; tocar una cambia a esa app.
     */
    private fun createSwitcher() {
        val o = OverlayOwner().also { it.start() }
        val cv = ComposeView(svc).apply {
            setViewTreeLifecycleOwner(o)
            setViewTreeSavedStateRegistryOwner(o)
            setContent { AppFont {
                SwitcherStrip(ui, onPick = { i -> poke(); ui.sel = i; ui.items.getOrNull(i)?.run?.invoke() }, onOutside = { hide() })
            } }
        }
        val lp = WindowManager.LayoutParams(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            // Sin la animación de la ventana: la entrada la hace solo Compose (las dos juntas a veces se veían mal).
            PixelFormat.TRANSLUCENT).apply { gravity = Gravity.CENTER; windowAnimations = 0 }
        runCatching { wm.addView(cv, lp) }.onSuccess { view = cv; owner = o; params = null }.onFailure { o.destroy() }
    }

    private var params: WindowManager.LayoutParams? = null

    /** La ventana del panel toma el ancho de la tarjeta (cambia si aparecen o se van ítems). */
    private fun fitWidth(w: Int) {
        val v = view ?: return
        val lp = params ?: return
        if (w <= 0 || lp.width == w) return
        lp.width = w
        runCatching { wm.updateViewLayout(v, lp) }
    }
}


/** Botones de otras apps que se buscan por nombre o id (ver la grabación en [GamePanel]). */
private const val SHADOW_FLOAT = "com.zui.game.service:id/float_container"
private val SHADOW_SAVE = listOf("Back Rec")
private val REC_TILE = listOf("Screen record", "Grabar pantalla", "Grabación de pantalla")
private const val REC_FLOAT = "com.android.systemui:id/lottie_float_view"
