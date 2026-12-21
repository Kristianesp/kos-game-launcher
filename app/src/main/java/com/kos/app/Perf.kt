package com.kos.app

import android.content.Context
import android.content.SharedPreferences

/** «Modo rendimiento» de los ajustes: con él, al abrir un juego todo lo demás se aparta. Se guarda por su nombre. */
enum class PerfMode { Auto, On, Off }

const val PERF_KEY = "perf_mode"

/** Si el modo está en vigor. [PerfMode.Auto] lo enciende solo en las teles; en una consola hay que pedirlo. Lo mira en el aparato, así que vale en cualquier proceso. */
fun performanceMode(context: Context, prefs: SharedPreferences): Boolean =
    when (PerfMode.entries.firstOrNull { it.name == prefs.getString(PERF_KEY, null) } ?: PerfMode.Auto) {
        PerfMode.On -> true
        PerfMode.Off -> false
        PerfMode.Auto -> isTelevision(context)
    }
