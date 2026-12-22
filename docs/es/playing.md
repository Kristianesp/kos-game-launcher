# Jugar

[← README](../../README.es.md) · [English](../en/playing.md) · **Español**

Qué puedes hacer con un juego ya en marcha: el menú que se abre encima, los atajos de RetroArch, cómo seguir
donde lo dejaste y cómo se ve la imagen.

## Menú en el juego

**SELECT + START** abre el menú de K'Os encima del juego, que se queda en pausa detrás. Con RetroArch y otros
emuladores tienes que [activarlo](#cómo-activar-el-menú) una vez; los juegos con
[núcleo integrado](#con-un-núcleo-integrado) lo tienen desde el principio.

<p align="center"><img src="../menu-juego-2.png" width="620" alt="Menú en el juego sobre una partida en pausa, con Turbo elegido en ×4 y las filas para guardar y cargar, ajustar la imagen, reiniciar y salir"></p>

Lo que ofrece el menú depende de dónde se esté ejecutando el juego.

| Opción | RetroArch | Otros emuladores | Núcleos integrados |
| --- | --- | --- | --- |
| Continuar | Sí | Sí | Sí |
| Guardar estado | Ranura rápida | — | Cuatro ranuras |
| Cargar estado | Ranura rápida | — | Cuatro ranuras |
| Turbo o velocidad | ×1 o ×4 | — | ×1, ×2 o ×3 |
| Disco | — | — | Juegos multidisco |
| Filtro de pantalla | Sí | — | Sí |
| Encuadre | Sí | — | — |
| Opciones del núcleo | — | — | Si tiene |
| Reiniciar juego | Sí | Sí | Sí |
| Salir a K'Os | Sí | Sí | Sí |

- **Continuar**, o **B**, te devuelve al juego. **Reiniciar juego** lo empieza otra vez desde el principio.
- **Guardar estado** y **Cargar estado** usan en RetroArch la ranura de guardado rápido.
- **Turbo** pone el juego a cuatro veces su velocidad, para saltarte esperas; el menú marca ×4 mientras está
  puesto. Cada juego arranca a velocidad normal.
- **← →** cambian el valor de la opción elegida.
- **Los cambios de imagen** en RetroArch se aplican al volver al juego, sin reiniciarlo. Si pones o quitas el
  marco o un filtro que sea una [capa](#filtros-y-encuadre), o cambias el encuadre en recreativas y sistemas 3D, **Reiniciar juego** pasa a ser **Aplicar cambios**,
  que reabre el juego en el mismo punto en un par de segundos.
- **Salir a K'Os** te devuelve al lanzador. En RetroArch cierra el juego y conserva el punto si tienes activado
  [seguir donde lo dejaste](#seguir-donde-lo-dejaste); los demás emuladores pueden
  [quedarse suspendidos](#límites-conocidos).

Con RetroArch y otros emuladores, si mantienes los dos botones alrededor de un segundo sales directamente, sin
pasar por el menú. Con un núcleo integrado solo se abre el menú.

### Con un núcleo integrado

Los juegos con [núcleo integrado](emulators.md#núcleos-integrados) se ejecutan dentro de K'Os y tienen su propio
menú, que no necesita ningún permiso. Se abre de cualquiera de estas formas:

- **SELECT + START** en el mando.
- **SELECT** mantenido unos 0,8 segundos.
- **ATRÁS** en el mando a distancia de la tele.

<p align="center"><img src="../menu-integrado.png" width="620" alt="Menú de un juego de NES con núcleo integrado: guardar estado, velocidad, filtro, pantalla, opciones del núcleo, reiniciar y salir"></p>

Esto es lo que cambia respecto al menú de RetroArch:

- **Cuatro ranuras de estado**, que se eligen con **← →**. **Cargar estado** aparece cuando alguna tiene algo.
- **Disco** cambia de disco en los juegos que tienen más de uno.
- **Filtro de pantalla** cambia al momento, sin reabrir el juego. Son [los mismos](#filtros-y-encuadre) que con RetroArch.
- **Marco propio**, en los ajustes de pantalla, rodea el juego con una imagen tuya: un PNG con el hueco transparente en
  `RetroArch/kos/marcos/`, con el id del sistema por nombre (`gba.png`, `gbc.png`). K'Os no trae ninguno.
- **Opciones del núcleo** son los ajustes propios del núcleo, que se recuerdan para cada uno. Cuando hay muchas
  (PlayStation tiene unas sesenta) salen agrupadas por categorías, y en las listas basta con mantener la cruceta
  para seguir avanzando.

<p align="center"><img src="../tubo-crt.png" width="620" alt="Un juego de NES con el filtro Tubo CRT en una tele a 1080p, y al lado un detalle ampliado donde se ven las líneas"></p>

*El filtro Tubo CRT en una tele a 1080p; a la derecha, un detalle ampliado.*

Con Android 10 o posterior, un segundo mando juega como jugador 2, hasta un máximo de cuatro jugadores. Lo que
hace el mando a distancia durante la partida está en la [guía de Android TV](android-tv.md#mando-a-distancia).

La partida guardada del juego se escribe cada 30 segundos mientras juegas. Dónde quedan las partidas y los
estados se explica en [partidas, estados y BIOS](emulators.md#partidas-estados-y-bios).

Al salir también se guarda el punto exacto, y al volver a abrir el juego K'Os pregunta si quieres
**Continuar donde lo dejaste** o **Empezar de cero**.

## Cómo activar el menú

Solo lo necesitan RetroArch y los demás emuladores. Android únicamente deja que una app vea los botones mientras
otra está delante a través de un servicio de accesibilidad, y ese permiso tienes que darlo a mano.

<p align="center"><img src="../aviso-menu.png" width="620" alt="Aviso de K'Os para activar el menú en el juego, con los botones A Activar y B Ahora no"></p>

1. Pulsa **A** cuando K'Os te lo ofrezca, la primera vez que lo abres (en una tele no lo hace). También puedes ir
   a **Ajustes › Al jugar › Menú en el juego**. Se abre la pantalla de accesibilidad de Android.
2. Activa **K'Os** en la lista y acepta el aviso.
3. Si Android dice que el ajuste está restringido (Android 13 o posterior, con un APK instalado a mano), abre la
   *Información de la aplicación* de K'Os, pulsa **⋮ → Permitir ajustes restringidos** y repite el paso 2.

### Si K'Os no sale en la lista

Pasa en la Retroid Pocket Classic, cuya pantalla de accesibilidad no enseña las apps instaladas. Puedes jugar con
el [menú del propio RetroArch](#jugar-sin-activarlo) sin hacer nada. Si prefieres el de K'Os, actívalo una vez
desde un ordenador:

1. En la consola, activa la *Depuración USB* en las opciones de desarrollador y conéctala por USB.
2. En el ordenador, con [ADB](https://developer.android.com/tools/releases/platform-tools), ejecuta:

   ```
   adb shell pm grant com.kos.app android.permission.WRITE_SECURE_SETTINGS
   ```

3. En K'Os, entra en **Ajustes › Al jugar › Menú en el juego** y pulsa **A**: se activa al momento.

Con ese permiso, en Android 11 o posterior, K'Os además vuelve a activar el menú por su cuenta cuando Android lo
apaga tras forzar el cierre de la app. No lo usa para nada más, no toca los otros servicios de accesibilidad y, si
desactivas el menú a mano, no lo vuelve a encender. Al desinstalar K'Os, el permiso desaparece.

### Para qué se usa el permiso

El servicio hace lo que K'Os no puede hacer desde fuera del emulador:

- **Vigila** SELECT, START y qué aplicación está delante. El menú solo se abre sobre un juego que hayas abierto
  desde K'Os.
- **Dibuja** la [animación de apertura](library.md#al-abrir-un-juego) por encima del emulador, con Android 11 o
  posterior.
- **Toca la pantalla** en puntos invisibles de las esquinas de RetroArch, para guardar, cargar, poner el turbo,
  cambiar la imagen o salir, y para responder a WatermelonDS cuando pregunta al abrir otro juego.

Nunca se queda con una pulsación, no lee la pantalla y no envía nada a ningún sitio. Puedes desactivarlo cuando
quieras en los ajustes de accesibilidad de Android.

### Jugar sin activarlo

Si no lo activas, o K'Os no sale en la lista, no tienes que configurar nada más.

- **En RetroArch**, **SELECT + START** abre su propio menú para guardar, cargar, reiniciar o salir, y
  **SELECT + X** cierra el juego.
- **En los demás emuladores**, sal del juego desde su menú.

## Atajos en RetroArch

Son combinaciones de botones que atiende el propio RetroArch. K'Os las escribe, cada vez que abres un juego, en
la configuración que mantiene para esa carpeta de juegos dentro de `RetroArch/config`.

| Combinación | Con el menú activado | Sin él |
| --- | --- | --- |
| **SELECT + START** | Menú de K'Os | Menú de RetroArch |
| **SELECT + R1** | Guardar estado | Guardar estado |
| **SELECT + L1** | Cargar estado | Cargar estado |
| **SELECT + X** | Menú rápido de RetroArch (aspecto, shaders, trucos…) | Cierra el juego |

Si tienes una configuración propia (*override*) o un preajuste de shader tuyo para una carpeta de juegos, K'Os no
los toca y ahí no añade los atajos.

La partida guardada del propio juego se vuelca a la memoria de la consola cada pocos segundos, así que al salir
desde el menú no se pierde nada. Los juegos abiertos desde K'Os no enseñan los avisos de RetroArch (guardado,
cargado, configuración…).

## Modo rendimiento

**Ajustes › Al jugar › Modo rendimiento** aparta todo lo demás al abrir un juego: K'Os para sus descargas y su música y
suelta las imágenes que tenía en memoria. RetroArch reparte el trabajo y va más fluido, con algo más de retardo al pulsar
los botones, aunque **Botones más rápidos** esté encendido. Los núcleos integrados pintan a 720 líneas con los
filtros que más cuestan (sin ellos, a resolución completa) y quitan los extras que más cuestan, salvo los que hayas elegido tú.

Son tres valores: Automático, que en una consola lo deja apagado y en una [tele](android-tv.md) lo enciende; Encendido y
Apagado.

## Seguir donde lo dejaste

Al salir de un juego de RetroArch se guarda el punto exacto en el que estabas, y al abrirlo otra vez continúas
ahí. Viene activado.

Para que funcione, RetroArch tiene que cerrar bien el juego, que es lo que ocurre cuando sales:

- desde el menú de K'Os (**SELECT + START**);
- con **SELECT + X**, si el menú no está activado;
- desde el menú del propio RetroArch.

**Reiniciar juego**, en el menú de K'Os, empieza desde el principio. Tus ranuras de guardado no se tocan.

Un estado más antiguo que la partida guardada del juego no se carga, para que no pise lo que guardaste después.

Los [juegos recientes](library.md#juegos-recientes) enseñan una foto de ese momento. Todo esto se desactiva en
**Ajustes › Al jugar › Seguir donde lo dejaste**.

## Filtros y encuadre

El filtro pone un efecto de pantalla sobre el juego y el encuadre decide cómo encaja la imagen en la pantalla. El
filtro es uno por sistema y vale igual con RetroArch que con un [núcleo integrado](#con-un-núcleo-integrado): si
cambias de emulador, sigue puesto. Se elige en las opciones del sistema (**Y**) o en el
[menú en el juego](#menú-en-el-juego). El encuadre es solo de RetroArch.

<p align="center"><img src="../filtros-2.png" width="620" alt="La pantalla de título de Sonic 2 sin filtro, con CRT y con LCD, y debajo un detalle ampliado de cada una"></p>

*El mismo fotograma capturado en la consola con cada filtro (sin filtro, CRT y LCD); abajo, un detalle
ampliado.*

Hay once filtros:

| Opción | Qué hace |
| --- | --- |
| Ninguno | Sin efecto. Es el predeterminado. |
| CRT | Líneas de barrido y máscara de fósforo. |
| LCD | Rejilla de píxeles. |
| Nítido | Píxeles limpios, con el borde justo de suavizado. |
| Suavizado | Imagen sin píxeles marcados. |
| Líneas CRT | Líneas de barrido, sin más. *Capa.* |
| zFast CRT, CRT-Pi, CRT EasyMode | Tres imitaciones clásicas de una tele de tubo, de más ligera a más pesada. |
| Rejilla ligera | Líneas y columnas de un tubo o, en las portátiles, los píxeles de su pantalla. *Capa.* |
| Tubo CRT | Fósforo de colores, líneas, esquinas redondas y bordes en penumbra. *Capa.* |

Los marcados como *capa* son una imagen fija encima del juego, que casi no gasta. En RetroArch esa imagen se carga al
abrir, así que ponerla o quitarla desde el menú del juego pide **Aplicar cambios**.

Y cuatro encuadres:

| Opción | Qué hace |
| --- | --- |
| Original | La forma original del sistema. Es el predeterminado. |
| Píxel perfecto | Píxeles exactos, a escala entera. |
| Píxel perfecto con marco | Escala entera, con un marco alrededor de la imagen. |
| Estirada a toda la pantalla | Llena la pantalla entera. |

No todos los sistemas los admiten todos:

| Sistemas | Filtros | Encuadre |
| --- | --- | --- |
| Game Boy, Game Boy Color, Game Boy Advance, NES, Super Nintendo, Master System, Mega Drive, Game Gear, 32X, PC Engine / TurboGrafx-16, Neo Geo, Neo Geo Pocket Color | Todos | Los cuatro |
| Arcade, CPS, CPS-1, CPS-2 y CPS-3 | Todos (el Tubo CRT, con un shader) | Todos menos el del marco |
| Nintendo 64, PlayStation, Dreamcast, Naomi, Naomi 2 y Atomiswave | Ninguno, Líneas CRT, Rejilla ligera y Tubo CRT | Original o Estirada a toda la pantalla |
| Los demás sistemas con RetroArch (Nintendo DS…) | — | Original o Estirada a toda la pantalla |

Con un núcleo integrado están los once en cualquier sistema. Los emuladores independientes se ajustan desde sus
propios menús.

CRT y LCD son dos shaders ligeros de una sola pasada, escritos para K'Os ([lo que cuestan](#cómo-funciona)). Las
líneas del CRT se adaptan a la resolución de cada pantalla, así que salen parejas también en las pequeñas.

En las mismas opciones, **Color del marco** elige si los marcos se pintan Con color, que es lo predeterminado, o en Negro
puro, que evita que se queden marcados en las pantallas OLED. Vale para todos los sistemas y solo sale en los que usan
un marco.

K'Os guarda tu elección como configuración de RetroArch por carpeta de contenido, con versión para OpenGL y para
Vulkan. Marca los archivos que escribe y nunca toca una configuración que hayas hecho tú.

## Botones más rápidos

Con esta opción el juego responde a los botones un fotograma antes. En las consolas 2D y las placas recreativas
(Arcade y CPS), RetroArch va un fotograma por delante de lo que pulsas (*preemptive frames*, un solo fotograma).

Solo repite trabajo cuando pulsas algo, así que gasta muy poco: en una AYN Thor no se nota en SNES ni en Mega
Drive y sube un 12 % el uso de CPU en Game Boy Advance.

Viene activada. Se apaga en **Ajustes › Al jugar › Botones más rápidos**.

## Cómo funciona

Android no deja que una app pulse botones en otra, y RetroArch para Android no admite órdenes desde fuera. Lo que
sí puede hacer un servicio de accesibilidad es tocar la pantalla, así que K'Os le pone a RetroArch una capa táctil
invisible con cinco zonas diminutas y las toca por ti. Si tocas justo ahí con el dedo, pasa lo mismo.

| Esquina | Qué hace |
| --- | --- |
| Arriba a la izquierda | Guarda el estado. |
| Arriba a la derecha | Carga el estado. |
| Abajo a la izquierda | Vuelve a cargar la imagen. |
| Abajo a la derecha | Pone o quita el turbo. |
| Abajo a la izquierda, junto a la de la imagen | Sale. Pide dos toques seguidos con el menú activado y uno sin él. |

El filtro y el encuadre son un shader: K'Os escribe el nuevo y le pide a RetroArch que lo cargue, por eso cambian
en vivo. En los sistemas de resolución conocida, es el propio shader el que encaja la imagen en la pantalla. Cuesta
muy poco: en SNES, la GPU de una Retroid Pocket Classic pasa de un 9 % sin filtro a un 12 % con LCD y un 17 % con
CRT.

**Aplicar cambios** guarda la partida en un estado aparte, reabre RetroArch con la imagen nueva y la carga sola;
tu guardado rápido queda como estaba. Necesita que RetroArch guarde sus estados en la carpeta habitual
(`RetroArch/states`). Si no, depende de **Seguir donde lo dejaste**, y con eso desactivado el juego empieza desde
el principio.

## Límites conocidos

Esto es lo que K'Os no puede hacer con los juegos que se abren en otros emuladores. RetroArch se cierra de
verdad al salir desde el menú; los emuladores independientes, no siempre.

- **El botón de inicio.** Si sales así de un juego de RetroArch, el juego se queda detrás y tu punto se guarda
  cuando abres otro juego de RetroArch. Si antes se apaga la consola, se conserva lo guardado dentro del juego.
- **Desde Android 14** ninguna app normal puede cerrar otra, así que los emuladores independientes se quedan
  suspendidos en segundo plano, sin gastar CPU, hasta que Android necesita la memoria o abres otro juego con ellos.
- **Hasta Android 13** K'Os los cierra, salvo en algunas consolas (como la AYN Thor) que no lo permiten.
- **Sus propios menús.** En los emuladores independientes, los estados guardados, seguir donde lo dejaste, el
  turbo y las opciones de imagen se manejan desde ellos mismos: no dejan que otra app los active.
