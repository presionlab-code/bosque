package com.presionlab.bosque

private val U = "cero una dos tres cuatro cinco seis siete ocho nueve diez once doce trece catorce quince dieciséis diecisiete dieciocho diecinueve veinte veintiuno veintidós veintitrés veinticuatro veinticinco veintiséis veintisiete veintiocho veintinueve".split(' ')
private val D = mapOf(3 to "treinta", 4 to "cuarenta", 5 to "cincuenta")
private fun minutos(m: Int) = when { m == 1 -> "uno"; m < 30 -> U[m]; else -> D[m / 10] + when (m % 10) { 0 -> ""; 1 -> " y uno"; else -> " y " + U[m % 10] } }

/** «Son las dos y cuarto» */
fun enPalabras(h24: Int, m: Int): String {
    val h = (h24 + 11) % 12 + 1
    return (if (h == 1) "Es la " else "Son las ") + U[h] + when (m) { 0 -> " en punto"; 15 -> " y cuarto"; 30 -> " y media"; else -> " y " + minutos(m) }
}

