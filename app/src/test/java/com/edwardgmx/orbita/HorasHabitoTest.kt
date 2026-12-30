package com.edwardgmx.orbita

import com.edwardgmx.orbita.datos.Habito
import com.edwardgmx.orbita.datos.Horario
import com.edwardgmx.orbita.datos.ReglaDia
import com.edwardgmx.orbita.datos.TipoHabito
import com.edwardgmx.orbita.dominio.Duraciones
import com.edwardgmx.orbita.dominio.HorasHabito
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Las pestañas de la hora exacta y la duración en horas y minutos. */
class HorasHabitoTest {
    private val siete = listOf(Horario(5, 1, 420, 30))
    private val lunAVie = 0b0011111

    @Test
    fun `ir a por dia y regresar no cambia nada`() {
        val a = HorasHabito.de(siete)
        val b = a.copy(distintas = true)
        assertEquals(listOf(0, 1, 2, 3, 4), b.lista(lunAVie).map { it.dia })
        assertTrue(b.lista(lunAVie).all { it.inicio == 420 && it.duracion == 30 })
        assertEquals(siete, b.copy(distintas = false).lista(lunAVie))
    }

    @Test
    fun `cada pestana conserva lo suyo`() {
        val martes = HorasHabito.de(siete).copy(distintas = true).poner(1, listOf(Horario(inicio = 1140, duracion = 45)))
        val iguales = martes.copy(distintas = false).poner(null, listOf(Horario(inicio = 480)))
        assertEquals(listOf(480), iguales.lista(lunAVie).map { it.inicio })
        val otra = iguales.copy(distintas = true)
        assertEquals(1140, otra.delDia(1).single().inicio)
        assertEquals(480, otra.delDia(0).single().inicio)
    }

    @Test
    fun `un dia apagado guarda sus horas para cuando regrese`() {
        val h = HorasHabito.de(siete).copy(distintas = true).poner(2, listOf(Horario(inicio = 900)))
        assertEquals(listOf(0, 1), h.lista(0b0000011).map { it.dia })
        assertEquals(900, h.lista(0b0000111).single { it.dia == 2 }.inicio)
    }

    @Test
    fun `abrir uno distinto por dia lo deja igual`() {
        val l = listOf(Horario(1, 1, 600, 30, 0), Horario(2, 1, 1140, 45, 1), Horario(3, 1, 480, 0, 1)).sortedBy { it.inicio }
        val h = HorasHabito.de(l)
        assertTrue(h.distintas)
        assertEquals(l, h.lista(0b0000011))
        assertEquals(2, h.veces(0b0000011))
        assertEquals(1, h.veces(0b0000001))
        // En la pestaña de misma hora se propone la del primer día.
        assertEquals(listOf(600 to Horario.CADA_DIA), h.iguales.map { it.inicio to it.dia })
    }

    @Test
    fun `usar las horas de un dia en todos`() {
        val h = HorasHabito.de(siete).copy(distintas = true).poner(1, listOf(Horario(inicio = 1140, duracion = 45))).copiarATodos(1)
        assertEquals(setOf(1140), h.lista(127).map { it.inicio }.toSet())
        assertEquals((0..6).toList(), h.lista(127).map { it.dia }.sorted())
        assertEquals(420, h.iguales.single().inicio)
    }

    @Test
    fun `la hora que se agrega no cae encima de otra`() {
        assertEquals(HorasHabito.PRIMERA, HorasHabito.otra(emptyList()))
        assertEquals(630, HorasHabito.otra(siete).inicio)
        assertEquals(30, HorasHabito.otra(siete).duracion)
        assertEquals(1020, HorasHabito.otra(listOf(Horario(inicio = 1200, duracion = 60))).inicio)
        var l = siete
        repeat(HorasHabito.MAXIMO - 1) { l = l + HorasHabito.otra(l) }
        assertTrue(l.all { it.inicio in 0 until 1440 })
    }

    @Test
    fun `la regla depende de cuantas veces y de si se mide`() {
        val siNo = Habito(1, "Agua")
        assertEquals(ReglaDia.TODOS, HorasHabito.regla(siNo, 2))
        assertEquals(ReglaDia.AL_MENOS, HorasHabito.regla(siNo, 4))
        assertEquals(ReglaDia.META, HorasHabito.regla(siNo.copy(tipo = TipoHabito.MEDIBLE, meta = 2.0), 4))
    }

    @Test
    fun `la duracion se escribe en horas y minutos`() {
        assertEquals(90, Duraciones.leer("1", "30"))
        assertEquals(120, Duraciones.leer("2", ""))
        assertEquals(45, Duraciones.leer("", "45"))
        assertEquals(90, Duraciones.leer("1.5", ""))
        assertEquals(90, Duraciones.leer("1,5", "0"))
        assertEquals(90, Duraciones.leer("0", "90"))
        assertEquals(0, Duraciones.leer("", ""))
        assertNull(Duraciones.leer("1.2.3", ""))
    }
}
