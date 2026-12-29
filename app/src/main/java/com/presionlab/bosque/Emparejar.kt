package com.presionlab.bosque

import android.app.*
import android.content.Context
import android.content.Intent
import android.os.IBinder
import kotlin.concurrent.thread

/** El código solo se ve en Ajustes y desaparece al salir de allí: por eso se escribe en un aviso, sin salir. */
class Emparejar : Service() {
    private var para: (() -> Unit)? = null; private var puerto = 0
    override fun onBind(i: Intent?): IBinder? = null

    override fun onStartCommand(i: Intent?, f: Int, id: Int): Int {
        val codigo = i?.let { RemoteInput.getResultsFromIntent(it)?.getCharSequence("codigo")?.filter { c -> c.isDigit() }?.toString() }
        when {
            i?.action == "deja" -> { termina(); return START_NOT_STICKY }
            codigo != null && puerto > 0 -> { aviso("Un momento…", "Emparejando", false); thread {
                if (codigo.length == 6 && Arreglo.empareja(applicationContext, puerto, codigo)) { val bien = Arreglo.corre(applicationContext); termina(); final(bien) } else aviso("Ese código no sirvió", "Pide uno nuevo en Ajustes y escríbelo aquí.", true)
            } }
            else -> { aviso("Esperando el código", "En Depuración inalámbrica, toca «Vincular dispositivo con código de vinculación».", false)
                if (para == null) para = Arreglo.busca(applicationContext, Arreglo.CODIGO) { p -> if (p != puerto) { puerto = p; aviso("Escribe el código aquí", "Son los seis números que ves en Ajustes.", true) } } }
        }
        return START_NOT_STICKY
    }
    private fun termina() { para?.invoke(); para = null; stopForeground(STOP_FOREGROUND_REMOVE); stopSelf() }
    override fun onDestroy() { para?.invoke(); super.onDestroy() }

    private fun base(t: String, d: String): Notification.Builder {
        val n = getSystemService(NotificationManager::class.java); n.createNotificationChannel(NotificationChannel("listo", "Dejar el teléfono listo", NotificationManager.IMPORTANCE_HIGH).apply { setSound(null, null) })
        return Notification.Builder(this, "listo").setSmallIcon(R.drawable.ic_aviso).setColor(0xFF1A66E0.toInt()).setContentTitle(t).setContentText(d).setStyle(Notification.BigTextStyle().bigText(d))
            .setContentIntent(PendingIntent.getActivity(this, 0, Intent(this, Preparar::class.java), PendingIntent.FLAG_IMMUTABLE))
    }
    private fun aviso(t: String, d: String, escribe: Boolean) {
        val b = base(t, d).setOngoing(true).setOnlyAlertOnce(!escribe)
        if (escribe) b.addAction(Notification.Action.Builder(null, "Escribir el código", PendingIntent.getForegroundService(this, 1, Intent(this, Emparejar::class.java).setAction("codigo"), PendingIntent.FLAG_MUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)).addRemoteInput(RemoteInput.Builder("codigo").setLabel("Seis números").build()).build())
        b.addAction(Notification.Action.Builder(null, "Dejarlo", PendingIntent.getForegroundService(this, 2, Intent(this, Emparejar::class.java).setAction("deja"), PendingIntent.FLAG_IMMUTABLE)).build())
        startForeground(1, b.build())
    }
    private fun final(bien: Boolean) = getSystemService(NotificationManager::class.java).notify(2, base(if (bien) "Tu teléfono quedó listo" else "Falta algo", if (bien) "Bloqueo, reloj, sonidos y fondo en su sitio." else Arreglo.dice).setAutoCancel(true).build())
    companion object { fun empieza(c: Context) = c.startForegroundService(Intent(c, Emparejar::class.java)) }
}
