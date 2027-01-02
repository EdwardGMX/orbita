package com.edwardgmx.orbita

import com.edwardgmx.orbita.datos.Datos
import com.edwardgmx.orbita.datos.Evento
import com.edwardgmx.orbita.datos.Habito
import com.edwardgmx.orbita.datos.Horario
import com.edwardgmx.orbita.datos.ModoHorario
import com.edwardgmx.orbita.datos.Registro
import com.edwardgmx.orbita.datos.TipoHabito
import com.edwardgmx.orbita.dominio.Acomodo
import com.edwardgmx.orbita.dominio.Agenda
import com.edwardgmx.orbita.dominio.AgendaMedida
import com.edwardgmx.orbita.dominio.Correcciones
import com.edwardgmx.orbita.dominio.Elemento
import com.edwardgmx.orbita.dominio.Forma
import com.edwardgmx.orbita.dominio.Medidos
import com.edwardgmx.orbita.dominio.MomentoAgenda
import com.edwardgmx.orbita.dominio.Origen
import com.edwardgmx.orbita.dominio.Reglas
import java.time.LocalDate
import java.time.ZoneId
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** El tiempo medido dentro de la agenda, en la vista simple y en la detallada. */
class MedidosTest {
    private val zona = ZoneId.of("America/Mexico_City")
    private val dia = LocalDate.of(2027, 1, 4).toEpochDay()
    private fun m(h: Int, min: Int = 0) = h * 60 + min
    private fun ms(minuto: Int, d: Long = dia) = LocalDate.ofEpochDay(d).atStartOfDay().plusMinutes(minuto.toLong()).atZone(zona).toInstant().toEpochMilli()

    private var ids = 0L
    private fun rato(h: Habito, a: Int, minutos: Int, pausas: String = "", tramo: Int = -1) =
        Registro(++ids, h.id, dia, if (h.tipo == TipoHabito.MEDIBLE) minutos.toDouble() else 1.0, tramo, h.meta, Registro.POR_CANTIDAD, ms(a + minutos), minutos * 60L, ms(a), pausas)
    private fun toque(h: Habito, a: Int, minutos: Double = 5.0) = Registro(++ids, h.id, dia, minutos, meta = h.meta, necesarios = Registro.POR_CANTIDAD, momento = ms(a))
    private fun anotado(h: Habito, a: Int, minutos: Int, d: Long = dia) = Registro(++ids, h.id, dia, minutos.toDouble(), meta = h.meta, necesarios = Registro.POR_CANTIDAD, momento = ms(a, d), segundos = minutos * 60L)

    private fun habito(id: Long, nombre: String, meta: Double, modo: ModoHorario = ModoHorario.PARTE, desde: Int = 12, hasta: Int = 20) =
        Habito(id, nombre, TipoHabito.MEDIBLE, "min", meta, 5.0, "libro", 2, modo = modo, parteInicio = desde * 60, parteFin = hasta * 60, creado = dia - 30)

    private val estudiar = habito(1, "Estudiar", 60.0)
    private val ingles = habito(2, "Inglés", 20.0)
    private val meditar = habito(3, "Meditar", 20.0, desde = 6, hasta = 12)
    private val piano = habito(4, "Piano", 40.0, ModoHorario.EXACTA)
    private val libre = habito(5, "Repasar", 30.0, ModoHorario.LIBRE)
    private val ejercicio = Habito(6, "Ejercicio", icono = "pesa", modo = ModoHorario.PARTE, parteInicio = 720, parteFin = 1200, creado = dia - 30)
    private val todos = listOf(estudiar, ingles, meditar, piano, libre, ejercicio)

    private fun datos(vararg r: Registro) = Datos.de(todos, listOf(Horario(1, 4, 17 * 60, 40)), r.toList(), emptyList(), emptyList(), emptyList())
    private fun evento(n: String, a: Int, b: Int) = Evento(9, n, ms(a), ms(b), false, 0, 1)

    private fun ver(d: Datos, ahora: Int?, detallada: Boolean, eventos: List<Evento> = emptyList(), vivo: Registro? = null, libres: Boolean = true): AgendaMedida =
        Medidos.aplicar(d, Agenda.conHora(d, eventos, dia, dia, 0, zona), dia, ahora, detallada, vivo, libres, zona)

    private fun AgendaMedida.de(h: Habito) = elementos.filter { it.origen == Origen.HABITO && it.refId == h.id }
    private fun AgendaMedida.medidas(h: Habito) = de(h).mapNotNull { it.medido }
    private fun AgendaMedida.pendiente(h: Habito): Elemento? = de(h).singleOrNull { !it.hecho }
    private fun AgendaMedida.sin(d: Datos) = sueltos(Agenda.sueltos(d, dia, dia)).lista.map { it.elemento }

    // --- Juntar ratos ---

    @Test
    fun `los ratos con una hora o menos entre ellos van juntos`() {
        val x = Medidos.delDia(estudiar, dia, listOf(rato(estudiar, m(12), 20), rato(estudiar, m(13, 20), 10), rato(estudiar, m(14, 31), 15)), false, zona).grupos
        assertEquals(2, x.size)
        assertEquals(listOf(m(12) to m(12, 20), m(13, 20) to m(13, 30)), x[0].ratos)
        assertEquals(30, x[0].minutos)
        assertEquals(m(14, 31), x[1].inicio)
        assertTrue(x[0].conPausas && !x[1].conPausas)
    }

    @Test
    fun `varios toques de 5 minutos suman lo que dicen`() {
        // Cuatro toques: dos casi a la vez, y los otros más tarde.
        val x = Medidos.delDia(ingles, dia, listOf(toque(ingles, m(16, 45)), toque(ingles, m(16, 46)), toque(ingles, m(17, 10)), toque(ingles, m(17, 35))), true, zona).grupos.single()
        assertEquals(20, x.minutos)
        assertEquals(m(16, 36) to m(16, 46), x.ratos.first())
        assertEquals(m(17, 35), x.fin)
        assertEquals(3, x.ratos.size)
    }

    @Test
    fun `las pausas del cronometro parten la sesion`() {
        val r = rato(estudiar, m(12, 50), 60, pausas = "1800-3000")
        val x = Medidos.delDia(estudiar, dia, listOf(r), true, zona).grupos.single()
        assertEquals(listOf(m(12, 50) to m(13, 20), m(13, 40) to m(14, 10)), x.ratos)
        assertEquals("1 h", x.total)
        assertEquals(1200L, Medidos.enPausa(r))
        assertEquals("1800-3000", Medidos.texto(Medidos.pausas("1800-3000;nada;9-3")))
    }

    // --- Vista simple ---

    @Test
    fun `simple es una sola tarjeta donde mas tiempo se le dedico`() {
        val d = datos(rato(estudiar, m(9), 15), rato(estudiar, m(12, 50), 30), rato(estudiar, m(13, 30), 40))
        val e = ver(d, m(18), false).de(estudiar).single()
        assertEquals(m(12, 50) to m(14, 10), e.inicio to e.fin)
        assertTrue(e.hecho && e.forma == Forma.BLOQUE)
        assertEquals("1 h 25", e.medido!!.total)
        assertFalse(e.medido!!.conPausas)
    }

    @Test
    fun `lo medido se puede quitar mientras dure su rato y conserva su linea`() {
        val d = datos(rato(estudiar, m(12, 50), 60))
        for (modo in listOf(false, true)) {
            val x = ver(d, m(15), modo)
            assertEquals(1, Agenda.paraAhora(x.elementos, m(15)).count { it.refId == estudiar.id && it.hecho })
            assertTrue(Agenda.paraAhora(ver(d, m(21), modo).elementos, m(21)).none { it.refId == estudiar.id })
            assertEquals(if (modo) 0 else 1, Acomodo.armar(x.elementos, m(15)).lineas.count { it.e.refId == estudiar.id })
        }
    }

    @Test
    fun `simple y a medias solo se ve lo que falta`() {
        val d = datos(rato(estudiar, m(13), 20))
        val e = ver(d, m(15), false).de(estudiar).single()
        assertEquals("Faltan 40 min", e.nota)
        assertFalse(e.hecho)
        assertEquals(40, Agenda.dura(d, e))
    }

    @Test
    fun `lo que solo se palomeo se queda como estaba`() {
        val d = datos(toque(estudiar, m(13), 60.0), Registro(99, 6, dia, 1.0, momento = ms(m(14))))
        for (modo in listOf(false, true)) {
            val antes = Agenda.conHora(d, emptyList(), dia, dia, 0, zona)
            assertEquals(antes, ver(d, m(15), modo).elementos)
        }
    }

    // --- Vista detallada ---

    @Test
    fun `detallada pone los ratos a su hora y lo que falta enfrente`() {
        val d = datos(rato(estudiar, m(12, 30), 10), rato(estudiar, m(13), 20))
        val x = ver(d, m(15), true)
        val hecho = x.medidas(estudiar).single()
        assertEquals(30, hecho.minutos)
        assertEquals(m(12, 30) to m(13, 20), hecho.inicio to hecho.fin)
        assertTrue(hecho.parcial && hecho.conPausas)
        assertEquals("Faltan 30 min", assertNotNull(x.pendiente(estudiar)).nota)

        val listo = ver(datos(rato(estudiar, m(12, 30), 10), rato(estudiar, m(13), 50)), m(15), true)
        assertNull(listo.pendiente(estudiar))
        assertFalse(listo.medidas(estudiar).single().parcial)
    }

    @Test
    fun `un habito de la manana a medias pasa enfrente y dice de cuando era`() {
        val d = datos(rato(meditar, m(15, 30), 10))
        val x = ver(d, m(17), true)
        val e = assertNotNull(x.pendiente(meditar))
        assertEquals("Faltan 10 min, de la mañana", e.nota)
        assertEquals("Faltan 10 min", ver(d, m(17), false).pendiente(meditar)!!.nota)
        val a = Acomodo.armar(x.elementos, m(17), dura = { Agenda.dura(d, it) })
        val pieza = a.piezas.single { it.e.clave == e.clave }
        assertTrue(pieza.y > assertNotNull(a.yAhora), "debe ir enfrente de la línea")

        // Si no se empezó, se queda en la mañana.
        val sin = ver(datos(), m(17), true)
        assertEquals(0, sin.pendiente(meditar)!!.hasta)
        assertTrue(Acomodo.armar(sin.elementos, m(17)).faltan.any { it.refId == meditar.id })
    }

    @Test
    fun `lo de hora exacta se mueve a cuando de verdad se hizo`() {
        val d = datos(rato(piano, m(17, 40), 40, tramo = 0))
        for (modo in listOf(false, true)) {
            val e = ver(d, m(19), modo).de(piano).single()
            assertEquals(m(17, 40) to m(18, 20), e.inicio to e.fin)
        }
        // A medias y ya pasada su hora, lo que falta se mueve con la hora.
        val media = ver(datos(rato(piano, m(17), 15, tramo = -1)), m(19), false).de(piano).single()
        assertEquals(Forma.FRANJA, media.forma)
        assertEquals("Faltan 25 min", media.nota)
        val a = Acomodo.armar(listOf(media), m(19), dura = { 25 })
        assertTrue(a.piezas.single().y > a.yAhora!! && a.lineas.isEmpty())
        // Antes de su hora se queda en ella.
        val antes = ver(datos(rato(piano, m(10), 15, tramo = -1)), m(12), false).de(piano).single()
        assertEquals(m(17), antes.inicio)
        assertEquals("Faltan 25 min", antes.nota)
    }

    // --- Por duración ---

    @Test
    fun `por duracion termina cuando se anoto y no se junta`() {
        val d = datos(rato(estudiar, m(16), 20), anotado(estudiar, m(17, 45), 45))
        val (a, b) = ver(d, m(19), true).medidas(estudiar)
        assertEquals(m(16) to m(16, 20), a.inicio to a.fin)
        assertEquals(m(17) to m(17, 45), b.inicio to b.fin)
        assertTrue(b.anotado && !a.anotado)
    }

    @Test
    fun `por duracion no se inventa si choca con otra cosa`() {
        val d = datos(anotado(estudiar, m(16, 40), 60))
        val clase = listOf(evento("Clase", m(16), m(16, 30)))
        val x = ver(d, m(19), true, clase)
        assertTrue(x.de(estudiar).isEmpty())
        val fila = x.sin(d).single { it.refId == estudiar.id }
        assertEquals("1 h, anotado a las 4:40 pm", fila.nota)
        assertTrue(fila.hecho)
        assertEquals("1 h", ver(d, m(19), false, clase).sin(d).single { it.refId == estudiar.id }.nota)
        // Sin la sección de lo que no tiene hora, se queda como antes en el horario.
        assertEquals(1, ver(d, m(19), true, clase, libres = false).de(estudiar).size)
        // Sin choque va en su lugar.
        assertEquals(m(15, 40), ver(d, m(19), true).de(estudiar).single().inicio)
    }

    @Test
    fun `lo anotado otro dia se queda sin hora`() {
        val d = datos(anotado(estudiar, m(9), 60, dia + 1))
        val x = ver(d, null, true)
        assertTrue(x.de(estudiar).isEmpty())
        assertEquals("1 h", x.sin(d).single { it.refId == estudiar.id }.nota)
    }

    @Test
    fun `un habito libre hecho no sale dos veces`() {
        val d = datos(rato(libre, m(10), 30))
        for (modo in listOf(false, true)) {
            val x = ver(d, m(12), modo)
            assertEquals(m(10), x.de(libre).single().inicio)
            assertTrue(x.sin(d).none { it.refId == libre.id })
        }
        val medio = datos(rato(libre, m(10), 10))
        assertTrue(ver(medio, m(12), false).de(libre).isEmpty())
        assertEquals(1, ver(medio, m(12), true).de(libre).size)
        assertTrue(ver(medio, m(12), true).sin(medio).any { it.refId == libre.id && !it.hecho })
    }

    // --- Cronómetro en marcha ---

    @Test
    fun `el cronometro crece hasta la linea de la hora`() {
        val vivo = Registro(Medidos.EN_VIVO, estudiar.id, dia, 0.0, momento = ms(m(14)), segundos = 41 * 60, inicio = ms(m(13, 19)))
        for (modo in listOf(false, true)) {
            val x = ver(datos(), m(14), modo, vivo = vivo)
            val e = x.de(estudiar).single()
            assertEquals(m(13, 19) to m(14), e.inicio to e.fin)
            assertEquals("41 min", e.medido!!.total)
            val momento = MomentoAgenda.de(x.elementos, m(14))
            assertEquals(estudiar.id, momento.actual?.refId)
            val a = Acomodo.armar(x.elementos, m(14))
            val p = a.piezas.single { it.e.clave == e.clave }
            assertFalse(p.pasada)
            assertTrue(p.y + p.alto <= a.yAhora!! + 1 && a.antes.none { it.refId == estudiar.id })
        }
    }

    @Test
    fun `en pausa la tarjeta sigue hasta ahora`() {
        val vivo = Registro(Medidos.EN_VIVO, ejercicio.id, dia, 0.0, momento = ms(m(15)), segundos = 20 * 60, inicio = ms(m(14)))
        val e = ver(datos(), m(15), true, vivo = vivo).de(ejercicio).single()
        assertEquals(m(14) to m(15), e.inicio to e.fin)
        assertTrue(e.medido!!.detenido(m(15)))
        // Recién puesto también se ve, sin pasarse de la línea.
        val nuevo = vivo.copy(segundos = 10, inicio = ms(m(15)) + 40_000)
        val n = ver(datos(), m(15), true, vivo = nuevo).de(ejercicio).single()
        assertEquals(m(14, 59) to m(15), n.inicio to n.fin)
    }

    // --- Dentro de otras cosas ---

    @Test
    fun `lo que se hizo en la pausa va adentro de la tarjeta`() {
        val d = datos(rato(estudiar, m(12, 50), 20), rato(estudiar, m(13, 50), 40), rato(ingles, m(13, 15), 20))
        val x = ver(d, m(18), true)
        val a = Acomodo.armar(x.elementos, m(18), minimizado = false)
        val fuera = a.piezas.single { it.e.refId == estudiar.id }
        val dentro = a.piezas.single { it.e.refId == ingles.id }
        assertEquals(fuera.e.clave, dentro.padre)
        assertTrue(dentro.y + dentro.alto <= fuera.y + fuera.alto - 9, "debe caber la barrita")
    }

    @Test
    fun `dias al azar sin repetir ni perder nada`() {
        val azar = Random(3)
        repeat(1500) { vuelta ->
            val registros = List(azar.nextInt(1, 9)) {
                val h = todos[azar.nextInt(todos.size)]
                val a = azar.nextInt(0, 1380)
                val n = azar.nextInt(1, 12) * 5
                when (azar.nextInt(4)) {
                    0 -> if (h.tipo == TipoHabito.MEDIBLE) toque(h, a + 5) else rato(h, a, n)
                    1 -> if (h.tipo == TipoHabito.MEDIBLE) anotado(h, minOf(a + n, 1439), n) else rato(h, a, n)
                    2 -> rato(h, a, n + 20, pausas = "300-${300 + n * 60}")
                    else -> rato(h, a, n)
                }
            }
            val ahora = if (azar.nextInt(5) == 0) null else azar.nextInt(0, 1440)
            val d = datos(*registros.filter { ahora == null || it.momento <= ms(ahora) }.toTypedArray())
            val eventos = if (azar.nextBoolean()) listOf(evento("Clase", 900, 990)) else emptyList()
            for (modo in listOf(false, true)) {
                val x = ver(d, ahora, modo, eventos)
                val quien = "vuelta $vuelta, $modo"
                assertEquals(x.elementos.size, x.elementos.map { it.clave }.toSet().size, quien)
                val sin = x.sin(d)
                for (h in todos) {
                    val suyas = x.medidas(h)
                    val total = d.registrosDe(h.id, dia).sumOf { if (it.segundos > 0) it.segundos else Math.round(it.valor * 60) }
                    val e = Reglas.evaluar(d, h, dia)
                    if (modo && h.modo == ModoHorario.PARTE && h.tipo == TipoHabito.MEDIBLE) {
                        val filas = sin.filter { it.refId == h.id && it.origen == Origen.HABITO }.mapNotNull { it.medido }
                        assertEquals(total, (suyas + filas).sumOf { it.segundos }, "$quien, ${h.nombre}")
                        assertEquals(if (e.cumplido) 0 else 1, x.de(h).count { !it.hecho }, "$quien, ${h.nombre}")
                    }
                    if (!modo && h.modo != ModoHorario.LIBRE) assertEquals(1, x.de(h).size + sin.count { it.refId == h.id && it.origen == Origen.HABITO }, "$quien, ${h.nombre}")
                    suyas.forEach { m -> assertTrue(ahora == null || m.fin <= maxOf(ahora, 1), quien) }
                }
                for (minimizado in listOf(false, true)) {
                    val a = Acomodo.armar(x.elementos, ahora, minimizado, dura = { Agenda.dura(d, it) }, hechoA = { Agenda.hechoA(d, it, zona) })
                    for ((i, p) in a.piezas.withIndex()) for (q in a.piezas.drop(i + 1)) {
                        if (p.nivel != q.nivel || p.carril.total > 1 && p.carril.indice != q.carril.indice || p.nivel > 0 && p.carril.total != q.carril.total) continue
                        if (p.padre != q.padre) continue
                        assertTrue(p.y + p.alto <= q.y + 0.6f || q.y + q.alto <= p.y + 0.6f, "$quien: ${p.e.titulo} ${p.e.inicio}-${p.e.fin} (${p.y} a ${p.y + p.alto}) sobre ${q.e.titulo} ${q.e.inicio}-${q.e.fin} (${q.y} a ${q.y + q.alto}), ahora $ahora")
                    }
                }
            }
        }
    }

    // --- Corregir ---

    @Test
    fun `corregir respeta las pausas`() {
        val r = Correcciones.ratos(estudiar, dia, listOf(rato(estudiar, m(12, 50), 60, pausas = "1800-3000")), emptyList(), zona).single()
        assertEquals(m(12, 50) to m(14, 10), r.inicio to r.fin)
        val antes = Correcciones.empezar(r, m(12, 40))
        assertEquals(70, antes.minutos)
        assertEquals(m(14, 10), antes.fin)
        assertEquals(listOf(2400L..3600L), antes.pausas)
        val corto = Correcciones.terminar(r, m(13, 30))
        assertEquals(m(13, 30), corto.fin)
        assertTrue(corto.pausas.isEmpty())
        val g = Correcciones.registro(estudiar, dia, antes, ms(m(18)), zona)
        assertEquals("2400-3600", g.pausas)
        assertEquals(4200L, g.segundos)
    }
}
