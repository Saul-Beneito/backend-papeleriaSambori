package proyecto.backend.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.isA;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.nio.charset.StandardCharsets;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.mail.MailSendException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;

import proyecto.backend.dto.SolicitudFotografiaDTO;
import proyecto.backend.model.Pedido;
import proyecto.backend.model.Usuario;
import proyecto.backend.repository.PedidoRepository;
import proyecto.backend.repository.ProductoRepository;
import proyecto.backend.repository.UsuarioRepository;
import tools.jackson.databind.json.JsonMapper;

/** Fotografías, cambios de estado y avisos por correo. No necesita base de datos ni correo. */
class PedidosTests {

    private final PedidoRepository pedidos = mock(PedidoRepository.class);
    private final ArchivoPedidoService archivos = mock(ArchivoPedidoService.class);
    private final ApplicationEventPublisher eventos = mock(ApplicationEventPublisher.class);
    private final PedidoService servicio = new PedidoService(pedidos, mock(ProductoRepository.class), archivos,
            new TarifaImpresion(), new PaginasDocumento(), JsonMapper.builder().build(), eventos,
            mock(CatalogoService.class));
    private final Pedido pedido = new Pedido(3L, "FOTOGRAFIAS", "{}", 1.5, "PENDIENTE", null);

    @BeforeEach
    void preparar() {
        pedido.setIdPedido(9L);
        when(pedidos.save(any(Pedido.class))).thenAnswer(llamada -> llamada.getArgument(0));
        when(pedidos.findById(9L)).thenReturn(Optional.of(pedido));
    }

    @Test
    void soloSeAceptanFotosDeVerdad() {
        assertTrue(imagen(0xFF, 0xD8, 0xFF, 0xE0).esImagen());
        assertTrue(imagen(0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A).esImagen());
        assertTrue(imagen('R', 'I', 'F', 'F', 1, 2, 3, 4, 'W', 'E', 'B', 'P').esImagen());
        assertFalse(imagen('R', 'I', 'F', 'F', 1, 2, 3, 4, 'W', 'A', 'V', 'E').esImagen());
        assertFalse(imagen(0xFF).esImagen());

        ArchivoAdjunto texto = new ArchivoAdjunto("f.jpg", "hola".getBytes(StandardCharsets.UTF_8));
        assertThrows(IllegalArgumentException.class, () -> pedirFoto(texto));
        verify(pedidos, never()).save(any());
    }

    @Test
    void hayUnMaximoDeCopiasDeFotos() {
        assertThrows(IllegalArgumentException.class, () -> servicio.solicitarFotografias(3L,
                new SolicitudFotografiaDTO(3L, "fotos", "10x15", "", 1001, "", ""), imagen(0xFF, 0xD8, 0xFF, 0xE0)));
        verify(pedidos, never()).save(any());
    }

    @Test
    void unPedidoNuevoAvisaALaTienda() {
        pedirFoto(imagen(0xFF, 0xD8, 0xFF, 0xE0));
        verify(eventos).publishEvent(isA(AvisosPedidoService.PedidoNuevo.class));
    }

    @Test
    void cancelarBorraElArchivoYNoAvisaDeQueEstaListo() {
        servicio.actualizarEstado(9L, "cancelado");
        verify(archivos).eliminar(9L);
        verify(eventos, never()).publishEvent(any(Object.class));
    }

    @Test
    void seAvisaUnaSolaVezDeQueEstaListo() {
        servicio.actualizarEstado(9L, "LISTO");
        servicio.actualizarEstado(9L, "LISTO");
        servicio.actualizarEstado(9L, "ENTREGADO");
        verify(eventos, times(1)).publishEvent(isA(AvisosPedidoService.PedidoListo.class));
    }

    @Test
    void elCorreoDelClienteLlevaSuPedido() {
        JavaMailSender correo = mock(JavaMailSender.class);
        avisos(correo, "ana@ejemplo.test").avisarCliente(new AvisosPedidoService.PedidoListo(pedido));

        ArgumentCaptor<SimpleMailMessage> mensaje = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(correo).send(mensaje.capture());
        assertEquals("ana@ejemplo.test", mensaje.getValue().getTo()[0]);
        assertTrue(mensaje.getValue().getText().contains("#9"));
        assertTrue(mensaje.getValue().getText().contains("1,50 €"));
    }

    @Test
    void siFallaElCorreoNoPasaNada() {
        JavaMailSender correo = mock(JavaMailSender.class);
        doThrow(new MailSendException("sin conexión")).when(correo).send(any(SimpleMailMessage.class));
        avisos(correo, "ana@ejemplo.test").avisarTienda(new AvisosPedidoService.PedidoNuevo(pedido));
    }

    @Test
    void aUnaCuentaSinCorreoDeVerdadNoSeLeEscribe() {
        JavaMailSender correo = mock(JavaMailSender.class);
        avisos(correo, "marivi").avisarCliente(new AvisosPedidoService.PedidoListo(pedido));
        verify(correo, never()).send(any(SimpleMailMessage.class));
    }

    private AvisosPedidoService avisos(JavaMailSender correo, String emailCliente) {
        UsuarioRepository usuarios = mock(UsuarioRepository.class);
        when(usuarios.findById(3L)).thenReturn(Optional.of(new Usuario(3L, "ana", emailCliente, "x", "CLIENTE")));
        return new AvisosPedidoService(usuarios, correo, "tienda@ejemplo.test", "tienda@ejemplo.test");
    }

    private Pedido pedirFoto(ArchivoAdjunto archivo) {
        return servicio.solicitarFotografias(3L, new SolicitudFotografiaDTO(3L, "fotos", "10x15", "", 1, "", ""), archivo);
    }

    private static ArchivoAdjunto imagen(int... bytes) {
        byte[] contenido = new byte[bytes.length];
        for (int i = 0; i < bytes.length; i++) {
            contenido[i] = (byte) bytes[i];
        }
        return new ArchivoAdjunto("foto.jpg", contenido);
    }
}
