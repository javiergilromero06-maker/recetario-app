package es.recetario.dominio

import kotlin.math.floor
import kotlin.math.max

/**
 * Ajuste de cantidades al número de raciones.
 *
 * Modelo lineal: q' = q_b * n_d / n_b, donde q_b es la cantidad base, n_d las raciones
 * deseadas y n_b las raciones base. Son funciones puras: nunca modifican la receta.
 */
object EscaladorRaciones {

    const val MINIMO = 1
    const val MAXIMO = 99

    // Absorbe el error de coma flotante en valores que caen justo en el límite (por ejemplo, 37,4999999).
    private const val EPSILON = 1e-9

    /**
     * Cantidad sin redondear. Es la que se envía a la lista de la compra, para que los
     * redondeos no se acumulen al sumar varias recetas.
     *
     * @return null si el ingrediente no tiene cantidad. Las unidades que no se escalan
     *   (pizca, al gusto) y las recetas sin raciones base devuelven la cantidad original.
     */
    fun exacta(ingrediente: Ingrediente, deseadas: Int, base: Int?): Double? {
        val cantidad = ingrediente.cantidad ?: return null
        if (ingrediente.unidad.paso == null || base == null || base == deseadas) return cantidad
        require(base > 0) { "Las raciones base deben ser mayores que cero" }
        require(deseadas > 0) { "Las raciones deseadas deben ser mayores que cero" }
        return cantidad * deseadas / base
    }

    /** Cantidad redondeada de forma práctica. Con las raciones originales no se redondea. */
    fun mostrada(ingrediente: Ingrediente, deseadas: Int, base: Int?): Double? {
        val exacta = exacta(ingrediente, deseadas, base) ?: return null
        return if (base == null || base == deseadas) exacta else redondear(exacta, ingrediente.unidad)
    }

    /** Múltiplo más cercano del paso de la unidad, con un paso como mínimo para no llegar a cero. */
    fun redondear(valor: Double, unidad: Unidad): Double {
        val paso = unidad.paso ?: return valor
        return max(paso, paso * floor(valor / paso + 0.5 + EPSILON))
    }
}
