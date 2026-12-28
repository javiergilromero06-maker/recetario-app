package es.recetario

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import es.recetario.ui.Navegacion
import es.recetario.ui.tema.TemaRecetario

/** Ventana principal. Contiene todas las pantallas salvo la ficha de guardado rápido. */
class MainActivity : ComponentActivity() {

    /** Receta que hay que abrir al llegar desde el aviso de enlace repetido. */
    private var recetaPendiente by mutableStateOf<Long?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) recetaPendiente = recetaDe(intent)
        val preferencias = contenedor.preferencias
        setContent {
            val tema by preferencias.tema.collectAsStateWithLifecycle()
            TemaRecetario(tema) {
                Navegacion(recetaPendiente = recetaPendiente, alAbrirPendiente = { recetaPendiente = null })
            }
        }
    }

    override fun onStart() {
        super.onStart()
        contenedor.buscador.completar() // recetas guardadas sin conexión o en una versión anterior
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        recetaPendiente = recetaDe(intent)
    }

    private fun recetaDe(intent: Intent): Long? = intent.getLongExtra(EXTRA_RECETA, 0).takeIf { it > 0 }

    companion object {
        private const val EXTRA_RECETA = "es.recetario.RECETA"

        /** Abre la app en una receta concreta, reutilizando la ventana si ya estaba abierta. */
        fun intentReceta(contexto: Context, id: Long): Intent = Intent(contexto, MainActivity::class.java)
            .putExtra(EXTRA_RECETA, id)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
    }
}
