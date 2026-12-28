package es.recetario.ui.comun

import android.content.ActivityNotFoundException
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import es.recetario.dominio.AnalizadorEnlace
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.CancellationException

private const val ETIQUETA_REGISTRO = "Recetario"
private val FORMATO_FECHA = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.forLanguageTag("es-ES"))

/** Fecha de guardado en la zona horaria del móvil: "25 dic 2026". */
fun fechaLegible(milisegundos: Long): String =
    FORMATO_FECHA.format(Instant.ofEpochMilli(milisegundos).atZone(ZoneId.systemDefault()))

/** "1 receta", "3 recetas". */
fun cuenta(cantidad: Int, singular: String, plural: String): String = "$cantidad ${if (cantidad == 1) singular else plural}"

/**
 * Abre la publicación original en su app o, si no está instalada, en el navegador.
 * @return false si no se ha podido abrir.
 */
fun Context.abrirEnlace(enlace: String): Boolean {
    // Solo http y https: impide que una copia manipulada lance otro tipo de acciones.
    if (!AnalizadorEnlace.esValido(enlace)) return false
    return try {
        startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(enlace)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        true
    } catch (e: ActivityNotFoundException) {
        Log.w(ETIQUETA_REGISTRO, "Ninguna app puede abrir el enlace", e)
        false
    }
}

/** Texto del portapapeles, o null si está vacío. Solo se llama cuando el usuario pulsa "Pegar". */
fun Context.textoCopiado(): String? =
    getSystemService(ClipboardManager::class.java)?.primaryClip
        ?.takeIf { it.itemCount > 0 }
        ?.getItemAt(0)?.coerceToText(this)?.toString()
        ?.takeIf { it.isNotBlank() }

/**
 * Ejecuta una operación y convierte cualquier fallo en un Result, para mostrar un aviso
 * en lugar de cerrar la app. La cancelación de corrutinas se respeta.
 */
suspend fun <T> intentar(bloque: suspend () -> T): Result<T> = try {
    Result.success(bloque())
} catch (e: CancellationException) {
    throw e
} catch (e: Exception) {
    Log.e(ETIQUETA_REGISTRO, "Operación fallida", e)
    Result.failure(e)
}
