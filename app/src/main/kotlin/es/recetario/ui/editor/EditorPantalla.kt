package es.recetario.ui.editor

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import es.recetario.R
import es.recetario.dominio.Unidad
import es.recetario.ui.comun.AvisoDuplicada
import es.recetario.ui.comun.BotonIcono
import es.recetario.ui.comun.DialogoBorrar
import es.recetario.ui.comun.Icono
import es.recetario.ui.comun.Panel
import es.recetario.ui.comun.SelectorCategorias
import es.recetario.ui.comun.SelectorUnidad
import es.recetario.ui.comun.recordarTexto

/** Edición completa: todo lo opcional se rellena aquí, después del guardado rápido. */
@Composable
fun EditorPantalla(
    alVolver: () -> Unit,
    alAbrirReceta: (Long) -> Unit,
    modelo: EditorViewModel = viewModel(factory = EditorViewModel.Fabrica),
) {
    val estado by modelo.estado.collectAsStateWithLifecycle()
    var confirmarSalida by rememberSaveable { mutableStateOf(false) }
    val alSalir = { if (estado.conCambios) confirmarSalida = true else alVolver() }

    LaunchedEffect(estado.cerrar) { if (estado.cerrar) alVolver() }
    BackHandler(enabled = estado.conCambios && !estado.cerrar) { confirmarSalida = true }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Editar receta") },
                navigationIcon = { BotonIcono(R.drawable.ic_cerrar, "Cerrar", alPulsar = alSalir) },
                actions = { TextButton(onClick = modelo::guardar, enabled = estado.cargado && !estado.guardando) { Text("Guardar") } },
            )
        },
    ) { margen ->
        if (estado.cargado) Campos(estado, modelo, alAbrirReceta, Modifier.padding(margen).imePadding())
    }

    if (confirmarSalida) {
        DialogoBorrar(
            titulo = "¿Descartar los cambios?",
            texto = "Lo que has cambiado en esta receta no se guardará.",
            confirmar = "Descartar",
            alConfirmar = alVolver,
            alCancelar = { confirmarSalida = false },
        )
    }
}

@Composable
private fun Campos(estado: EstadoEditor, modelo: EditorViewModel, alAbrirReceta: (Long) -> Unit, modifier: Modifier) {
    val formulario = estado.formulario
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, top = 8.dp, end = 16.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        estado.fallo?.let { fallo ->
            item(key = "fallo") { Text(fallo, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium) }
        }
        item(key = "titulo") {
            CampoTexto("Título", formulario.titulo, formulario.errorTitulo.takeIf { estado.mostrarErrores }) { texto ->
                modelo.cambiar { it.copy(titulo = texto) }
            }
        }
        item(key = "enlace") {
            CampoTexto(
                "Enlace",
                formulario.enlace,
                formulario.errorEnlace.takeIf { estado.mostrarErrores },
                teclado = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Next),
            ) { texto -> modelo.cambiar { it.copy(enlace = texto) } }
        }
        estado.duplicada?.let { existente ->
            item(key = "duplicada") { AvisoDuplicada(existente, alAbrir = { alAbrirReceta(existente.id) }) }
        }
        item(key = "categorias") {
            Column {
                Encabezado("Categorías")
                SelectorCategorias(estado.categorias, formulario.seleccion, modelo::alternarCategoria, modelo::crearCategoria)
            }
        }
        item(key = "raciones") {
            CampoTexto(
                "Raciones de la receta",
                formulario.raciones,
                formulario.errorRaciones, // se avisa mientras se escribe
                teclado = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Next),
            ) { texto -> modelo.cambiar { it.copy(raciones = texto) } }
        }
        item(key = "ingredientes") { Encabezado("Ingredientes") }
        items(formulario.ingredientes, key = { "ingrediente-${it.clave}" }) { fila ->
            FilaEditable(
                fila = fila,
                mostrarErrores = estado.mostrarErrores,
                alCambiar = modelo::cambiarIngrediente,
                alQuitar = { modelo.quitarIngrediente(fila.clave) },
            )
        }
        item(key = "anadir") {
            OutlinedButton(onClick = modelo::anadirIngrediente, modifier = Modifier.fillMaxWidth()) {
                Icono(R.drawable.ic_anadir, null, Modifier.size(20.dp))
                Text("Añadir ingrediente", Modifier.padding(start = 8.dp))
            }
        }
        item(key = "notas") {
            val (notas, alEscribir) = recordarTexto(formulario.notas) { texto -> modelo.cambiar { it.copy(notas = texto) } }
            OutlinedTextField(
                value = notas,
                onValueChange = alEscribir,
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Notas") },
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                minLines = 4,
            )
        }
    }
}

@Composable
private fun Encabezado(texto: String) {
    Text(texto, style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(top = 8.dp, bottom = 4.dp))
}

@Composable
private fun CampoTexto(
    etiqueta: String,
    valor: String,
    error: String?,
    modifier: Modifier = Modifier,
    activo: Boolean = true,
    teclado: KeyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Next),
    alCambiar: (String) -> Unit,
) {
    val (texto, alEscribir) = recordarTexto(valor, alCambiar)
    OutlinedTextField(
        value = texto,
        onValueChange = alEscribir,
        modifier = modifier.fillMaxWidth(),
        enabled = activo,
        label = { Text(etiqueta) },
        isError = error != null,
        supportingText = error?.let { { Text(it) } },
        keyboardOptions = teclado,
        singleLine = true,
    )
}

/** Ingrediente en dos líneas: el nombre arriba y, debajo, la cantidad con su unidad. */
@Composable
private fun FilaEditable(fila: FilaIngrediente, mostrarErrores: Boolean, alCambiar: (FilaIngrediente) -> Unit, alQuitar: () -> Unit) {
    val alGusto = fila.unidad == Unidad.AL_GUSTO
    Panel(relleno = PaddingValues(start = 14.dp, top = 10.dp, end = 6.dp, bottom = 14.dp)) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CampoTexto(
                    "Ingrediente",
                    fila.nombre,
                    fila.errorNombre.takeIf { mostrarErrores },
                    Modifier.weight(1f),
                ) { alCambiar(fila.copy(nombre = it)) }
                BotonIcono(R.drawable.ic_borrar, "Quitar ingrediente", alPulsar = alQuitar)
            }
            Row(
                modifier = Modifier.padding(top = 8.dp, end = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CampoTexto(
                    "Cantidad",
                    if (alGusto) "" else fila.cantidad,
                    fila.errorCantidad.takeIf { !alGusto },
                    Modifier.weight(1f),
                    activo = !alGusto,
                    // Teclado de texto y no numérico: permite escribir fracciones como 1/2.
                    teclado = KeyboardOptions(imeAction = ImeAction.Next),
                ) { alCambiar(fila.copy(cantidad = it)) }
                SelectorUnidad(fila.unidad, Modifier.weight(1f)) { unidad ->
                    alCambiar(fila.copy(unidad = unidad, cantidad = if (unidad == Unidad.AL_GUSTO) "" else fila.cantidad))
                }
            }
        }
    }
}
