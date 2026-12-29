package com.presionlab.bosque

import android.content.Context
import android.net.Uri

/** Lo que se ve de Amplitud en el inicio, solo si está instalada. */
data class DeAmplitud(val que: String, val boton: String)

/**
 * Si la Amplitud instalada ofrece su resumen (content://com.presionlab.amplitud.resumen/hoy: columnas «que» y «boton»), se usa.
 * Si no, se dice lo que toca según la hora, sin inventar datos.
 */
object Amplitud {
    const val PAQUETE = "com.presionlab.amplitud"
    fun deLaHora(h: Int) = if (h in 4..17) DeAmplitud("La Palabra de hoy", "Leer") else DeAmplitud("Cómo les fue hoy", "Contarlo")
    fun lee(c: Context, h: Int): DeAmplitud = runCatching {
        c.contentResolver.query(Uri.parse("content://$PAQUETE.resumen/hoy"), null, null, null, null)?.use { if (it.moveToFirst()) DeAmplitud(it.getString(it.getColumnIndexOrThrow("que")).take(60), it.getString(it.getColumnIndexOrThrow("boton")).take(24)) else null }
    }.getOrNull() ?: deLaHora(h)
}
