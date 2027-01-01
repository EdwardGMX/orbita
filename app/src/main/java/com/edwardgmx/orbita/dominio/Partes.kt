package com.edwardgmx.orbita.dominio

/** Las tres partes del día, con el color que tienen en el reloj, la agenda y los widgets. */
enum class ParteDia(val nombre: String, val frase: String, val inicio: Int, val fin: Int, val icono: String, val pastel: Int, private val hondo: Int, private val claro: Int) {
    MANANA("Mañana", "En la mañana", 6 * 60, 12 * 60, "amanecer", 0xFFF8D06C.toInt(), 0xFF7D5A00.toInt(), 0xFFFBE3A4.toInt()),
    TARDE("Tarde", "En la tarde", 12 * 60, 20 * 60, "sol", 0xFFFFA06E.toInt(), 0xFFA63F0B.toInt(), 0xFFFFD0B5.toInt()),
    NOCHE("Noche", "En la noche", 20 * 60, 23 * 60, "luna", 0xFFA9B6FF.toInt(), 0xFF3E4FC0.toInt(), 0xFFD3DAFF.toInt());

    /** Para líneas. */
    fun color(oscuro: Boolean): Int = if (oscuro) pastel else hondo

    /** Para letras. */
    fun letra(oscuro: Boolean): Int = if (oscuro) claro else hondo

    companion object {
        /** En qué parte cae un minuto. */
        fun de(minuto: Int): ParteDia = if (minuto < TARDE.inicio) MANANA else if (minuto < NOCHE.inicio) TARDE else NOCHE

        /** La parte que dura justo eso, o null si es un rango propio. */
        fun exacta(e: Elemento): ParteDia? = entries.firstOrNull { it.inicio == e.inicio && it.fin == e.fin }
    }
}
