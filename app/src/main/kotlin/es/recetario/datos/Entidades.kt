package es.recetario.datos

import androidx.room3.ColumnInfo
import androidx.room3.Embedded
import androidx.room3.Entity
import androidx.room3.ForeignKey
import androidx.room3.Index
import androidx.room3.Junction
import androidx.room3.PrimaryKey
import androidx.room3.Relation

/** Receta. "enlace_normalizado" se indexa para detectar duplicados, pero admite repetidos: solo se avisa. */
@Entity(tableName = "recetas", indices = [Index("uuid", unique = true), Index("enlace_normalizado")])
data class RecetaEntidad(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val uuid: String, // identidad estable entre copias; evita duplicar recetas al importar dos veces
    val titulo: String,
    val enlace: String,
    @ColumnInfo(name = "enlace_normalizado") val enlaceNormalizado: String,
    val plataforma: String,
    val fecha: Long,
    @ColumnInfo(name = "raciones_base") val racionesBase: Int?,
    val notas: String,
    val favorita: Boolean,
    /** Nombre del fichero de imagen, o null si no hay. Añadida en la versión 2. */
    val miniatura: String? = null,
    /** La página ya se consultó y no tenía imagen: evita repetir la búsqueda cada vez que se abre la app. */
    @ColumnInfo(name = "imagen_buscada", defaultValue = "0") val imagenBuscada: Boolean = false,
)

/** Categoría. "nombre_normalizado" impide crear "Cenas" y "cenas" a la vez. */
@Entity(tableName = "categorias", indices = [Index("nombre_normalizado", unique = true)])
data class CategoriaEntidad(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val nombre: String,
    @ColumnInfo(name = "nombre_normalizado") val nombreNormalizado: String,
    val posicion: Int,
)

/**
 * Relación N:M entre recetas y categorías.
 *
 * El borrado en cascada afecta solo a esta tabla: al borrar una categoría desaparece la
 * relación, nunca la receta. Una receta sin filas aquí está "Sin clasificar".
 */
@Entity(
    tableName = "receta_categoria",
    primaryKeys = ["receta_id", "categoria_id"],
    foreignKeys = [
        ForeignKey(
            entity = RecetaEntidad::class,
            parentColumns = ["id"],
            childColumns = ["receta_id"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = CategoriaEntidad::class,
            parentColumns = ["id"],
            childColumns = ["categoria_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("categoria_id")],
)
data class RecetaCategoriaEntidad(
    @ColumnInfo(name = "receta_id") val recetaId: Long,
    @ColumnInfo(name = "categoria_id") val categoriaId: Long,
)

/** Ingrediente. Se borra con su receta. */
@Entity(
    tableName = "ingredientes",
    foreignKeys = [
        ForeignKey(
            entity = RecetaEntidad::class,
            parentColumns = ["id"],
            childColumns = ["receta_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("receta_id")],
)
data class IngredienteEntidad(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "receta_id") val recetaId: Long,
    val posicion: Int, // conserva el orden en que se escribieron
    val nombre: String,
    val cantidad: Double?,
    val unidad: String,
)

/** Producto de la compra. No se vincula con la receta: borrar la receta no altera la lista. */
@Entity(tableName = "compra")
data class LineaCompraEntidad(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val nombre: String,
    val cantidad: Double?, // exacta, en gramos, mililitros o la unidad propia
    val unidad: String,
    val marcada: Boolean,
)

/** Receta con sus categorías e ingredientes. Room rellena las listas con consultas adicionales. */
data class RecetaCompleta(
    @Embedded val receta: RecetaEntidad,
    @Relation(
        parentColumns = ["id"],
        entityColumns = ["id"],
        associateBy = Junction(
            value = RecetaCategoriaEntidad::class,
            parentColumns = ["receta_id"],
            entityColumns = ["categoria_id"],
        ),
    )
    val categorias: List<CategoriaEntidad>,
    @Relation(parentColumns = ["id"], entityColumns = ["receta_id"])
    val ingredientes: List<IngredienteEntidad>,
)
