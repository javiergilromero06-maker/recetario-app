package es.recetario.dominio

/** Reglas de los datos que escribe el usuario. Devuelven el mensaje de error, o null si es correcto. */
object Validador {

    const val SIN_CLASIFICAR = "Sin clasificar"
    const val TODAS = "Todas"
    private const val LARGO_MAXIMO_CATEGORIA = 40
    private val RESERVADOS = setOf(SIN_CLASIFICAR, TODAS).map(Normalizador::texto).toSet()

    fun titulo(titulo: String): String? = if (titulo.isBlank()) "Escribe un título." else null

    fun enlace(enlace: String): String? = when {
        enlace.isBlank() -> "Pega el enlace de la receta."
        AnalizadorEnlace.extraer(enlace) == null -> "No es un enlace válido. Debe parecerse a https://ejemplo.com/receta."
        else -> null
    }

    /**
     * @param idPropio id de la categoría que se está renombrando, para no compararla consigo misma.
     */
    fun categoria(nombre: String, existentes: List<Categoria>, idPropio: Long? = null): String? {
        val clave = Normalizador.texto(nombre)
        return when {
            clave.isEmpty() -> "Escribe un nombre."
            nombre.trim().length > LARGO_MAXIMO_CATEGORIA -> "Usa como máximo $LARGO_MAXIMO_CATEGORIA caracteres."
            esReservado(nombre) -> "Ese nombre está reservado por la app."
            existentes.any { it.id != idPropio && Normalizador.texto(it.nombre) == clave } -> "Ya existe esa categoría."
            else -> null
        }
    }

    fun esReservado(nombre: String): Boolean = Normalizador.texto(nombre) in RESERVADOS
}
