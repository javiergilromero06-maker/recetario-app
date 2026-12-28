package es.recetario.dominio

/**
 * Filtros activos en la pantalla principal.
 *
 * Dentro de categorías y dentro de plataformas se aplica O; entre grupos distintos, Y.
 */
data class Filtro(
    val categorias: Set<Long> = emptySet(),
    val sinClasificar: Boolean = false,
    val plataformas: Set<Plataforma> = emptySet(),
    val soloFavoritas: Boolean = false,
    val texto: String = "",
) {
    /** Equivale al chip "Todas": ninguna categoría marcada. */
    val todasLasCategorias: Boolean get() = categorias.isEmpty() && !sinClasificar

    val activo: Boolean get() = !todasLasCategorias || plataformas.isNotEmpty() || soloFavoritas || texto.isNotBlank()
}

/** Número de recetas que muestra cada chip, sin tener en cuenta los demás filtros. */
data class Contadores(val todas: Int = 0, val porCategoria: Map<Long, Int> = emptyMap(), val sinClasificar: Int = 0)

object FiltroRecetas {

    fun aplicar(recetas: List<Receta>, filtro: Filtro): List<Receta> {
        // Se busca cada palabra por separado: "arroz leche" encuentra "Arroz con leche".
        val palabras = Normalizador.texto(filtro.texto).split(' ').filter { it.isNotEmpty() }
        return recetas.filter { receta ->
            cumpleCategoria(receta, filtro) &&
                (filtro.plataformas.isEmpty() || receta.plataforma in filtro.plataformas) &&
                (!filtro.soloFavoritas || receta.favorita) &&
                (palabras.isEmpty() || contieneTodas(receta, palabras))
        }
    }

    fun contar(recetas: List<Receta>): Contadores = Contadores(
        todas = recetas.size,
        porCategoria = recetas.flatMap { it.categorias }.groupingBy { it.id }.eachCount(),
        sinClasificar = recetas.count { it.categorias.isEmpty() },
    )

    private fun cumpleCategoria(receta: Receta, filtro: Filtro): Boolean =
        filtro.todasLasCategorias ||
            (filtro.sinClasificar && receta.categorias.isEmpty()) ||
            receta.categorias.any { it.id in filtro.categorias }

    private fun contieneTodas(receta: Receta, palabras: List<String>): Boolean {
        val textos = listOf(receta.titulo) + receta.ingredientes.map { it.nombre }
        val normalizados = textos.map(Normalizador::texto)
        return palabras.all { palabra -> normalizados.any { palabra in it } }
    }
}
