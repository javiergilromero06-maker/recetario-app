package es.recetario.datos

import android.content.Context
import androidx.room3.Database
import androidx.room3.Room
import androidx.room3.RoomDatabase
import androidx.room3.migration.Migration
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import es.recetario.dominio.Normalizador
import kotlinx.coroutines.Dispatchers

/**
 * Base de datos local. Se guarda en el almacenamiento privado de la app, por lo que
 * sobrevive a los reinicios y a las actualizaciones, pero no a la desinstalación.
 *
 * Al cambiar las tablas hay que subir [version] y añadir una migración. No se usa la
 * migración destructiva a propósito: borraría las recetas.
 */
@Database(
    entities = [
        RecetaEntidad::class,
        CategoriaEntidad::class,
        RecetaCategoriaEntidad::class,
        IngredienteEntidad::class,
        LineaCompraEntidad::class,
    ],
    version = 2,
)
abstract class BaseDatos : RoomDatabase() {

    abstract fun recetas(): RecetaDao
    abstract fun categorias(): CategoriaDao
    abstract fun compra(): CompraDao

    companion object {
        private const val FICHERO = "recetario.db"
        private val CATEGORIAS_INICIALES = listOf("Desayunos", "Comidas", "Cenas", "Postres", "Snacks", "Bebidas")

        fun crear(contexto: Context): BaseDatos =
            Room.databaseBuilder<BaseDatos>(contexto.applicationContext, FICHERO)
                // SQLite incluido en la app: mismo comportamiento en todos los móviles.
                .setDriver(BundledSQLiteDriver())
                // Ninguna consulta se ejecuta en el hilo de la interfaz.
                .setQueryCoroutineContext(Dispatchers.IO)
                .addCallback(CrearCategorias)
                .addMigrations(MIGRACION_1_2)
                .build()

        /** Versión 2: imagen de cada receta. Solo añade columnas, así que conserva todos los datos. */
        private val MIGRACION_1_2 = Migration(1, 2) { conexion ->
            conexion.execSQL("ALTER TABLE recetas ADD COLUMN miniatura TEXT")
            conexion.execSQL("ALTER TABLE recetas ADD COLUMN imagen_buscada INTEGER NOT NULL DEFAULT 0")
        }

        /** Se ejecuta una sola vez, al crear el fichero. Si luego borras una categoría inicial, no reaparece. */
        private object CrearCategorias : RoomDatabase.Callback() {
            override suspend fun onCreate(connection: SQLiteConnection) {
                CATEGORIAS_INICIALES.forEachIndexed { posicion, nombre ->
                    connection.execSQL(
                        "INSERT INTO categorias (nombre, nombre_normalizado, posicion) " +
                            "VALUES ('$nombre', '${Normalizador.texto(nombre)}', $posicion)",
                    )
                }
            }
        }
    }
}
