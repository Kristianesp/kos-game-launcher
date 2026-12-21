package com.kos.app

import java.io.File
import java.io.IOException

/*
 * Lo que el motor integrado guarda por su cuenta: el .srm del juego, con sus copias, y el estado automático con el que
 * se sigue donde se dejó. Solo archivos y bytes, sin nada de Android, para probarlo.
 */

/** Copias numeradas («.srm.bak1»…) de los guardados que el núcleo no aceptó. */
internal const val SRAM_COPIES = 3

/** Si unos datos llevan algo: ni vacíos ni todo a cero. */
internal fun hasContent(bytes: ByteArray?): Boolean = bytes != null && bytes.any { it != 0.toByte() }

/** Qué pasó al ir a escribir el guardado. */
internal enum class SramWrite {
    Written,

    /** Ya estaba escrito. */
    Same,

    /** Vacío o todo a cero, y lo que hay en el disco no: no se pisa. */
    Refused,

    /** El que había no se pudo leer: en esta sesión no se toca. */
    Blocked,
}

/** El guardado [target] durante una sesión: lo lee, y al escribirlo cuida lo que hubiera antes. */
internal class SramKeeper(val target: File, private val read: (File) -> ByteArray = File::readBytes) {
    /** Existe y no se pudo leer. */
    @Volatile var blocked = false
        private set

    /** El núcleo no aceptó el que había: antes de escribir el suyo hay que apartar una copia. */
    @Volatile var rejected = false

    private var last: ByteArray? = null
    private var first = true

    /** Lo guardado, o null si no hay nada que darle al núcleo. */
    fun load(): ByteArray? {
        if (!target.exists()) return null
        return try {
            read(target).also { last = it }.takeIf { it.isNotEmpty() }
        } catch (e: Exception) {
            blocked = true
            null
        }
    }

    /** Escribe [bytes] si procede. Si falla (también al apartar un guardado rechazado), lanza y lo que había sigue ahí. */
    fun write(bytes: ByteArray): SramWrite {
        if (blocked) return SramWrite.Blocked
        if (bytes.isEmpty()) return SramWrite.Refused
        if (last?.contentEquals(bytes) == true) return SramWrite.Same
        if (!hasContent(bytes) && hasContent(last)) return SramWrite.Refused
        if (first && target.isFile) {
            val before = read(target)
            // Sin la copia de un guardado rechazado no se escribe: sería perderlo. La de siempre es una red más.
            if (rejected) keepRejected(target, before)
            else if (hasContent(before)) runCatching { writeAtomically(backup(target), before) }
        }
        writeAtomically(target, bytes)
        last = bytes
        first = false
        return SramWrite.Written
    }
}

internal fun backup(target: File, number: Int = 0): File = File(target.path + ".bak" + if (number == 0) "" else "$number")

/**
 * Aparta un guardado que el núcleo no aceptó: en «.bak» si está libre, y siempre en una de las numeradas, porque
 * «.bak» lo renueva la primera escritura de cada sesión. Llenas las numeradas, cae la más vieja.
 */
internal fun keepRejected(target: File, bytes: ByteArray) {
    val plain = backup(target)
    if (!plain.exists()) writeAtomically(plain, bytes)
    val copies = (1..SRAM_COPIES).map { backup(target, it) }
    if (copies.any { it.isFile && it.length() == bytes.size.toLong() && it.readBytes().contentEquals(bytes) }) return
    writeAtomically(copies.firstOrNull { !it.exists() } ?: copies.minBy { it.lastModified() }, bytes)
}

/** Qué toca guardar en un momento dado. */
internal enum class SaveScope { Nothing, Sram, All }

/**
 * Qué se puede guardar. Nada hasta saber si se sigue o se empieza de cero ([settled]): el juego recién encendido pisaría
 * el estado del que se iba a seguir, o dejaría un .srm más nuevo que él. El estado automático, solo al pausar ([pausing]),
 * con «Mantener la partida» ([keep]) y si el .srm se pudo leer (no [blocked]): si no, llevaría dentro un guardado vacío.
 */
internal fun saveScope(settled: Boolean, pausing: Boolean, keep: Boolean, blocked: Boolean): SaveScope = when {
    !settled -> SaveScope.Nothing
    pausing && keep && !blocked -> SaveScope.All
    else -> SaveScope.Sram
}

/** El estado automático, junto a las ranuras de [base]. Lleva el sistema: varios comparten núcleo, y con él la carpeta. */
internal fun autoFile(base: File, system: String?): File = File(base.path + (if (system.isNullOrEmpty()) "" else ".$system") + ".auto")

/** La miniatura del estado [auto]. */
internal fun thumbFile(auto: File): File = File(auto.path + ".jpg")

/** Aparta un estado que no se puede cargar, para que no se vuelva a ofrecer. */
internal fun setAside(auto: File) {
    val bad = File(auto.path + ".bad")
    bad.delete()
    if (!auto.renameTo(bad)) auto.delete()
    thumbFile(auto).delete()
}

/**
 * Si se puede seguir desde [auto]. Uno más viejo que el guardado del juego no vale (como en RetroArch, [isStale]):
 * se jugó después sin llegar a dejar otro, y cargarlo desharía lo guardado dentro del juego.
 */
internal fun canResume(auto: File, sram: File): Boolean =
    auto.isFile && auto.length() > 0 && !isStale(auto.lastModified(), sram.lastModified())

/** Si algo falló por falta de espacio: Android lo dice en el mensaje, a veces en la causa. */
internal fun noSpace(e: Throwable?): Boolean =
    generateSequence(e) { it.cause }.take(8).any { it is IOException && it.message.orEmpty().let { m -> "ENOSPC" in m || "No space left" in m } || it.javaClass.simpleName == "ErrnoException" && "ENOSPC" in it.message.orEmpty() }
