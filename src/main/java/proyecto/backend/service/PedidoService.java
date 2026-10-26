package proyecto.backend.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import proyecto.backend.dto.ActualizarEstadoDTO;
import proyecto.backend.dto.ItemCompraDTO;
import proyecto.backend.dto.SolicitudCompraDTO;
import proyecto.backend.dto.SolicitudFotocopiaDTO;
import proyecto.backend.dto.SolicitudLibroDTO;
import proyecto.backend.model.Pedido;
import proyecto.backend.repository.PedidoRepository;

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
        return pedidoRepository.save(pedido);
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
        String tipoNorm = solicitud.getTipoFotocopia().toLowerCase();
        if (tipoNorm.contains("color")) {
            precioPorPagina = 0.20;
        } else if (tipoNorm.contains("doble")) {
            precioPorPagina = 0.08;
        }

        double total = paginas * copias * precioPorPagina;

        String detalles = String.format(
                "{\"tipo\":\"FOTOCOPIAS\",\"tipoFotocopia\":\"%s\",\"numeroPaginas\":%d,\"numeroCopias\":%d,\"nombreArchivo\":\"%s\",\"observaciones\":\"%s\"}",
                solicitud.getTipoFotocopia(),
                paginas,
                copias,
                solicitud.getNombreArchivo() != null ? solicitud.getNombreArchivo() : "",
                solicitud.getObservaciones() != null ? solicitud.getObservaciones() : ""
        );

        Pedido pedido = new Pedido();
        pedido.setIdCliente(solicitud.getIdCliente());
        pedido.setTipoPedido("FOTOCOPIAS");
        pedido.setDetallesPedido(detalles);
        pedido.setMontoTotal(Math.round(total * 100.0) / 100.0);
        pedido.setEstado("PENDIENTE");
        pedido.setFecha(LocalDateTime.now());

        return pedidoRepository.save(pedido);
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
        pedido.setEstado(dto.getNuevoEstado().toUpperCase());
        return Optional.of(pedidoRepository.save(pedido));
    }

    @Transactional
    public boolean eliminarPedido(Long id) {
        if (!pedidoRepository.existsById(id)) {
            return false;
        }
        pedidoRepository.deleteById(id);
        return true;
    }
}

