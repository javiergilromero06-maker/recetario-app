package es.recetario.datos

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.webkit.CookieManager
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import java.io.ByteArrayInputStream
import kotlin.coroutines.resume
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONTokener

/**
 * Abre una página en un navegador que no se ve y lee su imagen de vista previa.
 *
 * Instagram, Facebook y TikTok solo la entregan a un navegador de verdad. No inicia sesión,
 * no descarga el vídeo y se cierra en cuanto encuentra la dirección de la imagen.
 */
class LectorWeb(private val contexto: Context) {

    /** @return dirección https de la imagen, o null si no aparece a tiempo. */
    @SuppressLint("SetJavaScriptEnabled") // la página no tiene acceso a nada de la app
    suspend fun imagen(enlace: String): String? = withContext(Dispatchers.Main) {
        val navegador = WebView(contexto)
        try {
            navegador.settings.javaScriptEnabled = true
            navegador.settings.domStorageEnabled = true
            navegador.settings.blockNetworkImage = true // solo interesa la dirección, no dibujar la página
            navegador.webViewClient = Cliente()
            navegador.loadUrl(enlace)
            withTimeoutOrNull(ESPERA_MAXIMA) {
                var encontrada: String? = null
                while (encontrada == null) {
                    delay(INTERVALO)
                    encontrada = leer(navegador)
                }
                encontrada
            }
        } finally {
            navegador.stopLoading()
            navegador.destroy()
            CookieManager.getInstance().removeAllCookies(null) // no deja rastro de la visita
        }
    }

    private suspend fun leer(navegador: WebView): String? = suspendCancellableCoroutine { continuacion ->
        navegador.evaluateJavascript(LEER_IMAGEN) { respuesta ->
            // La respuesta llega en formato JSON: "\"https://...\"" o "null".
            val direccion = runCatching { JSONTokener(respuesta).nextValue() as? String }.getOrNull()
            if (continuacion.isActive) continuacion.resume(direccion?.takeIf { it.startsWith("https://") })
        }
    }

    private class Cliente : WebViewClient() {
        // Un navegador que no está en pantalla no dibuja, y algunas páginas esperan a dibujar para completar su cabecera.
        override fun onPageStarted(view: WebView, url: String?, favicon: Bitmap?) {
            view.evaluateJavascript("window.requestAnimationFrame = f => setTimeout(() => f(performance.now()), 16)", null)
        }

        // Impide que la página abra otras apps ("intent://", "tiktok://").
        override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean =
            request.url.scheme != "https" && request.url.scheme != "http"

        // Los reproductores piden el vídeo por trozos con la cabecera Range: se responde vacío para no descargarlo.
        override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse? {
            val esVideo = request.requestHeaders.keys.any { it.equals("Range", ignoreCase = true) } ||
                request.url.path.orEmpty().endsWith(".mp4")
            return if (esVideo) WebResourceResponse("text/plain", "utf-8", ByteArrayInputStream(ByteArray(0))) else null
        }
    }

    private companion object {
        const val ESPERA_MAXIMA = 14_000L
        const val INTERVALO = 600L
        const val LEER_IMAGEN = "(() => { const m = document.querySelector('meta[property=\"og:image\"], meta[name=\"og:image\"], " +
            "meta[name=\"twitter:image\"], meta[property=\"twitter:image\"]'); return m ? m.content : null; })()"
    }
}
