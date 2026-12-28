package es.recetario.ui.detalle

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import es.recetario.R
import es.recetario.dominio.EscaladorRaciones
import es.recetario.dominio.Receta
import es.recetario.dominio.Validador
import es.recetario.ui.comun.BotonIcono
import es.recetario.ui.comun.DialogoBorrar
import es.recetario.ui.comun.DialogoTexto
import es.recetario.ui.comun.EtiquetaPlataforma
import es.recetario.ui.comun.FotoReceta
import es.recetario.ui.comun.Icono
import es.recetario.ui.comun.Panel
import es.recetario.ui.comun.Sombra
import es.recetario.ui.comun.abrirEnlace
import es.recetario.ui.comun.fechaLegible
import es.recetario.ui.comun.recordarFoto
import es.recetario.ui.tema.Despensa
import es.recetario.ui.tema.EstiloCategoria

/** Ficha de una receta: la foto con el acceso al vídeo y, debajo, un panel para cada cosa. */
@Composable
fun DetallePantalla(
    alVolver: () -> Unit,
    alEditar: (id: Long, nuevoIngrediente: Boolean) -> Unit,
    alVerCompra: () -> Unit,
    modelo: DetalleViewModel = viewModel(factory = DetalleViewModel.Fabrica),
) {
    val estado by modelo.estado.collectAsStateWithLifecycle()
    val avisos = remember { SnackbarHostState() }
    var confirmarBorrado by rememberSaveable { mutableStateOf(false) }
    val elegirFoto = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia(), modelo::ponerFoto)
    val alElegirFoto = { elegirFoto.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }

    LaunchedEffect(Unit) {
        modelo.avisos.collect { aviso ->
            val resultado = avisos.showSnackbar(
                message = aviso.texto,
                actionLabel = if (aviso.verCompra) "Ver lista" else null,
                duration = SnackbarDuration.Short,
            )
            if (resultado == SnackbarResult.ActionPerformed) alVerCompra()
        }
    }
    LaunchedEffect(estado) { if (estado is EstadoDetalle.NoExiste) alVolver() }

    val contenido = estado as? EstadoDetalle.Contenido
    Scaffold(
        topBar = {
            TopAppBar(
                title = {}, // el título va en el cuerpo, donde puede ocupar varias líneas
                navigationIcon = { BotonIcono(R.drawable.ic_atras, "Volver", alPulsar = alVolver) },
                actions = {
                    if (contenido != null) {
                        val favorita = contenido.receta.favorita
                        BotonIcono(
                            recurso = if (favorita) R.drawable.ic_favorita_llena else R.drawable.ic_favorita,
                            descripcion = if (favorita) "Quitar de favoritas" else "Marcar como favorita",
                            color = if (favorita) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurface,
                            alPulsar = modelo::alternarFavorita,
                        )
                        BotonIcono(R.drawable.ic_editar, "Editar receta") { alEditar(contenido.receta.id, false) }
                        MenuReceta(alElegirFoto, modelo::buscarFoto) { confirmarBorrado = true }
                    }
                },
            )
        },
        snackbarHost = { SnackbarHost(avisos) },
    ) { margen ->
        if (contenido != null) {
            Ficha(contenido, modelo, alElegirFoto, { alEditar(contenido.receta.id, true) }, Modifier.padding(margen))
        }
    }

    if (confirmarBorrado && contenido != null) {
        DialogoBorrar(
            titulo = "¿Borrar «${contenido.receta.titulo}»?",
            texto = "Se borrarán el enlace, la imagen, los ingredientes y las notas. La lista de la compra no cambia.",
            confirmar = "Borrar receta",
            alConfirmar = {
                confirmarBorrado = false
                modelo.borrar()
            },
            alCancelar = { confirmarBorrado = false },
        )
    }
}

@Composable
private fun MenuReceta(alElegirFoto: () -> Unit, alBuscarFoto: () -> Unit, alBorrar: () -> Unit) {
    var abierto by remember { mutableStateOf(false) }
    Box {
        BotonIcono(R.drawable.ic_mas, "Más opciones") { abierto = true }
        DropdownMenu(expanded = abierto, onDismissRequest = { abierto = false }) {
            val opciones = listOf(
                Triple("Elegir otra foto", R.drawable.ic_foto, alElegirFoto),
                Triple("Buscar la imagen del enlace", R.drawable.ic_actualizar, alBuscarFoto),
                Triple("Borrar receta", R.drawable.ic_borrar, alBorrar),
            )
            opciones.forEach { (texto, icono, accion) ->
                DropdownMenuItem(
                    text = { Text(texto) },
                    onClick = {
                        abierto = false
                        accion()
                    },
                    leadingIcon = { Icono(icono, null) },
                )
            }
        }
    }
}

@Composable
private fun Ficha(
    contenido: EstadoDetalle.Contenido,
    modelo: DetalleViewModel,
    alElegirFoto: () -> Unit,
    alAnadirIngredientes: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val receta = contenido.receta
    Column(
        modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        PanelVideo(receta, modelo)
        if (receta.miniatura == null) SinFoto(modelo, alElegirFoto)
        Column(Modifier.padding(horizontal = 4.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(receta.titulo, style = MaterialTheme.typography.headlineLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (receta.categorias.isEmpty()) {
                    Etiqueta(Validador.SIN_CLASIFICAR, EstiloCategoria.SinClasificar)
                } else {
                    receta.categorias.forEach { Etiqueta(it.nombre, EstiloCategoria.de(it.nombre)) }
                }
            }
            Text(
                "Guardada el ${fechaLegible(receta.fecha)}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (receta.ingredientes.isEmpty()) {
            // Sin ingredientes no tiene sentido ajustar raciones ni añadir a la compra.
            Panel {
                Text("Ingredientes", style = MaterialTheme.typography.titleLarge)
                Text(
                    "Apúntalos para ajustar las raciones y pasarlos a la lista de la compra.",
                    Modifier.padding(top = 4.dp, bottom = 12.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedButton(onClick = alAnadirIngredientes, modifier = Modifier.fillMaxWidth()) { Text("Añadir ingredientes") }
            }
        } else {
            Panel { Raciones(receta, contenido.raciones, modelo) }
            Panel {
                Text("Ingredientes", Modifier.padding(bottom = 6.dp), style = MaterialTheme.typography.titleLarge)
                ListaIngredientes(contenido.ingredientes)
                Button(onClick = modelo::anadirACompra, modifier = Modifier.fillMaxWidth().padding(top = 14.dp).height(50.dp)) {
                    Icono(R.drawable.ic_anadir_compra, null, Modifier.size(20.dp))
                    Text("Añadir a la lista de la compra", Modifier.padding(start = 8.dp))
                }
            }
        }
        if (receta.notas.isNotBlank()) {
            Panel {
                Text("Notas", Modifier.padding(bottom = 6.dp), style = MaterialTheme.typography.titleLarge)
                SelectionContainer { Text(receta.notas, style = MaterialTheme.typography.bodyLarge) }
            }
        }
    }
}

/** Foto grande con el botón para abrir la publicación. Tocar la foto también la abre. */
@Composable
private fun PanelVideo(receta: Receta, modelo: DetalleViewModel) {
    val contexto = LocalContext.current
    val foto by recordarFoto(receta.miniatura)
    // Se respeta la forma de la imagen, sin que una vertical ocupe toda la pantalla.
    val proporcion = foto?.let { (it.width.toFloat() / it.height).coerceIn(0.92f, 1.6f) } ?: 1.6f
    val alVer = { if (!contexto.abrirEnlace(receta.enlace)) modelo.avisarEnlaceNoAbierto() }
    Surface(onClick = alVer, modifier = Modifier.fillMaxWidth().aspectRatio(proporcion), shape = MaterialTheme.shapes.extraLarge, color = Color.Transparent) {
        Box {
            FotoReceta(receta, Modifier.fillMaxSize(), tamanoIcono = 96.dp)
            Sombra(Modifier.fillMaxSize())
            EtiquetaPlataforma(receta.plataforma, Modifier.align(Alignment.TopStart).padding(16.dp))
            Button(
                onClick = alVer,
                modifier = Modifier.align(Alignment.BottomCenter).padding(16.dp).fillMaxWidth().height(54.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Despensa.Azafran, contentColor = Despensa.Berenjena),
            ) {
                Icono(R.drawable.ic_reproducir, null, Modifier.size(24.dp))
                Text("Ver vídeo", Modifier.padding(start = 6.dp), style = MaterialTheme.typography.titleMedium)
            }
        }
    }
}

/** Qué hacer cuando la receta no tiene imagen: buscarla otra vez o poner una foto propia. */
@Composable
private fun SinFoto(modelo: DetalleViewModel, alElegirFoto: () -> Unit) {
    val buscando by modelo.buscandoFoto.collectAsStateWithLifecycle()
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedButton(onClick = modelo::buscarFoto, modifier = Modifier.weight(1f), enabled = !buscando) {
            if (buscando) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp) else Text("Buscar imagen", maxLines = 1)
        }
        OutlinedButton(onClick = alElegirFoto, modifier = Modifier.weight(1f)) { Text("Elegir foto", maxLines = 1) }
    }
}

@Composable
private fun Etiqueta(texto: String, estilo: EstiloCategoria) {
    Surface(shape = CircleShape, color = estilo.color, contentColor = estilo.sobreColor) {
        Row(
            Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icono(estilo.icono, null, Modifier.size(16.dp))
            Text(texto, style = MaterialTheme.typography.labelMedium)
        }
    }
}

/** Botones − y + para ajustar las raciones. Si la receta no indica las suyas, primero las pide. */
@Composable
private fun Raciones(receta: Receta, raciones: Int?, modelo: DetalleViewModel) {
    var pidiendo by rememberSaveable { mutableStateOf(false) }
    if (raciones == null) {
        Text("Raciones", style = MaterialTheme.typography.titleLarge)
        Text(
            "Indica para cuántas son estas cantidades y podrás ajustarlas.",
            Modifier.padding(top = 4.dp, bottom = 12.dp),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        OutlinedButton(onClick = { pidiendo = true }, modifier = Modifier.fillMaxWidth()) { Text("Indicar raciones") }
    } else {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Raciones", style = MaterialTheme.typography.titleLarge)
                if (raciones != receta.racionesBase) {
                    Text(
                        "Receta original para ${receta.racionesBase}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            FilledTonalIconButton(onClick = { modelo.cambiarRaciones(raciones - 1) }, enabled = raciones > EscaladorRaciones.MINIMO) {
                Icono(R.drawable.ic_menos, "Una ración menos")
            }
            Text(raciones.toString(), Modifier.width(56.dp), textAlign = TextAlign.Center, style = MaterialTheme.typography.headlineLarge)
            FilledTonalIconButton(onClick = { modelo.cambiarRaciones(raciones + 1) }, enabled = raciones < EscaladorRaciones.MAXIMO) {
                Icono(R.drawable.ic_anadir, "Una ración más")
            }
        }
    }
    if (pidiendo) {
        DialogoTexto(
            titulo = "Raciones de la receta",
            etiqueta = "Número de raciones",
            confirmar = "Guardar",
            validar = ::errorRaciones,
            alConfirmar = {
                pidiendo = false
                modelo.fijarRacionesBase(it.toInt())
            },
            alCancelar = { pidiendo = false },
        )
    }
}

private fun errorRaciones(texto: String): String? =
    if (texto.trim().toIntOrNull() in EscaladorRaciones.MINIMO..EscaladorRaciones.MAXIMO) null
    else "Escribe un número del ${EscaladorRaciones.MINIMO} al ${EscaladorRaciones.MAXIMO}."

@Composable
private fun ListaIngredientes(ingredientes: List<IngredienteVisible>) {
    ingredientes.forEachIndexed { posicion, ingrediente ->
        if (posicion > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Row(Modifier.padding(vertical = 11.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Text(ingrediente.nombre, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
            Text(ingrediente.cantidad, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold)
        }
    }
}
