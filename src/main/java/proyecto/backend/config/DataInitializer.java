package proyecto.backend.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import proyecto.backend.model.Pedido;
import proyecto.backend.model.Producto;
import proyecto.backend.model.Usuario;
import proyecto.backend.repository.PedidoRepository;
import proyecto.backend.repository.ProductoRepository;
import proyecto.backend.repository.UsuarioRepository;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.LocalDateTime;

@Configuration
public class DataInitializer {

    private static final Logger log = LoggerFactory.getLogger(DataInitializer.class);

    @Bean
    public CommandLineRunner initData(
            UsuarioRepository usuarioRepository,
            ProductoRepository productoRepository,
            PedidoRepository pedidoRepository,
            PasswordEncoder passwordEncoder,
            @Value("${app.admin.nombre:marivi}") String adminNombre,
            @Value("${app.admin.password:}") String adminPassword,
            @Value("${app.demo-data:false}") boolean datosDemo) {

        return args -> {
            crearAdministracionSiFalta(usuarioRepository, passwordEncoder, adminNombre, adminPassword);
            if (datosDemo && usuarioRepository.count() <= 1 && productoRepository.count() == 0) {
                cargarDatosDemo(usuarioRepository, productoRepository, pedidoRepository, passwordEncoder);
            }
        };
    }

    /**
     * Crea la cuenta de administración solo si todavía no existe ninguna.
     * Nunca toca una cuenta existente: así su contraseña se puede cambiar desde la web
     * y no vuelve a un valor conocido en cada arranque.
     */
    private void crearAdministracionSiFalta(UsuarioRepository usuarioRepository, PasswordEncoder passwordEncoder,
            String adminNombre, String adminPassword) {
        boolean hayAdministracion = usuarioRepository.findAll().stream()
                .anyMatch(usuario -> "ADMIN".equalsIgnoreCase(usuario.getRol()));
        if (hayAdministracion) {
            return;
        }
        if (adminPassword == null || adminPassword.isBlank()) {
            log.warn("No hay ninguna cuenta de administración. Define la variable ADMIN_PASSWORD y reinicia para crear '{}'.", adminNombre);
            return;
        }
        Usuario admin = new Usuario(adminNombre, adminNombre, passwordEncoder.encode(adminPassword), "ADMIN");
        admin.setEmailVerificado(true);
        usuarioRepository.save(admin);
        log.info("Cuenta de administración '{}' creada.", adminNombre);
    }

    /** Datos de ejemplo para desarrollo (DEMO_DATA=true). No crea cuentas de administración. */
    private void cargarDatosDemo(UsuarioRepository usuarioRepository, ProductoRepository productoRepository,
            PedidoRepository pedidoRepository, PasswordEncoder passwordEncoder) {
        Usuario cliente1 = new Usuario("Juan Pérez", "juan@correo.com", passwordEncoder.encode("cliente123"), "CLIENTE");
        Usuario cliente2 = new Usuario("María García", "maria@correo.com", passwordEncoder.encode("cliente123"), "CLIENTE");
        usuarioRepository.save(cliente1);
        usuarioRepository.save(cliente2);

        productoRepository.save(new Producto("Cuaderno A4 Cuadrícula", "Cuaderno 80 hojas espiral", 2.50, 45, "Papelería", null, null));
        productoRepository.save(new Producto("Bolígrafo Azul 0.7mm", "Bolígrafo tinta gel punta fina", 1.20, 120, "Material Escolar", null, null));
        productoRepository.save(new Producto("Paquete Folios A4 500 uds", "Papel multiuso 80g blanco", 4.90, 60, "Papelería", null, null));
        productoRepository.save(new Producto("El principito", "Clásico de la literatura por Antoine de Saint-Exupéry", 9.95, 10, "Libros", "Antoine de Saint-Exupéry", "978-0156012195"));
        productoRepository.save(new Producto("Cien años de soledad", "Obra maestra de Gabriel García Márquez", 14.50, 5, "Libros", "Gabriel García Márquez", "978-0307474728"));

        pedidoRepository.save(new Pedido(
                cliente1.getIdUsuario(),
                "COMPRA",
                "{\"tipo\":\"COMPRA\",\"items\":[{\"idProducto\":1,\"nombre\":\"Cuaderno A4\",\"cantidad\":2,\"precioUnitario\":2.50}]}",
                5.00,
                "LISTO",
                LocalDateTime.now().minusDays(1)));
        pedidoRepository.save(new Pedido(
                cliente1.getIdUsuario(),
                "FOTOCOPIAS",
                "{\"tipo\":\"FOTOCOPIAS\",\"tipoFotocopia\":\"Color\",\"numeroPaginas\":20,\"numeroCopias\":2,\"nombreArchivo\":\"apuntes.pdf\"}",
                8.00,
                "EN_PROCESO",
                LocalDateTime.now().minusHours(4)));
        pedidoRepository.save(new Pedido(
                cliente2.getIdUsuario(),
                "LIBRO",
                "{\"tipo\":\"LIBRO\",\"titulo\":\"Don Quijote de la Mancha\",\"autor\":\"Miguel de Cervantes\",\"isbn\":\"978-8424116286\"}",
                16.00,
                "PENDIENTE",
                LocalDateTime.now().minusHours(1)));
    }
}
