package com.edwardgmx.orbita.dominio

/** Elige un icono para los eventos del calendario según las palabras del título. */
object Iconografia {
    private val PISTAS = listOf(
        "cafe" to listOf("café", "cafe", "desayuno"),
        "comida" to listOf("comida", "cena", "almuerzo", "comer", "restaurante"),
        "pesa" to listOf("gym", "gimnasio", "entren", "ejercicio", "yoga"),
        "graduacion" to listOf("clase", "escuela", "examen", "curso", "tarea", "tesis", "materia", "proyecto"),
        "maletin" to listOf("trabajo", "junta", "reunión", "reunion", "entrevista", "oficina", "cliente"),
        "video" to listOf("meet", "zoom", "teams", "videollamada"),
        "telefono" to listOf("llamada", "llamar"),
        "pastel" to listOf("cumple", "aniversario"),
        "avion" to listOf("vuelo", "viaje", "aeropuerto"),
        "corazon" to listOf("cita", "médico", "medico", "doctor", "dentista"),
        "cine" to listOf("cine", "película", "pelicula", "teatro", "concierto"),
        "carrito" to listOf("compras", "súper", "super", "mercado"),
    )

    fun paraEvento(titulo: String): String {
        val t = titulo.lowercase()
        return PISTAS.firstOrNull { (_, palabras) -> palabras.any { it in t } }?.first ?: "calendario"
    }
}
