package com.edwardgmx.orbita.datos

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

/** SI_NO se marca una vez, MEDIBLE suma cantidades y DEJAR se marca cuando logras evitarlo. */
enum class TipoHabito { SI_NO, MEDIBLE, DEJAR }

/** LIBRE no va en el reloj, PARTE es una franja del día, EXACTA tiene una o varias horas y CADA se repite. */
enum class ModoHorario { LIBRE, PARTE, EXACTA, CADA }

/** Qué hace falta para que el día cuente cuando el hábito tiene varios horarios. */
enum class ReglaDia { TODOS, AL_MENOS, META }

enum class Frecuencia { DIAS, VECES_SEMANA }

@Serializable
@Entity(tableName = "habitos")
data class Habito(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val nombre: String,
    val tipo: TipoHabito = TipoHabito.SI_NO,
    val unidad: String = "",
    val meta: Double = 1.0,
    val paso: Double = 1.0,
    val icono: String = "circulo_marca",
    val color: Int = 0,
    val categoria: String = "",
    val frecuencia: Frecuencia = Frecuencia.DIAS,
    /** Un bit por día: lunes es el primero y domingo el séptimo. */
    val dias: Int = TODOS_LOS_DIAS,
    val vecesSemana: Int = 3,
    /** Cambios de días a lo largo del tiempo, para no romper rachas viejas al editar. */
    val historia: String = "",
    val modo: ModoHorario = ModoHorario.LIBRE,
    val parteInicio: Int = 6 * 60,
    val parteFin: Int = 12 * 60,
    val cadaMin: Int = 120,
    val cadaDesde: Int = 8 * 60,
    val cadaHasta: Int = 20 * 60,
    val regla: ReglaDia = ReglaDia.META,
    val reglaN: Int = 1,
    val aviso: Boolean = false,
    val avisoAntes: Int = 0,
    val avisoHora: Int = 20 * 60,
    val enReloj: Boolean = true,
    val orden: Int = 0,
    val archivado: Boolean = false,
    /** Día en que se creó, contado desde 1970. */
    val creado: Long = 0,
) {
    companion object {
        const val TODOS_LOS_DIAS = 127
    }
}

/** Una hora del día para un hábito. Con duración 0 se ve como un punto en el reloj. */
@Serializable
@Entity(
    tableName = "horarios",
    foreignKeys = [
        ForeignKey(
            entity = Habito::class,
            parentColumns = ["id"],
            childColumns = ["habitoId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("habitoId")],
)
data class Horario(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val habitoId: Long = 0,
    val inicio: Int,
    val duracion: Int = 0,
    /** Día de la semana en que vale: 0 es lunes y 6 es domingo. [CADA_DIA] cuando es igual todos los días. */
    @ColumnInfo(defaultValue = "-1") val dia: Int = CADA_DIA,
) {
    companion object {
        const val CADA_DIA = -1
    }
}

/** Algo que hiciste: una marca, una cantidad o una sesión de tiempo. */
@Serializable
@Entity(
    tableName = "registros",
    foreignKeys = [
        ForeignKey(
            entity = Habito::class,
            parentColumns = ["id"],
            childColumns = ["habitoId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("habitoId", "dia")],
)
data class Registro(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val habitoId: Long,
    val dia: Long,
    val valor: Double,
    /** A qué horario del día corresponde. -1 cuando no es de ninguno en particular. */
    val tramo: Int = SIN_TRAMO,
    /** Lo que pedía el hábito ese día, para que editarlo después no cambie el historial ni rompa la racha. */
    val meta: Double = 0.0,
    /** Horarios que hacían falta ese día, [POR_CANTIDAD] si se decidía por la meta, o 0 si no se sabe. */
    val necesarios: Int = 0,
    val momento: Long = 0,
    val segundos: Long = 0,
    val inicio: Long = 0,
    /** Cuándo estuvo en pausa el cronómetro, en segundos desde el inicio: «600-1800». Ver [com.edwardgmx.orbita.dominio.Medidos]. */
    val pausas: String = "",
) {
    companion object {
        const val SIN_TRAMO = -1
        const val POR_CANTIDAD = -1
    }
}

/** Un ajuste solo para un día: mover un horario u omitirlo. El tramo -1 es el día completo. */
@Serializable
@Entity(
    tableName = "cambios",
    foreignKeys = [
        ForeignKey(
            entity = Habito::class,
            parentColumns = ["id"],
            childColumns = ["habitoId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("habitoId", "dia", "tramo", unique = true)],
)
data class CambioDia(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val habitoId: Long,
    val dia: Long,
    val tramo: Int,
    val inicio: Int? = null,
    val omitido: Boolean = false,
)

@Serializable
@Entity(tableName = "listas")
data class ListaTareas(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val nombre: String,
    val orden: Int = 0,
)

@Serializable
@Entity(tableName = "tareas", indices = [Index("listaId")])
data class Tarea(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val titulo: String,
    val listaId: Long,
    val dia: Long? = null,
    /** Minuto del día. Es opcional: sin hora solo aparece en la lista. */
    val hora: Int? = null,
    val duracion: Int = 0,
    val hecha: Boolean = false,
    val hechaEn: Long = 0,
    val aviso: Boolean = false,
    val avisoAntes: Int = 0,
    val nota: String = "",
    val orden: Int = 0,
)

enum class TipoFijo { CLASE, TRABAJO, OTRO }

/** Cómo se ve un horario fijo en el reloj: como cualquier bloque, como una zona detrás de lo demás, o de ninguna forma. */
enum class EnReloj { BLOQUE, FONDO, NO }

/** Un rato que se repite cada semana, como una clase o el trabajo. No se marca como hecho ni cuenta para rachas. */
@Serializable
@Entity(tableName = "fijos")
data class Fijo(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val nombre: String,
    val lugar: String = "",
    val tipo: TipoFijo = TipoFijo.CLASE,
    val icono: String = "graduacion",
    val color: Int = 0,
    val enReloj: EnReloj = EnReloj.BLOQUE,
    val aviso: Boolean = false,
    val avisoAntes: Int = 10,
    val pausado: Boolean = false,
    /** Último día en que vale. null si no termina. */
    val hasta: Long? = null,
    /** Días sueltos en que no va, separados por comas. */
    val saltados: String = "",
)

/** Un rato de un horario fijo en un día de la semana: 0 es lunes. Puede terminar al día siguiente. */
@Serializable
@Entity(
    tableName = "horas_fijas",
    foreignKeys = [
        ForeignKey(
            entity = Fijo::class,
            parentColumns = ["id"],
            childColumns = ["fijoId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("fijoId")],
)
data class HoraFija(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val fijoId: Long = 0,
    val dia: Int,
    val inicio: Int,
    val duracion: Int,
) {
    val fin: Int get() = inicio + duracion
}

/** Evento leído del calendario del teléfono. Nunca se guarda ni se modifica. */
data class Evento(
    val id: Long,
    val titulo: String,
    val inicio: Long,
    val fin: Long,
    val todoElDia: Boolean,
    val color: Int,
    val calendario: Long,
    val lugar: String = "",
    /** Es el evento para dormir y se muestra como horas de sueño, no como un bloque más. */
    val dormir: Boolean = false,
)

data class CalendarioTelefono(val id: Long, val nombre: String, val cuenta: String, val color: Int)
