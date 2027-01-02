package com.edwardgmx.orbita.datos

import android.content.Context
import com.edwardgmx.orbita.dominio.LugarSinHora
import com.edwardgmx.orbita.dominio.Noche
import com.edwardgmx.orbita.dominio.Sueno
import com.edwardgmx.orbita.dominio.Suenos
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

enum class Tema { OSCURO, CLARO, SISTEMA }
enum class Letra { REDONDA, CLARA, CLASICA }
enum class Contorno { SUAVE, RECTO, PILDORA }

/** Superficies lisas, o vidrio en capas con la luz del momento. */
enum class Estilo { SOLIDO, VIDRIO }
enum class Grosor { LIGERO, MEDIO, DENSO }
/** De dónde sale el color de la luz: de la hora, del color principal o de ninguno. */
enum class LuzAmbiental { HORA, COLOR, APAGADA }
enum class Seccion { RELOJ, HABITOS, SIGUIENTE, TAREAS }

@Serializable
data class Ajustes(
    val bienvenida: Boolean = true,
    val tema: Tema = Tema.OSCURO,
    val acento: Int = 0,
    val letra: Letra = Letra.REDONDA,
    val contorno: Contorno = Contorno.SUAVE,
    val estilo: Estilo = Estilo.VIDRIO,
    val grosor: Grosor = Grosor.MEDIO,
    val luz: LuzAmbiental = LuzAmbiental.HORA,
    val secciones: List<Seccion> = listOf(Seccion.RELOJ, Seccion.HABITOS, Seccion.SIGUIENTE, Seccion.TAREAS),
    val ocultas: Set<Seccion> = setOf(Seccion.SIGUIENTE, Seccion.TAREAS),
    val agendaSinHora: LugarSinHora = LugarSinHora.DESPUES,
    /** La tarjeta de lo que no tiene hora se queda como se dejó. */
    val agendaSinHoraCerrada: Boolean = false,
    /** En la agenda, los ratos de cada hábito con sus pausas. Si no, una sola tarjeta por hábito. */
    val agendaMedido: Boolean = false,
    val reloj12: Boolean = false,
    /** En el reloj, cada hábito de una parte del día con su propia línea, o todos en una. */
    val lineasSeparadas: Boolean = true,
    val suenoActivo: Boolean = true,
    val suenoInicio: Int = 23 * 60,
    val suenoFin: Int = 7 * 60,
    /** Una noche por día de la semana, de lunes a domingo. Vacía cuando todas son iguales. */
    val suenoNoches: List<Noche> = emptyList(),
    /** Usar los eventos para dormir del calendario, los días que haya. */
    val suenoCalendario: Boolean = false,
    /** 0 es lunes y 6 es domingo. */
    val inicioSemana: Int = 0,
    val calendario: Boolean = true,
    val calendariosOcultos: Set<Long> = emptySet(),
    val avisos: Boolean = true,
    val posponer: Int = 10,
    val vibrar: Boolean = true,
    val sonarAlTerminar: Boolean = true,
    val pantallaEncendida: Boolean = false,
    val categorias: List<String> = emptyList(),
    val unidades: List<String> = emptyList(),
) {
    /** La noche que empieza un día de la semana: 0 es lunes. */
    fun noche(indice: Int): Noche = suenoNoches.getOrNull(indice) ?: Noche.de(suenoInicio, suenoFin)

    /** Las horas de sueño que se ven en un día. */
    fun sueno(dia: Long, eventos: List<Evento> = emptyList()): Sueno = if (suenoActivo) Suenos.de(::noche, dia, eventos) else Sueno.NADA

    /** Señala los eventos para dormir, si la persona pidió usarlos. */
    fun conSueno(eventos: List<Evento>): List<Evento> =
        if (!suenoActivo || !suenoCalendario) eventos else eventos.map { if (Suenos.esDormir(it)) it.copy(dormir = true) else it }

    companion object {
        val CATEGORIAS = listOf("Salud", "Estudio", "Trabajo", "Casa", "Dinero", "Social", "Arte")
    }
}

val JSON = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
    coerceInputValues = true
}

class AlmacenAjustes(ctx: Context) {
    private val prefs = ctx.getSharedPreferences("ajustes", Context.MODE_PRIVATE)
    private val _estado = MutableStateFlow(leer())
    val estado: StateFlow<Ajustes> = _estado.asStateFlow()
    val valor: Ajustes get() = _estado.value

    private fun leer(): Ajustes = prefs.getString("todo", null)
        ?.let { runCatching { JSON.decodeFromString<Ajustes>(it) }.getOrNull() } ?: Ajustes()

    @Synchronized
    fun cambiar(f: (Ajustes) -> Ajustes) {
        val nuevo = f(_estado.value)
        if (nuevo == _estado.value) return
        _estado.value = nuevo
        prefs.edit().putString("todo", JSON.encodeToString(nuevo)).apply()
    }
}
