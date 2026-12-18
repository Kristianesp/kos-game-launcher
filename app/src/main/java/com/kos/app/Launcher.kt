package com.kos.app

import android.content.ClipData
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import java.io.File

private const val STORAGE_AUTHORITY = "com.android.externalstorage.documents"

/** Variantes de RetroArch, de la más a la menos compatible con lanzadores externos. */
private val RETROARCH_PACKAGES = listOf("com.retroarch.aarch64", "com.retroarch")

sealed interface LaunchResult {
    data object Started : LaunchResult
    data class Failed(val message: String) : LaunchResult

    /** Falta que el usuario dé acceso a la carpeta de juegos; [hint] es dónde abrir el selector. */
    data class NeedsFolder(val hint: Uri) : LaunchResult
}

fun installed(context: Context, pkg: String): Boolean =
    runCatching { context.packageManager.getPackageInfo(pkg, 0) }.isSuccess

/** Si el emulador activo del sistema está instalado. */
fun installed(context: Context, launch: Launch): Boolean = when (launch) {
    is Launch.RetroArch -> RETROARCH_PACKAGES.any { installed(context, it) }
    is Launch.App -> installed(context, launch.pkg)
    Launch.Own -> true
}

private fun retroArchPackage(context: Context): String =
    RETROARCH_PACKAGES.firstOrNull { installed(context, it) } ?: RETROARCH_PACKAGES.last()

/** Identificador de documento del proveedor de almacenamiento: "primary:ROMs/psx/a.chd" o "E4DB-357F:Roms/psx/a.chd". */
private fun documentId(file: File): String? {
    val path = file.absolutePath
    val internal = "/storage/emulated/0/"
    if (path.startsWith(internal)) return "primary:" + path.removePrefix(internal)
    val parts = path.removePrefix("/storage/").split('/', limit = 2)
    return if (path.startsWith("/storage/") && parts.size == 2) "${parts[0]}:${parts[1]}" else null
}

/**
 * URI del juego dentro de una carpeta a la que el usuario ya nos dio acceso. Los emuladores
 * independientes no pueden leer rutas, así que les cedemos nuestro permiso sobre ese documento.
 */
private fun grantedDocumentUri(context: Context, docId: String): Uri? =
    context.contentResolver.persistedUriPermissions
        .filter { it.isReadPermission && it.uri.authority == STORAGE_AUTHORITY }
        .firstOrNull { permission ->
            val tree = DocumentsContract.getTreeDocumentId(permission.uri)
            docId.startsWith(if (tree.endsWith(":")) tree else "$tree/")
        }
        ?.let { DocumentsContract.buildDocumentUriUsingTree(it.uri, docId) }

private const val RETRO_ACTIVITY = "com.retroarch.browser.retroactivity.RetroActivityFuture"

private fun retroArchIntent(context: Context, flags: Int) = Intent(Intent.ACTION_MAIN).apply {
    component = ComponentName(retroArchPackage(context), RETRO_ACTIVITY)
    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION or flags)
}

/** Pone delante el RetroArch que siga abierto, con el juego que tuviera. */
fun showRetroArch(context: Context): Boolean = runCatching { context.startActivity(retroArchIntent(context, 0), Dual.sameScreen()) }.isSuccess

/**
 * Cierra RetroArch desde fuera, que Android no permite hacer directamente: al vaciarle la tarea
 * mientras está delante destruye su pantalla y con ella termina el proceso, y vuelve la app de
 * detrás. Solo funciona con RetroArch delante; si está tapado se queda en negro. «QUITFOCUS» es
 * la red por si llegara a rearrancar: así se cierra solo en cuanto se le tapa.
 */
fun quitRetroArch(context: Context): Boolean = runCatching {
    context.startActivity(retroArchIntent(context, Intent.FLAG_ACTIVITY_CLEAR_TASK).putExtra("QUITFOCUS", ""), Dual.sameScreen())
}.isSuccess

/** Paquete que se abre para ese emulador. */
fun packageOf(context: Context, launch: Launch): String = when (launch) {
    is Launch.RetroArch -> retroArchPackage(context)
    is Launch.App -> launch.pkg
    Launch.Own -> context.packageName
}

/** Abre una app de Android como un juego, en la pantalla de su sistema. [notice]: aviso si se abre aunque no sea lo pedido. */
fun openApp(context: Context, pkg: String, system: SystemDef, notice: String? = null): LaunchResult {
    val intent = context.packageManager.getLaunchIntentForPackage(pkg) ?: return LaunchResult.Failed(S.EMULATOR_MISSING.s(pkg))
    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    return try {
        context.startActivity(intent, Dual.gameOptions(context, system))
        if (notice != null) LaunchResult.Failed(notice) else LaunchResult.Started
    } catch (e: Exception) {
        LaunchResult.Failed(S.LAUNCH_FAILED.s(system.name))
    }
}

fun launchGame(context: Context, system: SystemDef, game: Game): LaunchResult {
    val intent = when (val launch = system.active) {
        is Launch.RetroArch -> Intent(Intent.ACTION_MAIN).apply {
            val pkg = retroArchPackage(context)
            if (!installed(context, pkg)) return LaunchResult.Failed(S.EMULATOR_MISSING.s("RetroArch"))
            component = ComponentName(pkg, RETRO_ACTIVITY)
            putExtra("ROM", game.file.absolutePath)
            putExtra("LIBRETRO", "/data/data/$pkg/cores/${launch.core}_libretro_android.so")
            putExtra("CONFIGFILE", "/storage/emulated/0/Android/data/$pkg/files/retroarch.cfg")
        }

        Launch.Own -> return game.app?.let { openApp(context, it, system) } ?: LaunchResult.Failed(S.LAUNCH_FAILED.s(system.name))
        is Launch.App -> {
            if (!installed(context, launch.pkg)) return LaunchResult.Failed(S.EMULATOR_MISSING.s(launch.label))
            val docId = documentId(game.file) ?: return LaunchResult.Failed(S.CANT_OPEN_FROM.s(game.file.parent ?: ""))
            val uri = grantedDocumentUri(context, docId) ?: run {
                // Abrimos el selector en la carpeta "Roms" que contiene la del sistema.
                val romsId = documentId(game.file.parentFile?.parentFile ?: game.file) ?: docId
                return LaunchResult.NeedsFolder(DocumentsContract.buildDocumentUri(STORAGE_AUTHORITY, romsId))
            }
            Intent(launch.action).apply {
                // Una app elegida a mano: se le da el juego y Android busca la pantalla que lo abre.
                if (launch.activity.isEmpty()) {
                    setPackage(launch.pkg)
                    setDataAndType(uri, context.contentResolver.getType(uri) ?: "*/*")
                    if (resolveActivity(context.packageManager) == null) setDataAndType(uri, "*/*")
                    if (resolveActivity(context.packageManager) == null) return openApp(context, launch.pkg, system, S.APP_NO_GAME.s(launch.label))
                } else component = ComponentName(launch.pkg, if (launch.activity.startsWith(".")) launch.pkg + launch.activity else launch.activity)
                if (launch.activity.isNotEmpty()) data = uri
                clipData = ClipData.newRawUri(null, uri)
                launch.extra?.let { putExtra(it, uri.toString()) }
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        }
    }
    // Con [Launch.App.alone] no se le vacía la tarea: si tiene un juego, es él quien pregunta si se cambia.
    val fresh = (system.active as? Launch.App)?.alone != true
    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or if (fresh) Intent.FLAG_ACTIVITY_CLEAR_TASK else 0)

    return try {
        context.startActivity(intent, Dual.gameOptions(context, system))
        LaunchResult.Started
    } catch (e: Exception) {
        LaunchResult.Failed(S.LAUNCH_FAILED.s(system.name))
    }
}
