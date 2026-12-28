package es.recetario.ui.lista

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import es.recetario.contenedor
import es.recetario.datos.RecetasRepositorio
import es.recetario.dominio.Categoria
import es.recetario.dominio.Contadores
import es.recetario.dominio.Filtro
import es.recetario.dominio.FiltroRecetas
import es.recetario.dominio.Plataforma
import es.recetario.dominio.Receta
import es.recetario.ui.comun.intentar
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Panel de una categoría. [portada] es la imagen de su receta más reciente, si la tiene. */
data class PanelCategoria(val categoria: Categoria, val recetas: Int, val portada: String?)

/** @property plataformas solo las que tienen alguna receta, para no mostrar filtros que no sirven. */
data class EstadoLista(
    val cargando: Boolean = true,
    val visibles: List<Receta> = emptyList(),
    val paneles: List<PanelCategoria> = emptyList(),
    val contadores: Contadores = Contadores(),
    val portadaSinClasificar: String? = null,
    val plataformas: List<Plataforma> = emptyList(),
)

class ListaViewModel(private val repositorio: RecetasRepositorio) : ViewModel() {

    private val _filtro = MutableStateFlow(Filtro())

    /** Se expone aparte del resultado para que el campo de búsqueda responda al instante. */
    val filtro: StateFlow<Filtro> = _filtro.asStateFlow()

    /** Se recalcula al cambiar las recetas, las categorías o cualquier filtro. */
    val estado: StateFlow<EstadoLista> =
        combine(repositorio.recetas, repositorio.categorias, _filtro) { recetas, categorias, filtro ->
            val contadores = FiltroRecetas.contar(recetas)
            // Las recetas llegan de la más nueva a la más antigua: la primera con imagen es la portada.
            // Si se puede, no se repite la foto de otro panel.
            val usadas = mutableSetOf<String>()
            fun portada(condicion: (Receta) -> Boolean): String? {
                val opciones = recetas.filter(condicion).mapNotNull { it.miniatura }
                return (opciones.firstOrNull { it !in usadas } ?: opciones.firstOrNull())?.also { usadas += it }
            }
            EstadoLista(
                cargando = false,
                visibles = FiltroRecetas.aplicar(recetas, filtro),
                paneles = categorias.map { categoria ->
                    PanelCategoria(categoria, contadores.porCategoria[categoria.id] ?: 0, portada { categoria in it.categorias })
                },
                contadores = contadores,
                portadaSinClasificar = portada { it.categorias.isEmpty() },
                plataformas = Plataforma.entries.filter { plataforma ->
                    plataforma in filtro.plataformas || recetas.any { it.plataforma == plataforma }
                },
            )
        }
            .flowOn(Dispatchers.Default) // el filtrado no bloquea la interfaz
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), EstadoLista())

    init {
        viewModelScope.launch {
            // Si se borra una categoría que estaba marcada, se retira del filtro.
            repositorio.categorias.collect { categorias ->
                val existentes = categorias.map { it.id }.toSet()
                _filtro.update { it.copy(categorias = it.categorias intersect existentes) }
            }
        }
    }

    fun buscar(texto: String) = _filtro.update { it.copy(texto = texto) }

    /** Chip "Todas": desmarca las categorías y conserva la búsqueda y los demás filtros. */
    fun mostrarTodas() = _filtro.update { it.copy(categorias = emptySet(), sinClasificar = false) }

    fun alternarCategoria(id: Long) = _filtro.update { it.copy(categorias = it.categorias.alternar(id)) }

    fun alternarSinClasificar() = _filtro.update { it.copy(sinClasificar = !it.sinClasificar) }

    fun alternarPlataforma(plataforma: Plataforma) =
        _filtro.update { it.copy(plataformas = it.plataformas.alternar(plataforma)) }

    fun alternarFavoritas() = _filtro.update { it.copy(soloFavoritas = !it.soloFavoritas) }

    fun quitarFiltros() {
        _filtro.value = Filtro()
    }

    fun marcarFavorita(receta: Receta) {
        viewModelScope.launch { intentar { repositorio.marcarFavorita(receta.id, !receta.favorita) } }
    }

    private fun <T> Set<T>.alternar(elemento: T): Set<T> = if (elemento in this) this - elemento else this + elemento

    companion object {
        val Fabrica = viewModelFactory { initializer { ListaViewModel(contenedor.repositorio) } }
    }
}
