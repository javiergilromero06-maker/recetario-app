package es.recetario.dominio

/** Extrae, clasifica y compara enlaces. Solo trabaja con el texto: nunca accede a la red. */
object AnalizadorEnlace {

    // Primer enlace http(s) dentro de un texto compartido ("Mira esto https://... ¡qué rico!").
    private val ENLACE_EN_TEXTO = Regex("https?://[^\\s<>\"]+", RegexOption.IGNORE_CASE)

    // Enlace pegado sin protocolo: "www.instagram.com/reel/abc".
    private val ENLACE_SIN_PROTOCOLO =
        Regex("^(?:[a-z0-9](?:[a-z0-9-]*[a-z0-9])?\\.)+[a-z]{2,}(?:[/?#]\\S*)?$", RegexOption.IGNORE_CASE)

    // protocolo :// autoridad  ruta  ?consulta  #fragmento
    private val PARTES = Regex("^(https?)://([^/?#]+)([^?#]*)(?:\\?([^#]*))?(?:#(.*))?$", RegexOption.IGNORE_CASE)

    // Nombre de servidor válido, con al menos un punto y sin caracteres extraños.
    private val SERVIDOR = Regex("^[\\p{L}\\p{N}](?:[\\p{L}\\p{N}._-]*[\\p{L}\\p{N}])?$")

    private const val PUNTUACION_FINAL = ".,;:!?)]}'»”"

    // Parámetros de seguimiento que no identifican el contenido de una web.
    private val SEGUIMIENTO = setOf(
        "fbclid", "gclid", "dclid", "msclkid", "mc_cid", "mc_eid", "igsh", "igshid", "mibextid", "ref_src",
    )

    // En Facebook la publicación se identifica con estos parámetros; los demás se descartan.
    private val IDENTIFICADORES_FACEBOOK = setOf("v", "story_fbid", "fbid", "id")

    private data class Partes(val servidor: String, val ruta: String, val consulta: String, val fragmento: String)

    /**
     * Busca el primer enlace del texto y lo devuelve listo para guardar.
     * @return null si no hay ningún enlace web válido.
     */
    fun extraer(texto: String?): String? {
        val limpio = texto?.trim().orEmpty()
        if (limpio.isEmpty()) return null
        val candidato = ENLACE_EN_TEXTO.find(limpio)?.value?.trimEnd { it in PUNTUACION_FINAL }
            ?: limpio.takeIf { ENLACE_SIN_PROTOCOLO.matches(it) }?.let { "https://$it" }
            ?: return null
        return candidato.takeIf { separar(it) != null }
    }

    /** Indica si el texto completo es un enlace web válido. */
    fun esValido(enlace: String): Boolean = separar(enlace.trim()) != null

    /** Deduce la plataforma por el nombre del servidor. */
    fun plataforma(enlace: String): Plataforma {
        val servidor = separar(enlace.trim())?.servidor ?: return Plataforma.WEB
        return when {
            servidor.perteneceA("instagram.com", "instagr.am") -> Plataforma.INSTAGRAM
            servidor.perteneceA("facebook.com", "fb.watch", "fb.com", "fb.me") -> Plataforma.FACEBOOK
            servidor.perteneceA("tiktok.com") -> Plataforma.TIKTOK
            servidor.perteneceA("youtube.com", "youtu.be") -> Plataforma.YOUTUBE
            else -> Plataforma.WEB
        }
    }

    /**
     * Forma canónica del enlace, usada solo para detectar duplicados.
     * Dos enlaces al mismo vídeo compartidos en momentos distintos dan el mismo resultado.
     *
     * Limitación: los enlaces cortos (vm.tiktok.com, facebook.com/share) no contienen el
     * identificador del vídeo y no se pueden resolver sin Internet.
     */
    fun normalizar(enlace: String): String {
        val partes = separar(enlace.trim()) ?: return enlace.trim()
        val servidor = partes.servidor.removePrefix("www.").removePrefix("m.")
        val tramos = partes.ruta.split('/').filter { it.isNotEmpty() }
        return when (plataforma(enlace)) {
            Plataforma.INSTAGRAM -> canonicoInstagram(tramos)
            Plataforma.YOUTUBE -> canonicoYoutube(servidor, tramos, partes.consulta)
            Plataforma.TIKTOK -> canonicoTiktok(servidor, tramos)
            Plataforma.FACEBOOK -> {
                val consulta = filtrarConsulta(partes.consulta) { it in IDENTIFICADORES_FACEBOOK }
                unir(servidor, tramos, consulta)
            }
            Plataforma.WEB -> {
                val consulta = filtrarConsulta(partes.consulta) { it !in SEGUIMIENTO && !it.startsWith("utm_") }
                // Algunas webs usan "#/ruta" o "#!ruta" como dirección real; un "#ancla" normal se ignora.
                val ruta = partes.fragmento.takeIf { it.startsWith("/") || it.startsWith("!") }?.let { "#$it" }.orEmpty()
                unir(servidor, tramos, consulta) + ruta
            }
        }
    }

    // /reel/ID, /reels/ID, /p/ID, /tv/ID y /usuario/reel/ID apuntan a la misma publicación.
    private fun canonicoInstagram(tramos: List<String>): String {
        val tipo = tramos.indexOfFirst { it in setOf("p", "reel", "reels", "tv") }
        val codigo = if (tipo >= 0) tramos.getOrNull(tipo + 1) else null
        return if (codigo != null) "instagram.com/p/$codigo" else unir("instagram.com", tramos, "")
    }

    // youtu.be/ID, /watch?v=ID, /shorts/ID, /live/ID y /embed/ID son el mismo vídeo.
    private fun canonicoYoutube(servidor: String, tramos: List<String>, consulta: String): String {
        val identificador = when {
            servidor.perteneceA("youtu.be") -> tramos.firstOrNull()
            tramos.firstOrNull() in setOf("shorts", "live", "embed", "v") -> tramos.getOrNull(1)
            else -> parametros(consulta).firstOrNull { it.first == "v" }?.second
        }
        return if (!identificador.isNullOrEmpty()) "youtube.com/watch?v=$identificador"
        else unir("youtube.com", tramos, filtrarConsulta(consulta) { it == "list" })
    }

    private fun canonicoTiktok(servidor: String, tramos: List<String>): String {
        val video = tramos.indexOfFirst { it == "video" || it == "photo" }
        val codigo = if (video >= 0) tramos.getOrNull(video + 1) else null
        return if (codigo != null) "tiktok.com/video/$codigo" else unir(servidor, tramos, "")
    }

    private fun separar(enlace: String): Partes? {
        val grupos = PARTES.matchEntire(enlace)?.groupValues ?: return null
        // Se descarta "usuario@" (truco habitual para disfrazar enlaces) y el puerto.
        val servidor = grupos[2].substringAfterLast('@').substringBefore(':').lowercase().trimEnd('.')
        if ('.' !in servidor || ".." in servidor || !SERVIDOR.matches(servidor)) return null
        if (enlace.any { it.isWhitespace() }) return null
        return Partes(servidor, grupos[3], grupos[4], grupos[5])
    }

    // "m.instagram.com" pertenece a "instagram.com"; "noinstagram.com" no.
    private fun String.perteneceA(vararg dominios: String): Boolean = dominios.any { this == it || endsWith(".$it") }

    private fun parametros(consulta: String): List<Pair<String, String>> =
        consulta.split('&').filter { it.isNotEmpty() }.map { it.substringBefore('=') to it.substringAfter('=', "") }

    // Se ordenan para que "?a=1&b=2" y "?b=2&a=1" se consideren iguales.
    private fun filtrarConsulta(consulta: String, conservar: (String) -> Boolean): String =
        parametros(consulta).filter { conservar(it.first.lowercase()) }.sortedBy { it.first }
            .joinToString("&") { (clave, valor) -> "$clave=$valor" }

    private fun unir(servidor: String, tramos: List<String>, consulta: String): String =
        (listOf(servidor) + tramos).joinToString("/") + if (consulta.isEmpty()) "" else "?$consulta"
}
