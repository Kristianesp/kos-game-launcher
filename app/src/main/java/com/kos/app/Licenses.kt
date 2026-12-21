package com.kos.app

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Una línea de la pantalla de licencias: quién, con qué licencia y de dónde sale. [license] va tal cual salvo que sea
 * null: entonces es una licencia propia de uso no comercial ([S.LICENSE_NON_COMMERCIAL], traducida). [core] y [font]
 * dicen de qué núcleo integrado o tipografía es, para enseñar si viene en el APK y para las pruebas. [modified] marca lo
 * que K'Os lleva cambiado respecto al original ([S.LICENSE_MODIFIED]).
 */
internal class LicenseEntry(
    val name: String, val license: String?, val source: String, val core: String? = null, val font: FontPick? = null,
    val modified: Boolean = false,
)

/** Dónde está el código de K'Os: lo pide la GPLv3 y cierra la lista. */
internal const val KOS_SOURCE = "https://github.com/Kristianesp/kos-game-launcher"

private fun core(core: String, license: String?, source: String) = LicenseEntry(CORE_NAMES[core] ?: core, license, source, core = core)

private fun font(font: FontPick, holder: String) = LicenseEntry(font.label, "SIL OFL 1.1", holder, font = font)

/** Todo lo de otros que lleva o puede bajar K'Os, en el orden en que se enseña. Solo nombre, licencia y origen. */
internal val LICENSES: List<LicenseEntry> = listOf(
    LicenseEntry("K'Os Game Launcher", "GPLv3", KOS_SOURCE),
    // Versión propia del motor (0.14.0 con el parche de engine/libretrodroid-kos.patch): contexto GLES y filtros CRT.
    LicenseEntry("LibretroDroid 0.14.0 (K'Os)", "GPLv3", "https://github.com/Swordfish90/LibretroDroid", modified = true),
    // Va enlazada dentro de la biblioteca nativa de LibretroDroid.
    LicenseEntry("Oboe", "Apache-2.0", "https://github.com/google/oboe"),
    // Filtros CRT portados al motor (engine/), cada uno con su cabecera de autoría en el código.
    LicenseEntry("zfast-crt (Greg Hogan, SoltanGris42)", "GPLv2+", "https://github.com/libretro/glsl-shaders/blob/master/crt/shaders/zfast_crt.glsl"),
    LicenseEntry("crt-pi (davej)", "GPLv2+", "https://github.com/libretro/glsl-shaders/blob/master/crt/shaders/crt-pi.glsl"),
    LicenseEntry("crt-easymode (EasyMode)", "GPL", "https://github.com/libretro/glsl-shaders/blob/master/crt/shaders/crt-easymode.glsl"),
    // Núcleos libretro, ya compilados por LemuroidCores 1.17.0. Los de licencia no comercial no van nunca en el APK.
    core("mgba", "MPL-2.0", "https://github.com/mgba-emu/mgba"),
    core("fceumm", "GPLv2", "https://github.com/libretro/libretro-fceumm"),
    core("gambatte", "GPLv2", "https://github.com/libretro/gambatte-libretro"),
    core("pcsx_rearmed", "GPLv2", "https://github.com/libretro/pcsx_rearmed"),
    core("swanstation", "GPLv3", "https://github.com/libretro/swanstation"),
    core("mednafen_pce_fast", "GPLv2", "https://github.com/libretro/beetle-pce-fast-libretro"),
    core("snes9x", null, "https://github.com/libretro/snes9x"),
    core("genesis_plus_gx", null, "https://github.com/libretro/Genesis-Plus-GX"),
    core("fbneo", null, "https://github.com/libretro/FBNeo"),
    // Tipografías: el texto de cada licencia está en licenses/fonts del repositorio.
    font(FontPick.Poppins, "© 2020 The Poppins Project Authors"),
    font(FontPick.RussoOne, "© 2011-2012 Jovanny Lemonad"),
    font(FontPick.LilitaOne, "© 2011 Juan Montoreano"),
    font(FontPick.Righteous, "© 2011 Brian J. Bonislawsky DBA Astigmatic (AOETI)"),
    font(FontPick.TitanOne, "© 2011 Rodrigo Fuenzalida"),
    font(FontPick.Bungee, "© 2023 The Bungee Project Authors"),
    font(FontPick.Audiowide, "© 2012 Brian J. Bonislawsky DBA Astigmatic (AOETI)"),
    font(FontPick.Baloo2, "© 2019 The Baloo 2 Project Authors"),
    font(FontPick.Orbitron, "© 2018 The Orbitron Project Authors"),
    font(FontPick.PressStart2P, "© 2012 The Press Start 2P Project Authors"),
    // Bibliotecas de app/build.gradle.kts y lo que arrastran al APK (releaseRuntimeClasspath).
    LicenseEntry("AndroidX, Jetpack Compose", "Apache-2.0", "https://developer.android.com/jetpack/androidx"),
    LicenseEntry("Kotlin, kotlinx.coroutines", "Apache-2.0", "https://github.com/JetBrains/kotlin"),
    LicenseEntry("Coil", "Apache-2.0", "https://github.com/coil-kt/coil"),
    LicenseEntry("OkHttp, Okio", "Apache-2.0", "https://github.com/square/okhttp"),
    LicenseEntry("AndroidSVG", "Apache-2.0", "https://github.com/BigBadaboom/androidsvg"),
    LicenseEntry("Accompanist Drawable Painter", "Apache-2.0", "https://github.com/google/accompanist"),
    LicenseEntry("Guava ListenableFuture", "Apache-2.0", "https://github.com/google/guava"),
    LicenseEntry("ZXing (core)", "Apache-2.0", "https://github.com/zxing/zxing"),
    LicenseEntry("Apache Commons Compress, IO, Lang, Codec", "Apache-2.0", "https://commons.apache.org"),
    LicenseEntry("XZ for Java", "0BSD", "https://tukaani.org/xz/java.html"),
)

/** Qué pasa en este aparato con el núcleo [core]: en el APK, descargado, por descargar o ausente. */
private fun coreState(context: Context, core: String): S = when {
    CoreStore.installed(context, core) != null -> S.LICENSE_DOWNLOADED
    builtinInstalled(context, core) -> S.LICENSE_BUNDLED
    CoreStore.downloadable(core) -> S.LICENSE_OPTIONAL
    else -> S.LICENSE_ABSENT
}

/**
 * Pantalla de licencias, encima de los ajustes. Sin imágenes: una lista que se desplaza con la cruceta desde
 * MainActivity a través de [state] (también con el dedo), con el tema y la tipografía elegidos.
 */
@Composable
internal fun LicensesScreen(state: LazyListState, accent: Color) {
    val context = LocalContext.current
    // Mirar el APK por dentro no se hace en el hilo de la interfaz: el estado de los núcleos llega un instante después.
    val states by produceState(emptyMap<String, S>()) {
        value = withContext(Dispatchers.IO) { BUILTIN_CORES.associateWith { coreState(context, it) } }
    }
    val shape = RoundedCornerShape(24.dp)
    val back = Panel
    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.86f)).safe(24.dp, 18.dp), contentAlignment = Alignment.Center) {
        Column(
            Modifier.padding(horizontal = 24.dp, vertical = 18.dp).widthIn(max = 760.dp).fillMaxWidth().clip(shape).background(back)
                .background(Brush.verticalGradient(listOf(lerp(back, accent, wash(0.16f, accent)), back)))
                .border(1.dp, Paper.copy(alpha = 0.10f), shape)
                .padding(start = 28.dp, end = 28.dp, top = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            BasicText(S.LICENSES.s.uppercase(), style = text(13, FontWeight.Bold, Muted).copy(letterSpacing = 4.sp))
            Spacer(Modifier.height(12.dp))
            LazyColumn(Modifier.weight(1f, fill = false).fillMaxWidth(), state = state) {
                items(LICENSES) { entry ->
                    Column(Modifier.fillMaxWidth().padding(vertical = 7.dp)) {
                        BasicText(entry.name, style = text(17, FontWeight.Bold))
                        val what = listOfNotNull(
                            entry.license ?: S.LICENSE_NON_COMMERCIAL.s, entry.core?.let { states[it]?.s }, S.LICENSE_MODIFIED.s.takeIf { entry.modified },
                        )
                        BasicText(what.joinToString("  ·  "), style = text(14, color = accent))
                        BasicText(entry.source, style = text(13, color = Muted))
                    }
                }
                item {
                    BasicText(S.LICENSES_SOURCE.s(KOS_SOURCE), style = text(14, FontWeight.Bold), modifier = Modifier.padding(top = 12.dp, bottom = 8.dp))
                }
            }
            Spacer(Modifier.height(12.dp))
            Hints(S.LICENSES_HINTS.s, accent = accent)
        }
    }
}
