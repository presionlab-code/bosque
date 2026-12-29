package com.presionlab.bosque

import android.content.Context

/** Lo que se ve arriba en el inicio en este momento. */
data class Turno(val app: App, val que: String, val boton: String, val cual: Int, val de: Int)

/** Cada cuánto cambia: la medida, cuánto salta el botón de más o menos, y entre qué números. */
enum class Medida(val nombre: String, val ms: Long, val paso: Int, val menos: Int, val mas: Int) { S("Segundos", 1_000, 5, 5, 59), M("Minutos", 60_000, 1, 1, 59), H("Horas", 3_600_000, 1, 1, 24) }

/** Las aplicaciones escogidas para salir arriba. Van pasando todas; la que no tiene avisos dice que estás al día. */
data class Arriba(val apps: List<String>, val cada: Int, val medida: Medida, val texto: Boolean) {
    val periodo get() = cada * medida.ms
    fun con(n: Int = cada, m: Medida = medida) = copy(cada = n.coerceIn(m.menos, m.mas), medida = m)
    fun guarda(c: Context) = prefs(c).edit().putString("apps", apps.joinToString("|")).putInt("cada", cada).putString("medida", medida.name).putBoolean("texto", texto).apply()

    fun turnos(lista: List<App>) = apps.mapNotNull { i -> lista.firstOrNull { it.id == i } }
    private fun de(a: App, avisos: List<Aviso>) = avisos.firstOrNull { it.paquete == a.paquete && it.usuario == a.usuario }
    fun turno(lista: List<App>, avisos: List<Aviso>, giro: Int, amplitud: DeAmplitud): Turno? {
        val v = turnos(lista); if (v.isEmpty()) return null; val n = giro.mod(v.size); val a = v[n]; val x = de(a, avisos)
        return if (a.paquete == Amplitud.PAQUETE) Turno(a, amplitud.que, amplitud.boton, n, v.size)
        else Turno(a, if (x == null) "Estás al día" else x.dice.takeIf { texto && it.isNotEmpty() } ?: if (x.cuantos == 1) "1 aviso" else "${x.cuantos} avisos", "Abrir ${a.nombre}", n, v.size)
    }

    companion object {
        private fun prefs(c: Context) = c.getSharedPreferences("arriba", Context.MODE_PRIVATE)
        /** De fábrica, solo Amplitud: las demás las agrega cada quien. */
        fun lee(c: Context, lista: List<App>) = prefs(c).let { p -> Arriba(p.getString("apps", null)?.split('|')?.filter { it.isNotEmpty() } ?: listOfNotNull(lista.firstOrNull { it.paquete == Amplitud.PAQUETE }?.id), p.getInt("cada", 10), runCatching { Medida.valueOf(p.getString("medida", "S")!!) }.getOrDefault(Medida.S), p.getBoolean("texto", true)) }
    }
}
