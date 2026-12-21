# Desarrollo

[← README](../../README.es.md) · [English](../en/development.md) · **Español**

Cómo compilar K'Os desde el código, firmar el APK y ejecutar las pruebas, y cómo está organizado el proyecto.

## Requisitos

Para compilar K'Os necesitas el SDK de Android y un JDK 17. A la aplicación no le hace falta el NDK; solo se
necesita para volver a compilar el [motor](#motor-y-núcleos).

| Herramienta | Versión |
| --- | --- |
| JDK | 17 |
| SDK de Android | Compila con la API 35, apunta a la API 34 y funciona desde la API 26 (Android 8.0) |
| Gradle | 8.10.2, con el *wrapper* que trae el repositorio |
| Android Gradle Plugin | 8.7.3 |
| Kotlin y compilador de Compose | 2.0.21 |

## Compilar

Cada variante genera un APK. Ejecuta la orden desde la raíz del repositorio.

| Variante | Orden | APK, dentro de `app/build/outputs/apk/` | Para qué sirve |
| --- | --- | --- | --- |
| release | `./gradlew assembleRelease` | `release/app-release.apk` | La versión para consolas |
| tv | `./gradlew assembleTv` | `tv/KOs_tv_android.apk` | La versión para tele |
| debug | `./gradlew assembleDebug` | `debug/app-debug.apk` | Desarrollar |
| personal | `./gradlew assemblePersonal` | `personal/KOs_tv_android_personal.apk` | Usar tú la versión de tele con los núcleos no comerciales; no se publica |

Cada una se instala con un nombre de paquete y lleva unos núcleos:

| Variante | Se instala como | Núcleos que lleva |
| --- | --- | --- |
| release | `com.kos.app` | mGBA y FCEUmm |
| tv | `com.kos.app`, con la misma firma que release | mGBA, FCEUmm, Gambatte, PCSX-ReARMed y Beetle PCE Fast |
| debug | `com.kos.app.dev`, junto a la aplicación oficial y firmada con la clave de depuración | Los de tv, más los de `app/cores-personal/` si existe |
| personal | `com.kos.app.dev`, firmada con la clave de depuración | Los mismos que debug |

> [!WARNING]
> Si tienes una carpeta `app/cores-personal/`, los APK debug y personal llevan núcleos con licencia no comercial.
> No los publiques.

## Clave de firma

La clave de firma decide qué instalaciones puede actualizar un APK: Android solo acepta una versión nueva encima de
otra si las dos van firmadas con la misma clave.

Para firmar release y tv con tu propia clave, crea `keystore.properties` en la raíz del proyecto (git lo ignora), o
guarda el archivo donde quieras y apunta a él con la variable `KOS_KEYSTORE_PROPERTIES`. Si están los dos, manda la
variable.

| Clave | Valor |
| --- | --- |
| `storeFile` | Ruta del almacén de claves |
| `storePassword` | Contraseña del almacén |
| `keyAlias` | Nombre de la clave dentro del almacén |
| `keyPassword` | Contraseña de esa clave |

> [!NOTE]
> Sin ese archivo, release y tv se firman con la clave de depuración de tu equipo, así que no se instalan encima de
> una versión oficial.

## Credenciales de ScreenScraper

K'Os se identifica ante ScreenScraper con una ID de programa (`devid` y `devpassword`), distinta de la cuenta de
cada usuario. Se añade al compilar desde un archivo `screenscraper.properties` que queda fuera de git.

Al compilar se usa el primero de estos archivos que exista:

1. El que indique la variable `KOS_SCREENSCRAPER_PROPERTIES`.
2. `screenscraper.properties` en la raíz del proyecto.
3. `~/.kos-signing/screenscraper.properties`.

```properties
devid=...
devpassword=...
```

Sin él, el APK no lleva ninguna ID. Añade esas dos líneas en el aparato, en
`Android/data/com.kos.app/files/screenscraper.properties` (`com.kos.app.dev` en las variantes debug y personal): es
el mismo archivo que guarda la [cuenta](scraper.md#tu-cuenta). Cuando el archivo del aparato trae las dos líneas,
se usan en lugar de las que lleva el APK.

El repositorio no incluye ninguna credencial.

## Pruebas

Las pruebas son unitarias: se ejecutan en tu ordenador y no necesitan ni aparato ni emulador.

```bash
./gradlew testDebugUnitTest
```

Están en `app/src/test/`. Con `./gradlew test` se ejecutan para todas las variantes.

## Cómo está montada la app

K'Os está escrita en Kotlin con Jetpack Compose. Además de la pantalla principal, tiene actividades aparte para el
emulador integrado, la segunda pantalla y el menú sobre un juego.

| Componente | Qué hace |
| --- | --- |
| `MainActivity` | La pantalla principal: sistemas, juegos, ajustes y manejo con mando. Es también la entrada de la pantalla de inicio de la tele |
| `EmuActivity` | El emulador integrado y su menú en el juego, en un proceso propio (`:game`) que se cierra del todo al salir |
| `SecondActivity` | La ventana de la segunda pantalla: escaparate o lista |
| `MenuActivity` | El [menú en el juego](playing.md#menú-en-el-juego) sobre un emulador externo |
| `NudgeActivity` | Una pantalla negra de medio segundo que despierta a WatermelonDS cuando cambia de juego |
| `GameKeys` | Servicio de accesibilidad que ve **SELECT + START** con un juego delante |

`GameKeys` es el único servicio, y es opcional: solo funciona si
[activas el menú en el juego](playing.md#cómo-activar-el-menú). No hay ningún otro en segundo plano: el servidor
del panel web corre en hilos del proceso principal y solo mientras su pantalla está abierta.

## Mapa del código

Todo el código está en `app/src/main/java/com/kos/app/`, en un solo paquete; aquí va repartido por áreas.

### Interfaz

Pantallas, dibujo, animaciones y traducciones.

| Archivo | Contenido |
| --- | --- |
| `MainActivity.kt` | Actividad principal, estado de la interfaz y manejo con mando |
| `Ui.kt` | Pantallas, temas, carrusel y cuadrícula, lista de juegos y leyenda de botones |
| `Settings.kt` | Panel de ajustes: secciones, opciones y sus valores |
| `Tokens.kt` | Escala de textos, radios, espacios y márgenes, y el mínimo y el margen seguro de la tele |
| `Effects.kt` | Niveles visuales y efectos que lleva cada uno |
| `ListPanels.kt` | «Más» de la ficha, filtros, letra del salto, y toque y lectura en voz alta de filas y tarjetas |
| `Dual.kt` | Segunda pantalla, escaparate, vídeos, visor y pantalla en negro al descargar |
| `Media.kt` | Cartuchos y discos dibujados por código, colores y acabados de carcasa |
| `Carton.kt` | Cajas de cartón de los juegos en 3D |
| `Insert.kt` | Animación al abrir un juego: el cartucho o disco entrando en la ranura |
| `CartSounds.kt` | Chasquidos sintetizados al meter y sacar el cartucho |
| `Curtain.kt` | Telón: la animación que se queda encima mientras carga el emulador |
| `Intro.kt` | Animación de entrada |
| `Status.kt` | Barra de estado |
| `PaintPanel.kt` | Editor del fondo personalizado y degradado de cuatro esquinas |
| `Pop.kt` | Colores del tema Pop y de las baldosas de color |
| `Fonts.kt` | Tipografías |
| `Strings.kt` | Traducciones de la interfaz (español, inglés, francés, alemán, italiano y portugués) |
| `Licenses.kt` | Lista de licencias y su pantalla |

### Biblioteca y contenido

Lo que K'Os lee del aparato y lo que guarda sobre tus juegos.

| Archivo | Contenido |
| --- | --- |
| `Library.kt` | Sistemas admitidos, sus emuladores y lectura de la biblioteca |
| `LibraryCache.kt` | Copia de la última búsqueda, para arrancar al momento |
| `GameInfo.kt` | Ficha del juego, a partir del `gamelist.xml` de ES-DE |
| `Filters.kt` | Filtros, saltos, juego al azar y juegos ocultos, sin interfaz |
| `PlayTime.kt` | Tiempo jugado a cada juego |
| `Shelves.kt` | Favoritos, colecciones, sistemas de apps, lista de recientes, selectores y teclado en pantalla |
| `Recent.kt` | Pantalla de juegos recientes, con la foto de donde los dejaste |
| `Music.kt` | Reproductor de música |
| `CartLabels.kt` | Etiquetas de cartucho y logos de título descargados |
| `RomHash.kt` | CRC32 de las ROM de cartucho |
| `LabelMatch.kt` | Emparejado por nombre con las listas No-Intro |

### Emulación

Cómo se abren los juegos, dentro de K'Os o en otra aplicación, y lo que se configura alrededor.

| Archivo | Contenido |
| --- | --- |
| `EmuActivity.kt` | Emulador integrado (LibretroDroid) con su menú en el juego, ranuras, filtros y opciones del núcleo |
| `EmuSaves.kt`, `EmuPad.kt`, `EmuPerf.kt`, `EmuScreen.kt`, `EmuPanel.kt` | Partes del emulador integrado: guardados y seguir donde se dejó, mando, rendimiento, Hz de la pantalla y menú |
| `Perf.kt`, `GameFocus.kt` | Modo rendimiento y apps de fondo que cierra en la tele |
| `CoreStore.kt` | Núcleos opcionales: descarga, comprobación SHA-256 y borrado |
| `RomArchive.kt` | Descompresión de juegos `.zip` y `.7z` para los núcleos integrados |
| `Launcher.kt` | Apertura de juegos en emuladores externos |
| `Recipes.kt` | Tus propios emuladores: `emulators.json` y órdenes de otros lanzadores |
| `Looks.kt` | Filtros, marcos y encuadre para RetroArch |
| `CoreLanguage.kt` | Idioma de la consola en los núcleos de RetroArch que vienen fijos en inglés |
| `GameMenu.kt` | Menú en el juego sobre emuladores externos y servicio que ve **SELECT + START**. El emulador integrado tiene su propio menú |

### Servicios en línea

Lo que pasa por la red: imágenes de juegos y sistemas, listas y actualizaciones.

| Archivo | Contenido |
| --- | --- |
| `Scrape.kt` | Descarga desde ScreenScraper de las imágenes y los vídeos de los juegos, y sus ajustes |
| `ScreenScraper.kt` | Cuenta y API de ScreenScraper |
| `Scraper.kt` | Logos de título de libretro-thumbnails y carpeta propia de carátulas |
| `NoIntroDat.kt` | Listas No-Intro de libretro-database |
| `Logos.kt` | Imágenes de las tarjetas de sistema, cajas y logos con nombre, de los temas y del arte realista |
| `Update.kt` | Búsqueda, descarga e instalación de actualizaciones |

### Android TV y panel web

El panel web y la copia de tus ajustes. Lo que es propio de las teles no tiene un archivo aparte: está repartido por
los demás.

| Archivo | Contenido |
| --- | --- |
| `WebPanel.kt` | Acciones del panel web: subir juegos, BIOS y APK, desinstalar aplicaciones y copia de ajustes |
| `WebServer.kt` | Servidor HTTP mínimo, PIN, sesión y saneado de nombres |
| `WebPanelUi.kt` | Pantalla del panel web en el aparato |
| `WebQr.kt` | Código QR del panel |
| `SettingsBackup.kt` | Exportar e importar los ajustes entre aparatos |

## Motor y núcleos

Los núcleos integrados funcionan sobre [LibretroDroid](https://github.com/Swordfish90/LibretroDroid) 0.14.0
(GPL-3.0), que K'Os lleva modificado. La biblioteca ya compilada está en `app/libs/`, así que al compilar la
aplicación no se vuelve a generar.

Qué cambia:

- Solo acepta contextos OpenGL ES: si un núcleo pide OpenGL de escritorio o Vulkan, recurre a GLES.
- Suma tres filtros CRT de una pasada, zFast CRT, CRT-Pi y CRT EasyMode, cuyas líneas de barrido no se apagan con juegos de alta resolución.
- Lee las opciones de cada núcleo con sus categorías, en el orden en que las declara.
- Corrige la imagen de los núcleos que dibujan con la GPU.
- Se compila solo para `armeabi-v7a` y `arm64-v8a`.

El parche y los pasos para volver a compilar la biblioteca, que sí necesitan el NDK y CMake, están en
[`engine/README.md`](../../engine/README.md).

Los núcleos no se compilan aquí: se toman ya compilados de
[LemuroidCores](https://github.com/Swordfish90/LemuroidCores) 1.17.0. mGBA y FCEUmm están en
`app/src/main/jniLibs/`, y los tres que añade la versión de tele, en `app/cores-tv/`.

Snes9x, Genesis Plus GX y FinalBurn Neo tienen licencia no comercial y nunca se publican dentro de un APK. Cada
usuario puede [descargarlos desde la aplicación](emulators.md#núcleos-opcionales). Las copias locales van en
`app/cores-personal/`, que git ignora.

Las imágenes del estilo Realista son propias de K'Os y están en [`art/real/`](../../art/real/), con las cajas de
las portátiles en `box/` y los logos con nombre de Favoritos y Música en `name/`. No van dentro del APK: la
aplicación las baja de la rama principal del repositorio cuando las necesita.

Cada componente conserva su licencia. La lista está en los
[créditos del README](../../README.es.md#créditos-y-contenido-de-terceros) y, en la aplicación, en
**Ajustes › K'Os › Licencias**.
