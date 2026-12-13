# K'Os Game Launcher

Aplicación Android para consolas portátiles con mando: muestra tu colección de juegos por sistema
con sus carátulas y los abre en el emulador que toque. Está pensada para una Retroid Pocket Classic
(pantalla de 1240 × 1080), pero no depende de ella.

No es un lanzador de inicio: es una aplicación normal que se abre como cualquier otra.

## Qué hace

- Lee las carpetas `Roms/<sistema>` de la tarjeta SD y de la memoria interna, con los nombres de carpeta de ES-DE.
- Tres vistas de juegos (fila, columna y cubo), favoritos y orden por nombre, favoritos o recientes.
- Abre los juegos en RetroArch, DuckStation, AetherSX2 o Dolphin.
- Descarga las carátulas que falten de los repositorios de miniaturas de libretro y, si configuras una cuenta, de ScreenScraper.
- Filtros CRT y LCD ligeros, marcos y encuadre (original, píxel perfecto, con marco o estirado) por sistema, escritos como configuración de RetroArch «por carpeta de contenido».
- Tarjetas de sistema con texto, logo, mando o consola.
- Reproductor de música de fondo con las canciones de la carpeta `Music`.
- Barra de estado con hora, batería, wifi y bluetooth.

## Compilar

Hace falta el SDK de Android y un JDK 17.

```
./gradlew assembleRelease
```

El APK queda en `app/build/outputs/apk/release/`. Se firma con la clave de depuración del equipo:
sirve para instalarlo a mano, no para publicarlo en una tienda.

## ScreenScraper (opcional)

Crea el archivo `Android/data/com.estante.app/files/screenscraper.properties` en el dispositivo:

```
devid=...
devpassword=...
ssid=...
sspassword=...
```

`devid` y `devpassword` son las credenciales de desarrollador que ScreenScraper concede a cada
programa; `ssid` y `sspassword`, las de tu cuenta. Este repositorio no incluye ninguna.

## Contenido de terceros

El repositorio solo contiene código propio. No incluye juegos, BIOS, carátulas, logos ni imágenes
de consolas: la aplicación los lee de tu dispositivo o los descarga, cuando tú lo pides, de estas
fuentes, cada una con su propia licencia:

- Carátulas: [libretro-thumbnails](https://github.com/libretro-thumbnails) y [ScreenScraper](https://www.screenscraper.fr).
- Logos y mandos: tema [Carbon](https://github.com/RetroPie/es-theme-carbon) de RetroPie y una réplica del tema Slate de ES-DE.
- Consolas: [temas de Recalbox](https://github.com/recalbox/recalbox-themes) y tema [Carbon](https://github.com/fabricecaruso/es-theme-carbon) de Batocera.

Los nombres de consolas y emuladores son marcas de sus propietarios y se usan solo para identificar los sistemas.
