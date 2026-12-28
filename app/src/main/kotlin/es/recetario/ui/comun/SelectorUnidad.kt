package es.recetario.ui.comun

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import es.recetario.dominio.Unidad

/** Elección de unidad. Aquí sí conviene un menú: son once opciones cerradas y excluyentes. */
@Composable
fun SelectorUnidad(unidad: Unidad, modifier: Modifier = Modifier, alElegir: (Unidad) -> Unit) {
    var abierto by remember { mutableStateOf(false) }
    Box(modifier) {
        OutlinedButton(
            onClick = { abierto = true },
            modifier = Modifier.fillMaxWidth().semantics { contentDescription = "Unidad: ${unidad.singular}" },
        ) { Text(unidad.singular, maxLines = 1) }
        DropdownMenu(expanded = abierto, onDismissRequest = { abierto = false }) {
            Unidad.entries.forEach { opcion ->
                DropdownMenuItem(
                    text = { Text(opcion.singular) },
                    onClick = {
                        abierto = false
                        alElegir(opcion)
                    },
                )
            }
        }
    }
}
