package es.recetario.ui.detalle

import android.net.Uri
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import es.recetario.contenedor
import es.recetario.datos.Busqueda
import es.recetario.datos.GestorImagenes
import es.recetario.datos.RecetasRepositorio
import es.recetario.dominio.EscaladorRaciones
import es.recetario.dominio.FormatoCantidad
import es.recetario.dominio.Receta
import es.recetario.dominio.SumadorCompra
import es.recetario.ui.Rutas
import es.recetario.ui.comun.cuenta
import es.recetario.ui.comun.intentar
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Ingrediente listo para mostrar, con la cantidad ya ajustada y redondeada. */
data class IngredienteVisible(val cantidad: String, val nombre: String)

sealed interface EstadoDetalle {
    data object Cargando : EstadoDetalle
    data object NoExiste : EstadoDetalle

    /** @property raciones raciones elegidas, o null si la receta no indica las suyas. */
    data class Contenido(val receta: Receta, val raciones: Int?, val ingredientes: List<IngredienteVisible>) : EstadoDetalle
}

/** Aviso temporal. Con [verCompra] ofrece ir a la lista de la compra. */
data class Aviso(val texto: String, val verCompra: Boolean = false)

class DetalleViewModel(
    private val guardado: SavedStateHandle,
    private val repositorio: RecetasRepositorio,
    private val imagenes: GestorImagenes,
) : ViewModel() {

    private val id: Long = checkNotNull(guardado[Rutas.ID]) { "Falta el id de la receta" }

    // null = usar las raciones de la receta. El ajuste vive aquí y nunca se guarda en la receta.
    private val racionesElegidas = guardado.getStateFlow<Int?>(RACIONES, null)

    private val canalAvisos = Channel<Aviso>(Channel.BUFFERED)
    val avisos: Flow<Aviso> = canalAvisos.receiveAsFlow()

    val estado: StateFlow<EstadoDetalle> =
        combine(repositorio.observarReceta(id), racionesElegidas) { receta, elegidas ->
            if (receta == null) EstadoDetalle.NoExiste else contenido(receta, elegidas)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), EstadoDetalle.Cargando)

    private fun contenido(receta: Receta, elegidas: Int?): EstadoDetalle.Contenido {
        val base = receta.racionesBase
        val raciones = if (base == null) null else elegidas ?: base
        val visibles = receta.ingredientes.map { ingrediente ->
            // Sin raciones base no hay ajuste posible: se muestran las cantidades originales.
            val cantidad = EscaladorRaciones.mostrada(ingrediente, raciones ?: 1, base)
            IngredienteVisible(FormatoCantidad.cantidad(cantidad, ingrediente.unidad), ingrediente.nombre)
        }
        return EstadoDetalle.Contenido(receta, raciones, visibles)
    }

    fun cambiarRaciones(raciones: Int) {
        guardado[RACIONES] = raciones.coerceIn(EscaladorRaciones.MINIMO, EscaladorRaciones.MAXIMO)
    }

    fun fijarRacionesBase(raciones: Int) = operar("No se han podido guardar las raciones.") {
        repositorio.fijarRacionesBase(id, raciones)
    }

    fun alternarFavorita() {
        val receta = actual()?.receta ?: return
        operar("No se ha podido cambiar la favorita.") { repositorio.marcarFavorita(id, !receta.favorita) }
    }

    /** Añade los ingredientes con las raciones que se ven en pantalla. */
    fun anadirACompra() {
        val contenido = actual() ?: return
        val lineas = SumadorCompra.desdeReceta(contenido.receta, contenido.raciones ?: 1)
        operar("No se han podido añadir los ingredientes.") {
            repositorio.anadirACompra(lineas)
            canalAvisos.send(Aviso(cuenta(lineas.size, "ingrediente añadido", "ingredientes añadidos"), verCompra = true))
        }
    }

    /** La pantalla se cierra sola: al desaparecer la receta, el estado pasa a [EstadoDetalle.NoExiste]. */
    fun borrar() = operar("No se ha podido borrar la receta.") { repositorio.borrarReceta(id) }

    private val _buscandoFoto = MutableStateFlow(false)
    val buscandoFoto: StateFlow<Boolean> = _buscandoFoto.asStateFlow()

    /** Pone una foto de la galería. @param foto null si se cierra el selector sin elegir. */
    fun ponerFoto(foto: Uri?) {
        if (foto == null) return
        operar("No se ha podido usar esa foto.") {
            repositorio.fijarMiniatura(id, checkNotNull(imagenes.guardar(foto)) { "No es una imagen válida" })
        }
    }

    /** Vuelve a pedir la imagen a la página del enlace. */
    fun buscarFoto() {
        val receta = actual()?.receta ?: return
        if (_buscandoFoto.value) return
        _buscandoFoto.value = true
        viewModelScope.launch {
            intentar {
                when (val resultado = imagenes.buscar(receta.enlace)) {
                    is Busqueda.Encontrada -> repositorio.fijarMiniatura(id, resultado.fichero)
                    Busqueda.SinImagen -> canalAvisos.send(Aviso("${receta.plataforma.etiqueta} no ofrece la imagen de este enlace. Elige una foto."))
                    Busqueda.SinConexion -> canalAvisos.send(Aviso("No hay conexión. Inténtalo más tarde."))
                }
            }.onFailure { canalAvisos.send(Aviso("No se ha podido guardar la imagen.")) }
            _buscandoFoto.value = false
        }
    }

    fun avisarEnlaceNoAbierto() {
        canalAvisos.trySend(Aviso("No se ha podido abrir el enlace."))
    }

    private fun actual() = estado.value as? EstadoDetalle.Contenido

    private fun operar(error: String, bloque: suspend () -> Unit) {
        viewModelScope.launch { intentar(bloque).onFailure { canalAvisos.send(Aviso(error)) } }
    }

    companion object {
        private const val RACIONES = "raciones"
        val Fabrica = viewModelFactory {
            initializer { DetalleViewModel(createSavedStateHandle(), contenedor.repositorio, contenedor.imagenes) }
        }
    }
}
