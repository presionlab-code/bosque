package com.presionlab.bosque

import android.app.WallpaperManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import java.io.File
import java.io.InputStream
import java.util.zip.ZipInputStream

/**
 * El paquete propio de cada quien: un .zip con otro paisaje y otros íconos. Se trae una vez y sobrevive a las actualizaciones.
 *   paisaje.webp · paisaje-frente.webp (lo que tapa la hora, con transparencia) · iconos/<nombre>-512.webp y -192.webp (y <nombre>~m para la otra versión)
 * Va en el almacén que Android abre antes del PIN, para que el bloqueo se vea al reiniciar.
 */
object Paquete {
    private val PASA = Regex("^(paisaje|paisaje-frente|iconos/[a-z0-9~]{1,40}-(192|512))\\.webp$")
    @Volatile var version = 0; private set
    private fun carpeta(c: Context) = File(c.createDeviceProtectedStorageContext().filesDir, "paquete")
    fun puesto(c: Context) = File(carpeta(c), "paisaje.webp").exists() || File(carpeta(c), "iconos").exists()
    fun iconos(c: Context): Set<String> = File(carpeta(c), "iconos").list()?.toHashSet() ?: emptySet()
    fun icono(c: Context, f: String): InputStream = File(carpeta(c), "iconos/$f").inputStream()

    fun foto(c: Context, frente: Boolean): Bitmap {
        val d = carpeta(c); val o = BitmapFactory.Options().apply { inScaled = false }
        // Los dos van juntos: si falta uno, se usan los de Bosque
        if (File(d, "paisaje.webp").exists() && File(d, "paisaje-frente.webp").exists()) BitmapFactory.decodeFile(File(d, if (frente) "paisaje-frente.webp" else "paisaje.webp").path, o)?.let { return it }
        return BitmapFactory.decodeResource(c.resources, if (frente) R.drawable.paisaje_frente else R.drawable.paisaje, o)
    }

    /** Devuelve cuántas piezas trajo; 0 si el archivo no es un paquete de Bosque. */
    fun trae(c: Context, u: Uri): Int {
        val d = carpeta(c); val t = File(d.parentFile, "paquete-nuevo"); t.deleteRecursively(); var n = 0; var peso = 0L
        runCatching {
            ZipInputStream(c.contentResolver.openInputStream(u)!!.buffered()).use { z ->
                generateSequence { z.nextEntry }.forEach { e ->
                    if (e.isDirectory || !PASA.matches(e.name)) return@forEach
                    val f = File(t, e.name); f.parentFile!!.mkdirs()
                    f.outputStream().use { s -> val b = ByteArray(1 shl 16); while (true) { val l = z.read(b); if (l < 0) break; peso += l; check(peso < 60_000_000) { "pesa demasiado" }; s.write(b, 0, l) } }
                    val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }; BitmapFactory.decodeFile(f.path, o); check(o.outWidth in 1..6000 && o.outHeight in 1..9000) { "${e.name} no es una imagen" }
                    n++; check(n <= 900)
                }
            }
        }.onFailure { t.deleteRecursively(); return 0 }
        if (n == 0) return 0
        d.deleteRecursively(); t.renameTo(d); version++; ponFondo(c)
        return n
    }
    fun quita(c: Context) { carpeta(c).deleteRecursively(); version++; ponFondo(c) }

    /** El mismo paisaje como fondo de Android: es lo que se ve al cambiar de aplicación. */
    fun ponFondo(c: Context) = runCatching { val w = c.getSystemService(WallpaperManager::class.java); w.setBitmap(foto(c, false), null, true, WallpaperManager.FLAG_SYSTEM); marca(c).edit().putInt("fondo", w.getWallpaperId(WallpaperManager.FLAG_SYSTEM)).apply() }.isSuccess
    fun fondoPuesto(c: Context) = marca(c).getInt("fondo", -1).let { it > 0 && it == c.getSystemService(WallpaperManager::class.java).getWallpaperId(WallpaperManager.FLAG_SYSTEM) }
    private fun marca(c: Context) = c.getSharedPreferences("estado", Context.MODE_PRIVATE)
}
