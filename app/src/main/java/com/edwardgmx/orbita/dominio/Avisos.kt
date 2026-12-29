package com.edwardgmx.orbita.dominio

import com.edwardgmx.orbita.datos.Datos
import com.edwardgmx.orbita.datos.Frecuencia
import com.edwardgmx.orbita.datos.Habito
import com.edwardgmx.orbita.datos.ModoHorario
import com.edwardgmx.orbita.datos.Registro
import com.edwardgmx.orbita.datos.TipoHabito
import java.time.LocalDate
import java.time.LocalDateTime

data class Aviso(
    val clave: String,
    val cuando: LocalDateTime,
    val esTarea: Boolean,
    val refId: Long,
    val tramo: Int,
    val dia: Long,
    val titulo: String,
    val texto: String,
    /** De un horario fijo: no hay nada que marcar, solo avisa. */
    val esFijo: Boolean = false,
    val color: Int = 0,
    val antes: Int = 0,
)

object Avisos {
    /** Recordatorios que faltan después de [desde], en orden. No incluye lo ya cumplido ni lo omitido. */
    fun proximos(datos: Datos, desde: LocalDateTime, dias: Int = 8, inicioSemana: Int = 0): List<Aviso> {
        val hoy = desde.toLocalDate().toEpochDay()
        val salida = mutableListOf<Aviso>()
        for (dia in hoy..hoy + dias) {
            for (h in datos.activos) {
                if (!h.aviso) continue
                val e = Reglas.evaluar(datos, h, dia)
                if (!e.toca || e.omitido || e.cumplido) continue
                if (h.frecuencia == Frecuencia.VECES_SEMANA && Reglas.hechosEnSemana(datos, h, dia, inicioSemana) >= h.vecesSemana) continue
                when (h.modo) {
                    ModoHorario.EXACTA, ModoHorario.CADA -> e.tramos.filter { it.pendiente }.forEach { t ->
                        salida += Aviso("h${h.id}-$dia-${t.indice}", momento(dia, t.inicio - h.avisoAntes), false, h.id, t.indice, dia, h.nombre, textoTramo(h, e, t))
                    }
                    ModoHorario.PARTE -> salida += Aviso(
                        "h${h.id}-$dia", momento(dia, h.parteInicio), false, h.id, Registro.SIN_TRAMO, dia, h.nombre,
                        "Tienes hasta ${Fechas.conArticulo(h.parteFin)}",
                    )
                    ModoHorario.LIBRE -> salida += Aviso(
                        "h${h.id}-$dia", momento(dia, h.avisoHora), false, h.id, Registro.SIN_TRAMO, dia, h.nombre, textoLibre(h, e),
                    )
                }
            }
            for (f in datos.fijos) {
                if (!f.aviso || Fijos.saltado(f, dia)) continue
                for (x in Fijos.delDia(datos, f, dia)) {
                    val texto = listOf(if (f.avisoAntes > 0) "Empieza a ${Fechas.conArticulo(x.inicio)}" else "Ya empieza", f.lugar).filter { it.isNotEmpty() }.joinToString(", ")
                    salida += Aviso("f${f.id}-$dia-${x.id}", momento(dia, x.inicio - f.avisoAntes), false, f.id, Registro.SIN_TRAMO, dia, f.nombre, texto, esFijo = true, color = f.color, antes = f.avisoAntes)
                }
            }
            for (t in datos.tareas) {
                val hora = t.hora ?: continue
                if (!t.aviso || t.hecha || t.dia != dia) continue
                val texto = if (t.avisoAntes > 0) "A ${Fechas.conArticulo(hora)}" else if (t.duracion > 0) "Dura ${Fechas.duracion(t.duracion)}" else "Es hora"
                salida += Aviso("t${t.id}-$dia", momento(dia, hora - t.avisoAntes), true, t.id, Registro.SIN_TRAMO, dia, t.titulo, texto)
            }
        }
        return salida.filter { it.cuando > desde }.sortedBy { it.cuando }
    }

    private fun momento(dia: Long, minuto: Int): LocalDateTime =
        LocalDate.ofEpochDay(dia).atStartOfDay().plusMinutes(minuto.toLong())

    private fun textoTramo(h: Habito, e: DiaHabito, t: Tramo): String {
        val cuando = if (h.avisoAntes > 0) "Empieza a ${Fechas.conArticulo(t.inicio)}" else "Es hora"
        val base = e.tramos.sortedBy { it.indice }.map { it.inicio to it.duracion }
        val cuanto = when {
            t.duracion > 0 -> Fechas.duracion(t.duracion)
            h.tipo == TipoHabito.MEDIBLE && e.varios -> Unidades.amable(Reglas.porcion(h, base, t.indice, e.meta), h.unidad)
            h.tipo == TipoHabito.MEDIBLE && e.meta > 0 -> Unidades.cantidad(e.meta, h.unidad)
            else -> ""
        }
        val van = if (e.varios) "${e.hechos} de ${e.tramos.size} hechos" else ""
        return listOf(cuando, cuanto, van).filter { it.isNotEmpty() }.joinToString(", ")
    }

    private fun textoLibre(h: Habito, e: DiaHabito): String = when {
        h.tipo == TipoHabito.DEJAR -> "¿Lo evitaste hoy?"
        h.tipo == TipoHabito.MEDIBLE && e.meta > 0 -> "${Unidades.conVerbo("Te falta", e.meta - e.valor, h.unidad)} para tu meta"
        else -> "Aún no lo marcas hoy"
    }
}
