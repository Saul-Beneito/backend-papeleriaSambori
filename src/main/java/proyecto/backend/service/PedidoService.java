package proyecto.backend.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import proyecto.backend.dto.ActualizarEstadoDTO;
import proyecto.backend.dto.ItemCompraDTO;
import proyecto.backend.dto.SolicitudCompraDTO;
import proyecto.backend.dto.SolicitudFotocopiaDTO;
import proyecto.backend.dto.SolicitudFotografiaDTO;
import proyecto.backend.dto.SolicitudLibroDTO;
import proyecto.backend.model.Pedido;
import proyecto.backend.repository.PedidoRepository;

import java.io.IOException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

@Service
public class PedidoService {

    private final PedidoRepository pedidoRepository;

    public PedidoService(PedidoRepository pedidoRepository) {
        this.pedidoRepository = pedidoRepository;
    }

    @Transactional(readOnly = true)
    public List<Pedido> listarPedidos(String estado, String tipoPedido) {
        if (estado != null && !estado.isBlank()) {
            return pedidoRepository.findByEstado(estado.toUpperCase());
        }
        if (tipoPedido != null && !tipoPedido.isBlank()) {
            return pedidoRepository.findByTipoPedido(tipoPedido.toUpperCase());
        }
        return pedidoRepository.findAllByOrderByFechaDesc();
    }

    @Transactional(readOnly = true)
    public Optional<Pedido> obtenerPorId(Long id) {
        return pedidoRepository.findById(id);
    }

    @Transactional(readOnly = true)
    public List<Pedido> listarPorCliente(Long idCliente) {
        return pedidoRepository.findByIdClienteOrderByFechaDesc(idCliente);
    }

    @Transactional
    public Pedido crearPedido(Pedido pedido) {
        if (pedido.getFecha() == null) {
            pedido.setFecha(LocalDateTime.now());
        }
        if (pedido.getEstado() == null || pedido.getEstado().isBlank()) {
            pedido.setEstado("PENDIENTE");
        }
        if (pedido.getMontoTotal() == null) {
            pedido.setMontoTotal(0.0);
        }
        Pedido guardado = pedidoRepository.save(pedido);
        if (guardado.getArchivoContenido() != null && guardado.getArchivoContenido().length > 0) {
            guardarArchivoEnDisco(guardado, "archivo", guardado.getArchivoContenido());
        }
        return guardado;
    }

    @Transactional
    public Pedido crearPedidoCompra(SolicitudCompraDTO solicitud) {
        double total = 0.0;
        StringBuilder detalles = new StringBuilder("{\"tipo\":\"COMPRA\",\"items\":[");
        for (int i = 0; i < solicitud.getItems().size(); i++) {
            ItemCompraDTO item = solicitud.getItems().get(i);
            double precio = item.getPrecioUnitario() != null ? item.getPrecioUnitario() : 0.0;
            int cantidad = item.getCantidad() != null ? item.getCantidad() : 1;
            double subtotal = precio * cantidad;
            total += subtotal;

            detalles.append(String.format(Locale.US, "{\"idProducto\":%d,\"nombre\":\"%s\",\"cantidad\":%d,\"precioUnitario\":%.2f}",
                    item.getIdProducto(), item.getNombre(), cantidad, precio));

            if (i < solicitud.getItems().size() - 1) {
                detalles.append(",");
            }
        }
        detalles.append(String.format("],\"notas\":\"%s\"}", solicitud.getNotas() != null ? solicitud.getNotas() : ""));

        Pedido pedido = new Pedido();
        pedido.setIdCliente(solicitud.getIdCliente());
        pedido.setTipoPedido("COMPRA");
        pedido.setDetallesPedido(detalles.toString());
        pedido.setMontoTotal(Math.round(total * 100.0) / 100.0);
        pedido.setEstado("PENDIENTE");
        pedido.setFecha(LocalDateTime.now());

        return pedidoRepository.save(pedido);
    }

    @Transactional
    public Pedido solicitarFotocopias(SolicitudFotocopiaDTO solicitud) {
        int paginas = solicitud.getNumeroPaginas() != null && solicitud.getNumeroPaginas() > 0 ? solicitud.getNumeroPaginas() : 1;
        int copias = solicitud.getNumeroCopias() != null && solicitud.getNumeroCopias() > 0 ? solicitud.getNumeroCopias() : 1;

        double precioPorPagina = 0.05; // Por defecto Blanco y negro
        String tipoNorm = solicitud.getTipoFotocopia() != null ? solicitud.getTipoFotocopia().toLowerCase() : "blanco y negro";
        if (tipoNorm.contains("color")) {
            precioPorPagina = 0.20;
        } else if (tipoNorm.contains("doble")) {
            precioPorPagina = 0.08;
        }

        double total = paginas * copias * precioPorPagina;

        String detalles = String.format(
                "{\"tipo\":\"FOTOCOPIAS\",\"tipoFotocopia\":\"%s\",\"numeroPaginas\":%d,\"numeroCopias\":%d,\"nombreArchivo\":\"%s\",\"observaciones\":\"%s\",\"notas\":\"%s\"}",
                escapeJson(solicitud.getTipoFotocopia()),
                paginas,
                copias,
                escapeJson(solicitud.getNombreArchivo()),
                escapeJson(solicitud.getObservaciones()),
                escapeJson(solicitud.getNotas())
        );

        Pedido pedido = new Pedido();
        pedido.setIdCliente(solicitud.getIdCliente());
        pedido.setTipoPedido("FOTOCOPIAS");
        pedido.setDetallesPedido(detalles);
        pedido.setMontoTotal(Math.round(total * 100.0) / 100.0);
        pedido.setEstado("PENDIENTE");
        pedido.setFecha(LocalDateTime.now());
        pedido.setArchivoContenido(solicitud.getArchivoContenido());
        pedido.setArchivoContentType(solicitud.getArchivoContentType());

        Pedido guardado = pedidoRepository.save(pedido);

        if (solicitud.getArchivoContenido() != null && solicitud.getArchivoContenido().length > 0) {
            guardarArchivoEnDisco(guardado, solicitud.getNombreArchivo(), solicitud.getArchivoContenido());
        }

        return guardado;
    }

    @Transactional
    public Pedido solicitarFotografias(SolicitudFotografiaDTO solicitud) {
        String tamano = solicitud.getTamano() != null ? solicitud.getTamano() : "10x15";
        String acabado = solicitud.getAcabado() != null ? solicitud.getAcabado() : "brillo";
        int copias = solicitud.getNumeroCopias() != null && solicitud.getNumeroCopias() > 0 ? solicitud.getNumeroCopias() : 1;

        double precioUnitario = 0.35;
        if ("13x18".equalsIgnoreCase(tamano)) {
            precioUnitario = 0.50;
        } else if ("15x20".equalsIgnoreCase(tamano)) {
            precioUnitario = 0.80;
        } else if ("A4".equalsIgnoreCase(tamano)) {
            precioUnitario = 1.50;
        } else if ("A3".equalsIgnoreCase(tamano)) {
            precioUnitario = 3.00;
        }

        double total = copias * precioUnitario;

        String detalles = String.format(
                "{\"tipo\":\"FOTOGRAFIAS\",\"tamano\":\"%s\",\"acabado\":\"%s\",\"numeroCopias\":%d,\"nombreArchivo\":\"%s\",\"observaciones\":\"%s\",\"notas\":\"%s\"}",
                escapeJson(tamano),
                escapeJson(acabado),
                copias,
                escapeJson(solicitud.getNombreArchivo()),
                escapeJson(solicitud.getObservaciones()),
                escapeJson(solicitud.getNotas())
        );

        Pedido pedido = new Pedido();
        pedido.setIdCliente(solicitud.getIdCliente());
        pedido.setTipoPedido("FOTOGRAFIAS");
        pedido.setDetallesPedido(detalles);
        pedido.setMontoTotal(Math.round(total * 100.0) / 100.0);
        pedido.setEstado("PENDIENTE");
        pedido.setFecha(LocalDateTime.now());
        pedido.setArchivoContenido(solicitud.getArchivoContenido());
        pedido.setArchivoContentType(solicitud.getArchivoContentType());

        Pedido guardado = pedidoRepository.save(pedido);

        if (solicitud.getArchivoContenido() != null && solicitud.getArchivoContenido().length > 0) {
            guardarArchivoEnDisco(guardado, solicitud.getNombreArchivo(), solicitud.getArchivoContenido());
        }

        return guardado;
    }

    private void guardarArchivoEnDisco(Pedido pedido, String nombreOriginal, byte[] contenido) {
        if (contenido == null || contenido.length == 0) {
            return;
        }
        try {
            Path uploadsDir = Paths.get("uploads", "pedidos").toAbsolutePath().normalize();
            Files.createDirectories(uploadsDir);
            String nombreLimpio = nombreOriginal != null ? Paths.get(nombreOriginal).getFileName().toString() : "archivo";
            nombreLimpio = nombreLimpio.replaceAll("[^a-zA-Z0-9._-]", "_");
            Path archivoDestino = uploadsDir.resolve("pedido-" + pedido.getIdPedido() + "-" + nombreLimpio);
            Files.write(archivoDestino, contenido);
            pedido.setRutaArchivo(archivoDestino.toString());
        } catch (IOException e) {
            System.err.println("Aviso: no se pudo guardar copia del archivo en disco: " + e.getMessage());
        }
    }

    public void eliminarArchivosDePedido(Pedido pedido) {
        // 1. Borrar archivo del sistema de archivos si existe ruta especifica
        if (pedido.getRutaArchivo() != null && !pedido.getRutaArchivo().isBlank()) {
            try {
                Path path = Paths.get(pedido.getRutaArchivo());
                Files.deleteIfExists(path);
            } catch (Exception e) {
                System.err.println("Aviso al borrar archivo por ruta: " + e.getMessage());
            }
            pedido.setRutaArchivo(null);
        }

        // 2. Borrar cualquier archivo asociado al pedido en el directorio uploads/pedidos/
        try {
            Path uploadsDir = Paths.get("uploads", "pedidos").toAbsolutePath().normalize();
            if (Files.exists(uploadsDir) && pedido.getIdPedido() != null) {
                try (DirectoryStream<Path> stream = Files.newDirectoryStream(uploadsDir, "pedido-" + pedido.getIdPedido() + "-*")) {
                    for (Path p : stream) {
                        Files.deleteIfExists(p);
                    }
                }
            }
        } catch (Exception e) {
            System.err.println("Aviso al limpiar archivos en uploads/pedidos/: " + e.getMessage());
        }

        // 3. Borrar contenido binario en la base de datos para no ocupar espacio
        pedido.setArchivoContenido(null);
        pedido.setArchivoContentType(null);
    }

    private String escapeJson(String value) {
        if (value == null) {
            return "";
        }
        return value.replace("\\", "\\\\").replace("\"", "\\\"").replace("\r", "\\r").replace("\n", "\\n");
    }

    @Transactional
    public Pedido pedirLibro(SolicitudLibroDTO solicitud) {
        String detalles = String.format(
                "{\"tipo\":\"LIBRO\",\"titulo\":\"%s\",\"autor\":\"%s\",\"isbn\":\"%s\",\"notas\":\"%s\"}",
                solicitud.getTitulo(),
                solicitud.getAutor() != null ? solicitud.getAutor() : "",
                solicitud.getIsbn() != null ? solicitud.getIsbn() : "",
                solicitud.getNotas() != null ? solicitud.getNotas() : ""
        );

        Pedido pedido = new Pedido();
        pedido.setIdCliente(solicitud.getIdCliente());
        pedido.setTipoPedido("LIBRO");
        pedido.setDetallesPedido(detalles);
        pedido.setMontoTotal(solicitud.getPrecioEstimado() != null ? solicitud.getPrecioEstimado() : 0.0);
        pedido.setEstado("PENDIENTE"); // Aviso cuando esté disponible
        pedido.setFecha(LocalDateTime.now());

        return pedidoRepository.save(pedido);
    }

    @Transactional
    public Optional<Pedido> actualizarEstado(Long id, ActualizarEstadoDTO dto) {
        Optional<Pedido> pedidoOpt = pedidoRepository.findById(id);
        if (pedidoOpt.isEmpty()) {
            return Optional.empty();
        }

        Pedido pedido = pedidoOpt.get();
        String nuevoEstado = dto.getNuevoEstado() != null ? dto.getNuevoEstado().toUpperCase() : "";
        pedido.setEstado(nuevoEstado);

        // Cuando el pedido pase a acabado/listo/entregado, se borra el archivo del servidor y base de datos para no ocupar espacio
        boolean esAcabado = "LISTO".equals(nuevoEstado)
                || "ACABADO".equals(nuevoEstado)
                || "TERMINADO".equals(nuevoEstado)
                || "ENTREGADO".equals(nuevoEstado);

        if (esAcabado) {
            eliminarArchivosDePedido(pedido);
        }

        return Optional.of(pedidoRepository.save(pedido));
    }

    @Transactional
    public boolean eliminarPedido(Long id) {
        Optional<Pedido> pedidoOpt = pedidoRepository.findById(id);
        if (pedidoOpt.isEmpty()) {
            return false;
        }
        eliminarArchivosDePedido(pedidoOpt.get());
        pedidoRepository.deleteById(id);
        return true;
    }
}
