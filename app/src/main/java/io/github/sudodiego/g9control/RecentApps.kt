package io.github.sudodiego.g9control

import android.content.Context
import android.content.Intent
import androidx.compose.ui.graphics.asImageBitmap

/**
 * Nombre de una app instalada, o null si ya no está (se desinstaló). Las listas guardadas por paquete (recientes,
 * consumo por app) la quitan en vez de mostrar "com.empresa.juego".
 */
fun appLabel(ctx: Context, pkg: String): String? =
    runCatching { ctx.packageManager.getApplicationLabel(ctx.packageManager.getApplicationInfo(pkg, 0)).toString() }.getOrNull()

/**
 * Apps usadas hace poco, para volver a ellas desde el panel como a un juego en suspensión. Las anota el servicio al
 * cambiar de app (sabe cuál está al frente, sin permisos de uso): solo las que se abren desde el cajón, sin esta, las
 * pantallas de inicio ni Game Assistant. Volver abre su tarea donde quedó (no la reinicia).
 */
object RecentApps {
    private const val MAX = 8
    private fun sp(ctx: Context) = ctx.getSharedPreferences("recent_apps", Context.MODE_PRIVATE)
    private var homes: Set<String>? = null
    private val icons = mutableMapOf<String, androidx.compose.ui.graphics.ImageBitmap>()

    /** Tarea de cada app reciente (la que tenía al frente): volver a ella es como en Recientes de Android. */
    private val tasks = mutableMapOf<String, Int>()
    private var tasksLoaded = false

    /** Se guardan (al reinstalar o reiniciar el servicio se perdían); una tarea vieja se descubre al usarla. */
    fun rememberTask(ctx: Context, pkg: String, taskId: Int?) {
        if (taskId == null || taskId <= 0 || tasks[pkg] == taskId) return
        tasks[pkg] = taskId
        sp(ctx).edit().putInt("task_$pkg", taskId).apply()
    }

    private fun taskFor(ctx: Context, pkg: String): Int? {
        if (!tasksLoaded) { tasksLoaded = true; sp(ctx).all.forEach { (k, v) -> if (k.startsWith("task_") && v is Int) tasks.putIfAbsent(k.removePrefix("task_"), v) } }
        return tasks[pkg]
    }

    fun push(ctx: Context, pkg: String) {
        if (pkg == ctx.packageName || pkg == ZuiGame.PACKAGE || pkg.startsWith("com.android.systemui")) return
        val home = homes ?: ctx.packageManager.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), 0)
            .map { it.activityInfo.packageName }.toSet().also { homes = it }
        if (pkg in home || ctx.packageManager.getLaunchIntentForPackage(pkg) == null) return
        val list = (listOf(pkg) + list(ctx).filter { it != pkg }).take(MAX)
        // Cuántas veces se abrió (no se borra al cerrarla): la fila "Abrir otra app" del selector pone primero las más usadas.
        sp(ctx).edit().putString("list", list.joinToString(",")).putLong("at_$pkg", System.currentTimeMillis())
            .putInt("n_$pkg", sp(ctx).getInt("n_$pkg", 0) + 1).remove("gone_$pkg").apply()
    }

    /** Favoritas del selector de apps (Y las fija o las quita), en el orden en que se fijaron. */
    fun favorites(ctx: Context): List<String> = sp(ctx).getString("favs", "")!!.split(',').filter { it.isNotBlank() }
    fun toggleFavorite(ctx: Context, pkg: String) {
        val f = favorites(ctx)
        sp(ctx).edit().putString("favs", (if (pkg in f) f - pkg else f + pkg).joinToString(",")).apply()
    }

    /**
     * Las apps para la fila corta del selector, de [candidates] (ya en orden: juegos primero y por nombre): las favoritas
     * primero, después las más abiertas y al final el resto en su orden.
     */
    fun preferred(ctx: Context, candidates: List<String>): List<String> {
        val favs = favorites(ctx).filter { it in candidates }
        val p = sp(ctx)
        val rest = candidates.filter { it !in favs }.withIndex()
            .sortedWith(compareByDescending<IndexedValue<String>> { p.getInt("n_${it.value}", 0) }.thenBy { it.index }).map { it.value }
        return favs + rest
    }

    /** Cuándo estuvo al frente por última vez (ms, reloj de pared); 0 = no se sabe (anotada antes de guardarlo). */
    fun lastSeen(ctx: Context, pkg: String): Long = sp(ctx).getLong("at_$pkg", 0)

    /** "Hace 5 min", "Hace 2 h"…; null si no se sabe. */
    fun ago(ctx: Context, pkg: String): String? {
        val at = lastSeen(ctx, pkg).takeIf { it > 0 } ?: return null
        val m = (System.currentTimeMillis() - at) / 60_000
        return when {
            m < 1 -> tr("Hace un momento", "Just now")
            m < 60 -> tr("Hace $m min", "$m min ago")
            m < 24 * 60 -> tr("Hace ${m / 60} h", "${m / 60} h ago")
            else -> tr("Hace ${m / (24 * 60)} d", "${m / (24 * 60)} d ago")
        }
    }

    /** Las apps que se pueden abrir desde el cajón (sin esta ni los launchers): los juegos primero, después por nombre. */
    fun launchable(ctx: Context): List<String> {
        val pm = ctx.packageManager
        val home = homes ?: pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), 0)
            .map { it.activityInfo.packageName }.toSet().also { homes = it }
        return pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)
            .map { it.activityInfo.applicationInfo }.distinctBy { it.packageName }
            .filter { it.packageName != ctx.packageName && it.packageName !in home }
            .map { info ->
                @Suppress("DEPRECATION")
                val game = info.category == android.content.pm.ApplicationInfo.CATEGORY_GAME ||
                    (info.flags and android.content.pm.ApplicationInfo.FLAG_IS_GAME) != 0
                Triple(info.packageName, pm.getApplicationLabel(info).toString(), game)
            }
            .sortedWith(compareBy({ !it.third }, { it.second.lowercase() })).map { it.first }
    }

    /** Quitarla de la lista (se cerró desde el panel). Vuelve a aparecer si se abre de nuevo. */
    fun forget(ctx: Context, pkg: String) {
        // Quién la quitó (si una vuelve a desaparecer sola, el registro dice desde dónde).
        android.util.Log.i(AutoModeService.TAG, "recientes: se quita $pkg", Throwable("desde"))
        systemList = systemList?.minus(pkg)
        // Android deja su tarjeta en Recientes aunque se cierre: se anota para no volver a mostrarla hasta que se abra.
        sp(ctx).edit().putBoolean("gone_$pkg", true).apply()
        tasks.remove(pkg)
        AppThumbs.forget(ctx, pkg)
        sp(ctx).edit().putString("list", list(ctx).filter { it != pkg }.joinToString(",")).remove("task_$pkg").remove("at_$pkg").apply()
    }

    /**
     * Las recientes que siguen instaladas (una desinstalada salía con el nombre del paquete). Con Shizuku, las de verdad:
     * las de Recientes de Android, en su orden ([refreshSystem]); la lista propia se desincronizaba (una vez quedó vacía
     * con Peanuts Native y Dusklight abiertos). Sin Shizuku, la lista propia.
     */
    fun list(ctx: Context): List<String> = systemList?.filter { appLabel(ctx, it) != null }
        ?: sp(ctx).getString("list", "")!!.split(',').filter { it.isNotBlank() && appLabel(ctx, it) != null }

    /** Lo último leído de Recientes de Android (null = no se pudo: sin Shizuku). */
    @Volatile private var systemList: List<String>? = null

    /**
     * Lee Recientes de Android con Shizuku (`dumpsys activity recents`): las tareas con su actividad, la más reciente
     * primero. Solo apps que se abren desde el cajón, sin esta, los launchers ni Game Assistant. Fuera del hilo principal.
     */
    suspend fun refreshSystem(ctx: Context) {
        if (Shell.state != Shell.State.READY) { systemList = null; return }
        val out = Shell.run("dumpsys activity recents") ?: return
        val pm = ctx.packageManager
        val home = homes ?: pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), 0)
            .map { it.activityInfo.packageName }.toSet().also { homes = it }
        systemList = Regex("""realActivity=\{([A-Za-z0-9_.]+)/""").findAll(out).map { it.groupValues[1] }.distinct()
            .filter { it != ctx.packageName && it !in home && it != ZuiGame.PACKAGE && !it.startsWith("com.android.systemui") &&
                pm.getLaunchIntentForPackage(it) != null && !sp(ctx).getBoolean("gone_$it", false) }
            .take(MAX).toList()
    }

    fun label(ctx: Context, pkg: String) = appLabel(ctx, pkg) ?: pkg

    /** Ícono de la app (se guarda: el panel lo pide cada vez que se abre). */
    fun icon(ctx: Context, pkg: String): androidx.compose.ui.graphics.ImageBitmap? = icons[pkg] ?: runCatching {
        val d = ctx.packageManager.getApplicationIcon(pkg)
        val s = (48 * ctx.resources.displayMetrics.density).toInt()
        val b = android.graphics.Bitmap.createBitmap(s, s, android.graphics.Bitmap.Config.ARGB_8888)
        d.setBounds(0, 0, s, s); d.draw(android.graphics.Canvas(b))
        b.asImageBitmap().also { icons[pkg] = it }
    }.getOrNull()

    /**
     * Volver a la app como en Recientes de Android: su tarea al frente tal como quedó (moveTaskToFront, permiso
     * REORDER_TASKS). Abrirla con la intención del cajón no sirve: si un launcher la abrió con otra (un launcher abre el emulador
     * con VIEW), Android vuelve a su pantalla principal o reinicia el juego. Solo si no se conoce la tarea, se abre.
     */
    fun open(ctx: Context, pkg: String) {
        val am = ctx.getSystemService(android.app.ActivityManager::class.java)
        val task = taskFor(ctx, pkg)
        if (task != null && runCatching { am.moveTaskToFront(task, 0) }.isSuccess) {
            android.util.Log.i(AutoModeService.TAG, "recientes: tarea $task de $pkg al frente")
            // Si la tarea ya no existía (la app se cerró), no pasa nada: se comprueba y se abre.
            android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({
                val front = (ctx as? AutoModeService)?.currentApp()
                if (front != null && front != pkg) { android.util.Log.i(AutoModeService.TAG, "recientes: la tarea $task ya no está, se abre $pkg"); launch(ctx, pkg) }
            }, 700)
            return
        }
        android.util.Log.i(AutoModeService.TAG, "recientes: $pkg sin tarea conocida, se abre")
        launch(ctx, pkg)
    }

    private fun launch(ctx: Context, pkg: String) {
        ctx.packageManager.getLaunchIntentForPackage(pkg)?.let {
            runCatching { ctx.startActivity(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)) }
        }
    }

    /** El número de tarea de una ventana de app (campo oculto de AccessibilityWindowInfo). */
    fun taskOf(w: android.view.accessibility.AccessibilityWindowInfo): Int? =
        runCatching { w.javaClass.getMethod("getTaskId").invoke(w) as Int }.getOrNull()
}
