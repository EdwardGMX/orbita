package com.edwardgmx.orbita.dominio

import com.edwardgmx.orbita.datos.Habito
import com.edwardgmx.orbita.datos.Registro
import com.edwardgmx.orbita.datos.TipoHabito
import kotlin.math.abs

/** Cuida lo ya registrado cuando un hábito cambia la forma en que se mide. */
object Conversion {
    private fun porUnidad(h: Habito): Int = if (h.tipo == TipoHabito.MEDIBLE) Unidades.de(h.unidad).segundos else 0

    /** Una marca de sí o no vale 1 y pide 1, o no dice cuánto pedía si es de las primeras versiones. */
    private fun esMarca(r: Registro): Boolean = r.valor == 1.0 && (r.meta == 1.0 || r.meta == 0.0)

    /**
     * El tiempo medido siempre manda sobre el valor: un rato de 50 minutos son 50 minutos,
     * aunque se haya guardado cuando el hábito era de sí o no y valía 1.
     */
    fun leer(h: Habito, r: Registro): Registro {
        val u = porUnidad(h)
        if (u == 0 || r.segundos <= 0 || abs(r.valor * u - r.segundos) <= 1) return r
        // Ese día no se pedía ninguna cantidad, así que se queda cumplido.
        return r.copy(valor = r.segundos.toDouble() / u, meta = if (esMarca(r)) Reglas.SIN_META else r.meta)
    }

    /** Los registros que hay que volver a guardar al editar un hábito. [registros] vienen ya leídos con [antes]. */
    fun alEditar(antes: Habito, despues: Habito, registros: List<Registro>, hoy: Long): List<Registro> {
        val de = porUnidad(antes)
        val a = porUnidad(despues)
        return registros.mapNotNull { r ->
            val nuevo = when {
                // De minutos a horas, o al revés.
                de > 0 && a > 0 -> if (de == a) r else r.copy(valor = r.valor * de / a, meta = if (r.meta > Reglas.SIN_META) r.meta * de / a else r.meta)
                // Una marca sin tiempo cuenta como hecho, pero no inventa un minuto ni un kilómetro.
                antes.tipo != TipoHabito.MEDIBLE && despues.tipo == TipoHabito.MEDIBLE ->
                    if (a > 0 && r.segundos > 0) leer(despues, r) else if (esMarca(r)) r.copy(valor = Reglas.SIN_META, meta = Reglas.SIN_META) else r
                // Lo que se anotó en minutos se guarda como tiempo, para que se siga viendo.
                de > 0 && despues.tipo != TipoHabito.MEDIBLE -> r.copy(
                    segundos = if (r.segundos > 0) r.segundos else Math.round(r.valor * de),
                    valor = if (r.dia == hoy) maxOf(r.valor, 1.0) else r.valor,
                )
                else -> r
            }
            nuevo.takeIf { it != r }
        }
    }
}
