package es.recetario.datos

import androidx.room3.withReadTransaction
import androidx.room3.withWriteTransaction
import es.recetario.dominio.AnalizadorEnlace
import es.recetario.dominio.Categoria
import es.recetario.dominio.ContenidoCopia
import es.recetario.dominio.LineaCompra
import es.recetario.dominio.Normalizador
import es.recetario.dominio.Receta
import es.recetario.dominio.SumadorCompra
import java.util.UUID
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/** Cómo aplicar una copia de seguridad. */
enum class ModoImportacion {
    /** Añade lo que falta y conserva lo que ya hay. */
    COMBINAR,

    /** Borra todos los datos actuales y deja solo los de la copia. */
    REEMPLAZAR,
}

data class ResultadoImportacion(val anadidas: Int, val omitidas: Int)

/**
 * Único punto de acceso a los datos. Las pantallas no conocen Room.
 *
 * Las operaciones que tocan varias tablas van en una transacción: o se guardan todos los
 * cambios o ninguno, aunque la app se cierre a mitad.
 */
class RecetasRepositorio(private val bd: BaseDatos) {

    private val recetaDao = bd.recetas()
    private val categoriaDao = bd.categorias()
    private val compraDao = bd.compra()

    val recetas: Flow<List<Receta>> =
        recetaDao.observarTodas().map { lista -> lista.map { it.aDominio() } }.distinctUntilChanged()

    val categorias: Flow<List<Categoria>> =
        categoriaDao.observarTodas().map { lista -> lista.map { it.aDominio() } }.distinctUntilChanged()

    val compra: Flow<List<LineaCompra>> =
        compraDao.observarTodas().map { lista -> lista.map { it.aDominio() } }.distinctUntilChanged()

    // ---------- Recetas ----------

    fun observarReceta(id: Long): Flow<Receta?> = recetaDao.observar(id).map { it?.aDominio() }.distinctUntilChanged()

    suspend fun obtenerReceta(id: Long): Receta? = recetaDao.obtener(id)?.aDominio()

    /** Busca otra receta con el mismo contenido. @return id y título, o null si no hay ninguna. */
    suspend fun buscarDuplicada(enlace: String, excluida: Long = 0): RecetaExistente? =
        recetaDao.buscarPorEnlace(AnalizadorEnlace.normalizar(enlace), excluida)?.let { RecetaExistente(it.id, it.titulo) }

    /** Guardado rápido: solo título, enlace y categorías. La plataforma y la fecha son automáticas. */
    suspend fun crearReceta(titulo: String, enlace: String, categoriaIds: Set<Long>, miniatura: String? = null): Long = guardarReceta(
        receta = Receta(
            id = 0,
            uuid = UUID.randomUUID().toString(),
            titulo = titulo,
            enlace = enlace,
            plataforma = AnalizadorEnlace.plataforma(enlace),
            fecha = System.currentTimeMillis(),
            miniatura = miniatura,
        ),
        categoriaIds = categoriaIds,
    )

    /** Inserta la receta si su id es 0; si no, la actualiza. Sustituye sus categorías e ingredientes. */
    suspend fun guardarReceta(receta: Receta, categoriaIds: Set<Long>): Long = bd.withWriteTransaction {
        val id = if (receta.id == 0L) {
            recetaDao.insertar(receta.aEntidad())
        } else {
            val anterior = checkNotNull(recetaDao.obtener(receta.id)) { "La receta ya no existe" }.receta
            val nueva = receta.aEntidad()
            // Si el enlace ahora lleva a otro vídeo, la imagen antigua ya no sirve y se vuelve a buscar.
            val mismoVideo = nueva.enlaceNormalizado == anterior.enlaceNormalizado
            recetaDao.actualizar(
                nueva.copy(
                    miniatura = anterior.miniatura.takeIf { mismoVideo },
                    imagenBuscada = anterior.imagenBuscada && mismoVideo,
                ),
            )
            recetaDao.borrarCategorias(receta.id)
            recetaDao.borrarIngredientes(receta.id)
            receta.id
        }
        recetaDao.insertarCategorias(categoriaIds.map { RecetaCategoriaEntidad(id, it) })
        recetaDao.insertarIngredientes(receta.ingredientes.mapIndexed { i, ingrediente -> ingrediente.aEntidad(id, i) })
        id
    }

    // ---------- Imágenes ----------

    suspend fun recetasSinImagen(): List<EnlacePendiente> = recetaDao.sinImagen().map { EnlacePendiente(it.id, it.enlace) }

    suspend fun miniaturasEnUso(): Set<String> = recetaDao.miniaturas().toSet()

    /** @param fichero null para quitar la imagen. */
    suspend fun fijarMiniatura(id: Long, fichero: String?) = recetaDao.fijarMiniatura(id, fichero)

    /** Vuelve a dejar pendientes las recetas que se quedaron sin imagen. */
    suspend fun repetirBusquedas() = recetaDao.repetirBusquedas()

    suspend fun marcarImagenBuscada(id: Long) = recetaDao.marcarImagenBuscada(id)

    // ---------- Cambios sueltos ----------

    suspend fun marcarFavorita(id: Long, favorita: Boolean) = recetaDao.marcarFavorita(id, favorita)

    suspend fun fijarRacionesBase(id: Long, raciones: Int) = recetaDao.fijarRacionesBase(id, raciones)

    suspend fun borrarReceta(id: Long) = recetaDao.borrar(id)

    // ---------- Categorías ----------

    suspend fun crearCategoria(nombre: String): Long = bd.withWriteTransaction {
        categoriaDao.insertar(nuevaCategoria(nombre, categoriaDao.siguientePosicion()))
    }

    suspend fun renombrarCategoria(id: Long, nombre: String) =
        categoriaDao.renombrar(id, nombre.trim(), Normalizador.texto(nombre))

    /** Las recetas se conservan. Las que se queden sin ninguna categoría pasan a "Sin clasificar". */
    suspend fun borrarCategoria(id: Long) = categoriaDao.borrar(id)

    // ---------- Lista de la compra ----------

    /** Añade productos sumando los que sean compatibles con los que ya hay pendientes. */
    suspend fun anadirACompra(nuevas: List<LineaCompra>) = bd.withWriteTransaction {
        val cambios = SumadorCompra.combinar(compraDao.todas().map { it.aDominio() }, nuevas)
        compraDao.actualizar(cambios.actualizar.map { it.aEntidad() })
        compraDao.insertar(cambios.insertar.map { it.aEntidad() })
    }

    suspend fun marcarCompra(id: Long, marcada: Boolean) = compraDao.marcar(id, marcada)

    suspend fun borrarCompra(id: Long) = compraDao.borrar(id)

    suspend fun borrarCompradas() = compraDao.borrarMarcadas()

    suspend fun vaciarCompra() = compraDao.borrarTodas()

    // ---------- Copia de seguridad ----------

    /** Lee todo en una transacción para que la copia sea coherente aunque haya cambios a la vez. */
    suspend fun contenidoParaCopia(): ContenidoCopia = bd.withReadTransaction {
        ContenidoCopia(
            categorias = categoriaDao.todas().map { it.nombre },
            recetas = recetaDao.todas().map { it.aDominio() },
            compra = compraDao.todas().map { it.aDominio() },
        )
    }

    /**
     * Aplica una copia ya validada. Si algo falla, la base de datos queda como estaba.
     * @param miniaturas fichero de imagen ya guardado de cada receta, por uuid.
     */
    suspend fun importar(
        copia: ContenidoCopia,
        modo: ModoImportacion,
        miniaturas: Map<String, String>,
    ): ResultadoImportacion = bd.withWriteTransaction {
        if (modo == ModoImportacion.REEMPLAZAR) {
            recetaDao.borrarTodas()
            categoriaDao.borrarTodas()
            compraDao.borrarTodas()
        }
        // Las categorías se enlazan por nombre, porque sus id cambian de un móvil a otro.
        val idPorNombre = categoriaDao.todas().associate { it.nombreNormalizado to it.id }.toMutableMap()
        for (nombre in copia.categorias) {
            val clave = Normalizador.texto(nombre)
            if (clave !in idPorNombre) {
                idPorNombre[clave] = categoriaDao.insertar(nuevaCategoria(nombre, categoriaDao.siguientePosicion()))
            }
        }
        val existentes = recetaDao.uuids().toSet()
        val nuevas = copia.recetas.filter { it.uuid !in existentes }
        for (receta in nuevas) {
            val id = recetaDao.insertar(receta.copy(id = 0, miniatura = miniaturas[receta.uuid]).aEntidad())
            val categoriaIds = receta.categorias.mapNotNull { idPorNombre[Normalizador.texto(it.nombre)] }.distinct()
            recetaDao.insertarCategorias(categoriaIds.map { RecetaCategoriaEntidad(id, it) })
            recetaDao.insertarIngredientes(receta.ingredientes.mapIndexed { i, ingrediente -> ingrediente.aEntidad(id, i) })
        }
        // Al combinar no se toca la compra: importar dos veces la misma copia duplicaría las cantidades.
        if (modo == ModoImportacion.REEMPLAZAR) compraDao.insertar(copia.compra.map { it.copy(id = 0).aEntidad() })
        ResultadoImportacion(anadidas = nuevas.size, omitidas = copia.recetas.size - nuevas.size)
    }
}

/** Receta a la que le falta la imagen. */
data class EnlacePendiente(val id: Long, val enlace: String)

/** Datos mínimos para avisar de que un enlace ya está guardado. */
data class RecetaExistente(val id: Long, val titulo: String)
