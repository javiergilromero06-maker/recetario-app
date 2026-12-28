package es.recetario.dominio

import java.text.Normalizer

/** Transformaciones de texto para comparar sin depender de tildes, mayúsculas ni plurales. */
object Normalizador {

    // Marcas diacríticas que quedan sueltas tras la descomposición NFD ("ó" -> "o" + tilde).
    private val DIACRITICOS = Regex("\\p{Mn}+")
    private val ESPACIOS = Regex("\\s+")

    /** "  Limón  Exprimido " -> "limon exprimido". */
    fun texto(entrada: String): String =
        Normalizer.normalize(entrada, Normalizer.Form.NFD)
            .replace(DIACRITICOS, "")
            .lowercase()
            .trim()
            .replace(ESPACIOS, " ")

    /**
     * Clave interna para saber si dos nombres son el mismo producto de la compra.
     * Reduce cada palabra a una raíz aproximada: "Huevos" y "huevo" dan la misma clave,
     * igual que "limones" y "limón". Nunca se muestra en pantalla.
     */
    fun claveProducto(nombre: String): String = texto(nombre).split(' ').joinToString(" ", transform = ::raiz)

    private fun raiz(palabra: String): String {
        if (palabra.length <= 3) return palabra
        // nueces -> nuez, arroces -> arroz
        if (palabra.endsWith("ces")) return palabra.dropLast(3) + "z"
        val sinS = palabra.removeSuffix("s")
        // La "e" del plural solo aparece tras estas consonantes (limones, panes, yogures).
        // Se quita también en singular (vinagre) para que ambas formas coincidan.
        val quitaE = sinS.length > 3 && sinS.endsWith('e') && sinS[sinS.length - 2] in "lnrdj"
        return if (quitaE) sinS.dropLast(1) else sinS
    }
}
