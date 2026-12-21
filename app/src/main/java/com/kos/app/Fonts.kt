package com.kos.app

import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontSynthesis
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight

/** Una fuente de un solo peso: sirve para todos. */
private fun single(id: Int) = FontFamily(Font(id))

/** Una fuente variable en el eje de peso: normal, medio y negrita de verdad. Los pesos más altos usan la negrita. */
@OptIn(ExperimentalTextApi::class)
private fun variable(id: Int) = FontFamily(
    listOf(FontWeight.Normal, FontWeight.Medium, FontWeight.Bold).map { weight ->
        Font(id, weight, variationSettings = FontVariation.Settings(FontVariation.weight(weight.weight)))
    },
)

/**
 * Tipografía de toda la interfaz: la del sistema o una de diez fuentes libres (SIL Open Font License 1.1) que van en el
 * APK. Se guarda por su nombre. Los nombres de las fuentes son nombres propios: no se traducen. [scale] encoge el
 * tamaño de las muy anchas para que los textos sigan cabiendo.
 */
enum class FontPick(private val title: String?, val family: FontFamily, val scale: Float = 1f) {
    System(null, FontFamily.SansSerif),
    Poppins("Poppins", single(R.font.poppins_extrabold)),
    RussoOne("Russo One", single(R.font.russo_one)),
    LilitaOne("Lilita One", single(R.font.lilita_one)),
    Righteous("Righteous", single(R.font.righteous)),
    TitanOne("Titan One", single(R.font.titan_one)),
    Bungee("Bungee", single(R.font.bungee), 0.85f),
    Audiowide("Audiowide", single(R.font.audiowide), 0.92f),
    Baloo2("Baloo 2", variable(R.font.baloo_2)),
    Orbitron("Orbitron", variable(R.font.orbitron), 0.9f),
    PressStart2P("Press Start 2P", single(R.font.press_start_2p), 0.7f);

    /** La del sistema falsea la negrita como siempre; las demás traen la suya o tienen un solo peso, y no se emborronan. */
    val synthesis: FontSynthesis get() = if (this == System) FontSynthesis.All else FontSynthesis.None

    val label: String get() = title ?: S.FONT_SYSTEM.s
}
