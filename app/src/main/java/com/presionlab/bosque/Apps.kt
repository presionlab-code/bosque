package com.presionlab.bosque

import android.content.ComponentName
import android.content.Context
import android.content.pm.LauncherActivityInfo
import android.content.pm.LauncherApps
import android.graphics.drawable.Drawable
import android.os.UserHandle
import java.text.Collator
import java.text.Normalizer

class App(override val nombre: String, val componente: ComponentName, val usuario: UserHandle, val dibujo: String?, private val info: LauncherActivityInfo) : Puesto {
    val paquete: String get() = componente.packageName
    override val id = "${componente.flattenToShortString()}#${usuario.hashCode()}"
    val llano = llano(nombre)
    val letra = llano.firstOrNull()?.uppercaseChar()?.takeIf { it in 'A'..'Z' } ?: '#'
    fun icono(): Drawable? = runCatching { info.getIcon(640) }.getOrNull()
}

private val TILDES = Regex("\\p{Mn}+")
fun llano(s: String) = Normalizer.normalize(s, Normalizer.Form.NFD).replace(TILDES, "").trim().lowercase()

/** Los ocho de la portada, de fábrica; cada lugar acepta varias, por si falta alguna. */
private val PORTADA = listOf("com.presionlab.amplitud", "com.presionlab.rastro", "com.presionlab.tickets", "com.google.android.GoogleCamera", "com.google.android.dialer", "com.whatsapp", "com.brave.browser", "com.google.android.apps.photos")

class Apps(private val c: Context, private val iconos: Iconos) {
    val la: LauncherApps = c.getSystemService(LauncherApps::class.java)
    private val prefs = c.getSharedPreferences("portada", Context.MODE_PRIVATE)

    fun todas(): List<App> {
        val orden = Collator.getInstance(ES)
        return la.profiles.flatMap { u -> la.getActivityList(null, u) }
            .map { val n = it.label.toString().trim(); App(n, it.componentName, it.user, iconos.dibujo(it.componentName.packageName, n), it) }
            .sortedWith { a, b -> (a.letra != '#').compareTo(b.letra != '#').takeIf { it != 0 } ?: orden.compare(a.nombre, b.nombre) }
    }

    fun portada(t: List<App>): List<Puesto> {
        val v: List<Puesto> = prefs.getString("apps", null)?.split('|')?.mapNotNull { i -> if (i.startsWith(Carpeta.MARCA)) Carpeta.de(i, prefs.getString(i, null)) else t.firstOrNull { it.id == i } } ?: PORTADA.mapNotNull { p -> t.firstOrNull { it.paquete == p } }
        if (v.size >= 8) return v.distinct().take(8)
        // Para llenar lugares vacíos no se repite lo que ya está en una carpeta
        val ya = v.map { it.id }.toSet() + v.filterIsInstance<Carpeta>().flatMap { it.dentro }; val libres = t.filter { it.id !in ya && it.paquete != c.packageName }
        return (v + libres.filter { it.paquete in PORTADA } + libres.filter { it.paquete !in PORTADA }).distinct().take(8)
    }
    fun pon(ahora: List<Puesto>, i: Int, a: Puesto) {
        val v = ahora.toMutableList(); val j = v.indexOfFirst { it.id == a.id }; if (j >= 0) v[j] = v[i]; v[i] = a; guarda(v)
    }
    /** Quita la carpeta del lugar [i] y pone [a]; si [a] ya estaba en otro lugar, allí queda una de las que iban dentro. */
    fun quita(ahora: List<Puesto>, i: Int, a: App, t: List<App>) {
        val v = ahora.toMutableList(); val k = v[i] as? Carpeta ?: return pon(ahora, i, a); val j = v.indexOfFirst { it.id == a.id }; v[i] = a
        if (j >= 0) { val otra = k.dentro.firstNotNullOfOrNull { d -> t.firstOrNull { it.id == d && v.none { p -> p.id == d } } }; if (otra != null) v[j] = otra else v.removeAt(j) }
        guarda(v)
    }
    /** Guarda el orden y las carpetas; las que ya no están en la portada se olvidan. */
    private fun guarda(v: List<Puesto>) = prefs.edit().apply {
        prefs.all.keys.filter { it.startsWith(Carpeta.MARCA) }.forEach { remove(it) }
        v.filterIsInstance<Carpeta>().forEach { putString(it.id, it.aTexto()) }
        putString("apps", v.joinToString("|") { it.id })
    }.apply()
    fun nueva(a: App?) = Carpeta(Carpeta.MARCA + System.currentTimeMillis(), "", FIGURAS.keys.first(), listOfNotNull(a?.id))
    fun abre(a: App) = runCatching { la.startMainActivity(a.componente, a.usuario, null, null) }.isSuccess
}
