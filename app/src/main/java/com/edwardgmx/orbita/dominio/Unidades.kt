package com.edwardgmx.orbita.dominio

import java.math.BigDecimal
import java.math.RoundingMode

/** Una medida para los hábitos medibles, con valores iniciales que tienen sentido. */
data class Unidad(
    val clave: String,
    val nombre: String,
    val meta: Double,
    val paso: Double,
    val rapidos: List<Rapido>,
    /** Cuántos segundos vale una unidad. 0 cuando no mide tiempo. */
    val segundos: Int = 0,
)

data class Rapido(val valor: Double, val nota: String)

object Unidades {
    val BASE = listOf(
        Unidad("km", "Kilómetros", 5.0, 0.5, listOf(Rapido(0.5, "Un poco"), Rapido(1.0, "Un kilómetro"), Rapido(5.0, "Carrera"))),
        Unidad("min", "Minutos", 30.0, 5.0, listOf(Rapido(5.0, "Rato"), Rapido(15.0, "Un cuarto"), Rapido(30.0, "Media hora")), 60),
        Unidad("h", "Horas", 2.0, 0.5, listOf(Rapido(0.25, "15 min"), Rapido(0.5, "Media hora"), Rapido(1.0, "Una hora")), 3600),
        Unidad("L", "Litros", 2.5, 0.25, listOf(Rapido(0.25, "Vaso"), Rapido(0.5, "Botella"), Rapido(1.0, "Termo"))),
        Unidad("págs.", "Páginas", 20.0, 5.0, listOf(Rapido(1.0, "Una"), Rapido(5.0, "Varias"), Rapido(10.0, "Capítulo"))),
        Unidad("reps", "Repeticiones", 50.0, 10.0, listOf(Rapido(5.0, "Pocas"), Rapido(10.0, "Serie"), Rapido(20.0, "Serie larga"))),
        Unidad("pasos", "Pasos", 8000.0, 1000.0, listOf(Rapido(500.0, "Vuelta"), Rapido(1000.0, "Paseo"), Rapido(2500.0, "Caminata"))),
        Unidad("$", "Dinero", 100.0, 50.0, listOf(Rapido(10.0, "Moneda"), Rapido(50.0, "Billete"), Rapido(100.0, "Más"))),
    )

    fun de(clave: String): Unidad = BASE.firstOrNull { it.clave == clave }
        ?: Unidad(clave, clave.mayuscula(), 10.0, 1.0, listOf(Rapido(1.0, "Uno"), Rapido(5.0, "Cinco"), Rapido(10.0, "Diez")))

    fun esTiempo(clave: String): Boolean = de(clave).segundos > 0

    /** Hasta dos decimales y sin ceros sobrantes: 1.25, 2, 8,000. */
    fun numero(valor: Double): String {
        val limpio = BigDecimal(valor).setScale(2, RoundingMode.HALF_UP).stripTrailingZeros()
        val texto = limpio.abs().toPlainString()
        val entero = texto.substringBefore('.')
        val decimales = texto.substringAfter('.', "")
        val conComas = entero.reversed().chunked(3).joinToString(",").reversed()
        val signo = if (limpio.signum() < 0) "−" else ""
        return signo + conComas + if (decimales.isEmpty()) "" else ".$decimales"
    }

    /** 1.25 L o $50 */
    fun cantidad(valor: Double, unidad: String): String = when (unidad) {
        "" -> numero(valor)
        "$" -> pesos(valor)
        else -> "${numero(valor)} $unidad"
    }

    /** $50, pero $50.50 con centavos. */
    private fun pesos(valor: Double): String {
        val n = numero(valor)
        return "$" + if (n.substringAfter('.', "").length == 1) n + "0" else n
    }

    /** 1.25 de 2.5 L */
    fun avance(valor: Double, meta: Double, unidad: String): String = when {
        meta <= 0 -> cantidad(valor, unidad)
        unidad == "$" -> "${pesos(valor)} de ${pesos(meta)}"
        else -> "${numero(valor)} de ${cantidad(meta, unidad)}"
    }

    /** +250 ml para litros pequeños, +30 min para fracciones de hora, o +5 km. */
    fun suma(valor: Double, unidad: String): String = "+" + amable(valor, unidad)

    fun amable(valor: Double, unidad: String): String = when {
        unidad == "L" && valor < 1 -> "${numero(Math.round(valor * 100) * 10.0)} ml"
        unidad == "h" -> Fechas.duracion(Math.round(valor * 60).toInt())
        else -> cantidad(valor, unidad)
    }

    /** Para porciones: sin decimales en lo que se cuenta de uno en uno. */
    fun aprox(valor: Double, unidad: String): String =
        if (unidad in listOf("min", "págs.", "reps", "pasos")) cantidad(Math.round(valor).coerceAtLeast(1).toDouble(), unidad) else amable(valor, unidad)

    /** Falta 1 h, pero Faltan 45 min. */
    fun conVerbo(verbo: String, valor: Double, unidad: String): String {
        val porUnidad = de(unidad).segundos
        val uno = if (porUnidad > 0) Math.round(valor * porUnidad / 60).let { it == 1L || it in 60..119 } else valor == 1.0
        return "$verbo${if (uno) "" else "n"} ${amable(valor, unidad)}"
    }

    /** Lee lo que escribe la persona: acepta coma o punto decimal. */
    fun leer(texto: String): Double? {
        val t = texto.trim().replace(" ", "").replace("$", "")
        val normal = if (t.count { it == ',' } == 1 && '.' !in t && t.substringAfter(',').length != 3) t.replace(',', '.') else t.replace(",", "")
        return normal.toDoubleOrNull()?.takeIf { it.isFinite() && it >= 0 }
    }
}
