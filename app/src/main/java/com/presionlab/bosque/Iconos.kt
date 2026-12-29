package com.presionlab.bosque

import android.content.Context
import android.graphics.*
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.Drawable
import android.util.LruCache
import androidx.core.graphics.PathParser
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import java.time.LocalDate
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sign
import kotlin.math.sin

/** Paquete → dibujo de assets/iconos. Los que no están aquí se hacen con el ícono que trae la propia app, con la misma forma. */
private val DIBUJO = """
github com.github.android|files com.google.android.apps.nbu.files|whatsapp com.whatsapp com.whatsapp.w4b|instagram com.instagram.android|a1688 com.alibaba.wireless|airbnb com.airbnb.android
alibaba com.alibaba.intl.android.apps.poseidon|aliexpress com.alibaba.aliexpresshd|autenticador com.google.android.apps.authenticator2|bhd com.artech.infocorp_bhd.bhd|billetera com.google.android.apps.walletnfcrel
bitwarden com.x8bit.bitwarden|blackmagic com.blackmagicdesign.android.blackmagiccam|brave com.brave.browser|calculadora com.google.android.calculator|calendario com.google.android.calendar|chatgpt com.openai.chatgpt
chrome com.android.chrome|claude com.anthropic.claude|clima com.google.android.apps.weather|contactos com.google.android.contacts|dji mimo.sz|documentos com.google.android.apps.docs.editors.docs|drive com.google.android.apps.docs
ebay com.ebay.mobile|facebook com.facebook.katana|familylink com.google.android.apps.kids.familylink|fotos com.google.android.apps.photos|gemini com.google.android.apps.bard|gmail com.google.android.gm
google com.google.android.googlequicksearchbox|grabadora com.google.android.apps.recorder|hikconnect com.connect.enduser|hojas com.google.android.apps.docs.editors.sheets|home com.google.android.apps.chromecast.app
imou com.mm.android.smartlifeiot|localsend org.localsend.localsend_app|maps com.google.android.apps.maps|mensajes com.google.android.apps.messaging|messenger com.facebook.orca|keep com.google.android.keep
nowplaying com.google.android.apps.pixel.nowplaying|pedidosya com.pedidosya|pinterest com.pinterest|popular com.popular.app.android|reloj com.google.android.deskclock|seguridad com.google.android.apps.safetyhub
spotify com.spotify.music|tailscale com.tailscale.ipn|tapo com.tplink.iot|telefono com.google.android.dialer|temu com.einnovation.temu|threads com.instagram.barcelona|tiktok com.zhiliaoapp.musically|uber com.ubercab
uniease com.app.unified.uniease|usbcamera com.shenyaocn.android.usbcamera|vlc org.videolan.vlc|wifiman com.ubnt.usurvey|x com.twitter.android|earbuds com.mi.earphone|youtube com.google.android.youtube
amplitud com.presionlab.amplitud|rastro com.presionlab.rastro|acta com.presionlab.acta|cotiza com.presionlab.cotiza|tickets com.presionlab.tickets|bullburn com.presionlab.bullburn
ajustes com.android.settings|misim com.android.stk|camara com.google.android.GoogleCamera|biblia app.bible.lite.offline com.sirma.mobile.bible.android
""".trim().split('|', '\n').flatMap { l -> l.trim().split(' ').let { p -> p.drop(1).map { it to p[0] } } }.toMap()
private val OSCUROS = setOf("spotify", "x", "threads", "tiktok", "uber", "github", "tailscale", "dji", "earbuds", "uniease")

/** Todos los íconos con una sola forma (la de los de PRESIONLAB), un solo tamaño y la misma sombra, pintados al punto exacto de la pantalla. */
class Iconos(private val c: Context) {
    private val nuestros = c.assets.list("iconos")!!.toHashSet()
    private var traidos = Paquete.iconos(c); private var paquete = Paquete.version
    private fun hay(f: String) = f in nuestros || f in traidos
    private fun clave(a: App) = a.dibujo ?: a.paquete
    private val listos = LruCache<String, ImageBitmap>(260)
    private val prefs = c.getSharedPreferences("iconos", Context.MODE_PRIVATE)
    private val curvas = HashMap<Int, Path>()

    fun dibujo(paquete: String, nombre: String) = DIBUJO[paquete] ?: if (!paquete.startsWith("org.chromium.webapk")) null else nombre.lowercase().let { when { it.startsWith("adguard") -> "adguard"; it == "pve" -> "pve"; it == "proxmenux" -> "proxmenux"; else -> null } }
    /** Los de PRESIONLAB no se cambian nunca: no tienen otra versión. */
    fun tieneOtro(a: App) = !a.paquete.startsWith("com.presionlab.") && (hay("${a.dibujo}~m-512.webp") || (a.icono() as? AdaptiveIconDrawable)?.monochrome != null)
    fun usaOtro(a: App) = prefs.getBoolean(clave(a), false)
    fun cambia(a: App) { prefs.edit().putBoolean(clave(a), !usaOtro(a)).apply() }
    fun olvida() = listos.evictAll()
    /** Si cambió el paquete propio, se empieza de nuevo. */
    fun revisa(): Boolean { if (paquete == Paquete.version) return false; paquete = Paquete.version; traidos = Paquete.iconos(c); olvida(); return true }

    /** Bitmap de lado × 1.24: el ícono al centro y, alrededor, el sitio de la sombra. */
    fun de(a: App, lado: Int): ImageBitmap {
        val otro = usaOtro(a); val dia = if (a.dibujo == "calendario") LocalDate.now().dayOfMonth else 0
        val k = "${a.id}/$lado/$otro/$dia"
        return listos[k] ?: pinta(a, lado, otro, dia).asImageBitmap().also { listos.put(k, it) }
    }

    /** El ícono de una carpeta: tinta sobre blanco y una pieza azul, como los de PRESIONLAB. */
    fun deFigura(f: String, lado: Int): ImageBitmap = "$f/$lado/carpeta".let { k -> listos[k] ?: conSombra(figura(FIGURAS.getValue(f), lado), lado).also { it.prepareToDraw() }.asImageBitmap().also { listos.put(k, it) } }
    private fun figura(f: Figura, l: Int): Bitmap {
        val g = Bitmap.createBitmap(l, l, Bitmap.Config.ARGB_8888); val x = Canvas(g); val e = l * .66f / 24
        x.drawPaint(Paint().apply { shader = LinearGradient(0f, 0f, 0f, l.toFloat(), Color.WHITE, Color.rgb(232, 235, 242), Shader.TileMode.CLAMP) })
        fun trazo(d: String) = PathParser.createPathFromPathData(d).apply { transform(Matrix().apply { setScale(e, e); postTranslate(l * .17f, l * .17f) }) }
        fun lapiz() = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 2.15f * e; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND }
        for (d in listOf(f.tinta, f.azul)) x.drawPath(trazo(d), lapiz().apply { color = Color.argb(70, 0, 0, 0); maskFilter = BlurMaskFilter(maxOf(1f, l * .014f), BlurMaskFilter.Blur.NORMAL) }.also { x.save(); x.translate(0f, l * .014f) }).also { x.restore() }
        x.drawPath(trazo(f.tinta), lapiz().apply { shader = LinearGradient(0f, l * .2f, 0f, l * .8f, Color.rgb(70, 74, 84), Color.rgb(28, 30, 36), Shader.TileMode.CLAMP) })
        x.drawPath(trazo(f.azul), lapiz().apply { shader = LinearGradient(0f, l * .2f, 0f, l * .8f, Color.rgb(58, 138, 255), Color.rgb(26, 102, 224), Shader.TileMode.CLAMP) })
        return recorta(g, l)
    }

    private fun pinta(a: App, l: Int, otro: Boolean, dia: Int): Bitmap {
        val base = a.dibujo?.let { d -> deCaja(if (otro) "$d~m" else d, l) }?.let { if (dia > 0) conDia(it, dia) else it } ?: a.icono().let { if (otro) modificado(it, l) ?: deLaApp(it, l) else deLaApp(it, l) }
        val b = conSombra(base, l); if (a.dibujo in OSCUROS && !otro) { val m = ceil(l * .12f); Canvas(b).apply { translate(m + .5f, m + .5f); drawPath(curva(l - 1), Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 1f; color = Color.argb(41, 255, 255, 255) }) } }
        return b.also { it.prepareToDraw() }
    }
    private fun conSombra(base: Bitmap, l: Int): Bitmap {
        val m = ceil(l * .12f).toInt(); val b = Bitmap.createBitmap(l + 2 * m, l + 2 * m, Bitmap.Config.ARGB_8888); val x = Canvas(b)
        val s = Paint().apply { maskFilter = BlurMaskFilter(l * .042f, BlurMaskFilter.Blur.NORMAL) }; val d = IntArray(2); val sombra = base.extractAlpha(s, d)
        x.drawBitmap(sombra, (m + d[0]).toFloat(), m + d[1] + l * .025f, Paint().apply { color = Color.BLACK; alpha = 140 })
        x.drawBitmap(base, m.toFloat(), m.toFloat(), null)
        return b
    }

    private fun deCaja(k: String, l: Int): Bitmap? {
        val f = "$k-${if (l > 150) 512 else 192}.webp"; if (!hay(f)) return null
        val g = (if (f in traidos) Paquete.icono(c, f) else c.assets.open("iconos/$f")).use { BitmapFactory.decodeStream(it) }
        return if (g.width == l) g else reduce(g, l)
    }

    /** Achica por mitades y al final con filtro: sin dientes. */
    private fun reduce(g: Bitmap, l: Int): Bitmap { var b = g; while (b.width >= l * 2) b = Bitmap.createScaledBitmap(b, b.width / 2, b.height / 2, true); return Bitmap.createScaledBitmap(b, l, l, true) }

    private fun conDia(b: Bitmap, dia: Int): Bitmap = b.copy(Bitmap.Config.ARGB_8888, true).also {
        val e = it.width / 512f
        Canvas(it).drawText("$dia", 256 * e, 332 * e, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textSize = 190 * e; textAlign = Paint.Align.CENTER; typeface = c.resources.getFont(R.font.display_600) })
    }

    private fun deLaApp(d: Drawable?, l: Int): Bitmap {
        val g = Bitmap.createBitmap(l, l, Bitmap.Config.ARGB_8888); val x = Canvas(g); x.drawColor(Color.WHITE)
        when (d) {
            null -> {}
            is AdaptiveIconDrawable -> { val s = (l * .25f).roundToInt(); for (q in listOf(d.background, d.foreground)) q?.let { it.setBounds(-s, -s, l + s, l + s); it.draw(x) } }
            else -> d.toBitmap(l).let { b -> if (Color.alpha(b.getPixel(l / 30, l / 2)) > 250 && Color.alpha(b.getPixel(l / 2, l / 30)) > 250) { x.drawColor(b.getPixel(l / 30, l / 2)); x.drawBitmap(b, 0f, 0f, null) } else { val s = l * .1f; x.drawBitmap(b, null, RectF(s, s, l - s, l - s), Paint(Paint.FILTER_BITMAP_FLAG)) } }
        }
        return recorta(parejo(g, l), l)
    }
    private fun Drawable.toBitmap(l: Int) = Bitmap.createBitmap(l, l, Bitmap.Config.ARGB_8888).also { setBounds(0, 0, l, l); draw(Canvas(it)) }

    /** Los de fondo blanco: el dibujo siempre del mismo tamaño y el blanco con caída suave, como los de PRESIONLAB. */
    private fun parejo(g: Bitmap, l: Int): Bitmap {
        val p = IntArray(l * l); g.getPixels(p, 0, l, 0, 0, l, l); fun blanco(q: Int) = minOf(Color.red(q), Color.green(q), Color.blue(q)) > 243
        if (listOf(l / 8, l - l / 8).any { a -> listOf(l / 8, l - l / 8).any { b -> !blanco(p[a * l + b]) } }) return g
        var x0 = l; var x1 = -1; var y0 = l; var y1 = -1
        for (y in 0 until l) for (x in 0 until l) if (!blanco(p[y * l + x])) { if (x < x0) x0 = x; if (x > x1) x1 = x; if (y < y0) y0 = y; if (y > y1) y1 = y }
        if (x1 <= x0 || y1 <= y0) return g
        val w = x1 - x0 + 1; val h = y1 - y0 + 1; val e = l * (if (w > h * 1.6f) .78f else .68f) / maxOf(w, h); if (e > 2.2f) return g
        val r = Bitmap.createBitmap(l, l, Bitmap.Config.ARGB_8888); val c = Canvas(r); c.drawColor(Color.WHITE)
        c.drawBitmap(g, Rect(x0, y0, x1 + 1, y1 + 1), RectF((l - w * e) / 2, (l - h * e) / 2, (l + w * e) / 2, (l + h * e) / 2), Paint(Paint.FILTER_BITMAP_FLAG))
        c.drawRect(0f, 0f, l.toFloat(), l.toFloat(), Paint().apply { shader = LinearGradient(0f, 0f, 0f, l.toFloat(), Color.WHITE, Color.rgb(238, 240, 245), Shader.TileMode.CLAMP); xfermode = PorterDuffXfermode(PorterDuff.Mode.MULTIPLY) })
        return r
    }

    /** La otra versión: la figura de un solo tono que trae la app, en blanco con relieve, sobre el color de la app. */
    private fun modificado(d: Drawable?, l: Int): Bitmap? {
        val figura = (d as? AdaptiveIconDrawable)?.monochrome?.mutate() ?: return null; val s = (l * .25f).roundToInt()
        val m = Bitmap.createBitmap(l, l, Bitmap.Config.ARGB_8888); figura.setTint(Color.WHITE); figura.setBounds(-s, -s, l + s, l + s); figura.draw(Canvas(m))
        val cuenta = HashMap<Int, IntArray>(); val chico = deLaApp(d, 48); val p = IntArray(48 * 48); chico.getPixels(p, 0, 48, 0, 0, 48, 48)
        for (q in p) { val a = maxOf(Color.red(q), Color.green(q), Color.blue(q)) - minOf(Color.red(q), Color.green(q), Color.blue(q)); if (Color.alpha(q) > 250 && a > 90) cuenta.getOrPut((Color.red(q) shr 5 shl 10) or (Color.green(q) shr 5 shl 5) or (Color.blue(q) shr 5)) { IntArray(4) }.let { it[0]++; it[1] += Color.red(q); it[2] += Color.green(q); it[3] += Color.blue(q) } }
        val c = cuenta.values.maxByOrNull { it[0] }?.takeIf { it[0] > 40 }?.let { Color.rgb(it[1] / it[0], it[2] / it[0], it[3] / it[0]) } ?: Color.rgb(44, 47, 56)
        fun por(f: Float) = Color.rgb((Color.red(c) * f).toInt(), (Color.green(c) * f).toInt(), (Color.blue(c) * f).toInt())
        fun claro(v: Int) = v + ((255 - v) * .16f).toInt()
        val g = Bitmap.createBitmap(l, l, Bitmap.Config.ARGB_8888); val x = Canvas(g)
        x.drawPaint(Paint().apply { shader = LinearGradient(0f, 0f, 0f, l.toFloat(), Color.rgb(claro(Color.red(c)), claro(Color.green(c)), claro(Color.blue(c))), por(.8f), Shader.TileMode.CLAMP) })
        for ((baja, borra, fuerza) in listOf(Triple(.023f, .03f, 87), Triple(.009f, .01f, 56))) { val o = IntArray(2); val a = m.extractAlpha(Paint().apply { maskFilter = BlurMaskFilter(maxOf(1f, l * borra), BlurMaskFilter.Blur.NORMAL) }, o); x.drawBitmap(a, o[0].toFloat(), o[1] + l * baja, Paint().apply { color = Color.BLACK; alpha = fuerza }) }
        x.drawBitmap(m, 0f, 0f, null); return recorta(g, l)
    }
    private fun recorta(g: Bitmap, l: Int): Bitmap {
        val r = Bitmap.createBitmap(l, l, Bitmap.Config.ARGB_8888)
        Canvas(r).drawPath(curva(l), Paint(Paint.ANTI_ALIAS_FLAG).apply { shader = BitmapShader(g, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP) })
        return r
    }

    private fun curva(l: Int) = curvas.getOrPut(l) { Path().apply { val r = l / 2.0; for (i in 0 until 720) { val t = i * Math.PI / 360; val x = (r + r * sign(cos(t)) * abs(cos(t)).pow(.4)).toFloat(); val y = (r + r * sign(sin(t)) * abs(sin(t)).pow(.4)).toFloat(); if (i == 0) moveTo(x, y) else lineTo(x, y) }; close() } }
}
