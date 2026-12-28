package es.recetario.ui.comun

import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import es.recetario.contenedor
import es.recetario.dominio.Plataforma
import es.recetario.dominio.Receta
import es.recetario.ui.tema.EstiloCategoria
import es.recetario.ui.tema.color
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Imágenes ya leídas del disco. Evita parpadeos al desplazarse y se limita a una parte de la memoria. */
private val memoria = object : LruCache<String, ImageBitmap>((Runtime.getRuntime().maxMemory() / 1024 / 6).toInt()) {
    override fun sizeOf(key: String, value: ImageBitmap): Int = value.width * value.height * 4 / 1024
}

/** Lee una imagen guardada sin bloquear la interfaz. Vale null mientras carga o si no existe. */
@Composable
fun recordarFoto(nombre: String?): State<ImageBitmap?> {
    val imagenes = LocalContext.current.contenedor.imagenes
    return produceState(initialValue = nombre?.let { memoria.get(it) }, nombre) {
        value = nombre?.let { clave ->
            memoria.get(clave) ?: withContext(Dispatchers.IO) {
                BitmapFactory.decodeFile(imagenes.fichero(clave).path)?.asImageBitmap()
            }?.also { memoria.put(clave, it) }
        }
    }
}

/** Foto de la receta. Si no hay, un panel con el color y el icono de su categoría. */
@Composable
fun FotoReceta(receta: Receta, modifier: Modifier = Modifier, tamanoIcono: Dp = 56.dp) {
    Foto(receta.miniatura, EstiloCategoria.de(receta), modifier, tamanoIcono)
}

@Composable
fun Foto(nombre: String?, reserva: EstiloCategoria, modifier: Modifier = Modifier, tamanoIcono: Dp = 56.dp) {
    val imagen by recordarFoto(nombre)
    Box(modifier.background(reserva.color), contentAlignment = Alignment.Center) {
        val actual = imagen
        if (actual != null) {
            Image(actual, contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        } else {
            Icono(reserva.icono, null, Modifier.size(tamanoIcono), reserva.sobreColor.copy(alpha = 0.55f))
        }
    }
}

/** Oscurece la parte inferior de una foto para que el texto blanco se lea sobre cualquier imagen. */
@Composable
fun Sombra(modifier: Modifier = Modifier, arriba: Float = 0f) {
    // "arriba" oscurece también la parte superior, para los paneles que llevan ahí un icono.
    val degradado = Brush.verticalGradient(
        0f to Color.Black.copy(alpha = arriba),
        0.45f to Color.Black.copy(alpha = arriba * 0.4f),
        1f to Color.Black.copy(alpha = 0.82f),
    )
    Box(modifier.background(degradado))
}

/** Red social de origen, legible sobre cualquier foto. */
@Composable
fun EtiquetaPlataforma(plataforma: Plataforma, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier.clip(CircleShape).background(Color.Black.copy(alpha = 0.6f)).padding(horizontal = 9.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Box(Modifier.size(7.dp).clip(CircleShape).background(plataforma.color))
        Text(plataforma.etiqueta, color = Color.White, style = MaterialTheme.typography.labelSmall)
    }
}
