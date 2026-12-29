<p align="center"><img src="docs/icono.png" alt="Ícono de Bosque: un ciervo frente al sol" width="168"></p>

<h1 align="center">Bosque</h1>

<p align="center">by <b>PresionLAB</b><br>
Pantalla de inicio y pantalla de bloqueo para Android.<br>
La hora en palabras, tus ocho aplicaciones y un paisaje.</p>

<p align="center"><a href="https://github.com/presionlab-code/bosque/releases/latest"><b>Descargar la última versión</b></a> · Android 14 o más nuevo</p>

<p align="center">
  <img src="docs/capturas/inicio.webp" alt="Pantalla de inicio" width="31%">
  <img src="docs/capturas/bloqueo.webp" alt="Pantalla de bloqueo" width="31%">
  <img src="docs/capturas/lista.webp" alt="Todas las aplicaciones" width="31%">
</p>

**En esta página:** [Cómo funciona](#cómo-funciona) · [Instalar](#instalar) · [Configurar](#configurar) ·
[Si algo pasa](#si-algo-pasa) · [Tu paquete](#tu-paquete) · [Privacidad](#privacidad) · [Armarla](#armarla) ·
[Licencia](#licencia)

## Cómo funciona

### El inicio

Es una sola página. Arriba está la hora escrita en palabras y la fecha; abajo, ocho lugares para lo que
más usas. **Desliza hacia arriba** desde los íconos y sale la lista completa, con las letras a la
derecha. **Toca Buscar** y escribe parte del nombre.

<p align="center">
  <img src="docs/capturas/lista.webp" alt="La lista con las letras" width="230">
  <img src="docs/capturas/buscar.webp" alt="Buscando una aplicación" width="230">
</p>

### Lo que va pasando arriba

Encima de la hora van pasando las aplicaciones que tú elijas, cada una con su último aviso. Si no tiene
ninguno, dice «Estás al día». Cambian solas cada tantos segundos, minutos u horas, o cuando
**deslizas sobre esa zona**: una por cada deslizamiento. El botón abre la que se está viendo.

<p align="center"><img src="docs/capturas/giro.gif" alt="Las aplicaciones van pasando arriba" width="330"></p>

Si tienes Amplitud instalada, también sale con la Palabra o el cierre del día.

### El bloqueo

La hora va grande, detrás de las montañas. De los avisos solo se ve la **silueta** de cada
aplicación, y si hay una alarma puesta dice cuánto falta. Bosque quita de ahí el reloj, el clima, las
tarjetas y los dos botones redondos de Android. Si dejas de usarlo, todo vuelve a como estaba.

> En los Pixel se esconde también la fecha pequeña de Android. En otros teléfonos esa fecha se queda,
> como en la captura de arriba, porque no traen el reloj que permite quitarla.

### Las carpetas

Cada uno de los ocho lugares puede ser una aplicación o una carpeta. La carpeta se ve como un solo ícono,
con el dibujo que escojas, y al tocarla sube desde abajo.

<p align="center">
  <img src="docs/capturas/carpeta.webp" alt="Una carpeta abierta" width="230">
  <img src="docs/capturas/carpeta-editar.webp" alt="Escoger el dibujo, el nombre y las aplicaciones" width="230">
</p>

### Los sonidos

Trae dos sonidos propios: [Rocío](app/src/main/res/raw/rocio.ogg) para los avisos y
[Bosque](app/src/main/res/raw/bosque.ogg) para las llamadas.

## Instalar

**1. Descarga e instala.** En [la última versión](https://github.com/presionlab-code/bosque/releases/latest)
baja el archivo `.apk` y ábrelo en el teléfono. Si Android pregunta, deja que tu navegador instale
aplicaciones.

**2. Abre Bosque** y toca **La pantalla de bloqueo no está puesta** → **Empezar**.

**3. Enciende la depuración inalámbrica.** Hace falta estar en Wi-Fi. Bosque te lleva a los ajustes: entra en
**Depuración inalámbrica** y enciéndela. Si pregunta por la red, marca **Permitir siempre**.
Si no ves ese menú, toca siete veces **Número de compilación** en *Ajustes → Información del
teléfono* y vuelve.

**4. Escribe el código.** Toca **Vincular dispositivo con código de vinculación**. Sin cerrar el código, baja los
avisos y escribe allí los seis números.

Listo: Bosque se pone como inicio y como bloqueo, y apaga la depuración inalámbrica. Se hace **una sola
vez por teléfono** y sin computadora. Si formateas o cambias de teléfono, se repite igual.

<p align="center">
  <img src="docs/capturas/listo.webp" alt="La pantalla «Vamos a dejarlo listo»" width="230">
</p>

**5. Lo demás es opcional.** En esa misma pantalla, toca **Poner** en los sonidos y en el paisaje.

### Por qué hace falta el código

Android dibuja su propio reloj encima de cualquier fondo de bloqueo y no deja que una aplicación lo quite
sin permiso. Con el código, Bosque se da ese permiso a sí misma. Si algo vuelve a poner el reloj, lo
esconde otra vez.

Antes de cambiar el fondo guarda una copia del que tenías en `Pictures/Bosque/fondo-anterior.png`.

### Con computadora

```sh
adb install bosque-X.Y.Z.apk
adb shell 'CLASSPATH=$(pm path com.presionlab.bosque | head -1 | cut -d: -f2) app_process /system/bin com.presionlab.bosque.Poner 0'
```

## Configurar

Todo sale al **mantener presionado**: el paisaje para los ajustes de Bosque, o un ícono para lo suyo. Los
ajustes también se abren tocando **Bosque** en la lista de aplicaciones.

<p align="center">
  <img src="docs/capturas/menu.webp" alt="Menú de Bosque" width="31%">
  <img src="docs/capturas/arriba.webp" alt="Escoger lo que sale arriba" width="31%">
  <img src="docs/capturas/opciones.webp" alt="Opciones de un ícono" width="31%">
</p>

| Quiero… | Dónde está |
|---|---|
| Escoger qué sale arriba y cada cuánto cambia | Paisaje → **Lo que sale arriba** |
| Que arriba solo diga cuántos avisos hay, sin el texto | Paisaje → **Lo que sale arriba** → apaga **Enseñar lo que dice el aviso** |
| Volver a las tarjetas completas en el bloqueo | Paisaje → **Avisos en el bloqueo** |
| Poner los sonidos, el paisaje o arreglar el bloqueo | Paisaje → **Dejarlo listo** |
| Cambiar una de las ocho aplicaciones | Su ícono → **Cambiar por otra aplicación** |
| Hacer una carpeta | Un ícono → **Convertir en carpeta** |
| Editar o quitar una carpeta | Ábrela → **Editar** |
| Buscar una versión nueva | Paisaje → **Actualizar Bosque** |

### Actualizar

Mantén presionado el paisaje → **Actualizar Bosque**. Busca aquí la última versión, la descarga y Android te
pide confirmar. Tus ocho lugares, carpetas y ajustes se quedan.

## Si algo pasa

- **Volvió a salir el reloj de Android en el bloqueo.** Entra a **Dejarlo listo** → **Arreglar todo**.
- **Desapareció el fondo de bloqueo.** Pasa si usas **Forzar detención** en Bosque: Android se lo quita. Se
  arregla igual, con **Arreglar todo**.
- **Android pregunta qué inicio usar.** Pasa si instalaste otra aplicación de inicio. Escoge **Bosque** →
  **Siempre**.
- **Quiero quitarla.** Primero escoge otro inicio y otro fondo de bloqueo en los ajustes del teléfono; al
  dejar el bloqueo, Bosque devuelve lo de Android. Después desinstálala.

## Tu paquete

Un `.zip` con tu propio paisaje y tus íconos, que se queda solo en tu teléfono:

| Archivo | Qué es |
|---|---|
| `paisaje.webp` | El fondo completo |
| `paisaje-frente.webp` | Lo que va delante de la hora, con lo demás transparente |
| `iconos/<nombre>.webp` | Íconos; los nombres están en `Iconos.kt` |

Se carga en **Dejarlo listo → Traer un paquete**.

## Privacidad

Internet se usa solo para buscar versiones en este repositorio. El acceso a los avisos
sirve para dibujar las siluetas y enseñar arriba el último de cada aplicación que elijas: no se guarda ni sale
del teléfono, y se puede apagar el texto para que solo diga cuántos hay.

## Armarla

Android SDK 37 y JDK 21. `./gradlew :app:assembleRelease` (se firma con la llave de PresionLAB, que
no está aquí; sin ella sale sin firmar). `herramientas/paisaje.py` dibuja el paisaje y
`herramientas/icono.py` el ícono.

Para publicar: sube `versionCode` y `versionName` en `app/build.gradle.kts`, guarda, haz push y
corre `./publicar.sh` (con `--ensayo` lo arma sin publicar).

| Archivo | Qué hace |
|---|---|
| `Inicio.kt` | Pantalla de inicio, lista, buscador y menús |
| `Bloqueo.kt` | Pantalla de bloqueo |
| `Reloj.kt` | Esconde y devuelve el reloj de Android |
| `Arreglo.kt`, `Emparejar.kt`, `Poner.kt` | El paso del código |
| `Apps.kt`, `Carpetas.kt` | Las aplicaciones, los ocho lugares y las carpetas |
| `Avisos.kt`, `Arriba.kt` | Las siluetas y lo que va pasando arriba |
| `Preparar.kt`, `Actualizar.kt` | «Dejarlo listo» y las versiones nuevas |
| `Paquete.kt`, `Iconos.kt`, `Sonidos.kt` | Paquete propio, íconos y sonidos |

## Licencia

El código de Bosque es software libre bajo la **GNU GPL versión 3** (ver [LICENSE](LICENSE)). Puedes usarlo, cambiarlo y
compartirlo; si publicas una versión tuya, su código también tiene que ser abierto.

El nombre y el logo de PresionLAB, y los íconos de sus aplicaciones, son marca de PresionLAB: no están
bajo la GPL y no se deben modificar.

## De otros

- Tipografía Red Hat Display y Red Hat Mono: SIL Open Font License 1.1.
- [libadb-android](https://github.com/MuntashirAkon/libadb-android) (Apache 2.0 o GPL 3) y
  spake2-android (LGPL 3).
- Bouncy Castle (licencia Bouncy Castle) y Conscrypt (Apache 2.0).

El ícono, el paisaje y los sonidos son propios. Los íconos de las demás aplicaciones se toman del teléfono y
pertenecen a sus dueños.
