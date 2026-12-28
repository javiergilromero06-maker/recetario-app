package es.recetario.ui.tema

import androidx.annotation.DrawableRes
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import es.recetario.R
import es.recetario.dominio.Normalizador
import es.recetario.dominio.Plataforma
import es.recetario.dominio.Receta

/** Icono y color con los que se reconoce una categoría en toda la app. */
data class EstiloCategoria(@DrawableRes val icono: Int, val color: Color) {
    /** Blanco u oscuro, según lo que se lea mejor sobre [color]. */
    val sobreColor: Color get() = if (color.luminance() > 0.4f) Despensa.Berenjena else Color.White

    companion object {
        val Todas = EstiloCategoria(R.drawable.ic_cat_todas, Despensa.Berenjena)
        val SinClasificar = EstiloCategoria(R.drawable.ic_cat_ninguna, Despensa.Ceniza)

        // Se reconoce por palabras para que también acierte con categorías renombradas o nuevas.
        private val CONOCIDAS = listOf(
            listOf("desayun", "brunch", "merienda") to EstiloCategoria(R.drawable.ic_cat_desayuno, Despensa.Azafran),
            listOf("comida", "almuerzo", "plato") to EstiloCategoria(R.drawable.ic_cat_comida, Despensa.Tomate),
            listOf("cena") to EstiloCategoria(R.drawable.ic_cat_cena, Despensa.Uva),
            listOf("postre", "dulce", "tarta", "helado") to EstiloCategoria(R.drawable.ic_cat_postre, Despensa.Remolacha),
            listOf("snack", "aperitivo", "picar", "tapa") to EstiloCategoria(R.drawable.ic_cat_snack, Despensa.Canela),
            listOf("bebida", "coctel", "batido", "cafe") to EstiloCategoria(R.drawable.ic_cat_bebida, Despensa.Mar),
        )
        private val OTROS_COLORES = listOf(Despensa.Hoja, Despensa.Arandano, Despensa.Canela, Despensa.Remolacha, Despensa.Mar)

        /** Aspecto de una receta sin foto: el de su primera categoría o, si no tiene, un color propio según el título. */
        fun de(receta: Receta): EstiloCategoria = receta.categorias.firstOrNull()?.let { de(it.nombre) }
            ?: EstiloCategoria(R.drawable.ic_cat_otra, OTROS_COLORES[receta.titulo.hashCode().mod(OTROS_COLORES.size)])

        fun de(nombre: String): EstiloCategoria {
            val clave = Normalizador.texto(nombre)
            return CONOCIDAS.firstOrNull { (palabras, _) -> palabras.any { it in clave } }?.second
                // El color de una categoría propia depende de su nombre: siempre es el mismo.
                ?: EstiloCategoria(R.drawable.ic_cat_otra, OTROS_COLORES[clave.hashCode().mod(OTROS_COLORES.size)])
        }
    }
}

/** Color que identifica a cada plataforma en su etiqueta. */
val Plataforma.color: Color
    get() = when (this) {
        Plataforma.INSTAGRAM -> Color(0xFFE1306C)
        Plataforma.FACEBOOK -> Color(0xFF3B82F6)
        Plataforma.TIKTOK -> Color(0xFF25D9D3)
        Plataforma.YOUTUBE -> Color(0xFFFF3B30)
        Plataforma.WEB -> Color(0xFFB9ADBE)
    }
