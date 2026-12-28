package com.edwardgmx.orbita.datos

import android.content.Context
import com.edwardgmx.orbita.dominio.Sueno
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

enum class Tema { OSCURO, CLARO, SISTEMA }
enum class Letra { REDONDA, CLARA, CLASICA }
enum class Contorno { SUAVE, RECTO, PILDORA }
enum class Seccion { RELOJ, HABITOS, SIGUIENTE, TAREAS }

@Serializable
data class Ajustes(
    val bienvenida: Boolean = true,
    val tema: Tema = Tema.OSCURO,
    val acento: Int = 0,
    val letra: Letra = Letra.REDONDA,
    val contorno: Contorno = Contorno.SUAVE,
    val secciones: List<Seccion> = listOf(Seccion.RELOJ, Seccion.HABITOS, Seccion.SIGUIENTE, Seccion.TAREAS),
    val ocultas: Set<Seccion> = setOf(Seccion.SIGUIENTE, Seccion.TAREAS),
    val reloj12: Boolean = false,
    val suenoActivo: Boolean = true,
    val suenoInicio: Int = 23 * 60,
    val suenoFin: Int = 7 * 60,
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
    val sueno: Sueno get() = Sueno(suenoActivo, suenoInicio, suenoFin)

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
