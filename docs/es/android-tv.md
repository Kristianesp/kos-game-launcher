# Android TV

[← README](../../README.es.md) · [English](../en/android-tv.md) · **Español**

`KOs_tv_android.apk` es K'Os para teles y cajas con Android TV o Google TV. Esta guía explica qué incluye, cómo se
instala, cómo se maneja con el mando a distancia y qué hace el panel web.

## Qué incluye la versión para tele

La versión para tele es el mismo K'Os con más núcleos de emulación dentro, para que en una tele sin nada más
instalado ya se pueda jugar.

> [!NOTE]
> Es una versión preliminar: de momento solo se ha probado en una tele (una TCL con Google TV, Android 14, de 32
> bits) y con su mando.

- **Pantalla de inicio.** K'Os aparece en la de la tele con su propio icono y su banner, y funciona en teles de 32 y de 64 bits.
- **Más núcleos dentro.** Además de mGBA y FCEUmm, lleva Gambatte, PCSX-ReARMed y Beetle PCE Fast, así que los juegos de Game Boy, Game Boy Color, Game Boy Advance, NES, PlayStation y PC Engine funcionan sin ningún otro emulador: consulta [núcleos integrados](emulators.md#núcleos-integrados).
- **Núcleos opcionales.** Super Nintendo, Mega Drive, Master System, Game Gear, Neo Geo y las recreativas (también CPS) pueden usar [núcleos que descargas](emulators.md#núcleos-opcionales). Los demás sistemas siguen necesitando su emulador, como en una consola.
- **Más ligero en la tele.** El [nivel visual](appearance.md#efectos) automático elige Equilibrado o Rápido según la memoria de la tele. Además guarda menos imágenes en memoria y las libera mientras hay un juego abierto.
- **Modo rendimiento encendido.** En Automático, al abrir un juego hace [lo mismo que en una consola](playing.md#modo-rendimiento) y además cierra las apps de fondo que no estés usando.
- **Textos y márgenes de tele.** Los textos de K'Os no bajan de 14 puntos y quedan fuera del 5 % que algunas teles recortan por cada lado; las tarjetas sí llegan a los bordes. El menú de los núcleos integrados lleva sus propias medidas.
- **Vídeos de los juegos apagados.** Vienen desactivados (**Ajustes › Juegos**). Si los activas, cada uno se reproduce una vez y después vuelve la carátula.

El motor integrado (mGBA y FCEUmm), su menú en el juego, los juegos comprimidos, los núcleos opcionales y el panel
web van también en el APK de las consolas. Los ajustes propios de la tele no cambian nada en una consola.

## Instalar y actualizar

La versión para tele es un APK aparte, `KOs_tv_android.apk`, que se publica en las
[releases](https://github.com/Kristianesp/kos-game-launcher/releases) marcadas como Android TV. Descárgalo,
instálalo en la tele y sigue los mismos primeros pasos que en una consola:
[instalación](../../README.es.md#instalación).

K'Os solo se actualiza por su cuenta desde una release que incluya `KOs_tv_android.apk`. Cuando una release no lo
trae, instala la versión nueva a mano.

El APK es para aparatos ARM, de 32 o de 64 bits: no hay versión x86.

## Mando a distancia

Con el mando de la tele basta para manejar K'Os, y mientras lo usas la leyenda de botones muestra sus teclas.

| Tecla | En K'Os | En juegos con núcleo integrado |
| --- | --- | --- |
| Flechas | Moverse | Cruceta |
| **OK** | Como **A** | **A** |
| **OK** mantenido | Como **Y**: las opciones de un sistema o, en la lista de juegos, la vista siguiente. Dentro de un panel, como un **OK** normal | **A** mantenido |
| **ATRÁS** | Como **B**; en la lista de sistemas, lo que haga Android | Abre el menú en el juego |
| **↓** en la lista de juegos (**→** en la vista en columna) | La ficha del juego, con **Más**; en un sistema de apps, **Más** directamente | Cruceta |
| **MENÚ** | Los ajustes, como **START** | **START** |
| **Reproducir/Pausa** | — | **START** |

Muchos mandos no tienen **MENÚ**. En una tele también abren los ajustes las teclas **Ajustes**, **Información**,
**Guía**, **Marcador**, la roja y la del menú de contenidos. Además, puedes mantener pulsado **OK** sobre un
sistema y volver con **ATRÁS** a las demás secciones, o pulsar **OK** cuando la biblioteca está vacía.

En los juegos, el mando de la tele es el jugador 1, y las teclas de volumen siguen siendo de Android.

También vale un mando de juego. El menú en el juego y cómo jugar con varios mandos se explican en
[con un núcleo integrado](playing.md#con-un-núcleo-integrado).

## Panel web

El panel web sirve para gestionar los juegos, las BIOS y las apps del aparato desde el navegador de un ordenador o
un móvil de la misma red. Está en los dos APK, y su página sale en el idioma de K'Os.

1. Con el aparato conectado por wifi o por cable, abre **Ajustes › K'Os › Panel web**. Verás una dirección, un PIN y un código QR.
2. En el ordenador o el móvil, escanea el código QR, que inicia la sesión por sí solo, o escribe la dirección en el navegador y después el PIN.
3. Al terminar, cierra el panel con **B**, o con **ATRÁS** en el mando de la tele.

| Pestaña | Qué puedes hacer |
| --- | --- |
| Sistemas | Subir juegos a cada sistema y borrarlos |
| BIOS | Subir y borrar archivos de BIOS |
| Instalar una app | Enviar un APK, ver las apps instaladas con su versión y su tamaño y desinstalar las que no venían con el aparato |
| Ajustes | Exportar e importar [los ajustes de K'Os](#llevar-tus-ajustes-a-otro-aparato) |

La página muestra también el espacio libre en la memoria interna y en la tarjeta SD. Las instalaciones y
desinstalaciones se confirman en el propio aparato: con el mando de la tele, **OK** instala y **ATRÁS** rechaza.

El panel tiene estos límites:

- No se sobrescribe nada: un archivo que ya existe se queda como está.
- Los juegos van a la carpeta de uno de los sistemas de K'Os, que se crea si no existe. Las BIOS van sueltas a `RetroArch/system`, en la memoria interna.
- Un APK puede ocupar hasta 4 GB, tiene que estar hecho para el procesador del aparato y necesita el doble de su tamaño en espacio libre.

> [!WARNING]
> El panel usa HTTP, sin cifrar: úsalo solo en tu propia red y ciérralo al terminar.

El acceso está protegido así:

- El PIN tiene seis cifras y cambia cada vez que se abre el panel, y solo hay una sesión abierta a la vez.
- Tras cinco PIN erróneos se genera uno nuevo y hay que esperar cinco segundos. La sesión caduca a los 30 minutos sin uso.
- El panel se cierra al salir de su pantalla, cuando otra app tapa K'Os o cuando se apaga la pantalla. Mientras está delante el instalador del sistema abierto desde el panel, sigue abierto hasta tres minutos.

Con el panel abierto, la pantalla no se apaga sola.

### Llevar tus ajustes a otro aparato

La pestaña **Ajustes** guarda el aspecto y las opciones de K'Os en un archivo, `kos-settings.json`, que puedes
cargar en otro aparato.

1. En el panel del primer aparato, elige **Exportar ajustes**.
2. En el del segundo, elige **Importar ajustes** y selecciona ese archivo. Los ajustes se aplican al cerrar el panel en ese aparato.

El archivo lleva el tema, los colores, la tipografía, el idioma, las vistas, los tamaños, el orden, el ecualizador,
los interruptores, lo elegido en el scraper, los sistemas ocultos y, de cada sistema, el filtro, el encuadre, el
relleno y la posición de la etiqueta y el modelo de consola.

Se quedan fuera los favoritos, las colecciones, el historial de partidas, el emulador elegido para cada sistema,
los cartuchos a tu medida, la imagen de cartucho o disco elegida para cada sistema, el modo de dos pantallas, la
pantalla en la que se abre cada juego y el filtro y las opciones de los núcleos integrados. No contiene PIN,
contraseñas, cuentas ni rutas.

Al importar solo se sustituyen los ajustes que trae el archivo, y se rechaza el archivo entero si alguno de sus
valores no es válido.

## PlayStation

El APK de tele puede jugar a PlayStation con su núcleo integrado, PCSX-ReARMed, sin instalar ningún emulador.

- **Más resolución.** En el menú en el juego, **Opciones del núcleo › GPU Plugin › Enhanced Resolution** dobla la resolución de los juegos 3D; en la tele de pruebas mantiene los 60 fps.
- **Vulkan.** Para escalar con Vulkan, K'Os reconoce también el RetroArch de 32 bits (`com.retroarch.ra32`), el que se instala en las teles de 32 bits, y ofrece sus núcleos en **Emulador**.
- **BIOS.** PlayStation va mejor con una en `RetroArch/system`, que puedes subir desde el panel web: consulta [partidas, estados y BIOS](emulators.md#partidas-estados-y-bios).

## Conviene saber

Estas son cosas que hay que tener en cuenta en una tele.

- **Teles de 32 bits.** Un APK hecho solo para 64 bits no se instala en ellas; el panel web lo avisa al subirlo.
- **Apps en segundo plano.** Hasta Android 13, K'Os cierra las que han quedado en segundo plano, no solo los emuladores, cada vez que lo abres. Desde Android 14 no puede cerrar otras apps; lo hace el sistema por su cuenta.
- **Juegos comprimidos.** Los juegos en `.zip` o `.7z` se abren también con los núcleos integrados, con los límites que se explican en [juegos comprimidos](emulators.md#juegos-comprimidos).
