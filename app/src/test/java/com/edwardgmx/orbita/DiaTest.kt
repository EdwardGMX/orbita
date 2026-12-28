package com.edwardgmx.orbita

import com.edwardgmx.orbita.datos.Datos
import com.edwardgmx.orbita.datos.Evento
import com.edwardgmx.orbita.datos.Habito
import com.edwardgmx.orbita.datos.Horario
import com.edwardgmx.orbita.datos.ListaTareas
import com.edwardgmx.orbita.datos.ModoHorario
import com.edwardgmx.orbita.datos.Registro
import com.edwardgmx.orbita.datos.Tarea
import com.edwardgmx.orbita.datos.TipoHabito
import com.edwardgmx.orbita.dominio.Avisos
import com.edwardgmx.orbita.dominio.Dia
import com.edwardgmx.orbita.dominio.Estadisticas
import com.edwardgmx.orbita.dominio.Fechas
import com.edwardgmx.orbita.dominio.Forma
import com.edwardgmx.orbita.dominio.Origen
import com.edwardgmx.orbita.dominio.Periodo
import com.edwardgmx.orbita.dominio.Sueno
import com.edwardgmx.orbita.dominio.Unidades
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class DiaTest {
    private val zona = ZoneId.of("America/Mexico_City")
    private val fecha = LocalDate.of(2026, 12, 28)
    private val hoy = fecha.toEpochDay()

    private fun ms(hora: Int, minuto: Int = 0, dia: LocalDate = fecha) = dia.atTime(hora, minuto).atZone(zona).toInstant().toEpochMilli()

    private val cafe = Evento(7, "Café con Luis", ms(16), ms(17, 30), false, 0xFF3F51B5.toInt(), 1)
    private val ingles = Habito(1, "Video-inglés", TipoHabito.MEDIBLE, "min", 30.0, modo = ModoHorario.EXACTA, aviso = true, avisoAntes = 10, creado = hoy - 5)
    private val leer = Habito(2, "Leer", TipoHabito.MEDIBLE, "págs.", 20.0, modo = ModoHorario.PARTE, parteInicio = 1200, parteFin = 1380, creado = hoy - 5)
    private val tarea = Tarea(3, "Enviar avance", 1, hoy, 1200, aviso = true)
    private val datos = Datos.de(
        listOf(ingles, leer), listOf(Horario(1, 1, 1110, 45)), emptyList(), emptyList(), listOf(tarea), listOf(ListaTareas(1, "Mis tareas")),
    )

    @Test
    fun `junta eventos habitos y tareas en orden`() {
        val e = Dia.elementos(datos, listOf(cafe), hoy, zona)
        assertEquals(listOf("Café con Luis", "Video-inglés", "Enviar avance", "Leer"), e.map { it.titulo })
        assertEquals(listOf(Forma.BLOQUE, Forma.BLOQUE, Forma.PUNTO, Forma.FRANJA), e.map { it.forma })
        assertEquals(960 to 1050, e[0].inicio to e[0].fin)
        assertEquals("cafe", e[0].icono)
    }

    @Test
    fun `cuenta lo que falta y el tiempo libre`() {
        val e = Dia.elementos(datos, listOf(cafe), hoy, zona)
        val m = Dia.momento(e, 874)
        assertEquals("En 1 h 26 min", m.linea)
        assertEquals("Café con Luis", m.titulo)
        assertEquals(60, Dia.libreDespues(e, e[0], Sueno()))
        assertEquals(45, Dia.libreDespues(e, e[1], Sueno()))
        assertEquals(180, Dia.libreDespues(e, e[2], Sueno()))
    }

    @Test
    fun `avisa lo que queda de un evento en curso`() {
        val e = Dia.elementos(datos, listOf(cafe), hoy, zona)
        val m = Dia.momento(e, 1000)
        assertTrue(m.enCurso)
        assertEquals("Quedan 50 min", m.linea)
    }

    @Test
    fun `los eventos que cruzan la medianoche se ven los dos dias`() {
        val fiesta = Evento(8, "Fiesta", ms(22), ms(2, 0, fecha.plusDays(1)), false, 0, 1)
        assertEquals(1320 to 1560, Dia.elementos(Datos(), listOf(fiesta), hoy, zona).single().let { it.inicio to it.fin })
        assertEquals(0 to 120, Dia.elementos(Datos(), listOf(fiesta), hoy + 1, zona).single().let { it.inicio to it.fin })
        assertEquals(1, Dia.conManana(Datos(), listOf(fiesta), hoy, zona).size)
    }

    @Test
    fun `los eventos de todo el dia van aparte`() {
        val inicio = fecha.atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli()
        val cumple = Evento(9, "Cumpleaños", inicio, inicio + 86_400_000, true, 0, 1)
        assertTrue(Dia.elementos(Datos(), listOf(cumple), hoy, zona).isEmpty())
        assertEquals(1, Dia.todoElDia(listOf(cumple), hoy).size)
        assertEquals(0, Dia.todoElDia(listOf(cumple), hoy + 1).size)
        assertEquals(0, Dia.todoElDia(listOf(cumple), hoy - 1).size)
    }

    @Test
    fun `los recordatorios salen en orden y respetan la anticipacion`() {
        val a = Avisos.proximos(datos, LocalDateTime.of(2026, 12, 28, 14, 34), dias = 0)
        assertEquals(listOf(LocalDateTime.of(2026, 12, 28, 18, 20), LocalDateTime.of(2026, 12, 28, 20, 0)), a.map { it.cuando })
        assertTrue(a[1].esTarea)
        assertEquals("Empieza a las 6:30 pm, 45 min", a[0].texto)
    }

    @Test
    fun `lo ya cumplido no avisa`() {
        val hecho = Datos.de(listOf(ingles), listOf(Horario(1, 1, 1110, 45)), listOf(Registro(1, 1, hoy, 30.0)), emptyList(), listOf(tarea.copy(hecha = true)), emptyList())
        assertTrue(Avisos.proximos(hecho, LocalDateTime.of(2026, 12, 28, 8, 0), dias = 0).isEmpty())
    }

    @Test
    fun `los textos de tiempo son cortos y claros`() {
        assertEquals("1 h 26 min", Fechas.duracion(86))
        assertEquals("1h30", Fechas.duracionCorta(90))
        assertEquals("45m", Fechas.duracionCorta(45))
        assertEquals("4:00 a 5:30 pm", Fechas.rango(960, 1050))
        assertEquals("11:30 am a 12:15 pm", Fechas.rango(690, 735))
        assertEquals("12:00 am", Fechas.hora(1440))
        assertEquals("24:18", Fechas.cronometro(1458))
        assertEquals("1:02:05", Fechas.cronometro(3725))
        assertEquals("Lunes 28 de diciembre", Fechas.larga(hoy))
    }

    @Test
    fun `las cantidades se leen y se escriben bien`() {
        assertEquals("1.25 de 2.5 L", Unidades.avance(1.25, 2.5, "L"))
        assertEquals("8,000 pasos", Unidades.cantidad(8000.0, "pasos"))
        assertEquals("$1,250.50", Unidades.cantidad(1250.5, "$"))
        assertEquals("+250 ml", Unidades.suma(0.25, "L"))
        assertEquals("+30 min", Unidades.suma(0.5, "h"))
        assertEquals("360 ml", Unidades.amable(2.5 / 7, "L"))
        assertEquals(1.5, Unidades.leer("1,5"))
        assertEquals(1500.0, Unidades.leer("1,500"))
        assertNull(Unidades.leer("hola"))
    }

    @Test
    fun `el resumen del mes parte las semanas en lunes`() {
        val h = Habito(1, "x", creado = LocalDate.of(2026, 12, 1).toEpochDay())
        val regs = (h.creado..hoy - 1).map { Registro(habitoId = 1, dia = it, valor = 1.0) }
        val r = Estadisticas.resumen(Datos.de(listOf(h), emptyList(), regs, emptyList(), emptyList(), emptyList()), Periodo.MES, hoy)
        assertEquals(listOf("1 al 6", "7 al 13", "14 al 20", "21 al 27", "28 al 31"), r.barras.map { it.etiqueta })
        assertEquals(100, r.porcentaje)
        assertEquals("en diciembre", r.titulo)
        assertEquals(27, r.logros)
    }
}
