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
import com.edwardgmx.orbita.dominio.LugarPasado
import com.edwardgmx.orbita.dominio.LugarSinHora
import com.edwardgmx.orbita.dominio.MINUTOS_DIA
import com.edwardgmx.orbita.dominio.OpcionesAgenda
import com.edwardgmx.orbita.dominio.Renglon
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

    private fun armar(d: Datos, ahora: Int?, op: OpcionesAgenda = OpcionesAgenda(), eventos: List<Evento> = emptyList(), dia: Long = hoy) =
        Agenda.armar(Agenda.conHora(d, eventos, dia, hoy, zona = zona), Agenda.sueltos(d, dia, hoy), ahora, op)

    private fun texto(l: List<Renglon>): List<String> = l.map { r ->
        when (r) {
            is Renglon.Encabezado -> "# ${r.texto}"
            is Renglon.Cosa -> r.e.titulo + if (r.aunPuedes) " (aún puedes)" else ""
            is Renglon.Juntos -> "[${r.resumen}]"
            is Renglon.Zona -> "${r.e.titulo}{${texto(r.dentro).joinToString(" | ")}}"
            is Renglon.Ahora -> "— ${r.libre}"
            is Renglon.MasTareas -> "+${r.cuantas}"
        }
    }

    @Test
    fun `la linea separa lo que paso de lo que viene`() {
        assertEquals(
            listOf(
                "[2 clases, 1 hábito hecho]", "Meditar (aún puedes)", "— 60", "# Esta tarde", "Ejercicio", "# Después", "Programación", "Leer",
                "# Hoy, sin hora", "Agua", "Pendiente viejo", "Terminar cursos", "Pagar la luz", "Renovar credencial",
            ),
            texto(armar(escuela, 14 * 60)),
        )
    }

    @Test
    fun `a media clase la linea dice que esta ocupado`() {
        val l = armar(escuela, 15 * 60 + 20)
        val linea = l.filterIsInstance<Renglon.Ahora>().single()
        assertTrue(linea.ocupado)
        assertNull(linea.libre)
        assertEquals("Programación", (l[l.indexOf(linea) + 1] as Renglon.Cosa).e.titulo)
    }

    @Test
    fun `lo pasado y lo que no tiene hora se pueden acomodar de otra forma`() {
        val l = texto(armar(escuela, 14 * 60, OpcionesAgenda(LugarPasado.FINAL, juntar = false, sinHora = LugarSinHora.JUNTO)))
        assertEquals("— 60", l.first())
        assertEquals("# Hoy, sin hora", l[1])
        assertEquals(listOf("# Ya pasó", "Meditar (aún puedes)", "Inglés", "Cálculo", "Física"), l.takeLast(5).let { listOf(it[0]) + it.drop(1).sortedBy { x -> listOf("Meditar (aún puedes)", "Inglés", "Cálculo", "Física").indexOf(x) } })
        val solo = texto(armar(escuela, 14 * 60, OpcionesAgenda(LugarPasado.FALTA, sinHora = LugarSinHora.OCULTAR)))
        assertEquals(listOf("Meditar (aún puedes)", "— 60", "# Esta tarde", "Ejercicio", "# Después", "Programación", "Leer"), solo)
    }

    @Test
    fun `el trabajo lleva adentro lo que pasa a esas horas`() {
        val d = datos(listOf(leer), fijos = listOf(trabajo), horas = listOf(clase(1, 4, 540, 540)))
        val e = listOf(evento(1, "Junta", 600, 660), evento(2, "Llamada", 960, 990), evento(3, "Cena", 1200, 1290))
        assertEquals(listOf("Trabajo{Junta | — 120 | Llamada}", "# Después", "Cena", "Leer"), texto(armar(d, 14 * 60, eventos = e)))
        assertEquals(listOf("— 60", "# Después", "Trabajo{Junta | Llamada}", "Cena", "Leer"), texto(armar(d, 8 * 60, eventos = e)))
        assertEquals("[trabajo, 2 eventos]", texto(armar(d, 19 * 60, eventos = e)).first())
        assertEquals(listOf("Trabajo{Junta | Llamada}", "Cena", "Leer"), texto(armar(d, null, eventos = e)))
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
        assertEquals(listOf("— null"), texto(armar(d, 14 * 60)))
    }

    @Test
    fun `de un habito con varias horas perdidas solo se ve la ultima`() {
        val pausas = Habito(8, "Pausa", modo = ModoHorario.CADA, cadaMin = 120, cadaDesde = 480, cadaHasta = 1200, creado = hoy - 9)
        val l = armar(datos(listOf(pausas)), 14 * 60 + 30)
        assertEquals("Faltan 4", (l[0] as Renglon.Cosa).e.nota)
        assertTrue(l[1] is Renglon.Ahora)
    }
}
