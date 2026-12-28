package es.recetario.ui.comun

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import es.recetario.R
import es.recetario.datos.RecetaExistente
import es.recetario.dominio.Categoria
import es.recetario.dominio.Validador
import es.recetario.ui.tema.EstiloCategoria

/** Icono vectorial. Con [descripcion] null, los lectores de pantalla lo ignoran (icono decorativo). */
@Composable
fun Icono(
    @DrawableRes recurso: Int,
    descripcion: String?,
    modifier: Modifier = Modifier,
    color: Color = LocalContentColor.current,
) {
    Icon(painterResource(recurso), descripcion, modifier, color)
}

/** Botón de solo icono. La descripción es obligatoria porque no hay texto visible. */
@Composable
fun BotonIcono(
    @DrawableRes recurso: Int,
    descripcion: String,
    modifier: Modifier = Modifier,
    color: Color = LocalContentColor.current,
    activo: Boolean = true,
    alPulsar: () -> Unit,
) {
    IconButton(onClick = alPulsar, modifier = modifier, enabled = activo) {
        // Desactivado se usa el color atenuado que aplica el propio botón.
        Icono(recurso, descripcion, color = if (activo) color else LocalContentColor.current)
    }
}

/**
 * Texto de un campo con copia local.
 *
 * El estado del ViewModel llega con un instante de retraso. Al teclear muy deprisa, ese retraso
 * podría devolver al campo un valor antiguo y perder letras; la copia local lo evita.
 *
 * @return el texto que se debe mostrar y la función que hay que llamar al escribir.
 */
@Composable
fun recordarTexto(externo: String, alCambiar: (String) -> Unit): Pair<String, (String) -> Unit> {
    var local by remember { mutableStateOf(externo) }
    val enviados = remember { mutableListOf<String>() }
    LaunchedEffect(externo) {
        val eco = enviados.indexOf(externo)
        when {
            externo == local -> enviados.clear()
            eco >= 0 -> enviados.subList(0, eco + 1).clear() // es algo que se acaba de escribir: ya está en pantalla
            else -> local = externo // cambio de verdad: pegar un enlace, quitar los filtros...
        }
    }
    return local to { texto ->
        local = texto
        enviados += texto
        alCambiar(texto)
    }
}

/** Panel blanco redondeado que agrupa contenido relacionado. */
@Composable
fun Panel(modifier: Modifier = Modifier, relleno: PaddingValues = PaddingValues(18.dp), contenido: @Composable ColumnScope.() -> Unit) {
    Surface(modifier = modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainerLowest) {
        Column(Modifier.padding(relleno), content = contenido)
    }
}

/**
 * Categorías como chips de un toque, sin menús desplegables. El último chip crea una nueva
 * sin salir de la ficha.
 */
@Composable
fun SelectorCategorias(
    categorias: List<Categoria>,
    seleccion: Set<Long>,
    alAlternar: (Long) -> Unit,
    alCrear: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var creando by rememberSaveable { mutableStateOf(false) }
    FlowRow(modifier = modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        categorias.forEach { categoria ->
            ChipFiltro(categoria.nombre, categoria.id in seleccion, icono = EstiloCategoria.de(categoria.nombre).icono) { alAlternar(categoria.id) }
        }
        AssistChip(
            onClick = { creando = true },
            label = { Text("Nueva") },
            leadingIcon = { Icono(R.drawable.ic_anadir, null, Modifier.size(18.dp)) },
            shape = CircleShape,
        )
    }
    if (creando) {
        DialogoTexto(
            titulo = "Nueva categoría",
            etiqueta = "Nombre",
            confirmar = "Crear",
            validar = { Validador.categoria(it, categorias) },
            alConfirmar = {
                creando = false
                alCrear(it)
            },
            alCancelar = { creando = false },
        )
    }
}

/** Chip seleccionable. Al marcarlo cambia de color y muestra una marca, para no depender solo del color. */
@Composable
fun ChipFiltro(
    texto: String,
    marcado: Boolean,
    modifier: Modifier = Modifier,
    @DrawableRes icono: Int? = null,
    alPulsar: () -> Unit,
) {
    val dibujo = if (marcado) R.drawable.ic_marca else icono
    FilterChip(
        selected = marcado,
        onClick = alPulsar,
        label = { Text(texto) },
        modifier = modifier,
        leadingIcon = dibujo?.let { { Icono(it, null, Modifier.size(18.dp)) } },
        shape = CircleShape,
        colors = FilterChipDefaults.filterChipColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
            selectedContainerColor = MaterialTheme.colorScheme.primary,
            selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
            selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimary,
        ),
    )
}

/** Aviso de enlace repetido. Informa y permite abrir la receta existente, pero no impide guardar. */
@Composable
fun AvisoDuplicada(existente: RecetaExistente, alAbrir: () -> Unit, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.tertiaryContainer,
            contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
        ),
    ) {
        Row(
            modifier = Modifier.padding(start = 16.dp, top = 8.dp, end = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icono(R.drawable.ic_aviso, null)
            Text(
                "Ya tienes este enlace en «${existente.titulo}».",
                Modifier.weight(1f),
                style = MaterialTheme.typography.bodyMedium,
            )
            TextButton(onClick = alAbrir, colors = ButtonDefaults.textButtonColors(contentColor = LocalContentColor.current)) {
                Text("Abrir")
            }
        }
    }
}

/** Pantalla sin contenido: explica qué ocurre y ofrece el siguiente paso. */
@Composable
fun EstadoVacio(
    titulo: String,
    texto: String,
    modifier: Modifier = Modifier,
    accion: String? = null,
    alPulsar: () -> Unit = {},
) {
    Column(
        modifier = modifier.fillMaxWidth().padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(titulo, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
        Text(
            texto,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        if (accion != null) {
            Button(onClick = alPulsar, modifier = Modifier.padding(top = 8.dp)) { Text(accion) }
        }
    }
}

/** Diálogo con un campo de texto validado. El error solo aparece después de escribir algo. */
@Composable
fun DialogoTexto(
    titulo: String,
    etiqueta: String,
    confirmar: String,
    validar: (String) -> String?,
    alConfirmar: (String) -> Unit,
    alCancelar: () -> Unit,
    inicial: String = "",
) {
    var texto by rememberSaveable { mutableStateOf(inicial) }
    val foco = remember { FocusRequester() }
    val error = validar(texto)
    AlertDialog(
        onDismissRequest = alCancelar,
        title = { Text(titulo) },
        text = {
            OutlinedTextField(
                value = texto,
                onValueChange = { texto = it },
                modifier = Modifier.fillMaxWidth().focusRequester(foco),
                label = { Text(etiqueta) },
                isError = texto.isNotEmpty() && error != null,
                supportingText = { if (texto.isNotEmpty() && error != null) Text(error) },
                singleLine = true,
            )
            // Dentro del diálogo: fuera se ejecutaría antes de que existiera el campo y fallaría.
            LaunchedEffect(Unit) { foco.requestFocus() }
        },
        confirmButton = {
            TextButton(onClick = { alConfirmar(texto.trim()) }, enabled = error == null) { Text(confirmar) }
        },
        dismissButton = { TextButton(onClick = alCancelar) { Text("Cancelar") } },
    )
}

/** Confirmación de una acción que borra datos. El botón nombra la acción en lugar de decir "Aceptar". */
@Composable
fun DialogoBorrar(titulo: String, texto: String, confirmar: String, alConfirmar: () -> Unit, alCancelar: () -> Unit) {
    AlertDialog(
        onDismissRequest = alCancelar,
        title = { Text(titulo) },
        text = { Text(texto) },
        confirmButton = {
            TextButton(
                onClick = alConfirmar,
                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
            ) { Text(confirmar) }
        },
        dismissButton = { TextButton(onClick = alCancelar) { Text("Cancelar") } },
    )
}
