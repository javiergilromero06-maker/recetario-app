package es.recetario.ui.compra

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Checkbox
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import es.recetario.R
import es.recetario.dominio.FormatoCantidad
import es.recetario.dominio.LectorCantidad
import es.recetario.dominio.Lectura
import es.recetario.dominio.LineaCompra
import es.recetario.dominio.Unidad
import es.recetario.ui.comun.BotonIcono
import es.recetario.ui.comun.DialogoBorrar
import es.recetario.ui.comun.EstadoVacio
import es.recetario.ui.comun.Panel
import es.recetario.ui.comun.SelectorUnidad
import es.recetario.ui.tema.Despensa

/** Lista de la compra. Los productos marcados bajan al final y se muestran tachados. */
@Composable
fun CompraPantalla(modelo: CompraViewModel = viewModel(factory = CompraViewModel.Fabrica)) {
    val lineas by modelo.lineas.collectAsStateWithLifecycle()
    val avisos = remember { SnackbarHostState() }
    var confirmarVaciado by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(Unit) { modelo.avisos.collect { avisos.showSnackbar(it) } }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Compra", style = MaterialTheme.typography.headlineLarge) },
                actions = {
                    if (!lineas.isNullOrEmpty()) {
                        BotonIcono(R.drawable.ic_vaciar, "Vaciar la lista") { confirmarVaciado = true }
                    }
                },
            )
        },
        snackbarHost = { SnackbarHost(avisos) },
    ) { margen ->
        Column(
            Modifier.fillMaxSize().padding(margen).imePadding().padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            NuevoProducto(modelo::anadir)
            val actuales = lineas
            when {
                actuales == null -> Unit
                actuales.isEmpty() -> EstadoVacio(
                    titulo = "La lista está vacía",
                    texto = "Añade un producto aquí arriba o abre una receta y pulsa «Añadir a la lista de la compra».",
                )
                else -> Productos(actuales, modelo)
            }
        }
    }

    if (confirmarVaciado) {
        DialogoBorrar(
            titulo = "¿Vaciar la lista?",
            texto = "Se borrarán todos los productos, también los que no has comprado. Las recetas no cambian.",
            confirmar = "Vaciar lista",
            alConfirmar = {
                confirmarVaciado = false
                modelo.vaciar()
            },
            alCancelar = { confirmarVaciado = false },
        )
    }
}

/** Un panel con lo que falta y otro con lo que ya está en el carro. */
@Composable
private fun Productos(lineas: List<LineaCompra>, modelo: CompraViewModel) {
    val (comprados, pendientes) = lineas.partition { it.marcada }
    LazyColumn(verticalArrangement = Arrangement.spacedBy(14.dp), contentPadding = PaddingValues(bottom = 24.dp)) {
        item(key = "avance") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    if (pendientes.isEmpty()) "Ya lo tienes todo" else "${comprados.size} de ${lineas.size} en el carro",
                    style = MaterialTheme.typography.titleMedium,
                )
                LinearProgressIndicator(
                    progress = { comprados.size.toFloat() / lineas.size },
                    modifier = Modifier.fillMaxWidth(),
                    color = Despensa.Azafran,
                    trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                )
            }
        }
        if (pendientes.isNotEmpty()) item(key = "pendientes") { PanelProductos("Falta por coger", pendientes, modelo) }
        if (comprados.isNotEmpty()) {
            item(key = "comprados") {
                PanelProductos("En el carro", comprados, modelo) {
                    TextButton(onClick = modelo::borrarMarcadas) { Text("Borrar los marcados") }
                }
            }
        }
    }
}

@Composable
private fun PanelProductos(titulo: String, lineas: List<LineaCompra>, modelo: CompraViewModel, accion: @Composable () -> Unit = {}) {
    Panel(relleno = PaddingValues(top = 12.dp, bottom = 8.dp)) {
        Row(Modifier.padding(start = 18.dp, end = 8.dp).heightIn(min = 40.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(titulo, Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
            accion()
        }
        lineas.forEach { linea ->
            key(linea.id) { FilaProducto(linea, alMarcar = { modelo.marcar(linea) }, alBorrar = { modelo.borrar(linea) }) }
        }
    }
}

@Composable
private fun NuevoProducto(alAnadir: (String, String, Unidad) -> Boolean) {
    var nombre by rememberSaveable { mutableStateOf("") }
    var cantidad by rememberSaveable { mutableStateOf("") }
    var unidad by rememberSaveable { mutableStateOf(Unidad.UNIDAD) }
    val cantidadMala = LectorCantidad.leer(cantidad) == Lectura.Invalida
    val enviar = {
        if (alAnadir(nombre, cantidad, unidad)) {
            nombre = ""
            cantidad = ""
            unidad = Unidad.UNIDAD
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        TextField(
            value = nombre,
            onValueChange = { nombre = it },
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("Añadir un producto") },
            shape = CircleShape,
            colors = TextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                focusedIndicatorColor = Color.Transparent,
                unfocusedIndicatorColor = Color.Transparent,
            ),
            trailingIcon = {
                BotonIcono(R.drawable.ic_anadir, "Añadir producto", activo = nombre.isNotBlank() && !cantidadMala, alPulsar = enviar)
            },
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
            // El teclado sigue abierto para añadir varios productos seguidos.
            keyboardActions = KeyboardActions(onDone = { enviar() }),
            singleLine = true,
        )
        // La cantidad es opcional: solo aparece al empezar a escribir un producto.
        if (nombre.isNotBlank()) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = cantidad,
                    onValueChange = { cantidad = it },
                    modifier = Modifier.weight(1f),
                    label = { Text("Cantidad") },
                    isError = cantidadMala,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { enviar() }),
                    singleLine = true,
                )
                SelectorUnidad(unidad, Modifier.weight(1f)) { unidad = it }
            }
        }
    }
}

@Composable
private fun FilaProducto(linea: LineaCompra, alMarcar: () -> Unit, alBorrar: () -> Unit) {
    val tachado = if (linea.marcada) TextDecoration.LineThrough else null
    val color = if (linea.marcada) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface
    Row(Modifier.fillMaxWidth().padding(end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        // Toda la fila marca el producto, no solo la casilla: más fácil con una mano en la tienda.
        Row(
            modifier = Modifier.weight(1f)
                .toggleable(value = linea.marcada, role = Role.Checkbox, onValueChange = { alMarcar() })
                .padding(start = 18.dp, end = 8.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Checkbox(checked = linea.marcada, onCheckedChange = null)
            Text(linea.nombre, Modifier.weight(1f), color = color, textDecoration = tachado, style = MaterialTheme.typography.bodyLarge)
            Text(FormatoCantidad.compra(linea), color = color, textDecoration = tachado, style = MaterialTheme.typography.bodyLarge)
        }
        BotonIcono(R.drawable.ic_cerrar, "Borrar ${linea.nombre}", color = MaterialTheme.colorScheme.onSurfaceVariant, alPulsar = alBorrar)
    }
}
