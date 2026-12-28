package es.recetario.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import es.recetario.R
import es.recetario.ui.ajustes.AjustesPantalla
import es.recetario.ui.categorias.CategoriasPantalla
import es.recetario.ui.compra.CompraPantalla
import es.recetario.ui.comun.Icono
import es.recetario.ui.detalle.DetallePantalla
import es.recetario.ui.editor.EditorPantalla
import es.recetario.ui.lista.ListaPantalla

/** Direcciones de las pantallas y nombres de sus argumentos. */
object Rutas {
    const val ID = "id"
    const val NUEVO_INGREDIENTE = "nuevoIngrediente"
    const val RECETAS = "recetas"
    const val COMPRA = "compra"
    const val AJUSTES = "ajustes"
    const val CATEGORIAS = "categorias"
    const val DETALLE = "receta/{$ID}"
    const val EDITOR = "receta/{$ID}/editar?$NUEVO_INGREDIENTE={$NUEVO_INGREDIENTE}"

    fun detalle(id: Long) = "receta/$id"
    fun editor(id: Long, nuevoIngrediente: Boolean = false) = "receta/$id/editar?$NUEVO_INGREDIENTE=$nuevoIngrediente"
}

private enum class Seccion(val ruta: String, val texto: String, @DrawableRes val icono: Int, @DrawableRes val iconoActivo: Int) {
    RECETAS(Rutas.RECETAS, "Recetas", R.drawable.ic_recetas, R.drawable.ic_recetas_llena),
    COMPRA(Rutas.COMPRA, "Compra", R.drawable.ic_compra, R.drawable.ic_compra_llena),
    AJUSTES(Rutas.AJUSTES, "Ajustes", R.drawable.ic_ajustes, R.drawable.ic_ajustes_lleno),
}

@Composable
fun Navegacion(recetaPendiente: Long?, alAbrirPendiente: () -> Unit) {
    val navegador = rememberNavController()
    val entrada by navegador.currentBackStackEntryAsState()
    val ruta = entrada?.destination?.route

    // Hasta que hay una pantalla cargada no se puede navegar a otra.
    val preparado = entrada != null
    LaunchedEffect(recetaPendiente, preparado) {
        if (preparado && recetaPendiente != null) {
            navegador.navigate(Rutas.detalle(recetaPendiente))
            alAbrirPendiente()
        }
    }

    Scaffold(
        // La barra solo aparece en las tres secciones principales.
        bottomBar = { if (Seccion.entries.any { it.ruta == ruta }) BarraInferior(ruta) { navegador.irASeccion(it) } },
        contentWindowInsets = WindowInsets(0.dp), // cada pantalla gestiona sus propios márgenes
    ) { margen ->
        NavHost(
            navController = navegador,
            startDestination = Rutas.RECETAS,
            modifier = Modifier.padding(margen).consumeWindowInsets(margen),
        ) {
            composable(Rutas.RECETAS) {
                ListaPantalla(
                    alAbrir = { navegador.navigate(Rutas.detalle(it)) },
                    alGestionarCategorias = { navegador.navigate(Rutas.CATEGORIAS) },
                )
            }
            composable(Rutas.COMPRA) { CompraPantalla() }
            composable(Rutas.AJUSTES) { AjustesPantalla(alGestionarCategorias = { navegador.navigate(Rutas.CATEGORIAS) }) }
            composable(Rutas.CATEGORIAS) { CategoriasPantalla(alVolver = { navegador.popBackStack() }) }
            composable(Rutas.DETALLE, arguments = listOf(navArgument(Rutas.ID) { type = NavType.LongType })) {
                DetallePantalla(
                    alVolver = { navegador.popBackStack() },
                    alEditar = { id, nuevoIngrediente -> navegador.navigate(Rutas.editor(id, nuevoIngrediente)) },
                    alVerCompra = { navegador.irASeccion(Rutas.COMPRA) },
                )
            }
            composable(
                Rutas.EDITOR,
                arguments = listOf(
                    navArgument(Rutas.ID) { type = NavType.LongType },
                    navArgument(Rutas.NUEVO_INGREDIENTE) { type = NavType.BoolType; defaultValue = false },
                ),
            ) {
                EditorPantalla(
                    alVolver = { navegador.popBackStack() },
                    alAbrirReceta = { navegador.navigate(Rutas.detalle(it)) },
                )
            }
        }
    }
}

@Composable
private fun BarraInferior(rutaActual: String?, alElegir: (String) -> Unit) = NavigationBar {
    Seccion.entries.forEach { seccion ->
        val activa = seccion.ruta == rutaActual
        NavigationBarItem(
            selected = activa,
            onClick = { if (!activa) alElegir(seccion.ruta) },
            icon = { Icono(if (activa) seccion.iconoActivo else seccion.icono, null) },
            label = { Text(seccion.texto) },
        )
    }
}

/** Cambia de sección conservando el estado de cada una y sin acumular pantallas al volver atrás. */
private fun NavHostController.irASeccion(ruta: String) = navigate(ruta) {
    popUpTo(graph.findStartDestination().id) { saveState = true }
    launchSingleTop = true
    restoreState = true
}
