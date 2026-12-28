package es.recetario.datos

import android.content.Context
import android.net.Uri
import es.recetario.dominio.ContenidoCopia
import es.recetario.dominio.CopiaInvalidaException
import es.recetario.dominio.CopiaSeguridad
import es.recetario.dominio.Receta
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Lee y escribe el fichero JSON en el lugar que elija el usuario.
 * Usa el selector de documentos de Android, por lo que no necesita permisos de almacenamiento.
 */
class GestorCopias(
    private val contexto: Context,
    private val repositorio: RecetasRepositorio,
    private val imagenes: GestorImagenes,
) {

    /** @return número de recetas exportadas. */
    suspend fun exportar(destino: Uri): Int = withContext(Dispatchers.IO) {
        val contenido = repositorio.contenidoParaCopia().let { it.copy(imagenes = codificarImagenes(it.recetas)) }
        val texto = CopiaSeguridad.escribir(contenido, System.currentTimeMillis())
        // "wt" vacía el fichero antes de escribir: evita restos si ya existía y era más largo.
        val salida = contexto.contentResolver.openOutputStream(destino, "wt")
            ?: throw IOException("No se puede escribir en el destino elegido")
        salida.use { it.write(texto.toByteArray(Charsets.UTF_8)) }
        contenido.recetas.size
    }

    /** Lee y valida la copia sin modificar ningún dato. */
    suspend fun leer(origen: Uri): ContenidoCopia = withContext(Dispatchers.IO) {
        val entrada = contexto.contentResolver.openInputStream(origen)
            ?: throw IOException("No se puede leer el fichero elegido")
        CopiaSeguridad.leer(entrada.use(::leerConLimite).toString(Charsets.UTF_8))
    }

    /** Aplica la copia. Las imágenes se guardan antes, porque la base de datos solo almacena su nombre. */
    suspend fun importar(copia: ContenidoCopia, modo: ModoImportacion): ResultadoImportacion = withContext(Dispatchers.IO) {
        val miniaturas = copia.imagenes.mapNotNull { (uuid, codificada) ->
            // Una imagen dañada no impide importar la receta: se queda sin ella y se volverá a buscar.
            runCatching { imagenes.guardar(Base64.getDecoder().decode(codificada)) }.getOrNull()?.let { uuid to it }
        }.toMap()
        repositorio.importar(copia, modo, miniaturas)
    }

    private fun codificarImagenes(recetas: List<Receta>): Map<String, String> = recetas.mapNotNull { receta ->
        receta.miniatura?.let(imagenes::leer)?.let { receta.uuid to Base64.getEncoder().encodeToString(it) }
    }.toMap()

    // Evita agotar la memoria si por error se elige un vídeo u otro fichero enorme.
    private fun leerConLimite(entrada: InputStream): ByteArray {
        val salida = ByteArrayOutputStream()
        val bloque = ByteArray(8 * 1024)
        while (true) {
            val leidos = entrada.read(bloque)
            if (leidos < 0) return salida.toByteArray()
            salida.write(bloque, 0, leidos)
            if (salida.size() > MAXIMO_BYTES) throw CopiaInvalidaException("El fichero es demasiado grande para ser una copia.")
        }
    }

    private companion object {
        const val MAXIMO_BYTES = 80 * 1024 * 1024
    }
}
