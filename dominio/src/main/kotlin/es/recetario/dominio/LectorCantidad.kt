package es.recetario.dominio

/** Resultado de interpretar lo que el usuario escribe en el campo "Cantidad". */
sealed interface Lectura {
    data object Vacia : Lectura
    data object Invalida : Lectura
    data class Valida(val valor: Double) : Lectura
}

/** Entiende "200", "1,5", "1.5", "1.000", "1/2", "1 1/2" y "1½". */
object LectorCantidad {

    private const val MAXIMO = 1_000_000.0
    private val MILES = Regex("^\\d{1,3}(?:\\.\\d{3})+$")
    private val DECIMAL = Regex("^\\d+(?:[.,]\\d+)?$|^[.,]\\d+$")
    private val FRACCION = Regex("^(?:(\\d+)\\s+)?(\\d+)\\s*/\\s*(\\d+)$")
    private val SIMBOLOS = mapOf(
        '¼' to "1/4", '½' to "1/2", '¾' to "3/4", '⅓' to "1/3", '⅔' to "2/3", '⅛' to "1/8",
    )

    fun leer(texto: String): Lectura {
        // Se antepone un espacio para que "1½" se lea como "1 1/2".
        val limpio = texto.map { SIMBOLOS[it]?.let { fraccion -> " $fraccion" } ?: it.toString() }.joinToString("").trim()
        if (limpio.isEmpty()) return Lectura.Vacia
        val valor = when {
            // En español el punto separa los miles: "1.000" son mil, no uno.
            MILES.matches(limpio) -> limpio.replace(".", "").toDoubleOrNull()
            DECIMAL.matches(limpio) -> limpio.replace(',', '.').toDoubleOrNull()
            else -> fraccion(limpio)
        }
        return if (valor != null && valor > 0.0 && valor <= MAXIMO) Lectura.Valida(valor) else Lectura.Invalida
    }

    private fun fraccion(texto: String): Double? {
        val (entero, numerador, denominador) = FRACCION.matchEntire(texto)?.destructured ?: return null
        val divisor = denominador.toDouble()
        if (divisor == 0.0) return null
        return (entero.toDoubleOrNull() ?: 0.0) + numerador.toDouble() / divisor
    }
}
