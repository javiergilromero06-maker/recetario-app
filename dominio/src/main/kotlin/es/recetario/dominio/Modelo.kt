package es.recetario.dominio

/**
 * Magnitud de una unidad. Solo las unidades de MASA y de VOLUMEN se convierten entre sí
 * (g y kg, ml y l). El resto únicamente se suma consigo misma.
 */
enum class Magnitud { MASA, VOLUMEN, PROPIA, SIN_CANTIDAD }

/**
 * Unidades disponibles en los ingredientes.
 *
 * @property clave texto estable que se guarda en la base de datos y en la copia JSON.
 *   No debe cambiar aunque cambie la etiqueta visible.
 * @property singular etiqueta para cantidades de 1 o menos.
 * @property plural etiqueta para cantidades mayores que 1.
 * @property factorBase multiplicador hacia la unidad base de su magnitud (g o ml).
 * @property paso escalón de redondeo al ajustar raciones, en esta misma unidad.
 *   Es null en las unidades que no se escalan.
 */
enum class Unidad(
    val clave: String,
    val singular: String,
    val plural: String,
    val magnitud: Magnitud,
    val factorBase: Double,
    val paso: Double?,
) {
    UNIDAD("ud", "ud", "uds", Magnitud.PROPIA, 1.0, 1.0),
    GRAMO("g", "g", "g", Magnitud.MASA, 1.0, 1.0),
    KILOGRAMO("kg", "kg", "kg", Magnitud.MASA, 1000.0, 0.01),
    MILILITRO("ml", "ml", "ml", Magnitud.VOLUMEN, 1.0, 1.0),
    LITRO("l", "l", "l", Magnitud.VOLUMEN, 1000.0, 0.01),
    CUCHARADA("cucharada", "cucharada", "cucharadas", Magnitud.PROPIA, 1.0, 0.25),
    CUCHARADITA("cucharadita", "cucharadita", "cucharaditas", Magnitud.PROPIA, 1.0, 0.25),
    TAZA("taza", "taza", "tazas", Magnitud.PROPIA, 1.0, 0.25),
    DIENTE("diente", "diente", "dientes", Magnitud.PROPIA, 1.0, 1.0),
    PIZCA("pizca", "pizca", "pizcas", Magnitud.PROPIA, 1.0, null),
    AL_GUSTO("al_gusto", "al gusto", "al gusto", Magnitud.SIN_CANTIDAD, 1.0, null),
    ;

    companion object {
        /** Devuelve la unidad con esa clave, o null si no existe (por ejemplo, en una copia dañada). */
        fun desdeClave(clave: String?): Unidad? = entries.firstOrNull { it.clave == clave }
    }
}

/** Red social o web de la que procede el enlace. */
enum class Plataforma(val clave: String, val etiqueta: String) {
    INSTAGRAM("instagram", "Instagram"),
    FACEBOOK("facebook", "Facebook"),
    TIKTOK("tiktok", "TikTok"),
    YOUTUBE("youtube", "YouTube"),
    WEB("web", "Web"),
    ;

    companion object {
        /** Una clave desconocida se trata como web para no perder la receta. */
        fun desdeClave(clave: String?): Plataforma = entries.firstOrNull { it.clave == clave } ?: WEB
    }
}

/** Etiqueta creada por el usuario. */
data class Categoria(val id: Long, val nombre: String)

/**
 * Ingrediente de una receta.
 *
 * @property cantidad cantidad para las raciones base, o null si no tiene.
 */
data class Ingrediente(
    val nombre: String,
    val cantidad: Double? = null,
    val unidad: Unidad = Unidad.UNIDAD,
)

/**
 * Receta guardada. Solo contiene el enlace, nunca el vídeo.
 *
 * @property fecha instante de guardado, en milisegundos desde 1970 (UTC).
 * @property racionesBase raciones para las que están escritas las cantidades (null = sin indicar).
 * @property categorias vacía significa "Sin clasificar".
 * @property miniatura nombre del fichero de imagen guardado en el móvil, o null si no hay.
 */
data class Receta(
    val id: Long,
    val uuid: String,
    val titulo: String,
    val enlace: String,
    val plataforma: Plataforma,
    val fecha: Long,
    val racionesBase: Int? = null,
    val notas: String = "",
    val favorita: Boolean = false,
    val categorias: List<Categoria> = emptyList(),
    val ingredientes: List<Ingrediente> = emptyList(),
    val miniatura: String? = null,
)

/**
 * Producto de la lista de la compra.
 *
 * @property cantidad cantidad exacta en la unidad base de su magnitud: gramos para MASA,
 *   mililitros para VOLUMEN y la propia unidad en el resto. Se redondea solo al mostrarla.
 */
data class LineaCompra(
    val id: Long,
    val nombre: String,
    val cantidad: Double?,
    val unidad: Unidad,
    val marcada: Boolean = false,
)
