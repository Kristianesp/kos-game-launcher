# Carátulas y ScreenScraper

[← README](../../README.es.md) · [English](../en/scraper.md) · **Español**

K'Os descarga de [ScreenScraper](https://www.screenscraper.fr), con tu propia cuenta, las carátulas y demás imágenes
y vídeos que les falten a tus juegos. Esta guía explica la cuenta, qué se descarga y cuándo, y las etiquetas reales
de los cartuchos.

## Tu cuenta

La cuenta de ScreenScraper es el usuario y la contraseña con los que K'Os pide al servicio lo que les falta a tus
juegos. Se pone en **Ajustes › Descargas › Cuenta de ScreenScraper**, escribiendo los dos con el teclado de K'Os:
**Y** pasa de minúsculas a mayúsculas y símbolos, y **SELECT** muestra la contraseña.

K'Os comprueba la cuenta con ScreenScraper y no guarda un usuario o una contraseña incorrectos. Si no puede
comprobarla, por ejemplo por falta de conexión, la guarda y te avisa. Para quitar la cuenta, deja el usuario vacío.

<p align="center"><img src="../ajustes-scraper-3.png" width="620" alt="Sección Descargas de los ajustes: la cuenta de ScreenScraper, cuándo descargar, la región preferida, una casilla por cada tipo de contenido y el botón Descargar todas"></p>

La cuenta se queda solo en el dispositivo, en `Android/data/com.kos.app/files/screenscraper.properties`, y solo se
envía a ScreenScraper, por HTTPS. También puedes escribir el archivo a mano:

```
ssid=...
sspassword=...
```

> [!NOTE]
> El archivo no va cifrado: la contraseña se puede leer en él tal cual.

Si compilas K'Os sin su ID de programa, añádela también a este archivo: consulta
[credenciales de ScreenScraper](development.md#credenciales-de-screenscraper).

## Qué descarga

Cada tipo de contenido tiene su interruptor en **Ajustes › Descargas › Qué descargar**. Todo, menos las etiquetas y
los logos que salen de libretro, va a las carpetas de ES-DE, dentro de `ES-DE/downloaded_media/<sistema>/`, así que
ES-DE también lo ve. Se escribe en el almacenamiento que ya tenga una carpeta `ES-DE` o, si ninguno la tiene, en la
memoria interna.

| Tipo | Por defecto | Dónde se guarda |
| --- | --- | --- |
| **Carátulas** | Activado | `covers` |
| **Cajas 3D** | Activado | `3dboxes` |
| **Cartucho o disco** | Activado | `physicalmedia` |
| **Etiquetas** | Activado | La carpeta propia de K'Os ([etiquetas reales](#etiquetas-reales-de-cartucho)) |
| **Logos** | Activado | `marquees`; los de libretro, en la carpeta propia de K'Os |
| **Capturas** | Desactivado | `screenshots` |
| **Títulos** | Desactivado | `titlescreens` |
| **Fondos** | Desactivado | `fanart` |
| **Vídeos** | Desactivado | `videos` |

Cada archivo lleva el nombre del archivo del juego, sin la extensión. Una imagen puede ocupar hasta 8 MB y un vídeo
hasta 40 MB, así que los vídeos ocupan mucho espacio. Cómo se ven las imágenes se explica en
[imágenes](library.md#imágenes).

Tus archivos nunca se sustituyen: las carátulas, las cajas 3D y todo lo demás se quedan como están. Lo único que se
cambia es una etiqueta que haya descargado el propio K'Os, cuando buscas ese juego a mano.

En los sistemas Arcade, CPS, Naomi y Naomi 2 no se descarga nada de **Cartucho o disco** ni de **Etiquetas**:
consulta [placas recreativas](library.md#placas-recreativas).

## Cuándo busca

Una búsqueda recorre tus juegos y descarga lo que le falta a cada uno. Puede empezar sola o con un botón: las dos
primeras filas de la tabla son los valores de **Ajustes › Descargas › Cuándo descargar**. **Descargar todas** está en la
misma sección, y **Descargar carátulas**, en las opciones de cada sistema (**Y**).

| Ajuste | Qué hace |
| --- | --- |
| Al abrir, con wifi | Es el valor por defecto. K'Os busca por su cuenta al abrirlo y al volver a él, únicamente con redes sin límite de datos y nunca con datos móviles. |
| Solo con el botón | No se busca nada hasta que lo pidas. |
| **Descargar carátulas** | Busca en ese sistema, con cualquier red, incluidos los datos móviles. |
| **Descargar todas** | Busca en todos los sistemas, con cualquier red, incluidos los datos móviles. |

La búsqueda empieza por el sistema que estás viendo (**Descargar carátulas**, por el que se ajusta), desde el juego
elegido hacia fuera; la automática y **Descargar todas** siguen después con los demás sistemas. Mientras tanto, los dos botones muestran por dónde va.

Solo funciona con K'Os delante: se para al abrir un juego y no deja nada en marcha. Al volver a K'Os no empieza otra
búsqueda automática hasta que pasen 30 minutos.

Sin cuenta, la búsqueda sigue descargando de libretro los logos de título y sacando las etiquetas de PICO-8 de los
propios juegos. Para todo lo demás hace falta tu cuenta.

## Un solo juego

Puedes buscar un juego concreto, por ejemplo uno cuya carátula no ha aparecido. Hace falta tu cuenta y sirve
cualquier red.

1. En la lista de juegos, mantén pulsado **X** sobre el juego.
2. Si ScreenScraper no lo encuentra, escribe su título con el teclado de K'Os.
3. Elige el correcto entre los resultados.

K'Os recuerda tu elección para las siguientes búsquedas de ese juego.

## Región preferida

La región preferida decide qué imagen recibes cuando un juego las tiene de varias regiones. Se elige en
**Ajustes › Descargas › Región preferida**: Automático (por defecto), Europa, EE. UU., Japón o España.

Con Automático se toma la imagen propia de ScreenScraper y, si no la hay, la de España, Europa, World, EE. UU. o
Japón, por este orden; la región que figure en el nombre de tu archivo no cuenta. Con cualquier otro valor, esa
región va primero y las demás siguen en el mismo orden.

## Pantalla en negro al descargar

Una búsqueda puede durar mucho, así que K'Os puede dejar las pantallas en negro mientras tanto, para cuidar una
OLED, sin que la consola se duerma. La espera se elige en **Ajustes › Descargas › Pantalla en negro ›
Al descargar**: Nunca, a los 10, 20 o 30 segundos, o a los 1, 2 o 5 minutos. Por defecto son 20 segundos.

Si no tocas nada en ese tiempo, las pantallas se atenúan y después pasan a negro (apagadas, en una OLED), con solo
un contador de progreso muy tenue. El primer botón que pulses solo las despierta.

La descarga mantiene la consola despierta, salvo con menos del 15 % de batería y sin enchufar.

**Activar ahora**, en el mismo grupo, pone las pantallas en negro al momento, haya o no una descarga.

## Etiquetas reales de cartucho

Una etiqueta real es el escaneo de la pegatina del cartucho original. Con tu cuenta y **Etiquetas** activado, K'Os
la descarga de ScreenScraper (`support-texture`) y la pone en el cartucho dibujado en lugar de la carátula.

ScreenScraper reconoce cada juego por su CRC32 (ROM de cartucho de hasta 64 MB, sueltas o en zip), su nombre de
archivo y su tamaño, así que normalmente también encuentra los archivos renombrados.

libretro no tiene escaneos de etiquetas. De él salen las
[listas No-Intro](https://github.com/libretro/libretro-database) con los nombres de los juegos y los logos para la
franja del título de algunos cartuchos (Master System y otros), que se usan cuando ES-DE no tiene marquesina.

Las listas dan el nombre con el que se pide cada logo: el juego se identifica por CRC32 o, si no, por nombre (mismo
título, la región de tu archivo o, en su defecto, USA, World, Europe o Japan, y la última revisión). Ante la duda,
no se toma ningún logo.

- **Master System.** La etiqueta real es la tira de arriba, como en el original: va en la franja roja y la ventana grande queda apagada. Cualquier otra imagen elegida para el sistema o el juego va en la ventana, como siempre.
- **PICO-8.** Las etiquetas se recortan del propio archivo `.p8.png`, sin red ni cuenta.
- **Juegos con foto.** Con la opción de imagen por defecto, un juego que tenga en `physicalmedia` una foto de su cartucho, tuya o descargada por K'Os, se muestra con la foto.

Tus etiquetas propias y la imagen que elijas para un sistema van por delante de la etiqueta descargada. Para dejar
las carátulas en un sistema, elige Carátula en **Ajustes › Juegos › Cartucho o disco › Imagen de la etiqueta**: consulta
[la imagen de la etiqueta](library.md#la-imagen-de-la-etiqueta).

Las etiquetas se guardan en `Android/data/com.kos.app/files/cartlabels/`, y los logos de libretro en `cartlogos/`,
justo al lado.

## Límites

Estos límites evitan que una búsqueda pida a ScreenScraper más de lo necesario.

- **Juegos que no aparecen.** Durante dos semanas, la búsqueda automática no vuelve a preguntar por un juego que no pudo completar, salvo que cambie el archivo, añadas una cuenta o actives más tipos de contenido. **Descargar carátulas**, **Descargar todas** y mantener pulsado **X** vuelven a preguntar al momento.
- **De una en una.** Las consultas a ScreenScraper se hacen una detrás de otra, nunca varias a la vez.
- **Cuota.** Cuando ScreenScraper indica que se ha alcanzado la cuota, o rechaza la cuenta, K'Os deja de consultarlo en lo que queda de búsqueda.
