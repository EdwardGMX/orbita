package com.edwardgmx.orbita.dominio

/** Lugar de un bloque cuando otros pasan a la misma hora: carril [indice] de [total], de afuera hacia adentro. */
data class Carril(val indice: Int, val total: Int)

fun carriles(bloques: List<Elemento>): Map<String, Carril> {
    val salida = HashMap<String, Carril>()
    val grupo = mutableListOf<Pair<String, Int>>()
    val fines = mutableListOf<Int>()
    var finDelGrupo = Int.MIN_VALUE

    fun cerrar() {
        grupo.forEach { (clave, i) -> salida[clave] = Carril(i, fines.size) }
        grupo.clear()
        fines.clear()
    }

    for (e in bloques.sortedWith(compareBy({ it.inicio }, { -it.fin }))) {
        if (e.inicio >= finDelGrupo) cerrar()
        val libre = fines.indexOfFirst { it <= e.inicio }
        val i = if (libre >= 0) libre else fines.size
        if (libre >= 0) fines[libre] = e.fin else fines += e.fin
        grupo += e.clave to i
        finDelGrupo = if (grupo.size == 1) e.fin else maxOf(finDelGrupo, e.fin)
    }
    cerrar()
    return salida
}
