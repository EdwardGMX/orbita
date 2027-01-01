package com.edwardgmx.orbita.widgets

import android.content.Context
import com.edwardgmx.orbita.datos.Habito
import com.edwardgmx.orbita.datos.JSON
import com.edwardgmx.orbita.datos.Tema
import com.edwardgmx.orbita.datos.TipoHabito
import com.edwardgmx.orbita.dominio.Periodo
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString

/** Qué hay que elegir para que el widget tenga sentido. */
enum class Pide { NADA, HABITO, HABITO_OPCIONAL, LISTA }

/** Los 29 widgets. El tamaño está en celdas de la pantalla de inicio. */
enum class TipoWidget(
    val clase: Class<out BaseWidget>,
    val nombre: String,
    val nota: String,
    val columnas: Int,
    val filas: Int,
    val pide: Pide = Pide.NADA,
    /** Cambia con la hora, así que se vuelve a dibujar cada minuto mientras la pantalla está encendida. */
    val reloj: Boolean = false,
    /** El periodo con el que empieza, si se puede elegir entre semana, mes y año. */
    val periodo: Periodo? = null,
) {
    RELOJ(WidgetReloj::class.java, "Reloj del día", "Todo tu día, cuánto falta y tu tiempo libre", 4, 4, reloj = true),
    RELOJ_CHICO(WidgetRelojChico::class.java, "Reloj pequeño", "La hora y tu día alrededor", 2, 2, reloj = true),
    RELOJ_SIGUIENTE(WidgetRelojSiguiente::class.java, "Reloj con lo siguiente", "El reloj y las dos cosas que vienen", 4, 2, reloj = true),
    SIGUIENTE(WidgetSiguiente::class.java, "Lo que sigue", "Cuánto falta y cuánto dura", 4, 2, reloj = true),
    AGENDA(WidgetAgenda::class.java, "Agenda", "Eventos, hábitos y tareas en orden", 4, 4, reloj = true),
    AGENDA_HORA(WidgetAgendaHora::class.java, "Agenda con la hora", "Lo que pasó, la hora y lo que falta, para marcarlo aquí", 4, 4, reloj = true),
    PARTES(WidgetPartes::class.java, "Mañana, tarde y noche", "Tus hábitos de cada parte del día, a un toque", 4, 2, reloj = true),
    SIN_HORA(WidgetSinHora::class.java, "Hoy, sin hora", "Hábitos y tareas para cuando puedas", 4, 3),
    HORARIO(WidgetHorario::class.java, "Horario de la semana", "Tus clases y tu trabajo de un vistazo", 4, 4, reloj = true),
    PROXIMA(WidgetProxima::class.java, "Próxima clase", "O tu trabajo: cuánto falta y dónde es", 2, 2, reloj = true),
    LISTA(WidgetLista::class.java, "Lista de hábitos", "Márcalos sin abrir la app", 4, 4),
    AVANCE(WidgetAvance::class.java, "Avance del día", "Cuántos hábitos llevas hoy", 2, 2),
    SEMANA(WidgetSemana::class.java, "Hábitos en 7 días", "Todos tus hábitos de la semana", 4, 4),
    TARJETA(WidgetTarjeta::class.java, "Tarjeta de un hábito", "Meses de historial y tu racha", 4, 2, Pide.HABITO),
    SI_NO(WidgetSiNo::class.java, "Hábito de sí o no", "Un toque para marcarlo", 2, 2, Pide.HABITO),
    MEDIBLE(WidgetMedible::class.java, "Hábito medible", "Suma sin abrir la app", 2, 2, Pide.HABITO),
    RAPIDO(WidgetRapido::class.java, "Registro rápido", "Dos cantidades a un toque", 4, 1, Pide.HABITO),
    RACHA(WidgetRacha::class.java, "Racha", "Los días que llevas seguidos", 2, 2, Pide.HABITO),
    MES(WidgetMes::class.java, "Mes de un hábito", "El calendario del mes", 4, 3, Pide.HABITO),
    AVANCES(WidgetAvances::class.java, "Avances del mes", "Qué tanto cumples cada hábito", 4, 2),
    CONSTANCIA(WidgetConstancia::class.java, "Tu constancia", "Meses de cuadritos con todos tus hábitos", 4, 2),
    CAMBIOS(WidgetCambios::class.java, "Qué subió y qué bajó", "Cada hábito contra el periodo anterior", 4, 3, periodo = Periodo.MES),
    EN_QUE(WidgetEnQue::class.java, "En qué se fue tu tiempo", "Tus horas repartidas por hábito", 4, 3, periodo = Periodo.SEMANA),
    MEDICION(WidgetMedicion::class.java, "Mediciones de un hábito", "Total, promedio y tu mejor día", 4, 2, Pide.HABITO, periodo = Periodo.SEMANA),
    TIEMPO(WidgetTiempo::class.java, "Tiempo de la semana", "Horas por día, de uno o de todos", 4, 2, Pide.HABITO_OPCIONAL),
    CRONOMETRO(WidgetCronometro::class.java, "Cronómetro", "Pausa y termina desde aquí", 4, 1),
    INICIAR(WidgetIniciar::class.java, "Iniciar cronómetro", "Tres hábitos a un toque", 4, 1),
    AGREGAR(WidgetAgregar::class.java, "Agregar rápido", "Hábito, tarea o tiempo", 4, 1),
    TAREAS(WidgetTareas::class.java, "Tareas", "Tus pendientes, se completan aquí mismo", 4, 3, Pide.LISTA);

    /** Si dibuja el reloj del día. */
    val conEsfera: Boolean get() = this == RELOJ || this == RELOJ_CHICO || this == RELOJ_SIGUIENTE

    /** Si este hábito se puede usar en el widget. */
    fun sirve(h: Habito): Boolean = !h.archivado && when (this) {
        SI_NO -> h.tipo != TipoHabito.MEDIBLE
        MEDIBLE, RAPIDO, MEDICION -> h.tipo == TipoHabito.MEDIBLE
        TIEMPO -> h.tipo != TipoHabito.DEJAR
        else -> true
    }

    companion object {
        fun de(clase: String?): TipoWidget? = entries.firstOrNull { it.clase.name == clase }
    }
}

/** Lo que se eligió para un widget en particular. Lo que está en null sigue a la app. */
@Serializable
data class OpcionesWidget(
    val habito: Long = 0,
    val lista: Long = 0,
    val tema: Tema? = null,
    /** Cambia con el botón del propio widget. Mientras no se toque, sigue a la app. */
    val reloj12: Boolean? = null,
    /** En los de reloj: una línea para cada hábito sin hora exacta, o todos en una. */
    val lineasSeparadas: Boolean? = null,
    val opacidad: Int = 100,
    val periodo: Periodo? = null,
) {
    companion object {
        private fun prefs(ctx: Context) = ctx.getSharedPreferences("widgets", Context.MODE_PRIVATE)

        fun leer(ctx: Context, id: Int): OpcionesWidget = prefs(ctx).getString("w$id", null)
            ?.let { runCatching { JSON.decodeFromString<OpcionesWidget>(it) }.getOrNull() } ?: OpcionesWidget()

        fun guardar(ctx: Context, id: Int, o: OpcionesWidget) = prefs(ctx).edit().putString("w$id", JSON.encodeToString(o)).apply()

        fun borrar(ctx: Context, ids: IntArray) = prefs(ctx).edit().also { e -> ids.forEach { e.remove("w$it") } }.apply()
    }
}
