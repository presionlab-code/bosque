package com.presionlab.bosque

import android.Manifest
import android.app.WallpaperManager
import android.app.role.RoleManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import kotlin.concurrent.thread

/** Cómo está cada cosa en este teléfono. */
class Estado(c: Context) {
    val inicio = c.getSystemService(RoleManager::class.java).isRoleHeld(RoleManager.ROLE_HOME)
    val bloqueo = Reloj.nuestro(c); val reloj = Reloj.escondido(c)
    val avisos = c.getSystemService(android.app.NotificationManager::class.java).isNotificationListenerAccessGranted(ComponentName(c, Avisos::class.java))
    val sonidos = Sonidos.puestos(c); val fondo = Paquete.fondoPuesto(c); val permiso = Reloj.puede(c)
    val desarrollo = Settings.Global.getInt(c.contentResolver, "development_settings_enabled", 0) == 1
    val todo get() = inicio && bloqueo && reloj && avisos && sonidos && fondo
}

class Preparar : ComponentActivity() {
    private var mira by mutableIntStateOf(0)
    private lateinit var nueva: Actualizar
    private var solo by mutableStateOf(false)
    // Si ya estaba abierta, Android la reusa: hay que mirar otra vez qué le pidieron
    override fun onNewIntent(i: Intent) { super.onNewIntent(i); setIntent(i); solo = i.getBooleanExtra("actualizar", false) }
    override fun onCreate(b: Bundle?) { super.onCreate(b); enableEdgeToEdge(androidx.activity.SystemBarStyle.dark(0), androidx.activity.SystemBarStyle.dark(0)); nueva = Actualizar(this); solo = intent.getBooleanExtra("actualizar", false); setContent { Lienzo { if (solo) SoloNueva() else Todo() } } }
    override fun onResume() { super.onResume(); mira++ }
    override fun onDestroy() { nueva.soltar(); super.onDestroy() }
    private fun ve(i: Intent) { runCatching { startActivity(i) } }

    @Composable private fun Todo() {
        val e = remember(mira, Arreglo.vuelta) { Estado(this) }
        val avisar = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { if (it) { Emparejar.empieza(this); ve(Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS)) } }
        val rol = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { mira++ }
        var trajo by remember { mutableStateOf("") }
        val abre = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { u -> if (u != null) { trajo = "Trayendo…"; thread { val n = Paquete.trae(applicationContext, u); runOnUiThread { trajo = if (n > 0) "Listo: $n piezas." else "Ese archivo no es un paquete de Bosque."; mira++ } } } }
        LaunchedEffect(mira) { nueva.seguir() }
        Column(Modifier.fillMaxSize().statusBarsPadding().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(start = 28.dp, end = 28.dp, top = 28.dp, bottom = 40.dp)) {
            T(if (e.todo) "Tu teléfono está listo" else "Vamos a dejarlo listo", 34f, Crema, peso = 700, f = Titulo, alto = 1.1f, junto = -.02f)
            Spacer(Modifier.height(22.dp))
            Punto("Bosque es tu inicio", e.inicio) { rol.launch(getSystemService(RoleManager::class.java).createRequestRoleIntent(RoleManager.ROLE_HOME)) }
            Punto("Pantalla de bloqueo", e.bloqueo) { ve(Intent(WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER).putExtra(WallpaperManager.EXTRA_LIVE_WALLPAPER_COMPONENT, ComponentName(this@Preparar, Bloqueo::class.java))) }
            Punto("El reloj de Android no se encima", e.reloj, null)
            Punto("Avisos: siluetas en el bloqueo y arriba en el inicio", e.avisos) { ve(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) }
            Punto("Sonidos: Rocío y Bosque", e.sonidos) { if (Sonidos.puede(this@Preparar)) thread { Sonidos.pon(applicationContext); runOnUiThread { mira++ } } else ve(Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, android.net.Uri.parse("package:$packageName"))) }
            Punto("El mismo paisaje al cambiar de aplicación", e.fondo) { thread { Paquete.ponFondo(applicationContext); runOnUiThread { mira++ } } }
            if (Arreglo.dice.isNotEmpty() && (Arreglo.trabaja || !e.todo)) T(Arreglo.dice, 16f, Crema, Modifier.padding(top = 16.dp))
            if (!e.todo && !Arreglo.trabaja) {
                if (Arreglo.emparejado(this@Preparar) || (e.permiso && e.bloqueo && e.inicio && e.avisos)) Boton("Arreglar todo", true) { thread { if (e.permiso && e.bloqueo && e.inicio && e.avisos) Arreglo.completa(applicationContext) else Arreglo.corre(applicationContext) } }
                if (!Arreglo.emparejado(this@Preparar)) Caja {
                    T("Que Bosque lo haga todo", 21f, Crema, peso = 700, f = Titulo, alto = 1.25f)
                    T("Se hace una sola vez en cada teléfono, sin computadora. Necesitas estar en Wi-Fi.", 15f, Tenue, Modifier.padding(top = 6.dp))
                    Paso1(1, "Busca «Depuración inalámbrica», entra y enciéndela. Si pregunta por la red, marca «Permitir siempre»."); Paso1(2, "Toca «Vincular dispositivo con código de vinculación»."); Paso1(3, "Baja los avisos y escribe allí los seis números. No cierres el código.")
                    Boton("Empezar", true) { if (checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == android.content.pm.PackageManager.PERMISSION_GRANTED) { Emparejar.empieza(this@Preparar); ve(Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS)) } else avisar.launch(Manifest.permission.POST_NOTIFICATIONS) }
                    // Android 17 no le dice a una app si ese menú está encendido (contesta 0): se ofrece la ayuda sin cerrar el paso
                    if (!e.desarrollo) { T("¿No te abre ese menú? Toca siete veces «Número de compilación», al final de Información del teléfono, y vuelve aquí.", 15f, Tenue, Modifier.padding(top = 18.dp)); Boton("Abrir Información del teléfono", false) { ve(Intent(Settings.ACTION_DEVICE_INFO_SETTINGS)) } }
                }
            }
            Titulito("Tu paquete")
            T("Un archivo .zip con tu propio paisaje y tus íconos. Se queda en este teléfono.", 15f, Tenue)
            if (trajo.isNotEmpty()) T(trajo, 15f, Crema, Modifier.padding(top = 8.dp))
            Boton(if (Paquete.puesto(this@Preparar)) "Cambiar el paquete" else "Traer un paquete", false) { abre.launch(arrayOf("application/zip", "application/x-zip-compressed", "application/octet-stream")) }
            if (Paquete.puesto(this@Preparar)) Boton("Volver al paisaje de Bosque", false) { thread { Paquete.quita(applicationContext); runOnUiThread { trajo = ""; mira++ } } }
            Titulito("Actualizar")
            Nueva()
        }
    }
    @Composable private fun Nueva() { val rumbo = rememberCoroutineScope()
        T("Tienes Bosque ${BuildConfig.VERSION_NAME}", 15f, Tenue)
        when (val p = nueva.paso) {
            Paso.Nada -> Boton("Buscar una versión nueva", false) { rumbo.launch { nueva.buscar() } }
            Paso.Buscando -> T("Buscando…", 16f, Crema, Modifier.padding(top = 14.dp))
            Paso.AlDia -> { T("Es la más nueva.", 16f, Crema, Modifier.padding(top = 10.dp)); Boton("Buscar otra vez", false) { rumbo.launch { nueva.buscar() } } }
            is Paso.Hay -> { T("Hay una nueva: ${p.version}", 19f, Crema, Modifier.padding(top = 12.dp), 600, Titulo); if (p.notas.isNotEmpty()) T(p.notas, 15f, Tenue, Modifier.padding(top = 4.dp)); Boton("Actualizar ahora", true) { rumbo.launch { nueva.instalar(p) } } }
            is Paso.FaltaPermiso -> { T("Android te pide permitir que Bosque instale su actualización. Es una sola vez.", 15f, Crema, Modifier.padding(top = 10.dp)); Boton("Dar el permiso", true) { ve(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, android.net.Uri.parse("package:$packageName"))) } }
            is Paso.Bajando -> { T("Bajando… ${(p.parte * 100).toInt()} %", 16f, Crema, Modifier.padding(top = 14.dp)); Box(Modifier.padding(top = 10.dp).fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)).background(Borde)) { Box(Modifier.fillMaxWidth(p.parte).fillMaxHeight().background(Crema)) } }
            Paso.Instalando -> T("Instalando…", 16f, Crema, Modifier.padding(top = 14.dp))
            is Paso.Fallo -> { T(p.motivo, 16f, Crema, Modifier.padding(top = 10.dp)); Boton("Probar otra vez", false) { rumbo.launch { nueva.olvidar(); nueva.buscar() } } }
        }
    }
    /** Lo que abre «Actualizar Bosque»: solo la versión, y busca de una vez. */
    @Composable private fun SoloNueva() {
        LaunchedEffect(mira) { nueva.seguir() }; LaunchedEffect(Unit) { if (nueva.paso == Paso.Nada || nueva.paso == Paso.AlDia) nueva.buscar() }
        Column(Modifier.fillMaxSize().statusBarsPadding().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(start = 28.dp, end = 28.dp, top = 28.dp, bottom = 40.dp)) {
            T("Actualizar", 34f, Crema, peso = 700, f = Titulo, alto = 1.1f, junto = -.02f); Spacer(Modifier.height(12.dp)); Nueva()
        }
    }
    @Composable private fun Titulito(s: String) = T(s, 23f, Crema, Modifier.padding(top = 38.dp, bottom = 6.dp), 700, Titulo, 1.2f)
    @Composable private fun Punto(s: String, bien: Boolean, hacer: (() -> Unit)? = {}) = Row(Modifier.fillMaxWidth().heightIn(min = 52.dp).then(if (!bien && hacer != null) Modifier.toque { hacer() } else Modifier), Arrangement.spacedBy(14.dp), Alignment.CenterVertically) {
        Box(Modifier.size(26.dp).clip(RoundedCornerShape(8.dp)).then(if (bien) Modifier.background(Crema) else Modifier.border(1.5.dp, Tenue, RoundedCornerShape(8.dp))), Alignment.Center) { if (bien) Trazo("M5.5 12.5l4.300 4.300L18.500 8", Ciruela, 20) }
        T(s, 17f, if (bien) Tenue else Crema, Modifier.weight(1f), alto = 1.3f)
        if (!bien && hacer != null) T("Poner", 16f, Coral, peso = 600)
    }
    @Composable private fun Paso1(n: Int, s: String) = Row(Modifier.padding(top = 14.dp), Arrangement.spacedBy(12.dp)) { T("$n", 16f, Coral, f = Mono); T(s, 16f, Crema) }
    @Composable private fun Caja(f: @Composable ColumnScope.() -> Unit) = Column(Modifier.padding(top = 22.dp).fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Tarjeta).padding(20.dp), content = f)
    @Composable private fun Boton(s: String, fuerte: Boolean, f: () -> Unit) = Box(Modifier.padding(top = 16.dp).fillMaxWidth().height(54.dp).toque { f() }.clip(RoundedCornerShape(14.dp)).then(if (fuerte) Modifier.background(Crema) else Modifier.border(1.dp, Borde, RoundedCornerShape(14.dp))), Alignment.Center) { T(s, 16f, if (fuerte) Ciruela else Crema, peso = 600) }
}
