package es.recetario.compartir

import android.net.Uri
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import es.recetario.contenedor
import es.recetario.datos.BuscadorImagenes
import es.recetario.datos.Busqueda
import es.recetario.datos.GestorImagenes
import es.recetario.datos.Preferencias
import es.recetario.datos.RecetaExistente
import es.recetario.datos.RecetasRepositorio
import es.recetario.dominio.AnalizadorEnlace
import es.recetario.dominio.Categoria
import es.recetario.dominio.Plataforma
import es.recetario.dominio.Validador
import es.recetario.ui.comun.intentar
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * @property enlaceFijo el enlace llegó desde otra app y es válido: se muestra sin campo de texto.
 * @property mostrarErrores los errores aparecen solo tras el primer intento de guardar.
 */
data class EstadoGuardar(
    val enlace: String = "",
    val enlaceFijo: Boolean = false,
    val titulo: String = "",
    val seleccion: Set<Long> = emptySet(),
    val categorias: List<Categoria> = emptyList(),
    val duplicada: RecetaExistente? = null,
    val miniatura: String? = null,
    val buscandoImagen: Boolean = false,
    val mostrarErrores: Boolean = false,
    val guardando: Boolean = false,
    val guardada: Boolean = false,
    val fallo: String? = null,
) {
    val plataforma: Plataforma? get() = AnalizadorEnlace.extraer(enlace)?.let(AnalizadorEnlace::plataforma)
    val errorTitulo: String? get() = if (mostrarErrores) Validador.titulo(titulo) else null
    val errorEnlace: String? get() = if (mostrarErrores) Validador.enlace(enlace) else null
}

/**
 * Guardado rápido, tanto desde "Compartir" como pegando un enlace.
 * Lo escrito se conserva en [guardado] aunque Android cierre la app en segundo plano.
 */
class GuardarViewModel(
    private val guardado: SavedStateHandle,
    private val repositorio: RecetasRepositorio,
    private val imagenes: GestorImagenes,
    private val buscador: BuscadorImagenes,
    private val preferencias: Preferencias,
) : ViewModel() {

    private val _estado = MutableStateFlow(
        EstadoGuardar(
            enlace = guardado["enlace"] ?: "",
            enlaceFijo = guardado["enlaceFijo"] ?: false,
            titulo = guardado["titulo"] ?: "",
            seleccion = guardado.get<LongArray>("seleccion")?.toSet().orEmpty(),
            miniatura = guardado["miniatura"],
        ),
    )
    val estado: StateFlow<EstadoGuardar> = _estado.asStateFlow()

    init {
        viewModelScope.launch {
            repositorio.categorias.collect { categorias -> _estado.update { it.copy(categorias = categorias) } }
        }
        viewModelScope.launch {
            // Cada vez que cambia el enlace se comprueba si ya está guardado.
            _estado.map { AnalizadorEnlace.extraer(it.enlace) }.distinctUntilChanged().collectLatest { enlace ->
                val existente = enlace?.let { intentar { repositorio.buscarDuplicada(it) }.getOrNull() }
                _estado.update { it.copy(duplicada = existente) }
            }
        }
        viewModelScope.launch {
            // La imagen se busca mientras se escribe el título, para ver enseguida de qué vídeo se trata.
            _estado.map { AnalizadorEnlace.extraer(it.enlace) }.distinctUntilChanged().collectLatest { enlace ->
                if (enlace == null || fotoPropia || !preferencias.buscarImagenes.value) return@collectLatest
                if (_estado.value.miniatura != null && enlace == guardado["enlaceConImagen"]) return@collectLatest
                _estado.update { it.copy(miniatura = null, buscandoImagen = true) }
                delay(ESPERA_ESCRITURA) // si se está escribiendo el enlace a mano, espera a que termine
                val resultado = intentar { imagenes.buscar(enlace) }.getOrNull()
                if (!fotoPropia) {
                    ponerMiniatura((resultado as? Busqueda.Encontrada)?.fichero ?: guardado["adjunta"])
                    guardado["enlaceConImagen"] = enlace
                }
                _estado.update { it.copy(buscandoImagen = false) }
            }
        }
    }

    // Una foto elegida a mano tiene prioridad sobre la que se encuentre en Internet.
    private var fotoPropia: Boolean
        get() = guardado["fotoPropia"] ?: false
        set(valor) = guardado.set("fotoPropia", valor)

    private fun ponerMiniatura(fichero: String?) {
        guardado["miniatura"] = fichero
        _estado.update { it.copy(miniatura = fichero) }
    }

    /** Imagen que algunas apps envían junto al enlace. Solo se usa si no se encuentra la del vídeo. */
    fun recibirAdjunta(imagen: Uri?) {
        if (imagen == null) return
        viewModelScope.launch {
            val fichero = intentar { imagenes.guardar(imagen) }.getOrNull() ?: return@launch
            guardado["adjunta"] = fichero
            if (!_estado.value.buscandoImagen && _estado.value.miniatura == null) ponerMiniatura(fichero)
        }
    }

    /** Foto elegida por el usuario en su galería. */
    fun ponerFoto(foto: Uri?) {
        if (foto == null) return
        viewModelScope.launch {
            val fichero = intentar { imagenes.guardar(foto) }.getOrNull()
            if (fichero == null) {
                _estado.update { it.copy(fallo = "No se ha podido usar esa foto.") }
            } else {
                fotoPropia = true
                ponerMiniatura(fichero)
            }
        }
    }

    /** Recibe el texto compartido por otra app. Puede incluir más texto además del enlace. */
    fun recibir(texto: String?) {
        val enlace = AnalizadorEnlace.extraer(texto)
        guardado["enlaceFijo"] = enlace != null
        _estado.update { it.copy(enlaceFijo = enlace != null) }
        cambiarEnlace(enlace ?: texto.orEmpty().trim())
    }

    fun cambiarEnlace(enlace: String) {
        guardado["enlace"] = enlace
        _estado.update { it.copy(enlace = enlace, fallo = null) }
    }

    fun cambiarTitulo(titulo: String) {
        guardado["titulo"] = titulo
        _estado.update { it.copy(titulo = titulo, fallo = null) }
    }

    fun alternarCategoria(id: Long) {
        _estado.update { it.copy(seleccion = if (id in it.seleccion) it.seleccion - id else it.seleccion + id) }
        guardado["seleccion"] = _estado.value.seleccion.toLongArray()
    }

    /** Crea la categoría y la deja seleccionada. */
    fun crearCategoria(nombre: String) {
        viewModelScope.launch {
            intentar { repositorio.crearCategoria(nombre) }
                .onSuccess(::alternarCategoria)
                .onFailure { _estado.update { it.copy(fallo = "No se ha podido crear la categoría.") } }
        }
    }

    fun guardar() {
        val actual = _estado.value
        if (actual.guardando || actual.guardada) return // evita guardar dos veces con un doble toque
        val enlace = AnalizadorEnlace.extraer(actual.enlace)
        if (enlace == null || Validador.titulo(actual.titulo) != null) {
            _estado.update { it.copy(mostrarErrores = true) }
            return
        }
        _estado.update { it.copy(guardando = true, fallo = null) }
        viewModelScope.launch {
            intentar { repositorio.crearReceta(actual.titulo, enlace, actual.seleccion, _estado.value.miniatura) }
                .onSuccess {
                    buscador.completar() // si la imagen aún no había llegado, se termina de buscar en segundo plano
                    _estado.update { it.copy(guardando = false, guardada = true) }
                }
                .onFailure {
                    _estado.update { it.copy(guardando = false, fallo = "No se ha podido guardar. Inténtalo de nuevo.") }
                }
        }
    }

    companion object {
        private const val ESPERA_ESCRITURA = 250L
        val Fabrica = viewModelFactory {
            initializer {
                val c = contenedor
                GuardarViewModel(createSavedStateHandle(), c.repositorio, c.imagenes, c.buscador, c.preferencias)
            }
        }
    }
}
