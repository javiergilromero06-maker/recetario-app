package es.recetario.ui.editor

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import es.recetario.contenedor
import es.recetario.datos.RecetaExistente
import es.recetario.datos.RecetasRepositorio
import es.recetario.dominio.AnalizadorEnlace
import es.recetario.dominio.Categoria
import es.recetario.dominio.EscaladorRaciones
import es.recetario.dominio.FormatoCantidad
import es.recetario.dominio.Ingrediente
import es.recetario.dominio.LectorCantidad
import es.recetario.dominio.Lectura
import es.recetario.dominio.Unidad
import es.recetario.dominio.Validador
import es.recetario.ui.Rutas
import es.recetario.ui.comun.intentar
import java.io.Serializable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Fila de ingrediente tal como se escribe. La cantidad es texto hasta que se valida. */
data class FilaIngrediente(
    val clave: Int, // identifica la fila en pantalla aunque se borren otras
    val nombre: String = "",
    val cantidad: String = "",
    val unidad: Unidad = Unidad.UNIDAD,
) : Serializable {
    val vacia: Boolean get() = nombre.isBlank() && cantidad.isBlank()
    val errorNombre: String? get() = if (nombre.isBlank() && !vacia) "Escribe el ingrediente." else null
    val errorCantidad: String?
        get() = if (LectorCantidad.leer(cantidad) == Lectura.Invalida) "Usa un número, como 1,5 o 1/2." else null
}

/** Contenido del formulario. Es Serializable para conservarlo si Android cierra la app en segundo plano. */
data class Formulario(
    val titulo: String = "",
    val enlace: String = "",
    val raciones: String = "",
    val notas: String = "",
    val seleccion: Set<Long> = emptySet(),
    val ingredientes: List<FilaIngrediente> = emptyList(),
) : Serializable {
    val errorTitulo: String? get() = Validador.titulo(titulo)
    val errorEnlace: String? get() = Validador.enlace(enlace)
    val errorRaciones: String?
        get() = when {
            raciones.isBlank() -> null // opcional
            raciones.trim().toIntOrNull() in EscaladorRaciones.MINIMO..EscaladorRaciones.MAXIMO -> null
            else -> "Escribe un número del ${EscaladorRaciones.MINIMO} al ${EscaladorRaciones.MAXIMO}."
        }
    val correcto: Boolean
        get() = errorTitulo == null && errorEnlace == null && errorRaciones == null &&
            ingredientes.all { it.errorNombre == null && it.errorCantidad == null }
}

data class EstadoEditor(
    val cargado: Boolean = false,
    val formulario: Formulario = Formulario(),
    val categorias: List<Categoria> = emptyList(),
    val duplicada: RecetaExistente? = null,
    val conCambios: Boolean = false,
    val mostrarErrores: Boolean = false,
    val guardando: Boolean = false,
    val cerrar: Boolean = false,
    val fallo: String? = null,
)

class EditorViewModel(private val guardado: SavedStateHandle, private val repositorio: RecetasRepositorio) : ViewModel() {

    private val id: Long = checkNotNull(guardado[Rutas.ID]) { "Falta el id de la receta" }
    private val _estado = MutableStateFlow(EstadoEditor())
    val estado: StateFlow<EstadoEditor> = _estado.asStateFlow()

    // Formulario tal como estaba al abrir, para saber si hay cambios sin guardar.
    private var original = Formulario()

    init {
        viewModelScope.launch { cargar() }
        viewModelScope.launch {
            repositorio.categorias.collect { categorias -> _estado.update { it.copy(categorias = categorias) } }
        }
        viewModelScope.launch {
            _estado.map { AnalizadorEnlace.extraer(it.formulario.enlace) }.distinctUntilChanged().collectLatest { enlace ->
                val existente = enlace?.let { intentar { repositorio.buscarDuplicada(it, excluida = id) }.getOrNull() }
                _estado.update { it.copy(duplicada = existente) }
            }
        }
    }

    private suspend fun cargar() {
        val receta = intentar { repositorio.obtenerReceta(id) }.getOrNull()
        if (receta == null) {
            _estado.update { it.copy(cerrar = true) }
            return
        }
        original = Formulario(
            titulo = receta.titulo,
            enlace = receta.enlace,
            raciones = receta.racionesBase?.toString().orEmpty(),
            notas = receta.notas,
            seleccion = receta.categorias.map { it.id }.toSet(),
            ingredientes = receta.ingredientes.mapIndexed { i, ingrediente ->
                FilaIngrediente(i, ingrediente.nombre, FormatoCantidad.editable(ingrediente.cantidad), ingrediente.unidad)
            },
        )
        // Si Android cerró la app a mitad de la edición, se recupera lo que se estaba escribiendo.
        val recuperado = guardado.get<Formulario>(FORMULARIO)
        val inicial = recuperado
            ?: if (guardado.get<Boolean>(Rutas.NUEVO_INGREDIENTE) == true) original.conFilaNueva() else original
        _estado.update { it.copy(cargado = true, formulario = inicial, conCambios = hayCambios(inicial)) }
    }

    fun cambiar(transformar: (Formulario) -> Formulario) {
        val nuevo = transformar(_estado.value.formulario)
        guardado[FORMULARIO] = nuevo
        _estado.update { it.copy(formulario = nuevo, conCambios = hayCambios(nuevo), fallo = null) }
    }

    fun alternarCategoria(id: Long) = cambiar {
        it.copy(seleccion = if (id in it.seleccion) it.seleccion - id else it.seleccion + id)
    }

    fun crearCategoria(nombre: String) {
        viewModelScope.launch {
            intentar { repositorio.crearCategoria(nombre) }
                .onSuccess(::alternarCategoria)
                .onFailure { _estado.update { it.copy(fallo = "No se ha podido crear la categoría.") } }
        }
    }

    fun anadirIngrediente() = cambiar { it.conFilaNueva() }

    fun quitarIngrediente(clave: Int) = cambiar { formulario ->
        formulario.copy(ingredientes = formulario.ingredientes.filter { it.clave != clave })
    }

    fun cambiarIngrediente(fila: FilaIngrediente) = cambiar { formulario ->
        formulario.copy(ingredientes = formulario.ingredientes.map { if (it.clave == fila.clave) fila else it })
    }

    fun guardar() {
        val actual = _estado.value
        if (!actual.cargado || actual.guardando || actual.cerrar) return
        val formulario = actual.formulario
        val enlace = AnalizadorEnlace.extraer(formulario.enlace)
        if (!formulario.correcto || enlace == null) {
            _estado.update { it.copy(mostrarErrores = true, fallo = "Revisa los campos marcados.") }
            return
        }
        _estado.update { it.copy(guardando = true, fallo = null) }
        viewModelScope.launch {
            intentar {
                // Se relee para no pisar datos que el formulario no edita, como la favorita.
                val receta = checkNotNull(repositorio.obtenerReceta(id)) { "La receta ya no existe" }
                val editada = receta.copy(
                    titulo = formulario.titulo,
                    enlace = enlace,
                    plataforma = AnalizadorEnlace.plataforma(enlace),
                    racionesBase = formulario.raciones.trim().toIntOrNull(),
                    notas = formulario.notas,
                    ingredientes = formulario.ingredientes.filterNot { it.vacia }.map(::aIngrediente),
                )
                repositorio.guardarReceta(editada, formulario.seleccion)
            }
                .onSuccess { _estado.update { it.copy(cerrar = true) } }
                .onFailure {
                    _estado.update { it.copy(guardando = false, fallo = "No se ha podido guardar. Inténtalo de nuevo.") }
                }
        }
    }

    private fun aIngrediente(fila: FilaIngrediente) = Ingrediente(
        nombre = fila.nombre.trim(),
        cantidad = (LectorCantidad.leer(fila.cantidad) as? Lectura.Valida)?.valor?.takeIf { fila.unidad != Unidad.AL_GUSTO },
        unidad = fila.unidad,
    )

    // Una fila vacía recién añadida no cuenta como cambio.
    private fun hayCambios(formulario: Formulario) = formulario.sinFilasVacias() != original.sinFilasVacias()

    private fun Formulario.sinFilasVacias() = copy(ingredientes = ingredientes.filterNot { it.vacia })

    private fun Formulario.conFilaNueva() =
        copy(ingredientes = ingredientes + FilaIngrediente(clave = (ingredientes.maxOfOrNull { it.clave } ?: -1) + 1))

    companion object {
        private const val FORMULARIO = "formulario"
        val Fabrica = viewModelFactory {
            initializer { EditorViewModel(createSavedStateHandle(), contenedor.repositorio) }
        }
    }
}
