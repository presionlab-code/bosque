package com.presionlab.bosque

import android.content.ComponentName
import java.util.concurrent.TimeUnit

/**
 * Esto NO corre dentro de la app: lo lanza la depuración del propio teléfono (app_process), que sí puede dar permisos y elegir
 * el fondo de bloqueo. Hace solo lo de esta lista y termina. Cada renglón responde «ok» o «no».
 *   CLASSPATH=$(pm path com.presionlab.bosque | cut -d: -f2) app_process /system/bin com.presionlab.bosque.Poner 0
 */
object Poner {
    private const val P = "com.presionlab.bosque"
    @JvmStatic fun main(a: Array<String>) {
        val u = a.firstOrNull()?.toIntOrNull() ?: 0
        val g = runCatching { guardaFondo(u) }; println(if (g.isSuccess) "ok fondo-anterior" else "no fondo-anterior ${(g.exceptionOrNull()?.cause ?: g.exceptionOrNull())}")
        orden("permiso", "pm", "grant", "--user", "$u", P, "android.permission.WRITE_SECURE_SETTINGS")
        orden("notificar", "pm", "grant", "--user", "$u", P, "android.permission.POST_NOTIFICATIONS")
        orden("tonos", "appops", "set", "--user", "$u", P, "WRITE_SETTINGS", "allow")
        orden("actualizar", "appops", "set", "--user", "$u", P, "REQUEST_INSTALL_PACKAGES", "allow")
        orden("avisos", "cmd", "notification", "allow_listener", "$P/$P.Avisos", "$u")
        orden("inicio", "cmd", "role", "add-role-holder", "--user", "$u", "android.app.role.HOME", P)
        println("doble " + runCatching { ProcessBuilder("settings", "--user", "$u", "get", "secure", "lockscreen_use_double_line_clock").start().inputStream.bufferedReader().readText().trim() }.getOrDefault("null"))
        val r = runCatching { bloqueo(u) }; println(if (r.isSuccess) "ok bloqueo" else "no bloqueo ${(r.exceptionOrNull()?.cause ?: r.exceptionOrNull())}")
        println("fin"); System.out.flush(); System.exit(0)
    }
    private fun orden(n: String, vararg c: String) = println(runCatching { val p = ProcessBuilder(*c).redirectErrorStream(true).start(); val s = p.inputStream.bufferedReader().readText().trim().take(160); p.waitFor(20, TimeUnit.SECONDS); if (p.exitValue() == 0) "ok $n" else "no $n $s" }.getOrElse { "no $n ${it.message}" })

    private fun servicio(): Any { val b = Class.forName("android.os.ServiceManager").getMethod("getService", String::class.java).invoke(null, "wallpaper"); return Class.forName("android.app.IWallpaperManager\$Stub").getMethod("asInterface", android.os.IBinder::class.java).invoke(null, b)!! }

    /** Antes de cambiar nada, una copia del fondo que había: Pictures/Bosque. La primera vez nada más. */
    private fun guardaFondo(u: Int) {
        val d = java.io.File("/sdcard/Pictures/Bosque/fondo-anterior.png"); if (d.exists()) return
        val s = servicio(); val m = s.javaClass.methods.first { it.name == "getWallpaperWithFeature" }; val n = ArrayDeque(listOf(1, u)); val t = ArrayDeque(listOf("com.android.shell", null))
        val f = m.invoke(s, *m.parameterTypes.map { p -> when (p) { String::class.java -> t.removeFirstOrNull(); Int::class.java -> n.removeFirst(); android.os.Bundle::class.java -> android.os.Bundle(); Boolean::class.java -> false; else -> null } }.toTypedArray()) as? android.os.ParcelFileDescriptor ?: return
        d.parentFile!!.mkdirs(); android.os.ParcelFileDescriptor.AutoCloseInputStream(f).use { e -> d.outputStream().use { e.copyTo(it) } }
    }

    /** Pone nuestro fondo vivo solo en el bloqueo. El nombre y las piezas de esta función cambian entre versiones de Android: se busca la que haya. */
    private fun bloqueo(u: Int) {
        val quien = ComponentName(P, "$P.Bloqueo")
        val s = servicio()
        val m = s.javaClass.methods.filter { it.name.startsWith("setWallpaperComponent") }.sortedByDescending { it.name.endsWith("Checked") }.firstOrNull { it.parameterTypes.count { t -> t == Int::class.java } == 2 } ?: error("este Android no lo ofrece")
        val n = ArrayDeque(listOf(2, u))   // 2 = solo el bloqueo; luego, la persona
        m.invoke(s, *m.parameterTypes.map { t -> when {
            t == ComponentName::class.java -> quien
            t == String::class.java -> "com.android.shell"
            t == Int::class.java -> n.removeFirst()
            t.simpleName == "WallpaperDescription" -> Class.forName("android.app.wallpaper.WallpaperDescription\$Builder").let { k -> val d = k.getConstructor().newInstance(); k.getMethod("setComponent", ComponentName::class.java).invoke(d, quien); k.getMethod("build").invoke(d) }
            t == Boolean::class.java -> false
            else -> null } }.toTypedArray())
    }
}
