package es.recetario.datos

import es.recetario.ui.comun.intentar
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Completa en segundo plano las recetas que aún no tienen imagen: las guardadas sin conexión,
 * las importadas y las de versiones anteriores de la app.
 */
class BuscadorImagenes(
    private val alcance: CoroutineScope,
    private val repositorio: RecetasRepositorio,
    private val imagenes: GestorImagenes,
    private val preferencias: Preferencias,
) {
    private val turno = Mutex()

    /** No hace nada si el usuario ha desactivado las imágenes. Si ya hay una búsqueda en marcha, espera su turno. */
    fun completar() {
        if (!preferencias.buscarImagenes.value) return
        alcance.launch {
            turno.withLock {
                intentar {
                    // Si la app ha aprendido a buscar mejor, vuelve a intentarlo con las que se quedaron sin imagen.
                    if (preferencias.formaDeBuscar < FORMA_ACTUAL) {
                        repositorio.repetirBusquedas()
                        preferencias.formaDeBuscar = FORMA_ACTUAL
                    }
                    imagenes.limpiar(repositorio.miniaturasEnUso())
                    // De una en una para no saturar la conexión ni la página de origen.
                    for (pendiente in repositorio.recetasSinImagen()) {
                        when (val resultado = imagenes.buscar(pendiente.enlace)) {
                            is Busqueda.Encontrada -> repositorio.fijarMiniatura(pendiente.id, resultado.fichero)
                            Busqueda.SinImagen -> repositorio.marcarImagenBuscada(pendiente.id)
                            Busqueda.SinConexion -> break // se reintentará al volver a abrir la app
                        }
                    }
                }
            }
        }
    }

    private companion object {
        const val FORMA_ACTUAL = 2 // 2: abre las redes sociales en un navegador si la petición simple no basta
    }
}
