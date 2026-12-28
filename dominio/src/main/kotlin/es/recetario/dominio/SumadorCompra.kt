package es.recetario.dominio

/**
 * Cambios que hay que aplicar a la lista de la compra.
 *
 * @property actualizar líneas que ya existían, con la cantidad sumada.
 * @property insertar líneas nuevas (su id es 0 hasta guardarse).
 */
data class CambiosCompra(val actualizar: List<LineaCompra>, val insertar: List<LineaCompra>)

/** Suma los productos repetidos solo cuando sus unidades son compatibles. */
object SumadorCompra {

    // Dos líneas se suman si comparten producto y grupo de unidad.
    private data class Clave(val producto: String, val grupo: String)

    /**
     * Crea una línea con la cantidad en la unidad base: 1 kg se guarda como 1000 g.
     * Un ingrediente sin cantidad se guarda como "al gusto" solo si así se indicó.
     */
    fun linea(nombre: String, cantidad: Double?, unidad: Unidad): LineaCompra {
        val unidadBase = when (unidad.magnitud) {
            Magnitud.MASA -> Unidad.GRAMO
            Magnitud.VOLUMEN -> Unidad.MILILITRO
            else -> unidad
        }
        val valor = cantidad?.takeIf { unidad.magnitud != Magnitud.SIN_CANTIDAD }?.times(unidad.factorBase)
        // Sin cantidad, la unidad no aporta nada ("azúcar, g"): se guarda sin ella.
        val unidadFinal = if (valor == null && unidad != Unidad.AL_GUSTO) Unidad.UNIDAD else unidadBase
        return LineaCompra(id = 0, nombre = nombre.trim(), cantidad = valor, unidad = unidadFinal)
    }

    /** Líneas de una receta para las raciones elegidas, con cantidades exactas. */
    fun desdeReceta(receta: Receta, raciones: Int): List<LineaCompra> =
        receta.ingredientes.map { ingrediente ->
            linea(ingrediente.nombre, EscaladorRaciones.exacta(ingrediente, raciones, receta.racionesBase), ingrediente.unidad)
        }

    /**
     * Combina [nuevas] con [existentes]. Los productos ya marcados como comprados no se
     * tocan: si vuelven a hacer falta, aparecen en una línea nueva.
     */
    fun combinar(existentes: List<LineaCompra>, nuevas: List<LineaCompra>): CambiosCompra {
        val pendientes = LinkedHashMap<Clave, LineaCompra>()
        existentes.filterNot { it.marcada }.forEach { pendientes.putIfAbsent(clave(it), it) }
        val tocadas = LinkedHashSet<Clave>()
        for (nueva in nuevas) {
            val clave = clave(nueva)
            pendientes[clave] = pendientes[clave]?.let { it.copy(cantidad = sumar(it.cantidad, nueva.cantidad)) } ?: nueva
            tocadas += clave
        }
        val (insertar, actualizar) = tocadas.map { pendientes.getValue(it) }.partition { it.id == 0L }
        return CambiosCompra(actualizar = actualizar, insertar = insertar)
    }

    private fun clave(linea: LineaCompra): Clave {
        val grupo = when {
            linea.cantidad == null -> Magnitud.SIN_CANTIDAD.name
            linea.unidad.magnitud == Magnitud.PROPIA -> linea.unidad.clave
            else -> linea.unidad.magnitud.name
        }
        return Clave(Normalizador.claveProducto(linea.nombre), grupo)
    }

    private fun sumar(a: Double?, b: Double?): Double? = if (a == null || b == null) a ?: b else a + b
}
