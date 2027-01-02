"""Usa la app como lo haría una persona, en un Android simulado, y guarda capturas de cada pantalla."""
import glob
import html
import json
import os
import re
import subprocess
import sys
import time
import traceback

import uiautomator2 as u2

APP = "com.edwardgmx.orbita"
SALIDA = sys.argv[1] if len(sys.argv) > 1 else "capturas"
SOLO = sys.argv[2].split(",") if len(sys.argv) > 2 and sys.argv[2] else []
os.makedirs(SALIDA, exist_ok=True)
# Pasos que solo se corren si se piden por nombre.
APARTE = {"humo", "recorrer todo"}
NUEVA = glob.glob("salida/*release.apk")[0]
fallas, notas = [], []


def adb(*a, entrada=None):
    r = subprocess.run(["adb", *a], capture_output=True, text=True, input=entrada, timeout=180)
    return (r.stdout + r.stderr).strip()


def sh(c):
    return adb("shell", c)


d = u2.connect()
d.settings["wait_timeout"] = 8
desfase = float(sh("date +%s").strip()) - time.time()
d.settings["operation_delay"] = (0, 0.25)


def foto(nombre):
    time.sleep(0.5)
    d.screenshot(f"{SALIDA}/{nombre}.png")


class Visto:
    """Algo encontrado en el volcado de la pantalla, cuando la búsqueda normal se queda con una copia vieja."""
    exists = True

    def __init__(self, x, y):
        self.x, self.y = x, y

    def center(self):
        return self.x, self.y

    def click(self):
        d.click(self.x, self.y)


def en_volcado(texto, exacto=False):
    for m in re.finditer(r"<node [^>]*>", d.dump_hierarchy()):
        t = [html.unescape(x) for x in re.findall(r' (?:text|content-desc)="([^"]*)"', m[0])]
        if texto in t or not exacto and any(texto in x for x in t):
            a = [int(x) for x in re.search(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', m[0]).groups()]
            return Visto((a[0] + a[2]) // 2, (a[1] + a[3]) // 2)
    return None


def nodo(texto):
    """Busca por texto exacto, por descripción y al final por texto parcial."""
    for s in ({"text": texto}, {"description": texto}, {"textContains": texto}, {"descriptionContains": texto}):
        n = d(**s)
        if n.exists:
            return n
    return None


def hay(texto, espera=6):
    fin = time.time() + espera
    while time.time() < fin:
        if nodo(texto) is not None:
            return True
        time.sleep(0.25)
    return en_volcado(texto) is not None


def tocar(texto, espera=8, cual=0):
    if not hay(texto, espera):
        raise AssertionError(f"no aparece «{texto}»")
    n = nodo(texto) or en_volcado(texto)
    n[cual].click() if cual else n.click()
    time.sleep(0.35)


def bajar_hasta(texto, veces=9, arriba=False):
    for _ in range(veces):
        n = nodo(texto)
        if n is not None:
            y = n.center()[1] if hasattr(n, "center") else 0
            ancho, alto = d.window_size()
            if alto * 0.08 < y < alto * 0.86:
                return
        d.swipe_ext("down" if arriba else "up", scale=0.55)
        time.sleep(0.3)
    if nodo(texto) is None:
        raise AssertionError(f"no se encontró «{texto}» al bajar")


def revisar(texto, espera=6):
    if not hay(texto, espera):
        raise AssertionError(f"debía verse «{texto}»")


def atras():
    d.press("back")
    time.sleep(0.4)


def abrir(ruta=None):
    sh("cmd statusbar collapse")
    extra = f" --es ruta '{ruta}'" if ruta else ""
    sh(f"am start -W -n {APP}/.MainActivity{extra}")
    time.sleep(0.9)


def viva():
    caida = adb("logcat", "-d", "-b", "crash")
    if APP in caida:
        adb("logcat", "-b", "crash", "-c")
        raise AssertionError("la app se cerró:\n" + "\n".join(caida.splitlines()[:40]))


def cuidar_hora():
    """Algunos teléfonos simulados regresan solos a la hora real. Aquí se les vuelve a poner la de la prueba."""
    if abs(float(sh("date +%s").strip() or 0) - time.time() - desfase) > 90:
        sh(time.strftime("date %m%d%H%M%Y.%S", time.localtime(time.time() + desfase)))
        print("       se volvió a poner la hora:", sh("date").strip(), flush=True)


def paso(nombre):
    def deco(f):
        if nombre not in SOLO if SOLO else nombre in APARTE:
            return f
        t = time.time()
        try:
            cuidar_hora()
            f()
            viva()
            print(f"BIEN   {nombre} ({time.time() - t:.0f} s)", flush=True)
        except Exception as e:  # noqa: BLE001
            fallas.append(nombre)
            print(f"FALLA  {nombre}: {e}", flush=True)
            traceback.print_exc(limit=3)
            try:
                d.screenshot(f"{SALIDA}/falla_{re.sub(r'[^a-z0-9]+', '_', nombre.lower())}.png")
                textos = re.findall(r'(?:text|content-desc)="([^"]+)"', d.dump_hierarchy())
                print("       en pantalla:", " | ".join(textos)[:1500], flush=True)
            except Exception:  # noqa: BLE001
                pass
            try:
                viva()
            except AssertionError as c:
                print(c, flush=True)
        return f
    return deco


def recuperar(archivo="orbita-ejemplo.json"):
    adb("push", f"app/build/{archivo}", f"/sdcard/Download/{archivo}")
    sh("content call --uri content://media/ --method scan_volume --arg external_primary")
    abrir("respaldo")
    tocar("Elegir archivo")
    time.sleep(2.5)
    if "documentsui" not in d.app_current()["package"]:
        abrir("respaldo")
        tocar("Elegir archivo")
        time.sleep(4)
    if not hay(archivo, 4):
        menu = d(descriptionMatches="(?i)(mostrar ra.ces|show roots)")
        if menu.exists:
            menu.click()
            time.sleep(0.8)
        d(textMatches="(?i)(descargas|downloads)").click()
    tocar(archivo, 10)
    revisar("¿Usar este respaldo?", 10)
    foto("18_confirmar_respaldo")
    tocar("Usar respaldo")
    revisar("Listo, tus datos están de vuelta.", 12)


def textos(ruta):
    abrir(ruta)
    time.sleep(1.2)
    return re.findall(r'(?:text|content-desc)="([^"]+)"[^>]*package="com.edwardgmx', d.dump_hierarchy())


@paso("actualizar sin perder nada")
def _():
    """Instala una versión anterior, le pone datos y encima instala la nueva, como lo haría cualquiera."""
    adb("uninstall", APP)
    r = adb("install", "anterior.apk")
    if "Success" not in r:
        raise AssertionError(f"no se instaló la versión anterior: {r}")
    try:
        abrir()
        tocar("Empezar", 20)
        tocar("Continuar")
        tocar("Empezar sin hábitos")
        recuperar()
        abrir("hoy")
        revisar("Estudiar", 10)
        tocar("Sumar 250 ml a Agua")
        revisar("1.5 de 2.5 L")
        antes = {ruta: textos(ruta) for ruta in ("detalle/1", "detalle/3", "detalle/5", "sesiones/3", "habitos")}
    finally:
        r = adb("install", "-r", NUEVA)
    if "Success" not in r:
        raise AssertionError(f"no se actualizó: {r}")
    abrir("hoy")
    revisar("1.5 de 2.5 L", 12)
    foto("00_actualizada")
    # Se compara con el mismo estilo de antes, para que quepa lo mismo en la pantalla.
    abrir("personalizar")
    tocar("Sólido", 10)
    time.sleep(1)
    for ruta, t in antes.items():
        hoy = textos(ruta)
        faltan = [x for x in t if x not in hoy and not re.search(r"\d:\d\d|\bmin\b", x)]
        if faltan or not t:
            raise AssertionError(f"cambió algo en {ruta}: {faltan}")


@paso("bienvenida")
def _():
    sh(f"pm clear {APP}")
    abrir()
    revisar("Empezar", 15)
    foto("01_bienvenida")
    tocar("Empezar")
    revisar("Dos permisos, si quieres")
    foto("02_permisos")
    for _ in range(2):
        tocar("Permitir")
        time.sleep(1)
        b = d(resourceId="com.android.permissioncontroller:id/permission_allow_button")
        if not b.wait(timeout=6):
            raise AssertionError("no salió la pregunta del permiso")
        b.click()
        time.sleep(0.8)
    revisar("Permitido")
    foto("03_permisos_listos")
    tocar("Continuar")
    tocar("Tomar agua")
    tocar("Leer")
    foto("04_primeros_habitos")
    tocar("Empezar con 2 hábitos")
    revisar("Tus hábitos", 10)
    revisar("Tomar agua")
    foto("05_hoy_nuevo")


@paso("humo")
def _():
    """Para versiones viejas de Android: entrar sin permisos ni hábitos."""
    sh(f"pm clear {APP}")
    abrir()
    tocar("Empezar", 20)
    foto("01_permisos")
    tocar("Continuar")
    tocar("Empezar sin hábitos")
    revisar("Empieza con un hábito", 10)
    foto("02_hoy_vacio")


@paso("marcar y deshacer")
def _():
    tocar("Sumar 250 ml a Tomar agua")
    revisar("0.25 de 2 L")
    d(text="Tomar agua").long_click()
    revisar("Deshacer lo último")
    foto("06_menu_habito")
    tocar("Deshacer lo último")
    revisar("0 de 2 L")


@paso("crear hábito con varios horarios")
def _():
    tocar("Agregar")
    foto("07_agregar")
    tocar("Hábito")
    d(description="Nombre del hábito").click()
    d.send_keys("Guitarra")
    time.sleep(0.4)
    tocar("Medible")
    tocar("min")
    foto("08_nuevo_habito")
    tocar("Cuándo")
    tocar("Hora exacta")
    time.sleep(0.5)
    foto("09_cuando_hora")
    tocar("Parte del día")
    foto("10_cuando_parte")
    tocar("Hora exacta")
    # La duración se puede escribir en horas y minutos.
    tocar("Dura, 30 min")
    revisar("¿Cuánto dura?")
    foto("11_duracion")
    d(description="Horas").click()
    time.sleep(0.5)
    d.send_keys("1")
    d(description="Minutos").click()
    time.sleep(0.5)
    d.send_keys("20")
    revisar("Son 1 h 20 min, termina a las 8:20 am")
    foto("11_duracion_escrita")
    tocar("Usar")
    revisar("Dura, 1 h 20 min")
    tocar("Dura, 1 h 20 min")
    d(text="30 min").click()
    bajar_hasta("Agregar otra hora")
    tocar("Agregar otra hora")
    revisar("Hora 2")
    bajar_hasta("Agregar otra hora")
    tocar("Agregar otra hora")
    foto("11_varias_horas")
    # Cada pestaña conserva lo suyo.
    bajar_hasta("Cada tanto", arriba=True)
    tocar("Cada tanto")
    revisar("veces al día")
    foto("12_cada_tanto")
    tocar("Misma hora")
    revisar("Hora 1")
    bajar_hasta("Usar 1 h 30 min como meta")
    tocar("Usar 1 h 30 min como meta")
    foto("12_varias_abajo")
    tocar("Listo")
    revisar("Guardar hábito")
    foto("13_editor_listo")
    bajar_hasta("Icono y color")
    foto("14_editor_abajo")
    tocar("Guardar hábito")
    revisar("Guitarra")
    revisar("0 de 3")
    foto("15_hoy_con_guitarra")


@paso("respaldo: guardar")
def _():
    abrir("respaldo")
    revisar("Guardar una copia")
    foto("16_respaldo")
    tocar("Elegir dónde guardar")
    b = d(resourceId="android:id/button1")
    if not b.wait(timeout=12):
        raise AssertionError("no abrió el selector de archivos")
    foto("17_selector_guardar")
    b.click()
    revisar("Respaldo guardado.", 10)
    archivos = sh("ls /sdcard/Download")
    if "orbita-20" not in archivos:
        notas.append(f"en Descargas hay: {archivos}")


@paso("respaldo: recuperar")
def _():
    recuperar()


@paso("hoy")
def _():
    abrir("hoy")
    revisar("Ejercicio", 10)
    foto("20_hoy")
    d.swipe_ext("up", scale=0.8)
    foto("21_hoy_abajo")
    d.swipe_ext("down", scale=0.9)


@paso("reloj del día")
def _():
    abrir("reloj")
    revisar("Reloj del día")
    foto("22_reloj_24")
    tocar("Ver el reloj en 12 horas")
    foto("23_reloj_12")
    d.swipe_ext("up", scale=0.7)
    foto("24_reloj_lista")
    d.swipe_ext("down", scale=0.9)
    tocar("Ver el reloj en 24 horas")
    tocar("Día siguiente")
    foto("25_reloj_manana")


@paso("plan")
def _():
    abrir("plan")
    time.sleep(1)
    foto("26_plan")
    revisar("Hoy, sin hora")
    d.swipe_ext("up", scale=0.7)
    foto("27_plan_abajo")
    d.swipe_ext("down", scale=0.9)
    if hay("Antes", 3):
        bajar_hasta("Antes")
        tocar("Antes")
        time.sleep(0.8)
        revisar("Ocultar lo que ya pasó")
        foto("27_plan_abierto")
    abrir("semana")
    revisar("Arma tu semana")
    foto("27_semana_vacia")


@paso("tareas")
def _():
    abrir("tareas")
    revisar("Enviar el reporte")
    foto("28_tareas")
    tocar("Agregar una tarea")
    d.send_keys("Llamar al banco")
    tocar("Agregar tarea")
    revisar("Llamar al banco")
    tocar("Enviar el reporte")
    revisar("Guardar tarea")
    foto("29_editar_tarea")
    d.swipe_ext("up", scale=0.6)
    foto("30_editar_tarea_abajo")
    atras()


@paso("hábitos")
def _():
    abrir("habitos")
    revisar("Estudiar")
    foto("31_habitos")
    tocar("Ordenar hábitos")
    foto("32_ordenar")
    tocar("Terminar de ordenar")
    tocar("Estudiar")
    revisar("días de racha", 6)
    foto("33_detalle")
    d.swipe_ext("up", scale=0.8)
    foto("34_detalle_abajo")
    tocar("Horarios de hoy")
    revisar("Mover el que sigue")
    foto("35_sesiones")
    revisar("Falta 1 h")
    tocar("Marcar el de las 6:00 pm")
    revisar("Desmarcar el de las 6:00 pm")
    foto("36_sesiones_hechas")
    tocar("Desmarcar el de las 6:00 pm")
    tocar("Mover el que sigue")
    revisar("Mover solo por este día")
    foto("36_mover")
    tocar("Cancelar")


@paso("cantidad")
def _():
    abrir("cantidad/2")
    revisar("de 2.5 L")
    foto("37_cantidad")
    tocar("+500 ml")
    time.sleep(1)
    foto("38_cantidad_mas")
    tocar("Deshacer")
    tocar("Otra cantidad")
    foto("39_otra_cantidad")
    tocar("Cancelar")


@paso("cronómetro")
def _():
    abrir("tiempo?habito=3")
    revisar("Iniciar")
    foto("40_cronometro")
    tocar("Iniciar")
    time.sleep(8)
    foto("41_cronometro_corre")
    tocar("Pausar")
    revisar("En pausa")
    tocar("Continuar")
    time.sleep(1)
    n = sh("dumpsys notification --noredact")
    if "En marcha" not in n:
        raise AssertionError("falta la notificación del cronómetro")
    tocar("Terminar")
    revisar("Se guardaron")
    foto("42_cronometro_guardado")


@paso("cuenta regresiva y manual")
def _():
    abrir("tiempo?habito=3")
    tocar("Regresiva")
    foto("43_regresiva")
    tocar("Manual")
    foto("44_manual_horario")
    tocar("Por duración")
    tocar("+15 min")
    foto("45_manual_duracion")
    tocar("Guardar tiempo")
    time.sleep(1)


@paso("avances")
def _():
    abrir("avances")
    revisar("de tus metas cumplidas")
    foto("46_avances_mes")
    d.swipe_ext("up", scale=0.8)
    foto("47_avances_abajo")
    d.swipe_ext("down", scale=0.9)
    tocar("Semana")
    foto("48_avances_semana")
    tocar("Año")
    foto("49_avances_anio")


@paso("horas distintas por día")
def _():
    abrir("detalle/1")
    tocar("Editar", 10)
    bajar_hasta("Cuándo")
    tocar("Cuándo")
    tocar("Por día")
    revisar("Cambiar", 8)
    foto("73_por_dia")
    # Hoy empieza abierto. Si hoy es martes, el primer toque lo cierra.
    d(text="mar").click()
    if not hay("Empieza, 15 minutos más", 2):
        d(text="mar").click()
    for _ in range(4):
        tocar("Empieza, 15 minutos más")
    revisar("8:00 am, 45 min")
    # El domingo descansa. Al encenderlo se abre, y apagarlo no borra sus horas. Cambiar de pestaña tampoco.
    bajar_hasta("domingo")
    revisar("Descanso")
    d(description="domingo").click()
    bajar_hasta("Dura, 15 minutos más")
    tocar("Dura, 15 minutos más")
    revisar("7:00 am, 1 h")
    d(description="domingo").click()
    revisar("Descanso")
    d(description="domingo").click()
    revisar("7:00 am, 1 h")
    foto("73_por_dia_cambiado")
    bajar_hasta("Misma hora", arriba=True)
    tocar("Misma hora")
    revisar("Agregar otra hora")
    foto("73_misma_hora")
    tocar("Por día")
    revisar("8:00 am, 45 min")
    tocar("Listo")
    foto("73_editor_por_dia")
    d(textStartsWith="Guardar").click()
    revisar("Lun 7:00 am, mar 8:00 am y 5 días más", 8)
    foto("73_detalle_por_dia")
    abrir("plan")
    # El martes de esta semana, que es el día que se cambió.
    martes = time.localtime(time.time() + (1 - time.localtime().tm_wday) * 86400)
    d(text=str(martes.tm_mday)).click()
    time.sleep(1)
    if time.localtime().tm_wday == 1 and hay("Antes", 3):
        # Si hoy es martes, lo que ya pasó está junto en una fila.
        bajar_hasta("Antes")
        tocar("Antes")
        time.sleep(0.8)
    bajar_hasta("Ejercicio")
    revisar("8:00 am")
    foto("73_plan_martes")


@paso("sueño por día")
def _():
    abrir("reloj")
    foto("74_reloj_doble")
    abrir("calendarios")
    bajar_hasta("Cambia las horas de cada noche")
    tocar("Cambia las horas de cada noche")
    revisar("Tus horas de sueño")
    d(text="sáb").click()
    revisar("Noche del sábado")
    for _ in range(4):
        tocar("Me duermo, 15 minutos más")
    revisar("12 a 7 am")
    foto("74_sueno")
    d(description="Tomarlas de mi calendario").click()
    revisar("Usa tu evento «Dormir», así se ve una sola vez")
    foto("74_sueno_calendario")
    abrir("reloj")
    time.sleep(1)
    foto("74_reloj_una_vez")


@paso("corregir un día")
def _():
    abrir("corregir/4")
    revisar("No hay nada registrado este día.", 10)
    tocar("Agregar otro rato")
    revisar("Meta de 20 min cumplida")
    tocar("Empezó, 5 minutos menos")
    revisar("35 min")
    foto("75_corregir")
    tocar("Guardar")
    time.sleep(1)
    abrir("corregir/4")
    revisar("35 min", 8)
    abrir("corregir/3")
    revisar("10:00 a 11:00 am", 8)
    if not hay("Terminó, 5 minutos más", 1):
        tocar("10:00 a 11:00 am")
    tocar("Terminó, 5 minutos más")
    revisar("10:00 a 11:05 am")
    foto("75_corregir_sesion")
    atras()
    revisar("¿Salir sin guardar?")
    tocar("Salir")
    abrir("corregir/2")
    revisar("Agregar cantidad", 8)
    foto("75_corregir_cantidad")


@paso("cambiar cómo se mide")
def _():
    """Un hábito de sí o no con tiempo medido pasa a minutos sin perder lo que duró."""
    with open("app/build/orbita-ejemplo.json") as f:
        r = json.load(f)
    dia = max(x["dia"] for x in r["registros"])
    base = dict(next(h for h in r["habitos"] if h["id"] == 6), modo="LIBRE", tipo="SI_NO", unidad="", meta=1.0, paso=1.0, archivado=False, orden=50)
    r["habitos"] += [dict(base, id=90, nombre="Nadar"), dict(base, id=91, nombre="Correr", tipo="MEDIBLE", unidad="min", meta=60.0, paso=5.0)]
    # El 91 quedó como lo dejaba la versión anterior: en minutos, pero cada rato vale 1.
    for habito in (90, 91):
        for atras_, minutos in ((2, 50), (1, 20), (1, 47), (0, 72)):
            ms = int((dia - atras_) * 86400000 + 24 * 3600000 + minutos * 1000)
            r["registros"].append(dict(
                id=9000 + len(r["registros"]), habitoId=habito, dia=dia - atras_, valor=1.0, tramo=-1, meta=60.0 if habito == 91 and atras_ == 0 else 1.0,
                necesarios=-1, momento=ms, segundos=minutos * 60, inicio=ms - minutos * 60000,
            ))
    with open("app/build/orbita-medir.json", "w") as f:
        json.dump(r, f, ensure_ascii=False)
    recuperar("orbita-medir.json")

    def barras():
        bajar_hasta("Minutos de los últimos 7 días")
        d.swipe_ext("up", scale=0.4)
        for n in ("50", "67", "72"):
            revisar(n)

    abrir("detalle/91")
    barras()
    foto("77_medir_reparado")
    abrir("detalle/90")
    barras()
    foto("77_medir_antes")
    bajar_hasta("Editar", arriba=True)
    tocar("Editar")
    tocar("Medible", 10)
    revisar("Meta diaria")
    tocar("Guardar hábito")
    time.sleep(1)
    abrir("detalle/90")
    revisar("Registrar tiempo", 10)
    foto("77_medir_despues_arriba")
    barras()
    foto("77_medir_despues")
    recuperar()


@paso("mediciones")
def _():
    abrir("mediciones?habito=3")
    revisar("A qué hora lo haces", 10)
    foto("76_mediciones_mes")
    tocar("Semana")
    foto("76_mediciones_semana")
    tocar("Año")
    foto("76_mediciones_anio")
    tocar("Agua")
    tocar("Mes")
    d.click(0.3, 0.45)
    foto("76_mediciones_agua")
    tocar("Ver cada registro")
    revisar("Agregar un registro")
    foto("76_registros_agua")
    tocar("Todo")
    foto("76_registros")


@paso("personalizar")
def _():
    abrir("personalizar")
    foto("50_personalizar")
    d.swipe_ext("up", scale=0.8)
    foto("51_personalizar_abajo")
    d.swipe_ext("down", scale=0.9)
    d.swipe_ext("down", scale=0.9)
    tocar("Claro")
    foto("52_personalizar_claro")
    abrir("hoy")
    foto("53_hoy_claro")
    abrir("reloj")
    foto("54_reloj_claro")
    abrir("habitos")
    foto("55_habitos_claro")
    abrir("avances")
    foto("56_avances_claro")
    abrir("detalle/3")
    foto("57_detalle_claro")
    abrir("tiempo?habito=3")
    foto("58_tiempo_claro")
    for i, ruta in enumerate(["sueno", "corregir/3", "mediciones?habito=3", "registros"]):
        abrir(ruta)
        foto(f"59_claro_{i}")
    abrir("personalizar")
    tocar("Oscuro")
    abrir("calendarios")
    revisar("Solo lectura")
    foto("59_calendarios")
    d.swipe_ext("up", scale=0.8)
    foto("60_calendarios_abajo")
    abrir("recordatorios")
    revisar("Hábitos que te avisan")
    foto("61_recordatorios")
    abrir("archivados")
    foto("62_archivados")


def mover_hora(horas):
    n = d(description="Hora de la muestra").info["bounds"]
    d.click(n["left"] + 26 + (n["right"] - n["left"] - 52) * horas / 23.75, (n["top"] + n["bottom"]) // 2)
    time.sleep(1.2)


@paso("estilos")
def _():
    abrir("personalizar")
    revisar("Grosor del vidrio", 10)
    for h in (2, 6.75, 9, 13, 18, 20):
        mover_hora(h)
        foto(f"85_luz_{int(h):02d}")
    tocar("Mi color")
    foto("86_mi_color")
    revisar("Siempre usa tu color principal.")
    tocar("Apagada")
    foto("86_apagada")
    tocar("Según la hora")
    tocar("Denso")
    foto("86_denso")
    tocar("Ligero")
    foto("86_ligero")
    tocar("Medio")
    tocar("Sólido")
    time.sleep(0.6)
    if hay("Grosor del vidrio", 1):
        raise AssertionError("el estilo sólido no debe mostrar las opciones del vidrio")
    foto("87_solido")
    abrir("hoy")
    foto("87_solido_hoy")
    abrir("detalle/3")
    foto("87_solido_detalle")
    abrir("avances")
    foto("87_solido_avances")
    abrir("personalizar")
    tocar("Vidrio")
    revisar("Luz ambiental")
    # Quieta, la pantalla no debe estarse dibujando sin parar.
    abrir("hoy")
    time.sleep(3)
    sh(f"dumpsys gfxinfo {APP} reset")
    time.sleep(6)
    cuadros = int(re.search(r"Total frames rendered: (\d+)", sh(f"dumpsys gfxinfo {APP}"))[1])
    print("       cuadros en 6 segundos sin tocar nada:", cuadros, flush=True)
    if cuadros > 20:
        raise AssertionError(f"se dibuja sin parar: {cuadros} cuadros")
    for i, ruta in enumerate(["hoy", "reloj", "plan", "habitos", "avances"]):
        abrir(ruta)
        foto(f"88_vidrio_{i}")
        d.swipe_ext("up", scale=0.4)
        foto(f"88_vidrio_{i}_abajo")
    for i, ruta in enumerate(["detalle/3", "detalle/1", "tiempo?habito=3", "cantidad/2", "mediciones?habito=3", "tarea?id=1", "calendarios", "sesiones/3", "corregir/3", "widgets", "respaldo"]):
        abrir(ruta)
        foto(f"89_vidrio_{i:02d}")
    abrir("tiempo?habito=3")
    tocar("Iniciar")
    time.sleep(3)
    foto("89_vidrio_corre")
    tocar("Descartar sin guardar")
    foto("89_vidrio_ventana")
    tocar("Descartar")


@paso("catálogo de widgets")
def _():
    abrir("widgets")
    revisar("Reloj y agenda")
    for i in range(16):
        foto(f"63_widgets_{i + 1:02d}")
        d.swipe_ext("up", scale=0.8)
        time.sleep(0.4)


def esperar_aviso(titulo, vueltas=12):
    for _ in range(vueltas):
        time.sleep(4)
        if re.search(rf"android.title=String \({re.escape(titulo)}\)", sh("dumpsys notification --noredact")):
            return
    raise AssertionError(f"no llegó «{titulo}»\n" + sh(f"dumpsys alarm | grep -A3 {APP}")[:1500])


def poner_hora(hhmm, segundos="45", dia=0):
    global desfase
    fecha = time.localtime(time.time() + dia * 86400)
    sh("date " + time.strftime("%m%d", fecha) + hhmm + time.strftime("%Y", fecha) + "." + segundos)
    desfase = float(sh("date +%s").strip() or 0) - time.time()
    time.sleep(1.5)


def elegir_widget(nombre):
    """Lo busca en el catálogo, que es largo, y abre sus opciones."""
    for _ in range(45):
        n = en_volcado(nombre, exacto=True)
        if n and 620 < n.y < d.window_size()[1] * 0.95:
            break
        # Con pasos largos hasta que se asoma, y luego cortos para que quede completo.
        d.swipe_ext("up", scale=0.24 if n else 0.5)
        time.sleep(0.3)
    if not n:
        raise AssertionError(f"no está {nombre} en el catálogo")
    x, y = n.center()
    d.click(x, y - 130)
    if not hay("Agregar a la pantalla de inicio", 5):
        raise AssertionError(f"no se abrió {nombre}")


def poner_widget(nombre, con_fotos=False):
    """Lo agrega desde la app, como lo haría cualquiera."""
    sh(f"am force-stop {APP}")
    abrir("widgets")
    revisar("Reloj y agenda", 10)
    elegir_widget(nombre)
    if con_fotos:
        foto("64_opciones_widget")
    d(text="Agregar a la pantalla de inicio").click()
    time.sleep(1.8)
    if con_fotos:
        foto("65_pregunta_del_telefono")
        print("       lanzador:", re.findall(r'text="([^"]+)"[^>]*class="([^"]*Button[^"]*)"', d.dump_hierarchy()), flush=True)
    botones = d(className="android.widget.Button")
    if not botones.wait(timeout=5):
        raise AssertionError("el teléfono no preguntó dónde ponerlo")
    botones[botones.count - 1].click()
    time.sleep(1.4)


@paso("widgets en la pantalla de inicio")
def _():
    lista = ["Reloj del día", "Lo que sigue", "Lista de hábitos", "Registro rápido", "Cronómetro"]
    for i, nombre in enumerate(lista):
        poner_widget(nombre, con_fotos=i == 0)
    print("       puestos:", len(lista), "| instalados:", sh(f"dumpsys appwidget | grep -c 'provider=.*{APP}'"), flush=True)
    d.press("home")
    time.sleep(1)
    d.press("home")
    time.sleep(2)
    for i in range(5):
        foto(f"66_inicio_{i + 1}")
        d.swipe(0.9, 0.45, 0.1, 0.45, 0.15)
        time.sleep(0.8)


def en_inicio(descripcion):
    """Pasa las páginas de la pantalla de inicio hasta ver algo que empiece así."""
    d.press("home")
    time.sleep(1)
    d.press("home")
    time.sleep(1)
    for _ in range(8):
        n = d(descriptionStartsWith=descripcion)
        if n.exists:
            return n
        d.swipe(0.9, 0.45, 0.1, 0.45, 0.15)
        time.sleep(0.8)
    raise AssertionError(f"no se encontró «{descripcion}» en la pantalla de inicio")


@paso("12 y 24 horas desde un widget")
def _():
    n = en_inicio("Ver en 12 horas")
    foto("66_reloj_24")
    n.click()
    time.sleep(2.5)
    if not d(description="Ver en 24 horas").exists:
        raise AssertionError("el widget no cambió a 12 horas")
    foto("66_reloj_12")
    # Cada widget recuerda la suya, y la app sigue como estaba.
    abrir("reloj")
    revisar("Ver el reloj en 12 horas", 10)


@paso("widgets que se tocan")
def _():
    n = en_inicio("Sumar 250 ml a Agua")
    antes = re.findall(r"Agua: ([0-9.]+) de", d.dump_hierarchy())
    n.click()
    time.sleep(2.5)
    despues = re.findall(r"Agua: ([0-9.]+) de", d.dump_hierarchy())
    print("       agua:", antes, "->", despues, flush=True)
    if antes == despues:
        raise AssertionError("el widget no sumó")
    foto("67_widget_sumado")
    abrir("hoy")
    revisar(f"{despues[0]} de 2.5 L")


@paso("cronómetro desde un widget")
def _():
    # Muestra el último hábito que se midió.
    n = en_inicio("Iniciar ")
    cual = n.info["contentDescription"]
    print("       ", cual, flush=True)
    n.click()
    time.sleep(5)
    foto("68_widget_cronometro")
    if not d(description="Pausar").exists:
        raise AssertionError("el widget no muestra el tiempo en marcha")
    d(description="Terminar y guardar").click()
    time.sleep(3)
    if not d(description=cual).exists:
        raise AssertionError("el widget no volvió a quedar listo")


@paso("cambiar un widget ya puesto")
def _():
    n = re.search(r"id=(\d+)(?:(?!id=\d).)*?WidgetReloj\}", sh("dumpsys appwidget"), re.S)
    if not n:
        raise AssertionError("no se encontró el widget del reloj")
    sh(f"am start -W -n {APP}/.widgets.ConfigurarWidget --ei appWidgetId {n.group(1)}")
    revisar("Fondo", 8)
    foto("69_configurar_widget")
    tocar("Claro")
    tocar("Ligero")
    tocar("Listo")
    time.sleep(1.5)
    d.press("home")
    time.sleep(1)
    d.press("home")
    time.sleep(1)
    d.swipe(0.9, 0.45, 0.1, 0.45, 0.15)
    time.sleep(1)
    foto("69_widget_claro")


def ver_plan_con(texto):
    """Abre la agenda a la hora de la prueba, aunque el teléfono la haya cambiado justo antes."""
    for _ in range(3):
        cuidar_hora()
        sh(f"am force-stop {APP}")
        abrir("plan")
        if hay(texto, 6):
            return
    revisar(texto)


DIAS = ["lunes", "martes", "miércoles", "jueves", "viernes", "sábado", "domingo"]


def nombrar(texto):
    d(description="Nombre").click()
    d.send_keys(texto)
    time.sleep(0.5)
    # Atrás cierra el teclado, pero si no está abierto sale de la pantalla.
    if "mInputShown=true" in sh("dumpsys input_method"):
        d.press("back")
        time.sleep(0.4)


@paso("horarios fijos")
def _():
    hoy = time.localtime(time.time() + desfase).tm_wday
    abrir("semana")
    tocar("Agregar horario", 10)
    revisar("Elige al menos un día.")
    foto("77_horario_nuevo")
    nombrar("Redes")
    tocar(DIAS[hoy])
    tocar(DIAS[(hoy + 2) % 7])
    foto("77_horario_clase")
    bajar_hasta("En el reloj")
    foto("77_horario_abajo")
    tocar("Guardar")
    revisar("Redes", 10)
    revisar("7:00 a 8:30 am")

    abrir("horario")
    tocar("Trabajo")
    nombrar("Trabajo")
    if hoy > 4:
        tocar(DIAS[hoy])
    foto("77_horario_trabajo")
    tocar("Guardar")
    revisar("Trab.", 10)
    d(descriptionStartsWith=f"Trabajo, {DIAS[hoy]}").click()
    revisar("9:00 am a 6:00 pm")
    foto("77_semana")

    ver_plan_con("Queda")
    revisar("Trabajo")
    foto("78_agenda_trabajo")
    d.swipe_ext("up", scale=0.7)
    foto("78_agenda_trabajo_abajo")
    abrir("reloj")
    time.sleep(1)
    foto("78_reloj_trabajo")
    abrir("hoy")
    foto("78_hoy_trabajo")

    # Un día sin trabajo, y de regreso.
    abrir("plan")
    tocar("Trabajo")
    revisar("Las demás semanas siguen igual.")
    foto("78_hoja_horario")
    tocar("Este día no va")
    time.sleep(1.2)
    bajar_hasta("Este día no va")
    foto("78_sin_trabajo")
    tocar("Este día no va")
    tocar("Este día sí va")
    ver_plan_con("Queda")

    # Horas distintas cada día.
    abrir("semana")
    d(descriptionStartsWith=f"Trabajo, {DIAS[hoy]}").click()
    bajar_hasta("Editar")
    tocar("Editar")
    revisar("Editar horario", 8)
    tocar("Distinta por día")
    bajar_hasta("9:00 am a 6:00 pm")
    n = d(text="9:00 am a 6:00 pm")
    n[min(hoy, n.count - 1)].click()
    time.sleep(0.6)
    bajar_hasta("Termina, 15 minutos menos")
    for _ in range(4):
        tocar("Termina, 15 minutos menos")
    revisar("9:00 am a 5:00 pm")
    foto("77_horario_distinto")
    tocar("Guardar")
    revisar("9:00 am a 5:00 pm", 10)
    foto("77_semana_distinta")

    # Uno que avisa, a las 7:00 pm.
    abrir("horario")
    tocar("Otro")
    nombrar("Taller")
    tocar(DIAS[hoy])
    bajar_hasta("Empieza, 15 minutos más")
    for _ in range(12):
        tocar("Empieza, 15 minutos más")
    bajar_hasta("Avisarme antes")
    d(description="Avisarme antes").click()
    revisar("10 min antes")
    foto("77_horario_aviso")
    tocar("Guardar")
    revisar("Taller", 10)

    # Lo que no tiene hora se puede quitar de la agenda.
    abrir("agenda")
    revisar("Cómo se acomoda", 10)
    foto("79_opciones")
    tocar("Lo que no tiene hora")
    abrir("plan")
    time.sleep(1)
    foto("79_agenda_otra")
    if hay("Hoy, sin hora", 1):
        raise AssertionError("sigue a la vista lo que no tiene hora")
    abrir("agenda")
    tocar("Lo que no tiene hora")
    abrir("personalizar")
    tocar("Claro")
    for i, ruta in enumerate(["plan", "semana", "agenda", "horario?id=1", "reloj"]):
        abrir(ruta)
        foto(f"79_claro_{i}")
    abrir("personalizar")
    tocar("Oscuro")
    bajar_hasta("Sólido", arriba=True)
    tocar("Sólido")
    for i, ruta in enumerate(["plan", "semana", "reloj"]):
        abrir(ruta)
        foto(f"79_solido_{i}")
    abrir("personalizar")
    bajar_hasta("Vidrio", arriba=True)
    tocar("Vidrio")
    abrir("recordatorios")
    bajar_hasta("Horarios que te avisan")
    foto("79_recordatorios")


@paso("widgets de la agenda")
def _():
    abrir("widgets")
    elegir_widget("En qué se fue tu tiempo")
    bajar_hasta("Periodo")
    tocar("Mes")
    foto("83_opciones_periodo")
    for nombre in ["Agenda con la hora", "Mañana, tarde y noche", "Hoy, sin hora", "Horario de la semana"]:
        poner_widget(nombre)
    en_inicio("Agenda de hoy")
    foto("83_inicio_agenda")
    en_inicio("Horario de la semana")
    foto("83_inicio_horario")
    en_inicio("Marcar Comprar material").click()
    if not d(description="Desmarcar Comprar material").wait(timeout=8):
        raise AssertionError("el widget no marcó la tarea")
    foto("83_inicio_sin_hora")
    antes = en_inicio("Sumar a Agua")
    antes.click()
    time.sleep(2)
    abrir("tareas")
    revisar("Reabrir Comprar material", 10)


@paso("recordatorio de una tarea")
def _():
    d.press("home")
    poner_hora("1829")
    esperar_aviso("Enviar el reporte")
    d.open_notification()
    time.sleep(1.2)
    foto("70_recordatorio_tarea")
    # Desde Android 16 los avisos de una misma app llegan juntos y hay que abrirlos.
    if not hay("Hecha", 2):
        d(description="Expandir").click()
        time.sleep(1)
        foto("70_recordatorios_juntos")
        if not hay("Hecha", 2):
            d(description="Expandir").click()
            time.sleep(1)
    tocar("Hecha", 4)
    time.sleep(2)
    d.press("back")
    abrir("tareas")
    revisar("Reabrir Enviar el reporte")


@paso("recordatorio de un horario")
def _():
    d.press("home")
    poner_hora("1849")
    esperar_aviso("Taller")
    if "Empieza a las 7:00 pm" not in sh("dumpsys notification --noredact"):
        raise AssertionError("el aviso no dice a qué hora empieza")


@paso("recordatorio de un hábito")
def _():
    d.press("home")
    # El de ejemplo descansa los domingos. El paso de horas por día lo cambió a las 8 los martes.
    poner_hora("0759", dia=2 if sh("date +%u").strip() == "6" else 1)
    esperar_aviso("Ejercicio")
    d.press("home")
    time.sleep(1.5)
    foto("71_inicio_otro_dia")


@paso("fin de la cuenta regresiva")
def _():
    abrir("tiempo?habito=5&modo=1")
    time.sleep(1)
    tocar("Regresiva")
    tocar("Toca para cambiarlo") if nodo("Toca para cambiarlo") else d.click(0.5, 0.35)
    revisar("¿Cuánto tiempo?")
    time.sleep(0.6)
    d.clear_text()
    d.send_keys("1")
    revisar("Son 1 min")
    tocar("Usar")
    tocar("Iniciar")
    time.sleep(2)
    foto("72_regresiva_corre")
    d.press("home")
    for _ in range(20):
        time.sleep(4)
        if "Terminó el tiempo" in sh("dumpsys notification --noredact"):
            return
    raise AssertionError("no avisó al llegar a cero")


@paso("después de reiniciar")
def _():
    sh(f"am force-stop {APP}")
    sh(f"am broadcast -a android.intent.action.BOOT_COMPLETED -p {APP} -f 0x20")
    time.sleep(6)
    alarmas = sh(f"dumpsys alarm | grep {APP}")
    if f"{APP}.AVISO" not in alarmas:
        raise AssertionError("al reiniciar no se programó el siguiente recordatorio\n" + alarmas[:800])


@paso("pantalla chica y letra grande")
def _():
    sh("wm size 720x1280")
    sh("wm density 320")
    sh("settings put system font_scale 1.15")
    time.sleep(3)
    for i, ruta in enumerate(["hoy", "reloj", "plan", "habitos", "detalle/3", "sesiones/3", "cantidad/2", "tiempo?habito=3", "avances", "personalizar", "tarea?id=3", "widgets",
                              "sueno", "corregir/3", "mediciones?habito=3", "registros", "semana", "horario?id=2", "agenda"]):
        abrir(ruta)
        if ruta == "hoy":
            revisar("Tus hábitos", 15)
        foto(f"80_chica_{i + 1:02d}")
        viva()
    abrir("nuevo")
    tocar("Medible")
    foto("80_chica_13")
    bajar_hasta("Cuándo")
    tocar("Cuándo")
    tocar("Hora exacta")
    foto("80_chica_14")
    tocar("Por día")
    foto("80_chica_15")
    tocar("Cada tanto")
    foto("80_chica_16")
    tocar("Misma hora")
    tocar("Dura, 30 min")
    foto("80_chica_17")
    atras()
    sh("wm size reset")
    sh("wm density reset")
    sh("settings put system font_scale 1.0")
    time.sleep(2)


@paso("girar el teléfono")
def _():
    abrir("reloj")
    d.set_orientation("l")
    time.sleep(1.5)
    foto("81_acostado_reloj")
    abrir("hoy")
    foto("82_acostado_hoy")
    d.set_orientation("n")
    time.sleep(1)


@paso("agenda por partes del día")
def _():
    recuperar("orbita-partes.json")
    # A distintas horas, los hábitos sin hora exacta se mueven con la línea.
    for hora in ("0820", "1000", "1400", "1540", "1930"):
        poner_hora(hora, "05")
        cuidar_hora()
        sh(f"am force-stop {APP}")
        abrir("plan")
        revisar("Hoy, sin hora", 10)
        foto(f"91_partes_{hora}")
        if hay("Antes", 2):
            bajar_hasta("Antes")
            tocar("Antes")
            time.sleep(0.8)
            foto(f"91_partes_{hora}_todo")
        d.swipe_ext("up", scale=0.8)
        foto(f"91_partes_{hora}_abajo")
    poner_hora("1400", "05")
    sh(f"am force-stop {APP}")
    abrir("plan")
    # Lo que no tiene hora se queda como se deja.
    tocar("Hoy, sin hora", 10)
    time.sleep(0.6)
    abrir("hoy")
    abrir("plan")
    time.sleep(1)
    if hay("Comprar material", 1):
        raise AssertionError("la tarjeta debía seguir cerrada")
    foto("91_partes_cerrada")
    d.swipe_ext("up", scale=0.5)
    foto("91_partes_cerrada_abajo")
    d.swipe_ext("down", scale=0.9)
    tocar("Hoy, sin hora")
    # Marcar desde el cuadro de la hora, y quitarlo.
    tocar("Marcar Caminar, de este momento", 10)
    revisar("Desmarcar Caminar, de este momento")
    foto("91_partes_marcado")
    tocar("Desmarcar Caminar, de este momento")
    revisar("Marcar Caminar, de este momento")
    for ruta in ("reloj", "hoy"):
        abrir(ruta)
        time.sleep(0.8)
        foto(f"92_lineas_{ruta}")
    abrir("reloj")
    tocar("Una línea")
    time.sleep(0.6)
    foto("92_una_linea_reloj")
    d.swipe_ext("up", scale=0.8)
    foto("92_una_linea_claves")
    abrir("hoy")
    foto("92_una_linea_hoy")
    abrir("reloj")
    tocar("Ver el reloj en 12 horas")
    tocar("Líneas separadas")
    time.sleep(0.6)
    foto("92_lineas_12")
    tocar("Ver el reloj en 24 horas")
    abrir("personalizar")
    tocar("Claro")
    for i, ruta in enumerate(["plan", "reloj", "hoy"]):
        abrir(ruta)
        foto(f"93_claro_{i}")
    abrir("personalizar")
    bajar_hasta("Sólido", arriba=True)
    tocar("Sólido")
    for i, ruta in enumerate(["plan", "reloj"]):
        abrir(ruta)
        foto(f"93_claro_solido_{i}")
    abrir("personalizar")
    tocar("Oscuro")
    for i, ruta in enumerate(["plan", "reloj"]):
        abrir(ruta)
        foto(f"93_solido_{i}")
    abrir("personalizar")
    bajar_hasta("Vidrio", arriba=True)
    tocar("Vidrio")
    # Con letra grande nada se debe encimar.
    sh("settings put system font_scale 1.3")
    time.sleep(3)
    abrir("plan")
    revisar("Hoy, sin hora", 15)
    foto("94_letra_grande")
    d.swipe_ext("up", scale=0.7)
    foto("94_letra_grande_abajo")
    sh("settings put system font_scale 1.0")
    time.sleep(2)
    recuperar()


@paso("tiempo medido en la agenda")
def _():
    """Lo que se midió, en la agenda simple y en la detallada, con pausas, por duración, a medias y mientras corre el cronómetro."""
    with open("app/build/orbita-partes.json") as f:
        r = json.load(f)
    dia = max(x["dia"] for x in r["registros"])
    r["registros"] = [x for x in r["registros"] if x["habitoId"] != 22]
    for h in r["habitos"]:
        if h["id"] == 22:
            h["meta"] = 20.0
    caminar = next(h for h in r["habitos"] if h["id"] == 23)
    r["habitos"] += [dict(caminar, id=26, nombre="Dibujar", icono="lapiz", color=1, meta=30.0, orden=60), dict(caminar, id=27, nombre="Estirarse", icono="flor", color=6, meta=60.0, orden=61, modo="LIBRE")]

    def ms(hora, minuto):
        return (dia * 86400 + (hora + 6) * 3600 + minuto * 60) * 1000

    def anotar(habito, valor, momento, segundos=0, inicio=0, pausas="", tramo=-1):
        r["registros"].append(dict(id=9900 + len(r["registros"]), habitoId=habito, dia=dia, valor=valor, tramo=tramo, necesarios=-1, momento=momento, segundos=segundos, inicio=inicio, pausas=pausas))

    anotar(21, 10.0, ms(10, 20), 600, ms(10, 10))
    anotar(24, 60.0, ms(14, 10), 3600, ms(12, 50), "1800-3000")
    anotar(23, 45.0, ms(15, 0), 2700)
    anotar(26, 30.0, ms(15, 40), 1800)
    anotar(25, 1.0, ms(17, 5), 1800, ms(16, 35), tramo=0)
    anotar(22, 5.0, ms(17, 15))
    anotar(22, 5.0, ms(17, 45))
    r["ajustes"]["agendaSinHoraCerrada"] = True
    with open("app/build/orbita-medido.json", "w") as f:
        json.dump(r, f, ensure_ascii=False)
    recuperar("orbita-medido.json")

    def a_las(hora):
        # Al salir y volver, la app lee la hora nueva.
        poner_hora(hora, "05")
        d.press("home")
        time.sleep(0.6)

    def completo(nombre, *textos):
        cuidar_hora()
        abrir("plan")
        revisar("Hoy, sin hora", 15)
        bajar_hasta("Faltan 10 min")
        foto(f"95_{nombre}")
        bajar_hasta("Antes", arriba=True)
        tocar("Antes")
        time.sleep(0.8)
        for x in textos:
            bajar_hasta(x)
        d.swipe_ext("up", scale=0.3)
        time.sleep(0.5)
        foto(f"95_{nombre}_medio")
        d.swipe_ext("up", scale=0.8)
        time.sleep(0.5)
        foto(f"95_{nombre}_abajo")

    a_las("1810")
    completo("simple", "Repasar")
    if hay("en 1 h 20", 1):
        raise AssertionError("la vista simple no debe decir las pausas")
    abrir("agenda")
    revisar("Una sola tarjeta por hábito, sin pausas", 10)
    foto("95_opcion_no")
    tocar("Mostrar el tiempo medido")
    revisar("Ves tus ratos, sus pausas y lo que llevas")
    time.sleep(0.5)
    foto("95_opcion_si")
    completo("detallada", "en 1 h 20", "Anotado a las 3:00 pm")
    bajar_hasta("12:50 a 2:10 pm", arriba=True)
    tocar("12:50 a 2:10 pm")
    revisar("1 h, más 20 min de pausa", 10)
    foto("95_corregir")
    atras()
    abrir("plan")
    d.swipe_ext("down", scale=0.9)
    tocar("Hoy, sin hora", 10)
    revisar("30 min, anotado a las 3:40 pm")
    tocar("Hoy, sin hora")
    bajar_hasta("Faltan 10 min, de la mañana")

    # El cronómetro crece en la agenda, con su pausa.
    abrir("tiempo?habito=27")
    tocar("Iniciar", 10)
    a_las("1845")
    abrir("plan")
    revisar("Llevas", 10)
    foto("95_cronometro")
    abrir("tiempo?habito=27")
    tocar("Pausar")
    a_las("1905")
    abrir("plan")
    revisar("En pausa", 10)
    foto("95_cronometro_pausa")
    abrir("tiempo?habito=27")
    tocar("Continuar")
    a_las("1910")
    abrir("plan")
    revisar("Llevas", 10)
    bajar_hasta("Desde las 6:")
    foto("95_cronometro_sigue")
    abrir("tiempo?habito=27")
    tocar("Terminar")
    time.sleep(1)
    abrir("plan")
    bajar_hasta("a 7:1")
    foto("95_cronometro_guardado")

    abrir("personalizar")
    tocar("Claro")
    completo("claro", "12:50 a 2:10 pm")
    abrir("agenda")
    foto("95_claro_opcion")
    abrir("personalizar")
    tocar("Oscuro")
    sh("settings put system font_scale 1.3")
    time.sleep(3)
    completo("letra_grande", "12:50 a 2:10 pm")
    abrir("agenda")
    foto("95_letra_grande_opcion")
    sh("settings put system font_scale 1.0")
    time.sleep(2)
    recuperar()


@paso("recorrer todo")
def _():
    # Con los tres botones de Android, que ocupan más lugar que la barra de gestos.
    sh("cmd overlay enable-exclusive --category com.android.internal.systemui.navbar.threebutton")
    time.sleep(4)
    rutas = {
        "hoy": "Tus hábitos", "reloj": "Reloj del día", "plan": "Agenda", "tareas": "Tareas", "habitos": "Hábitos", "avances": "Avances",
        "detalle/3": "Toca un día para corregirlo.", "sesiones/3": "Omitir", "cantidad/2": "de 2.5 L", "tiempo?habito=3": "Cronómetro",
        "tarea?id=1": "Guardar tarea", "personalizar": "Color principal", "calendarios": "Reloj y calendario", "recordatorios": "Recordatorios",
        "respaldo": "Respaldo", "archivados": "Hábitos archivados", "widgets": "Reloj y agenda", "nuevo": "Nuevo hábito",
        "sueno": "Me despierto", "mediciones": "A qué hora lo haces", "registros": "Agregar un registro", "corregir/3": "Guardar",
        "semana": "Semana", "horario": "Sus horas, cada semana", "agenda": "Lo que no tiene hora",
    }
    for i, (ruta, texto) in enumerate(rutas.items()):
        abrir(ruta)
        revisar(texto, 10)
        foto(f"90_todo_{i + 1:02d}")
        viva()


print("\nNotas:", *notas, sep="\n  ")
print(f"\n{len(fallas)} pasos con falla: {', '.join(fallas) or 'ninguno'}")
sys.exit(1 if fallas else 0)
