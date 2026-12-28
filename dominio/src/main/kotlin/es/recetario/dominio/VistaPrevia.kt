package es.recetario.dominio

/**
 * Localiza la imagen de vista previa de un enlace: la misma que muestra una app de mensajería
 * al pegar el enlace en un chat. Solo trabaja con texto; la descarga la hace el módulo :app.
 */
object VistaPrevia {

    private val META = Regex("<meta\\b[^>]*>", RegexOption.IGNORE_CASE)
    private val ATRIBUTO = Regex("([a-z:-]+)\\s*=\\s*(?:\"([^\"]*)\"|'([^']*)')", RegexOption.IGNORE_CASE)
    private val ENTIDAD_NUMERICA = Regex("&#(x[0-9a-f]+|\\d+);", RegexOption.IGNORE_CASE)

    // De más a menos fiable. Son etiquetas públicas pensadas precisamente para vistas previas.
    private val ETIQUETAS = listOf("og:image:secure_url", "og:image", "og:image:url", "twitter:image", "twitter:image:src")

    /**
     * Direcciones de imagen que se conocen sin leer la página, en orden de preferencia.
     * YouTube publica las miniaturas en una dirección fija a partir del identificador del vídeo.
     */
    fun directas(enlace: String): List<String> {
        if (AnalizadorEnlace.plataforma(enlace) != Plataforma.YOUTUBE) return emptyList()
        val id = AnalizadorEnlace.normalizar(enlace).substringAfter("watch?v=", "").takeIf { it.isNotEmpty() } ?: return emptyList()
        // "oardefault" es la versión vertical y solo existe en los Shorts.
        return listOf("oardefault", "hq720", "hqdefault").map { "https://i.ytimg.com/vi/$id/$it.jpg" }
    }

    /**
     * Lee la imagen de vista previa declarada en la cabecera de una página.
     * @param pagina dirección de la página, para completar rutas relativas.
     * @return dirección https de la imagen, o null si la página no declara ninguna.
     */
    fun imagen(html: String, pagina: String): String? {
        val declaradas = mutableMapOf<String, String>()
        for (etiqueta in META.findAll(html)) {
            val atributos = ATRIBUTO.findAll(etiqueta.value).associate { it.groupValues[1].lowercase() to it.groupValues[2] + it.groupValues[3] }
            val nombre = (atributos["property"] ?: atributos["name"])?.lowercase() ?: continue
            val contenido = atributos["content"]?.trim().orEmpty()
            if (nombre in ETIQUETAS && contenido.isNotEmpty()) declaradas.putIfAbsent(nombre, contenido)
        }
        return ETIQUETAS.firstNotNullOfOrNull { declaradas[it]?.let { valor -> absoluta(sinEntidades(valor), pagina) } }
    }

    private fun absoluta(direccion: String, pagina: String): String? {
        val origen = Regex("^https?://[^/?#]+", RegexOption.IGNORE_CASE).find(pagina)?.value ?: return null
        val completa = when {
            direccion.startsWith("//") -> "https:$direccion"
            direccion.startsWith("/") -> origen + direccion
            else -> direccion
        }
        // Android bloquea las conexiones sin cifrar, así que se pide siempre por https.
        return completa.replaceFirst(Regex("^http://", RegexOption.IGNORE_CASE), "https://").takeIf { AnalizadorEnlace.esValido(it) }
    }

    private fun sinEntidades(texto: String): String =
        texto.replace(ENTIDAD_NUMERICA) { coincidencia ->
            val codigo = coincidencia.groupValues[1]
            val numero = if (codigo.startsWith("x", ignoreCase = true)) codigo.drop(1).toIntOrNull(16) else codigo.toIntOrNull()
            if (numero != null && Character.isValidCodePoint(numero)) String(Character.toChars(numero)) else ""
        }.replace("&quot;", "\"").replace("&amp;", "&")
}
