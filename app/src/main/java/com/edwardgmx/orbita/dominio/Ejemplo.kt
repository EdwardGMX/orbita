package com.edwardgmx.orbita.dominio

import com.edwardgmx.orbita.datos.Datos
import com.edwardgmx.orbita.datos.EnReloj
import com.edwardgmx.orbita.datos.Fijo
import com.edwardgmx.orbita.datos.Frecuencia
import com.edwardgmx.orbita.datos.Habito
import com.edwardgmx.orbita.datos.HoraFija
import com.edwardgmx.orbita.datos.Horario
import com.edwardgmx.orbita.datos.ListaTareas
import com.edwardgmx.orbita.datos.ModoHorario
import com.edwardgmx.orbita.datos.Registro
import com.edwardgmx.orbita.datos.ReglaDia
import com.edwardgmx.orbita.datos.Tarea
import com.edwardgmx.orbita.datos.TipoFijo
import com.edwardgmx.orbita.datos.TipoHabito
import java.time.LocalDate
import java.time.ZoneId
import kotlin.random.Random

/** Hábitos sugeridos para empezar, y datos de muestra para las vistas previas y las pruebas. */
object Ejemplo {
    val INICIALES: List<Habito> = listOf(
        Habito(nombre = "Tomar agua", tipo = TipoHabito.MEDIBLE, unidad = "L", meta = 2.0, paso = 0.25, icono = "agua", color = 5, categoria = "Salud"),
        Habito(nombre = "Hacer ejercicio", icono = "pesa", color = 3, categoria = "Salud", frecuencia = Frecuencia.VECES_SEMANA, vecesSemana = 4),
        Habito(nombre = "Leer", tipo = TipoHabito.MEDIBLE, unidad = "págs.", meta = 10.0, paso = 5.0, icono = "libro", color = 4, categoria = "Estudio", modo = ModoHorario.PARTE, parteInicio = 1200, parteFin = 1380),
        Habito(nombre = "Estudiar", tipo = TipoHabito.MEDIBLE, unidad = "min", meta = 45.0, paso = 15.0, icono = "graduacion", color = 2, categoria = "Estudio"),
        Habito(nombre = "Practicar inglés", tipo = TipoHabito.MEDIBLE, unidad = "min", meta = 20.0, paso = 5.0, icono = "idiomas", color = 1, categoria = "Estudio"),
        Habito(nombre = "Sin refresco", tipo = TipoHabito.DEJAR, icono = "sin_refresco", color = 0, categoria = "Salud"),
        Habito(nombre = "Caminar", tipo = TipoHabito.MEDIBLE, unidad = "pasos", meta = 8000.0, paso = 1000.0, icono = "pasos", color = 7, categoria = "Salud"),
        Habito(nombre = "Meditar", tipo = TipoHabito.MEDIBLE, unidad = "min", meta = 10.0, paso = 5.0, icono = "flor", color = 6, categoria = "Salud", modo = ModoHorario.PARTE),
        Habito(nombre = "Ahorrar", tipo = TipoHabito.MEDIBLE, unidad = "$", meta = 50.0, paso = 10.0, icono = "alcancia", color = 8, categoria = "Dinero"),
        Habito(nombre = "Dormir a tiempo", icono = "luna", color = 10, categoria = "Salud"),
    )

    /** Un día cualquiera, para enseñar el reloj antes de que haya datos. */
    fun dia(): List<Elemento> = listOf(
        Elemento("1", Origen.HABITO, Forma.BLOQUE, "Ejercicio", 7 * 60, 7 * 60 + 45, 3, true, "pesa", hecho = true),
        Elemento("2", Origen.HABITO, Forma.BLOQUE, "Estudiar", 10 * 60, 11 * 60 + 30, 2, true, "graduacion", hecho = true),
        Elemento("3", Origen.EVENTO, Forma.BLOQUE, "Comida con Ana", 16 * 60, 17 * 60 + 30, 0xFF7DB7FF.toInt(), false, "comida"),
        Elemento("4", Origen.TAREA, Forma.PUNTO, "Enviar reporte", 18 * 60 + 30, 18 * 60 + 30, icono = "tarea"),
        Elemento("5", Origen.HABITO, Forma.PUNTO, "Inglés", 20 * 60, 20 * 60, 1, true, "idiomas"),
        Elemento("6", Origen.HABITO, Forma.FRANJA, "Leer", 20 * 60, 23 * 60, 4, true, "libro"),
    )

    /** Los mismos datos con una semana de clases y trabajo, para enseñar lo que usa horarios fijos. */
    fun conHorarios(d: Datos): Datos {
        val fijos = listOf(
            Fijo(1, "Cálculo", "Salón 12", color = 1, icono = "calculadora"), Fijo(2, "Física", "Salón 8", color = 4, icono = "cohete"),
            Fijo(3, "Programación", "Laboratorio 3", color = 0, icono = "codigo"), Fijo(4, "Trabajo", tipo = TipoFijo.TRABAJO, color = 3, icono = "maletin", enReloj = EnReloj.FONDO),
        )
        val horas = listOf(
            Triple(1L, listOf(0, 2, 4), 480 to 90), Triple(2L, listOf(1, 3), 480 to 120), Triple(3L, listOf(0, 2), 900 to 60),
            Triple(3L, listOf(4), 600 to 90), Triple(4L, listOf(1, 3), 780 to 300), Triple(4L, listOf(5), 540 to 300),
        ).flatMap { (fijo, dias, rato) -> dias.map { Triple(fijo, it, rato) } }
            .mapIndexed { i, (fijo, dia, rato) -> HoraFija(i + 1L, fijo, dia, rato.first, rato.second) }
        return d.copy(fijos = fijos, horasFijas = horas.groupBy { it.fijoId })
    }

    /** Los mismos datos con hábitos para la mañana, la tarde y la noche, que no tienen hora exacta. */
    fun conPartes(d: Datos, hoy: Long): Datos {
        val creado = hoy - 70
        fun parte(id: Long, nombre: String, icono: String, color: Int, minutos: Double, desde: Int, hasta: Int) =
            Habito(id, nombre, TipoHabito.MEDIBLE, "min", minutos, 5.0, icono, color, modo = ModoHorario.PARTE, parteInicio = desde * 60, parteFin = hasta * 60, orden = 10 + id.toInt(), creado = creado)
        val nuevos = listOf(
            parte(21, "Meditar", "flor", 0, 10.0, 6, 12), parte(22, "Vocabulario", "idiomas", 5, 10.0, 6, 12),
            parte(23, "Caminar", "pasos", 3, 45.0, 12, 20), parte(24, "Repasar", "lapiz", 2, 60.0, 12, 20),
        ) + Habito(25, "Tocar guitarra", icono = "guitarra", color = 4, modo = ModoHorario.EXACTA, orden = 40, creado = creado)
        val cero = LocalDate.ofEpochDay(hoy).atTime(6, 50).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        return d.copy(
            habitos = d.habitos.filter { it.id == 2L || it.id == 5L } + nuevos,
            horarios = mapOf(25L to listOf(Horario(25, 25, 18 * 60, 60))),
            registros = d.registros.filterKeys { it == 2L || it == 5L } + (22L to mapOf(hoy to listOf(Registro(9001, 22, hoy, 10.0, meta = 10.0, momento = cero)))),
        )
    }

    /** Dos meses de datos inventados, siempre iguales para el mismo día. */
    fun datos(hoy: Long): Datos {
        val inicio = hoy - 70
        val habitos = listOf(
            Habito(1, "Ejercicio", icono = "pesa", color = 3, categoria = "Salud", modo = ModoHorario.EXACTA, frecuencia = Frecuencia.DIAS, dias = 0b0111111, aviso = true, orden = 0, creado = inicio),
            Habito(2, "Agua", TipoHabito.MEDIBLE, "L", 2.5, 0.25, "agua", 5, "Salud", orden = 1, creado = inicio),
            Habito(3, "Estudiar", TipoHabito.MEDIBLE, "h", 2.0, 0.5, "graduacion", 2, "Estudio", modo = ModoHorario.EXACTA, regla = ReglaDia.META, aviso = true, avisoAntes = 10, orden = 2, creado = inicio),
            Habito(4, "Inglés", TipoHabito.MEDIBLE, "min", 20.0, 5.0, "audifonos", 1, "Estudio", modo = ModoHorario.EXACTA, orden = 3, creado = inicio),
            Habito(5, "Leer", TipoHabito.MEDIBLE, "págs.", 15.0, 5.0, "libro", 4, "Estudio", modo = ModoHorario.PARTE, parteInicio = 1200, parteFin = 1380, orden = 4, creado = inicio),
            Habito(6, "Sin refresco", TipoHabito.DEJAR, icono = "sin_refresco", color = 0, categoria = "Salud", orden = 5, creado = inicio),
        )
        val horarios = listOf(
            Horario(1, 1, 7 * 60, 45), Horario(2, 3, 10 * 60, 60), Horario(3, 3, 18 * 60, 60), Horario(4, 4, 19 * 60 + 30, 0),
        )
        val azar = Random(7)
        val constancia = mapOf(1L to 0.85, 2L to 0.8, 3L to 0.7, 4L to 0.6, 5L to 0.55, 6L to 0.9)
        val registros = mutableListOf<Registro>()
        fun poner(h: Habito, dia: Long, valor: Double, tramo: Int = -1, segundos: Long = 0, minuto: Int = 0) {
            val ms = if (minuto > 0) LocalDate.ofEpochDay(dia).atTime(minuto / 60, minuto % 60).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli() else 0
            registros += Registro(
                registros.size + 1L, h.id, dia, valor, tramo, if (h.tipo == TipoHabito.MEDIBLE) h.meta else 0.0,
                // Lo de hoy no dice cuándo se anotó, para no depender de cuándo se genere.
                momento = if (dia < hoy) ms else 0, segundos = segundos, inicio = if (segundos > 0) ms else 0,
            )
        }
        for (dia in inicio until hoy) for (h in habitos) {
            if (!Reglas.toca(h, dia)) continue
            val bien = azar.nextDouble() < constancia.getValue(h.id) || dia >= hoy - 4 && h.id != 5L
            when {
                h.id == 3L -> {
                    poner(h, dia, 1.0, 0, 3600, 600 + azar.nextInt(0, 6) * 5)
                    if (bien) poner(h, dia, 1.0, 1, 3600, 1080)
                }
                h.id == 4L -> if (bien) poner(h, dia, 20.0, 0, 1200, 1170)
                h.tipo == TipoHabito.MEDIBLE -> poner(h, dia, if (bien) h.meta else Math.round(h.meta * azar.nextDouble(0.2, 0.8) / h.paso) * h.paso, minuto = if (h.id == 5L) 1290 else azar.nextInt(8, 20) * 60)
                bien -> poner(h, dia, 1.0, if (h.id == 1L) 0 else -1)
            }
        }
        poner(habitos[0], hoy, 1.0, 0)
        poner(habitos[1], hoy, 1.25)
        poner(habitos[2], hoy, 1.0, 0, 3600, 600)
        poner(habitos[5], hoy, 1.0)
        return Datos.de(
            habitos, horarios, registros.filter { it.valor > 0 }, emptyList(),
            listOf(
                Tarea(1, "Enviar el reporte", 1, hoy, 18 * 60 + 30, aviso = true, orden = 0),
                Tarea(2, "Comprar material", 1, hoy, null, orden = 1),
                Tarea(3, "Repasar apuntes", 1, hoy + 1, 9 * 60, 60, orden = 2),
                Tarea(4, "Renovar credencial", 1, orden = 3),
                Tarea(5, "Pagar internet", 1, hoy - 1, hecha = true, hechaEn = 1, orden = 4),
            ),
            listOf(ListaTareas(1, "Mis tareas", 0), ListaTareas(2, "Escuela", 1)),
        )
    }
}
