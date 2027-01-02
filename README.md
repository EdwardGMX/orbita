# Órbita

App para Android que junta tus hábitos, tus eventos, tus tareas y tu tiempo en un reloj del día. Funciona sin cuenta, sin anuncios y sin internet.

**[Descargar la app (APK)](https://github.com/EdwardGMX/orbita/releases/latest/download/orbita.apk)**

| Hoy | Reloj del día | Agenda | Avances | Widgets |
| --- | --- | --- | --- | --- |
| ![Pantalla Hoy](imagenes/hoy.webp) | ![Reloj del día](imagenes/reloj.webp) | ![Agenda del día](imagenes/agenda.webp) | ![Avances](imagenes/avances.webp) | ![Widgets](imagenes/widgets.webp) |

## Instalar

1. Abre el enlace de descarga en tu teléfono (Android 8 o posterior).
2. Abre el archivo `orbita.apk`. Si Android pregunta, permite instalar apps desde tu navegador.
3. Toca **Instalar**. Play Protect puede avisar que no conoce la app, porque no viene de la Play Store. Puedes pedirle que la analice.

Para poner un widget, abre la app y entra a Personalizar, Widgets. También puedes mantener presionada la pantalla de inicio de tu teléfono y buscar Órbita en la lista de widgets.

Para actualizar, descarga el APK nuevo e instálalo encima. Tus datos se conservan.

## Qué hace

- **Hábitos** de sí o no, medibles (km, litros, minutos, páginas, pesos o la unidad que inventes) o para dejar algo. Cada uno con su icono, color, categoría y meta.
- **Horarios** para cada hábito: la misma hora todos los días, horas distintas cada día de la semana, cada cierto tiempo, una parte del día, o libre. Puede tener varias horas al día, con duración en horas y minutos.
- **Reloj del día** en 12 o 24 horas, que se cambia de un toque también en los widgets, con lo que dura cada cosa, cuánto falta para lo siguiente y tus ratos libres. Los hábitos sin hora exacta van en líneas de color, una para cada uno o todos en una. Tus horas de sueño pueden cambiar cada noche o salir de un evento «Dormir» de tu calendario.
- **Horarios fijos** para tus clases, tu trabajo o lo que se repita cada semana, con las mismas horas o distintas cada día, fecha en que terminan y pausa para vacaciones. No se marcan ni cuentan para rachas.
- **Agenda** a escala, con la hora actual en su lugar: cada cosa mide lo que dura y los hábitos de la mañana, la tarde o la noche se acomodan solos en tus ratos libres. Lo que ya pasó se junta en una fila. Lo que mediste va a la hora en que de verdad lo hiciste, en una sola tarjeta por hábito o, si lo prendes en sus opciones, con cada rato y sus pausas. También hay una vista de la semana.
- **Eventos** del calendario del teléfono, incluido Google Calendar. Solo se leen: la app no tiene permiso para crearlos ni cambiarlos.
- **Tareas** en listas, con fecha, hora y duración opcionales.
- **Tiempo** con cronómetro, cuenta regresiva o registro manual. Cualquier día se puede corregir después: cuándo empezó, cuándo terminó o solo el total.
- **Mediciones** de cada hábito a lo largo del tiempo: total, promedio, mejor día, a qué hora lo haces y la lista de todo lo registrado.
- **Avances** por semana, mes y año: rachas, en qué se fue tu tiempo, qué subió y qué bajó, y tu constancia.
- **29 widgets**. Los de hábitos, agenda, tareas y tiempo se usan sin abrir la app.
- **Recordatorios** de hábitos, tareas y horarios, y respaldo en un archivo.
- **Dos estilos**: Sólido, o Vidrio, con capas translúcidas y una luz que sale del sol de tu reloj y cambia con la hora. También hay tema claro y oscuro, colores, letras y formas. El desenfoque de la barra necesita Android 12 o posterior; antes solo es translúcida.

## Permisos

| Permiso | Para qué | ¿Obligatorio? |
| --- | --- | --- |
| Leer el calendario | Mostrar tus eventos en el reloj | No |
| Notificaciones | Recordatorios y fin de la cuenta regresiva | No |
| Alarmas exactas y arranque | Que los recordatorios lleguen a su hora, también después de reiniciar | Android los da al instalar |

La app no pide permiso de internet, así que no puede enviar tus datos a ningún lado. Si usas la copia de seguridad de Android, el sistema puede incluirlos en ella.

## Compilar

Cada cambio en `main` se compila en GitHub Actions y se publica en [Releases](https://github.com/EdwardGMX/orbita/releases). Para hacerlo en tu computadora necesitas JDK 17 y el SDK de Android 35:

```bash
./gradlew testReleaseUnitTest assembleRelease
```

El APK queda en `app/build/outputs/apk/release/`.

### La llave de firma

Android solo instala una actualización si está firmada con la misma llave que la versión anterior. Este repositorio usa una llave de pruebas pública (`firma/pruebas.keystore`) para que cualquiera pueda compilar la app. Para uso personal es suficiente, con una condición: instala solo los APK de la página de Releases de este repositorio, porque alguien más podría firmar otro APK con la misma llave.

Si piensas repartir la app o subirla a Google Play, crea una llave privada y guárdala en los secretos del repositorio: `LLAVE_BASE64` (el archivo en base64), `LLAVE_CLAVE`, `LLAVE_ALIAS` y `LLAVE_ALIAS_CLAVE`. La compilación la usa si existe. Al cambiar de llave hay que desinstalar la versión anterior, así que guarda antes un respaldo desde la app en Personalizar, Respaldo.

## Cómo está hecha

Kotlin y Jetpack Compose, con Room para los datos. Todo el código está en `app/src/main/java/com/edwardgmx/orbita`:

| Carpeta | Contenido |
| --- | --- |
| `datos` | Modelos, base de datos, ajustes y respaldo |
| `dominio` | Reglas de hábitos, rachas, estadísticas y el día. Sin nada de Android, para poder probarlas |
| `reloj` | El dibujo del reloj, compartido por la app y los widgets |
| `ui` | Tema, vidrio y luz, componentes y pantallas |
| `widgets` | Los 29 widgets y su configuración |
| `avisos`, `tiempo`, `calendario` | Recordatorios, cronómetro y lectura del calendario |

Las pruebas de la lógica están en `app/src/test`. En la rama `desarrollo`, cada cambio también recorre la app en Android 9, 14 y 16 simulados con `pruebas/emulador.py`, y guarda las capturas en la página de esa ejecución en Actions.

## Créditos

- Iconos de [Lucide](https://lucide.dev), licencia ISC, y algunos propios.
- Tipografías Outfit, Figtree y Lora, licencia SIL Open Font 1.1.

Los textos de las licencias están en [`licencias`](licencias).
