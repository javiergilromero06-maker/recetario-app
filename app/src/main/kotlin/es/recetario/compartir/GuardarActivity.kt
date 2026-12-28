package es.recetario.compartir

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import es.recetario.MainActivity
import es.recetario.contenedor
import es.recetario.ui.tema.TemaRecetario

/**
 * Ventana de guardado rápido. Se abre encima de la app de origen con fondo transparente
 * y, al terminar, devuelve al usuario justo donde estaba.
 */
class GuardarActivity : ComponentActivity() {

    private val modelo: GuardarViewModel by viewModels { GuardarViewModel.Fabrica }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        // Solo la primera vez: al girar la pantalla se conserva lo que ya se haya escrito.
        if (savedInstanceState == null && intent.action == Intent.ACTION_SEND) {
            modelo.recibir(intent.getCharSequenceExtra(Intent.EXTRA_TEXT)?.toString())
            modelo.recibirAdjunta(imagenAdjunta(intent))
        }
        val preferencias = contenedor.preferencias
        setContent {
            val tema by preferencias.tema.collectAsStateWithLifecycle()
            val estado by modelo.estado.collectAsStateWithLifecycle()
            LaunchedEffect(estado.guardada) {
                if (estado.guardada) {
                    Toast.makeText(this@GuardarActivity, "Receta guardada", Toast.LENGTH_SHORT).show()
                    finish()
                }
            }
            TemaRecetario(tema) {
                GuardarFicha(
                    estado = estado,
                    alCambiarEnlace = modelo::cambiarEnlace,
                    alCambiarTitulo = modelo::cambiarTitulo,
                    alAlternarCategoria = modelo::alternarCategoria,
                    alCrearCategoria = modelo::crearCategoria,
                    alElegirFoto = modelo::ponerFoto,
                    alAbrirExistente = { id ->
                        startActivity(MainActivity.intentReceta(this, id))
                        finish()
                    },
                    alGuardar = modelo::guardar,
                    alCerrar = ::finish,
                )
            }
        }
    }

    /** Algunas apps adjuntan una imagen de vista previa al compartir un enlace. */
    private fun imagenAdjunta(intent: Intent): Uri? {
        val adjunto = intent.clipData?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.uri ?: return null
        val tipo = runCatching { contentResolver.getType(adjunto) }.getOrNull()
        return adjunto.takeIf { tipo?.startsWith("image/") == true }
    }

    companion object {
        /** Abre la misma ficha desde la propia app, para pegar un enlace. */
        fun intentNueva(contexto: Context) = Intent(contexto, GuardarActivity::class.java)
    }
}
