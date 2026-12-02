package com.calculadora.cientifica

import android.content.Context
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/**
 * Descarga y guarda la última versión de la calculadora (index.html) publicada en GitHub.
 * La usan la pantalla de la app (MainActivity) y la revisión en segundo plano (UpdateWorker).
 */
object Updater {

    /** Versión de esta "caja". Una página que pida una caja más nueva (meta cs10-min-shell) no se instala. */
    const val SHELL_VERSION = 2

    /** Archivo publicado en el repositorio público. */
    const val UPDATE_URL =
        "https://raw.githubusercontent.com/neryomar07-hub/Calculadora-Cientifica/main/app/src/main/assets/index.html"

    private const val MAX_BYTES = 5 * 1024 * 1024
    private val lock = Any()

    enum class Outcome { UPDATED, UP_TO_DATE, FAILED }

    fun liveFile(ctx: Context) = File(File(ctx.filesDir, "web"), "index.html")
    private fun stampFile(ctx: Context) = File(File(ctx.filesDir, "web"), "base.txt")

    /** Marca del APK instalado: cambia cada vez que se instala una versión nueva desde Android Studio. */
    private fun apkStamp(ctx: Context): String =
        ctx.packageManager.getPackageInfo(ctx.packageName, 0).lastUpdateTime.toString()

    /** Si se instaló un APK nuevo, su index.html manda: se descarta la versión descargada antes. */
    fun discardIfApkChanged(ctx: Context) {
        synchronized(lock) {
            val stamp = stampFile(ctx)
            if (liveFile(ctx).isFile && (!stamp.isFile || stamp.readText() != apkStamp(ctx))) {
                liveFile(ctx).delete()
                stamp.delete()
            }
        }
    }

    fun discardDownload(ctx: Context) {
        synchronized(lock) {
            liveFile(ctx).delete()
            stampFile(ctx).delete()
        }
    }

    /** Descarga la versión publicada y la guarda si es válida y distinta. Se llama desde un hilo secundario. */
    fun check(ctx: Context): Outcome {
        val bytes = try {
            download() ?: return Outcome.FAILED
        } catch (_: Exception) {
            return Outcome.FAILED   // sin internet o GitHub no responde
        }
        val text = String(bytes, Charsets.UTF_8)
        // Solo se acepta una página completa de esta calculadora
        if (!text.contains("<title>Calculadora CS-10</title>") || !text.trimEnd().endsWith("</html>")) return Outcome.FAILED
        val minShell = Regex("""<meta name="cs10-min-shell" content="(\d+)">""")
            .find(text)?.groupValues?.get(1)?.toIntOrNull() ?: 1
        if (minShell > SHELL_VERSION) return Outcome.UP_TO_DATE   // necesita una "caja" nueva: se instala desde la PC

        synchronized(lock) {
            val live = liveFile(ctx)
            val current = if (live.isFile) live.readBytes() else ctx.assets.open("index.html").use { it.readBytes() }
            if (current.contentEquals(bytes)) return Outcome.UP_TO_DATE
            return try {
                live.parentFile?.mkdirs()
                val tmp = File(live.parentFile, "index.tmp")
                tmp.writeBytes(bytes)
                if (!tmp.renameTo(live)) {
                    live.delete()
                    if (!tmp.renameTo(live)) return Outcome.FAILED
                }
                stampFile(ctx).writeText(apkStamp(ctx))
                Outcome.UPDATED
            } catch (_: Exception) {
                Outcome.FAILED
            }
        }
    }

    private fun download(): ByteArray? {
        val conn = (URL(UPDATE_URL).openConnection() as HttpURLConnection).apply {
            connectTimeout = 10_000
            readTimeout = 15_000
            useCaches = false
        }
        try {
            if (conn.responseCode != HttpURLConnection.HTTP_OK) return null
            val data = conn.inputStream.use { it.readBytes() }
            return if (data.size > MAX_BYTES) null else data
        } finally {
            conn.disconnect()
        }
    }
}
