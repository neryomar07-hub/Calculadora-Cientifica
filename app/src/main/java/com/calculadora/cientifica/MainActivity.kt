package com.calculadora.cientifica

import android.annotation.SuppressLint
import android.app.Activity
import android.content.res.Configuration
import android.graphics.Color
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.webkit.WebSettingsCompat
import androidx.webkit.WebViewAssetLoader
import androidx.webkit.WebViewFeature
import java.io.File
import java.io.FileInputStream
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL

/**
 * "Caja" de la app: muestra la calculadora (index.html) a pantalla completa y la mantiene actualizada.
 *
 * Actualización automática: al abrir la app se descarga en segundo plano la última versión de
 * index.html desde GitHub. Si es distinta y válida, se guarda en el almacenamiento interno y la
 * página muestra un aviso para aplicarla. Sin internet se usa la última versión guardada o, si no
 * hay ninguna, la que viene dentro del APK.
 */
class MainActivity : Activity() {

    companion object {
        /** Versión de esta "caja". Una página que pida una caja más nueva (meta cs10-min-shell) no se instala. */
        const val SHELL_VERSION = 1

        /** Dirección interna fija: así el historial y los ajustes guardados se conservan entre versiones. */
        const val APP_URL = "https://appassets.androidplatform.net/app/index.html"

        /** Archivo publicado en el repositorio (debe ser público). */
        const val UPDATE_URL =
            "https://raw.githubusercontent.com/neryomar07-hub/Calculadora-Cientifica/main/app/src/main/assets/index.html"

        private const val MAX_BYTES = 5 * 1024 * 1024
    }

    private lateinit var root: FrameLayout
    private lateinit var web: WebView

    private val webDir by lazy { File(filesDir, "web") }
    private val liveFile get() = File(webDir, "index.html")
    private val stampFile get() = File(webDir, "base.txt")

    @Volatile private var servingDownloaded = false
    private var updateChecked = false

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Desde Android 15 las apps se dibujan detrás de las barras del sistema.
        // Se hace igual en todas las versiones y se deja margen con los insets de cada dispositivo
        // (barra de estado, navegación, muesca o cámara), en vertical, horizontal o pantalla dividida.
        WindowCompat.setDecorFitsSystemWindows(window, false)

        discardDownloadIfApkChanged()

        // Sirve index.html desde la versión descargada (si existe) o desde el APK, siempre en la misma dirección
        val loader = WebViewAssetLoader.Builder()
            .addPathHandler("/app/") { path -> if (path == "index.html") pageResponse() else null }
            .build()

        root = FrameLayout(this)
        web = WebView(this).apply {
            setBackgroundColor(Color.TRANSPARENT)
            overScrollMode = View.OVER_SCROLL_NEVER
            isHapticFeedbackEnabled = true
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true      // guarda historial, ajustes y memoria
            settings.allowFileAccess = false       // la página se sirve por WebViewAssetLoader, no como archivo
            settings.allowContentAccess = false
            settings.textZoom = 100                // el tamaño de fuente del sistema no descuadra el teclado
            settings.setSupportZoom(false)
            webViewClient = object : WebViewClient() {
                override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse? =
                    loader.shouldInterceptRequest(request.url)

                override fun onPageFinished(view: WebView, url: String) {
                    // La página marca window.__cs10ok al terminar de arrancar. Si una versión descargada
                    // no arranca, se borra y se vuelve a la versión incluida en el APK.
                    view.evaluateJavascript("window.__cs10ok === true") { ok ->
                        if (ok != "true" && servingDownloaded) {
                            liveFile.delete()
                            stampFile.delete()
                            view.reload()
                        } else {
                            checkForUpdate()
                        }
                    }
                }
            }
        }
        // La página tiene su propio tema oscuro: evita que la WebView la oscurezca por su cuenta
        if (WebViewFeature.isFeatureSupported(WebViewFeature.ALGORITHMIC_DARKENING)) {
            WebSettingsCompat.setAlgorithmicDarkeningAllowed(web.settings, false)
        }
        root.addView(web, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))

        ViewCompat.setOnApplyWindowInsetsListener(root) { v, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            WindowInsetsCompat.CONSUMED
        }

        setContentView(root)
        applySystemBarStyle()

        if (savedInstanceState != null) web.restoreState(savedInstanceState)
        else web.loadUrl(APP_URL)
    }

    private fun pageResponse(): WebResourceResponse {
        val file = liveFile
        val stream: InputStream = if (file.isFile) {
            servingDownloaded = true
            FileInputStream(file)
        } else {
            servingDownloaded = false
            assets.open("index.html")
        }
        return WebResourceResponse("text/html", "utf-8", stream).apply {
            responseHeaders = mapOf("Cache-Control" to "no-store")
        }
    }

    /** Marca del APK instalado: cambia cada vez que se instala una versión nueva desde Android Studio. */
    private fun apkStamp(): String =
        packageManager.getPackageInfo(packageName, 0).lastUpdateTime.toString()

    /** Si se instaló un APK nuevo, su index.html manda: se descarta la versión descargada antes. */
    private fun discardDownloadIfApkChanged() {
        if (liveFile.isFile && (!stampFile.isFile || stampFile.readText() != apkStamp())) {
            liveFile.delete()
            stampFile.delete()
        }
    }

    /** Busca una versión nueva de la calculadora una vez por cada vez que se abre la app. */
    private fun checkForUpdate() {
        if (updateChecked) return
        updateChecked = true
        Thread {
            try {
                val conn = (URL(UPDATE_URL).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 10_000
                    readTimeout = 15_000
                    useCaches = false
                }
                try {
                    if (conn.responseCode != HttpURLConnection.HTTP_OK) return@Thread
                    val bytes = conn.inputStream.use { input ->
                        val data = input.readBytes()
                        if (data.size > MAX_BYTES) return@Thread
                        data
                    }
                    val text = String(bytes, Charsets.UTF_8)
                    // Solo se acepta una página completa de esta calculadora
                    if (!text.contains("<title>Calculadora CS-10</title>") || !text.trimEnd().endsWith("</html>")) return@Thread
                    val minShell = Regex("""<meta name="cs10-min-shell" content="(\d+)">""")
                        .find(text)?.groupValues?.get(1)?.toIntOrNull() ?: 1
                    if (minShell > SHELL_VERSION) return@Thread   // necesita una "caja" nueva: se instala desde la PC

                    val current = if (liveFile.isFile) liveFile.readBytes() else assets.open("index.html").use { it.readBytes() }
                    if (current.contentEquals(bytes)) return@Thread

                    webDir.mkdirs()
                    val tmp = File(webDir, "index.tmp")
                    tmp.writeBytes(bytes)
                    if (!tmp.renameTo(liveFile)) {
                        liveFile.delete()
                        if (!tmp.renameTo(liveFile)) return@Thread
                    }
                    stampFile.writeText(apkStamp())
                    runOnUiThread {
                        web.evaluateJavascript("window.cs10UpdateReady && window.cs10UpdateReady()", null)
                    }
                } finally {
                    conn.disconnect()
                }
            } catch (_: Exception) {
                // Sin internet o GitHub no responde: se sigue con la versión actual
            }
        }.start()
    }

    // El manifiesto maneja uiMode, así que al cambiar entre modo claro y oscuro no se recrea la Activity
    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        applySystemBarStyle()
    }

    private fun applySystemBarStyle() {
        val night = (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
        root.setBackgroundColor(getColor(R.color.fondo))
        WindowInsetsControllerCompat(window, window.decorView).apply {
            isAppearanceLightStatusBars = !night
            isAppearanceLightNavigationBars = !night
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        web.saveState(outState)
    }
}
