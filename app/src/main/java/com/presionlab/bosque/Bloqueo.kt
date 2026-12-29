package com.presionlab.bosque

import android.animation.ValueAnimator
import android.app.AlarmManager
import android.app.KeyguardManager
import android.app.WallpaperColors
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.drawable.Drawable
import android.os.Build
import android.os.UserManager
import android.service.wallpaper.WallpaperService
import android.view.SurfaceHolder
import android.view.animation.PathInterpolator
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.concurrent.thread

val ES: Locale = Locale.forLanguageTag("es-DO")
const val CIRUELA = 0xFF2F0D27.toInt()
const val CREMA = 0xFFFFEFDF.toInt()

/** «Martes 29 de diciembre» */
fun fechaLarga(t: LocalDateTime = LocalDateTime.now()) = t.format(DateTimeFormatter.ofPattern("EEEE d 'de' MMMM", ES)).replaceFirstChar { it.uppercase(ES) }

/**
 * La pantalla de bloqueo, como fondo vivo: la hora sale de detrás de las montañas al encender.
 * Dibuja solo al encenderse y una vez por minuto. El candado, la huella y los avisos los pone Android encima.
 * Es directBootAware: tras reiniciar se ve antes de poner el PIN, así que aquí no se leen preferencias.
 */
class Bloqueo : WallpaperService() {
    override fun onCreateEngine(): Engine = Motor()

    inner class Motor : Engine() {
        private var fondo = Paquete.foto(this@Bloqueo, false)
        private var frente = Paquete.foto(this@Bloqueo, true)
        private var paquete = Paquete.version
        private val suave = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
        private fun letra(id: Int, tam: Float, color: Int) = Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply { typeface = resources.getFont(id); textSize = tam; this.color = color; textAlign = Paint.Align.CENTER }
        private val numero = letra(R.font.mono, 172f, CIRUELA)
        private val texto = letra(R.font.text_600, 19f, CIRUELA)
        private val pie = letra(R.font.text_400, 14.5f, CREMA)
        private val raya = Paint(Paint.ANTI_ALIAS_FLAG)
        private var despierto = false
        private val sinFecha by lazy { Reloj.sinFecha(this@Bloqueo) }
        private var sube = 0f          // 0: escondida tras las montañas · 1: en su sitio
        private var junta = 0f         // 0: dos filas grandes · 1: una fila chica, porque hay avisos
        private val sale = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 720; startDelay = 60; interpolator = PathInterpolator(.2f, .8f, .2f, 1f)
            addUpdateListener { sube = it.animatedValue as Float; dibuja() }
        }
        private var cambia: ValueAnimator? = null
        private val minuto = object : BroadcastReceiver() { override fun onReceive(c: Context, i: Intent) = dibuja() }
        private val hayAvisos: () -> Unit = { if (despierto) { siluetas(); if (tarjetas) acomoda(Avisos.hay.isNotEmpty()) else dibuja() } }
        private var tarjetas = false   // Android enseña sus tarjetas grandes: la hora se achica para darles sitio
        private var dibujos = listOf<Drawable>(); private var mas = 0
        /** La silueta de cada aplicación es la que ella misma trae para la barra de arriba. */
        private fun siluetas() {
            val v = if (tarjetas) emptyList() else Avisos.hay; val n = if (v.size > 7) 6 else v.size; mas = v.size - n
            dibujos = v.take(n).mapNotNull { a -> runCatching { a.silueta?.setTint(CREMA)?.loadDrawable(this@Bloqueo)?.mutate()?.apply { setTint(CREMA) } }.getOrNull() }
        }

        private fun acomoda(si: Boolean) {
            val a = if (si) 1f else 0f
            if (junta == a && cambia?.isRunning != true) return
            cambia?.cancel()
            cambia = ValueAnimator.ofFloat(junta, a).apply { duration = 320; interpolator = PathInterpolator(.2f, .8f, .2f, 1f); addUpdateListener { junta = it.animatedValue as Float; dibuja() }; start() }
        }

        override fun onVisibilityChanged(visible: Boolean) {
            if (visible == despierto) return
            despierto = visible
            if (!visible) {
                unregisterReceiver(minuto); Avisos.oyentes -= hayAvisos
                cambia?.cancel(); sale.cancel(); sube = 0f
                return dibuja()        // así no se asoma la hora vieja al encender
            }
            registerReceiver(minuto, IntentFilter(Intent.ACTION_TIME_TICK).apply {
                addAction(Intent.ACTION_TIME_CHANGED); addAction(Intent.ACTION_TIMEZONE_CHANGED); addAction(Intent.ACTION_USER_PRESENT); addAction(AlarmManager.ACTION_NEXT_ALARM_CLOCK_CHANGED)
            })
            if (paquete != Paquete.version) { paquete = Paquete.version; fondo = Paquete.foto(this@Bloqueo, false); frente = Paquete.foto(this@Bloqueo, true) }
            Avisos.oyentes += hayAvisos
            tarjetas = Reloj.tarjetas(this@Bloqueo); siluetas(); junta = if (tarjetas && Avisos.hay.isNotEmpty()) 1f else 0f
            sale.start()
            // Si Android volvió a poner su reloj encima, se quita otra vez
            if (!isPreview && getSystemService(UserManager::class.java).isUserUnlocked) thread { Reloj.cuida(applicationContext) }
        }

        override fun onSurfaceChanged(h: SurfaceHolder, f: Int, an: Int, al: Int) = dibuja()
        override fun onSurfaceRedrawNeeded(h: SurfaceHolder) = dibuja()
        override fun onDestroy() { onVisibilityChanged(false); super.onDestroy() }
        override fun onComputeColors() = WallpaperColors(Color.valueOf(CIRUELA), Color.valueOf(0xFFFF6A45.toInt()), Color.valueOf(0xFFFFD7B0.toInt()), 0)

        /** Medidas del diseño, sobre 412 de ancho. */
        private fun dibuja() {
            val h = surfaceHolder
            val c = runCatching { h.lockHardwareCanvas() }.getOrNull() ?: return
            try {
                val e = maxOf(c.width / 412f, c.height / 892f); val todo = RectF(0f, 0f, 412f, 892f)
                c.translate((c.width - 412 * e) / 2, 0f); c.scale(e, e)
                c.drawBitmap(fondo, null, todo, suave)
                if (!isPreview && !getSystemService(KeyguardManager::class.java).isKeyguardLocked) return   // desbloqueado: solo el paisaje
                val t = LocalDateTime.now()
                c.save(); c.translate(0f, (1 - sube) * 400)
                hora(c, "%02d".format((t.hour + 11) % 12 + 1), "%02d".format(t.minute))
                c.restore()
                c.drawBitmap(frente, null, todo, suave)
                avisos(c, c.height / e); alarma(c, c.height / e)
            } finally { h.unlockCanvasAndPost(c) }
        }

        private fun hora(c: Canvas, hh: String, mm: String) {
            fun mezcla(a: Float, b: Float) = a + (b - a) * junta
            // Con avisos, Android baja su propia fecha hasta debajo de la hora: la nuestra se va para no repetirla
            texto.alpha = ((1 - junta) * 255).toInt(); c.drawText(fechaLarga(), 206f, 124f, texto)
            // Android 17 pone su fecha a la derecha del hueco de la hora y la corre según el ancho (lo más cerca, en x=169 a la 1:11):
            // la hora chica va en ese hueco, en la misma línea. Hasta el 16 la fecha va debajo, y la hora cabe grande y al centro.
            val fila = Build.VERSION.SDK_INT >= 37
            numero.textSize = mezcla(172f, if (fila) 50f else 100f)
            val m = numero.fontMetrics; val alto = numero.textSize * .93f; val base = mezcla(140f, if (fila) 92.5f else 62f) + (alto - (m.descent - m.ascent)) / 2 - m.ascent; val lado = numero.measureText("00") / 2 + (if (fila) 5.5f else 11f); val centro = if (fila) mezcla(206f, 28 + 2 * lado - 5.5f) else 206f
            c.drawText(hh, centro - lado * junta, base, numero)
            c.drawText(mm, centro + lado * junta, base + alto * (1 - junta), numero)
        }

        private fun avisos(c: Canvas, alto: Float) {
            if (dibujos.isEmpty()) return
            val lado = 22f; val paso = lado + 20; val n = dibujos.size + if (mas > 0) 1 else 0; var x = 206 - (n * paso - 20) / 2; val y = alto - (if (sinFecha) 294 else 338); val v = (sube * 235).toInt()
            for (d in dibujos) { c.save(); c.translate(x, y - lado / 2); c.scale(lado / 96, lado / 96); d.setBounds(0, 0, 96, 96); d.alpha = v; d.draw(c); c.restore(); x += paso }
            if (mas > 0) { pie.alpha = v; c.drawText("+$mas", x + lado / 2, y + 5, pie) }
        }

        private fun alarma(c: Canvas, alto: Float) {
            val a = getSystemService(AlarmManager::class.java).nextAlarmClock?.triggerTime ?: return
            val f = ((a - System.currentTimeMillis() + 59_999) / 60_000).toInt(); if (f !in 1..1440) return
            val y = alto - 212;   // por encima de la huella: abajo del todo escribe Android (cargando, desbloquear…)
            val v = (sube * 255).toInt()
            raya.color = CREMA; raya.alpha = 51 * v / 255; c.drawRoundRect(150f, y, 262f, y + 3, 1.5f, 1.5f, raya)
            raya.alpha = v; c.drawRoundRect(150f, y, 150 + 112f * f / 1440, y + 3, 1.5f, 1.5f, raya)
            pie.alpha = v; c.drawText("Alarma en " + (if (f >= 60) "${f / 60} h " else "") + (if (f % 60 > 0) "${f % 60} min" else ""), 206f, y + 23, pie)
        }
    }
}
