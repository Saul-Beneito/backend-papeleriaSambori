package proyecto.backend.service;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;

import proyecto.backend.config.ImportadorCatalogo;
import proyecto.backend.dto.SolicitudLibroDTO;
import proyecto.backend.model.LibroCatalogo;
import proyecto.backend.model.Pedido;
import proyecto.backend.repository.PedidoRepository;
import proyecto.backend.repository.ProductoRepository;
import tools.jackson.databind.json.JsonMapper;

/** Lectura del CSV del scraper, ISBN, idioma y encargos del catálogo. No necesita base de datos. */
class CatalogoTests {

    @Test
    void elIsbnSeReconoceConGuionesYEnFormatoAntiguo() {
        assertEquals("9788420412146", CatalogoService.isbn("978-84-204-1214-6"));
        assertEquals("9788420412146", CatalogoService.isbn("84-204-1214-1"));
        assertEquals("9780306406157", CatalogoService.isbn("0-306-40615-2"));
        assertNull(CatalogoService.isbn("el quijote"));
        assertNull(CatalogoService.isbn(null));
    }

    @Test
    void laBusquedaIgnoraLasPalabrasCortasYLosSignos() {
        assertEquals(List.of("cien", "años", "soledad"), CatalogoService.palabras("  cien años de   soledad "));
        assertEquals(List.of(), CatalogoService.palabras("%%% ___ ... ¿¿¿ a.b.c"));
        assertEquals(List.of("¡hola!", "1984"), CatalogoService.palabras("¡hola! 1984"));
    }

    @Test
    void elIdiomaSaleDelIsbn() {
        assertEquals("es", CatalogoService.idioma("9788420412146"));
        assertEquals("en", CatalogoService.idioma("9781664125070"));
        assertEquals("en", CatalogoService.idioma("9798893957457"));
        assertEquals("fr", CatalogoService.idioma("9782070360024"));
        assertEquals("otro", CatalogoService.idioma("9789871234567"));
    }

    @Test
    void seLeenLasLineasDelScraper() {
        assertArrayEquals(new Object[] {"9788420412146", "Don Quijote; edición escolar", 12.5, "es", "https://img/x.jpg", null,
                "don quijote; edicion escolar", null, null, null, null},
                ImportadorCatalogo.fila("\"Don Quijote; edición escolar\";9788420412146;12.5;https://img/x.jpg;"));
        assertEquals(List.of("Dijo \"hola\"", "1"), ImportadorCatalogo.campos("\"Dijo \"\"hola\"\"\";1"));
    }

    @Test
    void alOrdenarNoCuentanLosSignosNiLasTildes() {
        assertEquals("angel de la guarda", ImportadorCatalogo.tituloParaOrdenar("¡Ángel de la Guarda"));
        assertEquals("pero es logico ! mini arco", ImportadorCatalogo.tituloParaOrdenar("! PERO ES LOGICO ! MINI ARCO"));
    }

    @Test
    void seLeeLaFichaQueGuardaElScraper() {
        Object[] fila = ImportadorCatalogo.fila("!!! EL PROCEDIMIENTO;9788416993581;10;https://a;https://b;"
                + "HERNÁNDEZ GARRIDO, RAÚL;EDICIONES INVASORAS;TEATRO CONTEMPORANEO;2019");
        assertEquals("Raúl Hernández Garrido", fila[7]);
        assertEquals("Ediciones Invasoras", fila[8]);
        assertEquals("Teatro Contemporaneo", fila[9]);
        assertEquals(2019, fila[10]);
        assertEquals("Jose Martinez Romero", ImportadorCatalogo.autores("Martinez Romero, Jose"));
        assertEquals("Ana Gil, Eva Sanz y otros", ImportadorCatalogo.autores("GIL, ANA; SANZ, EVA; RUIZ, LUIS"));
        assertNull(ImportadorCatalogo.autores(""));
        assertEquals("GEU", ImportadorCatalogo.texto("GEU", 150));
        assertNull(ImportadorCatalogo.fila("Libro;9781483602271;10;;;;;;")[7]);
    }

    @Test
    void seRecuperanLosSignosDeApertura() {
        assertEquals("¡NO QUIERO!", ImportadorCatalogo.fila("!NO QUIERO!;9788414022375;14.2;;")[1]);
        assertEquals("¿Quién es?", ImportadorCatalogo.fila("?Quién es?;9788414022375;14.2;;")[1]);
        assertEquals("!!! EL PROCEDIMIENTO", ImportadorCatalogo.fila("!!! EL PROCEDIMIENTO;9788414022375;14.2;;")[1]);
        assertEquals("!", ImportadorCatalogo.fila("Hola!;9788414022375;14.2;;")[1].toString().substring(4));
    }

    @Test
    void seDescartanLasLineasIlegiblesOIncompletas() {
        assertNull(ImportadorCatalogo.fila(";9781664125070;14.54;https://a;https://b"));
        assertNull(ImportadorCatalogo.fila("! ???? ?????? (THE GODS);9781956687125;21.88;https://a;https://b"));
        assertNull(ImportadorCatalogo.fila("!;9781483602271;14.15;https://a;https://b"));
        assertNull(ImportadorCatalogo.fila("Libro;123;14.15;https://a;https://b"));
        assertNull(ImportadorCatalogo.fila("Libro;9781483602271;gratis;https://a;https://b"));
        assertNull(ImportadorCatalogo.fila("Libro;9781483602271;14.15"));
    }

    @Test
    void unEncargoDelCatalogoLlevaSuTituloYPrecio() {
        PedidoRepository pedidos = mock(PedidoRepository.class);
        when(pedidos.save(any(Pedido.class))).thenAnswer(llamada -> llamada.getArgument(0));
        CatalogoService catalogo = mock(CatalogoService.class);
        when(catalogo.porIsbn("978-84-204-1214-6")).thenReturn(Optional.of(
                new LibroCatalogo("9788420412146", "Don Quijote", 12.5, "es", null, null)));
        PedidoService servicio = new PedidoService(pedidos, mock(ProductoRepository.class), mock(ArchivoPedidoService.class),
                new TarifaImpresion(), new PaginasDocumento(), JsonMapper.builder().build(),
                mock(ApplicationEventPublisher.class), catalogo);

        Pedido pedido = servicio.pedirLibro(3L, new SolicitudLibroDTO(3L, null, "otro título", null, "978-84-204-1214-6", null));
        assertEquals(12.5, pedido.getMontoTotal());
        assertEquals(true, pedido.getDetallesPedido().contains("Don Quijote"));
        assertEquals(true, pedido.getDetallesPedido().contains("9788420412146"));
    }
}
