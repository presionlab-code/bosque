package com.presionlab.bosque

import org.json.JSONArray
import org.json.JSONObject

/** Lo que cabe en uno de los ocho lugares de la portada: una aplicación o una carpeta. */
sealed interface Puesto { val id: String; val nombre: String }

/** Una carpeta se ve como un solo ícono, con el dibujo que se elija; nunca con las aplicaciones apiladas. */
data class Carpeta(override val id: String, override val nombre: String, val figura: String, val dentro: List<String>) : Puesto {
    fun aTexto(): String = JSONObject().put("nombre", nombre).put("figura", figura).put("dentro", JSONArray(dentro)).toString()
    companion object {
        const val MARCA = "carpeta-"
        fun de(id: String, s: String?): Carpeta? = runCatching { JSONObject(s!!).let { j -> val a = j.getJSONArray("dentro"); Carpeta(id, j.getString("nombre"), j.getString("figura").takeIf { it in FIGURAS } ?: FIGURAS.keys.first(), List(a.length()) { a.getString(it) }) } }.getOrNull()
    }
}

/** Trazos sobre 24 × 24: lo de tinta, y la pieza azul. */
class Figura(val nombre: String, val tinta: String, val azul: String)
val FIGURAS: Map<String, Figura> = linkedMapOf(
    "trabajo" to Figura("Trabajo", "M5 8h14a2 2 0 0 1 2 2v8a2 2 0 0 1 -2 2h-14a2 2 0 0 1 -2 -2v-8a2 2 0 0 1 2 -2zM8.5 8v-2a2 2 0 0 1 2 -2h3a2 2 0 0 1 2 2v2", "M9.500 13.500h5"),
    "taller" to Figura("Herramientas", "M14.500 6.500a4.500 4.500 0 0 1 5.800 -2.300l-2.800 2.800l.5 2l2 .5l2 -2a4.500 4.500 0 0 1 -6 5l-7.500 7.500a2.120 2.120 0 0 1 -3 -3l7.500 -7.500a4.500 4.500 0 0 1 1.500 -3z", "M3.500 4.500l4 4"),
    "casa" to Figura("Casa", "M4 11l8 -7l8 7v8a1.500 1.500 0 0 1 -1.500 1.500h-13a1.500 1.500 0 0 1 -1.500 -1.500z", "M12 20v-5.500"),
    "personal" to Figura("Personal", "M12 20s-8 -4.800 -8 -10.500a4.300 4.300 0 0 1 8 -2.200a4.300 4.300 0 0 1 8 2.200c0 5.700 -8 10.500 -8 10.500z", "M15.800 8.700a1.700 1.700 0 0 1 1.200 1.700"),
    "dinero" to Figura("Dinero", "M5 5.500h14a2 2 0 0 1 2 2v9a2 2 0 0 1 -2 2h-14a2 2 0 0 1 -2 -2v-9a2 2 0 0 1 2 -2zM3 10h18", "M7 14.500h4"),
    "mensajes" to Figura("Mensajes", "M5.500 4.500h13a2.500 2.500 0 0 1 2.500 2.500v7a2.500 2.500 0 0 1 -2.500 2.500h-7l-4.500 4v-4h-1.500a2.500 2.500 0 0 1 -2.500 -2.500v-7a2.500 2.500 0 0 1 2.500 -2.500z", "M8 10.500h8"),
    "video" to Figura("Videos", "M5.500 5h13a2.500 2.500 0 0 1 2.500 2.500v9a2.500 2.500 0 0 1 -2.500 2.500h-13a2.500 2.500 0 0 1 -2.500 -2.500v-9a2.500 2.500 0 0 1 2.500 -2.500z", "M10.300 9.300l4.700 2.700l-4.700 2.700z"),
    "musica" to Figura("Música", "M9 17.500v-12l10.500 -2v12M9 17.500a2.700 2.700 0 1 1 -5.400 0a2.700 2.700 0 0 1 5.400 0z", "M19.500 15.500a2.700 2.700 0 1 1 -5.400 0a2.700 2.700 0 0 1 5.400 0z"),
    "juegos" to Figura("Juegos", "M7.500 7h9a5 5 0 0 1 4.900 4l.9 4.700a2.500 2.500 0 0 1 -4.500 1.800l-1.800 -2.500h-8l-1.800 2.500a2.500 2.500 0 0 1 -4.500 -1.800l.9 -4.700a5 5 0 0 1 4.900 -4zM8 9.500v3M6.500 11h3", "M15.500 11h1"),
    "lectura" to Figura("Lectura", "M12 6.500c-2.300 -1.600 -5 -2 -8.500 -2v13.500c3.500 0 6.200 .4 8.500 2c2.300 -1.600 5 -2 8.500 -2v-13.500c-3.500 0 -6.200 .4 -8.500 2z", "M12 6.500v13.500"),
    "compras" to Figura("Compras", "M5.500 8.500h13l1.200 10a1.800 1.800 0 0 1 -1.800 2h-11.800a1.800 1.800 0 0 1 -1.800 -2z", "M8.500 11v-3.500a3.500 3.500 0 0 1 7 0v3.500"),
    "lugares" to Figura("Lugares", "M12 21s-7 -6 -7 -11.300a7 7 0 0 1 14 0c0 5.300 -7 11.300 -7 11.300z", "M14.300 9.700a2.300 2.300 0 1 1 -4.600 0a2.300 2.300 0 0 1 4.600 0z"),
)
