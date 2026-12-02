package com.calculadora.cientifica

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.view.View
import android.view.ViewGroup
import android.webkit.JavascriptInterface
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
import java.io.FileInputStream
import java.io.InputStream
import java.lang.ref.WeakReference

/**
 * "Caja" de la app: muestra la calculadora (index.html) a pantalla completa y la mantiene actualizada.
 *
 * Actualizaciones: se buscan al abrir la app, al volver a ella, con el botón "Buscar actualizaciones"
 * de Ajustes y cada pocas horas en segundo plano (UpdateWorker, que avisa con una notificación).
 * La versión descargada se guarda en el almacenamiento interno; sin internet se usa la última
 * guardada o, si no hay ninguna, la que viene dentro del APK.
 */
class MainActivity : Activity() {

    companion object {
        /** Dirección interna fija: así el historial y los ajustes guardados se conservan entre versiones. */
        const val APP_URL = "https://appassets.androidplatform.net/app/index.html"

        /** Pantalla abierta en este momento (la usa UpdateWorker para avisar dentro de la app). */
        @Volatile var visible: WeakReference<MainActivity>? = null

        private const val RESUME_CHECK_MS = 5 * 60 * 1000L
        private const val REQ_NOTIFICATIONS = 1
    }

    private lateinit var root: FrameLayout
    private lateinit var web: WebView

    @Volatile private var servingDownloaded = false
    private var pageReady = false
    private var checking = false
    private var pendingUpdate = false
    private var lastCheck = 0L

    @SuppressLint("SetJavaScriptEnabled", "JavascriptInterface")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Desde Android 15 las apps se dibujan detrás de las barras del sistema.
        // Se hace igual en todas las versiones y se deja margen con los insets de cada dispositivo
        // (barra de estado, navegación, muesca o cámara), en vertical, horizontal o pantalla dividida.
        WindowCompat.setDecorFitsSystemWindows(window, false)

        Updater.discardIfApkChanged(this)
        UpdateWorker.schedule(this)
        askNotificationPermissionOnce()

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
            // Único puente con la página: pedir una búsqueda de actualizaciones
            addJavascriptInterface(Bridge(), "CS10App")
            webViewClient = object : WebViewClient() {
                override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse? =
                    loader.shouldInterceptRequest(request.url)

                override fun onPageFinished(view: WebView, url: String) {
                    // La página marca window.__cs10ok al terminar de arrancar. Si una versión descargada
                    // no arranca, se borra y se vuelve a la versión incluida en el APK.
                    view.evaluateJavascript("window.__cs10ok === true") { ok ->
                        if (ok != "true" && servingDownloaded) {
                            Updater.discardDownload(this@MainActivity)
                            view.reload()
                        } else {
                            pageReady = true
                            pendingUpdate = false   // lo que se acaba de cargar ya es lo más nuevo descargado
                            runUpdateCheck(manual = false)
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

    override fun onResume() {
        super.onResume()
        visible = WeakReference(this)
        Notifier.cancel(this)
        // Al volver a la app también se revisa (como mucho una vez cada 5 minutos)
        if (pageReady && SystemClock.elapsedRealtime() - lastCheck > RESUME_CHECK_MS) runUpdateCheck(manual = false)
    }

    override fun onPause() {
        if (visible?.get() === this) visible = null
        super.onPause()
    }

    private fun pageResponse(): WebResourceResponse {
        val file = Updater.liveFile(this)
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

    /** Busca una versión nueva. Con manual = true informa a la página del resultado. */
    private fun runUpdateCheck(manual: Boolean) {
        if (manual) jsStatus("buscando")
        if (manual && pendingUpdate) { showUpdateBanner(); jsStatus("nueva"); return }
        if (checking) return
        checking = true
        Thread {
            val outcome = Updater.check(applicationContext)
            runOnUiThread {
                checking = false
                lastCheck = SystemClock.elapsedRealtime()
                when (outcome) {
                    Updater.Outcome.UPDATED -> { onUpdateDownloaded(); if (manual) jsStatus("nueva") }
                    Updater.Outcome.UP_TO_DATE -> if (manual) jsStatus("al-dia")
                    Updater.Outcome.FAILED -> if (manual) jsStatus("error")
                }
            }
        }.start()
    }

    /** Hay una versión nueva descargada: se muestra el aviso "Actualizar" en la página. */
    fun onUpdateDownloaded() {
        pendingUpdate = true
        showUpdateBanner()
    }

    private fun showUpdateBanner() {
        web.evaluateJavascript("window.cs10UpdateReady && window.cs10UpdateReady()", null)
    }

    private fun jsStatus(status: String) {
        web.evaluateJavascript("window.cs10UpdateStatus && window.cs10UpdateStatus('$status')", null)
    }

    /** Métodos que la página puede llamar (window.CS10App). */
    inner class Bridge {   // pública: la WebView solo puede llamar a métodos de clases públicas
        @JavascriptInterface
        fun checkNow() {
            runOnUiThread { runUpdateCheck(manual = true) }
        }

        @JavascriptInterface
        fun shellVersion(): Int = Updater.SHELL_VERSION
    }

    /** Android 13 o superior: pide permiso para mostrar notificaciones (solo la primera vez). */
    private fun askNotificationPermissionOnce() {
        if (Build.VERSION.SDK_INT < 33) return
        if (checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) return
        val prefs = getSharedPreferences("cs10", MODE_PRIVATE)
        if (prefs.getBoolean("pidioNotificaciones", false)) return
        prefs.edit().putBoolean("pidioNotificaciones", true).apply()
        requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), REQ_NOTIFICATIONS)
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
