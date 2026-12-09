package proyecto.backend.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;

import proyecto.backend.dto.SolicitudFotocopiaDTO;
import proyecto.backend.model.Pedido;
import proyecto.backend.repository.PedidoRepository;
import proyecto.backend.repository.ProductoRepository;
import tools.jackson.databind.json.JsonMapper;

/** Páginas, copias y precio de las fotocopias. No necesita base de datos. */
class PrecioFotocopiasTests {

    private final PedidoRepository pedidos = mock(PedidoRepository.class);
    private final ArchivoPedidoService archivos = mock(ArchivoPedidoService.class);
    private final JsonMapper json = JsonMapper.builder().build();
    private final PedidoService servicio = new PedidoService(pedidos, mock(ProductoRepository.class), archivos,
            new TarifaImpresion(), new PaginasDocumento(), json, mock(ApplicationEventPublisher.class),
            mock(CatalogoService.class));

    @BeforeEach
    void guardarDevuelveElPedido() {
        when(pedidos.save(any(Pedido.class))).thenAnswer(llamada -> llamada.getArgument(0));
    }

    @Test
    void sinSeleccionSeCobranTodasLasPaginasDelPdf() throws IOException {
        Pedido pedido = pedir("", 1, 1, pdf(10));
        assertEquals(10, detalle(pedido, "numeroPaginas"));
        assertEquals(1, detalle(pedido, "numeroCopias"));
        assertEquals(1.50, pedido.getMontoTotal()); // 10 hojas x 0,15
    }

    @Test
    void seCobranTodasLasCopias() throws IOException {
        Pedido pedido = pedir("", 3, 1, pdf(10));
        assertEquals(10, detalle(pedido, "numeroPaginas"));
        assertEquals(3, detalle(pedido, "numeroCopias"));
        assertEquals(3.00, pedido.getMontoTotal()); // 30 hojas x 0,10
    }

    @Test
    void conSeleccionTambienSeCobranLasCopias() throws IOException {
        Pedido pedido = pedir("1,3-5", 2, 1, pdf(10));
        assertEquals(4, detalle(pedido, "numeroPaginas"));
        assertEquals(1.20, pedido.getMontoTotal()); // 8 hojas x 0,15
    }

    @Test
    void elDescuentoPorCantidadCuentaLasCopias() throws IOException {
        assertEquals(10.00, pedir("", 100, 1, pdf(1)).getMontoTotal()); // 100 hojas x 0,10
    }

    @Test
    void variasDiapositivasPorHoja() throws IOException {
        Pedido pedido = pedir("", 1, 4, pdf(10));
        assertEquals(3, detalle(pedido, "hojasImpresion"));
        assertEquals(0.45, pedido.getMontoTotal());
    }

    @Test
    void elPrecioNoDependeDeLasPaginasQueDigaElCliente() throws IOException {
        // pedir() siempre declara 1 página: con archivo no se le hace caso.
        assertEquals(1.50, pedir("", 1, 1, pdf(10)).getMontoTotal());
    }

    @Test
    void unaImagenEsUnaPagina() {
        Pedido pedido = pedir("", 2, 1, new ArchivoAdjunto("foto.jpg", new byte[] {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, 0}));
        assertEquals(0.30, pedido.getMontoTotal());
    }

    @Test
    void sinArchivoSeUsanLasPaginasIndicadas() {
        assertEquals(0.15, pedir("", 1, 1, null).getMontoTotal());
    }

    @Test
    void paginaInexistenteDaErrorYNoGuardaElPedido() throws IOException {
        ArchivoAdjunto documento = pdf(2);
        Exception error = assertThrows(IllegalArgumentException.class, () -> pedir("3", 1, 1, documento));
        assertTrue(error.getMessage().contains("tiene 2 páginas"));
        verify(pedidos, never()).save(any());
    }

    @Test
    void documentoIlegibleOImagenConSeleccionDanError() {
        ArchivoAdjunto roto = new ArchivoAdjunto("roto.pdf", "hola".getBytes(StandardCharsets.UTF_8));
        ArchivoAdjunto imagen = new ArchivoAdjunto("foto.jpg", new byte[] {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, 0});
        ArchivoAdjunto falsa = new ArchivoAdjunto("foto.png", "hola".getBytes(StandardCharsets.UTF_8));
        assertThrows(IllegalArgumentException.class, () -> pedir("", 1, 1, falsa));
        assertThrows(IllegalArgumentException.class, () -> pedir("", 1, 1, roto));
        assertThrows(IllegalArgumentException.class, () -> pedir("1", 1, 1, imagen));
    }

    @Test
    void cantidadesAbsurdasDanError() {
        assertThrows(IllegalArgumentException.class, () -> pedir("", 1, Integer.MAX_VALUE, null));
        assertThrows(IllegalArgumentException.class, () -> servicio.solicitarFotocopias(3L, new SolicitudFotocopiaDTO(3L,
                "Color", "A4", "80g", "1", "ninguno", false, "", 1, 2_000_000_000, 1, null, "", ""), null));
        verify(pedidos, never()).save(any());
    }

    @Test
    void demasiadasCopiasDaError() {
        assertThrows(IllegalArgumentException.class, () -> pedir("", 10_001, 1, null));
    }

    private Pedido pedir(String seleccion, int copias, int diapositivas, ArchivoAdjunto archivo) {
        return servicio.solicitarFotocopias(3L, new SolicitudFotocopiaDTO(3L, "Blanco y negro", "A4", "80g", "1",
                "ninguno", false, seleccion, diapositivas, 1, copias, null, "", ""), archivo);
    }

    private int detalle(Pedido pedido, String campo) {
        return json.readTree(pedido.getDetallesPedido()).get(campo).asInt();
    }

    private static ArchivoAdjunto pdf(int paginas) throws IOException {
        try (PDDocument documento = new PDDocument(); ByteArrayOutputStream salida = new ByteArrayOutputStream()) {
            for (int i = 0; i < paginas; i++) {
                documento.addPage(new PDPage());
            }
            documento.save(salida);
            return new ArchivoAdjunto("documento.pdf", salida.toByteArray());
        }
    }
}
