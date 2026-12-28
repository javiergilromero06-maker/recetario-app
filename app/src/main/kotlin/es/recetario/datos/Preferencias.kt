package es.recetario.datos

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class Tema(val etiqueta: String) { SISTEMA("Como el móvil"), CLARO("Claro"), OSCURO("Oscuro") }

/** Ajustes de la app. Son dos valores sueltos, así que no justifican una tabla. */
class Preferencias(contexto: Context) {

    private val almacen = contexto.getSharedPreferences("ajustes", Context.MODE_PRIVATE)

    private val _tema = MutableStateFlow(
        Tema.entries.firstOrNull { it.name == almacen.getString(TEMA, null) } ?: Tema.SISTEMA,
    )
    val tema: StateFlow<Tema> = _tema.asStateFlow()

    private val _buscarImagenes = MutableStateFlow(almacen.getBoolean(IMAGENES, true))

    /** Si es false, la app no se conecta nunca a Internet. */
    val buscarImagenes: StateFlow<Boolean> = _buscarImagenes.asStateFlow()

    /** Versión de la forma de buscar imágenes con la que se revisaron las recetas por última vez. */
    var formaDeBuscar: Int
        get() = almacen.getInt(FORMA, 1)
        set(valor) = almacen.edit().putInt(FORMA, valor).apply()

    fun cambiarTema(tema: Tema) {
        almacen.edit().putString(TEMA, tema.name).apply()
        _tema.value = tema
    }

    fun cambiarBuscarImagenes(activo: Boolean) {
        almacen.edit().putBoolean(IMAGENES, activo).apply()
        _buscarImagenes.value = activo
    }

    private companion object {
        const val TEMA = "tema"
        const val IMAGENES = "buscar_imagenes"
        const val FORMA = "forma_de_buscar"
    }
}
