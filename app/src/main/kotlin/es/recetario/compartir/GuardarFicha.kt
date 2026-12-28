package es.recetario.compartir

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import es.recetario.R
import es.recetario.ui.comun.AvisoDuplicada
import es.recetario.ui.comun.BotonIcono
import es.recetario.ui.comun.EtiquetaPlataforma
import es.recetario.ui.comun.Foto
import es.recetario.ui.comun.SelectorCategorias
import es.recetario.ui.comun.recordarTexto
import es.recetario.ui.comun.textoCopiado
import es.recetario.ui.tema.Despensa
import es.recetario.ui.tema.EstiloCategoria

/** Ficha inferior de guardado. El botón Guardar queda siempre visible por encima del teclado. */
@Composable
fun GuardarFicha(
    estado: EstadoGuardar,
    alCambiarEnlace: (String) -> Unit,
    alCambiarTitulo: (String) -> Unit,
    alAlternarCategoria: (Long) -> Unit,
    alCrearCategoria: (String) -> Unit,
    alElegirFoto: (Uri?) -> Unit,
    alAbrirExistente: (Long) -> Unit,
    alGuardar: () -> Unit,
    alCerrar: () -> Unit,
) {
    val contexto = LocalContext.current
    val focoTitulo = remember { FocusRequester() }
    val elegirFoto = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia(), alElegirFoto)
    val (enlace, alEscribirEnlace) = recordarTexto(estado.enlace, alCambiarEnlace)
    val (titulo, alEscribirTitulo) = recordarTexto(estado.titulo, alCambiarTitulo)
    // Al llegar desde "Compartir" el cursor ya está en el título: ahorra un toque.
    LaunchedEffect(estado.enlaceFijo) { if (estado.enlaceFijo) focoTitulo.requestFocus() }

    Box(Modifier.fillMaxSize()) {
        // Fondo oscurecido. Tocarlo cierra la ficha solo si no se perdería nada escrito.
        Box(
            Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.4f)).clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClickLabel = "Cerrar",
            ) { if (estado.titulo.isBlank()) alCerrar() },
        )
        Surface(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .windowInsetsPadding(WindowInsets.statusBars)
                .widthIn(max = 640.dp)
                .fillMaxWidth(),
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            color = MaterialTheme.colorScheme.surface,
        ) {
            Column(Modifier.navigationBarsPadding().imePadding().padding(start = 24.dp, top = 12.dp, end = 24.dp, bottom = 16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Guardar receta", Modifier.weight(1f), style = MaterialTheme.typography.headlineSmall)
                    BotonIcono(R.drawable.ic_cerrar, "Cerrar", alPulsar = alCerrar)
                }
                // weight con fill = false: ocupa lo necesario y, si no cabe, se desplaza sin tapar el botón.
                Column(
                    modifier = Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()).padding(vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (estado.plataforma != null) {
                        VistaPreviaEnlace(estado) {
                            elegirFoto.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        }
                    }
                    if (!estado.enlaceFijo) {
                        OutlinedTextField(
                            value = enlace,
                            onValueChange = alEscribirEnlace,
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text("Enlace") },
                            trailingIcon = {
                                BotonIcono(R.drawable.ic_pegar, "Pegar enlace") {
                                    contexto.textoCopiado()?.let {
                                        alCambiarEnlace(it.trim())
                                        focoTitulo.requestFocus()
                                    }
                                }
                            },
                            isError = estado.errorEnlace != null,
                            supportingText = estado.errorEnlace?.let { { Text(it) } },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Next),
                            singleLine = true,
                        )
                    }
                    estado.duplicada?.let { existente -> AvisoDuplicada(existente, alAbrir = { alAbrirExistente(existente.id) }) }
                    OutlinedTextField(
                        value = titulo,
                        onValueChange = alEscribirTitulo,
                        modifier = Modifier.fillMaxWidth().focusRequester(focoTitulo),
                        label = { Text("Título") },
                        isError = estado.errorTitulo != null,
                        supportingText = estado.errorTitulo?.let { { Text(it) } },
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.Sentences,
                            imeAction = ImeAction.Done,
                        ),
                        singleLine = true,
                    )
                    SelectorCategorias(estado.categorias, estado.seleccion, alAlternarCategoria, alCrearCategoria)
                    estado.fallo?.let {
                        Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
                    }
                }
                Button(
                    onClick = alGuardar,
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                    enabled = !estado.guardando,
                    colors = ButtonDefaults.buttonColors(containerColor = Despensa.Azafran, contentColor = Despensa.Berenjena),
                ) { Text(if (estado.duplicada == null) "Guardar" else "Guardar igualmente", style = MaterialTheme.typography.titleMedium) }
            }
        }
    }
}

/** Imagen del vídeo, su procedencia y el enlace, para confirmar de un vistazo que es la receta correcta. */
@Composable
private fun VistaPreviaEnlace(estado: EstadoGuardar, alElegirFoto: () -> Unit) {
    val plataforma = estado.plataforma ?: return
    Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(width = 84.dp, height = 104.dp).clip(MaterialTheme.shapes.medium), contentAlignment = Alignment.Center) {
            Foto(estado.miniatura, EstiloCategoria(R.drawable.ic_imagen, Despensa.Uva), Modifier.fillMaxSize(), tamanoIcono = if (estado.buscandoImagen) 0.dp else 32.dp)
            if (estado.buscandoImagen) CircularProgressIndicator(Modifier.size(26.dp), color = Color.White, strokeWidth = 2.5.dp)
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            EtiquetaPlataforma(plataforma)
            Text(
                estado.enlace.removePrefix("https://").removePrefix("www."),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            TextButton(onClick = alElegirFoto, contentPadding = PaddingValues(0.dp)) {
                Text(if (estado.miniatura == null) "Elegir foto" else "Cambiar foto")
            }
        }
    }
}
