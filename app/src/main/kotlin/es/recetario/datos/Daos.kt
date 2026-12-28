package es.recetario.datos

import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.Query
import androidx.room3.Transaction
import androidx.room3.Update
import kotlinx.coroutines.flow.Flow

/** Consultas de recetas. Las que devuelven Flow se vuelven a emitir solas cuando cambian los datos. */
@Dao
interface RecetaDao {

    @Transaction
    @Query("SELECT * FROM recetas ORDER BY fecha DESC, id DESC")
    fun observarTodas(): Flow<List<RecetaCompleta>>

    @Transaction
    @Query("SELECT * FROM recetas WHERE id = :id")
    fun observar(id: Long): Flow<RecetaCompleta?>

    @Transaction
    @Query("SELECT * FROM recetas ORDER BY fecha DESC, id DESC")
    suspend fun todas(): List<RecetaCompleta>

    @Transaction
    @Query("SELECT * FROM recetas WHERE id = :id")
    suspend fun obtener(id: Long): RecetaCompleta?

    @Query("SELECT * FROM recetas WHERE enlace_normalizado = :enlace AND id != :excluida ORDER BY fecha DESC LIMIT 1")
    suspend fun buscarPorEnlace(enlace: String, excluida: Long): RecetaEntidad?

    @Query("SELECT uuid FROM recetas")
    suspend fun uuids(): List<String>

    @Insert
    suspend fun insertar(receta: RecetaEntidad): Long

    @Update
    suspend fun actualizar(receta: RecetaEntidad): Int

    @Query("UPDATE recetas SET favorita = :favorita WHERE id = :id")
    suspend fun marcarFavorita(id: Long, favorita: Boolean)

    @Query("UPDATE recetas SET raciones_base = :raciones WHERE id = :id")
    suspend fun fijarRacionesBase(id: Long, raciones: Int)

    @Query("SELECT * FROM recetas WHERE miniatura IS NULL AND imagen_buscada = 0 ORDER BY fecha DESC")
    suspend fun sinImagen(): List<RecetaEntidad>

    @Query("SELECT miniatura FROM recetas WHERE miniatura IS NOT NULL")
    suspend fun miniaturas(): List<String>

    @Query("UPDATE recetas SET miniatura = :fichero, imagen_buscada = 1 WHERE id = :id")
    suspend fun fijarMiniatura(id: Long, fichero: String?)

    @Query("UPDATE recetas SET imagen_buscada = 0 WHERE miniatura IS NULL")
    suspend fun repetirBusquedas()

    @Query("UPDATE recetas SET imagen_buscada = 1 WHERE id = :id")
    suspend fun marcarImagenBuscada(id: Long)

    @Query("DELETE FROM recetas WHERE id = :id")
    suspend fun borrar(id: Long)

    @Query("DELETE FROM recetas")
    suspend fun borrarTodas()

    @Insert
    suspend fun insertarCategorias(relaciones: List<RecetaCategoriaEntidad>)

    @Query("DELETE FROM receta_categoria WHERE receta_id = :recetaId")
    suspend fun borrarCategorias(recetaId: Long)

    @Insert
    suspend fun insertarIngredientes(ingredientes: List<IngredienteEntidad>)

    @Query("DELETE FROM ingredientes WHERE receta_id = :recetaId")
    suspend fun borrarIngredientes(recetaId: Long)
}

@Dao
interface CategoriaDao {

    @Query("SELECT * FROM categorias ORDER BY posicion, id")
    fun observarTodas(): Flow<List<CategoriaEntidad>>

    @Query("SELECT * FROM categorias ORDER BY posicion, id")
    suspend fun todas(): List<CategoriaEntidad>

    @Query("SELECT COALESCE(MAX(posicion), -1) + 1 FROM categorias")
    suspend fun siguientePosicion(): Int

    @Insert
    suspend fun insertar(categoria: CategoriaEntidad): Long

    @Query("UPDATE categorias SET nombre = :nombre, nombre_normalizado = :normalizado WHERE id = :id")
    suspend fun renombrar(id: Long, nombre: String, normalizado: String)

    @Query("DELETE FROM categorias WHERE id = :id")
    suspend fun borrar(id: Long)

    @Query("DELETE FROM categorias")
    suspend fun borrarTodas()
}

@Dao
interface CompraDao {

    @Query("SELECT * FROM compra ORDER BY marcada, id")
    fun observarTodas(): Flow<List<LineaCompraEntidad>>

    @Query("SELECT * FROM compra ORDER BY marcada, id")
    suspend fun todas(): List<LineaCompraEntidad>

    @Insert
    suspend fun insertar(lineas: List<LineaCompraEntidad>)

    @Update
    suspend fun actualizar(lineas: List<LineaCompraEntidad>)

    @Query("UPDATE compra SET marcada = :marcada WHERE id = :id")
    suspend fun marcar(id: Long, marcada: Boolean)

    @Query("DELETE FROM compra WHERE id = :id")
    suspend fun borrar(id: Long)

    @Query("DELETE FROM compra WHERE marcada = 1")
    suspend fun borrarMarcadas()

    @Query("DELETE FROM compra")
    suspend fun borrarTodas()
}
