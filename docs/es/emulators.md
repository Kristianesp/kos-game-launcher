# Emuladores

[← README](../../README.es.md) · [English](../en/emulators.md) · **Español**

Qué emulador abre cada sistema, qué juegos se ejecutan dentro de K'Os y cómo añadir cualquier otra app. La mayoría de
los sistemas usan un emulador que instalas tú, pero varios funcionan también con un núcleo integrado en K'Os.

## El emulador de cada sistema

Cada sistema abre sus juegos con un emulador, y muchos te dejan elegir otro. Pulsa **Y** sobre un sistema (mantén
pulsado **OK** en el mando a distancia de la tele) y cambia **Emulador**; la elección se guarda por sistema. **Probar
con un juego**, en las mismas opciones, abre el juego elegido para que lo compruebes.

Si el emulador elegido no está instalado, la fila **Emulador** lo marca como *no instalado*, y K'Os te avisa en lugar
de fallar sin decir nada.

En la tabla, un nombre sin prefijo es una app independiente. Los que empiezan por K'Os · son
[núcleos integrados](#núcleos-integrados): *(tele)* indica que solo lo trae el APK de tele, y *(descarga)*, que antes
hay que descargarlo.

| Sistema | Por defecto | Alternativas |
| --- | --- | --- |
| Game Boy / Game Boy Color | RetroArch · mGBA | RetroArch · Gambatte, RetroArch · SameBoy, K'Os · mGBA, K'Os · Gambatte *(tele)* |
| Game Boy Advance | RetroArch · mGBA | RetroArch · VBA-M, K'Os · mGBA |
| NES | RetroArch · FCEUmm | RetroArch · Nestopia, RetroArch · Mesen, K'Os · FCEUmm |
| Super Nintendo | RetroArch · Snes9x | RetroArch · Snes9x 2010, RetroArch · bsnes, K'Os · Snes9x *(descarga)* |
| Nintendo 64 | RetroArch · Mupen64Plus-Next | RetroArch · ParaLLEl N64, M64Plus FZ |
| Nintendo DS | RetroArch · melonDS DS | RetroArch · melonDS, RetroArch · DeSmuME, melonDS, WatermelonDS |
| Nintendo 3DS | Azahar | — |
| Nintendo Switch | Eden | Eden Nightly |
| Nintendo Switch 2 | nx2arm | — |
| GameCube / Wii | Dolphin | RetroArch · Dolphin |
| Master System / Mega Drive | RetroArch · Genesis Plus GX | RetroArch · PicoDrive, K'Os · Genesis Plus GX *(descarga)* |
| Game Gear | RetroArch · Genesis Plus GX | K'Os · Genesis Plus GX *(descarga)* |
| Sega 32X | RetroArch · PicoDrive | — |
| Dreamcast | RetroArch · Flycast | Flycast, Redream |
| Naomi / Naomi 2 / Atomiswave | RetroArch · Flycast | Flycast |
| PlayStation | DuckStation | RetroArch · SwanStation, RetroArch · PCSX-ReARMed, RetroArch · Beetle PSX HW, K'Os · PCSX-ReARMed *(tele)* |
| PlayStation 2 | AetherSX2 / NetherSX2 | — |
| PSP | PPSSPP | PPSSPP Gold, RetroArch · PPSSPP |
| PC Engine / TurboGrafx-16 | RetroArch · Beetle PCE Fast | RetroArch · Beetle PCE, K'Os · Beetle PCE Fast *(tele)* |
| Neo Geo Pocket Color | RetroArch · Beetle NeoPop | RetroArch · RACE |
| Neo Geo / Arcade / CPS | RetroArch · FinalBurn Neo | RetroArch · MAME 2003-Plus, K'Os · FinalBurn Neo *(descarga)* |
| PICO-8 | RetroArch · Retro8 | — |

- K'Os funciona con cualquiera de los tres paquetes de RetroArch: `com.retroarch.aarch64`, `com.retroarch` y el de
  32 bits, `com.retroarch.ra32`.
- Con un emulador independiente, K'Os te pide la primera vez acceso a la carpeta de juegos.
- En Nintendo Switch 2 se abre la app nx2arm y el juego se elige allí.

## Núcleos integrados

Un núcleo integrado es un emulador que va dentro de K'Os: el juego funciona sin instalar nada más. Los dos APK traen
núcleos, y el [de tele](android-tv.md), más.

Aparecen en la fila **Emulador**, así que puedes elegirlos como cualquier otro. K'Os usa uno por su cuenta solo si no
has elegido emulador para el sistema y el que viene por defecto no está instalado. Lo que elijas tú se respeta
siempre.

En PlayStation el emulador por defecto es DuckStation, así que con el APK de tele y sin DuckStation juegas con
K'Os · PCSX-ReARMed aunque tengas RetroArch instalado.

Cuando el emulador por defecto es un núcleo de RetroArch, a K'Os le basta con que RetroArch esté instalado para
mantenerlo: no puede ver si el núcleo está.

| Núcleo | Sistemas | Dónde está |
| --- | --- | --- |
| mGBA | Game Boy, Game Boy Color, Game Boy Advance | En los dos APK |
| FCEUmm | NES | En los dos APK |
| Gambatte | Game Boy, Game Boy Color | APK de tele |
| PCSX-ReARMed | PlayStation | APK de tele |
| Beetle PCE Fast | PC Engine / TurboGrafx-16 | APK de tele |
| Snes9x | Super Nintendo | Descarga opcional |
| Genesis Plus GX | Master System, Mega Drive, Game Gear | Descarga opcional |
| FinalBurn Neo | Neo Geo, Arcade, CPS, CPS-1, CPS-2, CPS-3 | Descarga opcional |

Los juegos que se abren con un núcleo integrado tienen su propio
[menú en el juego](playing.md#con-un-núcleo-integrado).

### Núcleos opcionales

Los núcleos opcionales son núcleos integrados que descargas desde K'Os, tanto en consolas como en teles. Su
licencia es no comercial, así que ningún APK publicado los incluye.

1. Pulsa **Y** sobre uno de sus sistemas. Mientras falte el núcleo, hay una fila con su nombre, como K'Os · Snes9x.
2. Selecciónala y pulsa **A** (**OK** en el mando a distancia). K'Os muestra el aviso de la licencia.
3. Vuelve a pulsar para aceptar y descargar. Si antes pasas a otra fila, se cancela.

| Núcleo | Sistemas | Tamaño (64 bits / 32 bits) |
| --- | --- | --- |
| Snes9x | Super Nintendo | 3 MB / 2 MB |
| Genesis Plus GX | Master System, Mega Drive, Game Gear | 13 MB / 7 MB |
| FinalBurn Neo | Neo Geo, Arcade, CPS, CPS-1, CPS-2, CPS-3 | 64 MB / 46 MB |

El núcleo viene de LemuroidCores 1.17.0, en GitHub, y K'Os solo lo acepta si coinciden su tamaño y su SHA-256. Se
guarda en la carpeta privada de K'Os, así que al desinstalar la app se borra también.

Una vez descargado, la fila pasa a decir Núcleo descargado · N MB · Borrar: pulsa en ella **A** dos veces
(**OK** en la tele) para borrar el núcleo. Los sistemas que lo tenían elegido vuelven a su emulador por defecto.

### Juegos comprimidos

Los núcleos integrados abren también juegos en `.zip` o `.7z`: K'Os descomprime antes el juego.

- Dentro tiene que haber un solo juego, de hasta 256 MB una vez descomprimido.
- Los de recreativas se pasan al núcleo tal cual.
- Un disco repartido en varios archivos, como `.cue` y `.bin`, tienes que descomprimirlo tú.

### Partidas, estados y BIOS

Los núcleos integrados guardan sus archivos en las carpetas de RetroArch de la memoria interna.

| Qué | Carpeta |
| --- | --- |
| Partidas guardadas | `RetroArch/saves`, o `RetroArch/saves/<núcleo>` si la partida de ese juego ya está ahí |
| Estados | `RetroArch/kos/states/<núcleo>` |
| BIOS | `RetroArch/system` |

Las partidas guardadas son los mismos archivos que usa RetroArch. PlayStation va mejor con una BIOS, y los juegos de
PC Engine CD necesitan `syscard3.pce`. K'Os no incluye ninguna BIOS.

## Usar cualquier otra app

**Añadir otra app** convierte cualquier app instalada en el emulador de un sistema, para los emuladores que K'Os no conoce.
Todo se hace con el mando, sin escribir.

1. Pulsa **Y** sobre el sistema, selecciona **Añadir otra app** y elige la app en la lista de apps instaladas.
2. Elige cómo le entrega K'Os el juego. Primero aparecen las recetas de esa app que haya en `emulators.json`.
3. K'Os guarda la elección en `emulators.json`, la deja como emulador del sistema y te lleva a **Probar con un
   juego**. Si el juego no arranca, vuelve a **Añadir otra app**, elige la misma app y prueba otra forma.

| Cómo entrega K'Os el juego | Qué hace |
| --- | --- |
| Abrir el juego | Lo habitual: el juego como documento de la carpeta a la que diste acceso |
| Archivo compartido | Un enlace de solo lectura que K'Os crea para ese único juego. No pide permiso de carpeta; solo sirve con juegos de un archivo |
| Ruta del archivo | La ruta del juego en un extra `ROM`, para apps con acceso a todos los archivos |
| Solo abrir la app | El juego lo eliges dentro de la app |

K'Os busca la pantalla de la app que abre documentos y, si la hay, la usa. Con Abrir el juego o Archivo compartido, si
la app no puede recibir el juego, K'Os la abre sin él y te lo dice.

**Quitar la app añadida**, justo debajo, quita la que se añadió desde ahí; pide **A** dos veces. Las entradas que hayas escrito tú en
`emulators.json` nunca se borran desde K'Os.

## Tus propios emuladores: emulators.json

En `emulators.json` van tus propias recetas para abrir juegos; por ejemplo, una orden publicada para ES-DE, Daijishō,
Pegasus o Beacon.

### El archivo

Es un archivo de texto, `Android/data/com.kos.app/files/emulators.json`, que puedes editar y compartir. K'Os lo lee al
arrancar, y otra vez cuando vuelves a la app si el archivo ha cambiado.

- **Un error en el archivo.** K'Os no lo usa y nunca lo sobrescribe: le cambia el nombre a
  `emulators-broken-<número>.json` y te avisa. Corrígelo y devuélvele su nombre.
- **Una entrada que K'Os no entiende.** Se salta y las demás siguen funcionando; un aviso nombra la primera que se ha
  saltado y el motivo (algo que no se admite, o que falta el paquete).
- **Comentarios.** Se admiten con `//` y `#`.

> [!WARNING]
> Cuando K'Os guarda o quita una elección hecha con el mando, reescribe el archivo sin tus comentarios ni tu formato.
> Antes guarda tu versión en `emulators.json.bak`, en sustitución de la copia anterior.

Las entradas y las claves que K'Os no conoce siguen en el archivo.

### Campos

El archivo es un objeto con una lista `emulators`, y cada entrada es una forma de abrir juegos. Una entrada lleva un
`name`, los `systems` en los que se ofrece, el `package` y, además, o bien campos sueltos o bien una sola `command`.

| Campo | Qué es |
| --- | --- |
| `name` | El nombre que se ve en K'Os. Por defecto, el paquete o, si no lo hay, el núcleo |
| `id` | Opcional. K'Os recuerda tu elección por él, así que puedes renombrar la entrada. Por defecto, el nombre o, si no, el paquete |
| `systems` | Lista de nombres de carpeta de los [sistemas admitidos](../../README.es.md#sistemas-admitidos), como `["psp"]` |
| `system` | Un solo nombre de carpeta, en lugar de `systems` |
| `package` | El paquete de la app. En una `command` puede darlo `-n` |
| `activity` | La pantalla que se abre, completa o relativa (`.Main`). Vacía, la elige Android |
| `action` | Por defecto, `android.intent.action.VIEW` cuando hay `data` |
| `data` | Los datos que se entregan a la app |
| `mime` | El tipo MIME de esos datos |
| `categories` | Lista de categorías |
| `extras` | Un objeto cuyos valores pueden ser texto, `true` o `false`, números enteros o listas de texto; lo demás se envía como texto |
| `clearTask` | Vacía la tarea de la app al abrirla. Por defecto, `true` |
| `clearTop` | Por defecto, `false` |
| `noHistory` | Por defecto, `false` |
| `command` | Una [orden](#órdenes) en lugar de los campos sueltos |
| `core` | El nombre de un núcleo de RetroArch: letras, números y `_` |

Pon a cada entrada su propio `name` o `id`: si otra repite el mismo identificador, se ignora sin avisar. El archivo no
puede añadir sistemas nuevos.

`core` sin `package` añade un núcleo de RetroArch a los sistemas indicados. Aparece como los demás, por ejemplo
RetroArch · Mesen, y no con el nombre de la entrada. Escribe el núcleo como se llama su archivo: `mesen` para
`mesen_libretro_android.so`.

Los estados, los filtros y el encuadre del menú de K'Os solo funcionan con los núcleos de RetroArch de
[la tabla de arriba](#el-emulador-de-cada-sistema). Con cualquier otro, el juego se abre, pero esas opciones no
funcionan.

### Órdenes

Una `command` es una línea copiada de otro lanzador que dice cómo arrancar el emulador. Valen dos estilos.

- **Estilo `am start`**, con o sin `am start`: `-n paquete/activity`, `-a`, `-d`, `-t`, `-c`, `-e` o `--es`, `--ez`,
  `--ei`, `--el`, `--eu`, `--esa`, `--activity-clear-task`, `--activity-clear-top` y `--activity-no-history`. Las
  comillas agrupan palabras; `--user`, `-W` y `--grant-read-uri-permission` se ignoran.
- **Estilo ES-DE**: `%ACTION%=`, `%DATA%=`, `%CATEGORY%=`, `%MIMETYPE%=`, `%EXTRA_nombre%=`, `%EXTRABOOL_nombre%=`,
  `%EXTRAINTEGER_nombre%=`, `%EXTRAARRAY_nombre%=`, `%ACTIVITY_CLEAR_TASK%`, `%ACTIVITY_CLEAR_TOP%` y
  `%ACTIVITY_NO_HISTORY%`. `%EMULATOR_...%` se salta, así que pon `package` y `activity` como campos.

`--ez` admite `true`, `false`, `1` o `0`; `--esa` recibe una lista separada por comas, con `\,` para escribir una coma
dentro de un valor (`\\,` en el archivo).

Con una `command` no cuentan los campos `action`, `data`, `mime`, `categories`, `extras`, `clearTask`, `clearTop` y
`noHistory`, y la tarea de la app solo se vacía si la orden lo pide. Siguen valiendo `name`, `id`, `systems`,
`package`, `activity` y `core`, aunque `-n` manda sobre `package` y `activity`.

### Marcadores

Un marcador representa un dato del juego, que K'Os rellena al abrirlo. Los marcadores funcionan en `data` y `extras`,
no en `action`, `mime`, `categories`, `package` ni `activity`.

| Marcador | También se escribe | Se convierte en |
| --- | --- | --- |
| `{rom}` | `%ROM%`, `{file.path}`, `{file_path}` | Ruta completa del juego (solo para apps con acceso a todos los archivos) |
| `{romsaf}` | `%ROMSAF%`, `{file.uri}`, `{file_uri}` | El juego como documento de la carpeta a la que diste acceso a K'Os; la pide la primera vez |
| `{romprovider}` | `%ROMPROVIDER%` | Un enlace de solo lectura que hace K'Os solo para ese juego; sin carpeta, juegos de un archivo |
| `{name}` / `{basename}` / `{romdir}` | `%FILENAME%`, `{file.name}` / `%BASENAME%`, `{file.basename}` / `%GAMEDIR%`, `{file.dir}` | Nombre del archivo, nombre sin extensión, carpeta |
| `{pkg}` | `%ANDROIDPACKAGE%` | El paquete del emulador |

`%INTERNALDATA%` y `%EXTERNALDATA%` pasan a ser `/data/user/0` y `/storage/emulated/0`.

### Lo que no se admite

K'Os se salta la entrada que tenga algo de esto:

- `%INJECT%`, `%FILEINJECT%`, `%ANDROIDAPP%`, `%ROMPATH%`, las variables `...RAW` y cualquier otra variable o
  `{palabra}` en `data` o `extras` que no sea uno de los marcadores de arriba.
- Las etiquetas de Daijishō (`{tags....}`) y `{env....}` de Pegasus.
- Opciones de `am` que no estén en la lista de arriba, como `-S` o `-f`.
- Enlaces `file://` en `data` o en un extra `--eu`, que Android no deja pasar de una app a otra.
- Ni paquete ni núcleo, o un nombre de paquete, pantalla o núcleo con caracteres no permitidos.

Al emulador solo se le cede el propio juego, y solo para leerlo. Una receta con cualquier otro enlace `content://` en
`data`, o que apunte a K'Os, no abre nada.

### Ejemplo

Tres entradas: una con campos sueltos, otra con una orden de ES-DE y otra con una orden `am start`. K'Os admite
las tres tal cual; las apps tienen que estar instaladas.

```json
{
  "version": 1,
  "emulators": [
    {
      "id": "my-ppsspp",
      "name": "PPSSPP (mi versión)",
      "systems": ["psp"],
      "package": "org.ppsspp.ppsspp",
      "activity": ".PpssppActivity",
      "action": "android.intent.action.VIEW",
      "data": "{romsaf}",
      "clearTask": true
    },
    {
      "name": "DuckStation (orden de ES-DE)",
      "systems": ["psx"],
      "package": "com.github.stenzek.duckstation",
      "activity": ".EmulationActivity",
      "command": "%ACTIVITY_CLEAR_TASK% %ACTIVITY_CLEAR_TOP% %EXTRABOOL_resumeState%=false %EXTRA_bootPath%=%ROMSAF%"
    },
    {
      "name": "NES con Nestopia (orden am start)",
      "systems": ["nes"],
      "command": "-n com.retroarch.aarch64/com.retroarch.browser.retroactivity.RetroActivityFuture -e ROM {file.path} -e LIBRETRO /data/data/com.retroarch.aarch64/cores/nestopia_libretro_android.so --activity-clear-task"
    }
  ]
}
```

La tercera abre RetroArch como cualquier otra app, así que no tiene los estados, los filtros ni el encuadre de K'Os.
Para tenerlos, elige el núcleo de RetroArch en **Emulador** o usa una entrada con `core`.

## Idioma de los juegos

Algunos juegos toman el idioma de la consola. La primera vez que abres un juego con alguno de los núcleos de RetroArch
que vienen fijos en inglés (Flycast, Dolphin y melonDS), K'Os pone ese núcleo en su idioma.

Lo vuelve a hacer si cambias el idioma de K'Os, y respeta un idioma distinto que hayas elegido en RetroArch. Esos tres
no tienen portugués, así que en ese caso no se cambia nada. melonDS DS, DeSmuME y PPSSPP ya siguen el idioma de
RetroArch.

Los emuladores independientes guardan su configuración donde ninguna otra app puede escribir, así que el idioma se
elige en cada uno:

- Flycast, Dolphin, Azahar, Eden, melonDS y WatermelonDS vienen en inglés.
- PPSSPP sigue el idioma de Android.
- En PlayStation 2 se elige dentro de la BIOS.

Game Boy, NES, Super Nintendo, Nintendo 64, Mega Drive y PlayStation no tienen idioma de sistema: lo decide la versión
del juego o su propio menú.

## Si un juego no se abre

Estas son las causas habituales.

- **El emulador no está instalado.** La fila **Emulador** lo marca como *no instalado*. Instálalo o elige otro.
- **Falta el núcleo de RetroArch.** Descárgalo en RetroArch, con *Cargar núcleo → Descargar un núcleo*. Si vuelves a
  K'Os antes de que pasen 10 segundos desde que abriste el juego (se ha cerrado, o has salido de una pantalla en
  negro), K'Os te dice qué núcleo o BIOS falta seguramente.
- **Falta una BIOS.** K'Os no incluye ninguna; los núcleos integrados las leen de `RetroArch/system`.
- **La app no acepta el juego de esa forma.** Si la añadiste con **Añadir otra app**, elígela otra vez y prueba otra forma de
  entregarle el juego.
