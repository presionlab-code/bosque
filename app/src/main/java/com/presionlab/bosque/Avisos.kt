package com.presionlab.bosque

import android.app.Notification
import android.graphics.drawable.Icon
import android.os.UserHandle
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification

/** Lo que tiene pendiente una aplicación: cuántos avisos, qué dice el último y su silueta. */
class Aviso(val paquete: String, val usuario: UserHandle, val cuantos: Int, val dice: String, val silueta: Icon?)

/**
 * Mira los avisos para enseñar las siluetas en el bloqueo y lo pendiente en el inicio.
 * Todo queda en la memoria del teléfono mientras el aviso exista: no se guarda ni se envía nada.
 */
class Avisos : NotificationListenerService() {
    private val junta = Runnable { mira() }
    override fun onListenerConnected() = pronto()
    override fun onListenerDisconnected() = pon(emptyList())
    override fun onNotificationPosted(n: StatusBarNotification?) = pronto()
    override fun onNotificationRemoved(n: StatusBarNotification?) = pronto()
    override fun onNotificationRankingUpdate(r: RankingMap?) = pronto()
    /** Suelen llegar varios seguidos: se miran juntos. */
    private fun pronto() { mainThreadHandler.removeCallbacks(junta); mainThreadHandler.postDelayed(junta, 120) }

    private fun mira() = pon(runCatching {
        val orden = currentRanking; val r = Ranking()
        activeNotifications.filter { orden.getRanking(it.key, r) && r.importance >= 3 && !r.isSuspended && r.lockscreenVisibilityOverride != Notification.VISIBILITY_SECRET && it.notification.visibility != Notification.VISIBILITY_SECRET }
            .groupBy { it.packageName to it.user }.map { (k, v) ->
                val sueltos = v.filter { it.notification.flags and Notification.FLAG_GROUP_SUMMARY == 0 }.ifEmpty { v }; val u = sueltos.maxBy { it.postTime }
                Aviso(k.first, k.second, sueltos.size, dice(u.notification), u.notification.smallIcon) }
    }.getOrDefault(emptyList()))
    private fun dice(n: Notification): String {
        fun de(k: String) = n.extras.getCharSequence(k)?.toString()?.replace(Regex("\\s+"), " ")?.trim()?.take(120).orEmpty()
        val t = de(Notification.EXTRA_TITLE); val x = de(Notification.EXTRA_TEXT)
        return if (t.isEmpty() || x.isEmpty()) t + x else "$t: $x"
    }

    private fun pon(v: List<Aviso>) { hay = v; oyentes.forEach { it() } }

    companion object {
        private val mainThreadHandler = android.os.Handler(android.os.Looper.getMainLooper())
        @Volatile var hay = listOf<Aviso>(); private set
        /** Se avisa siempre en el hilo principal. */
        val oyentes = java.util.concurrent.CopyOnWriteArraySet<() -> Unit>()
    }
}
