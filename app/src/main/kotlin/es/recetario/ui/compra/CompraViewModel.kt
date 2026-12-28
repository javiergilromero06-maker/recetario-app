package es.recetario.ui.compra

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import es.recetario.contenedor
import es.recetario.datos.RecetasRepositorio
import es.recetario.dominio.LectorCantidad
import es.recetario.dominio.Lectura
import es.recetario.dominio.LineaCompra
import es.recetario.dominio.SumadorCompra
import es.recetario.dominio.Unidad
import es.recetario.ui.comun.intentar
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class CompraViewModel(private val repositorio: RecetasRepositorio) : ViewModel() {

    /** null mientras se lee por primera vez, para no mostrar "lista vacía" por error. */
    val lineas: StateFlow<List<LineaCompra>?> =
        repositorio.compra.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val canalAvisos = Channel<String>(Channel.BUFFERED)
    val avisos: Flow<String> = canalAvisos.receiveAsFlow()

    /**
     * Añade un producto a mano. Se suma a los que ya haya si es compatible.
     * @return false si los datos no son válidos.
     */
    fun anadir(nombre: String, cantidad: String, unidad: Unidad): Boolean {
        val lectura = LectorCantidad.leer(cantidad)
        if (nombre.isBlank() || lectura == Lectura.Invalida) return false
        val linea = SumadorCompra.linea(nombre, (lectura as? Lectura.Valida)?.valor, unidad)
        operar { repositorio.anadirACompra(listOf(linea)) }
        return true
    }

    fun marcar(linea: LineaCompra) = operar { repositorio.marcarCompra(linea.id, !linea.marcada) }

    fun borrar(linea: LineaCompra) = operar { repositorio.borrarCompra(linea.id) }

    fun borrarMarcadas() = operar { repositorio.borrarCompradas() }

    fun vaciar() = operar { repositorio.vaciarCompra() }

    private fun operar(bloque: suspend () -> Unit) {
        viewModelScope.launch {
            intentar(bloque).onFailure { canalAvisos.send("No se ha podido guardar el cambio. Inténtalo de nuevo.") }
        }
    }

    companion object {
        val Fabrica = viewModelFactory { initializer { CompraViewModel(contenedor.repositorio) } }
    }
}
