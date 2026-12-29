package com.presionlab.bosque

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.os.Build
import android.os.Process
import android.provider.Settings
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import io.github.muntashirakon.adb.AbsAdbConnectionManager
import org.bouncycastle.asn1.x500.X500Name
import org.bouncycastle.cert.jcajce.JcaX509CertificateConverter
import org.bouncycastle.cert.jcajce.JcaX509v3CertificateBuilder
import org.bouncycastle.operator.jcajce.JcaContentSignerBuilder
import java.io.File
import java.math.BigInteger
import java.net.InetAddress
import java.net.ServerSocket
import java.security.KeyFactory
import java.security.KeyPairGenerator
import java.security.PrivateKey
import java.security.cert.Certificate
import java.security.cert.CertificateFactory
import java.security.spec.PKCS8EncodedKeySpec
import java.util.Date
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

/** La llave con que este teléfono se reconoce a sí mismo. Se crea aquí y nunca sale de aquí (tampoco en la copia de Google). */
class Puente private constructor(c: Context) : AbsAdbConnectionManager() {
    private val llave: PrivateKey; private val papel: Certificate
    init {
        setApi(Build.VERSION.SDK_INT); setTimeout(15, TimeUnit.SECONDS)
        val d = File(c.filesDir, "adb").apply { mkdirs() }; val k = File(d, "llave"); val p = File(d, "papel")
        if (!k.exists() || !p.exists()) {
            val par = KeyPairGenerator.getInstance("RSA").apply { initialize(2048) }.generateKeyPair(); val n = X500Name("CN=Bosque"); val hoy = System.currentTimeMillis()
            val x = JcaX509CertificateConverter().getCertificate(JcaX509v3CertificateBuilder(n, BigInteger.valueOf(hoy), Date(hoy - 86_400_000), Date(hoy + 30L * 365 * 86_400_000), n, par.public).build(JcaContentSignerBuilder("SHA256withRSA").build(par.private)))
            k.writeBytes(par.private.encoded); p.writeBytes(x.encoded)
        }
        llave = KeyFactory.getInstance("RSA").generatePrivate(PKCS8EncodedKeySpec(k.readBytes())); papel = p.inputStream().use { CertificateFactory.getInstance("X.509").generateCertificate(it) }
    }
    override fun getPrivateKey() = llave
    override fun getCertificate() = papel
    override fun getDeviceName() = "Bosque"
    companion object { @Volatile private var uno: Puente? = null; fun de(c: Context) = uno ?: synchronized(this) { uno ?: Puente(c.applicationContext).also { uno = it } } }
}

/** Deja el teléfono como debe estar, desde el propio teléfono. */
object Arreglo {
    var dice by mutableStateOf(""); private set
    var trabaja by mutableStateOf(false); private set
    var vuelta by mutableStateOf(0); private set
    const val CODIGO = "_adb-tls-pairing._tcp"; private const val ENTRADA = "_adb-tls-connect._tcp"

    fun emparejado(c: Context) = c.getSharedPreferences("estado", Context.MODE_PRIVATE).getBoolean("emparejado", false)

    /** Busca el puerto que anuncia ESTE teléfono (otro en la misma red también puede anunciarse). */
    fun busca(c: Context, tipo: String, alVer: (Int) -> Unit): () -> Unit {
        val n = c.getSystemService(NsdManager::class.java)
        val oye = object : NsdManager.DiscoveryListener {
            override fun onServiceFound(s: NsdServiceInfo) { runCatching { n.registerServiceInfoCallback(s, { it.run() }, object : NsdManager.ServiceInfoCallback {
                override fun onServiceUpdated(i: NsdServiceInfo) { if (i.port > 0 && mio(i.port)) alVer(i.port) }
                override fun onServiceLost() {}; override fun onServiceInfoCallbackRegistrationFailed(e: Int) {}; override fun onServiceInfoCallbackUnregistered() {} }) } }
            override fun onServiceLost(s: NsdServiceInfo) {}; override fun onDiscoveryStarted(t: String) {}; override fun onDiscoveryStopped(t: String) {}
            override fun onStartDiscoveryFailed(t: String, e: Int) {}; override fun onStopDiscoveryFailed(t: String, e: Int) {}
        }
        runCatching { n.discoverServices(tipo, NsdManager.PROTOCOL_DNS_SD, oye) }
        return { runCatching { n.stopServiceDiscovery(oye) } }
    }
    private fun mio(p: Int) = runCatching { ServerSocket(p, 1, InetAddress.getByName("0.0.0.0")).close(); false }.getOrDefault(true)

    fun empareja(c: Context, puerto: Int, codigo: String): Boolean {
        dice = "Emparejando…"; trabaja = true
        val r = runCatching { Puente.de(c).pair("127.0.0.1", puerto, codigo) }
        if (r.getOrDefault(false)) { c.getSharedPreferences("estado", Context.MODE_PRIVATE).edit().putBoolean("emparejado", true).apply(); return true }
        android.util.Log.w("Bosque", "emparejar", r.exceptionOrNull()); dice = "Ese código no sirvió. Pide uno nuevo y escríbelo otra vez."; trabaja = false; return false
    }

    /** Con el teléfono ya emparejado: enciende la depuración inalámbrica un momento, arregla todo y la apaga. */
    fun corre(c: Context): Boolean {
        dice = "Arreglando…"; trabaja = true
        val r = runCatching {
            if (Reloj.puede(c)) { Settings.Global.putInt(c.contentResolver, "adb_enabled", 1); Settings.Global.putInt(c.contentResolver, "adb_wifi_enabled", 1) }
            val puerto = AtomicInteger(); val ya = CountDownLatch(1); val para = busca(c, ENTRADA) { if (puerto.compareAndSet(0, it)) ya.countDown() }
            ya.await(20, TimeUnit.SECONDS); para(); check(puerto.get() > 0) { "Conéctate a una red Wi-Fi y prueba otra vez." }
            val m = Puente.de(c); check(m.connect("127.0.0.1", puerto.get())) { "El teléfono no aceptó la conexión." }
            val s = m.openStream("shell:CLASSPATH='${c.packageCodePath}' app_process /system/bin ${Poner::class.java.name} ${Process.myUid() / 100_000}").use { f -> f.openInputStream().bufferedReader().useLines { l -> buildList { for (x in l) { add(x); if (x == "fin") break } } } }
            android.util.Log.i("Bosque", s.joinToString(" · ")); runCatching { m.disconnect() }
            s.firstOrNull { it.startsWith("doble ") }?.substringAfter(' ')?.toIntOrNull()?.let { Reloj.recuerdaDoble(c, it) }
            check(s.any { it == "ok permiso" }) { "Android no dio el permiso." }
        }
        completa(c)
        dice = r.exceptionOrNull()?.let { android.util.Log.w("Bosque", "arreglo", it); it.message?.takeIf { m -> m.endsWith(".") } ?: "No se pudo terminar. Prueba otra vez." } ?: if (Estado(c).todo) "Todo quedó listo." else "Casi todo quedó listo. Lo que falta está sin marcar."
        trabaja = false; vuelta++; return r.isSuccess
    }

    /** Lo que Bosque puede hacer solo cuando ya tiene los permisos. */
    fun completa(c: Context) {
        for (i in 0 until 10) { if (Reloj.nuestro(c)) break; Thread.sleep(200) }
        Reloj.cuida(c); if (!Sonidos.puestos(c)) Sonidos.pon(c); if (!Paquete.fondoPuesto(c)) Paquete.ponFondo(c)
        if (Reloj.puede(c)) runCatching { Settings.Global.putInt(c.contentResolver, "adb_wifi_enabled", 0) }
        vuelta++
    }
}
