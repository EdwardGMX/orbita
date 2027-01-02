package com.edwardgmx.orbita

import com.edwardgmx.orbita.datos.Datos
import com.edwardgmx.orbita.datos.Evento
import com.edwardgmx.orbita.datos.Habito
import com.edwardgmx.orbita.datos.Horario
import com.edwardgmx.orbita.datos.ModoHorario
import com.edwardgmx.orbita.datos.Registro
import com.edwardgmx.orbita.datos.TipoHabito
import com.edwardgmx.orbita.dominio.Correcciones
import com.edwardgmx.orbita.dominio.Dia
import com.edwardgmx.orbita.dominio.Ejemplo
import com.edwardgmx.orbita.dominio.Estadisticas
import com.edwardgmx.orbita.dominio.Mediciones
import com.edwardgmx.orbita.dominio.Noche
import com.edwardgmx.orbita.dominio.Periodo
import com.edwardgmx.orbita.dominio.Reglas
import com.edwardgmx.orbita.dominio.Suenos
import java.time.LocalDate
import java.time.ZoneId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Horas distintas cada día, sueño, correcciones y mediciones. */
class TiempoTest {
    private val zona = ZoneId.of("America/Mexico_City")
    private val lunes = LocalDate.of(2026, 12, 28).toEpochDay()

    private fun ms(dia: Long, minuto: Int, segundos: Long = 0) =
        LocalDate.ofEpochDay(dia).atStartOfDay().plusMinutes(minuto.toLong()).plusSeconds(segundos).atZone(zona).toInstant().toEpochMilli()

    private val estudiar = Habito(1, "Estudiar", TipoHabito.MEDIBLE, "h", 2.0, 0.5, modo = ModoHorario.EXACTA, dias = 0b0000111, creado = lunes - 30)
    private val porDia = listOf(Horario(1, 1, 600, 120, 0), Horario(2, 1, 1140, 60, 1), Horario(3, 1, 480, 30, 2), Horario(4, 1, 1080, 60, 2))

    private fun datos(h: Habito, horarios: List<Horario>, registros: List<Registro> = emptyList()) =
        Datos.de(listOf(h), horarios, registros, emptyList(), emptyList(), emptyList())

    // --- Horas distintas cada día ---

    @Test
    fun `cada dia tiene sus horarios y su meta`() {
        val d = datos(estudiar, porDia)
        val l = Reglas.evaluar(d, estudiar, lunes)
        assertEquals(listOf(600), l.tramos.map { it.inicio })
        assertEquals(2.0, l.meta)
        val m = Reglas.evaluar(d, estudiar, lunes + 1)
        assertEquals(1140 to 1200, m.tramos.single().let { it.inicio to it.fin })
        assertEquals(1.0, m.meta)
        val x = Reglas.evaluar(d, estudiar, lunes + 2)
        assertEquals(listOf(480, 1080), x.tramos.map { it.inicio })
        assertEquals(1.5, x.meta)
        assertFalse(Reglas.evaluar(d, estudiar, lunes + 3).toca)
        assertEquals(1, Dia.elementos(d, emptyList(), lunes + 1, zona).size)
        assertEquals("1 h", Dia.elementos(d, emptyList(), lunes + 1, zona).single().nota)
        assertEquals(0, Dia.elementos(d, emptyList(), lunes + 3, zona).size)
    }

    @Test
    fun `marcar suma lo de ese dia y no la meta general`() {
        val base = Reglas.horariosBase(estudiar, Reglas.delDia(porDia, lunes + 1))
        assertEquals(1.0, Reglas.porcion(estudiar, base, 0, Reglas.metaDe(estudiar, Reglas.delDia(porDia, lunes + 1))))
        val hecho = datos(estudiar, porDia, listOf(Registro(1, 1, lunes + 1, 1.0, 0)))
        assertTrue(Reglas.evaluar(hecho, estudiar, lunes + 1).cumplido)
    }

    @Test
    fun `si algo no dura o no se mide en tiempo se conserva la meta`() {
        assertNull(Reglas.metaPorHorario(estudiar, listOf(Horario(1, 1, 600, 0, 0))))
        assertNull(Reglas.metaPorHorario(estudiar, listOf(Horario(1, 1, 600, 60))))
        assertNull(Reglas.metaPorHorario(estudiar.copy(unidad = "km"), listOf(Horario(1, 1, 600, 60, 0))))
    }

    @Test
    fun `los horarios de siempre siguen valiendo todos los dias`() {
        val d = datos(estudiar.copy(dias = 127), listOf(Horario(1, 1, 600, 120)))
        for (k in 0..6L) assertEquals(600, Reglas.evaluar(d, d.habitos[0], lunes + k).tramos.single().inicio)
    }

    // --- Sueño ---

    private val iguales = { _: Int -> Noche.de(23 * 60, 7 * 60) }

    @Test
    fun `la noche de ayer termina en la manana de hoy`() {
        val s = Suenos.de(iguales, lunes, emptyList(), zona)
        assertEquals(Noche(-60, 420), s.anterior)
        assertEquals(Noche(1380, 1860), s.esta)
        assertEquals(420, s.despertar(600))
        assertNull(s.despertar(300))
        assertEquals(1380, s.proximo(600))
        assertEquals(1380 + 1440, s.proximo(1400))
        assertNull(s.hoy(1400))
    }

    @Test
    fun `dormirse despues de medianoche sigue siendo la noche de ayer`() {
        assertEquals(Noche(1470, 1980), Noche.de(30, 9 * 60))
        assertEquals(Noche(1380, 1800), Noche.de(1380, 360))
        val finde = { i: Int -> if (i == 4) Noche.de(30, 9 * 60) else Noche.de(23 * 60, 7 * 60) }
        val sabado = Suenos.de(finde, lunes + 5, emptyList(), zona)
        assertEquals(Noche(30, 540), sabado.anterior)
        assertEquals(Noche(1380, 1860), sabado.esta)
        assertEquals(30, sabado.proximo(10))
    }

    @Test
    fun `el evento para dormir reemplaza a la zona gris y no sale dos veces`() {
        val e = Evento(1, "Dormir", ms(lunes, 0), ms(lunes, 480), false, 0, 1)
        assertTrue(Suenos.esDormir(e))
        assertFalse(Suenos.esDormir(e.copy(titulo = "Endormirse")))
        assertFalse(Suenos.esDormir(e.copy(fin = e.inicio + 3_600_000)))
        val marcado = e.copy(dormir = true)
        assertEquals(0, Dia.elementos(Datos(), listOf(marcado), lunes, zona).size)
        // En la agenda sale lo que falta por dormir, no lo de anoche.
        assertEquals(0, Dia.elementos(Datos(), listOf(marcado), lunes, zona, todo = true).size)
        assertEquals(1, Dia.elementos(Datos(), listOf(marcado.copy(inicio = ms(lunes, 1320), fin = ms(lunes, 1800))), lunes, zona, todo = true).size)
        val s = Suenos.de(iguales, lunes, listOf(marcado), zona)
        assertEquals(Noche(0, 480), s.anterior)
        // Las noches sin evento usan las horas de la app.
        assertEquals(Noche(1380, 1860), s.esta)
    }

    // --- Corregir un día ---

    private val sesion = Registro(5, 1, lunes, 1.0, meta = 2.0, momento = ms(lunes, 661), segundos = 3600, inicio = ms(lunes, 600, 12))

    @Test
    fun `lo que no se toca queda identico`() {
        val r = Correcciones.ratos(estudiar, lunes, listOf(sesion), emptyList(), zona).single()
        assertEquals(600 to 660, r.inicio to r.fin)
        assertEquals(sesion, Correcciones.registro(estudiar, lunes, r, 9, zona))
    }

    @Test
    fun `mover el inicio no mueve el final`() {
        val r = Correcciones.ratos(estudiar, lunes, listOf(sesion), emptyList(), zona).single()
        val antes = Correcciones.empezar(r, 570)
        assertEquals(570 to 660, antes.inicio to antes.fin)
        val g = Correcciones.registro(estudiar, lunes, antes, 9, zona)
        assertEquals(1.5, g.valor)
        assertEquals(5400, g.segundos)
        assertEquals(ms(lunes, 570), g.inicio)
        assertEquals(5, g.id)
        assertEquals(r, Correcciones.empezar(r, 660))
        assertEquals(r, Correcciones.empezar(r, -5))
    }

    @Test
    fun `mover el final cambia lo que duro`() {
        val r = Correcciones.ratos(estudiar, lunes, listOf(sesion), emptyList(), zona).single()
        assertEquals(75, Correcciones.terminar(r, 675).minutos)
        assertEquals(r, Correcciones.terminar(r, 600))
    }

    @Test
    fun `lo marcado en un horario toma su hora y lo suelto puede tomar una`() {
        val d = datos(estudiar, porDia)
        val tramos = Reglas.evaluar(d, estudiar, lunes).tramos
        val marcado = Registro(6, 1, lunes, 2.0, 0)
        assertEquals(600 to 720, Correcciones.ratos(estudiar, lunes, listOf(marcado), tramos, zona).single().let { it.inicio to it.fin })
        val suelto = Registro(7, 1, lunes, 0.5, momento = ms(lunes, 763))
        val r = Correcciones.ratos(estudiar, lunes, listOf(suelto), tramos, zona).single()
        assertNull(r.inicio)
        assertEquals(0.75, Correcciones.registro(estudiar, lunes, Correcciones.durar(r, 45), 9, zona).valor)
        assertEquals(0, Correcciones.registro(estudiar, lunes, Correcciones.durar(r, 45), 9, zona).segundos)
        assertEquals(730, Correcciones.ponerHora(r, lunes, zona).inicio)
    }

    @Test
    fun `un rato nuevo no queda en el futuro`() {
        assertEquals(600, Correcciones.nuevoRato(estudiar, lunes, emptyList(), null).inicio)
        assertEquals(850, Correcciones.nuevoRato(estudiar, lunes, emptyList(), 883).inicio)
        val r = Correcciones.ratos(estudiar, lunes, listOf(sesion), emptyList(), zona)
        assertEquals(690, Correcciones.nuevoRato(estudiar, lunes, r, null).inicio)
        assertEquals(640, Correcciones.nuevoRato(estudiar, lunes, r, 670).inicio)
    }

    @Test
    fun `no se inventa una hora que no ha llegado`() {
        val d = datos(estudiar, porDia)
        val tramos = Reglas.evaluar(d, estudiar, lunes).tramos
        // Se anotó solo la duración, y quedó en el horario de las 10.
        val duracion = Registro(7, 1, lunes, 0.75, 0, segundos = 45 * 60, momento = ms(lunes, 540))
        assertNull(Correcciones.ratos(estudiar, lunes, listOf(duracion), tramos, zona).single().inicio)
        // Se marcó el horario de las 10 a las 9.
        val antes = Registro(8, 1, lunes, 2.0, 0, momento = ms(lunes, 540))
        assertNull(Correcciones.ratos(estudiar, lunes, listOf(antes), tramos, zona).single().inicio)
        val x = datos(estudiar, porDia, listOf(duracion))
        assertEquals("Anotado a las 9:00 am", Mediciones.registros(x, zona = zona).single().filas.single().nota)
    }

    // --- Mediciones ---

    @Test
    fun `la frase reconoce uno o dos ratos del dia`() {
        fun horas(vararg p: Pair<Int, Float>) = (0..23).map { h -> p.toMap()[h] ?: 0f }
        assertEquals("Casi siempre entre 7 am y 8 am", Mediciones.frase(horas(7 to 1f, 18 to 0.3f)))
        assertEquals("Casi siempre de 10 am a 12 pm y de 6 pm a 7 pm", Mediciones.frase(horas(10 to 1f, 11 to 0.3f, 18 to 0.9f)))
        assertEquals("Repartido entre 8 am y 8 pm", Mediciones.frase((0..23).map { if (it in 8..19) 0.8f else 0f }))
        assertEquals("Casi siempre entre 10 pm y 12 am", Mediciones.frase(horas(22 to 1f, 23 to 1f)))
    }

    @Test
    fun `la semana suma y compara con la anterior`() {
        val l = (0..13L).map { k -> Registro(k + 1, 1, lunes - k, if (k < 7) 2.0 else 1.0, segundos = if (k < 7) 7200 else 3600, inicio = ms(lunes - k, 600)) }
        val m = Mediciones.de(datos(estudiar, emptyList(), l), estudiar, Periodo.SEMANA, lunes, zona = zona)
        assertEquals(14 * 3600.0, m.total)
        assertEquals("7 h más que la semana anterior", m.comparacion)
        assertEquals(7 to 7, m.activos to m.posibles)
        assertEquals(7200.0, m.meta)
        assertEquals("hoy", m.barras.last().etiqueta)
        assertEquals("Lun 28 dic: 2 h", m.barras.last().lectura)
        assertEquals("Casi siempre entre 10 am y 12 pm", m.frase)
    }

    @Test
    fun `un mes a medias se compara con los mismos dias`() {
        val dia15 = LocalDate.of(2026, 12, 15).toEpochDay()
        val l = listOf(
            Registro(1, 1, dia15, 3.0), Registro(2, 1, LocalDate.of(2026, 11, 10).toEpochDay(), 1.0), Registro(3, 1, LocalDate.of(2026, 11, 20).toEpochDay(), 9.0),
        )
        val m = Mediciones.de(datos(estudiar, emptyList(), l), estudiar, Periodo.MES, dia15, zona = zona)
        assertEquals("2 h más que a estas fechas de noviembre", m.comparacion)
        assertEquals(31, m.barras.size)
        assertEquals(15, m.posibles)
        assertEquals(16, m.barras.count { it.futura })
        val anio = Mediciones.de(datos(estudiar, emptyList(), l), estudiar, Periodo.ANIO, dia15, zona = zona)
        assertEquals("Mejor mes: noviembre", anio.comparacion)
        assertEquals("E", anio.barras.first().etiqueta)
    }

    @Test
    fun `los registros salen de lo nuevo a lo viejo con su hora`() {
        val agua = Habito(2, "Agua", TipoHabito.MEDIBLE, "L", 2.5, 0.25, creado = lunes - 30)
        val correr = Habito(3, "Correr", creado = lunes - 30)
        val d = Datos.de(
            listOf(estudiar, agua, correr), emptyList(),
            listOf(sesion, Registro(8, 2, lunes, 0.25, momento = ms(lunes, 700)), Registro(9, 3, lunes - 1, 1.0, segundos = 1800, inicio = ms(lunes - 1, 420)), Registro(10, 3, lunes, 1.0)),
            emptyList(), emptyList(), emptyList(),
        )
        val l = Mediciones.registros(d, zona = zona)
        assertEquals(listOf(lunes, lunes - 1), l.map { it.dia })
        // Una marca sin tiempo no es una medición.
        assertEquals(listOf("Agua" to "250 ml", "Estudiar" to "1 h"), l[0].filas.map { it.habito.nombre to it.valor })
        assertEquals("10:00 a 11:00 am", l[0].filas[1].nota)
        assertEquals("Anotado a las 11:40 am", l[0].filas[0].nota)
        assertEquals("7:00 a 7:30 am", l[1].filas.single().nota)
        assertEquals(1, Mediciones.registros(d, 3, zona).size)
        assertEquals(3, Mediciones.medidos(d).size)
    }

    @Test
    fun `las pilas juntan lo que no cabe y suman lo mismo`() {
        val d = Ejemplo.datos(lunes)
        val p = Estadisticas.pilas(d, Periodo.MES, lunes)
        val (a, b) = Estadisticas.limites(Periodo.MES, lunes)
        assertEquals(Estadisticas.tiempos(d, a, b).sumOf { it.segundos }, p.totales.sum())
        assertEquals("1 al 6", p.pilas.first().etiqueta)
        val muchos = Datos.de(
            (1..7L).map { Habito(it, "H$it", creado = lunes) }, emptyList(), (1..7L).map { Registro(it, it, lunes, 1.0, segundos = it * 600) }, emptyList(), emptyList(), emptyList(),
        )
        val q = Estadisticas.pilas(muchos, Periodo.SEMANA, lunes)
        assertEquals(listOf("H7", "H6", "H5", "H4"), q.habitos.map { it.nombre })
        assertTrue(q.hayOtros)
        assertEquals(3600L, q.totales.last())
    }

    @Test
    fun `los cambios van de lo que mas subio a lo que mas bajo`() {
        val c = Estadisticas.cambios(Ejemplo.datos(lunes), Periodo.MES, lunes)
        assertEquals(6, c.size)
        assertEquals(c.map { it.puntos }.sortedDescending(), c.map { it.puntos })
        assertEquals("noviembre", Estadisticas.contraQue(Periodo.MES, lunes))
        val k = Estadisticas.constancia(Ejemplo.datos(lunes), lunes, 26)
        assertEquals(26, k.size)
        assertEquals(lunes, k.last().first().first)
        assertNull(k.last()[1].second)
        assertNull(k.first()[0].second)
    }
}
