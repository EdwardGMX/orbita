package com.edwardgmx.orbita.ui.tema

/** Temporal: apaga piezas de la agenda para encontrar cuál congela el simulador. */
object Quitar {
    private val lista: Set<String> = try {
        Runtime.getRuntime().exec(arrayOf("getprop", "debug.orbita.sin")).inputStream.bufferedReader().readText().trim().split("-").toSet()
    } catch (_: Exception) {
        emptySet()
    }

    fun es(x: String) = x in lista
}
