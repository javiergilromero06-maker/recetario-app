package es.recetario.ui.ajustes

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.DrawableRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import es.recetario.R
import es.recetario.datos.ModoImportacion
import es.recetario.datos.Tema
import es.recetario.dominio.ContenidoCopia
import es.recetario.ui.comun.ChipFiltro
import es.recetario.ui.comun.Icono
import es.recetario.ui.comun.Panel
import es.recetario.ui.comun.cuenta
import java.time.LocalDate

/** Categorías, imágenes, copia de seguridad y tema, cada cosa en su panel. */
@Composable
fun AjustesPantalla(alGestionarCategorias: () -> Unit, modelo: AjustesViewModel = viewModel(factory = AjustesViewModel.Fabrica)) {
    val tema by modelo.tema.collectAsStateWithLifecycle()
    val buscarImagenes by modelo.buscarImagenes.collectAsStateWithLifecycle()
    val pendiente by modelo.pendiente.collectAsStateWithLifecycle()
    val ocupado by modelo.ocupado.collectAsStateWithLifecycle()
    val avisos = remember { SnackbarHostState() }
    val exportar = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(TIPO_JSON), modelo::exportar)
    val importar = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument(), modelo::leerCopia)

    LaunchedEffect(Unit) { modelo.avisos.collect { avisos.showSnackbar(it) } }

    Scaffold(
        topBar = { TopAppBar(title = { Text("Ajustes", style = MaterialTheme.typography.headlineLarge) }) },
        snackbarHost = { SnackbarHost(avisos) },
    ) { margen ->
        Column(
            Modifier.fillMaxSize().padding(margen).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Panel(relleno = SinRelleno) {
                Opcion(R.drawable.ic_etiqueta, "Categorías", "Crear, renombrar y borrar", alPulsar = alGestionarCategorias)
            }
            Panel(relleno = SinRelleno) {
                Row(
                    Modifier.fillMaxWidth().toggleable(buscarImagenes, role = Role.Switch, onValueChange = modelo::cambiarBuscarImagenes).padding(18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Icono(R.drawable.ic_imagen, null)
                    Descripcion(
                        "Imagen de cada vídeo",
                        "La app abre la página del enlace en segundo plano solo para copiar su imagen, sin descargar el vídeo. Si lo apagas, no usa Internet.",
                        Modifier.weight(1f),
                    )
                    Switch(checked = buscarImagenes, onCheckedChange = null)
                }
            }
            Panel(relleno = SinRelleno) {
                Opcion(
                    R.drawable.ic_exportar,
                    "Exportar copia",
                    "Guarda recetas, imágenes, categorías y lista de la compra en un fichero. Es la única copia de tus datos.",
                    activa = !ocupado,
                ) { exportar.launch("recetario-${LocalDate.now()}.json") }
                Opcion(
                    R.drawable.ic_importar,
                    "Importar copia",
                    "Podrás combinarla con lo que ya tienes o reemplazarlo todo.",
                    activa = !ocupado,
                    // Algunos gestores de archivos no reconocen el tipo JSON, por eso se aceptan todos y se valida después.
                ) { importar.launch(arrayOf(TIPO_JSON, "*/*")) }
            }
            Panel {
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    Icono(R.drawable.ic_tema, null)
                    Column {
                        Text("Tema", style = MaterialTheme.typography.titleMedium)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 4.dp)) {
                            Tema.entries.forEach { opcion -> ChipFiltro(opcion.etiqueta, opcion == tema) { modelo.cambiarTema(opcion) } }
                        }
                    }
                }
            }
        }
    }

    pendiente?.let { DialogoImportar(it, modelo::importar, modelo::cancelarImportacion) }
}

private const val TIPO_JSON = "application/json"
private val SinRelleno = PaddingValues(0.dp)

@Composable
private fun Opcion(@DrawableRes icono: Int, titulo: String, detalle: String, activa: Boolean = true, alPulsar: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(enabled = activa, onClick = alPulsar).padding(18.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Icono(icono, null)
        Descripcion(titulo, detalle)
    }
}

@Composable
private fun Descripcion(titulo: String, detalle: String, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(titulo, style = MaterialTheme.typography.titleMedium)
        Text(detalle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Muestra qué contiene la copia antes de aplicarla y explica la consecuencia de cada opción. */
@Composable
private fun DialogoImportar(copia: ContenidoCopia, alImportar: (ModoImportacion) -> Unit, alCancelar: () -> Unit) {
    AlertDialog(
        onDismissRequest = alCancelar,
        title = { Text("Importar copia") },
        text = {
            Text(
                "La copia contiene ${cuenta(copia.recetas.size, "receta", "recetas")} y " +
                    "${cuenta(copia.categorias.size, "categoría", "categorías")}.\n\n" +
                    "Combinar añade las recetas que faltan y no cambia tu lista de la compra.\n\n" +
                    "Reemplazar borra antes todo lo que hay ahora en la app.",
            )
        },
        confirmButton = { TextButton(onClick = { alImportar(ModoImportacion.COMBINAR) }) { Text("Combinar") } },
        dismissButton = {
            TextButton(
                onClick = { alImportar(ModoImportacion.REEMPLAZAR) },
                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
            ) { Text("Reemplazar") }
        },
    )
}
