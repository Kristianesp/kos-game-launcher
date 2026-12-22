<div align="center">

<img src="docs/icon-2.png" width="112" alt="Icono de K'Os">

# K'Os Game Launcher

**Tu colección de juegos retro, con sus carátulas, en una aplicación ligera pensada para jugar con mando.**

[![Última versión](https://img.shields.io/github/v/release/Kristianesp/kos-game-launcher?display_name=release&label=release&color=2F7BEA)](https://github.com/Kristianesp/kos-game-launcher/releases/latest)
[![Android 8.0 o posterior](https://img.shields.io/badge/Android-8.0%2B-3DDC84?logo=android&logoColor=white)](#requisitos)
[![Kotlin y Jetpack Compose](https://img.shields.io/badge/Kotlin-Jetpack_Compose-7F52FF?logo=kotlin&logoColor=white)](docs/es/development.md)
[![Licencia: GPL-3.0](https://img.shields.io/badge/license-GPL--3.0-D9A91A)](LICENSE)

[English](README.md) · **Español**

[Características](#características) · [Capturas](#capturas) · [Primeros pasos](#primeros-pasos) · [Sistemas](#sistemas-admitidos) · [Controles](#controles) · [Android TV](#android-tv) · [Documentación](#documentación) · [Privacidad](#privacidad) · [Créditos](#créditos-y-contenido-de-terceros)

<p><img src="docs/sistemas-11.png" width="620" alt="Selector de sistemas con la Game Boy Color en el centro, su logo arriba y la leyenda de botones debajo"></p>

</div>

K'Os es una aplicación Android para colecciones de juegos retro, pensada para consolas portátiles y, en versión
preliminar, para Android TV. Ordena tus juegos por sistema, descarga las carátulas e imágenes que te falten y abre
cada juego en el emulador que toque. No es un lanzador de inicio: se instala y se abre como cualquier otra aplicación.

## Características

**Tu colección**

- **Nada que configurar.** Lee las carpetas `Roms/<sistema>` de la tarjeta SD y de la memoria interna, y las imágenes que ya tengas de ES-DE.
- **Descarga lo que falta.** Carátulas, cajas 3D, etiquetas de cartucho, logos y, si quieres, vídeos, desde ScreenScraper con tu propia cuenta.
- **Cartuchos, discos y cajas.** Cada sistema tiene los suyos, dibujados a partir de los reales, con la carátula del juego o su etiqueta auténtica.
- **Tres vistas y diez tipos de imagen**, que se cambian al vuelo desde la lista de juegos.
- **Todo a mano.** Favoritos, colecciones, juegos recientes, búsqueda por nombre y una ficha con los datos de cada juego.
- **Reproductor de música** con ecualizador, para las canciones de tu carpeta `Music`.

**A la hora de jugar**

- **Tus emuladores.** Cada uno de los 32 sistemas empieza con uno adecuado, y puedes cambiarlo por otro o por cualquier aplicación que tengas instalada.
- **Núcleos integrados** para Game Boy, Game Boy Color, Game Boy Advance y NES, para jugar sin instalar ningún emulador. Se pueden descargar más.
- **Un menú encima del juego.** SELECT + START para reiniciar o salir y, en RetroArch, para guardar, cargar, acelerar o cambiar la imagen.
- **Sigue donde lo dejaste.** Al salir de un juego de RetroArch se guarda el punto exacto, y al abrirlo otra vez vuelves a él.
- **Diez filtros de pantalla**, de tubo CRT, LCD y otros, los mismos en RetroArch y en los núcleos integrados. Eliges uno para cada sistema y sigue puesto si cambias de emulador. En RetroArch, además, encuadre píxel perfecto y marcos.

**Tu dispositivo**

- **Cualquier pantalla**, desde casi cuadrada hasta 16:9, y las dos de una consola de doble pantalla.
- **A tu gusto.** Cuatro temas, doce fondos o uno que mezcles tú, diez tipografías y seis estilos de tarjeta de sistema.
- **Ajustes fáciles de encontrar.** Cada opción está en un solo sitio, con una muestra al lado de lo que cambia, y el panel se abre por lo que tienes delante: la consola o sus juegos.
- **Pensada para el mando.** Todo funciona sin tocar la pantalla, en español, inglés, francés, alemán, italiano y portugués.
- **Ligera.** Menús a 60 fps y unos 60 MB de memoria en una Retroid Pocket Classic.
- **Se actualiza sola** con las versiones publicadas en este repositorio, y siempre pregunta antes.

## Capturas

<table>
  <tr>
    <th width="56%">Retroid Pocket Classic</th>
    <th width="44%">AYN Thor (dos pantallas)</th>
  </tr>
  <tr>
    <td><img src="docs/teaser-retroid.webp" width="100%" alt="Animación de K'Os en la Retroid Pocket Classic: sistemas, lista de juegos y sus vistas"></td>
    <td><img src="docs/teaser-thor.webp" width="100%" alt="Animación de K'Os en la AYN Thor: sistemas arriba y la caja o el cartucho abajo"></td>
  </tr>
</table>

<table>
  <tr>
    <th width="25%">Carrusel 3D</th>
    <th width="25%">Fila</th>
    <th width="25%">Columna</th>
    <th width="25%">Cubo</th>
  </tr>
  <tr>
    <td><img src="docs/juegos-3d-6.png" width="100%" alt="Cajas de Game Boy Advance en el carrusel 3D, con su reflejo"></td>
    <td><img src="docs/juegos-fila-6.png" width="100%" alt="Carátulas de Game Boy Advance en la vista en fila"></td>
    <td><img src="docs/juegos-columna-6.png" width="100%" alt="Carátulas de Game Boy Advance en la vista en columna"></td>
    <td><img src="docs/juegos-cubo-6.png" width="100%" alt="Carátula de Game Boy Advance en el cubo giratorio"></td>
  </tr>
</table>

<table>
  <tr>
    <th width="25%">Game Boy</th>
    <th width="25%">Super Nintendo</th>
    <th width="25%">PlayStation</th>
    <th width="25%">Recreativas</th>
  </tr>
  <tr>
    <td><img src="docs/soporte-cartucho-4.png" width="100%" alt="Cartuchos de Game Boy con sus etiquetas reales"></td>
    <td><img src="docs/soporte-snes-2.png" width="100%" alt="Cartucho de Super Nintendo con su etiqueta real"></td>
    <td><img src="docs/soporte-disco.png" width="100%" alt="Discos de PlayStation"></td>
    <td><img src="docs/soporte-arcade-2.png" width="100%" alt="Muebles de recreativa con el juego en su pantalla"></td>
  </tr>
</table>

<details>
<summary><b>Más capturas</b></summary>
<br>

<table>
  <tr>
    <th width="25%">Sistemas en cuadrícula</th>
    <th width="25%">Juegos recientes</th>
    <th width="25%">Opciones del sistema</th>
    <th width="25%">Ajustes</th>
  </tr>
  <tr>
    <td><img src="docs/realista-cuadricula.png" width="100%" alt="Cuadrícula de sistemas en estilo Realista, con Favoritos al principio"></td>
    <td><img src="docs/recientes.png" width="100%" alt="Juegos recientes, cada uno con la foto de donde se dejó"></td>
    <td><img src="docs/ajustes-sistema-8.png" width="100%" alt="Opciones del sistema NES"></td>
    <td><img src="docs/ajustes-13.png" width="100%" alt="Ajustes, abiertos en la sección Juegos, con el cartucho del juego elegido de muestra"></td>
  </tr>
</table>

<table>
  <tr>
    <th width="25%">Sistemas en dos pantallas</th>
    <th width="25%">Game Boy Color</th>
    <th width="25%">Mega Drive, con vídeo</th>
    <th width="25%">PlayStation 2</th>
  </tr>
  <tr>
    <td><img src="docs/dual-sistemas-3.png" width="100%" alt="AYN Thor: lista de sistemas arriba y la caja de la consola abajo"></td>
    <td><img src="docs/thor-gbc.png" width="100%" alt="AYN Thor: cajas de Game Boy Color arriba y el cartucho de Wario Land 3 abajo"></td>
    <td><img src="docs/dual-juegos-3.png" width="100%" alt="AYN Thor: cajas de Mega Drive arriba y el cartucho con su vídeo abajo"></td>
    <td><img src="docs/thor-ps2.png" width="100%" alt="AYN Thor: cajas de PlayStation 2 arriba y el disco abajo"></td>
  </tr>
</table>

</details>

Las capturas muestran una colección personal, con la aplicación en español. Las carátulas e imágenes de consolas
pertenecen a sus propietarios.

## Primeros pasos

### Requisitos

- **Android 8.0 o posterior** en un dispositivo ARM, de 32 o de 64 bits.
- **Un mando**: el de tu consola, uno que conectes o, en una tele, el mando a distancia.
- **Tus emuladores**, instalados aparte, salvo para los sistemas con [núcleo integrado](docs/es/emulators.md#núcleos-integrados).
- **Tus propios juegos.** K'Os no incluye juegos ni BIOS.

Cada versión se prueba en una AYN Thor (dos pantallas de 1080p), una Retroid Pocket Classic (1240 × 1080) y una AYN
Pocket Micro (960 × 640).

### Instalación

1. Descarga el APK desde [Releases](https://github.com/Kristianesp/kos-game-launcher/releases) e instálalo:
   `KOs-<versión>.apk` para consolas, `KOs_tv_android.apk` para teles.
2. Abre K'Os y pulsa **A** para que pueda leer tus juegos. Android pide *Permitir acceso a todos los archivos* o, en
   Android 8 a 10, el acceso al almacenamiento.
3. Coloca los juegos en una carpeta `Roms`, en la tarjeta SD o en la memoria interna, con una carpeta para cada
   [sistema](#sistemas-admitidos):

   ```text
   Roms
   ├── gb
   ├── psx
   └── snes
   ```

4. Pulsa **X** en la lista de sistemas para volver a buscar juegos.

Tres cosas que conviene hacer la primera vez:

- **Activa el menú en el juego** cuando K'Os te lo ofrezca. Android pide un permiso que solo se concede una vez:
  [cómo hacerlo](docs/es/playing.md#cómo-activar-el-menú).
- **Añade tu cuenta de ScreenScraper** en **Ajustes › Descargas**, y K'Os busca por su cuenta las imágenes que falten:
  [carátulas y ScreenScraper](docs/es/scraper.md).
- **Revisa el emulador de cada sistema**: pulsa **Y** sobre él, elige uno y usa **Probar con un juego**.

### Actualizaciones

Al arrancar, K'Os busca una versión más nueva y ofrece instalarla; también puedes buscarla a mano en
**Ajustes › K'Os › Actualización**. Android siempre pregunta antes de instalar. La versión de tele se publica
aparte, como versión preliminar, y se instala a mano.

Si Android no deja instalar una versión nueva encima de la que tienes, la antigua estaba firmada con otra clave (la
0.1 beta o un APK compilado por ti). Desinstálala antes; los favoritos y los ajustes empiezan de cero.

## Sistemas admitidos

Junto a cada sistema, el nombre de su carpeta dentro de `Roms`. Son los nombres de ES-DE, y las mayúsculas dan igual.

| Fabricante | Sistemas |
| --- | --- |
| Nintendo | Game Boy `gb` · Game Boy Color `gbc` · Game Boy Advance `gba` · NES `nes` · Super Nintendo `snes` · Nintendo 64 `n64` · Nintendo DS `nds` · Nintendo 3DS `n3ds` · GameCube `gc` · Wii `wii` · Switch `switch` · Switch 2 `switch2` |
| Sega | Master System `mastersystem` · Mega Drive `megadrive` · Game Gear `gamegear` · 32X `sega32x` · Dreamcast `dreamcast` |
| Sony | PlayStation `psx` · PlayStation 2 `ps2` · PSP `psp` |
| SNK | Neo Geo `neogeo` · Neo Geo Pocket Color `ngpc` |
| Placas recreativas | Arcade `arcade` · Capcom Play System `cps`, o repartido en CPS-1 `cps1`, CPS-2 `cps2` y CPS-3 `cps3` · Naomi `naomi` · Naomi 2 `naomi2` · Atomiswave `atomiswave` |
| Otros | PC Engine / TurboGrafx-16 `tg16` · PICO-8 `pico8` |

El emulador por defecto de cada sistema, sus alternativas y cómo añadir los tuyos están en la
[guía de emuladores](docs/es/emulators.md).

## Controles

| Botón | En la lista de sistemas | En la lista de juegos |
| --- | --- | --- |
| **A** | Abrir el sistema | Jugar · *mantenido, con dos pantallas:* jugar en la otra |
| **B** | — | Volver |
| **X** | Volver a buscar juegos | Ficha del juego · *mantenido:* descargar sus imágenes |
| **Y** | Opciones del sistema | Cambiar de vista · *mantenido:* editar su cartucho |
| **L1 / R1** | Saltar tres sistemas | Letra anterior o siguiente |
| **L2 / R2** | — | Tipo de imagen anterior o siguiente |
| **SELECT** | Juegos recientes · *mantenido:* buscar un juego | Favorito · *mantenido:* buscar un juego |
| **START** | Ajustes | Ajustes, en la sección Juegos |
| **R3** | Intercambiar las dos pantallas | Intercambiar las dos pantallas |

Dentro de un juego, **SELECT + START** abre el [menú en el juego](docs/es/playing.md#menú-en-el-juego); con un
emulador externo, si los mantienes un segundo vuelves directamente a K'Os. Las letras siguen la disposición de Xbox,
con la A abajo: **Ajustes › Aspecto › Letras de los botones** las cambia a las de Nintendo.

## Android TV

`KOs_tv_android.apk` es K'Os para teles y cajas con Android TV o Google TV. Lleva más núcleos de emulación dentro,
así que los juegos de Game Boy, Game Boy Color, Game Boy Advance, NES, PlayStation y PC Engine funcionan sin instalar
nada más. Se maneja con el mando a distancia o con un mando de juego, y su
[panel web](docs/es/android-tv.md#panel-web) permite enviar juegos desde un ordenador o un móvil de la misma red.

> [!NOTE]
> La versión de tele es preliminar: de momento se ha probado en una tele (una TCL con Google TV, Android 14,
> de 32 bits).

## Documentación

| Guía | Qué cuenta |
| --- | --- |
| [Aspecto y disposición](docs/es/appearance.md) | Temas, fondos, tipografías, tarjetas de sistema, carrusel y cuadrícula, dos pantallas |
| [Juegos y biblioteca](docs/es/library.md) | Carpetas, vistas e imágenes, cartuchos y cajas, vídeos, colecciones, juegos recientes, música |
| [Emuladores](docs/es/emulators.md) | Los emuladores de cada sistema, núcleos integrados, cualquier otra aplicación y `emulators.json` |
| [Jugar](docs/es/playing.md) | Menú en el juego, atajos en RetroArch, seguir donde lo dejaste, filtros y encuadre, límites conocidos |
| [Carátulas y ScreenScraper](docs/es/scraper.md) | Descarga de imágenes, tu cuenta, etiquetas reales de cartucho |
| [Android TV](docs/es/android-tv.md) | Qué incluye la versión para tele, mando a distancia, panel web |
| [Desarrollo](docs/es/development.md) | Compilación, firma, pruebas, mapa del código y motor de emulación |

## Compilar desde el código

Hace falta el SDK de Android y un JDK 17.

```bash
./gradlew assembleRelease   # consolas: app/build/outputs/apk/release/
./gradlew assembleTv        # teles: app/build/outputs/apk/tv/
```

Sin clave de firma, el APK se firma con la de depuración de tu equipo y no se instala encima de una versión oficial.
La [guía de desarrollo](docs/es/development.md) explica cómo usar la tuya, cómo ejecutar las pruebas y cómo está
organizado el código.

## Privacidad

K'Os no tiene publicidad, ni telemetría, ni cuentas propias. Solo se conecta a internet para esto:

| Qué | De dónde | Cuándo |
| --- | --- | --- |
| Versiones nuevas | GitHub | K'Os las busca al arrancar y al volver a la aplicación pasados más de diez minutos. Solo descarga una si la aceptas |
| Imágenes de los sistemas | GitHub y GitLab | La primera vez que hace falta cada imagen, en cualquier red |
| Imágenes de los juegos | ScreenScraper, con tu cuenta | Por su cuenta con wifi, o solo cuando lo pidas: **Ajustes › Descargas › Cuándo descargar** |
| Logos de título y listas de juegos | GitHub (libretro) | Junto con las imágenes de los juegos, también sin cuenta |
| Núcleos opcionales | GitHub | Solo cuando los pides |

Para reconocer un juego, ScreenScraper recibe su sistema, el nombre del archivo, el tamaño y la suma de comprobación,
junto con tu usuario y contraseña, por HTTPS. El [panel web](docs/es/android-tv.md#panel-web) solo escucha en tu
propia red, mientras su pantalla está abierta, y pide un PIN.

<details>
<summary><b>Permisos y para qué sirven</b></summary>
<br>

| Permiso | Para qué sirve |
| --- | --- |
| Acceso a todos los archivos (almacenamiento, en Android 8 a 10) | Leer tus juegos e imágenes, y escribir las descargas, las partidas guardadas y la configuración de RetroArch |
| Servicio de accesibilidad, opcional | El menú en el juego. Vigila SELECT, START y qué aplicación está delante, y toca la pantalla por ti. No puede leer lo que hay en ella |
| Instalar y desinstalar aplicaciones | Las actualizaciones de K'Os y el panel web. Android siempre te pide que lo confirmes |
| Estado de la red, del wifi y del bluetooth | Saber cuándo puede descargar, el panel web y los iconos de la barra de estado |
| Cerrar aplicaciones en segundo plano | Cerrar el emulador al salir de un juego |

</details>

## Créditos y contenido de terceros

El código de K'Os es propio. La aplicación no incluye juegos, BIOS, carátulas ni imágenes de consolas: los juegos
son tuyos, y las imágenes se leen de tu dispositivo o se descargan. Lo que sí incluye o descarga conserva su propia
licencia; la lista completa de componentes está en **Ajustes › K'Os › Licencias**.

**Incluido en la aplicación**

| Componente | Origen y licencia |
| --- | --- |
| Motor de emulación | [LibretroDroid](https://github.com/Swordfish90/LibretroDroid) 0.14.0 (GPL-3.0), [modificado](engine/), con [Oboe](https://github.com/google/oboe) (Apache-2.0) |
| Núcleos, en los dos APK | [mGBA](https://github.com/mgba-emu/mgba) (MPL-2.0) y [FCEUmm](https://github.com/libretro/libretro-fceumm) (GPL-2.0) |
| Núcleos, en el APK de tele | [Gambatte](https://github.com/libretro/gambatte-libretro), [PCSX-ReARMed](https://github.com/libretro/pcsx_rearmed) y [Beetle PCE Fast](https://github.com/libretro/beetle-pce-fast-libretro) (GPL-2.0) |
| Filtros CRT del motor | zFast CRT (SoltanGris42) y CRT-Pi (davej), GPL-2.0 o posterior, y CRT EasyMode (EasyMode), GPL, de [glsl-shaders](https://github.com/libretro/glsl-shaders) |
| Tipografías | Poppins, Russo One, Lilita One, Righteous, Titan One, Bungee, Audiowide, Baloo 2, Orbitron y Press Start 2P, con la [SIL Open Font License 1.1](https://openfontlicense.org) ([textos](licenses/fonts/)) |
| Bibliotecas | AndroidX, Jetpack Compose, Kotlin, Coil, OkHttp, Okio, AndroidSVG, Accompanist, Guava, [ZXing](https://github.com/zxing/zxing) y Apache Commons (Apache-2.0), y XZ for Java (0BSD) |

Los núcleos se toman ya compilados de [LemuroidCores](https://github.com/Swordfish90/LemuroidCores) 1.17.0.

**Descargado por la aplicación**

| Contenido | Origen |
| --- | --- |
| Imágenes de los juegos | [ScreenScraper](https://www.screenscraper.fr) |
| Logos de título | [libretro-thumbnails](https://github.com/libretro-thumbnails) |
| Listas de juegos (No-Intro) | [libretro-database](https://github.com/libretro/libretro-database) |
| Logos y mandos de los sistemas | El tema [Carbon](https://github.com/RetroPie/es-theme-carbon) de RetroPie y una [réplica](https://github.com/GeekRhapsody/slate-grid-remix-es-de) del tema Slate de ES-DE |
| Imágenes de las consolas | [Temas de Recalbox](https://github.com/recalbox/recalbox-themes) y el tema [Carbon](https://github.com/fabricecaruso/es-theme-carbon) de Batocera |
| Estilo Realista | Imágenes propias de K'Os ([`art/real`](art/real/)), generadas con Qwen Image a partir de fotos de referencia, para uso no comercial |
| Núcleos opcionales | [Snes9x](https://github.com/libretro/snes9x), [Genesis Plus GX](https://github.com/libretro/Genesis-Plus-GX) y [FinalBurn Neo](https://github.com/libretro/FBNeo), cada uno con su propia licencia no comercial |

**Inspiración.** La idea de un explorador de juegos sencillo, con carátulas grandes y manejo con mando, viene de
[TortOS](https://tortos.games/), y la del estante de cartuchos y el emparejado de etiquetas, de
[slot. for Android](https://github.com/Baggio94/slot-for-android). K'Os es un proyecto independiente, escrito desde
cero, que no comparte código ni recursos con ellos.

Los nombres y logotipos de consolas y emuladores son marcas de sus propietarios y se usan solo para identificar los
sistemas.

## Licencia

K'Os es software libre bajo la [Licencia Pública General de GNU v3.0](LICENSE): puedes usarlo, estudiarlo,
compartirlo y modificarlo; quien distribuya una versión modificada debe mantener la misma licencia y publicar su
código. La licencia cubre solo el código de K'Os, no las imágenes, listas ni servicios citados arriba.
