package com.edwardgmx.orbita

import com.edwardgmx.orbita.datos.TipoFijo
import com.edwardgmx.orbita.dominio.Acomodo
import com.edwardgmx.orbita.dominio.DiaAcomodado
import com.edwardgmx.orbita.dominio.Elemento
import com.edwardgmx.orbita.dominio.Forma
import com.edwardgmx.orbita.dominio.MedidasDia
import com.edwardgmx.orbita.dominio.MomentoAgenda
import com.edwardgmx.orbita.dominio.Origen
import kotlin.math.abs
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Los mismos casos que se vieron en el boceto. */
class AcomodoTest {
    private val m = MedidasDia()
    private fun h(x: Double) = Math.round(x * 60).toInt()

    private fun rango(n: String, a: Double, b: Double, hecho: Boolean = false) = Elemento(n, Origen.HABITO, Forma.FRANJA, n, h(a), h(b), dePaleta = true, hecho = hecho, refId = n.hashCode().toLong())
    private fun evento(n: String, a: Double, b: Double) = Elemento(n, Origen.EVENTO, if (b > a) Forma.BLOQUE else Forma.PUNTO, n, h(a), h(b))
    private fun tarea(n: String, a: Double) = Elemento(n, Origen.TAREA, Forma.PUNTO, n, h(a), h(a))
    private fun fijo(n: String, a: Double, b: Double, tipo: TipoFijo = TipoFijo.CLASE) = Elemento(n, Origen.FIJO, Forma.BLOQUE, n, h(a), h(b), tipo = tipo)
    private val trabajo = fijo("Trabajo", 9.0, 18.0, TipoFijo.TRABAJO)

    private val ingles = rango("Inglés", 6.0, 12.0, hecho = true)
    private val meditar = rango("Meditar", 6.0, 12.0)
    private val ejercicio = rango("Ejercicio", 12.0, 20.0)
    private val estudiar = rango("Estudiar", 12.0, 20.0)
    private val leer = rango("Leer", 20.0, 23.0)
    private val habitos = listOf(ingles, meditar.copy(hecho = true), ejercicio, estudiar, leer)
    private val clases = listOf(fijo("Cálculo", 7.0, 8.5), fijo("Física", 8.5, 10.0), fijo("Programación", 15.0, 16.5), evento("Dentista", 18.0, 18.75), tarea("Mochila", 21.0))
    private val duran = mapOf("Ejercicio" to 45, "Estudiar" to 60, "Meditar" to 10, "Inglés" to 10, "Leer" to 45)

    private fun armar(l: List<Elemento>, ahora: Double?, minimizado: Boolean = false) =
        Acomodo.armar(l, ahora?.let(::h), minimizado, m, { duran[it.titulo] ?: 0 }, { if (it.titulo == "Inglés") h(6.9) else if (it.titulo == "Meditar") h(8.8) else null }).also { revisar(it) }

    private fun DiaAcomodado.de(n: String) = piezas.single { it.e.titulo == n }

    /** Nada se encima, nada es más chico de lo que se puede leer y el tiempo nunca va hacia atrás. */
    private fun revisar(d: DiaAcomodado) {
        for (p in d.piezas) {
            assertTrue(p.alto >= m.minimo - 0.01f, "${p.e.titulo} mide ${p.alto}")
            assertTrue(p.y >= 0 && p.y + p.alto <= d.alto + m.minimo, "${p.e.titulo} se sale")
        }
        for ((i, p) in d.piezas.withIndex()) for (q in d.piezas.drop(i + 1)) {
            if (p.nivel != q.nivel || p.carril.total > 1 && p.carril.indice != q.carril.indice) continue
            if (p.nivel > 0 && p.carril.total != q.carril.total) continue
            assertTrue(p.y + p.alto <= q.y + 0.6f || q.y + q.alto <= p.y + 0.6f, "${p.e.titulo} (${p.y} a ${p.y + p.alto}) se encima con ${q.e.titulo} (${q.y} a ${q.y + q.alto})")
        }
        var antes = -1f
        for (t in 0..1440 step 10) d.y(t).let { assertTrue(it >= antes - 0.01f); antes = it }
    }

    @Test
    fun `los habitos van enfrente si caben`() {
        val d = armar(clases + habitos, 13.0)
        val linea = assertNotNull(d.yAhora)
        assertTrue(d.de("Ejercicio").y - linea in 2f..12f)
        assertTrue(d.de("Estudiar").y > d.de("Ejercicio").y && d.de("Estudiar").y < d.de("Programación").y)
        assertTrue(d.sinHueco.isEmpty())
    }

    @Test
    fun `si no caben pasan despues de lo que sigue`() {
        val d = armar(clases + habitos, 14.5)
        assertTrue(d.de("Ejercicio").y > d.de("Programación").y && d.de("Ejercicio").y < d.de("Dentista").y)
        assertTrue(d.de("Estudiar").y > d.de("Programación").y)
    }

    @Test
    fun `cuando ya no hay lugar se quedan atras`() {
        val d = armar(clases + habitos, 19.5)
        val linea = assertNotNull(d.yAhora)
        assertTrue(d.de("Ejercicio").y + m.minimo <= linea + 1 && d.de("Estudiar").y + m.minimo <= linea + 1)
        assertTrue(d.de("Leer").y > linea)
    }

    @Test
    fun `con la tarde llena no hay hueco`() {
        val llena = listOf(fijo("Bases", 12.0, 14.0), fijo("Programación", 14.0, 16.0), fijo("Física", 16.0, 18.0), fijo("Cálculo", 18.0, 20.0))
        val d = armar(llena + habitos, 13.0)
        assertEquals(listOf("Ejercicio", "Estudiar"), d.sinHueco.map { it.titulo }.sorted())
        assertEquals(5, d.lineas.size)
    }

    @Test
    fun `en el trabajo se busca primero afuera y luego entre juntas`() {
        val juntas = listOf(evento("Junta", 11.0, 12.0), evento("Llamada", 16.0, 16.5))
        val d = armar(juntas + trabajo + habitos, 14.0)
        assertEquals(listOf(0, 0), listOf("Ejercicio", "Estudiar").map { d.de(it).nivel })
        assertTrue(d.de("Ejercicio").y > d.de("Trabajo").y + d.de("Trabajo").alto - 1)
        assertEquals(1, d.de("Llamada").nivel)
        val largo = armar(juntas + trabajo.copy(fin = 20 * 60) + habitos, 14.0)
        assertEquals(listOf(1, 1), listOf("Ejercicio", "Estudiar").map { largo.de(it).nivel })
        assertTrue(largo.de("Estudiar").y < largo.de("Llamada").y)
        // Las horas pasan por dentro del trabajo, sin tapar su título.
        assertEquals(10, largo.de("Trabajo").rayas.size)
    }

    @Test
    fun `una llamada que empieza junto con el trabajo va antes de su titulo`() {
        val d = armar(listOf(trabajo, evento("Llamada", 9.0, 9.5), evento("Cliente", 17.5, 18.5)) + habitos, 9.0 + 1 / 6.0)
        val t = d.de("Trabajo")
        assertEquals(1, d.de("Cliente").nivel)
        assertTrue(t.y + assertNotNull(t.cabeza) >= d.de("Llamada").y + d.de("Llamada").alto)
        assertTrue(d.de("Cliente").y + d.de("Cliente").alto > t.y + t.alto)
    }

    @Test
    fun `una tarea cabe dentro de una llamada dentro de una clase`() {
        val d = armar(clases + habitos + evento("Llamada", 15.5, 15.5 + 1 / 3.0) + tarea("Enviar", 15.0 + 2 / 3.0), 15.0 + 35 / 60.0)
        val (clase, llamada, tarea) = listOf("Programación", "Llamada", "Enviar").map { d.de(it) }
        assertEquals(listOf(0, 1, 2), listOf(clase, llamada, tarea).map { it.nivel })
        assertTrue(llamada.y >= clase.y + m.cabeza - 3 && tarea.y >= llamada.y + m.cabeza - 3)
        assertTrue(tarea.y + tarea.alto <= llamada.y + llamada.alto && llamada.y + llamada.alto <= clase.y + clase.alto)
    }

    @Test
    fun `lo que ya paso se junta`() {
        val l = listOf(ingles, meditar, ejercicio, estudiar, leer) + clases.take(2) + fijo("Programación", 15.0, 17.0) + Elemento("Guitarra", Origen.HABITO, Forma.BLOQUE, "Guitarra", h(18.0), h(19.0))
        val todo = armar(l, 16.5)
        val junto = armar(l, 16.5, minimizado = true)
        assertEquals(15 * 60, junto.corte)
        assertEquals(15 * 60, todo.corte)
        assertEquals(emptyList(), todo.antes)
        assertEquals(listOf("Inglés", "Cálculo", "Física", "Meditar").sorted(), junto.antes.map { it.titulo }.sorted())
        assertEquals(listOf("Meditar"), junto.faltan.map { it.titulo })
        assertTrue(junto.alto < todo.alto - 300)
        assertEquals(listOf("Programación", "Ejercicio", "Guitarra", "Estudiar", "Leer"), junto.piezas.sortedBy { it.y }.map { it.e.titulo })
        // El trabajo se recorta, pero no se pierde.
        val t = armar(listOf(trabajo, evento("Junta", 11.0, 12.0)) + habitos, 14.0, minimizado = true)
        assertTrue(assertNotNull(t.yAhora) >= t.de("Trabajo").y + m.cabeza - 3)
        assertEquals(listOf("Inglés", "Meditar", "Junta"), t.antes.map { it.titulo })
    }

    @Test
    fun `lo que acaba de terminar ya no estorba`() {
        val d = armar(clases + habitos, 10.1, minimizado = true)
        assertEquals(h(10.1) - 30, d.corte)
        assertTrue(d.antes.any { it.titulo == "Física" } && d.piezas.none { it.e.titulo == "Física" })
        // Lo que sigue en curso se ve desde que empezó.
        assertEquals(h(8.5), armar(clases + habitos, 9.9, minimizado = true).corte)
    }

    @Test
    fun `temprano no hay nada que ocultar y otro dia se ve completo`() {
        assertNull(armar(clases + habitos.drop(2), 6.5, minimizado = true).corte)
        val otro = armar(clases + habitos, null, minimizado = true)
        assertNull(otro.corte)
        assertNull(otro.yAhora)
        assertEquals(10, otro.piezas.size)
    }

    @Test
    fun `dos cosas a la misma hora comparten el ancho`() {
        val d = armar(listOf(evento("A", 10.0, 11.0), evento("B", 10.5, 11.5), evento("C", 12.0, 13.0), tarea("x", 9.0), tarea("y", 9.0), tarea("z", 9.1)), 8.0)
        assertEquals(listOf(2, 2, 1), listOf("A", "B", "C").map { d.de(it).carril.total })
        assertTrue(d.de("y").y > d.de("x").y && d.de("z").y > d.de("y").y)
    }

    @Test
    fun `un turno de noche se ve sin las horas vacias`() {
        val d = armar(listOf(fijo("Trabajo", 0.0, 7.0, TipoFijo.TRABAJO).copy(deAyer = true), fijo("Otro", 22.0, 30.0)), 12.0)
        assertTrue(d.y(6 * 60) < 60f)
        assertTrue(d.de("Otro").y + d.de("Otro").alto <= d.alto)
    }

    @Test
    fun `dice que se hace y que sigue`() {
        val juntas = listOf(evento("Junta", 11.0, 12.0), evento("Llamada", 16.0, 16.5), trabajo, tarea("Mochila", 21.0))
        fun va(ahora: Double) = MomentoAgenda.de(juntas, h(ahora)).let { Triple(it.actual?.titulo, it.sigue?.titulo, it.sigueA) }
        assertEquals(Triple(null, "Trabajo", 540), va(8.0))
        assertEquals(Triple("Trabajo", "Junta", 660), va(10.0))
        assertEquals(Triple("Llamada", "Trabajo", 990), va(16.2))
        assertEquals(Triple("Trabajo", "Mochila", 1260), va(17.0))
        assertEquals(Triple(null, null, 0), va(22.0))
        assertEquals("Trabajo", MomentoAgenda.de(juntas, h(16.2)).afuera?.titulo)
    }

    @Test
    fun `aguanta cualquier dia`() {
        val azar = Random(3)
        repeat(1500) { vuelta ->
            val l = (0 until azar.nextInt(0, 22)).map { i ->
                val a = azar.nextInt(0, 1439)
                when (azar.nextInt(6)) {
                    0 -> Elemento("r$i", Origen.HABITO, Forma.FRANJA, "r$i", a.coerceAtMost(1300), (a + azar.nextInt(30, 700)).coerceAtMost(1440).coerceAtLeast(a + 1), hecho = azar.nextBoolean())
                    1 -> Elemento("t$i", Origen.TAREA, Forma.PUNTO, "t$i", a, a, hecho = azar.nextBoolean())
                    2 -> Elemento("w$i", Origen.FIJO, Forma.BLOQUE, "w$i", a, a + azar.nextInt(60, 600), tipo = TipoFijo.TRABAJO)
                    else -> Elemento("e$i", Origen.EVENTO, Forma.BLOQUE, "e$i", a, a + azar.nextInt(1, 200), omitido = azar.nextInt(9) == 0, deAyer = false)
                }
            }
            val ahora = azar.nextInt(0, 1440).takeIf { azar.nextInt(8) > 0 }
            val d = Acomodo.armar(l, ahora, azar.nextBoolean(), MedidasDia.conLetra(1f + azar.nextFloat() * 0.6f), { azar.nextInt(0, 400) }, { if (azar.nextBoolean()) azar.nextInt(0, 1440) else null })
            val n = l.count { !it.omitido }
            val vistos = (d.piezas.map { it.e } + d.antes + d.sinHueco).map { it.clave }
            assertEquals(vistos.size, vistos.toSet().size, "repetidos en $vuelta")
            assertEquals(n, vistos.size + l.count { e -> e.contiene && e.clave !in vistos }, "faltan en $vuelta")
            assertTrue(d.alto in 50f..9000f && d.piezas.all { it.y.isFinite() && it.alto > 0 && abs(it.y) < 9000 })
            if (d.corte == null) assertTrue(d.antes.isEmpty())
        }
    }
}
