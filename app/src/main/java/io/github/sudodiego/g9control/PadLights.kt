package io.github.sudodiego.g9control

import android.content.Context
import android.hardware.input.InputManager
import android.hardware.lights.Light
import android.hardware.lights.LightState
import android.hardware.lights.LightsManager
import android.hardware.lights.LightsRequest
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.InputDevice

/**
 * La luz de los controles que Android deja manejar (los tipo DualShock por Bluetooth, como el GameSir G8+: el driver
 * de Sony expone una luz "RGB"). Se pide con el LightsManager de cada control; la sesión queda abierta mientras se
 * quiera el color (al cerrarla, el control vuelve al suyo). Se vuelve a poner al conectarse el control.
 * Android 12+.
 */
object PadLights {
    private val sessions = mutableMapOf<Int, LightsManager.LightsSession>()
    private var listening = false

    /** Color elegido (ARGB) o null para no tocar la luz. */
    fun color(ctx: Context): Int? = Prefs.sp(ctx).takeIf { it.contains("pad_light") }?.getInt("pad_light", 0)
    fun setColor(ctx: Context, c: Int?) {
        Prefs.sp(ctx).edit().apply { if (c == null) remove("pad_light") else putInt("pad_light", c) }.apply()
        applyAll(ctx)
    }

    /** Los controles conectados con luz de color. */
    fun devices(): List<InputDevice> = if (Build.VERSION.SDK_INT < 31) emptyList() else InputDevice.getDeviceIds().toList()
        .mapNotNull { InputDevice.getDevice(it) }
        .filter { d -> d.isExternal && runCatching { rgb(d).isNotEmpty() }.getOrDefault(false) }

    private fun rgb(d: InputDevice): List<Light> = if (Build.VERSION.SDK_INT < 31) emptyList()
        else d.lightsManager.lights.filter { it.hasRgbControl() }

    /** Pone el color elegido en todos los controles con luz (o suelta la luz si no hay color). */
    fun applyAll(ctx: Context) {
        if (Build.VERSION.SDK_INT < 31) return
        val c = color(ctx)
        val ids = devices().map { it.id }.toSet()
        // Los que se desconectaron: se suelta su sesión.
        sessions.keys.filter { it !in ids }.forEach { sessions.remove(it)?.let { s -> runCatching { s.close() } } }
        devices().forEach { d -> apply(d, c) }
    }

    private fun apply(d: InputDevice, c: Int?) {
        if (Build.VERSION.SDK_INT < 31) return
        if (c == null) { sessions.remove(d.id)?.let { runCatching { it.close() } }; return }
        runCatching {
            val s = sessions.getOrPut(d.id) { d.lightsManager.openSession() }
            val req = LightsRequest.Builder().apply { rgb(d).forEach { addLight(it, LightState.Builder().setColor(c).build()) } }.build()
            s.requestLights(req)
        }.onFailure { android.util.Log.w("G9Auto", "luz del control ${d.name}: $it") }
    }

    /** Desde el servicio: vuelve a poner el color cuando se conecta (o reconecta) un control. */
    fun start(ctx: Context) {
        if (listening || Build.VERSION.SDK_INT < 31) return
        listening = true
        val app = ctx.applicationContext
        val im = app.getSystemService(InputManager::class.java)
        im.registerInputDeviceListener(object : InputManager.InputDeviceListener {
            override fun onInputDeviceAdded(id: Int) = applyAll(app)
            override fun onInputDeviceRemoved(id: Int) = applyAll(app)
            override fun onInputDeviceChanged(id: Int) {}
        }, Handler(Looper.getMainLooper()))
        applyAll(app)
    }
}
