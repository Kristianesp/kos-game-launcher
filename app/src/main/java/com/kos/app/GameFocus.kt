package com.kos.app

import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.AudioManager
import android.provider.Settings

// Qué apps de fondo se pueden cerrar para dejarle la memoria al juego ([performanceMode]).

/** Lo que no se cierra nunca. */
class InUse(
    /** El emulador o la app que se va a abrir, y el que sigue detrás con su partida. */
    val games: Set<String> = emptySet(),
    val keyboard: Set<String> = emptySet(),
    /** Lanzadores del sistema. */
    val homes: Set<String> = emptySet(),
    /** Con un servicio de accesibilidad activo. */
    val accessibility: Set<String> = emptySet(),
    /** Otra app está sonando. Android no dice cuál, así que entonces no se cierra ninguna. */
    val sounding: Boolean = false,
)

/** Las de [running] que se pueden cerrar. Las que tienen un servicio en primer plano ya las respeta Android, que solo cierra lo que está en segundo plano. */
fun appsToClose(running: Set<String>, used: InUse): Set<String> =
    if (used.sounding) emptySet() else running - used.games - used.keyboard - used.homes - used.accessibility

/** Paquetes de una lista de componentes de los ajustes de Android («paquete/clase:paquete/clase»). */
fun packagesIn(components: String?): Set<String> =
    components.orEmpty().split(':').map { it.substringBefore('/').trim() }.filterTo(mutableSetOf()) { it.isNotEmpty() && it != "null" }

/** Lo que está en uso ahora. [ownSounds]: cuántos sonidos son del propio K'Os. Mira el sistema: fuera del hilo de la interfaz. */
fun inUse(context: Context, games: Set<String>, ownSounds: Int): InUse {
    val resolver = context.contentResolver
    val homes = runCatching { context.packageManager.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), 0) }.getOrDefault(emptyList())
    // Los chasquidos de la interfaz (los del cartucho al entrar) no son de nadie que esté sonando.
    val sounds = runCatching {
        context.getSystemService(AudioManager::class.java).activePlaybackConfigurations
            .count { it.audioAttributes.contentType != AudioAttributes.CONTENT_TYPE_SONIFICATION }
    }.getOrDefault(0)
    return InUse(
        games = games,
        keyboard = packagesIn(Settings.Secure.getString(resolver, Settings.Secure.DEFAULT_INPUT_METHOD)),
        homes = homes.mapTo(mutableSetOf()) { it.activityInfo.packageName },
        accessibility = packagesIn(Settings.Secure.getString(resolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES)),
        sounding = sounds > ownSounds,
    )
}
