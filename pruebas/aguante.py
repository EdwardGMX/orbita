"""Usa la app como lo haría una persona, en un Android simulado, y guarda capturas de cada pantalla."""
import glob
import html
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



# Temporal: abre, cierra y recorre la agenda muchas veces mientras se vigila la memoria del simulador.
APK = sys.argv[3]
adb("uninstall", APP)
print("instalar:", adb("install", APK)[-60:], flush=True)
SIN = os.environ.get("SIN", "nada")
sh(f"setprop debug.orbita.sin {SIN}")
print("sin:", sh("getprop debug.orbita.sin"), flush=True)
abrir()
tocar("Empezar", 20)
tocar("Continuar")
tocar("Empezar sin hábitos")
try:
    recuperar("orbita-partes.json")
except Exception as e:
    print("respaldo por partes no sirvió:", str(e)[:100], flush=True)
    recuperar()


def memoria():
    m = sh(f"dumpsys meminfo {APP}")
    def g(x):
        r = re.search(x + r":?\s+(\d+)", m)
        return int(r[1]) // 1024 if r else -1
    q = subprocess.run("ps -eo rss,comm | grep -i qemu | sort -n | tail -1; free -m | awk '/Mem/{print $3, $7}'", shell=True, capture_output=True, text=True).stdout.split()
    f = re.findall(r"(Janky frames|Total frames rendered|90th percentile|99th percentile): ([^\n]+)", sh(f"dumpsys gfxinfo {APP}"))
    return f"app total {g('TOTAL PSS')} graficos {g('Graphics')} MB, simulador {int(q[0]) // 1024 if q else 0} MB, equipo usado/libre {q[2:]}, {f}"


print("inicio:", memoria(), flush=True)
inicio = time.time()
n = 0
while time.time() - inicio < 1300:
    n += 1
    for hora in ("0820", "1400", "1930"):
        sh(f"date 0105{hora}2027.00")
        abrir("hoy")
        abrir("plan")
        d.swipe_ext("up", scale=0.5)
        for _ in range(4):
            x = d(descriptionContains="Antes") if d(descriptionContains="Antes").exists else d(text="Antes")
            if not x.exists:
                x = d(text="Ocultar lo que ya pasó")
            if x.exists:
                x.click()
                time.sleep(0.5)
        for _ in range(3):
            d.swipe_ext("up", scale=0.8)
        d.screenshot("capturas/ultima.png")
        d.dump_hierarchy()
        for _ in range(4):
            d.swipe_ext("down", scale=0.9)
    if True:
        print(f"vuelta {n}, {time.time() - inicio:.0f} s:", memoria(), flush=True)
print(f"AGUANTO {n} vueltas:", memoria(), flush=True)
