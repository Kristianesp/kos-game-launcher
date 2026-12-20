package com.kos.app

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/** Versión publicada en GitHub y dirección de su APK. */
class Release(val version: String, val apk: String, val build: Int)

private const val REPO = "Kristianesp/kos-game-launcher"
private const val LATEST = "https://api.github.com/repos/$REPO/releases/latest"
private const val DOWNLOADS = "https://github.com/$REPO/releases/download/"
private const val MAX_APK = 100L * 1024 * 1024

/**
 * Las etiquetas son «v<versionCode>-<nombre>» (v47-rc1). El número ordena las versiones: también en las betas,
 * que comparaban los números de la etiqueta con su «Beta N» y por eso no verían un «rc-1». El nombre es lo que se enseña.
 */
fun release(tag: String, apk: String): Release {
    val build = Regex("\\d+").find(tag)?.value?.take(6)?.toInt() ?: 0
    val name = tag.removePrefix("v").removePrefix("$build").trim('-', ' ').replace('-', ' ').uppercase()
    return Release(name.ifEmpty { tag }, apk, build)
}

/**
 * El APK de esta versión entre los de una release: el de teles lleva «tv» en el nombre y solo lo coge la versión
 * de teles; las demás, el primero que no lo lleve. Si la release no trae el suyo, no hay actualización.
 */
fun pickApk(urls: List<String>, tv: Boolean): String? =
    urls.firstOrNull { it.startsWith(DOWNLOADS) && it.endsWith(".apk") && ("tv" in it.substringAfterLast('/').lowercase()) == tv }

private fun open(url: String): HttpURLConnection = (URL(url).openConnection() as HttpURLConnection).apply {
    connectTimeout = 8000
    readTimeout = 15000
    setRequestProperty("User-Agent", "KOsGameLauncher")
}

/** Última release del repositorio; null si no tiene APK. Lanza excepción si no hay conexión. */
fun latestRelease(): Release? {
    val connection = open(LATEST).apply { setRequestProperty("Accept", "application/vnd.github+json") }
    try {
        if (connection.responseCode != 200) error("HTTP ${connection.responseCode}")
        val json = JSONObject(connection.inputStream.bufferedReader().use { it.readText() })
        val assets = json.getJSONArray("assets")
        val apk = pickApk((0 until assets.length()).map { assets.getJSONObject(it).getString("browser_download_url") }, BuildConfig.TV_BUILD) ?: return null
        return release(json.getString("tag_name"), apk)
    } finally {
        connection.disconnect()
    }
}

/** Descarga el APK a la caché de la app e informa del porcentaje. */
fun downloadUpdate(context: Context, release: Release, progress: (Int) -> Unit): File {
    require(release.apk.startsWith(DOWNLOADS))
    val target = File(context.cacheDir, "update.apk")
    val connection = open(release.apk)
    try {
        if (connection.responseCode != 200) error("HTTP ${connection.responseCode}")
        val total = connection.contentLengthLong
        var done = 0L
        var shown = -1
        connection.inputStream.use { input ->
            target.outputStream().use { output ->
                val buffer = ByteArray(64 * 1024)
                while (true) {
                    val read = input.read(buffer)
                    if (read < 0) break
                    output.write(buffer, 0, read)
                    done += read
                    if (done > MAX_APK) error("APK too large")
                    val percent = if (total > 0) (done * 100 / total).toInt() else 0
                    if (percent != shown) { shown = percent; progress(percent) }
                }
            }
        }
    } finally {
        connection.disconnect()
    }
    return target
}

/**
 * Entrega el APK al instalador del sistema, que pide confirmación al usuario. Android solo lo acepta
 * si está firmado con la misma clave que la versión instalada.
 */
fun commitUpdate(context: Context, apk: File) {
    val installer = context.packageManager.packageInstaller
    val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply { setAppPackageName(context.packageName) }
    val id = installer.createSession(params)
    installer.openSession(id).use { session ->
        session.openWrite("kos.apk", 0, apk.length()).use { output ->
            apk.inputStream().use { it.copyTo(output) }
            session.fsync(output)
        }
        val status = PendingIntent.getBroadcast(
            context, id, Intent(context, UpdateReceiver::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE,
        )
        session.commit(status.intentSender)
    }
    apk.delete()
}

/** Lo que pasa cuando la instalación no termina; «cancelled» si fue el usuario quien dijo que no. */
var onUpdateFailed: ((cancelled: Boolean) -> Unit)? = null

/** Recibe el estado de la instalación. No es exportado: solo le llega el aviso del sistema. */
class UpdateReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                @Suppress("DEPRECATION")
                val confirm = intent.getParcelableExtra<Intent>(Intent.EXTRA_INTENT) ?: return
                runCatching { context.startActivity(confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.onFailure { onUpdateFailed?.invoke(false) }
            }
            PackageInstaller.STATUS_SUCCESS -> Unit
            PackageInstaller.STATUS_FAILURE_ABORTED -> onUpdateFailed?.invoke(true)
            else -> onUpdateFailed?.invoke(false)
        }
    }
}
