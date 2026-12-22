# Juegos y biblioteca

[← README](../../README.es.md) · [English](../en/library.md) · **Español**

Dónde busca K'Os tus juegos y cómo los enseña la lista, además de los vídeos, las fichas, la búsqueda, los juegos
recientes, las colecciones y el reproductor de música.

## Dónde busca K'Os los juegos

K'Os busca una carpeta `Roms` en la raíz de la memoria interna, de la tarjeta SD o de un USB, y dentro de ella una
carpeta por sistema. Los nombres están en la [tabla de sistemas admitidos](../../README.es.md#sistemas-admitidos);
da igual que vayan en mayúsculas o en minúsculas.

> [!NOTE]
> Cada sistema tiene un solo nombre de carpeta, el de ES-DE. Otros, como `genesis`, `pcengine`, `sfc` o `mame`, no se
> leen.

Los juegos van directamente dentro de la carpeta de su sistema, y solo aparecen los sistemas que tienen al menos uno.

- **Switch y Switch 2.** Cada juego puede ir en su propia subcarpeta. Las actualizaciones y los DLC se ocultan: solo sale el juego base.
- **Volcados de disco.** Si en la carpeta hay un archivo `.cue`, `.gdi` o `.m3u`, las pistas sueltas `.bin`, `.img` y `.raw` no se muestran.
- **Títulos.** Salen del `gamelist.xml` de ES-DE; si no lo hay, del nombre del archivo, sin etiquetas como `(USA)` o `[!]` y con los guiones bajos convertidos en espacios.

La biblioteca está lista nada más abrir K'Os, porque enseña una copia de la última búsqueda mientras revisa el
almacenamiento por detrás. Si algo ha cambiado, la lista se pone al día sola sin moverte del sistema y el juego que
tenías elegidos.

Cuando la copia ya no sirve (otra tarjeta SD, falta de permiso o un archivo dañado), K'Os busca como siempre. Tus
juegos y tus imágenes no se tocan. Con **X** en la lista de sistemas vuelves a buscar juegos.

## Vistas y orden

La lista de juegos se puede ver de tres maneras. Cambia de una a otra con **Y** en la propia lista o en
**Ajustes › Juegos › Vista**.

| Vista | Cómo se ve |
| --- | --- |
| Fila | Los juegos uno al lado del otro, con el elegido en el centro. Es la vista por defecto. |
| Columna | Los juegos de arriba abajo, con el título al lado. Te mueves con **↑ ↓**. |
| Cubo | Los juegos en las caras de un cubo que gira al pasar de uno a otro. |

Los cartuchos y discos no son una vista, sino una de las [imágenes](#imágenes), y se ven en las tres.

En **Ajustes › Juegos › Orden** puedes elegir A–Z (por defecto), Favoritos primero, Recientes o Más jugados.
**Ajustes › Juegos › Tamaño de los juegos** pone los cartuchos, discos y carátulas en pequeño, intermedio o grande (por
defecto) en todas las vistas.

Con el orden A–Z, **L1 / R1** van a la letra anterior o siguiente; con los otros, saltan diez juegos. La letra, o la
posición en la lista, sale en grande un momento.

## Filtrar la lista

Abre la ficha de un juego con **X**, pulsa **Y** para ver **Más** y elige **Filtrar la lista**; también está en
**Ajustes › Juegos**, si los abres desde la lista. Puedes quedarte con los juegos de un género, de una década o los que
aún no has abierto, y juntar los tres. El género y la década salen del `gamelist.xml` de ES-DE; si no hay datos, lo dice.

Mientras haya un filtro, la lista lo enseña bajo el título. **B** lo quita, y otra vez **B** vuelve a los sistemas. Cada
sistema tiene el suyo y dura hasta que se cierra K'Os.

**Juego al azar** elige uno de los que se ven, nunca el mismo dos veces seguidas. También es la primera fila de la
[búsqueda](#buscar-un-juego); desde la lista de sistemas, elige entre todos.

## Imágenes

La imagen es lo que enseña cada juego en la lista. Hay diez tipos y se eligen en **Ajustes › Juegos ›
Imagen de cada juego**. Las carpetas de la tabla son las de ES-DE, dentro de `ES-DE/downloaded_media/<sistema>/`, y cada imagen se llama igual
que el archivo del juego, salvo la extensión.

| Imagen | De dónde sale |
| --- | --- |
| Carátula (por defecto) | `covers`, la carpeta `.media` del sistema o las descargas propias de K'Os |
| Caja 3D | `3dboxes`: la caja descargada, con su lomo de verdad |
| Carrusel 3D | Una caja con volumen que K'Os construye a partir de la carátula |
| Cartucho o disco | El soporte que dibuja K'Os o tu foto en `physicalmedia` |
| Imagen mixta | `miximages` |
| Captura | `screenshots` |
| Pantalla de título | `titlescreens` |
| Marquesina | `marquees` |
| Fan art | `fanart` |
| Contraportada | `backcovers` |

Carátula, Carrusel 3D y Cartucho o disco salen siempre; las demás, solo si tienes imágenes de ese tipo. Valen en las
vistas de fila, columna y cubo, aunque la perspectiva del carrusel 3D solo se ve en la fila. Si a un juego le falta la
imagen elegida, enseña su carátula, y si tampoco la tiene o no se puede leer, una tarjeta con el color de su sistema, el
logo y el título.

Cuando un juego tiene carátula en varios sitios, manda la de ES-DE; después va la de `Roms/<sistema>/.media` y, por
último, la que hay en la carpeta propia de K'Os.

<p align="center"><img src="../cajas-3d-reales.png" width="620" alt="Cajas 3D descargadas de juegos de PlayStation en la lista, cada una con su lomo"></p>

Pulsar **START** en la lista lleva directamente a esa opción. En la propia lista, **L2 / R2** pasan de un tipo de imagen
a otro sin entrar en los ajustes, y un aviso dice cuál queda puesto.

<p align="center"><img src="../imagenes-juego.png" width="620" alt="El mismo juego de Mega Drive como imagen mixta, captura y marquesina, cada una con su aviso"></p>

K'Os puede descargar de ScreenScraper, con tu cuenta, las imágenes que te falten; si mantienes pulsado **X** sobre un
juego, busca solo las de ese. Lo tienes en [carátulas y ScreenScraper](scraper.md).

## Cajas

En las vistas de fila y columna, las carátulas son cajas con las proporciones reales de cada sistema: las de cartón
de Game Boy, NES o Super Nintendo (esta, apaisada), los estuches de DVD y de CD, las de Mega Drive, Master System,
Nintendo DS o PSP… Las placas recreativas (Arcade, CPS, Naomi, Atomiswave) y PICO-8, que nunca tuvieron caja, llevan
una propia.

Si una carátula no tiene la forma de la caja de su sistema, manda la carátula. La caja elegida enseña su grosor y, en
una pantalla táctil, puedes girarla con el dedo. En el cubo, la carátula se ve plana.

En el carrusel 3D, las cajas de los lados enseñan el canto, teñido del color principal de cada carátula, y se ven más
pequeñas cuanto más lejos están. Su reflejo en el suelo se puede quitar: mira
[aspecto y disposición](appearance.md#efectos).

| Game Boy Color | Super Nintendo |
| :---: | :---: |
| ![La caja de Aladdin para Game Boy Color, con su lateral, en la lista de juegos](../retroid-gbc.png) | ![La caja de Fatal Fury 2 para Super Nintendo en el centro del carrusel 3D, reflejada en el suelo](../retroid-snes.png) |

## Cartuchos y discos

La imagen Cartucho o disco enseña cada juego en su soporte físico, con su etiqueta real o, si no la tiene,
con la carátula. Cada sistema tiene el suyo, dibujado a partir del original, con su canto y su dorso.

| Soporte | Sistemas |
| --- | --- |
| Cartucho | Game Boy, Game Boy Color, Game Boy Advance, NES, Super Nintendo, Nintendo 64, Nintendo DS, Nintendo 3DS, Switch, Switch 2, Master System, Mega Drive, 32X, Game Gear, TurboGrafx-16 (HuCard), Neo Geo, Neo Geo Pocket Color, CPS-3, Naomi, Naomi 2, Atomiswave y PICO-8 |
| Caja de placa B | CPS, CPS-1 y CPS-2 |
| Mueble bartop | Arcade, con la marquesina del juego (o su título) arriba y su imagen en la pantalla |
| Disco | PlayStation, PlayStation 2, Dreamcast y Wii; minidisco de GameCube; UMD de PSP |

Todos los juegos de un sistema tienen el mismo tamaño y la misma forma, y los cartuchos alargados se dibujan algo más
grandes para que todos los sistemas se vean de un tamaño parecido. Los sistemas emparentados comparten forma: el de
Nintendo 3DS, por ejemplo, es el cartucho de DS en gris claro.

Si tu colección trae una foto real del soporte (`physicalmedia` de ES-DE), se ve esa, con el grosor y el dorso del
dibujado. Los cartuchos dibujados de Super Nintendo, Mega Drive y Neo Geo se parecen tanto a esas fotos que no se
distingue qué juegos la tienen.

- **Cartuchos apaisados.** Se pueden ver de pie o tumbados como el original. Los dibujados de Mega Drive, 32X, CPS-3, Naomi y Naomi 2 salen de pie, para que quepa entera la carátula.
- **Relieves.** Los de Game Boy y Game Boy Color llevan «Nintendo GAME BOY™» en el plástico, y los de Game Boy Advance, «GAME BOY ADVANCE».
- **Master System.** El nombre del juego va en la franja roja del cartucho.
- **Movimiento.** El elegido se mece unos segundos y luego se queda quieto, para no gastar batería. En una pantalla táctil puedes arrastrarlo con el dedo para darle la vuelta (el disco gira sobre sí mismo); al soltarlo vuelve a su sitio.

| Mega Drive | Neo Geo |
| :---: | :---: |
| ![Cartuchos negros de Mega Drive con sus etiquetas, con el de 3 Ninjas Kick Back en el centro](../soporte-megadrive-4.png) | ![Cartuchos negros de Neo Geo con el logo del título de cada juego en la etiqueta](../soporte-neogeo.png) |

### Colores de carcasa

Los cartuchos que se vendieron en un color especial salen de ese color: Pokémon Rojo, Azul, Amarillo, Oro, Plata y
Cristal, Donkey Kong Land, los Pokémon de Game Boy Advance, los Famicom Mini, los Zelda dorados y varias decenas más.
K'Os los reconoce por el nombre del archivo y la región, también con los nombres en español, francés, alemán e
italiano.

Los tonos están sacados de fotos de los originales, y el plástico tiene su acabado: Oro y Plata llevan purpurina,
Cristal es azul translúcido con purpurina y los Pokémon de Game Boy Advance son translúcidos.

Un cartucho de Game Boy sin color especial es del gris neutro del original. En Game Boy Color, la cabecera de la ROM
dice qué carcasa toca: transparente si el juego solo funciona en la Color, y antracita (casi negra) si también
funciona en la Game Boy clásica. Cuando la ROM está comprimida y no se puede leer, decide el nombre.

<p align="center"><img src="../cartucho-color-2.png" width="620" alt="Pokémon Cristal en un cartucho azul translúcido, entre uno rojo y uno plateado"></p>

### La imagen de la etiqueta

En **Ajustes › Juegos › Cartucho o disco** se cambia de una vez la imagen de todos los cartuchos o discos de un sistema.
El grupo solo aparece si la lista o el escaparate los enseñan. Desde las opciones de un sistema se llega con
**Caja, cartucho y etiqueta**.

| Opción | Valores | Qué hace |
| --- | --- | --- |
| Sistema | Tus sistemas | Cuál se ajusta. De entrada, el que tenías delante; en Favoritos y en las colecciones, el del juego elegido. |
| Imagen de la etiqueta | Real o carátula (por defecto), Carátula, Imagen mixta, Captura, Pantalla de título, Marquesina, Caja 3D, Fan art, Contraportada | Elige la imagen de la etiqueta. Aparte de las dos primeras, solo salen las que tengas de ese sistema. |
| Llenar la etiqueta | Activado o desactivado | Activado, la imagen llena la etiqueta, aunque se recorte; desactivado, se ve entera. Solo en sistemas de cartucho. |
| Posición | Tumbado, De pie | Gira un cartucho apaisado. |
| Solo este juego | — | Abre el cuadro del juego elegido en la lista, si es de ese sistema: mira [un cartucho a tu medida](#un-cartucho-a-tu-medida). |

El juego que tenga etiqueta propia la conserva, y al que le falte la imagen elegida se le pone la etiqueta real o la
carátula. La foto real de un cartucho (`physicalmedia`) solo sale con la opción por defecto: si eliges otra imagen,
va en el cartucho dibujado.

K'Os también puede descargar la pegatina escaneada de cada juego: mira
[etiquetas reales de cartucho](scraper.md#etiquetas-reales-de-cartucho).

### Un cartucho a tu medida

Cada juego puede tener su propio color, acabado y etiqueta. Mantén pulsado **Y** sobre él en la lista para abrir su
cuadro, **Este cartucho**; funciona en los sistemas de cartucho, con los juegos que no se muestran con una foto real. En
los demás, mantener **Y** lleva a **Ajustes › Juegos**.

| Opción | Valores |
| --- | --- |
| Color de la carcasa | Automático o uno de 16 colores |
| Acabado | Automático, Liso, Purpurina, Translúcido o Translúcido con purpurina |
| Imagen de la etiqueta | Por defecto, o bien Etiqueta propia, Etiqueta real, Imagen mixta, Captura, Pantalla de título, Marquesina, Caja 3D, Fan art o Contraportada, si el juego las tiene |
| Imagen propia | Elegir un archivo…: cualquier imagen de la consola |
| Restablecer | Volver a automático; pide **A** dos veces |

Cada cambio se ve al momento. La etiqueta Por defecto es la que tenga elegida el sistema: de entrada, la etiqueta
real o la carátula.

La imagen que elijas en **Imagen propia** se copia a una carpeta `labels` y se queda guardada:
`ES-DE/downloaded_media/<sistema>/labels/`, o `Roms/<sistema>/labels/` si la carátula del juego sale de `.media`.
También puedes dejar ahí imágenes con el nombre de la ROM y elegirlas como Etiqueta propia.

### Placas recreativas

En las recreativas, la imagen que ScreenScraper llama soporte físico es una foto del mueble entero, así que K'Os ni la
usa ni la descarga. En Arcade, CPS, CPS-1, CPS-2, CPS-3, Naomi y Naomi 2 dibuja siempre su propio soporte con la
carátula.

<p align="center"><img src="../soporte-cps1.png" width="620" alt="Cajas de placa de CPS-1, verdes, con la carátula de cada juego"></p>

## Vídeos

Si tu colección tiene vídeos (`videos` de ES-DE), el del juego elegido se reproduce tras una breve espera. K'Os
también puede descargarlos si marcas Vídeos: mira [qué descarga](scraper.md#qué-descarga).

La espera se elige en **Ajustes › Juegos › Vídeos de los juegos**: Apagados, Al momento o a los 1, 2, 3, 5 o 10
segundos. Por defecto son 2 segundos; en una tele vienen apagados.

- **En la lista**, el vídeo va en el sitio de la carátula; en un cartucho o un disco, en la etiqueta, y también en las fotos reales de cartuchos.
- **Con dos pantallas**, se reproduce en el escaparate.
- **En el carrusel 3D** no hay vídeo.

**Ajustes › Juegos › Sonido de los vídeos** los silencia. A pantalla completa suenan siempre, pero mientras suena la
música de K'Os ningún vídeo tiene sonido.

Para ver uno a pantalla completa, pulsa **X** sobre el juego, que abre su ficha, y otra vez **X**; se cierra con
**A**, **B** o **X**. Con dos pantallas, los vídeos de Nintendo DS se reparten: la pantalla superior, arriba, y la
inferior, abajo.

## Al abrir un juego

Cuando pulsas **A** sobre un juego, K'Os tapa el arranque del emulador con una animación.

- **Con cartucho**, todo lo demás se apaga, el cartucho da una vuelta y cae en una ranura que asoma abajo, hasta que encaja con un chasquido. Al volver, suena otro al sacarlo.
- **Con disco**, en vez de la vuelta, el disco coge velocidad.
- **Con carátulas o cajas**, sin cartucho que enseñar, la pantalla se cierra en círculo.

Los sonidos se quitan en **Ajustes › Juegos › Sonido del cartucho**.

Con el [menú en el juego activado](playing.md#cómo-activar-el-menú) y Android 11 o superior, el emulador empieza a
cargar por debajo en cuanto pulsas **A**. Cuando el cartucho encaja, el juego ya está en pantalla (en torno a 1,3
segundos con RetroArch en una Retroid Pocket Classic) y la animación se funde con él. Con las carátulas, la pantalla
sigue en negro hasta que el juego está delante y entonces se deshace en baldosas.

Sin el menú, o con un Android anterior, la pantalla se cierra en círculo para tapar el arranque. En los dos casos, se
abre en círculo cuando vuelves.

Con el menú activado, si había otro juego abierto, K'Os hace el cambio sin que lo veas. El de RetroArch lo cierra, y
queda guardado donde estaba si tienes activado **Seguir donde lo dejaste**; cuando WatermelonDS pregunta si quieres
cambiar de juego, contesta por ti, en la pantalla principal.

> [!WARNING]
> En WatermelonDS, al abrir otro juego se pierde lo que no hayas guardado.

## Ficha del juego

La ficha reúne lo que se sabe de un juego. Se abre con **X** sobre él en la lista.

Enseña la imagen, el título y, si están en el `gamelist.xml` de ES-DE, el año, el género, el desarrollador, el editor,
los jugadores, la valoración y la descripción, además del tiempo que le has jugado. Sin esa información, lo dice y sugiere descargarla con el scraper de
ES-DE.

| Botón | Qué hace |
| --- | --- |
| **A** | Jugar |
| **↑ ↓** | Desplazar la descripción |
| **X** | Ver el vídeo o la carátula a pantalla completa |
| **Y** | Más: todo lo que se puede hacer con el juego y su lista, con el botón que lo hace desde ella |
| **B** | Volver a la lista |

K'Os lee estos datos la primera vez que abres una ficha de cada sistema, así que no frenan la lectura de la
biblioteca.

El tiempo jugado va desde que abres el juego hasta que vuelves a K'Os, sin contar los ratos con la pantalla apagada y
con un máximo de doce horas seguidas. Con el [menú en el juego activado](playing.md#cómo-activar-el-menú) y una sola
pantalla, tampoco cuenta mientras hay otra app delante, y si cierras el juego en RetroArch, cuenta solo hasta ese
momento. En los demás casos, el rato que pases en otras apps antes de volver a K'Os se suma. Se guarda solo en el aparato.

### Ocultar un juego

En la ficha, **Y** › **Ocultar este juego** lo quita de las listas, la búsqueda, los recientes, los favoritos y el juego
al azar, tras pedir confirmación. No borra ni mueve ningún archivo. Para que vuelva, desmárcalo en
**Ajustes › Biblioteca › Juegos ocultos**.

<p align="center"><img src="../ficha-buscar-2.png" width="620" alt="La ficha de Advance Wars 2 con sus datos y su descripción, y la pantalla de búsqueda con el teclado y los resultados"></p>

## Buscar un juego

La búsqueda encuentra un juego por su nombre entre todos tus sistemas, menos los ocultos. Mantén pulsado **SELECT**
en la lista de sistemas o en la de juegos, o pulsa **Y** en los recientes.

Escribe parte del título con el teclado de K'Os; las tildes y las mayúsculas dan igual. Elige un resultado y K'Os te
lleva a él en la lista de su sistema, listo para jugar con **A**.

| Botón | Qué hace |
| --- | --- |
| **Cruceta** | Moverte por el teclado; **→** más allá del borde derecho pasa a los resultados y **←** vuelve |
| **A** | Escribir la tecla o elegir el resultado marcado |
| **X** | Borrar |
| **Y** | Poner un espacio |
| **L1 / R1** | Subir o bajar siete filas en los resultados |
| **START** | Abrir el primer resultado de lo que has escrito |
| **B** | Cancelar |

## Juegos recientes

**SELECT** en la lista de sistemas enseña los diez últimos juegos que has abierto, de cualquier sistema, incluidas las
apps de tus sistemas de apps y sin contar los sistemas ocultos.

Cada uno lleva la foto del momento en que lo cerraste (en RetroArch, con **Seguir donde lo dejaste** activado; si no,
su carátula). Con el menú en el juego activado y Android 11 o superior, la foto crece hasta convertirse en el juego,
justo donde estaba. Mira [seguir donde lo dejaste](playing.md#seguir-donde-lo-dejaste).

| Botón | Qué hace |
| --- | --- |
| **A** | Seguir jugando |
| **← →** | Elegir juego |
| **L1 / R1** | Ir al primero o al último |
| **Y** | Buscar un juego |
| **B** o **SELECT** | Volver |

Si aún no has jugado a nada, **SELECT** abre directamente la búsqueda.

## Favoritos y colecciones

Una colección es una tarjeta de la lista de sistemas que reúne juegos de cualquier sistema.

Pulsa **SELECT** sobre un juego para marcarlo como favorito o para quitarle la marca. Los marcados forman solos la
colección Favoritos, la primera de la lista de sistemas. Detrás van tus colecciones y tus sistemas de apps, por delante
de los demás sistemas.

Para crear una colección:

1. Entra en **Ajustes › Biblioteca › Nueva colección**.
2. Escribe el nombre y pulsa **START**.
3. Busca los juegos con el teclado, pasa a la lista con **→**, márcalos con **A** y pulsa **B** cuando termines.

Cada juego se abre con el emulador de su sistema. Con **Y** sobre una colección cambias su nombre, sus juegos o su
color, o la borras. Para borrarla hay que pulsar **A** dos veces, y los juegos no se tocan.
La última fila, **Ajustes de K'Os**, abre los ajustes.

## Sistemas de apps

Un sistema de apps es una tarjeta con aplicaciones de Android en lugar de juegos, por ejemplo una de *Ports*.

Se crea en **Ajustes › Biblioteca › Nuevo sistema de apps**: escribes el nombre y marcas las apps. Cada una sale con su
icono en grande y se abre como un juego; si mantienes pulsado **Y** sobre ella, le pones una imagen propia.
Mantener pulsado **X** abre **Más**, con todo lo que se puede hacer con la app y su lista.

Igual que en las colecciones, con **Y** sobre la tarjeta cambias su nombre, sus apps o su color, o la borras.

## Música

K'Os tiene un reproductor de música, al final de la lista de sistemas, para las canciones que guardes en el aparato.

Ponlas en una carpeta `Music`, `Musica` o `Música` en la raíz de la memoria interna, de la tarjeta SD o de un USB; las
subcarpetas también se leen. Reproduce `mp3`, `ogg`, `flac`, `m4a`, `opus`, `wav` y `aac`.

El reproductor enseña la carátula (la incrustada o una imagen `cover`, `folder`, `front` o `album` de la carpeta), las
etiquetas y el progreso, y tiene orden aleatorio.

La música sigue sonando mientras te mueves por K'Os, con una pequeña cápsula arriba que dice qué canción suena o que
está en pausa. Se para cuando un juego u otra app ocupa la pantalla, o la consola se duerme, y continúa al volver. Con
dos pantallas, un juego abierto en la otra no la interrumpe.

| Botón | Qué hace |
| --- | --- |
| **↑ ↓** | Elegir canción |
| **L1 / R1** | Saltar diez canciones |
| **A** | Reproducir o pausar, o poner la canción elegida |
| **← →** | Canción anterior o siguiente |
| **X** | Activar o quitar el orden aleatorio |
| **Y** | Volver a buscar música |
| **START** | Abrir el ecualizador |
| **B** o **SELECT** | Volver |
| **SELECT** mantenido | Ver en la leyenda los demás botones |

El ecualizador tiene nueve preajustes (Plano, Graves, Agudos, Rock, Pop, Jazz, Electrónica, Voces y Manual) y cinco
bandas, de 60 Hz a 14 kHz, de hasta ±12 dB. **L1 / R1** cambian de preajuste, **← →** eligen banda, **↑ ↓** la suben
o la bajan, y **B** o **START** lo cierran y guardan los cambios.
