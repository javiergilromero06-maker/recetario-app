package es.recetario.ui.categorias

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import es.recetario.R
import es.recetario.dominio.Validador
import es.recetario.ui.comun.BotonIcono
import es.recetario.ui.comun.DialogoBorrar
import es.recetario.ui.comun.DialogoTexto
import es.recetario.ui.comun.EstadoVacio
import es.recetario.ui.comun.Icono
import es.recetario.ui.comun.cuenta
import es.recetario.ui.tema.EstiloCategoria

/** Crear, renombrar y borrar categorías. */
@Composable
fun CategoriasPantalla(alVolver: () -> Unit, modelo: CategoriasViewModel = viewModel(factory = CategoriasViewModel.Fabrica)) {
    val categorias by modelo.categorias.collectAsStateWithLifecycle()
    val avisos = remember { SnackbarHostState() }
    var creando by rememberSaveable { mutableStateOf(false) }
    var renombrada by rememberSaveable { mutableStateOf<Long?>(null) } // id de la categoría en edición
    var borrada by rememberSaveable { mutableStateOf<Long?>(null) } // id pendiente de confirmar

    LaunchedEffect(Unit) { modelo.avisos.collect { avisos.showSnackbar(it) } }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Categorías") },
                navigationIcon = { BotonIcono(R.drawable.ic_atras, "Volver", alPulsar = alVolver) },
            )
        },
        snackbarHost = { SnackbarHost(avisos) },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                text = { Text("Nueva categoría") },
                icon = { Icono(R.drawable.ic_anadir, null) },
                onClick = { creando = true },
            )
        },
    ) { margen ->
        val actuales = categorias
        if (actuales != null && actuales.isEmpty()) {
            EstadoVacio("No hay categorías", "Las recetas nuevas se guardarán en «${Validador.SIN_CLASIFICAR}».", Modifier.padding(margen))
        } else {
            LazyColumn(Modifier.fillMaxSize().padding(margen), contentPadding = PaddingValues(bottom = 96.dp)) {
                items(actuales.orEmpty(), key = { it.categoria.id }) { (categoria, recetas) ->
                    val estilo = EstiloCategoria.de(categoria.nombre)
                    ListItem(
                        leadingContent = {
                            Box(Modifier.size(44.dp).clip(MaterialTheme.shapes.small).background(estilo.color), contentAlignment = Alignment.Center) {
                                Icono(estilo.icono, null, color = estilo.sobreColor)
                            }
                        },
                        supportingContent = { Text(cuenta(recetas, "receta", "recetas")) },
                        trailingContent = {
                            Row {
                                BotonIcono(R.drawable.ic_editar, "Renombrar ${categoria.nombre}") { renombrada = categoria.id }
                                BotonIcono(R.drawable.ic_borrar, "Borrar ${categoria.nombre}") { borrada = categoria.id }
                            }
                        },
                    ) { Text(categoria.nombre, style = MaterialTheme.typography.titleMedium) }
                }
            }
        }
    }

    val existentes = categorias.orEmpty().map { it.categoria }
    if (creando) {
        DialogoTexto(
            titulo = "Nueva categoría",
            etiqueta = "Nombre",
            confirmar = "Crear",
            validar = { Validador.categoria(it, existentes) },
            alConfirmar = {
                creando = false
                modelo.crear(it)
            },
            alCancelar = { creando = false },
        )
    }
    existentes.firstOrNull { it.id == renombrada }?.let { categoria ->
        DialogoTexto(
            titulo = "Renombrar categoría",
            etiqueta = "Nombre",
            confirmar = "Renombrar",
            inicial = categoria.nombre,
            validar = { Validador.categoria(it, existentes, idPropio = categoria.id) },
            alConfirmar = {
                renombrada = null
                modelo.renombrar(categoria.id, it)
            },
            alCancelar = { renombrada = null },
        )
    }
    existentes.firstOrNull { it.id == borrada }?.let { categoria ->
        DialogoBorrar(
            titulo = "¿Borrar «${categoria.nombre}»?",
            texto = "Sus recetas no se borran. Las que se queden sin categoría pasarán a «${Validador.SIN_CLASIFICAR}».",
            confirmar = "Borrar categoría",
            alConfirmar = {
                borrada = null
                modelo.borrar(categoria.id)
            },
            alCancelar = { borrada = null },
        )
    }
}
