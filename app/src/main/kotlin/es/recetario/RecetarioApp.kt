package es.recetario

import android.app.Application
import android.content.Context
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewmodel.CreationExtras
import es.recetario.datos.BaseDatos
import es.recetario.datos.BuscadorImagenes
import es.recetario.datos.GestorCopias
import es.recetario.datos.GestorImagenes
import es.recetario.datos.Preferencias
import es.recetario.datos.RecetasRepositorio
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/** Punto de entrada del proceso. Conserva una única instancia de cada dependencia. */
class RecetarioApp : Application() {
    val contenedor: Contenedor by lazy { Contenedor(this) }
}

/** Inyección de dependencias manual: suficiente para una app de este tamaño. */
class Contenedor(contexto: Context) {
    // Sigue activo aunque se cierre la ventana: permite terminar de buscar una imagen tras guardar.
    private val alcance = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val preferencias: Preferencias by lazy { Preferencias(contexto) }
    val repositorio: RecetasRepositorio by lazy { RecetasRepositorio(BaseDatos.crear(contexto)) }
    val imagenes: GestorImagenes by lazy { GestorImagenes(contexto) }
    val copias: GestorCopias by lazy { GestorCopias(contexto, repositorio, imagenes) }
    val buscador: BuscadorImagenes by lazy { BuscadorImagenes(alcance, repositorio, imagenes, preferencias) }
}

/** Acceso al contenedor desde las fábricas de ViewModel. */
val CreationExtras.contenedor: Contenedor
    get() = (checkNotNull(this[APPLICATION_KEY]) { "Falta la aplicación" } as RecetarioApp).contenedor

/** Acceso al contenedor desde una ventana o un componente visual. */
val Context.contenedor: Contenedor get() = (applicationContext as RecetarioApp).contenedor
