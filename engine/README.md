# LibretroDroid K'Os

K'Os juega los núcleos integrados con una versión modificada de
[LibretroDroid](https://github.com/Swordfish90/LibretroDroid) (GPLv3), la etiqueta `0.14.0` con el parche
`libretrodroid-kos.patch` de esta carpeta. El resultado es `app/libs/LibretroDroid-0.14.0-kos2.aar`.

Qué cambia:

- `environment.cpp`: `RETRO_ENVIRONMENT_SET_HW_RENDER` solo acepta contextos OpenGL ES (`OPENGLES2`, `OPENGLES3`,
  `OPENGLES_VERSION`). Si un núcleo pide OpenGL de escritorio o Vulkan, se le dice que no y cae a su camino GLES
  (SwanStation pedía un contexto *core* y se quedaba en negro).
- `shadermanager.cpp/.h`, `ShaderConfig.kt`, `GLRetroView.kt`, `LibretroDroid.java`: tres filtros CRT de una pasada,
  `ShaderConfig.CRTZFast` (zfast-crt, GPLv2+), `ShaderConfig.CRTPi` (crt-pi sin curvatura, GPLv2+) y
  `ShaderConfig.CRTEasyMode` (crt-easymode, GPL). Con más de ~300 líneas, las scanlines se calculan sobre una
  fracción entera de las líneas (unas 240) en vez de apagarse; las máscaras van en píxeles de pantalla.
- `environment.cpp/.h`, `libretrodroidjni.cpp`, `Variable.kt`: opciones del núcleo en formato v1 y v2
  (`GET_CORE_OPTIONS_VERSION` responde 2). `Variable` lleva además `category`, el nombre de la categoría que declara
  el núcleo, y las opciones salen en el orden en que las declara, no por clave.
- `video.cpp/.h`, `libretrodroid.cpp`: antes de pintar el fotograma se deja el estado de OpenGL como lo espera el
  motor (el núcleo puede haberlo cambiado) y el framebuffer de los núcleos que pintan con la GPU sigue el tamaño del
  fotograma que entregan.
- `GLRetroView.kt`, `GLRetroViewData.kt`, `LibretroDroid.java`, `libretrodroid.cpp/.h`, `libretrodroidjni.cpp`:
  `contentFps` (los fotogramas por segundo que declara el núcleo, 0 antes de cargar), `contentAspect` (la proporción de su imagen), `setScreenRefreshRate(hz, refrescos)`
  para seguir los Hz reales de la pantalla (con más de un refresco por fotograma, como un juego de 60 en una de 120 Hz,
  emula una vez y repite el dibujo en los demás: si no, Android enseña algunos antes de tiempo) y `sramRestored` (si el núcleo aceptó el guardado; null si no había). Un fallo en
  algo encargado al hilo de emulación se relanza en quien lo pidió, en vez de dejarlo esperando.
- `audio.cpp/.h`: `audioBufferFrames`, el tamaño del búfer de sonido en fotogramas de vídeo (0, el de siempre).
- `performancehint.cpp/.h`: `performanceHint` cuenta a Android la carga del hilo de emulación (ADPF), donde lo admite.
- `build.gradle`: solo `armeabi-v7a` y `arm64-v8a` (K'Os no lleva x86).

## Compilar

Probado en Windows con Git Bash, JDK 21 (el `jbr` de Android Studio, 21.0.9), Gradle 8.10.2 y AGP 8.4.0 (los del
propio LibretroDroid, sin tocar), NDK 26.1.10909125 y CMake 3.22.1.

```bash
# NDK y CMake (en las cmdline-tools nuevas, sdkmanager usa "/" en vez de ";")
"$LOCALAPPDATA/Android/Sdk/cmdline-tools/latest/bin/sdkmanager.bat" --install "ndk/26.1.10909125" "cmake/3.22.1"

git clone https://github.com/Swordfish90/LibretroDroid.git
cd LibretroDroid
git checkout 0.14.0
git config core.longpaths true        # en Windows, libretro-common tiene rutas muy largas
git -c core.longpaths=true submodule update --init --recursive
git apply ../kos-game-launcher/engine/libretrodroid-kos.patch   # ruta a esta carpeta
echo "sdk.dir=$(cygpath -m "$LOCALAPPDATA/Android/Sdk")" > local.properties

export JAVA_HOME="C:/Program Files/Android/Android Studio/jbr"
./gradlew :libretrodroid:assembleRelease
cp libretrodroid/build/outputs/aar/libretrodroid-release.aar ../kos-game-launcher/app/libs/LibretroDroid-0.14.0-kos2.aar
```

Para regenerar el parche tras cambiar el motor: `git diff 0.14.0 -- libretrodroid > libretrodroid-kos.patch`.

Los shaders son GLSL ES 1.00 dentro de cadenas C++; un shader que no compila deja la pantalla en negro. Antes de
compilar conviene validarlos con `glslang` (Khronos) como `#version 100`, vértice y fragmento enlazados (`glslang -l`).
