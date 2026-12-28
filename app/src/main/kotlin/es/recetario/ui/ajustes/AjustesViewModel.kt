package es.recetario.ui.ajustes

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import es.recetario.contenedor
import es.recetario.datos.BuscadorImagenes
import es.recetario.datos.GestorCopias
import es.recetario.datos.ModoImportacion
import es.recetario.datos.Preferencias
import es.recetario.datos.Tema
import es.recetario.dominio.ContenidoCopia
import es.recetario.dominio.CopiaInvalidaException
import es.recetario.ui.comun.cuenta
import es.recetario.ui.comun.intentar
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch

class AjustesViewModel(
    private val copias: GestorCopias,
    private val preferencias: Preferencias,
    private val buscador: BuscadorImagenes,
) : ViewModel() {

    val tema: StateFlow<Tema> = preferencias.tema

    /** Copia ya leída y validada, a la espera de que el usuario elija cómo aplicarla. */
    private val _pendiente = MutableStateFlow<ContenidoCopia?>(null)
    val pendiente: StateFlow<ContenidoCopia?> = _pendiente.asStateFlow()

    private val _ocupado = MutableStateFlow(false)
    val ocupado: StateFlow<Boolean> = _ocupado.asStateFlow()

    private val canalAvisos = Channel<String>(Channel.BUFFERED)
    val avisos: Flow<String> = canalAvisos.receiveAsFlow()

    val buscarImagenes: StateFlow<Boolean> = preferencias.buscarImagenes

    fun cambiarTema(tema: Tema) = preferencias.cambiarTema(tema)

    fun cambiarBuscarImagenes(activo: Boolean) {
        preferencias.cambiarBuscarImagenes(activo)
        buscador.completar() // al activarlo, busca ya las que falten
    }

    /** @param destino null si el usuario cierra el selector sin elegir. */
    fun exportar(destino: Uri?) {
        if (destino == null) return
        operar("No se ha podido crear la copia. Prueba con otra carpeta.") {
            canalAvisos.send("Copia creada: ${recetas(copias.exportar(destino))}.")
        }
    }

    fun leerCopia(origen: Uri?) {
        if (origen == null) return
        operar("No se ha podido leer el fichero.") { _pendiente.value = copias.leer(origen) }
    }

    fun importar(modo: ModoImportacion) {
        val copia = _pendiente.value ?: return
        _pendiente.value = null
        operar("No se ha podido importar. Tus datos no han cambiado.") {
            val resultado = copias.importar(copia, modo)
            buscador.completar()
            val omitidas = if (resultado.omitidas > 0) " ${recetas(resultado.omitidas)} ya estaban en la app." else ""
            canalAvisos.send("Importación terminada: ${recetas(resultado.anadidas)}.$omitidas")
        }
    }

    fun cancelarImportacion() {
        _pendiente.value = null
    }

    private fun recetas(cantidad: Int) = cuenta(cantidad, "receta", "recetas")

    private fun operar(error: String, bloque: suspend () -> Unit) {
        if (_ocupado.value) return
        _ocupado.value = true
        viewModelScope.launch {
            intentar(bloque).onFailure { causa ->
                // Los errores de validación ya explican qué falla en el fichero.
                canalAvisos.send(if (causa is CopiaInvalidaException) causa.message ?: error else error)
            }
            _ocupado.value = false
        }
    }

    companion object {
        val Fabrica = viewModelFactory {
            initializer { AjustesViewModel(contenedor.copias, contenedor.preferencias, contenedor.buscador) }
        }
    }
}
