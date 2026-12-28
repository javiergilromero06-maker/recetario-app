package es.recetario.dominio

import java.math.BigDecimal
import java.math.RoundingMode
import kotlin.math.abs
import kotlin.math.floor

/** Convierte cantidades en texto en español (coma decimal y fracciones de cocina). */
object FormatoCantidad {

    private val FRACCIONES = listOf(0.25 to "¼", 0.5 to "½", 0.75 to "¾")

    /** Texto para la ficha: "300 g", "1 ½ cucharadas", "al gusto" o "" si no hay cantidad. */
    fun cantidad(valor: Double?, unidad: Unidad): String = when {
        unidad.magnitud == Magnitud.SIN_CANTIDAD -> unidad.singular
        valor == null -> ""
        else -> "${numero(valor, unidad)} ${if (valor > 1.0) unidad.plural else unidad.singular}"
    }

    /**
     * Texto para la lista de la compra. Redondea aquí, al final de todas las sumas, y pasa
     * a kg o l a partir de 1000 g o 1000 ml.
     */
    fun compra(linea: LineaCompra): String {
        val valor = linea.cantidad ?: return cantidad(null, linea.unidad)
        return when (linea.unidad.magnitud) {
            Magnitud.MASA -> conMultiplo(EscaladorRaciones.redondear(valor, Unidad.GRAMO), Unidad.GRAMO, Unidad.KILOGRAMO)
            Magnitud.VOLUMEN ->
                conMultiplo(EscaladorRaciones.redondear(valor, Unidad.MILILITRO), Unidad.MILILITRO, Unidad.LITRO)
            else -> cantidad(EscaladorRaciones.redondear(valor, linea.unidad), linea.unidad)
        }
    }

    /** Número para un campo editable: sin unidad, sin separador de miles y con coma decimal. */
    fun editable(valor: Double?): String = valor?.let(::decimal).orEmpty()

    private fun conMultiplo(valorBase: Double, base: Unidad, multiplo: Unidad): String =
        if (valorBase >= multiplo.factorBase) "${decimal(valorBase / multiplo.factorBase)} ${multiplo.plural}"
        else "${decimal(valorBase)} ${base.plural}"

    // En g, kg, ml y l se leen mejor los decimales; en cucharadas o unidades, las fracciones.
    private fun numero(valor: Double, unidad: Unidad): String {
        if (unidad.magnitud != Magnitud.PROPIA) return decimal(valor)
        val entero = floor(valor)
        val simbolo = FRACCIONES.firstOrNull { abs(valor - entero - it.first) < 1e-6 }?.second ?: return decimal(valor)
        return if (entero == 0.0) simbolo else "${decimal(entero)} $simbolo"
    }

    private fun decimal(valor: Double): String {
        // Las cantidades muy pequeñas necesitan más decimales para no mostrarse como 0.
        val decimales = if (abs(valor) < 0.001) 6 else 3
        return BigDecimal.valueOf(valor).setScale(decimales, RoundingMode.HALF_UP).stripTrailingZeros()
            .toPlainString().replace('.', ',')
    }
}
