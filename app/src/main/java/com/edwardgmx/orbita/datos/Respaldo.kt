package com.edwardgmx.orbita.datos

import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString

/** Todo lo de la app en un archivo de texto que se puede guardar donde sea. */
@Serializable
data class Respaldo(
    val app: String = "orbita",
    val version: Int = 1,
    val fecha: Long = 0,
    val habitos: List<Habito> = emptyList(),
    val horarios: List<Horario> = emptyList(),
    val registros: List<Registro> = emptyList(),
    val cambios: List<CambioDia> = emptyList(),
    val tareas: List<Tarea> = emptyList(),
    val listas: List<ListaTareas> = emptyList(),
    val fijos: List<Fijo> = emptyList(),
    val horasFijas: List<HoraFija> = emptyList(),
    val ajustes: Ajustes = Ajustes(),
) {
    fun texto(): String = JSON.encodeToString(this)

    companion object {
        fun de(d: Datos, a: Ajustes) = Respaldo(
            fecha = System.currentTimeMillis(),
            habitos = d.habitos,
            horarios = d.horarios.values.flatten(),
            registros = d.registros.values.flatMap { it.values.flatten() },
            cambios = d.cambios.values.flatMap { it.values.flatten() },
            tareas = d.tareas,
            listas = d.listas,
            fijos = d.fijos,
            horasFijas = d.horasFijas.values.flatten(),
            ajustes = a,
        )

        /** null si el archivo no es un respaldo de Órbita. */
        fun leer(texto: String): Respaldo? = runCatching { JSON.decodeFromString<Respaldo>(texto) }.getOrNull()
            ?.takeIf { r ->
                val ids = r.habitos.map { it.id }.toSet()
                val fijos = r.fijos.map { it.id }.toSet()
                r.app == "orbita" && r.horasFijas.all { it.fijoId in fijos } && "\"habitos\"" in texto && r.horarios.all { it.habitoId in ids } && r.registros.all { it.habitoId in ids }
            }
    }
}
