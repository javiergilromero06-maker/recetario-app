package es.recetario.ui.lista

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import es.recetario.R
import es.recetario.compartir.GuardarActivity
import es.recetario.dominio.Filtro
import es.recetario.dominio.Receta
import es.recetario.dominio.Validador
import es.recetario.ui.comun.BotonIcono
import es.recetario.ui.comun.ChipFiltro
import es.recetario.ui.comun.EstadoVacio
import es.recetario.ui.comun.EtiquetaPlataforma
import es.recetario.ui.comun.Foto
import es.recetario.ui.comun.FotoReceta
import es.recetario.ui.comun.Icono
import es.recetario.ui.comun.Sombra
import es.recetario.ui.comun.cuenta
import es.recetario.ui.comun.recordarTexto
import es.recetario.ui.tema.Despensa
import es.recetario.ui.tema.EstiloCategoria

private val MARGEN = 16.dp

/** Deja que una fila deslizable llegue a los bordes de la pantalla aunque la cuadrícula tenga márgenes. */
private fun Modifier.hastaElBorde() = layout { medible, limites ->
    val extra = MARGEN.roundToPx()
    val ancho = limites.maxWidth + extra * 2
    val contenido = medible.measure(limites.copy(minWidth = ancho, maxWidth = ancho))
    layout(limites.maxWidth, contenido.height) { contenido.place(-extra, 0) }
}

/**
 * Pantalla principal. La búsqueda queda fija arriba; debajo se desplazan los paneles de
 * categorías, los filtros y las fotos de las recetas.
 */
@Composable
fun ListaPantalla(
    alAbrir: (Long) -> Unit,
    alGestionarCategorias: () -> Unit,
    modelo: ListaViewModel = viewModel(factory = ListaViewModel.Fabrica),
) {
    val estado by modelo.estado.collectAsStateWithLifecycle()
    val filtro by modelo.filtro.collectAsStateWithLifecycle()
    val contexto = LocalContext.current
    val cuadricula = rememberLazyGridState()
    // Al bajar por la lista, el botón se queda en el icono para tapar menos las fotos.
    val arriba by remember { derivedStateOf { cuadricula.firstVisibleItemIndex == 0 } }
    val alAnadir = { contexto.startActivity(GuardarActivity.intentNueva(contexto)) }

    Scaffold(
        floatingActionButton = {
            ExtendedFloatingActionButton(
                text = { Text("Añadir") },
                icon = { Icono(R.drawable.ic_anadir, if (arriba) null else "Añadir") },
                onClick = alAnadir,
                expanded = arriba,
                containerColor = Despensa.Azafran,
                contentColor = Despensa.Berenjena,
            )
        },
    ) { margen ->
        Column(Modifier.fillMaxSize().padding(margen)) {
            Cabecera(filtro.texto, modelo::buscar, alGestionarCategorias)
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 156.dp),
                state = cuadricula,
                // El margen inferior evita que el botón flotante tape la última receta.
                contentPadding = PaddingValues(start = MARGEN, top = 4.dp, end = MARGEN, bottom = 96.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item(key = "categorias", span = { GridItemSpan(maxLineSpan) }) { FilaCategorias(estado, filtro, modelo) }
                if (estado.contadores.todas > 0) {
                    item(key = "filtros", span = { GridItemSpan(maxLineSpan) }) { FilaFiltros(estado, filtro, modelo) }
                }
                if (filtro.activo && estado.visibles.isNotEmpty()) {
                    item(key = "resultado", span = { GridItemSpan(maxLineSpan) }) {
                        Resultado(estado.visibles.size, modelo::quitarFiltros)
                    }
                }
                // Sin filtros, la última receta guardada ocupa todo el ancho.
                val destacada = estado.visibles.firstOrNull()?.takeIf { !filtro.activo && estado.visibles.size >= 3 }
                if (destacada != null) {
                    item(key = destacada.id, span = { GridItemSpan(maxLineSpan) }) {
                        PanelReceta(destacada, 1.35f, { alAbrir(destacada.id) }, { modelo.marcarFavorita(destacada) }, grande = true)
                    }
                }
                items(if (destacada == null) estado.visibles else estado.visibles.drop(1), key = { it.id }) { receta ->
                    PanelReceta(receta, 0.8f, { alAbrir(receta.id) }, { modelo.marcarFavorita(receta) })
                }
                if (!estado.cargando && estado.visibles.isEmpty()) {
                    item(key = "vacio", span = { GridItemSpan(maxLineSpan) }) {
                        if (estado.contadores.todas == 0) {
                            EstadoVacio(
                                titulo = "Guarda tu primera receta",
                                texto = "En Instagram, TikTok, YouTube o Facebook, pulsa Compartir y elige Recetario. También puedes pegar un enlace.",
                                accion = "Pegar un enlace",
                                alPulsar = alAnadir,
                            )
                        } else {
                            EstadoVacio(
                                titulo = "Ninguna receta coincide",
                                texto = "Prueba con otra búsqueda o quita algún filtro.",
                                accion = "Quitar filtros",
                                alPulsar = modelo::quitarFiltros,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Cabecera(texto: String, alBuscar: (String) -> Unit, alGestionarCategorias: () -> Unit) {
    val foco = LocalFocusManager.current
    val (busqueda, alEscribir) = recordarTexto(texto, alBuscar)
    Column(Modifier.padding(start = MARGEN, top = 8.dp, end = MARGEN, bottom = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Mis recetas", Modifier.weight(1f), style = MaterialTheme.typography.displaySmall)
            BotonIcono(R.drawable.ic_etiqueta, "Gestionar categorías", alPulsar = alGestionarCategorias)
        }
        TextField(
            value = busqueda,
            onValueChange = alEscribir,
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("Buscar un plato o un ingrediente", maxLines = 1, overflow = TextOverflow.Ellipsis) },
            leadingIcon = { Icono(R.drawable.ic_buscar, null) },
            trailingIcon = if (busqueda.isEmpty()) {
                null
            } else {
                { BotonIcono(R.drawable.ic_cerrar, "Borrar búsqueda") { alEscribir("") } }
            },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { foco.clearFocus() }),
            shape = CircleShape,
            singleLine = true,
            colors = TextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                focusedIndicatorColor = Color.Transparent,
                unfocusedIndicatorColor = Color.Transparent,
            ),
        )
    }
}

/** Paneles deslizables con la foto y el número de recetas. Marcar varios muestra las de cualquiera de ellos. */
@Composable
private fun FilaCategorias(estado: EstadoLista, filtro: Filtro, modelo: ListaViewModel) {
    LazyRow(Modifier.hastaElBorde(), contentPadding = PaddingValues(horizontal = MARGEN), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        item(key = "todas") {
            PanelFiltro(
                Validador.TODAS, estado.contadores.todas, portada = null, EstiloCategoria.Todas,
                marcado = filtro.todasLasCategorias, alPulsar = modelo::mostrarTodas,
            )
        }
        items(estado.paneles, key = { it.categoria.id }) { panel ->
            PanelFiltro(
                panel.categoria.nombre, panel.recetas, panel.portada, EstiloCategoria.de(panel.categoria.nombre),
                marcado = panel.categoria.id in filtro.categorias, alPulsar = { modelo.alternarCategoria(panel.categoria.id) },
            )
        }
        item(key = "sinClasificar") {
            PanelFiltro(
                Validador.SIN_CLASIFICAR, estado.contadores.sinClasificar, estado.portadaSinClasificar, EstiloCategoria.SinClasificar,
                marcado = filtro.sinClasificar, alPulsar = modelo::alternarSinClasificar,
            )
        }
    }
}

@Composable
private fun PanelFiltro(nombre: String, recetas: Int, portada: String?, estilo: EstiloCategoria, marcado: Boolean, alPulsar: () -> Unit) {
    val forma = MaterialTheme.shapes.medium
    Box(
        Modifier
            .width(108.dp)
            .height(104.dp)
            .clip(forma)
            .toggleable(value = marcado, role = Role.Checkbox, onValueChange = { alPulsar() })
            .then(if (marcado) Modifier.border(3.dp, Despensa.Azafran, forma) else Modifier),
    ) {
        // Los lectores de pantalla oyen una sola frase en lugar de cada texto por separado.
        Box(Modifier.fillMaxSize().clearAndSetSemantics { contentDescription = "$nombre, ${cuenta(recetas, "receta", "recetas")}" }) {
            Foto(portada, estilo, Modifier.fillMaxSize(), tamanoIcono = 0.dp)
            if (portada != null) Sombra(Modifier.fillMaxSize(), arriba = 0.6f)
            val color = if (portada != null) Color.White else estilo.sobreColor
            Icono(estilo.icono, null, Modifier.padding(10.dp).size(24.dp), color)
            Column(Modifier.align(Alignment.BottomStart).padding(horizontal = 10.dp, vertical = 9.dp)) {
                Text(recetas.toString(), color = color, style = MaterialTheme.typography.titleLarge)
                Text(nombre, color = color, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (marcado) {
                Box(
                    Modifier.align(Alignment.TopEnd).padding(9.dp).size(24.dp).clip(CircleShape).background(Despensa.Azafran),
                    contentAlignment = Alignment.Center,
                ) { Icono(R.drawable.ic_marca, null, Modifier.size(17.dp), Despensa.Berenjena) }
            }
        }
    }
}

@Composable
private fun FilaFiltros(estado: EstadoLista, filtro: Filtro, modelo: ListaViewModel) {
    LazyRow(Modifier.hastaElBorde(), contentPadding = PaddingValues(horizontal = MARGEN), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        item(key = "favoritas") {
            ChipFiltro("Favoritas", filtro.soloFavoritas, icono = R.drawable.ic_favorita, alPulsar = modelo::alternarFavoritas)
        }
        items(estado.plataformas, key = { it.clave }) { plataforma ->
            ChipFiltro(plataforma.etiqueta, plataforma in filtro.plataformas) { modelo.alternarPlataforma(plataforma) }
        }
    }
}

@Composable
private fun Resultado(total: Int, alQuitar: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(cuenta(total, "receta", "recetas"), Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
        TextButton(onClick = alQuitar) { Text("Quitar filtros") }
    }
}

/** Receta como panel: la foto ocupa todo y el título se lee encima. */
@Composable
private fun PanelReceta(receta: Receta, proporcion: Float, alAbrir: () -> Unit, alMarcar: () -> Unit, grande: Boolean = false) {
    Surface(
        onClick = alAbrir,
        modifier = Modifier.fillMaxWidth().aspectRatio(proporcion),
        shape = MaterialTheme.shapes.large,
        color = Color.Transparent,
        contentColor = Color.White,
    ) {
        Box {
            FotoReceta(receta, Modifier.fillMaxSize(), tamanoIcono = if (grande) 88.dp else 64.dp)
            Sombra(Modifier.fillMaxSize())
            EtiquetaPlataforma(receta.plataforma, Modifier.align(Alignment.TopStart).padding(12.dp))
            IconButton(onClick = alMarcar, modifier = Modifier.align(Alignment.TopEnd).padding(2.dp)) {
                Box(Modifier.size(34.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.45f)), contentAlignment = Alignment.Center) {
                    Icono(
                        if (receta.favorita) R.drawable.ic_favorita_llena else R.drawable.ic_favorita,
                        if (receta.favorita) "Quitar de favoritas" else "Marcar como favorita",
                        Modifier.size(20.dp),
                        if (receta.favorita) Despensa.Azafran else Color.White,
                    )
                }
            }
            Column(Modifier.align(Alignment.BottomStart).padding(14.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    receta.titulo,
                    style = if (grande) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.titleMedium,
                    maxLines = if (grande) 2 else 3,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    receta.categorias.joinToString(", ") { it.nombre }.ifEmpty { Validador.SIN_CLASIFICAR },
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White.copy(alpha = 0.85f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
