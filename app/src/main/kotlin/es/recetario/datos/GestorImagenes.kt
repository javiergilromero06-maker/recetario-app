package es.recetario.datos

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.webkit.WebSettings
import es.recetario.dominio.AnalizadorEnlace
import es.recetario.dominio.Plataforma
import es.recetario.dominio.VistaPrevia
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.UnknownHostException
import java.util.UUID
import kotlin.math.max
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Resultado de buscar la imagen de un enlace. */
sealed interface Busqueda {
    /** @property fichero nombre de la imagen ya guardada en el móvil. */
    data class Encontrada(val fichero: String) : Busqueda

    /** La página respondió, pero no ofrece imagen. No tiene sentido insistir. */
    data object SinImagen : Busqueda

    /** Falló la conexión: se puede reintentar más tarde. */
    data object SinConexion : Busqueda
}

/**
 * Obtiene y guarda la imagen de cada receta.
 *
 * Es la única parte de la app que usa Internet, y solo para esto: pide la página del enlace,
 * lee la imagen de vista previa que la propia página declara y guarda una copia reducida.
 * No inicia sesión, no envía datos del usuario y nunca descarga el vídeo.
 */
class GestorImagenes(private val contexto: Context) {

    private val lectorWeb = LectorWeb(contexto)
    private val carpeta = File(contexto.filesDir, "miniaturas").apply { mkdirs() }

    // Se presenta como el navegador del propio móvil, igual que si se abriera el enlace en él.
    private val navegador: String by lazy {
        runCatching { WebSettings.getDefaultUserAgent(contexto) }.getOrDefault("Mozilla/5.0 (Linux; Android)")
    }

    fun fichero(nombre: String): File = File(carpeta, File(nombre).name) // File(...).name evita rutas con "../"

    /** Busca la imagen del enlace y la guarda. */
    suspend fun buscar(enlace: String): Busqueda = withContext(Dispatchers.IO) {
        try {
            val candidatas = VistaPrevia.directas(enlace).ifEmpty { listOfNotNull(imagenDePagina(enlace)) }
            candidatas.firstNotNullOfOrNull { descargar(it, MAXIMO_IMAGEN)?.let(::guardar) }
                ?.let { Busqueda.Encontrada(it) } ?: Busqueda.SinImagen
        } catch (e: IOException) {
            Busqueda.SinConexion
        }
    }

    /** Primero lee la cabecera de la página, que es rápido. Si no basta, en las redes sociales la abre en un navegador. */
    private suspend fun imagenDePagina(enlace: String): String? {
        var fallo: IOException? = null
        try {
            descargarPagina(enlace)?.let { (html, direccion) -> VistaPrevia.imagen(html, direccion) }?.let { return it }
        } catch (e: UnknownHostException) {
            throw e // sin conexión: el navegador tampoco podría
        } catch (e: IOException) {
            fallo = e
        }
        if (AnalizadorEnlace.plataforma(enlace) != Plataforma.WEB) lectorWeb.imagen(enlace)?.let { return it }
        fallo?.let { throw it }
        return null
    }

    /** Guarda una foto elegida por el usuario o compartida por otra app. @return null si no es una imagen válida. */
    suspend fun guardar(origen: Uri): String? = withContext(Dispatchers.IO) {
        contexto.contentResolver.openInputStream(origen)?.use { it.readBytes() }?.let(::guardar)
    }

    /** Reduce la imagen y la guarda como JPEG. @return nombre del fichero, o null si no se puede leer. */
    fun guardar(datos: ByteArray): String? {
        val imagen = decodificar(datos) ?: return null
        val nombre = "${UUID.randomUUID()}.jpg"
        // Primero en un fichero temporal: si se interrumpe, no queda una imagen a medias.
        val temporal = File(carpeta, "$nombre.tmp")
        temporal.outputStream().use { imagen.compress(Bitmap.CompressFormat.JPEG, CALIDAD, it) }
        return if (temporal.renameTo(File(carpeta, nombre))) nombre else null
    }

    fun leer(nombre: String): ByteArray? = fichero(nombre).takeIf { it.exists() }?.readBytes()

    /** Borra las imágenes que ya no usa ninguna receta, salvo las recientes (pueden estar a punto de usarse). */
    suspend fun limpiar(enUso: Set<String>) = withContext(Dispatchers.IO) {
        val limite = System.currentTimeMillis() - MARGEN_LIMPIEZA
        carpeta.listFiles().orEmpty().filter { it.name !in enUso && it.lastModified() < limite }.forEach { it.delete() }
    }

    private fun decodificar(datos: ByteArray): Bitmap? {
        val medidas = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(datos, 0, datos.size, medidas)
        val mayor = max(medidas.outWidth, medidas.outHeight)
        if (mayor <= 0) return null
        val escala = (LADO_MAXIMO.toDouble() / mayor).coerceAtMost(1.0)
        val ancho = (medidas.outWidth * escala).toInt().coerceAtLeast(1)
        val alto = (medidas.outHeight * escala).toInt().coerceAtLeast(1)
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                // ImageDecoder respeta la orientación de las fotos hechas con el móvil.
                ImageDecoder.decodeBitmap(ImageDecoder.createSource(java.nio.ByteBuffer.wrap(datos))) { decodificador, informacion, _ ->
                    decodificador.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                    val girada = (informacion.size.width > informacion.size.height) != (medidas.outWidth > medidas.outHeight)
                    if (girada) decodificador.setTargetSize(alto, ancho) else decodificador.setTargetSize(ancho, alto)
                }
            } else {
                // inSampleSize carga la imagen ya reducida, sin ocupar memoria con el tamaño original.
                val opciones = BitmapFactory.Options().apply { inSampleSize = max(1, Integer.highestOneBit(mayor / LADO_MAXIMO)) }
                BitmapFactory.decodeByteArray(datos, 0, datos.size, opciones)?.let { Bitmap.createScaledBitmap(it, ancho, alto, true) }
            }
        } catch (e: IOException) {
            null
        }
    }

    /**
     * @return contenido de la página y su dirección tras las redirecciones, o null si ya no existe.
     * @throws IOException si no hay conexión o la página pide esperar: conviene reintentar más tarde.
     */
    private fun descargarPagina(enlace: String): Pair<String, String>? {
        val conexion = conectar(enlace)
        try {
            when (val codigo = conexion.responseCode) {
                in 200..299 -> Unit
                404, 410 -> return null
                else -> throw IOException("La página ha respondido $codigo")
            }
            // La vista previa está en la cabecera: no hace falta leer la página entera.
            val html = leer(conexion, MAXIMO_PAGINA, recortar = true)?.toString(Charsets.UTF_8) ?: return null
            return html to conexion.url.toString()
        } finally {
            conexion.disconnect()
        }
    }

    private fun descargar(direccion: String, maximo: Int): ByteArray? {
        val conexion = conectar(direccion)
        try {
            return if (conexion.responseCode in 200..299) leer(conexion, maximo, recortar = false) else null
        } finally {
            conexion.disconnect()
        }
    }

    private fun conectar(direccion: String): HttpURLConnection {
        val segura = direccion.replaceFirst(Regex("^http://", RegexOption.IGNORE_CASE), "https://")
        if (!AnalizadorEnlace.esValido(segura)) throw IOException("Dirección no válida")
        return (URL(segura).openConnection() as HttpURLConnection).apply {
            connectTimeout = 8_000
            readTimeout = 12_000
            setRequestProperty("User-Agent", navegador)
            setRequestProperty("Accept-Language", "es-ES,es;q=0.9")
        }
    }

    // Con recortar = true devuelve lo leído hasta el límite; si no, descarta lo que lo supere.
    private fun leer(conexion: HttpURLConnection, maximo: Int, recortar: Boolean): ByteArray? {
        val salida = ByteArrayOutputStream()
        val bloque = ByteArray(16 * 1024)
        conexion.inputStream.use { entrada ->
            while (true) {
                val leidos = entrada.read(bloque)
                if (leidos < 0) return salida.toByteArray()
                salida.write(bloque, 0, leidos)
                if (salida.size() >= maximo) return if (recortar) salida.toByteArray() else null
            }
        }
    }

    private companion object {
        const val LADO_MAXIMO = 960 // suficiente para verla a pantalla completa en el móvil
        const val CALIDAD = 80
        const val MAXIMO_PAGINA = 768 * 1024
        const val MAXIMO_IMAGEN = 12 * 1024 * 1024
        const val MARGEN_LIMPIEZA = 24 * 60 * 60 * 1000L
    }
}
