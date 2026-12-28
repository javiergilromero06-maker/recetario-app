package es.recetario.dominio

import java.util.UUID
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/**
 * Contenido de una copia ya validado. Las categorías de cada receta llevan id 0: se enlazan por nombre.
 *
 * @property imagenes imagen JPEG de cada receta, por uuid y codificada en Base64.
 */
data class ContenidoCopia(
    val categorias: List<String>,
    val recetas: List<Receta>,
    val compra: List<LineaCompra>,
    val imagenes: Map<String, String> = emptyMap(),
)

/** La copia no se puede usar. El mensaje está listo para mostrarse al usuario. */
class CopiaInvalidaException(mensaje: String, causa: Throwable? = null) : Exception(mensaje, causa)

/**
 * Lectura y escritura del fichero JSON.
 *
 * Al leer se valida todo el fichero antes de devolver nada, de modo que una copia dañada
 * nunca llega a modificar la base de datos.
 */
object CopiaSeguridad {

    const val VERSION = 1
    private const val FORMATO = "recetario"

    private val json = Json {
        prettyPrint = true
        encodeDefaults = true
        ignoreUnknownKeys = true // permite leer copias con campos añadidos en el futuro
    }

    fun escribir(contenido: ContenidoCopia, fecha: Long): String = json.encodeToString(
        CopiaDto(
            formato = FORMATO,
            version = VERSION,
            fecha = fecha,
            categorias = contenido.categorias,
            recetas = contenido.recetas.map { aDto(it, contenido.imagenes[it.uuid]) },
            compra = contenido.compra.map { LineaDto(it.nombre, it.cantidad, it.unidad.clave, it.marcada) },
        ),
    )

    /** @throws CopiaInvalidaException si el fichero no es una copia válida. */
    fun leer(texto: String): ContenidoCopia {
        // El BOM inicial lo añaden algunos editores de Windows y no forma parte del JSON.
        val limpio = texto.removePrefix("\uFEFF")
        val copia = try {
            json.decodeFromString<CopiaDto>(limpio)
        } catch (e: SerializationException) {
            throw CopiaInvalidaException("El fichero no es una copia de Recetario o está dañado.", e)
        } catch (e: IllegalArgumentException) {
            throw CopiaInvalidaException("El fichero no es una copia de Recetario o está dañado.", e)
        }
        if (copia.formato != FORMATO) throw CopiaInvalidaException("El fichero no es una copia de Recetario.")
        if (copia.version > VERSION) {
            throw CopiaInvalidaException("La copia se creó con una versión más nueva de la app. Actualízala antes de importar.")
        }
        val leidas = copia.recetas.mapIndexed { indice, dto -> aReceta(dto, indice + 1) to dto.imagen }.distinctBy { it.first.uuid }
        val recetas = leidas.map { it.first }
        val imagenes = leidas.mapNotNull { (receta, imagen) -> imagen?.let { receta.uuid to it } }.toMap()
        // Una categoría usada en una receta pero ausente de la lista general también se conserva.
        val categorias = limpiarCategorias(copia.categorias + recetas.flatMap { r -> r.categorias.map { it.nombre } })
        val compra = copia.compra.mapIndexed { indice, dto -> aLinea(dto, indice + 1) }
        return ContenidoCopia(categorias, recetas, compra, imagenes)
    }

    private fun aDto(receta: Receta, imagen: String?) = RecetaDto(
        uuid = receta.uuid,
        titulo = receta.titulo,
        enlace = receta.enlace,
        plataforma = receta.plataforma.clave,
        fecha = receta.fecha,
        racionesBase = receta.racionesBase,
        notas = receta.notas,
        favorita = receta.favorita,
        categorias = receta.categorias.map { it.nombre },
        ingredientes = receta.ingredientes.map { IngredienteDto(it.nombre, it.cantidad, it.unidad.clave) },
        imagen = imagen,
    )

    private fun aReceta(dto: RecetaDto, posicion: Int): Receta {
        fun exigir(condicion: Boolean, motivo: String) {
            if (!condicion) throw CopiaInvalidaException("La receta $posicion de la copia $motivo.")
        }
        exigir(dto.titulo.isNotBlank(), "no tiene título")
        exigir(AnalizadorEnlace.esValido(dto.enlace), "tiene un enlace no válido")
        exigir(
            dto.racionesBase == null || dto.racionesBase in EscaladorRaciones.MINIMO..EscaladorRaciones.MAXIMO,
            "tiene unas raciones no válidas",
        )
        val ingredientes = dto.ingredientes.map { ingrediente ->
            val unidad = Unidad.desdeClave(ingrediente.unidad)
            exigir(ingrediente.nombre.isNotBlank(), "tiene un ingrediente sin nombre")
            exigir(unidad != null, "usa una unidad desconocida («${ingrediente.unidad}»)")
            exigir(cantidadValida(ingrediente.cantidad), "tiene una cantidad no válida en «${ingrediente.nombre}»")
            Ingrediente(ingrediente.nombre.trim(), ingrediente.cantidad, unidad!!)
        }
        return Receta(
            id = 0,
            uuid = dto.uuid.ifBlank { UUID.randomUUID().toString() },
            titulo = dto.titulo.trim(),
            enlace = dto.enlace.trim(),
            plataforma = Plataforma.desdeClave(dto.plataforma),
            fecha = dto.fecha,
            racionesBase = dto.racionesBase,
            notas = dto.notas,
            favorita = dto.favorita,
            categorias = limpiarCategorias(dto.categorias).map { Categoria(0, it) },
            ingredientes = ingredientes,
        )
    }

    private fun aLinea(dto: LineaDto, posicion: Int): LineaCompra {
        val unidad = Unidad.desdeClave(dto.unidad)
        if (dto.nombre.isBlank() || unidad == null || !cantidadValida(dto.cantidad)) {
            throw CopiaInvalidaException("El producto $posicion de la lista de la compra no es válido.")
        }
        return SumadorCompra.linea(dto.nombre, dto.cantidad, unidad).copy(marcada = dto.marcada)
    }

    private fun limpiarCategorias(nombres: List<String>): List<String> =
        nombres.map { it.trim() }.filter { it.isNotEmpty() && !Validador.esReservado(it) }.distinctBy(Normalizador::texto)

    private fun cantidadValida(cantidad: Double?): Boolean = cantidad == null || (cantidad.isFinite() && cantidad > 0)
}

// Estructura exacta del fichero. Es independiente de la base de datos para poder cambiar una sin romper la otra.

@Serializable
private data class CopiaDto(
    val formato: String,
    val version: Int,
    val fecha: Long,
    val categorias: List<String> = emptyList(),
    val recetas: List<RecetaDto> = emptyList(),
    val compra: List<LineaDto> = emptyList(),
)

@Serializable
private data class RecetaDto(
    val uuid: String = "",
    val titulo: String,
    val enlace: String,
    val plataforma: String = Plataforma.WEB.clave,
    val fecha: Long,
    @SerialName("raciones_base") val racionesBase: Int? = null,
    val notas: String = "",
    val favorita: Boolean = false,
    val categorias: List<String> = emptyList(),
    val ingredientes: List<IngredienteDto> = emptyList(),
    val imagen: String? = null, // opcional: las copias de la versión 1.0 no la tienen
)

@Serializable
private data class IngredienteDto(val nombre: String, val cantidad: Double? = null, val unidad: String = Unidad.UNIDAD.clave)

@Serializable
private data class LineaDto(
    val nombre: String,
    val cantidad: Double? = null,
    val unidad: String = Unidad.UNIDAD.clave,
    val marcada: Boolean = false,
)
