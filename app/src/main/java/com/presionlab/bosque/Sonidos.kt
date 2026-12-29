package com.presionlab.bosque

import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.media.RingtoneManager
import android.net.Uri
import android.os.Environment
import android.provider.MediaStore.Audio.Media
import android.provider.Settings

/** Rocío para los avisos y Bosque para las llamadas. Se guardan en el teléfono como cualquier tono. */
object Sonidos {
    private class Tono(val nombre: String, val crudo: Int, val tipo: Int, val carpeta: String, val marca: String)
    private val T = listOf(Tono("Rocío", R.raw.rocio, RingtoneManager.TYPE_NOTIFICATION, Environment.DIRECTORY_NOTIFICATIONS, Media.IS_NOTIFICATION), Tono("Bosque", R.raw.bosque, RingtoneManager.TYPE_RINGTONE, Environment.DIRECTORY_RINGTONES, Media.IS_RINGTONE))
    fun puede(c: Context) = Settings.System.canWrite(c)
    fun puestos(c: Context) = T.all { t -> busca(c, t)?.let { u -> alDia(c, t, u) && RingtoneManager.getActualDefaultRingtoneUri(c, t.tipo)?.let { runCatching { ContentUris.parseId(it) }.getOrNull() } == ContentUris.parseId(u) } == true }
    fun pon(c: Context) = puede(c) && T.all { t -> runCatching { RingtoneManager.setActualDefaultRingtoneUri(c, t.tipo, busca(c, t)?.also { if (!alDia(c, t, it)) copia(c, t, it) } ?: guarda(c, t)) }.isSuccess }
    /** Si una versión nueva trae los sonidos mejorados, cambia los que ya estaban guardados, sin tocar cuál está elegido. */
    fun refresca(c: Context) = T.forEach { t -> runCatching { busca(c, t)?.let { if (!alDia(c, t, it)) copia(c, t, it) } } }
    private fun crudo(c: Context, t: Tono) = c.resources.openRawResource(t.crudo).use { it.readBytes() }
    private fun alDia(c: Context, t: Tono, u: Uri) = runCatching { c.contentResolver.openInputStream(u)!!.use { it.readBytes() }.contentEquals(crudo(c, t)) }.getOrDefault(false)
    private fun copia(c: Context, t: Tono, u: Uri) = c.contentResolver.openOutputStream(u, "wt")!!.use { it.write(crudo(c, t)) }

    private fun busca(c: Context, t: Tono): Uri? = runCatching { c.contentResolver.query(Media.EXTERNAL_CONTENT_URI, arrayOf(Media._ID), "${Media.RELATIVE_PATH}=? AND ${Media.OWNER_PACKAGE_NAME}=?", arrayOf("${t.carpeta}/Bosque/", c.packageName), null)?.use { if (it.moveToFirst()) ContentUris.withAppendedId(Media.EXTERNAL_CONTENT_URI, it.getLong(0)) else null } }.getOrNull()
    private fun guarda(c: Context, t: Tono): Uri {
        val r = c.contentResolver
        val u = r.insert(Media.EXTERNAL_CONTENT_URI, ContentValues().apply { put(Media.DISPLAY_NAME, "${t.nombre}.ogg"); put(Media.TITLE, t.nombre); put(Media.MIME_TYPE, "audio/ogg"); put(Media.RELATIVE_PATH, "${t.carpeta}/Bosque"); put(t.marca, true); put(Media.IS_PENDING, 1) })!!
        copia(c, t, u)
        r.update(u, ContentValues().apply { put(Media.IS_PENDING, 0) }, null, null); return u
    }
}
