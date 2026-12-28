package es.recetario.ui.categorias

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import es.recetario.contenedor
import es.recetario.datos.RecetasRepositorio
import es.recetario.dominio.Categoria
import es.recetario.dominio.FiltroRecetas
import es.recetario.ui.comun.intentar
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class CategoriaConRecetas(val categoria: Categoria, val recetas: Int)

class CategoriasViewModel(private val repositorio: RecetasRepositorio) : ViewModel() {

    /** null mientras se lee por primera vez. */
    val categorias: StateFlow<List<CategoriaConRecetas>?> =
        combine(repositorio.categorias, repositorio.recetas) { categorias, recetas ->
            val contadores = FiltroRecetas.contar(recetas).porCategoria
            categorias.map { CategoriaConRecetas(it, contadores[it.id] ?: 0) }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val canalAvisos = Channel<String>(Channel.BUFFERED)
    val avisos: Flow<String> = canalAvisos.receiveAsFlow()

    // El nombre ya llega validado desde el diálogo; la base de datos impide repetidos como última barrera.
    fun crear(nombre: String) = operar("crear") { repositorio.crearCategoria(nombre) }

    fun renombrar(id: Long, nombre: String) = operar("renombrar") { repositorio.renombrarCategoria(id, nombre) }

    fun borrar(id: Long) = operar("borrar") { repositorio.borrarCategoria(id) }

    private fun operar(verbo: String, bloque: suspend () -> Unit) {
        viewModelScope.launch {
            intentar(bloque).onFailure { canalAvisos.send("No se ha podido $verbo la categoría.") }
        }
    }

    companion object {
        val Fabrica = viewModelFactory { initializer { CategoriasViewModel(contenedor.repositorio) } }
    }
}
