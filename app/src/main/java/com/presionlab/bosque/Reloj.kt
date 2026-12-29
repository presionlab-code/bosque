package com.presionlab.bosque

import android.Manifest
import android.app.WallpaperManager
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.Settings.Secure
import org.json.JSONObject
import kotlin.concurrent.thread

/**
 * Android pinta su propio reloj encima del bloqueo y no hay botón para quitarlo. Con WRITE_SECURE_SETTINGS se puede dejar
 * transparente (seedColor 0). Si nuestro bloqueo no está puesto, se le devuelve su color: nunca se queda sin hora.
 */
object Reloj {
    private const val CARA = "lock_screen_custom_clock_face"
    /** Este reloj de los Pixel dibuja él mismo la fecha: Android esconde la suya, y transparente no se ve ninguna. Donde no existe, usa el normal. */
    private const val SIN_FECHA = "DIGITAL_CLOCK_WEATHER"
    /** Solo los Pixel traen el reloj con el que Android esconde su fecha; en los demás se queda, chiquita, sobre la huella. */
    fun sinFecha(c: Context) = runCatching { c.packageManager.getPackageInfo("com.android.systemui.clocks.weather", 0) }.isSuccess
    private const val DOBLE = "lockscreen_use_double_line_clock"

    fun puede(c: Context) = c.checkSelfPermission(Manifest.permission.WRITE_SECURE_SETTINGS) == PackageManager.PERMISSION_GRANTED
    fun nuestro(c: Context) = runCatching { c.getSystemService(WallpaperManager::class.java).getWallpaperInfo(WallpaperManager.FLAG_LOCK)?.component == ComponentName(c, Bloqueo::class.java) }.getOrDefault(false)
    private fun cara(c: Context) = runCatching { JSONObject(Secure.getString(c.contentResolver, CARA)) }.getOrNull()
    fun escondido(c: Context) = cara(c)?.let { it.has("seedColor") && it.optInt("seedColor", 1) == 0 } == true

    /** Android no deja leer DOBLE desde una app (sí escribirlo): lo lee [Poner] al emparejar, antes de cambiarlo. */
    fun recuerdaDoble(c: Context, v: Int) { if (!escondido(c)) c.getSharedPreferences("reloj", Context.MODE_PRIVATE).edit().putInt("doble", v).apply() }

    private const val TARJETAS = "lock_screen_show_notifications"
    /** ¿Android enseña sus tarjetas de avisos en el bloqueo? */
    fun tarjetas(c: Context) = runCatching { Secure.getInt(c.contentResolver, TARJETAS, 1) == 1 }.getOrDefault(true)
    /** Se guarda si alguien prefiere las tarjetas; de fábrica, solo siluetas. */
    fun quiereTarjetas(c: Context) = c.getSharedPreferences("reloj", Context.MODE_PRIVATE).getBoolean("tarjetas", false)
    fun ponTarjetas(c: Context, si: Boolean) { c.getSharedPreferences("reloj", Context.MODE_PRIVATE).edit().putBoolean("tarjetas", si).apply(); cuida(c) }
    /** Con nuestro bloqueo, las siluetas las dibuja Bosque y Android esconde sus tarjetas; sin él, vuelven solas. */
    private fun cuidaTarjetas(c: Context, nuestro: Boolean) {
        val p = c.getSharedPreferences("reloj", Context.MODE_PRIVATE); val oye = c.getSystemService(android.app.NotificationManager::class.java).isNotificationListenerAccessGranted(ComponentName(c, Avisos::class.java))
        val esconde = nuestro && oye && !quiereTarjetas(c)
        if (esconde && tarjetas(c)) { p.edit().putBoolean("escondidas", true).commit(); Secure.putInt(c.contentResolver, TARJETAS, 0) }
        else if (!esconde && p.getBoolean("escondidas", false)) { Secure.putInt(c.contentResolver, TARJETAS, 1); p.edit().remove("escondidas").apply() }
    }

    /** El clima de Android sale encima de nuestra fecha: con nuestro bloqueo se apaga; sin él, vuelve. */
    private fun cuidaClima(c: Context, nuestro: Boolean) {
        val p = c.getSharedPreferences("reloj", Context.MODE_PRIVATE)
        if (nuestro) { Secure.putInt(c.contentResolver, "lockscreen_weather_enabled", 0); if (!p.contains("clima")) p.edit().putBoolean("clima", true).apply() }
        else if (p.contains("clima")) { Secure.putInt(c.contentResolver, "lockscreen_weather_enabled", 1); p.edit().remove("clima").apply() }
    }

    /** Los dos botones redondos del bloqueo (casa, cartera) se quitan una sola vez: si alguien los vuelve a poner en Ajustes, se respetan. */
    private val BOTONES = listOf("lockscreen_show_controls", "lockscreen_show_wallet")
    private fun cuidaBotones(c: Context, nuestro: Boolean) {
        val p = c.getSharedPreferences("reloj", Context.MODE_PRIVATE); val r = c.contentResolver
        if (nuestro && !p.contains("botones")) {
            val habia = BOTONES.filter { k -> runCatching { Secure.getInt(r, k, 0) }.getOrDefault(1) == 1 }
            BOTONES.forEach { Secure.putInt(r, it, 0) }; p.edit().putStringSet("botones", habia.toSet()).apply()
        } else if (!nuestro && p.contains("botones")) { p.getStringSet("botones", null)?.forEach { Secure.putInt(r, it, 1) }; p.edit().remove("botones").apply() }
    }

    @Synchronized fun cuida(c: Context) {
        if (!puede(c)) return
        runCatching { cuidaClima(c, nuestro(c)) }.onFailure { android.util.Log.w("Bosque", "clima", it) }
        runCatching { cuidaBotones(c, nuestro(c)) }.onFailure { android.util.Log.w("Bosque", "botones", it) }
        runCatching { cuidaTarjetas(c, nuestro(c)) }.onFailure { android.util.Log.w("Bosque", "tarjetas", it) }
        runCatching {
            val p = c.getSharedPreferences("reloj", Context.MODE_PRIVATE); val r = c.contentResolver; val nuestro = nuestro(c)
            if (nuestro && (!escondido(c) || cara(c)?.optString("clockId") != SIN_FECHA)) {
                if (!escondido(c)) p.edit().putBoolean("habia", cara(c) != null).putString("cara", Secure.getString(r, CARA)).apply()
                Secure.putString(r, CARA, JSONObject().put("clockId", SIN_FECHA).put("seedColor", 0).toString()); Secure.putInt(r, DOBLE, 1)
            } else if (!nuestro && escondido(c)) {
                val j = if (p.contains("habia")) p.getString("cara", null) else cara(c)!!.apply { remove("seedColor") }.toString()
                Secure.putString(r, CARA, j); Secure.putInt(r, DOBLE, p.getInt("doble", 1))
            }
        }.onFailure { android.util.Log.w("Bosque", "reloj", it) }
    }
}

/** Al encender el teléfono y al actualizar la app se revisa todo otra vez. */
class AlArrancar : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) { val p = goAsync(); thread { Reloj.cuida(c.applicationContext); Sonidos.refresca(c.applicationContext); p.finish() } }
}
