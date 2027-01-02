package com.edwardgmx.orbita.datos

import com.edwardgmx.orbita.dominio.Conversion

/** Foto completa de lo guardado. Las pantallas y los widgets calculan todo a partir de ella. */
data class Datos(
    val habitos: List<Habito> = emptyList(),
    val horarios: Map<Long, List<Horario>> = emptyMap(),
    val registros: Map<Long, Map<Long, List<Registro>>> = emptyMap(),
    val cambios: Map<Long, Map<Long, List<CambioDia>>> = emptyMap(),
    val tareas: List<Tarea> = emptyList(),
    val listas: List<ListaTareas> = emptyList(),
    val fijos: List<Fijo> = emptyList(),
    val horasFijas: Map<Long, List<HoraFija>> = emptyMap(),
) {
    val activos: List<Habito> = habitos.filter { !it.archivado }.sortedWith(compareBy({ it.orden }, { it.id }))

    fun habito(id: Long): Habito? = habitos.firstOrNull { it.id == id }

    fun horariosDe(habitoId: Long): List<Horario> = horarios[habitoId].orEmpty()

    fun registrosDe(habitoId: Long, dia: Long): List<Registro> = registros[habitoId]?.get(dia).orEmpty()

    fun cambiosDe(habitoId: Long, dia: Long): List<CambioDia> = cambios[habitoId]?.get(dia).orEmpty()

    fun fijo(id: Long): Fijo? = fijos.firstOrNull { it.id == id }

    fun horasDe(fijoId: Long): List<HoraFija> = horasFijas[fijoId].orEmpty()

    companion object {
        fun de(
            habitos: List<Habito>,
            horarios: List<Horario>,
            registros: List<Registro>,
            cambios: List<CambioDia>,
            tareas: List<Tarea>,
            listas: List<ListaTareas>,
            fijos: List<Fijo> = emptyList(),
            horasFijas: List<HoraFija> = emptyList(),
        ) = Datos(
            habitos = habitos,
            horarios = horarios.groupBy { it.habitoId }.mapValues { (_, v) -> v.sortedBy { it.inicio } },
            registros = habitos.associateBy { it.id }.let { porId ->
                registros.map { r -> porId[r.habitoId]?.let { Conversion.leer(it, r) } ?: r }
            }.groupBy { it.habitoId }.mapValues { (_, v) -> v.sortedBy { it.id }.groupBy { it.dia } },
            cambios = cambios.groupBy { it.habitoId }.mapValues { (_, v) -> v.groupBy { it.dia } },
            tareas = tareas,
            listas = listas.sortedWith(compareBy({ it.orden }, { it.id })),
            fijos = fijos,
            horasFijas = horasFijas.groupBy { it.fijoId }.mapValues { (_, v) -> v.sortedWith(compareBy({ it.dia }, { it.inicio })) },
        )
    }
}
