package com.edwardgmx.orbita

import com.edwardgmx.orbita.datos.Datos
import com.edwardgmx.orbita.datos.EnReloj
import com.edwardgmx.orbita.datos.Evento
import com.edwardgmx.orbita.datos.Fijo
import com.edwardgmx.orbita.datos.Frecuencia
import com.edwardgmx.orbita.datos.Habito
import com.edwardgmx.orbita.datos.HoraFija
import com.edwardgmx.orbita.datos.Horario
import com.edwardgmx.orbita.datos.ModoHorario
import com.edwardgmx.orbita.datos.Registro
import com.edwardgmx.orbita.datos.Tarea
import com.edwardgmx.orbita.datos.TipoFijo
import com.edwardgmx.orbita.datos.TipoHabito
import com.edwardgmx.orbita.dominio.Agenda
import com.edwardgmx.orbita.dominio.Avisos
import com.edwardgmx.orbita.dominio.Dia
import com.edwardgmx.orbita.dominio.Fechas
import com.edwardgmx.orbita.dominio.Fijos
import com.edwardgmx.orbita.dominio.MINUTOS_DIA
import com.edwardgmx.orbita.dominio.ParteDia
import com.edwardgmx.orbita.dominio.Restantes
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AgendaTest {
    private val zona = ZoneId.of("America/Mexico_City")
    private val fecha = LocalDate.of(2026, 12, 29) // martes
    private val hoy = fecha.toEpochDay()

    private fun evento(id: Long, titulo: String, desde: Int, hasta: Int): Evento {
        fun ms(m: Int) = fecha.atTime(m / 60, m % 60).atZone(zona).toInstant().toEpochMilli()
        return Evento(id, titulo, ms(desde), ms(hasta), false, 0xFF3F51B5.toInt(), 1)
    }

    private fun parte(id: Long, nombre: String, a: Int, b: Int) = Habito(id, nombre, modo = ModoHorario.PARTE, parteInicio = a * 60, parteFin = b * 60, creado = hoy - 9)
    private val meditar = parte(1, "Meditar", 6, 12)
    private val ingles = parte(2, "Inglés", 6, 12)
    private val ejercicio = parte(3, "Ejercicio", 12, 20)
    private val leer = parte(4, "Leer", 20, 23)
    private val agua = Habito(5, "Agua", TipoHabito.MEDIBLE, "L", 2.5, 0.25, creado = hoy - 9, orden = 9)
    private val calculo = Fijo(1, "Cálculo", "Salón 12", color = 1)
    private val fisica = Fijo(2, "Física", color = 4)
    private val progra = Fijo(3, "Programación", "Laboratorio 3", aviso = true, avisoAntes = 10)
    private val trabajo = Fijo(4, "Trabajo", tipo = TipoFijo.TRABAJO, enReloj = EnReloj.FONDO)
    private fun clase(id: Long, fijo: Long, inicio: Int, duracion: Int = 90, dia: Int = 1) = HoraFija(id, fijo, dia, inicio, duracion)

    private fun datos(
        habitos: List<Habito> = emptyList(), registros: List<Registro> = emptyList(), tareas: List<Tarea> = emptyList(),
        fijos: List<Fijo> = emptyList(), horas: List<HoraFija> = emptyList(), horarios: List<Horario> = emptyList(),
    ) = Datos.de(habitos, horarios, registros, emptyList(), tareas, emptyList(), fijos, horas)

    private val escuela = datos(
        listOf(meditar, ingles, ejercicio, leer, agua), listOf(Registro(1, 2, hoy, 1.0)),
        listOf(Tarea(1, "Terminar cursos", 1, hoy), Tarea(2, "Renovar credencial", 1), Tarea(3, "Pagar la luz", 1, hoy + 2), Tarea(4, "Pendiente viejo", 1, hoy - 1)),
        listOf(calculo, fisica, progra), listOf(clase(1, 1, 420), clase(2, 2, 510), clase(3, 3, 900), clase(4, 1, 420, dia = 3)),
    )

    private fun conHora(d: Datos, eventos: List<Evento> = emptyList(), dia: Long = hoy) = Agenda.conHora(d, eventos, dia, hoy, zona = zona)

    @Test
    fun `lo que no tiene hora va en orden y con lo que falta`() {
        val s = Agenda.sueltos(escuela, hoy, hoy)
        assertEquals(listOf("Agua", "Pendiente viejo", "Terminar cursos", "Pagar la luz", "Renovar credencial"), s.lista.map { it.elemento.titulo })
        assertEquals(3, s.pendientes)
        assertEquals(listOf("Agua"), Agenda.sueltos(escuela, hoy + 1, hoy).lista.map { it.elemento.titulo })
    }

    @Test
    fun `para ahora salen los de este rato y los que se pasaron`() {
        fun van(d: Datos, ahora: Int) = Agenda.paraAhora(conHora(d), ahora).map { it.titulo }
        assertEquals(listOf("Ejercicio", "Meditar"), van(escuela, 14 * 60))
        // Lo ya hecho queda al final, para poder quitarlo.
        assertEquals(listOf("Meditar", "Inglés"), van(escuela, 10 * 60))
        val pausas = Habito(8, "Pausa", modo = ModoHorario.CADA, cadaMin = 120, cadaDesde = 480, cadaHasta = 1200, creado = hoy - 9)
        val l = Agenda.paraAhora(conHora(datos(listOf(pausas))), 14 * 60 + 30)
        assertEquals(listOf(14 * 60), l.map { it.inicio })
    }

    @Test
    fun `el dia se parte en manana tarde y noche`() {
        val l = Agenda.porPartes(conHora(escuela), 14 * 60)
        assertEquals(listOf(listOf("Meditar"), listOf("Ejercicio", "Programación"), listOf("Leer")), l.map { p -> if (p.pasada) p.faltan.map { it.titulo } else (p.sueltos + p.conHora).map { it.titulo } })
        assertEquals(listOf(true to false, false to true, false to false), l.map { it.pasada to it.actual })
        // Un rango propio sale donde se está mientras dura.
        val caminar = datos(listOf(parte(6, "Caminar", 10, 16)))
        fun donde(ahora: Int) = Agenda.porPartes(conHora(caminar), ahora).first { it.sueltos.isNotEmpty() }.parte
        assertEquals(listOf(ParteDia.MANANA, ParteDia.MANANA, ParteDia.TARDE, ParteDia.TARDE), listOf(8 * 60, 11 * 60, 13 * 60, 21 * 60).map(::donde))
    }

    @Test
    fun `el reloj sabe que sigue dentro del trabajo`() {
        val d = datos(fijos = listOf(trabajo), horas = listOf(clase(1, 4, 540, 540)))
        val conJunta = Dia.elementos(d, listOf(evento(1, "Llamada", 960, 990)), hoy, zona)
        assertEquals("Llamada", Dia.momento(conJunta, 14 * 60).titulo)
        assertEquals("Trabajo", Dia.momento(conJunta, 17 * 60).titulo)
        assertEquals("Queda 1 h", Dia.momento(conJunta, 17 * 60).linea)
    }

    @Test
    fun `no dice que ya no hay nada si faltan cosas sin hora`() {
        val faltan = Dia.restantes(escuela, hoy, 14 * 60)
        assertEquals(Restantes(6, true), faltan)
        val m = Dia.momento(emptyList(), 14 * 60, faltan)
        assertEquals("6 pendientes" to "sin hora fija", m.linea to m.titulo)
        // Lo de mañana no tapa lo que falta hoy.
        val manana = Dia.elementos(escuela, emptyList(), hoy, zona).filter { it.titulo == "Cálculo" }.map { it.copy(inicio = it.inicio + MINUTOS_DIA, fin = it.fin + MINUTOS_DIA) }
        assertEquals("6 pendientes", Dia.momento(manana, 14 * 60, faltan).linea)
        assertEquals("Cálculo", Dia.momento(manana, 14 * 60).titulo)
        assertEquals("Día libre", Dia.momento(emptyList(), 14 * 60).linea)
    }

    @Test
    fun `un horario fijo sale solo los dias que toca`() {
        fun van(f: Fijo, dia: Long) = Dia.elementos(datos(fijos = listOf(f), horas = listOf(clase(1, 1, 420))), emptyList(), dia, zona).size
        assertEquals(1, van(calculo, hoy))
        assertEquals(0, van(calculo, hoy + 1))
        assertEquals(1, van(calculo, hoy + 7))
        assertEquals(0, van(calculo.copy(hasta = hoy + 6), hoy + 7))
        assertEquals(1, van(calculo.copy(hasta = hoy), hoy))
        assertEquals(0, van(calculo.copy(pausado = true), hoy))
        assertEquals(0, van(calculo.copy(enReloj = EnReloj.NO), hoy))
        val sinClase = calculo.copy(saltados = "$hoy")
        assertEquals(0, van(sinClase, hoy))
        assertEquals(1, van(sinClase, hoy + 7))
        // En la agenda sigue a la vista, para poder regresarlo.
        assertTrue(Dia.elementos(datos(fijos = listOf(sinClase), horas = listOf(clase(1, 1, 420))), emptyList(), hoy, zona, todo = true).single().omitido)
    }

    @Test
    fun `un turno de noche se ve los dos dias`() {
        val d = datos(fijos = listOf(trabajo), horas = listOf(clase(1, 4, 22 * 60, 8 * 60)))
        assertEquals(1320 to 1800, Dia.elementos(d, emptyList(), hoy, zona).single().let { it.inicio to it.fin })
        assertEquals(0 to 360, Dia.elementos(d, emptyList(), hoy + 1, zona).single().let { it.inicio to it.fin })
        assertEquals(1, Dia.conManana(d, emptyList(), hoy, zona).size)
        assertEquals(listOf(Triple(1, 1320, 1440), Triple(2, 0, 360)), Fijos.semana(d, hoy).map { Triple(it.dia, it.inicio, it.fin) })
        assertEquals(480, Fijos.duracion(22 * 60, 6 * 60))
        assertEquals(90, Fijos.duracion(900, 990))
    }

    @Test
    fun `sabe cual es la clase que sigue`() {
        fun van(ahora: Int, d: Datos = escuela) = Fijos.proximo(d, hoy, ahora)
        assertEquals("Física", van(8 * 60 + 40)?.fijo?.nombre)
        assertTrue(van(8 * 60 + 40)!!.enCurso(8 * 60 + 40))
        assertEquals("Programación" to 900, van(12 * 60)?.let { it.fijo.nombre to it.inicio })
        // Ya no hay más hoy: sigue Cálculo, dos días después.
        assertEquals("Cálculo" to 2, van(20 * 60)?.let { it.fijo.nombre to it.enDias })
        assertNull(van(12 * 60, escuela.copy(fijos = escuela.fijos.map { it.copy(pausado = true) })))
        // Un turno que empezó ayer en la noche sigue en curso.
        val noche = datos(fijos = listOf(trabajo), horas = listOf(clase(1, 4, 22 * 60, 8 * 60, dia = 0)))
        assertEquals(-120 to 360, van(60, noche)?.let { it.inicio to it.fin })
        assertEquals(5, Fijos.diasDeSemana(Fijos.semana(escuela, hoy), hoy).size)
        assertEquals(6, Fijos.diasDeSemana(Fijos.semana(datos(fijos = listOf(calculo), horas = listOf(clase(1, 1, 420, dia = 5))), hoy), hoy).size)
    }

    @Test
    fun `los horarios fijos avisan antes`() {
        val a = Avisos.proximos(escuela, LocalDateTime.of(2026, 12, 29, 14, 0), dias = 0).single()
        assertEquals(LocalDateTime.of(2026, 12, 29, 14, 50), a.cuando)
        assertEquals("Empieza a las 3:00 pm, Laboratorio 3", a.texto)
        assertTrue(Avisos.proximos(datos(fijos = listOf(progra.copy(saltados = "$hoy")), horas = listOf(clase(3, 3, 900))), LocalDateTime.of(2026, 12, 29, 14, 0), dias = 0).isEmpty())
    }

    @Test
    fun `los textos de un horario se entienden`() {
        val l = listOf(clase(1, 3, 900, dia = 1), clase(2, 3, 900, dia = 3), clase(3, 3, 600, dia = 4))
        assertEquals("Mar y jue, 3:00 a 4:30 pm; vie, 10:00 a 11:30 am", Fijos.resumen(l))
        assertEquals("Lun a vie, 9:00 am a 6:00 pm", Fijos.resumen((0..4).map { clase(it + 1L, 4, 540, 540, it) }))
        assertTrue(!Fijos.iguales(l) && Fijos.iguales(l.take(2)))
        assertEquals(listOf("Cálc.", "Progr.", "Trab.", "Redes", "Física", "Bases"), listOf("Cálculo", "Programación", "Trabajo", "Redes", "Física", "Bases de datos").map(Fijos::corto))
        assertEquals("la 1:00 pm", Fechas.conArticulo(780))
        assertEquals("las 12:00 pm", Fechas.conArticulo(720))
        assertEquals("1 h libre", Fechas.libre(60))
        assertEquals("40 min libres", Fechas.libre(40))
    }

    @Test
    fun `lo que ya se cumplio en la semana no se vuelve a pedir`() {
        val correr = Habito(9, "Correr", frecuencia = Frecuencia.VECES_SEMANA, vecesSemana = 1, modo = ModoHorario.EXACTA, creado = hoy - 9)
        val d = datos(listOf(correr), listOf(Registro(1, 9, hoy - 1, 1.0)), horarios = listOf(Horario(1, 9, 420, 30)))
        assertTrue(conHora(d).isEmpty())
    }
}
