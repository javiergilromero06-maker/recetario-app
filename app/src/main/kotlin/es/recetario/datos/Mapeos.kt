package es.recetario.datos

import es.recetario.dominio.AnalizadorEnlace
import es.recetario.dominio.Categoria
import es.recetario.dominio.Ingrediente
import es.recetario.dominio.LineaCompra
import es.recetario.dominio.Normalizador
import es.recetario.dominio.Plataforma
import es.recetario.dominio.Receta
import es.recetario.dominio.Unidad

// Traducción entre las tablas de Room y el modelo de dominio, que no conoce la base de datos.

fun RecetaCompleta.aDominio() = Receta(
    id = receta.id,
    uuid = receta.uuid,
    titulo = receta.titulo,
    enlace = receta.enlace,
    plataforma = Plataforma.desdeClave(receta.plataforma),
    fecha = receta.fecha,
    racionesBase = receta.racionesBase,
    notas = receta.notas,
    favorita = receta.favorita,
    // Room no garantiza el orden dentro de una relación, así que se ordena aquí.
    categorias = categorias.sortedBy { it.posicion }.map { it.aDominio() },
    ingredientes = ingredientes.sortedBy { it.posicion }.map { it.aDominio() },
    miniatura = receta.miniatura,
)

fun Receta.aEntidad() = RecetaEntidad(
    id = id,
    uuid = uuid,
    titulo = titulo.trim(),
    enlace = enlace,
    enlaceNormalizado = AnalizadorEnlace.normalizar(enlace),
    plataforma = plataforma.clave,
    fecha = fecha,
    racionesBase = racionesBase,
    notas = notas.trim(),
    favorita = favorita,
    miniatura = miniatura,
    imagenBuscada = miniatura != null,
)

fun CategoriaEntidad.aDominio() = Categoria(id, nombre)

fun nuevaCategoria(nombre: String, posicion: Int) =
    CategoriaEntidad(nombre = nombre.trim(), nombreNormalizado = Normalizador.texto(nombre), posicion = posicion)

private fun IngredienteEntidad.aDominio() =
    Ingrediente(nombre, cantidad, Unidad.desdeClave(unidad) ?: Unidad.UNIDAD)

fun Ingrediente.aEntidad(recetaId: Long, posicion: Int) = IngredienteEntidad(
    recetaId = recetaId,
    posicion = posicion,
    nombre = nombre.trim(),
    cantidad = cantidad,
    unidad = unidad.clave,
)

fun LineaCompraEntidad.aDominio() =
    LineaCompra(id, nombre, cantidad, Unidad.desdeClave(unidad) ?: Unidad.UNIDAD, marcada)

fun LineaCompra.aEntidad() = LineaCompraEntidad(id, nombre, cantidad, unidad.clave, marcada)
