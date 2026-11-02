package proyecto.backend.config;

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

    @Bean
    public CommandLineRunner initData(
            UsuarioRepository usuarioRepository,
            ProductoRepository productoRepository,
            PedidoRepository pedidoRepository,
            PasswordEncoder passwordEncoder) {

        return args -> {
            boolean sinUsuarios = usuarioRepository.count() == 0;
            Usuario marivi = usuarioRepository.findByEmail("marivi")
                    .orElseGet(() -> new Usuario("marivi", "marivi", "marivi1969", "ADMIN"));
            marivi.setNombre("marivi");
            if (!marivi.getPassword().startsWith("$2")
                    || !passwordEncoder.matches("marivi1969", marivi.getPassword())) {
                marivi.setPassword(passwordEncoder.encode("marivi1969"));
            }
            marivi.setRol("ADMIN");
            usuarioRepository.save(marivi);

            if (sinUsuarios) {
                // Usuarios iniciales
                Usuario admin = new Usuario("Administrador", "admin@papeleriasambori.com", passwordEncoder.encode("admin123"), "ADMIN");
                Usuario cliente1 = new Usuario("Juan Pérez", "juan@correo.com", passwordEncoder.encode("cliente123"), "CLIENTE");
                Usuario cliente2 = new Usuario("María García", "maria@correo.com", passwordEncoder.encode("cliente123"), "CLIENTE");

                usuarioRepository.save(admin);
                usuarioRepository.save(cliente1);
                usuarioRepository.save(cliente2);

                // Productos iniciales (material escolar, papelería y libros según bocetos)
                Producto p1 = new Producto("Cuaderno A4 Cuadrícula", "Cuaderno 80 hojas espiral", 2.50, 45, "Papelería", null, null);
                Producto p2 = new Producto("Bolígrafo Azul 0.7mm", "Bolígrafo tinta gel punta fina", 1.20, 120, "Material Escolar", null, null);
                Producto p3 = new Producto("Paquete Folios A4 500 uds", "Papel multiuso 80g blanco", 4.90, 60, "Papelería", null, null);
                Producto p4 = new Producto("El principito", "Clásico de la literatura por Antoine de Saint-Exupéry", 9.95, 10, "Libros", "Antoine de Saint-Exupéry", "978-0156012195");
                Producto p5 = new Producto("Cien años de soledad", "Obra maestra de Gabriel García Márquez", 14.50, 5, "Libros", "Gabriel García Márquez", "978-0307474728");

                productoRepository.save(p1);
                productoRepository.save(p2);
                productoRepository.save(p3);
                productoRepository.save(p4);
                productoRepository.save(p5);

                // Pedidos de prueba
                Pedido pedido1 = new Pedido(
                        cliente1.getIdUsuario(),
                        "COMPRA",
                        "{\"tipo\":\"COMPRA\",\"items\":[{\"idProducto\":1,\"nombre\":\"Cuaderno A4\",\"cantidad\":2,\"precioUnitario\":2.50}]}",
                        5.00,
                        "LISTO",
                        LocalDateTime.now().minusDays(1)
                );

                Pedido pedido2 = new Pedido(
                        cliente1.getIdUsuario(),
                        "FOTOCOPIAS",
                        "{\"tipo\":\"FOTOCOPIAS\",\"tipoFotocopia\":\"Color\",\"numeroPaginas\":20,\"numeroCopias\":2,\"nombreArchivo\":\"apuntes.pdf\"}",
                        8.00,
                        "EN_PROCESO",
                        LocalDateTime.now().minusHours(4)
                );

                Pedido pedido3 = new Pedido(
                        cliente2.getIdUsuario(),
                        "LIBRO",
                        "{\"tipo\":\"LIBRO\",\"titulo\":\"Don Quijote de la Mancha\",\"autor\":\"Miguel de Cervantes\",\"isbn\":\"978-8424116286\"}",
                        16.00,
                        "PENDIENTE",
                        LocalDateTime.now().minusHours(1)
                );

                pedidoRepository.save(pedido1);
                pedidoRepository.save(pedido2);
                pedidoRepository.save(pedido3);
            }
        };
    }
}
