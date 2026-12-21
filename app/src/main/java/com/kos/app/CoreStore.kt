package com.kos.app

import android.content.Context
import android.os.Build
import android.os.Process
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.security.MessageDigest
import javax.net.ssl.HttpsURLConnection
import kotlin.coroutines.coroutineContext

/** Un núcleo descargable para un ABI: se acepta solo si pesa [size] bytes y su SHA-256 es [sha256]. */
internal data class CoreFile(val core: String, val abi: String, val sha256: String, val size: Long) {
    val url: String get() = "https://raw.githubusercontent.com/Swordfish90/LemuroidCores/1.17.0/lemuroid_core_$core/src/main/jniLibs/$abi/${coreLibrary(core)}"
}

/**
 * Núcleos de licencia no comercial que la versión pública no lleva dentro y el usuario puede bajarse, con aviso, de
 * LemuroidCores. Van a filesDir/cores/<abi>, de solo lectura, y solo se aceptan si cuadran tamaño y SHA-256 fijados aquí
 * (los mismos .so que app/cores-personal), así que ni una réplica ni un servidor cambiado pueden colar otro código.
 */
object CoreStore {
    internal val CATALOG = listOf(
        CoreFile("snes9x", "arm64-v8a", "4e5dc9199967f23bca5a8f56142f737ecd110b75afd05b2b90df6bf622b2806b", 2_934_288),
        CoreFile("snes9x", "armeabi-v7a", "b4e95f0bb3945c6dcbd196b67ae3ae8e62c03c4c2da9bd186fee5b4c5ae6a416", 1_351_796),
        CoreFile("genesis_plus_gx", "arm64-v8a", "9c958d1fe2c060cf824aaa503751e32c9c819d0b3a3584c959a32cb954c3a000", 12_803_504),
        CoreFile("genesis_plus_gx", "armeabi-v7a", "0814b912f6748f722beb68ad01ebfa483b35fc5ef1dc175625c44196c1f01d1d", 6_971_896),
        CoreFile("fbneo", "arm64-v8a", "88fd9f4aa9d8f235b58e64e78947ede0965c1e7ff85caf03dbcfcfe914b2e583", 63_260_664),
        CoreFile("fbneo", "armeabi-v7a", "52d96ed7a86e865dfabeb77392793867ac688e289d55f605c07b9ee1844010aa", 45_236_192),
    )

    /** Hosts de los que se acepta el archivo, también tras una redirección. */
    private val HOSTS = setOf("raw.githubusercontent.com", "github.com")

    /** Cuánto vale el segundo OK tras el aviso; pasado ese tiempo vuelve a salir el aviso. */

    /** Porcentaje de cada descarga en marcha, por núcleo: lo pintan los ajustes. */
    val progress = mutableStateMapOf<String, Int>()

    /** Núcleos cuya última descarga falló: la opción lo dice hasta el siguiente intento. */
    var failed by mutableStateOf(emptySet<String>())

    /** Núcleos que CoreStore tiene descargados ahora (no los del APK): los ajustes ofrecen borrarlos. Se pone con [refresh]. */
    var downloaded by mutableStateOf(emptySet<String>())
        private set

    /** Núcleo cuyo aviso se acaba de enseñar, a la espera del OK que lo confirma. */
    var armed by mutableStateOf<String?>(null)
        private set

    // El ABI no cambia mientras vive el proceso: el de los núcleos debe ser el mismo con el que se cargó LibretroDroid.
    private val abi: String? by lazy {
        val process = if (Process.is64Bit()) Build.SUPPORTED_64_BIT_ABIS else Build.SUPPORTED_32_BIT_ABIS
        chooseAbi(Build.SUPPORTED_ABIS.toList(), process.toList(), CATALOG.map { it.abi }.toSet())
    }

    /** La primera ABI del dispositivo que sea también la del proceso y esté en el catálogo. */
    internal fun chooseAbi(supported: List<String>, process: List<String>, catalog: Set<String>): String? =
        supported.firstOrNull { it in process && it in catalog }

    /** Si [core] es de los que se pueden bajar, sin mirar aún el ABI (no toca Android: vale en pruebas). */
    fun downloadable(core: String): Boolean = CATALOG.any { it.core == core }

    private fun entry(core: String): CoreFile? = abi?.let { a -> CATALOG.firstOrNull { it.core == core && it.abi == a } }

    private fun fileOf(context: Context, entry: CoreFile) = File(context.filesDir, "cores/${entry.abi}/${coreLibrary(entry.core)}")

    /**
     * El núcleo ya descargado para este ABI, o null. Se verificó entero al bajarlo; aquí basta con el tamaño exacto
     * para no leer decenas de MB en cada consulta (filesDir es privado y el archivo, de solo lectura).
     */
    fun installed(context: Context, core: String): File? {
        val entry = entry(core) ?: return null
        return fileOf(context, entry).takeIf { it.isFile && it.length() == entry.size }
    }

    /** Ruta para [com.swordfish.libretrodroid.GLRetroViewData.coreFilePath]: el descargado, si lo hay. */
    fun path(context: Context, core: String): File? = installed(context, core)

    /** Megas que ocupa la descarga, redondeados hacia arriba; null si no hay para este ABI. */
    fun megabytes(core: String): Long? = entry(core)?.let { (it.size + 999_999) / 1_000_000 }

    /**
     * El núcleo integrado de [def] que se puede bajar y aún falta. Mira [Emulators.missing] antes que el ABI, para no
     * tocar Android en las pruebas (allí missing está vacío).
     */
    fun offer(def: SystemDef): String? =
        def.alternatives.filterIsInstance<Launch.Builtin>()
            .firstOrNull { it.key in Emulators.missing && downloadable(it.core) && megabytes(it.core) != null }?.core

    /**
     * El núcleo integrado de [def] que CoreStore tiene descargado y se puede borrar. Solo mira [found] (por defecto,
     * [downloaded]): no toca Android, así que vale en pruebas.
     */
    fun removable(def: SystemDef, found: Set<String> = downloaded): String? =
        def.alternatives.filterIsInstance<Launch.Builtin>().firstOrNull { it.core in found && downloadable(it.core) }?.core

    /** Vuelve a mirar qué núcleos hay descargados; el disco se lee fuera del hilo de la interfaz. */
    suspend fun refresh(context: Context) {
        downloaded = withContext(Dispatchers.IO) { CATALOG.map { it.core }.distinct().filter { installed(context, it) != null }.toSet() }
    }

    fun busy(core: String): Boolean = core in progress

    /**
     * Primer OK: arma el aviso y devuelve false (quien llama lo enseña). Segundo OK sobre el mismo núcleo y a tiempo:
     * true, y se desarma.
     */
    fun confirm(core: String): Boolean {
        if (armed == core) {
            armed = null
            return true
        }
        armed = core
        return false
    }

    /** Se fue de la opción sin confirmar: el aviso vuelve a pedirse entero. */
    fun disarm() { armed = null }

    /** Si el aviso de [core] sigue esperando su confirmación. */
    fun waiting(core: String): Boolean = armed == core

    /** Borra el núcleo descargado; true si ya no está. Mientras se baja no se toca: devuelve false. */
    fun remove(context: Context, core: String): Boolean {
        if (busy(core)) return false
        val entry = entry(core) ?: return true
        return delete(fileOf(context, entry))
    }

    /** Borra [file] aunque sea de solo lectura, y su temporal si quedó uno a medias; true si ya no está. */
    internal fun delete(file: File): Boolean {
        file.setWritable(true)
        File(file.path + ".part").delete()
        return !file.exists() || file.delete()
    }

    /**
     * Baja [core], lo verifica y lo deja en su sitio. true si queda instalado. El progreso va a [progress] y el fallo a
     * [failed]; una segunda llamada mientras la primera sigue devuelve false sin hacer nada.
     */
    suspend fun download(context: Context, core: String): Boolean {
        val entry = entry(core) ?: return false
        if (installed(context, core) != null) return true
        synchronized(progress) {
            if (core in progress) return false
            progress[core] = 0
        }
        failed = failed - core
        val job = coroutineContext[Job]
        return try {
            val ok = withContext(Dispatchers.IO) {
                try {
                    fetch(entry, fileOf(context, entry)) { done ->
                        // Cerrar K'Os a medias corta la descarga; el temporal se borra en receive.
                        if (job?.isActive == false) throw CancellationException()
                        val percent = (done * 100 / entry.size).toInt()
                        if (progress[core] != percent) progress[core] = percent
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    false
                }
            }
            if (!ok) failed = failed + core
            ok
        } finally {
            progress.remove(core)
        }
    }

    /** Abre la URL siguiendo a mano las redirecciones, y solo a HTTPS de [HOSTS]. */
    private fun fetch(entry: CoreFile, target: File, onBytes: (Long) -> Unit): Boolean {
        var url = URL(entry.url)
        repeat(4) {
            if (url.protocol != "https" || url.host !in HOSTS) return false
            val connection = (url.openConnection() as HttpsURLConnection).apply {
                instanceFollowRedirects = false
                connectTimeout = 10_000
                readTimeout = 20_000
                setRequestProperty("User-Agent", "KOsGameLauncher")
            }
            try {
                when (connection.responseCode) {
                    HttpURLConnection.HTTP_OK -> {
                        // Si el servidor ya anuncia otro tamaño, ni se empieza.
                        val length = connection.contentLengthLong
                        if (length >= 0 && length != entry.size) return false
                        return connection.inputStream.use { receive(it, target, entry.size, entry.sha256, onBytes) }
                    }
                    HttpURLConnection.HTTP_MOVED_PERM, HttpURLConnection.HTTP_MOVED_TEMP, HttpURLConnection.HTTP_SEE_OTHER, 307, 308 -> {
                        val next = connection.getHeaderField("Location") ?: return false
                        url = URL(url, next)
                    }
                    else -> return false
                }
            } finally {
                connection.disconnect()
            }
        }
        return false
    }

    /**
     * Copia [input] a un temporal junto a [target] sin pasar de [size] bytes, comprueba tamaño y SHA-256, y solo entonces
     * lo mueve de golpe a [target], de solo lectura. Si algo no cuadra, el temporal se borra y [target] no se toca.
     */
    internal fun receive(input: InputStream, target: File, size: Long, sha256: String, onBytes: (Long) -> Unit = {}): Boolean {
        val dir = target.parentFile ?: return false
        if (!dir.isDirectory && !dir.mkdirs()) return false
        val temp = File(dir, target.name + ".part")
        try {
            val digest = MessageDigest.getInstance("SHA-256")
            var total = 0L
            FileOutputStream(temp).use { out ->
                val buffer = ByteArray(64 * 1024)
                while (true) {
                    val read = input.read(buffer)
                    if (read < 0) break
                    total += read
                    // El tope: lo que pase del tamaño esperado ya no es el núcleo.
                    if (total > size) return false
                    digest.update(buffer, 0, read)
                    out.write(buffer, 0, read)
                    onBytes(total)
                }
                out.fd.sync()
            }
            if (total != size || !hex(digest.digest()).equals(sha256, ignoreCase = true)) return false
            if (target.exists()) target.setWritable(true)
            Files.move(temp.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
            target.setReadOnly()
            return true
        } finally {
            if (temp.exists()) temp.delete()
        }
    }

    private fun hex(bytes: ByteArray): String = bytes.joinToString("") { "%02x".format(it) }
}
