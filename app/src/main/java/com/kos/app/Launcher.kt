package com.kos.app

import android.content.ClipData
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import androidx.core.content.FileProvider
import java.io.File

private const val STORAGE_AUTHORITY = "com.android.externalstorage.documents"

/** Variantes de RetroArch, de la más a la menos compatible con lanzadores externos; la de 32 bits, para teles. */
private val RETROARCH_PACKAGES = listOf("com.retroarch.aarch64", "com.retroarch", "com.retroarch.ra32")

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
    is Launch.Builtin -> builtinInstalled(context, launch.core)
    is Launch.App -> installed(context, launch.pkg)
    is Launch.User -> launch.recipe.pkg.isNotEmpty() && installed(context, launch.recipe.pkg)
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

/** Falta el acceso a la carpeta: el selector se abre en la carpeta "Roms" que contiene la del sistema. */
private fun needsFolder(game: Game, docId: String): LaunchResult {
    val romsId = documentId(game.file.parentFile?.parentFile ?: game.file) ?: docId
    return LaunchResult.NeedsFolder(DocumentsContract.buildDocumentUri(STORAGE_AUTHORITY, romsId))
}

/**
 * URI del propio K'Os para el juego (FileProvider), cedida al abrirlo y solo para leer: el emulador no necesita
 * permiso sobre ninguna carpeta. Sirve para juegos de un solo archivo.
 */
private fun providerUri(context: Context, file: File): Uri? =
    runCatching { FileProvider.getUriForFile(context, "${context.packageName}.roms", file) }.getOrNull()

private fun activityName(pkg: String, activity: String) = if (activity.startsWith(".")) pkg + activity else activity

/**
 * Formas de abrir juegos en [pkg] que se ofrecen al elegirla a mano, con su nombre. Se busca la pantalla que abre
 * documentos (VIEW); sin ella, la elige Android al abrir. Mira el sistema: fuera del hilo de la interfaz.
 */
fun appTemplates(context: Context, pkg: String, name: String, systemId: String): List<Pair<S, Recipe>> {
    val pm = context.packageManager
    val probe = Uri.parse("content://$STORAGE_AUTHORITY/document/primary%3Agame")
    val view = listOf("*/*", "application/octet-stream", null).firstNotNullOfOrNull { type ->
        val intent = Intent(Intent.ACTION_VIEW).setPackage(pkg).apply { if (type != null) setDataAndType(probe, type) else data = probe }
        runCatching { pm.queryIntentActivities(intent, 0) }.getOrNull()?.firstOrNull { it.activityInfo.exported }?.activityInfo?.name
    }.orEmpty()
    val main = pm.getLaunchIntentForPackage(pkg)?.component?.className
    val base = Recipe(padId(systemId, pkg), name, pkg, view, Intent.ACTION_VIEW, systems = listOf(systemId))
    return listOf(
        S.TEMPLATE_STANDARD to base.copy(data = Mark.SAF),
        S.TEMPLATE_SHARED to base.copy(data = Mark.PROVIDER),
        S.TEMPLATE_PATH to base.copy(activity = main ?: view, action = Intent.ACTION_MAIN, extras = listOf(RecipeExtra("ROM", ExtraType.Text, Mark.ROM))),
        // Para las que solo se abren: el juego se elige dentro. Sin vaciarle la tarea, que no pierda dónde estaba.
        S.TEMPLATE_APP to base.copy(activity = "", action = null, clearTask = false),
    )
}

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
    is Launch.Builtin -> context.packageName
    is Launch.App -> launch.pkg
    is Launch.User -> launch.recipe.pkg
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

        // En K'Os mismo, encima del lanzador: sin vaciar su tarea.
        is Launch.Builtin -> return startBuiltin(context, system, game, launch.core)
        Launch.Own -> return game.app?.let { openApp(context, it, system) } ?: LaunchResult.Failed(S.LAUNCH_FAILED.s(system.name))
        is Launch.App -> {
            if (!installed(context, launch.pkg)) return LaunchResult.Failed(S.EMULATOR_MISSING.s(launch.label))
            val docId = documentId(game.file) ?: return LaunchResult.Failed(S.CANT_OPEN_FROM.s(game.file.parent ?: ""))
            val uri = grantedDocumentUri(context, docId) ?: return needsFolder(game, docId)
            Intent(launch.action).apply {
                // Una app elegida a mano: se le da el juego y Android busca la pantalla que lo abre.
                if (launch.activity.isEmpty()) {
                    setPackage(launch.pkg)
                    setDataAndType(uri, context.contentResolver.getType(uri) ?: "*/*")
                    if (resolveActivity(context.packageManager) == null) setDataAndType(uri, "*/*")
                    if (resolveActivity(context.packageManager) == null) return openApp(context, launch.pkg, system, S.APP_NO_GAME.s(launch.label))
                } else component = ComponentName(launch.pkg, activityName(launch.pkg, launch.activity))
                if (launch.activity.isNotEmpty()) data = uri
                clipData = ClipData.newRawUri(null, uri)
                launch.extra?.let { putExtra(it, uri.toString()) }
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        }
        is Launch.User -> {
            val recipe = launch.recipe
            if (!installed(context, launch)) return LaunchResult.Failed(S.EMULATOR_MISSING.s(recipe.name))
            // Una receta compartida no abre pantallas internas de K'Os.
            if (recipe.pkg == context.packageName) return LaunchResult.Failed(S.LAUNCH_FAILED.s(system.name))
            val marks = HashMap(markValues(game.file.absolutePath, recipe.pkg))
            // Cada URI solo se pide si la receta la usa: la de documento necesita el acceso a la carpeta.
            if (recipe.uses(Mark.SAF)) {
                val docId = documentId(game.file) ?: return LaunchResult.Failed(S.CANT_OPEN_FROM.s(game.file.parent ?: ""))
                marks[Mark.SAF] = (grantedDocumentUri(context, docId) ?: return needsFolder(game, docId)).toString()
            }
            if (recipe.uses(Mark.PROVIDER)) marks[Mark.PROVIDER] = providerUri(context, game.file)?.toString() ?: return LaunchResult.Failed(S.CANT_OPEN_FROM.s(game.file.parent ?: ""))
            // Lo único que se cede es el juego: un content:// escrito tal cual en la receta no viaja con el permiso.
            val granted = listOfNotNull(marks[Mark.SAF], marks[Mark.PROVIDER]).map(Uri::parse)
            val data = recipe.data?.let { Uri.parse(fill(it, marks)) }
            if (data?.scheme == "content" && data !in granted) return LaunchResult.Failed(S.LAUNCH_FAILED.s(system.name))
            Intent().apply {
                recipe.action?.let { action = it }
                when {
                    recipe.activity.isNotEmpty() -> component = ComponentName(recipe.pkg, activityName(recipe.pkg, recipe.activity))
                    // Sin pantalla ni juego en los datos: la de su icono, con los extras que lleve.
                    data == null -> {
                        component = context.packageManager.getLaunchIntentForPackage(recipe.pkg)?.component ?: return LaunchResult.Failed(S.EMULATOR_MISSING.s(recipe.name))
                        if (action == null) action = Intent.ACTION_MAIN
                    }
                    else -> {
                        setPackage(recipe.pkg)
                        if (action == null) action = Intent.ACTION_VIEW
                    }
                }
                when {
                    data == null -> if (recipe.mime != null) type = recipe.mime
                    recipe.mime != null -> setDataAndType(data, recipe.mime)
                    recipe.activity.isNotEmpty() -> this.data = data
                    // Como con una app elegida a mano: Android busca la pantalla que lo abre.
                    else -> {
                        setDataAndType(data, runCatching { context.contentResolver.getType(data) }.getOrNull() ?: "*/*")
                        if (resolveActivity(context.packageManager) == null) setDataAndType(data, "*/*")
                        if (resolveActivity(context.packageManager) == null) return openApp(context, recipe.pkg, system, S.APP_NO_GAME.s(recipe.name))
                    }
                }
                for (category in recipe.categories) addCategory(category)
                for (extra in recipe.extras) {
                    val value = fill(extra.value, marks)
                    when (extra.type) {
                        ExtraType.Text -> putExtra(extra.key, value)
                        ExtraType.Bool -> putExtra(extra.key, value == "true")
                        ExtraType.Int -> putExtra(extra.key, value.toIntOrNull() ?: 0)
                        ExtraType.Long -> putExtra(extra.key, value.toLongOrNull() ?: 0L)
                        ExtraType.Uri -> putExtra(extra.key, Uri.parse(value))
                        ExtraType.Texts -> putExtra(extra.key, extra.items.map { fill(it, marks) }.toTypedArray())
                    }
                }
                // Se le cede leer el juego, vaya en los datos o en un extra; nunca escribir.
                if (granted.isNotEmpty()) {
                    clipData = ClipData.newRawUri(null, granted[0]).apply { for (uri in granted.drop(1)) addItem(ClipData.Item(uri)) }
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                if (recipe.clearTop) addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP)
                if (recipe.noHistory) addFlags(Intent.FLAG_ACTIVITY_NO_HISTORY)
            }
        }
    }
    // Con [Launch.App.alone] no se le vacía la tarea: si tiene un juego, es él quien pregunta si se cambia. Una
    // receta lo dice ella.
    val fresh = when (val active = system.active) {
        is Launch.App -> !active.alone
        is Launch.User -> active.recipe.clearTask
        else -> true
    }
    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or if (fresh) Intent.FLAG_ACTIVITY_CLEAR_TASK else 0)

    return try {
        context.startActivity(intent, Dual.gameOptions(context, system))
        LaunchResult.Started
    } catch (e: Exception) {
        LaunchResult.Failed(S.LAUNCH_FAILED.s(system.name))
    }
}
