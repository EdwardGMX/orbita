package com.edwardgmx.orbita.ui.pantallas

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import com.edwardgmx.orbita.datos.Ajustes
import com.edwardgmx.orbita.datos.Frecuencia
import com.edwardgmx.orbita.datos.Habito
import com.edwardgmx.orbita.datos.Horario
import com.edwardgmx.orbita.datos.ModoHorario
import com.edwardgmx.orbita.datos.ReglaDia
import com.edwardgmx.orbita.datos.TipoHabito
import com.edwardgmx.orbita.dominio.HorasHabito
import com.edwardgmx.orbita.dominio.Paleta
import com.edwardgmx.orbita.dominio.Reglas
import com.edwardgmx.orbita.dominio.Trazos
import com.edwardgmx.orbita.dominio.Unidades
import com.edwardgmx.orbita.orbita
import com.edwardgmx.orbita.ui.Frases
import com.edwardgmx.orbita.ui.Ir
import com.edwardgmx.orbita.ui.LocalDatos
import com.edwardgmx.orbita.ui.componentes.Ajustador
import com.edwardgmx.orbita.ui.componentes.BotonGrande
import com.edwardgmx.orbita.ui.componentes.BotonIcono
import com.edwardgmx.orbita.ui.componentes.Confirmar
import com.edwardgmx.orbita.ui.componentes.DialogoNumero
import com.edwardgmx.orbita.ui.componentes.DialogoTexto
import com.edwardgmx.orbita.ui.componentes.Etiqueta
import com.edwardgmx.orbita.ui.componentes.Ficha
import com.edwardgmx.orbita.ui.componentes.Gris
import com.edwardgmx.orbita.ui.componentes.Hoja
import com.edwardgmx.orbita.ui.componentes.Icono
import com.edwardgmx.orbita.ui.componentes.Segmentos
import com.edwardgmx.orbita.ui.componentes.Texto
import com.edwardgmx.orbita.ui.componentes.Titulo
import com.edwardgmx.orbita.ui.recordarAccion
import com.edwardgmx.orbita.ui.tema.Orbita
import com.edwardgmx.orbita.ui.tema.placa

data class Borrador(val h: Habito, val horarios: List<Horario>)

/** Cómo se reparten las horas exactas: iguales, distintas cada día o cada cierto tiempo. */
enum class Reparto { IGUAL, POR_DIA, CADA }

/** Guarda el hábito que se está creando o editando mientras se pasa de una pantalla a otra. */
class EditorVM : ViewModel() {
    private var h by mutableStateOf(Habito(nombre = ""))
    var horas by mutableStateOf(HorasHabito())
        private set
    val borrador: Borrador by derivedStateOf { Borrador(h, horas.lista(h.dias)) }
    private var original = borrador
    val esNuevo: Boolean get() = borrador.h.id == 0L
    val hayCambios: Boolean get() = borrador != original

    fun abrir(inicial: Habito?, horarios: List<Horario>) {
        iconoAMano = inicial != null
        h = inicial ?: Habito(nombre = "", icono = "estrella", color = (0..11).random())
        horas = HorasHabito.de(horarios)
        diasAntes = null
        cada = h.modo == ModoHorario.CADA
        reglaAMano = inicial != null && veces > 1
        original = borrador
    }

    fun cambiar(f: (Habito) -> Habito) {
        h = f(h)
        contar()
    }

    /** Mientras no se elija un icono a mano, sigue al nombre que se escribe. */
    private var iconoAMano = false

    fun nombrar(t: String) = cambiar { it.copy(nombre = t, icono = if (iconoAMano) it.icono else sugerencias(t, "estrella").first()) }

    fun ponerIcono(i: String) {
        iconoAMano = true
        cambiar { it.copy(icono = i) }
    }

    // --- Cuándo ---

    /** Si la última vez que tuvo hora exacta era cada cierto tiempo, para regresar a esa pestaña. */
    private var cada = false

    /** Los días que tenía un hábito de varias veces por semana, mientras usa horas por día. */
    private var diasAntes: Int? = null

    /** La regla para la racha se propone sola hasta que se elige una. */
    private var reglaAMano = false

    val exacta: Boolean get() = h.modo == ModoHorario.EXACTA || h.modo == ModoHorario.CADA
    val reparto: Reparto get() = if (h.modo == ModoHorario.CADA) Reparto.CADA else if (horas.distintas) Reparto.POR_DIA else Reparto.IGUAL

    /** Cuántas veces toca al día, en el día que más tiene. */
    val veces: Int
        get() = when (h.modo) {
            ModoHorario.EXACTA -> horas.veces(h.dias)
            ModoHorario.CADA -> Reglas.horasCada(h.cadaDesde, h.cadaHasta, h.cadaMin).size
            else -> 0
        }

    fun ponerModo(m: ModoHorario) {
        h = h.copy(modo = if (m == ModoHorario.EXACTA && cada) ModoHorario.CADA else m)
        acomodar()
    }

    fun repartir(r: Reparto) {
        cada = r == Reparto.CADA
        if (!cada) horas = horas.copy(distintas = r == Reparto.POR_DIA)
        h = h.copy(modo = if (cada) ModoHorario.CADA else ModoHorario.EXACTA)
        acomodar()
    }

    /** Con horas por día los días siempre son fijos. Al dejar esa pestaña vuelven las veces por semana, si las había. */
    private fun acomodar() {
        if (h.modo == ModoHorario.EXACTA && horas.iguales.isEmpty()) horas = horas.copy(iguales = listOf(HorasHabito.PRIMERA))
        val porDia = h.modo == ModoHorario.EXACTA && horas.distintas
        val antes = diasAntes
        if (porDia && h.frecuencia != Frecuencia.DIAS) {
            diasAntes = h.dias
            h = h.copy(frecuencia = Frecuencia.DIAS, dias = Habito.TODOS_LOS_DIAS)
        } else if (!porDia && antes != null) {
            diasAntes = null
            h = h.copy(frecuencia = Frecuencia.VECES_SEMANA, dias = antes)
        }
        contar()
    }

    /** Las horas de un día de la semana, o las iguales si [dia] es null. */
    fun ponerHoras(dia: Int?, l: List<Horario>) {
        horas = horas.poner(dia, l)
        contar()
    }

    fun copiarATodos(dia: Int) {
        horas = horas.copiarATodos(dia)
        contar()
    }

    /** Pone o quita un día. Siempre queda al menos uno. */
    fun alternarDia(dia: Int) = cambiar { x -> x.copy(dias = (x.dias xor (1 shl dia)).let { n -> if (n == 0) x.dias else n }) }

    fun ponerRegla(r: ReglaDia, n: Int = h.reglaN) {
        reglaAMano = true
        cambiar { it.copy(regla = r, reglaN = n) }
    }

    private fun contar() {
        if (reglaAMano) return
        val n = veces
        h = if (n > 1) h.copy(regla = HorasHabito.regla(h, n), reglaN = n - 1) else h.copy(regla = original.h.regla, reglaN = original.h.reglaN)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PantallaEditor(ir: Ir, vm: EditorVM) {
    val app = LocalContext.current.orbita
    val d = LocalDatos.current
    val aj = Orbita.ajustes
    val c = Orbita.colores
    val accion = recordarAccion()
    val h = vm.borrador.h
    val tono = c.tono(h.color)
    val sobre = c.sobreTono
    var dialogo by remember { mutableStateOf("") }

    fun salir() {
        if (vm.hayCambios) dialogo = "salir" else ir.atras()
    }
    BackHandler { salir() }

    fun guardar() {
        val b = vm.borrador
        val listo = b.h.copy(nombre = b.h.nombre.trim(), modo = if (b.h.modo == ModoHorario.EXACTA && b.horarios.isEmpty()) ModoHorario.LIBRE else b.h.modo)
        accion(true) { repo.guardarHabito(listo, b.horarios) }
        ir.atras()
    }

    Column(Modifier.fillMaxSize().statusBarsPadding().imePadding()) {
        Row(Modifier.fillMaxWidth().heightIn(min = 52.dp).padding(start = 20.dp, end = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Titulo(if (vm.esNuevo) "Nuevo hábito" else "Editar hábito", 24, Modifier.weight(1f))
            BotonIcono("cerrar", "Cerrar", ::salir, fondo = c.superficie, forma = CircleShape, icono = 20.dp)
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
            Row(
                Modifier.fillMaxWidth().padding(top = 8.dp).clip(Orbita.formas.r(24)).background(tono).padding(14.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Box(
                    Modifier.size(56.dp).placa(CircleShape, sobre).clickable(onClickLabel = "Elegir icono") { dialogo = "iconos" },
                    contentAlignment = Alignment.Center,
                ) { Icono(h.icono, tam = 28.dp, color = tono) }
                Column(Modifier.weight(1f)) {
                    Texto("Nombre", tam = 13, peso = FontWeight.SemiBold, color = sobre)
                    BasicTextField(
                        h.nombre, { t -> if (t.length <= 40) vm.nombrar(t) }, Modifier.fillMaxWidth().padding(vertical = 2.dp).semantics { contentDescription = "Nombre del hábito" },
                        textStyle = Orbita.letras.titulo(22, sobre), singleLine = true, cursorBrush = SolidColor(sobre),
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
                        decorationBox = { campo ->
                            Box {
                                if (h.nombre.isEmpty()) Titulo("Escríbelo aquí", 22, color = sobre.copy(alpha = 0.6f), lineas = 1)
                                campo()
                            }
                        },
                    )
                    Texto(Frases.resumen(h, vm.borrador.horarios), tam = 14, peso = FontWeight.Medium, color = sobre, lineas = 1)
                }
            }

            Segmentos(
                listOf("Sí o no", "Medible", "Dejar algo"), h.tipo.ordinal,
                { i ->
                    val tipo = TipoHabito.entries[i]
                    vm.cambiar { x ->
                        val u = Unidades.de(x.unidad.ifEmpty { "min" })
                        if (tipo == TipoHabito.MEDIBLE && x.tipo != TipoHabito.MEDIBLE) x.copy(tipo = tipo, unidad = u.clave, meta = u.meta, paso = u.paso)
                        else if (tipo != TipoHabito.MEDIBLE) x.copy(tipo = tipo, unidad = "", meta = 1.0, paso = 1.0) else x.copy(tipo = tipo)
                    }
                },
                Modifier.fillMaxWidth().padding(top = 14.dp),
            )
            Gris(
                when (h.tipo) {
                    TipoHabito.SI_NO -> "Lo marcas cuando lo haces."
                    TipoHabito.MEDIBLE -> "Sumas lo que llevas hasta llegar a tu meta."
                    TipoHabito.DEJAR -> "Lo marcas cada día que logras evitarlo."
                },
                Modifier.padding(top = 8.dp),
            )

            if (h.tipo == TipoHabito.MEDIBLE) {
                Etiqueta("Unidad", Modifier.padding(top = 16.dp, bottom = 8.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    val propias = (aj.unidades + h.unidad).filter { u -> u.isNotEmpty() && Unidades.BASE.none { it.clave == u } }.distinct()
                    (Unidades.BASE.map { it.clave } + propias).forEach { u ->
                        Ficha(u, h.unidad == u, { vm.cambiar { it.copy(unidad = u, meta = Unidades.de(u).meta, paso = Unidades.de(u).paso) } }, color = tono, sobre = sobre)
                    }
                    Ficha("Crear unidad", false, { dialogo = "unidad" }, tinta = c.acento)
                }
                FilaAjuste("Meta diaria") {
                    Ajustador(
                        if (h.meta > 0) Unidades.cantidad(h.meta, h.unidad) else "Libre",
                        { vm.cambiar { it.copy(meta = menos(it.meta, it.paso)) } }, { vm.cambiar { it.copy(meta = it.meta + it.paso) } },
                        alTocarValor = { dialogo = "meta" }, descripcion = "meta",
                    )
                }
                if (Reglas.metaPorHorario(h, vm.borrador.horarios) != null) Gris("Como tiene horas distintas cada día, la meta es lo que dura ese día.")
                FilaAjuste("Cada toque suma") {
                    val u = Unidades.de(h.unidad)
                    Ajustador(
                        Unidades.amable(h.paso, h.unidad),
                        { vm.cambiar { it.copy(paso = anterior(it.paso, u.paso)) } }, { vm.cambiar { it.copy(paso = siguiente(it.paso, u.paso)) } },
                        alTocarValor = { dialogo = "paso" }, descripcion = "lo que suma cada toque",
                    )
                }
            }

            Row(
                Modifier.fillMaxWidth().padding(top = 16.dp).placa(Orbita.formas.r(22), c.superficie).clickable { ir.a("cuando") }.heightIn(min = 70.dp).padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Icono("reloj", tam = 26.dp, color = tono)
                Column(Modifier.weight(1f)) {
                    Texto("Cuándo", peso = FontWeight.SemiBold)
                    Gris(Frases.cuando(h, vm.borrador.horarios) + if (h.modo != ModoHorario.LIBRE && h.enReloj) ". Se ve en el reloj" else "", lineas = 2)
                    if (h.aviso) Gris("Con recordatorio")
                }
                Icono("adelante", tam = 20.dp, color = c.gris)
            }

            Etiqueta("Icono y color", Modifier.padding(top = 20.dp, bottom = 8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                val sugeridos = sugerencias(h.nombre, h.icono)
                sugeridos.forEach { i ->
                    val si = i == h.icono
                    Box(
                        Modifier.weight(1f).height(46.dp).placa(Orbita.formas.r(15), if (si) tono else c.superficie)
                            .selectable(selected = si, role = Role.RadioButton) { vm.ponerIcono(i) }.semantics { contentDescription = "Icono $i" },
                        contentAlignment = Alignment.Center,
                    ) { Icono(i, tam = 22.dp, color = if (si) sobre else c.media) }
                }
                Box(
                    Modifier.weight(1f).height(46.dp).placa(Orbita.formas.r(15), c.superficie).clickable { dialogo = "iconos" }.semantics { contentDescription = "Ver todos los iconos" },
                    contentAlignment = Alignment.Center,
                ) { Icono("puntos", tam = 22.dp, color = c.acento) }
            }
            SelectorColor(h.color, Modifier.padding(top = 8.dp)) { i -> vm.cambiar { it.copy(color = i) } }

            Etiqueta("Categoría, opcional", Modifier.padding(top = 18.dp, bottom = 8.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                (Ajustes.CATEGORIAS + aj.categorias + d.habitos.map { it.categoria } + h.categoria).filter { it.isNotBlank() }.distinct().forEach { k ->
                    Ficha(k, h.categoria == k, { vm.cambiar { it.copy(categoria = if (it.categoria == k) "" else k) } }, color = tono, sobre = sobre)
                }
                Ficha("Crear categoría", false, { dialogo = "categoria" }, tinta = c.acento)
            }
            Spacer(Modifier.height(24.dp))
        }
        BotonGrande("Guardar hábito", ::guardar, Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 20.dp, vertical = 14.dp), activo = h.nombre.isNotBlank())
    }

    val cerrar = { dialogo = "" }
    when (dialogo) {
        "salir" -> Confirmar("¿Salir sin guardar?", "Se perderán los cambios de este hábito.", "Salir", { ir.atras() }, cerrar)
        "iconos" -> HojaIconos(h.icono, tono, sobre, vm::ponerIcono, cerrar)
        "meta" -> DialogoNumero("Meta diaria", h.meta, h.unidad, "Usar", { v -> vm.cambiar { it.copy(meta = v) } }, cerrar, nota = "Con 0, cualquier cantidad cuenta.", permiteCero = true)
        "paso" -> DialogoNumero("Cada toque suma", h.paso, h.unidad, "Usar", { v -> vm.cambiar { it.copy(paso = v) } }, cerrar)
        "unidad" -> DialogoTexto("Crear unidad", "", "Por ejemplo, tazas", "Crear", { u ->
            app.ajustes.cambiar { it.copy(unidades = (it.unidades + u).distinct()) }
            vm.cambiar { it.copy(unidad = u, meta = Unidades.de(u).meta, paso = Unidades.de(u).paso) }
        }, cerrar, maximo = 12)
        "categoria" -> DialogoTexto("Crear categoría", "", "Por ejemplo, Familia", "Crear", { k ->
            app.ajustes.cambiar { it.copy(categorias = (it.categorias + k).distinct()) }
            vm.cambiar { it.copy(categoria = k) }
        }, cerrar, maximo = 18)
    }
}

private fun menos(valor: Double, paso: Double) = (valor - paso).let { if (it < 1e-6) 0.0 else it }

/** Pasos redondos alrededor del valor inicial de la unidad: 0.05, 0.1, 0.25, 0.5, 1, 2, 5, 10 y así. */
private fun escalera(base: Double): List<Double> {
    val e = generateSequence(0.01) { it * 10 }.takeWhile { it <= 10_000 }.flatMap { sequenceOf(it, it * 2.5, it * 5) }.map { Math.round(it * 1000) / 1000.0 }
    return (e + base).filter { it >= 0.05 }.toSortedSet().toList()
}

private fun siguiente(v: Double, base: Double) = escalera(base).firstOrNull { it > v + 1e-6 } ?: v
private fun anterior(v: Double, base: Double) = escalera(base).lastOrNull { it < v - 1e-6 } ?: v

private val PALABRAS = listOf(
    "correr" to listOf("corr", "trot"), "pesa" to listOf("ejerc", "gym", "pesas", "fuerza", "entren"), "bici" to listOf("bici", "cicl"),
    "pasos" to listOf("camin", "pasos"), "natacion" to listOf("nad", "nata"), "agua" to listOf("agua", "hidrat"), "libro" to listOf("leer", "lectura", "libro"),
    "audifonos" to listOf("video", "podcast", "escuch"), "idiomas" to listOf("ingl", "idioma", "franc", "alem"), "graduacion" to listOf("estudi", "curso", "tarea", "clase"),
    "codigo" to listOf("program", "código", "python", "sql"), "cama" to listOf("dorm", "sueñ"), "amanecer" to listOf("levant", "despert", "madrug"),
    "flor" to listOf("medit", "yoga", "respir"), "pluma" to listOf("escrib", "diario"), "alcancia" to listOf("ahorr"), "ensalada" to listOf("verdur", "ensal", "comer", "saludab"),
    "sin_refresco" to listOf("refresco", "azúcar", "azucar"), "sin_humo" to listOf("fumar", "cigar"), "sin_alcohol" to listOf("alcohol", "tomar", "cerveza"),
    "sin_pantalla" to listOf("celular", "pantalla", "redes"), "calculadora" to listOf("cálcul", "calcul", "álgebra", "algebra", "matem", "contab"),
    "grafica" to listOf("estad", "datos", "econom"), "maletin" to listOf("trabajo", "oficina", "servicio"), "cerebro" to listOf("psicol", "inteligencia"),
    "casa" to listOf("limpi", "orden", "casa"), "musica" to listOf("music", "música", "piano"),
    "guitarra" to listOf("guitar"), "pastilla" to listOf("vitamin", "medic", "pastill"), "gente" to listOf("famil", "amig"), "perro" to listOf("perro", "pasear"),
)

/** Seis iconos: el elegido, los que van con el nombre y algunos comunes. */
fun sugerencias(nombre: String, elegido: String): List<String> {
    val n = nombre.lowercase()
    val porNombre = PALABRAS.filter { (_, p) -> p.any { it in n } }.map { it.first }
    return (porNombre + elegido + listOf("estrella", "pesa", "agua", "libro", "luna", "corazon", "meta")).distinct().take(6).let { l ->
        if (elegido in l) l else l.dropLast(1) + elegido
    }
}

@Composable
private fun FilaAjuste(nombre: String, control: @Composable () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Texto(nombre, Modifier.weight(1f), peso = FontWeight.SemiBold)
        control()
    }
}

@Composable
fun SelectorColor(elegido: Int, modifier: Modifier = Modifier, alElegir: (Int) -> Unit) {
    val c = Orbita.colores
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Paleta.TONOS.indices.chunked(6).forEach { fila ->
            Row {
                fila.forEach { i ->
                    val si = i == elegido
                    Box(
                        Modifier.weight(1f).height(48.dp).selectable(selected = si, role = Role.RadioButton) { alElegir(i) }.semantics { contentDescription = "Color ${Paleta.TONOS[i].nombre}" },
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(Modifier.size(40.dp).then(if (si) Modifier.border(2.5.dp, c.tono(i), CircleShape) else Modifier), contentAlignment = Alignment.Center) {
                            Box(Modifier.size(if (si) 28.dp else 34.dp).clip(CircleShape).background(c.tono(i)))
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun HojaIconos(elegido: String, tono: Color, sobre: Color, alElegir: (String) -> Unit, alCerrar: () -> Unit, color: Int? = null, alElegirColor: (Int) -> Unit = {}) {
    val c = Orbita.colores
    Hoja(alCerrar, if (color == null) "Elige un icono" else "Icono y color") {
        Column(Modifier.heightIn(max = 520.dp).verticalScroll(rememberScrollState())) {
            if (color != null) SelectorColor(color, alElegir = alElegirColor)
            Trazos.PARA_HABITOS.forEach { (tema, iconos) ->
                Etiqueta(tema, Modifier.padding(top = 10.dp, bottom = 6.dp))
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    iconos.chunked(6).forEach { fila ->
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            fila.forEach { i ->
                                val si = i == elegido
                                Box(
                                    Modifier.weight(1f).height(48.dp).placa(Orbita.formas.r(14), if (si) tono else c.alta)
                                        .clickable { alElegir(i); if (color == null) alCerrar() }.semantics { contentDescription = "Icono $i" },
                                    contentAlignment = Alignment.Center,
                                ) { Icono(i, tam = 24.dp, color = if (si) sobre else c.tinta) }
                            }
                            // Rellena la última fila para que todos los cuadros midan lo mismo.
                            repeat(6 - fila.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                }
            }
        }
    }
}
