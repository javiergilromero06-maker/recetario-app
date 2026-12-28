package es.recetario.dominio

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class RacionesTest {
    private fun texto(cantidad: Double?, unidad: Unidad, deseadas: Int, base: Int? = 4): String =
        Ingrediente("x", cantidad, unidad).let {
            FormatoCantidad.cantidad(EscaladorRaciones.mostrada(it, deseadas, base), it.unidad)
        }

    @Test fun `criterio - 200 g para 4 son 300 g para 6`() = assertEquals("300 g", texto(200.0, Unidad.GRAMO, 6))

    @Test fun `los huevos se redondean a unidades enteras`() = assertEquals("5 uds", texto(3.0, Unidad.UNIDAD, 6))

    @Test fun `los gramos no muestran decimales`() = assertEquals("116 g", texto(155.0, Unidad.GRAMO, 3))

    @Test fun `kilogramos y cucharadas usan su propio paso`() {
        assertEquals("0,38 kg", texto(0.25, Unidad.KILOGRAMO, 6))
        assertEquals("1 ½ cucharadas", texto(1.0, Unidad.CUCHARADA, 6))
        assertEquals("¾ taza", texto(0.5, Unidad.TAZA, 6))
    }

    @Test fun `al gusto, pizca y sin cantidad no se escalan`() {
        assertEquals("al gusto", texto(null, Unidad.AL_GUSTO, 8))
        assertEquals("1 pizca", texto(1.0, Unidad.PIZCA, 8))
        assertEquals("", texto(null, Unidad.UNIDAD, 8))
    }

    @Test fun `nunca se redondea a cero`() = assertEquals("1 ud", texto(1.0, Unidad.UNIDAD, 1))

    @Test fun `con las raciones originales no se redondea`() = assertEquals("½ ud", texto(0.5, Unidad.UNIDAD, 4))

    @Test fun `sin raciones base se muestra la cantidad original`() =
        assertEquals("200 g", texto(200.0, Unidad.GRAMO, 6, base = null))

    @Test fun `ajustar no modifica la receta`() {
        val original = Ingrediente("arroz", 200.0, Unidad.GRAMO)
        EscaladorRaciones.mostrada(original, 6, 4)
        assertEquals(200.0, original.cantidad)
    }
}

class LectorCantidadTest {
    private fun valor(texto: String) = (LectorCantidad.leer(texto) as? Lectura.Valida)?.valor

    @Test fun `acepta decimales, miles y fracciones`() {
        assertEquals(1.5, valor("1,5"))
        assertEquals(1.5, valor(" 1.5 "))
        assertEquals(1000.0, valor("1.000"))
        assertEquals(0.5, valor("1/2"))
        assertEquals(1.5, valor("1 1/2"))
        assertEquals(1.5, valor("1½"))
        assertEquals(0.75, valor("¾"))
    }

    @Test fun `distingue vacio de no valido`() {
        assertEquals(Lectura.Vacia, LectorCantidad.leer("  "))
        listOf("abc", "0", "-2", "1/0", "1,2,3", "2 kg").forEach { assertEquals(Lectura.Invalida, LectorCantidad.leer(it), it) }
    }

    @Test fun `lo que se muestra en el editor se vuelve a leer igual`() =
        listOf(0.5, 1.25, 200.0, 1500.0, 0.333).forEach { assertEquals(it, valor(FormatoCantidad.editable(it))) }
}

class CompraTest {
    private fun mostrar(cambios: CambiosCompra) =
        (cambios.actualizar + cambios.insertar).map { "${FormatoCantidad.compra(it)} ${it.nombre}".trim() }

    @Test fun `criterio - 500 g mas 1 kg de harina son 1,5 kg`() {
        val existente = SumadorCompra.linea("Harina", 500.0, Unidad.GRAMO).copy(id = 7)
        val cambios = SumadorCompra.combinar(listOf(existente), listOf(SumadorCompra.linea("harina", 1.0, Unidad.KILOGRAMO)))
        assertEquals(listOf("1,5 kg Harina"), mostrar(cambios))
        assertEquals(7, cambios.actualizar.single().id)
        assertTrue(cambios.insertar.isEmpty())
    }

    @Test fun `mililitros y litros se suman`() {
        val lineas = listOf(SumadorCompra.linea("Leche", 250.0, Unidad.MILILITRO), SumadorCompra.linea("leche", 1.0, Unidad.LITRO))
        assertEquals(listOf("1,25 l Leche"), mostrar(SumadorCompra.combinar(emptyList(), lineas)))
    }

    @Test fun `unidades incompatibles quedan en lineas separadas`() {
        val lineas = listOf(
            SumadorCompra.linea("Harina", 200.0, Unidad.GRAMO),
            SumadorCompra.linea("Harina", 200.0, Unidad.MILILITRO),
            SumadorCompra.linea("Harina", 2.0, Unidad.CUCHARADA),
            SumadorCompra.linea("Harina", null, Unidad.AL_GUSTO),
        )
        assertEquals(4, SumadorCompra.combinar(emptyList(), lineas).insertar.size)
    }

    @Test fun `los redondeos no se acumulan`() {
        val receta = Receta(
            1, "u", "Tortilla", "https://a.es", Plataforma.WEB, 0, racionesBase = 4,
            ingredientes = listOf(Ingrediente("Huevos", 1.0, Unidad.UNIDAD)),
        )
        val primera = SumadorCompra.desdeReceta(receta, 6) // 1,5 huevos exactos
        val segunda = SumadorCompra.desdeReceta(receta, 6)
        assertEquals(listOf("3 uds Huevos"), mostrar(SumadorCompra.combinar(emptyList(), primera + segunda)))
    }

    @Test fun `singular y plural son el mismo producto`() {
        listOf("huevo" to "Huevos", "limón" to "limones", "tomate" to "tomates", "nuez" to "nueces", "vinagre" to "Vinagres")
            .forEach { (a, b) -> assertEquals(Normalizador.claveProducto(a), Normalizador.claveProducto(b)) }
        assertNotEquals(Normalizador.claveProducto("harina"), Normalizador.claveProducto("harina de trigo"))
    }

    @Test fun `un producto ya comprado no se modifica`() {
        val comprado = SumadorCompra.linea("Pan", 1.0, Unidad.UNIDAD).copy(id = 3, marcada = true)
        val cambios = SumadorCompra.combinar(listOf(comprado), listOf(SumadorCompra.linea("Pan", 1.0, Unidad.UNIDAD)))
        assertTrue(cambios.actualizar.isEmpty())
        assertEquals(1, cambios.insertar.size)
    }
}

class FiltroTest {
    private val cenas = Categoria(1, "Cenas")
    private val postres = Categoria(2, "Postres")
    private fun receta(id: Long, titulo: String, plataforma: Plataforma, vararg categorias: Categoria, favorita: Boolean = false, ingrediente: String? = null) =
        Receta(id, "u$id", titulo, "https://a.es/$id", plataforma, id, favorita = favorita, categorias = categorias.toList(),
            ingredientes = listOfNotNull(ingrediente?.let { Ingrediente(it) }))

    private val recetas = listOf(
        receta(1, "Flan", Plataforma.INSTAGRAM, postres),
        receta(2, "Arroz con leche", Plataforma.YOUTUBE, postres, favorita = true),
        receta(3, "Sopa", Plataforma.INSTAGRAM, cenas, ingrediente = "Limón"),
        receta(4, "Tortitas", Plataforma.TIKTOK, cenas, postres),
        receta(5, "Pan", Plataforma.INSTAGRAM),
    )
    private fun ids(filtro: Filtro) = FiltroRecetas.aplicar(recetas, filtro).map { it.id }

    @Test fun `criterio - Postres e Instagram`() =
        assertEquals(listOf(1L), ids(Filtro(categorias = setOf(2), plataformas = setOf(Plataforma.INSTAGRAM))))

    @Test fun `criterio - Postres o Cenas`() = assertEquals(listOf(1L, 2L, 3L, 4L), ids(Filtro(categorias = setOf(1, 2))))

    @Test fun `sin filtros aparecen todas`() = assertEquals(5, ids(Filtro()).size)

    @Test fun `sin clasificar se combina con otras categorias`() {
        assertEquals(listOf(5L), ids(Filtro(sinClasificar = true)))
        assertEquals(listOf(3L, 4L, 5L), ids(Filtro(sinClasificar = true, categorias = setOf(1))))
    }

    @Test fun `la busqueda ignora tildes y mira ingredientes`() {
        assertEquals(listOf(3L), ids(Filtro(texto = "LIMON")))
        assertEquals(listOf(2L), ids(Filtro(texto = "arroz leche")))
        assertEquals(emptyList(), ids(Filtro(texto = "limon", categorias = setOf(2))))
    }

    @Test fun `favoritas se combina con categoria`() =
        assertEquals(listOf(2L), ids(Filtro(categorias = setOf(2), soloFavoritas = true)))

    @Test fun `contadores de los chips`() =
        assertEquals(Contadores(5, mapOf(2L to 3, 1L to 2), 1), FiltroRecetas.contar(recetas))
}

class EnlaceTest {
    private fun mismos(vararg enlaces: String) = assertEquals(1, enlaces.map(AnalizadorEnlace::normalizar).toSet().size, enlaces.map(AnalizadorEnlace::normalizar).toString())

    @Test fun `extrae el enlace de un texto compartido`() {
        assertEquals("https://vm.tiktok.com/ZM1/", AnalizadorEnlace.extraer("Mira esto: https://vm.tiktok.com/ZM1/ ¡qué rico!"))
        assertEquals("https://a.es/receta", AnalizadorEnlace.extraer("(https://a.es/receta)."))
        assertEquals("https://www.instagram.com/reel/abc", AnalizadorEnlace.extraer("www.instagram.com/reel/abc"))
        assertNull(AnalizadorEnlace.extraer("sin enlace"))
        assertNull(AnalizadorEnlace.extraer(null))
        assertNull(AnalizadorEnlace.extraer("javascript:alert(1)"))
    }

    @Test fun `detecta la plataforma`() {
        assertEquals(Plataforma.INSTAGRAM, AnalizadorEnlace.plataforma("https://www.instagram.com/reel/abc/?igsh=1"))
        assertEquals(Plataforma.FACEBOOK, AnalizadorEnlace.plataforma("https://fb.watch/xyz/"))
        assertEquals(Plataforma.TIKTOK, AnalizadorEnlace.plataforma("https://vm.tiktok.com/ZM1/"))
        assertEquals(Plataforma.YOUTUBE, AnalizadorEnlace.plataforma("https://youtu.be/abc?si=1"))
        assertEquals(Plataforma.WEB, AnalizadorEnlace.plataforma("https://noinstagram.com/x"))
        assertEquals(Plataforma.WEB, AnalizadorEnlace.plataforma("https://instagram.com@ejemplo.com/x"))
    }

    @Test fun `reconoce el mismo contenido con enlaces distintos`() {
        mismos("https://www.instagram.com/reel/AbC/?igsh=xx", "http://instagram.com/p/AbC", "https://www.instagram.com/chef/reel/AbC/")
        mismos("https://youtu.be/ID1?si=zz", "https://www.youtube.com/watch?v=ID1&t=30s", "https://m.youtube.com/shorts/ID1")
        mismos("https://www.tiktok.com/@chef/video/123?_t=a&_r=1", "https://m.tiktok.com/@chef/video/123")
        mismos("https://www.facebook.com/watch/?v=99&mibextid=a", "https://m.facebook.com/watch?v=99")
        mismos("https://web.es/r?b=2&a=1&utm_source=ig", "https://www.web.es/r/?a=1&b=2#ingredientes")
    }

    @Test fun `no confunde contenidos distintos`() {
        assertNotEquals(AnalizadorEnlace.normalizar("https://instagram.com/p/AbC"), AnalizadorEnlace.normalizar("https://instagram.com/p/abc"))
        assertNotEquals(AnalizadorEnlace.normalizar("https://web.es/?p=1"), AnalizadorEnlace.normalizar("https://web.es/?p=2"))
    }
}

class ValidadorTest {
    private val existentes = listOf(Categoria(1, "Cenas"), Categoria(2, "Postres"))

    @Test fun `categorias repetidas, vacias y reservadas`() {
        assertNull(Validador.categoria("Aperitivos", existentes))
        assertNull(Validador.categoria("CENAS", existentes, idPropio = 1))
        listOf("cénas", " ", "sin clasificar", "TODAS").forEach { assertTrue(Validador.categoria(it, existentes) != null, it) }
    }
}

class CopiaTest {
    private val contenido = ContenidoCopia(
        categorias = listOf("Cenas", "Vacía"),
        recetas = listOf(
            Receta(0, "abc", "Crème «brûlée» 🍮", "https://a.es/1", Plataforma.INSTAGRAM, 1_766_700_000_000, 4, "línea 1\nlínea 2", true,
                listOf(Categoria(0, "Cenas")), listOf(Ingrediente("Azúcar", 0.5, Unidad.KILOGRAMO), Ingrediente("Sal", null, Unidad.AL_GUSTO))),
            Receta(0, "def", "Solo enlace", "https://a.es/2", Plataforma.WEB, 5),
        ),
        compra = listOf(SumadorCompra.linea("Harina", 1.5, Unidad.KILOGRAMO), SumadorCompra.linea("Pan", null, Unidad.UNIDAD).copy(marcada = true)),
    )

    @Test fun `exportar e importar conserva todos los datos`() =
        assertEquals(contenido, CopiaSeguridad.leer(CopiaSeguridad.escribir(contenido, 0)))

    @Test fun `las imagenes viajan en la copia`() {
        val conImagen = contenido.copy(imagenes = mapOf("abc" to "/9j/4AAQ"))
        assertEquals(conImagen, CopiaSeguridad.leer(CopiaSeguridad.escribir(conImagen, 0)))
    }

    @Test fun `rechaza ficheros no validos`() {
        val bueno = CopiaSeguridad.escribir(contenido, 0)
        listOf(
            "", "hola", "{}", "[]", bueno.dropLast(20),
            bueno.replace("\"recetario\"", "\"otra\""),
            bueno.replace("\"version\": 1", "\"version\": 2"),
            bueno.replace("https://a.es/2", "nada"),
            bueno.replace("\"cantidad\": 0.5", "\"cantidad\": -1"),
            bueno.replace("\"raciones_base\": 4", "\"raciones_base\": 0"),
            bueno.replace("\"unidad\": \"kg\"", "\"unidad\": \"arroba\""),
        ).forEach { malo ->
            assertFalse(malo == bueno)
            assertFailsWith<CopiaInvalidaException> { CopiaSeguridad.leer(malo) }
        }
    }

    @Test fun `ignora campos desconocidos y el BOM`() {
        val copia = "\uFEFF" + CopiaSeguridad.escribir(contenido, 0).replaceFirst("{", "{ \"nuevo\": 1,")
        assertEquals(2, CopiaSeguridad.leer(copia).recetas.size)
    }
}

class VistaPreviaTest {
    @Test fun `YouTube tiene direccion fija`() {
        assertEquals("https://i.ytimg.com/vi/ID1/oardefault.jpg", VistaPrevia.directas("https://m.youtube.com/shorts/ID1?si=x").first())
        assertEquals(3, VistaPrevia.directas("https://youtu.be/ID1").size)
        assertEquals(emptyList(), VistaPrevia.directas("https://www.instagram.com/reel/A/"))
        assertEquals(emptyList(), VistaPrevia.directas("https://www.youtube.com/@canal"))
    }

    @Test fun `lee la imagen en cualquier orden de atributos`() {
        val pagina = "https://web.es/receta"
        assertEquals("https://cdn.es/a.jpg?x=1&y=2", VistaPrevia.imagen("""<head><meta property="og:image" content="https://cdn.es/a.jpg?x=1&amp;y=2" /></head>""", pagina))
        assertEquals("https://cdn.es/b.jpg", VistaPrevia.imagen("<META content='http://cdn.es/b.jpg' name='twitter:image'>", pagina))
        assertEquals("https://web.es/img/c.jpg", VistaPrevia.imagen("""<meta property="og:image" content="/img/c.jpg">""", pagina))
        assertEquals("https://cdn.es/d.jpg", VistaPrevia.imagen("""<meta property="og:image" content="//cdn.es/d.jpg">""", pagina))
        assertEquals("https://cdn.es/e.jpg?a=1", VistaPrevia.imagen("""<meta property="og:image" content="https://cdn.es/e.jpg&#x3F;a&#61;1">""", pagina))
    }

    @Test fun `prefiere og a twitter y descarta lo que no sirve`() {
        val html = """<meta name="twitter:image" content="https://a.es/t.jpg"><meta property="og:image" content="https://a.es/o.jpg">"""
        assertEquals("https://a.es/o.jpg", VistaPrevia.imagen(html, "https://a.es"))
        assertNull(VistaPrevia.imagen("""<meta property="og:title" content="Hola"><meta property="og:image" content="">""", "https://a.es"))
        assertNull(VistaPrevia.imagen("""<meta property="og:image" content="data:image/png;base64,AAAA">""", "https://a.es"))
    }
}
