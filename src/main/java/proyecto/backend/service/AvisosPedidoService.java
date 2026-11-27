package proyecto.backend.service;

import java.util.Locale;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.event.TransactionalEventListener;

import proyecto.backend.model.Pedido;
import proyecto.backend.model.Usuario;
import proyecto.backend.repository.UsuarioRepository;

/**
 * Correos sobre los pedidos: a la tienda cuando entra uno y al cliente cuando está listo.
 * Se envían cuando el cambio ya está guardado y en segundo plano: si falla el correo, el pedido sigue adelante.
 */
@Service
public class AvisosPedidoService {

    private static final Logger log = LoggerFactory.getLogger(AvisosPedidoService.class);

    /** Un cliente ha hecho un pedido. */
    public record PedidoNuevo(Pedido pedido) {
    }

    /** El pedido ya se puede recoger. */
    public record PedidoListo(Pedido pedido) {
    }

    private final UsuarioRepository usuarioRepository;
    private final JavaMailSender mailSender;
    private final String remitente;
    private final String correoTienda;

    public AvisosPedidoService(UsuarioRepository usuarioRepository, JavaMailSender mailSender,
            @Value("${app.mail.from}") String remitente, @Value("${app.mail.tienda}") String correoTienda) {
        this.usuarioRepository = usuarioRepository;
        this.mailSender = mailSender;
        this.remitente = remitente;
        this.correoTienda = correoTienda;
    }

    @Async
    @TransactionalEventListener
    public void avisarTienda(PedidoNuevo evento) {
        Pedido pedido = evento.pedido();
        String cliente = usuarioRepository.findById(pedido.getIdCliente())
                .map(usuario -> usuario.getNombre() + " (" + usuario.getEmail() + ")")
                .orElse("Cliente " + pedido.getIdCliente());
        enviar(correoTienda, "Pedido nuevo #" + pedido.getIdPedido(),
                "Ha entrado un pedido nuevo.\n\n" + resumen(pedido) + "\nCliente: " + cliente
                        + "\n\nPuedes verlo en el panel de administración.");
    }

    @Async
    @TransactionalEventListener
    public void avisarCliente(PedidoListo evento) {
        Pedido pedido = evento.pedido();
        Usuario cliente = usuarioRepository.findById(pedido.getIdCliente()).orElse(null);
        if (cliente == null) {
            return;
        }
        enviar(cliente.getEmail(), "Tu pedido #" + pedido.getIdPedido() + " está listo - Papelería Sambori",
                "Hola, " + cliente.getNombre() + ":\n\nTu pedido ya está listo para recoger en la tienda.\n\n"
                        + resumen(pedido) + "\n\nPapelería Sambori");
    }

    private static String resumen(Pedido pedido) {
        return "Pedido: #" + pedido.getIdPedido()
                + "\nTipo: " + pedido.getTipoPedido().toLowerCase(Locale.ROOT)
                + "\nTotal: " + String.format(Locale.forLanguageTag("es"), "%.2f", pedido.getMontoTotal()) + " €";
    }

    private void enviar(String destino, String asunto, String texto) {
        if (destino == null || !destino.contains("@")) {
            return; // la cuenta de administración puede no tener un correo de verdad
        }
        SimpleMailMessage mensaje = new SimpleMailMessage();
        mensaje.setFrom(remitente);
        mensaje.setTo(destino);
        mensaje.setSubject(asunto);
        mensaje.setText(texto);
        try {
            mailSender.send(mensaje);
        } catch (MailException exception) {
            log.warn("No se pudo enviar el aviso «{}»: {}", asunto, exception.getMessage());
        }
    }
}
