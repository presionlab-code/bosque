package com.presionlab.bosque

import android.app.WallpaperManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.LauncherApps
import android.net.Uri
import android.os.Bundle
import android.os.Process
import android.os.UserHandle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.*
import androidx.compose.foundation.interaction.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.*
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.*
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.*
import androidx.compose.ui.text.font.*
import androidx.compose.ui.text.input.*
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import androidx.core.view.WindowCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDateTime
import kotlin.math.abs
import kotlin.math.roundToInt

val Titulo = FontFamily(Font(R.font.display_600, FontWeight.W600), Font(R.font.display_700, FontWeight.W700), Font(R.font.display_400, FontWeight.W400))
val Texto = FontFamily(Font(R.font.text_400, FontWeight.W400), Font(R.font.text_600, FontWeight.W600))
val Mono = FontFamily(Font(R.font.mono))
val Suelo = Color(0xFF2F1028); val Ciruela = Color(CIRUELA); val Crema = Color(CREMA); val Tenue = Color(0xFFD9B5BC); val Tarjeta = Color(0xFF421733); val Borde = Color(0xFF6A3355); val Coral = Color(0xFFFF6A45); val Rojo = Color(0xFFD70015)
val LUPA = "M11 4.5a6.5 6.5 0 1 0 0 13a6.5 6.5 0 0 0 0 -13M16 16l4.5 4.5"

/** Todo se mide sobre 412 de ancho: en cualquier teléfono queda igual, y si es más alto, la portada crece. */
@Composable fun Lienzo(contenido: @Composable (alto: Dp) -> Unit) = BoxWithConstraints(Modifier.fillMaxSize().background(Suelo)) {
    val d = Density(constraints.maxWidth / 412f, 1f); val alto = with(d) { LocalWindowInfo.current.containerSize.height.toDp() }
    CompositionLocalProvider(LocalDensity provides d, LocalOverscrollFactory provides null) { contenido(alto) }
}
@Composable fun T(s: String, tam: Float, color: Color, m: Modifier = Modifier, peso: Int = 400, f: FontFamily = Texto, alto: Float = 1.4f, junto: Float = 0f, lineas: Int = Int.MAX_VALUE, centro: Boolean = false) =
    BasicText(s, m, TextStyle(color, tam.sp, FontWeight(peso), fontFamily = f, lineHeight = (tam * alto).sp, letterSpacing = junto.em, textAlign = if (centro) TextAlign.Center else TextAlign.Start, lineHeightStyle = androidx.compose.ui.text.style.LineHeightStyle(androidx.compose.ui.text.style.LineHeightStyle.Alignment.Center, androidx.compose.ui.text.style.LineHeightStyle.Trim.None)), maxLines = lineas, overflow = TextOverflow.Ellipsis)

/** Se hunde un poco al tocar. */
@OptIn(ExperimentalFoundationApi::class)
@Composable fun Modifier.toque(largo: (() -> Unit)? = null, alTocar: () -> Unit): Modifier {
    val i = remember { MutableInteractionSource() }; val ya by i.collectIsPressedAsState(); val e by animateFloatAsState(if (ya) .965f else 1f, spring(stiffness = 900f), label = ""); val v = LocalHapticFeedback.current
    return this.scale(e).combinedClickable(i, null, onLongClick = largo?.let { { v.performHapticFeedback(HapticFeedbackType.LongPress); it() } }, onClick = alTocar)
}

class Inicio : ComponentActivity() {
    private lateinit var iconos: Iconos; private lateinit var apps: Apps
    private var lista by mutableStateOf(listOf<App>()); private var portada by mutableStateOf(listOf<Puesto>())
    private var ahora by mutableStateOf(LocalDateTime.now()); private var vuelve by mutableIntStateOf(0); private var version by mutableIntStateOf(0)
    private var falta by mutableStateOf(false); private var deAmplitud by mutableStateOf(Amplitud.deLaHora(LocalDateTime.now().hour))
    private fun amplitud() = kotlin.concurrent.thread { val d = Amplitud.lee(applicationContext, LocalDateTime.now().hour); runOnUiThread { deAmplitud = d } }
    private var avisos by mutableStateOf(Avisos.hay); private val oyeAvisos: () -> Unit = { avisos = Avisos.hay }
    private var arriba by mutableStateOf<Arriba?>(null); private var giro by mutableIntStateOf(0); private var desde = 0L; private var seVe by mutableStateOf(false)
    /** Cuánto va subida la rueda: 0 quieta, 1 ya es la siguiente, -1 la anterior. */
    private var corre by mutableFloatStateOf(0f); private var frena: kotlinx.coroutines.Job? = null
    private fun regresa(s: kotlinx.coroutines.CoroutineScope) { frena?.cancel(); frena = s.launch { animate(corre, 0f, animationSpec = tween(320, easing = CubicBezierEasing(.2f, .8f, .2f, 1f))) { v, _ -> corre = v }; if (letras < 1f) animate(letras, 1f, animationSpec = tween(((arriba?.turno(lista, avisos, giro, deAmplitud)?.que?.length ?: 0).coerceAtMost(40) * 38).coerceIn(400, 1500), easing = LinearEasing)) { v, _ -> letras = v } } }
    /** El nombre entra con el ícono; cuando llega a su sitio, lo que dice se escribe letra a letra. 1 = todo escrito. */
    private var letras by mutableFloatStateOf(1f)
    private fun pasa(s: kotlinx.coroutines.CoroutineScope, d: Int) { val n = arriba?.turnos(lista)?.size ?: 0; if (n > 0) { giro = (giro.mod(n) + d).mod(n); corre -= d; letras = 0f; regresa(s) }; desde = System.currentTimeMillis() }
    /** Lo que falta por escribir ya ocupa su lugar, invisible: nada se mueve mientras escribe. */
    @Composable private fun Escrito(s: String, r: Int) {
        var hoja by remember { mutableStateOf<androidx.compose.ui.text.TextLayoutResult?>(null) }
        val n by remember(s, r) { derivedStateOf { val v = if (r != 0) 0f else minOf(letras, (1 - abs(corre) * 2).coerceAtLeast(0f)); val cabe = hoja?.takeIf { it.layoutInput.text.text == s }?.getLineEnd(0, true) ?: s.length
            if (v >= 1f) s.length else Math.round(v * minOf(cabe, s.length)).let { if (it in 1 until s.length && s[it].isLowSurrogate()) it + 1 else it } } }
        BasicText(buildAnnotatedString { append(s); addStyle(SpanStyle(Color.Transparent), n, s.length) }, Modifier.graphicsLayer { translationY = -(r - corre) * 72.dp.toPx() }.drawWithContent { drawContent(); val h = hoja
            if (r == 0 && n < s.length && h != null && n <= h.layoutInput.text.length) { val c = h.getCursorRect(n); drawRect(Rojo, androidx.compose.ui.geometry.Offset(c.left, c.top + c.height * .14f), androidx.compose.ui.geometry.Size(2.dp.toPx(), c.height * .72f)) } },
            TextStyle(Color(0xFF5D3546), 15.sp, fontFamily = Texto, lineHeight = 21.sp), onTextLayout = { hoja = it }, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
    /** La de ahora en el centro, la anterior arriba y la siguiente abajo. */
    @Composable private fun Rueda(de: Int, alto: Int, m: Modifier, cara: @Composable (Int) -> Unit) = Box(m) { for (r in if (de > 1) -1..1 else 0..0) Box((if (r == 0) Modifier else Modifier.clearAndSetSemantics { }).fillMaxSize().graphicsLayer { val y = r - corre; translationY = y * alto.dp.toPx(); alpha = if (abs(y) > .98f) 0f else 1f }) { cara(r) } }
    private fun cambia(a: Arriba) { a.guarda(this); arriba = a; desde = System.currentTimeMillis() }
    private val reloj = object : BroadcastReceiver() { override fun onReceive(c: Context, i: Intent) { ahora = LocalDateTime.now(); amplitud() } }
    private val cambios = object : LauncherApps.Callback() {
        override fun onPackageRemoved(p: String, u: UserHandle) = carga(); override fun onPackageAdded(p: String, u: UserHandle) = carga(); override fun onPackageChanged(p: String, u: UserHandle) { iconos.olvida(); carga() }
        override fun onPackagesAvailable(p: Array<String>, u: UserHandle, r: Boolean) = carga(); override fun onPackagesUnavailable(p: Array<String>, u: UserHandle, r: Boolean) = carga()
    }
    private fun carga() { val t = apps.todas(); lista = t; portada = apps.portada(t); arriba = Arriba.lee(this, t); version++ }

    override fun onCreate(b: Bundle?) {
        super.onCreate(b); enableEdgeToEdge(); window.isNavigationBarContrastEnforced = false
        iconos = Iconos(applicationContext); apps = Apps(applicationContext, iconos); carga(); apps.la.registerCallback(cambios)
        setContent { Lienzo { Pantalla(it) } }
    }
    override fun onStart() { super.onStart(); seVe = true; Avisos.oyentes += oyeAvisos; avisos = Avisos.hay; ahora = LocalDateTime.now(); registerReceiver(reloj, IntentFilter(Intent.ACTION_TIME_TICK).apply { addAction(Intent.ACTION_TIME_CHANGED); addAction(Intent.ACTION_TIMEZONE_CHANGED) }) }
    override fun onStop() { seVe = false; Avisos.oyentes -= oyeAvisos; unregisterReceiver(reloj); super.onStop(); vuelve++ }
    override fun onResume() { super.onResume(); falta = !Reloj.nuestro(this); if (iconos.revisa()) carga(); amplitud(); lifecycleScopeLanza { Reloj.cuida(applicationContext) } }
    override fun onNewIntent(i: Intent) { super.onNewIntent(i); vuelve++ }
    override fun onDestroy() { apps.la.unregisterCallback(cambios); super.onDestroy() }
    private fun lifecycleScopeLanza(f: () -> Unit) { kotlin.concurrent.thread { f() } }
    private var menu by mutableStateOf<Menu?>(null)
    /** Bosque también sale en la lista: como ya está abierta, lo que se abre es su menú. */
    private fun abre(a: App) { if (a.paquete == packageName) menu = Menu.General else if (!apps.abre(a)) Toast.makeText(this, "No se pudo abrir ${a.nombre}", Toast.LENGTH_SHORT).show() }

    @Composable private fun Ic(a: Puesto, lado: Int, m: Modifier = Modifier) {
        val px = with(LocalDensity.current) { lado.dp.roundToPx() }; val v = version; val que = if (a is Carpeta) a.figura else a.id
        val b by produceState(remember(que, px, v) { null as ImageBitmap? }, que, px, v) { value = withContext(Dispatchers.Default) { when (a) { is App -> iconos.de(a, px); is Carpeta -> iconos.deFigura(a.figura, px) } } }
        Box(m.size(with(LocalDensity.current) { px.toDp() }).drawBehind { b?.let { val s = (it.width - px) / 2; drawImage(it, IntOffset.Zero, IntSize(it.width, it.height), IntOffset(-s, -s), IntSize(it.width, it.height), filterQuality = FilterQuality.None) } })
    }

    @OptIn(ExperimentalFoundationApi::class)
    @Composable private fun Pantalla(alto: Dp) {
        val lz = rememberLazyListState(); val d = LocalDensity.current; val rumbo = rememberCoroutineScope(); val foco = LocalFocusManager.current; val vibra = LocalHapticFeedback.current
        var busca by remember { mutableStateOf(TextFieldValue("")) }; val q = llano(busca.text)
        val altoPortada = alto - 42.dp; val abajo = with(d) { (altoPortada - 40.dp).toPx() }; val altoPx = with(d) { alto.toPx() }
        val iman = remember(abajo) { Iman(lz, abajo) }
        val corrido by remember { derivedStateOf { if (lz.firstVisibleItemIndex == 0) lz.firstVisibleItemScrollOffset.toFloat() else altoPx } }
        val lejos by remember { derivedStateOf { corrido > altoPx * .62f } }
        // Volver al inicio: todo como al principio
        LaunchedEffect(vuelve) { busca = TextFieldValue(""); menu = null; foco.clearFocus(); if (vuelve > 0) lz.scrollToItem(0) }
        BackHandler { when { menu != null -> menu = null; q.isNotEmpty() -> { busca = TextFieldValue(""); foco.clearFocus() }; else -> { foco.clearFocus(); rumbo.launch { iman.a(0f) } } } }
        val claro = !lejos && q.isEmpty() && corrido < altoPx * .55f; val vista = LocalView.current
        LaunchedEffect(claro) { WindowCompat.getInsetsController(window, vista).isAppearanceLightStatusBars = claro }

        val filas = remember(lista) { buildList { var l = ' '; lista.forEach { if (it.letra != l) { l = it.letra; add(l) }; add(it) } } }
        val letras = remember(filas) { filas.withIndex().filter { it.value is Char }.map { (it.value as Char) to it.index + 1 } }
        // Tirar hacia abajo desde la portada: los avisos de Android
        val tira = remember { object : NestedScrollConnection {
            var va = 0f; var ya = false
            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset { if (source == NestedScrollSource.UserInput && available.y > 0) { va += available.y; if (!ya && va > 60 * d.density) { ya = true; bajaAvisos() } }; return Offset.Zero }
            override suspend fun onPreFling(available: Velocity): Velocity { va = 0f; ya = false; return Velocity.Zero }
        } }

        val paisaje = remember(version) { Paquete.foto(this@Inicio, false).asImageBitmap() }
        Image(paisaje, null, Modifier.fillMaxWidth().height(alto).graphicsLayer { translationY = -corrido; alpha = if (q.isEmpty()) 1f else 0f }, contentScale = ContentScale.Crop, alignment = Alignment.TopCenter)
        if (q.isEmpty()) LazyColumn(Modifier.fillMaxSize().nestedScroll(tira), lz, PaddingValues(bottom = 128.dp), flingBehavior = iman) {
            item("portada", "portada") { Portada(altoPortada, { rumbo.launch { iman.a(abajo) } }) { menu = it } }
            items(filas.size, { i -> filas[i].let { if (it is App) it.id else "letra$it" } }, { if (filas[it] is App) "app" else "letra" }) { i ->
                when (val f = filas[i]) { is App -> Fila(f) { menu = Menu.De(f) }; else -> T("$f", 15f, Coral, Modifier.padding(start = 28.dp, top = if (i == 0) 14.dp else 22.dp, bottom = 8.dp), f = Mono, alto = 1f) }
            }
        } else {
            val r = remember(q, lista) { lista.filter { q in it.llano }.sortedByDescending { it.llano.startsWith(q) || " $q" in it.llano } }
            LazyColumn(Modifier.fillMaxSize().imePadding().padding(bottom = 124.dp), rememberLazyListState(), PaddingValues(top = 70.dp), verticalArrangement = Arrangement.Bottom) {
                items(r, { it.id }) { a -> Fila(a) { menu = Menu.De(a) } }
                if (r.isEmpty()) item { T("No tienes ninguna aplicación con ese nombre.", 16f, Tenue, Modifier.padding(28.dp)) }
            }
        }
        val techo by animateFloatAsState(if (lejos || q.isNotEmpty()) 1f else 0f, tween(200), label = "")
        Box(Modifier.fillMaxWidth().height(76.dp).alpha(techo).background(Brush.verticalGradient(.55f to Suelo, 1f to Suelo.copy(0f))))
        Box(Modifier.fillMaxSize().imePadding()) { Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(128.dp).background(Brush.verticalGradient(0f to Suelo.copy(0f), .34f to Suelo, 1f to Suelo))) }
        // Las letras: el dedo las recorre
        val asoma by animateFloatAsState(if (lejos && q.isEmpty()) 1f else 0f, tween(200), label = ""); var cual by remember { mutableIntStateOf(-1) }
        if (asoma > 0f && letras.isNotEmpty()) Column(Modifier.align2(alto).alpha(asoma).pointerInput(letras, lejos) {
            if (!lejos) return@pointerInput
            awaitEachGesture { val p = awaitFirstDown(); var y = p.position.y; p.consume()
                do { val i = (y / size.height * letras.size).toInt().coerceIn(0, letras.size - 1); if (i != cual) { cual = i; vibra.performHapticFeedback(HapticFeedbackType.SegmentTick); rumbo.launch { lz.scrollToItem(letras[i].second, -48.dp.roundToPx()) } }
                    val e = awaitPointerEvent(); val c = e.changes.first(); y = c.position.y; c.consume() } while (e.changes.any { it.pressed }); cual = -1 }
        }, Arrangement.SpaceBetween, Alignment.CenterHorizontally) { letras.forEachIndexed { i, (l, _) -> T("$l", 11.5f, if (i == cual) Coral else Tenue, Modifier.graphicsLayer { if (i == cual) { translationX = -14.dp.toPx(); scaleX = 1.7f; scaleY = 1.7f } }, f = Mono, alto = 1f) } }

        Box(Modifier.fillMaxSize().imePadding()) {
            val pide = remember { FocusRequester() }; var enfoca by remember { mutableStateOf(false) }
            Row(Modifier.align(Alignment.BottomCenter).padding(start = 28.dp, end = 28.dp, bottom = 36.dp).fillMaxWidth().height(56.dp).clip(RoundedCornerShape(14.dp)).background(Tarjeta).border(if (enfoca) 2.dp else 1.dp, if (enfoca) Crema else Borde, RoundedCornerShape(14.dp)).toque { pide.requestFocus() }.padding(horizontal = 18.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
                Trazo(LUPA, Tenue, 21)
                BasicTextField(busca, { busca = it }, Modifier.weight(1f).focusRequester(pide).onFocusChanged { enfoca = it.isFocused; if (it.isFocused && corrido < abajo) rumbo.launch { iman.a(abajo) } }.semantics { contentDescription = "Buscar una aplicación" }, textStyle = TextStyle(Crema, 16.sp, fontFamily = Texto), singleLine = true, cursorBrush = SolidColor(Coral),
                    keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, imeAction = ImeAction.Go), keyboardActions = KeyboardActions(onGo = { lista.filter { q in it.llano }.sortedByDescending { it.llano.startsWith(q) || " $q" in it.llano }.firstOrNull()?.takeIf { q.isNotEmpty() }?.let(::abre) }),
                    decorationBox = { p -> Box(contentAlignment = Alignment.CenterStart) { if (busca.text.isEmpty()) T("Buscar", 16f, Tenue); p() } })
            }
        }
        menu?.let { Hoja(it, { menu = null }) { n -> menu = n } }
    }

    private fun Modifier.align2(alto: Dp) = this.offset(x = 370.dp, y = 84.dp).width(36.dp).height(alto - 196.dp)

    @Composable private fun Portada(alto: Dp, baja: () -> Unit, menu: (Menu) -> Unit) = Column(Modifier.fillMaxWidth().height(alto).toqueLargo { menu(Menu.General) }.padding(start = 28.dp, end = 28.dp, top = 66.dp, bottom = 78.dp)) {
        BasicText(buildAnnotatedString { append("PRESION"); withStyle(SpanStyle(Rojo)) { append("LAB") } }, Modifier.align(Alignment.CenterHorizontally).padding(start = 5.dp), TextStyle(Color(0xFF77676B), 14.sp, fontFamily = Titulo, letterSpacing = .4.em, lineHeight = 14.sp))
        // Arriba van pasando las escogidas que tengan algo; si no hay ninguna, el bloque se va y la hora en palabras se queda
        val alcance = rememberCoroutineScope(); val q = arriba?.turno(lista, avisos, giro, deAmplitud); val cuantas = q?.de ?: 0
        LaunchedEffect(seVe, cuantas, arriba?.periodo) { val p = arriba?.periodo ?: return@LaunchedEffect; if (desde == 0L) desde = System.currentTimeMillis()
            while (seVe && cuantas > 1) { val falta = desde + p - System.currentTimeMillis(); if (falta <= 0) pasa(alcance, 1) else kotlinx.coroutines.delay(falta.coerceAtMost(60_000)) } }
        Spacer(Modifier.height(26.dp))
        if (falta) Row(Modifier.fillMaxWidth().height(56.dp).clip(RoundedCornerShape(14.dp)).background(Ciruela.copy(.1f)).toque { startActivity(Intent(this@Inicio, Preparar::class.java)) }.padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) { Column { T("La pantalla de bloqueo no está puesta", 15f, Ciruela, peso = 600, alto = 1.3f); T("Toca para dejarla lista", 13.5f, Color(0xFF5D3546), alto = 1.3f) } }
        // Se desliza en toda la zona, de la aplicación al botón; solo suben ella y las letras del botón: lo demás se queda quieto
        Column(Modifier.fillMaxWidth().pointerInput(cuantas) { if (cuantas > 1) { val alto = 84.dp.toPx(); val mide = androidx.compose.ui.input.pointer.util.VelocityTracker()
            detectVerticalDragGestures({ frena?.cancel(); corre = 0f; mide.resetTracking() }, { val v = -mide.calculateVelocity().y / 1.dp.toPx(); val f = corre; if (abs(f) > .4f || (v * f > 0 && abs(v) > 250)) pasa(alcance, if (f > 0) 1 else -1) else regresa(alcance) }, { regresa(alcance) }) { e, y ->
                e.consume(); mide.addPosition(e.uptimeMillis, e.position); desde = System.currentTimeMillis(); corre = (corre - y / alto).coerceIn(-1f, 1f) } } }) {
        if (!falta && q != null) Row(Modifier.fillMaxWidth().toque({ menu(Menu.Arriba) }) { abre(q.app) }, Arrangement.spacedBy(14.dp), Alignment.CenterVertically) {
            Rueda(q.de, 72, Modifier.weight(1f).height(56.dp).drawWithContent { clipRect(-12.dp.toPx(), -6.dp.toPx(), size.width, size.height + 8.dp.toPx()) { this@drawWithContent.drawContent() } }) { r -> val x = if (r == 0) q else arriba?.turno(lista, avisos, giro + r, deAmplitud) ?: q
                Row(Modifier.fillMaxSize(), Arrangement.spacedBy(14.dp), Alignment.CenterVertically) { Ic(x.app, 56)
                    Column(Modifier.weight(1f)) { T(x.app.nombre, 19f, Ciruela, peso = 700, f = Titulo, alto = 1.3f, lineas = 1); Escrito(x.que, r) } } }
            if (q.de in 2..8) Column(verticalArrangement = Arrangement.spacedBy(5.dp)) { val va = (q.cual + Math.round(corre)).mod(q.de); repeat(q.de) { Box(Modifier.size(6.dp).background(Ciruela.copy(if (it == va) 1f else .22f), RoundedCornerShape(3.dp))) } } }
        BasicText(buildAnnotatedString { append(enPalabras(ahora.hour, ahora.minute)); withStyle(SpanStyle(Rojo)) { append(".") } }, Modifier.padding(top = 18.dp, bottom = 12.dp), TextStyle(Ciruela, 42.sp, FontWeight.W700, fontFamily = Titulo, lineHeight = 44.5.sp, letterSpacing = (-.028).em, lineBreak = androidx.compose.ui.text.style.LineBreak.Heading))
        T(fechaLarga(ahora), 16f, Color(0xFF5D3546))
        if (q != null) Rueda(q.de, 54, Modifier.padding(top = 16.dp).fillMaxWidth().height(54.dp).toque { abre(q.app) }.clip(RoundedCornerShape(14.dp)).background(Ciruela)) { r -> val x = if (r == 0) q else arriba?.turno(lista, avisos, giro + r, deAmplitud) ?: q
            Box(Modifier.fillMaxSize(), Alignment.Center) { T(x.boton, 16f, Crema, Modifier.padding(horizontal = 16.dp), peso = 600, lineas = 1) } }
        }
        Spacer(Modifier.weight(1f))
        portada.chunked(4).forEachIndexed { f, g -> Row(Modifier.fillMaxWidth().padding(top = if (f > 0) 22.dp else 0.dp), Arrangement.SpaceBetween) { g.forEachIndexed { i, x -> Ic(x, 64, Modifier.semantics { contentDescription = x.nombre.ifBlank { "Carpeta" } }.toque({ menu(if (x is App) Menu.De(x, f * 4 + i) else Menu.Editar(f * 4 + i)) }) { if (x is App) abre(x) else menu(Menu.Abierta(f * 4 + i)) }) } } }
    }

    @Composable private fun Fila(a: App, largo: () -> Unit) = Row(Modifier.fillMaxWidth().height(62.dp).toque(largo) { abre(a) }.padding(start = 28.dp, end = 62.dp), Arrangement.spacedBy(16.dp), Alignment.CenterVertically) { Ic(a, 46); T(a.nombre, 19f, Crema, peso = 600, f = Titulo, alto = 1.2f, junto = -.01f, lineas = 1) }

    sealed interface Menu { data class De(val a: App, val lugar: Int = -1) : Menu; data class Cambiar(val lugar: Int, val quita: Boolean = false) : Menu; data class Abierta(val lugar: Int) : Menu; data class Editar(val lugar: Int) : Menu; data object General : Menu; data object Arriba : Menu }

    /** La hoja que sube al dejar el dedo. */
    @Composable private fun Hoja(m: Menu, cierra: () -> Unit, ir: (Menu) -> Unit) {
        val sube = remember { Animatable(1f) }; LaunchedEffect(Unit) { sube.animateTo(0f, spring(1f, 420f)) }
        Box(Modifier.fillMaxSize().background(Color.Black.copy(.45f * (1 - sube.value))).pointerInput(Unit) { detectTapGestures { cierra() } })
        Box(Modifier.fillMaxSize().statusBarsPadding().imePadding(), Alignment.BottomCenter) { Column(Modifier.padding(start = 14.dp, end = 14.dp, bottom = 24.dp).graphicsLayer { translationY = (size.height + 24.dp.toPx()) * sube.value }.fillMaxWidth().heightIn(max = 690.dp).clip(RoundedCornerShape(32.dp)).background(Tarjeta).pointerInput(Unit) { detectTapGestures { } }.padding(top = 26.dp, bottom = 24.dp)) {
            @Composable fun Op(s: String, bajo: String? = null, f: () -> Unit) = Column(Modifier.fillMaxWidth().heightIn(min = 56.dp).toque { f() }.padding(horizontal = 28.dp, vertical = 9.dp), Arrangement.Center) { T(s, 18f, Crema, peso = 600, f = Titulo, alto = 1.3f); if (bajo != null) T(bajo, 14f, Tenue, alto = 1.35f) }
            when (m) {
                is Menu.De -> { val a = m.a; var otro by remember { mutableStateOf(iconos.usaOtro(a)) }
                    Row(Modifier.padding(start = 28.dp, end = 28.dp, bottom = 14.dp), Arrangement.spacedBy(16.dp), Alignment.CenterVertically) { Ic(a, 56); T(a.nombre, 22f, Crema, peso = 700, f = Titulo, alto = 1.2f) }
                    remember(a) { atajos(a) }.forEach { s -> Op((s.shortLabel ?: s.longLabel ?: "").toString()) { cierra(); runCatching { apps.la.startShortcut(s, null, null) } } }
                    if (iconos.tieneOtro(a)) Op(if (otro) "Volver al ícono original" else "Usar el ícono modificado") { iconos.cambia(a); otro = !otro; version++ }
                    if (m.lugar >= 0) { Op("Cambiar por otra aplicación") { ir(Menu.Cambiar(m.lugar)) }; Op("Convertir en carpeta") { pon(m.lugar, apps.nueva(a)); ir(Menu.Editar(m.lugar)) } }
                    Op("Información") { cierra(); apps.la.startAppDetailsActivity(a.componente, a.usuario, null, null) }
                    if (a.usuario == Process.myUserHandle() && runCatching { packageManager.getApplicationInfo(a.paquete, 0).flags and android.content.pm.ApplicationInfo.FLAG_SYSTEM == 0 }.getOrDefault(false)) Op("Desinstalar") { cierra(); startActivity(Intent(Intent.ACTION_DELETE, Uri.parse("package:${a.paquete}"))) } }
                is Menu.Cambiar -> { T("¿Cuál va en este lugar?", 22f, Crema, Modifier.padding(start = 28.dp, bottom = 12.dp), 700, Titulo, 1.2f)
                    LazyColumn { if (!m.quita) item { Op("Una carpeta nueva") { pon(m.lugar, apps.nueva(null)); ir(Menu.Editar(m.lugar)) } }; items(lista, { it.id }) { a -> Row(Modifier.fillMaxWidth().height(62.dp).toque { if (m.quita) { apps.quita(portada, m.lugar, a, lista); portada = apps.portada(lista) } else pon(m.lugar, a); cierra() }.padding(horizontal = 28.dp), Arrangement.spacedBy(16.dp), Alignment.CenterVertically) { Ic(a, 46); T(a.nombre, 19f, Crema, peso = 600, f = Titulo, lineas = 1) } } } }
                is Menu.Abierta -> (portada.getOrNull(m.lugar) as? Carpeta)?.let { k -> val van = remember(k, lista) { k.dentro.mapNotNull { i -> lista.firstOrNull { it.id == i } } }
                    Row(Modifier.fillMaxWidth().padding(start = 28.dp, end = 16.dp, bottom = 18.dp), verticalAlignment = Alignment.CenterVertically) { T(k.nombre.ifBlank { FIGURAS.getValue(k.figura).nombre }, 24f, Crema, Modifier.weight(1f), 700, Titulo, 1.2f, lineas = 1); T("Editar", 16f, Coral, Modifier.toque { ir(Menu.Editar(m.lugar)) }.padding(12.dp), 600) }
                    if (van.isEmpty()) T("Está vacía. Toca Editar y marca las aplicaciones que van aquí.", 16f, Tenue, Modifier.padding(horizontal = 28.dp, vertical = 8.dp))
                    Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 16.dp), Arrangement.spacedBy(20.dp)) { van.chunked(4).forEach { g -> Row(Modifier.fillMaxWidth().padding(top = 4.dp)) {
                        g.forEach { a -> Column(Modifier.weight(1f).toque({ ir(Menu.De(a)) }) { cierra(); abre(a) }, horizontalAlignment = Alignment.CenterHorizontally) { Ic(a, 64); T(a.nombre, 13f, Crema, Modifier.padding(top = 9.dp, start = 4.dp, end = 4.dp), alto = 1.25f, lineas = 1, centro = true) } }
                        repeat(4 - g.size) { Spacer(Modifier.weight(1f)) } } } } }
                is Menu.Editar -> (portada.getOrNull(m.lugar) as? Carpeta)?.let { k ->
                    var nombre by remember(k.id) { mutableStateOf(k.nombre) }; val orden = remember(k.id, lista) { lista.sortedBy { it.id !in k.dentro } }; val foco = LocalFocusManager.current
                    Row(Modifier.padding(horizontal = 28.dp), Arrangement.spacedBy(14.dp), Alignment.CenterVertically) { Ic(k, 56)
                        BasicTextField(nombre, { nombre = it.take(24); pon(m.lugar, k.copy(nombre = nombre)) }, Modifier.weight(1f).height(52.dp).border(1.dp, Borde, RoundedCornerShape(14.dp)).padding(horizontal = 16.dp).semantics { contentDescription = "Nombre de la carpeta" }, textStyle = TextStyle(Crema, 18.sp, FontWeight.W600, fontFamily = Titulo), singleLine = true, cursorBrush = SolidColor(Coral),
                            keyboardOptions = KeyboardOptions(KeyboardCapitalization.Sentences, imeAction = ImeAction.Done), keyboardActions = KeyboardActions(onDone = { foco.clearFocus() }), decorationBox = { p -> Box(contentAlignment = Alignment.CenterStart) { if (nombre.isEmpty()) T("Nombre", 18f, Tenue); p() } }) }
                    FIGURAS.keys.chunked(6).forEach { g -> Row(Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, top = 14.dp), Arrangement.SpaceBetween) { g.forEach { f -> val si = f == k.figura; val fig = FIGURAS.getValue(f)
                        // El nombre sigue al dibujo mientras no se haya escrito otro
                        Box(Modifier.size(54.dp).border(2.dp, if (si) Coral else Color.Transparent, RoundedCornerShape(17.dp)).semantics { contentDescription = fig.nombre }.toque { if (nombre.isBlank() || FIGURAS.values.any { it.nombre == nombre }) nombre = fig.nombre; pon(m.lugar, k.copy(figura = f, nombre = nombre)) }, Alignment.Center) { Ic(k.copy(figura = f), 44) } } } }
                    T("Qué lleva dentro", 15f, Tenue, Modifier.padding(start = 28.dp, top = 16.dp, bottom = 4.dp))
                    LazyColumn(Modifier.weight(1f, false)) { items(orden, { it.id }) { a -> val si = a.id in k.dentro
                        Row(Modifier.fillMaxWidth().height(58.dp).toque { pon(m.lugar, k.copy(dentro = if (si) k.dentro - a.id else k.dentro + a.id)) }.padding(horizontal = 28.dp), Arrangement.spacedBy(16.dp), Alignment.CenterVertically) { Ic(a, 42); T(a.nombre, 18f, Crema, Modifier.weight(1f), 600, Titulo, lineas = 1)
                            Marca(si) } } }
                    Row(Modifier.fillMaxWidth().padding(start = 28.dp, end = 28.dp, top = 14.dp), Arrangement.spacedBy(12.dp)) {
                        Box(Modifier.weight(1f).height(54.dp).toque { ir(Menu.Cambiar(m.lugar, true)) }.border(1.dp, Borde, RoundedCornerShape(14.dp)), Alignment.Center) { T("Quitar carpeta", 16f, Crema, peso = 600) }
                        Box(Modifier.weight(1f).height(54.dp).toque { if (nombre.isBlank()) pon(m.lugar, k.copy(nombre = FIGURAS.getValue(k.figura).nombre)); cierra() }.clip(RoundedCornerShape(14.dp)).background(Crema), Alignment.Center) { T("Listo", 16f, Ciruela, peso = 600) } } }
                Menu.Arriba -> arriba?.let { v -> val orden = remember(lista) { lista.filter { it.paquete != packageName }.sortedBy { a -> if (a.id in v.apps) 0 else if (avisos.any { it.paquete == a.paquete && it.usuario == a.usuario }) 1 else 2 } }
                    T("Lo que sale arriba", 22f, Crema, Modifier.padding(horizontal = 28.dp), 700, Titulo, 1.2f)
                    T("Van pasando las que marques. Si una no tiene avisos, dice «Estás al día».", 15f, Tenue, Modifier.padding(start = 28.dp, end = 28.dp, top = 4.dp, bottom = 16.dp))
                    Row(Modifier.fillMaxWidth().padding(horizontal = 28.dp), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) { T("Cambia cada", 18f, Crema, Modifier.weight(1f), 600, Titulo)
                        @Composable fun Mas(s: String, que: String, d: Int) = Box(Modifier.size(48.dp).semantics { contentDescription = que }.toque { cambia(v.con(v.cada + d * v.medida.paso)) }.border(1.dp, Borde, RoundedCornerShape(14.dp)), Alignment.Center) { T(s, 22f, Crema, peso = 600) }
                        Mas("−", "Menos", -1); Box(Modifier.width(64.dp).height(48.dp), Alignment.Center) { T("${v.cada}", 22f, Crema, peso = 600, f = Titulo) }; Mas("+", "Más", 1) }
                    Row(Modifier.padding(start = 28.dp, end = 28.dp, top = 12.dp, bottom = 6.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Ciruela).padding(4.dp), Arrangement.spacedBy(4.dp)) { Medida.entries.forEach { u -> val si = u == v.medida; Box(Modifier.weight(1f).height(42.dp).clip(RoundedCornerShape(10.dp)).background(if (si) Crema else Color.Transparent).toque { cambia(v.con(m = u)) }, Alignment.Center) { T(u.nombre, 15f, if (si) Ciruela else Tenue, peso = 600) } } }
                    Row(Modifier.fillMaxWidth().toque { cambia(v.copy(texto = !v.texto)) }.padding(horizontal = 28.dp, vertical = 12.dp), Arrangement.spacedBy(16.dp), Alignment.CenterVertically) { Column(Modifier.weight(1f)) { T("Enseñar lo que dice el aviso", 18f, Crema, peso = 600, f = Titulo, alto = 1.3f); T("Apagado, solo dice cuántos hay", 14f, Tenue, alto = 1.35f) }; Marca(v.texto) }
                    Box(Modifier.fillMaxWidth().height(1.dp).background(Borde))
                    LazyColumn(Modifier.weight(1f, false)) { items(orden, { it.id }) { a -> val si = a.id in v.apps
                        Row(Modifier.fillMaxWidth().height(58.dp).toque { cambia(v.copy(apps = if (si) v.apps - a.id else v.apps + a.id)) }.padding(horizontal = 28.dp), Arrangement.spacedBy(16.dp), Alignment.CenterVertically) { Ic(a, 42); T(a.nombre, 18f, Crema, Modifier.weight(1f), 600, Titulo, lineas = 1); Marca(si) } } }
                    Box(Modifier.padding(start = 28.dp, end = 28.dp, top = 14.dp).fillMaxWidth().height(54.dp).toque { cierra() }.clip(RoundedCornerShape(14.dp)).background(Crema), Alignment.Center) { T("Listo", 16f, Ciruela, peso = 600) } }
                Menu.General -> { Op("Lo que sale arriba", "Cuáles aplicaciones y cada cuánto cambian") { ir(Menu.Arriba) }
                    var tarjetas by remember { mutableStateOf(Reloj.quiereTarjetas(this@Inicio)) }
                    if (Reloj.puede(this@Inicio)) Op("Avisos en el bloqueo", if (tarjetas) "Tarjetas completas. Toca para dejar solo siluetas" else "Solo siluetas. Toca para ver las tarjetas completas") { tarjetas = !tarjetas; val si = tarjetas; lifecycleScopeLanza { Reloj.ponTarjetas(applicationContext, si) } }
                    Op("Dejarlo listo", "Bloqueo, sonidos, fondo y tu paquete") { cierra(); startActivity(Intent(this@Inicio, Preparar::class.java)) }
                    Op("Actualizar Bosque", "Tienes la ${BuildConfig.VERSION_NAME}") { cierra(); startActivity(Intent(this@Inicio, Preparar::class.java).putExtra("actualizar", true)) }
                    Op("Ajustes del teléfono") { cierra(); startActivity(Intent(Settings.ACTION_SETTINGS)) } }
            }
        } }
    }

    @Composable private fun Marca(si: Boolean) = Box(Modifier.size(26.dp).clip(RoundedCornerShape(8.dp)).then(if (si) Modifier.background(Crema) else Modifier.border(1.5.dp, Tenue, RoundedCornerShape(8.dp))), Alignment.Center) { if (si) Trazo("M5.5 12.5l4.300 4.300L18.500 8", Ciruela, 20) }
    private fun pon(lugar: Int, p: Puesto) { apps.pon(portada, lugar, p); portada = apps.portada(lista) }
    private fun atajos(a: App) = runCatching { if (!apps.la.hasShortcutHostPermission()) emptyList() else apps.la.getShortcuts(LauncherApps.ShortcutQuery().setPackage(a.paquete).setActivity(a.componente).setQueryFlags(LauncherApps.ShortcutQuery.FLAG_MATCH_DYNAMIC or LauncherApps.ShortcutQuery.FLAG_MATCH_MANIFEST), a.usuario).orEmpty().filter { it.isEnabled }.sortedBy { it.rank }.take(4) }.getOrDefault(emptyList())
    private fun bajaAvisos() { runCatching { val s = getSystemService("statusbar"); s.javaClass.getMethod("expandNotificationsPanel").invoke(s) } }
}

@Composable private fun Modifier.toqueLargo(f: () -> Unit): Modifier { val v = LocalHapticFeedback.current; return pointerInput(Unit) { detectTapGestures(onLongPress = { v.performHapticFeedback(HapticFeedbackType.LongPress); f() }) } }

@Composable fun Trazo(d: String, color: Color, lado: Int) { val p = remember(d) { androidx.compose.ui.graphics.vector.PathParser().parsePathString(d).toPath() }; Canvas(Modifier.size(lado.dp)) { val e = size.width / 24; drawContext.transform.scale(e, e, Offset.Zero); drawPath(p, color, style = Stroke(1.7f, cap = StrokeCap.Round, join = StrokeJoin.Round)) } }

/** Entre la portada y la lista la hoja se acomoda en una de las dos; dentro de la lista corre libre, y al subir se detiene en su comienzo. */
class Iman(private val s: LazyListState, private val abajo: Float) : FlingBehavior {
    private val y get() = if (s.firstVisibleItemIndex == 0) s.firstVisibleItemScrollOffset.toFloat() else Float.MAX_VALUE
    private suspend fun ScrollScope.lleva(a: Float, v: Float) { val total = a - y; var van = 0f; if (abs(total) < 1) return; animate(0f, total, v, spring(1f, 260f, .5f)) { x, _ -> scrollBy(x - van); van = x } }
    suspend fun a(d: Float) { if (y == Float.MAX_VALUE) s.scrollToItem(0, abajo.roundToInt()); s.scroll { lleva(d, 0f) } }
    override suspend fun ScrollScope.performFling(initialVelocity: Float): Float {
        val v = initialVelocity; val y0 = y
        if (y0 < abajo - 1) { lleva(when { v > 500 -> abajo; v < -500 -> 0f; y0 > abajo * .35f -> abajo; else -> 0f }, v); return 0f }
        var van = 0f; var choca = false
        AnimationState(0f, v).animateDecay(exponentialDecay(.9f)) { val paso = value - van; van = value; val hecho = scrollBy(paso); if (v < 0 && y < abajo - 1) { choca = true; cancelAnimation() } else if (abs(paso - hecho) > .5f) cancelAnimation() }
        if (choca) lleva(abajo, 0f)
        return 0f
    }
}
