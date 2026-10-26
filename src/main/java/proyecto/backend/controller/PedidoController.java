package proyecto.backend.controller;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import proyecto.backend.dto.ActualizarEstadoDTO;
import proyecto.backend.dto.SolicitudCompraDTO;
import proyecto.backend.dto.SolicitudFotocopiaDTO;
import proyecto.backend.dto.SolicitudLibroDTO;
import proyecto.backend.model.Pedido;
import proyecto.backend.service.PedidoService;

import java.util.List;

@RestController
@RequestMapping("/api/pedidos")
@CrossOrigin(originPatterns = "*")
public class PedidoController {

    private final PedidoService pedidoService;

    public PedidoController(PedidoService pedidoService) {
        this.pedidoService = pedidoService;
    }

    /**
     * Listar pedidos con filtros opcionales por estado o tipo de pedido (Panel de administración).
     */
    @GetMapping
    public ResponseEntity<List<Pedido>> listarPedidos(
            @RequestParam(required = false) String estado,
            @RequestParam(required = false) String tipoPedido) {
        return ResponseEntity.ok(pedidoService.listarPedidos(estado, tipoPedido));
    }

    /**
     * Obtener detalle de un pedido por su identificador.
     */
    @GetMapping("/{id}")
    public ResponseEntity<Pedido> obtenerPorId(@PathVariable Long id) {
        return pedidoService.obtenerPorId(id)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    /**
     * Listar todos los pedidos de un cliente específico ("Ver mis pedidos").
     */
    @GetMapping("/cliente/{idCliente}")
    public ResponseEntity<List<Pedido>> listarPorCliente(@PathVariable Long idCliente) {
        return ResponseEntity.ok(pedidoService.listarPorCliente(idCliente));
    }

    /**
     * Crear un pedido general directo.
     */
    @PostMapping
    public ResponseEntity<Pedido> crearPedido(@RequestBody Pedido pedido) {
        if (pedido.getIdCliente() == null || pedido.getTipoPedido() == null) {
            return ResponseEntity.badRequest().build();
        }
        Pedido guardado = pedidoService.crearPedido(pedido);
        return ResponseEntity.status(HttpStatus.CREATED).body(guardado);
    }

    /**
     * Crear un pedido de compra de productos del catálogo / tienda física.
     */
    @PostMapping("/compra")
    public ResponseEntity<Pedido> crearPedidoCompra(@RequestBody SolicitudCompraDTO solicitud) {
        if (solicitud.getIdCliente() == null || solicitud.getItems() == null || solicitud.getItems().isEmpty()) {
            return ResponseEntity.badRequest().build();
        }
        Pedido guardado = pedidoService.crearPedidoCompra(solicitud);
        return ResponseEntity.status(HttpStatus.CREATED).body(guardado);
    }

    /**
     * Solicitar fotocopias (conforme a la pantalla 'Solicitar fotocopias'):
     * Blanco y negro: 0.05€/pág | Color: 0.20€/pág | Doble cara.
     */
    @PostMapping("/fotocopias")
    public ResponseEntity<Pedido> solicitarFotocopias(@RequestBody SolicitudFotocopiaDTO solicitud) {
        if (solicitud.getIdCliente() == null || solicitud.getTipoFotocopia() == null) {
            return ResponseEntity.badRequest().build();
        }
        Pedido guardado = pedidoService.solicitarFotocopias(solicitud);
        return ResponseEntity.status(HttpStatus.CREATED).body(guardado);
    }

    /**
     * Solicitar fotocopias adjuntando archivo (PDF, DOCX, JPG o PNG) mediante multipart/form-data.
     */
    @PostMapping(value = "/fotocopias/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<Pedido> solicitarFotocopiasConArchivo(
            @RequestParam("idCliente") Long idCliente,
            @RequestParam("tipoFotocopia") String tipoFotocopia,
            @RequestParam(value = "numeroPaginas", defaultValue = "1") Integer numeroPaginas,
            @RequestParam(value = "numeroCopias", defaultValue = "1") Integer numeroCopias,
            @RequestParam(value = "observaciones", required = false) String observaciones,
            @RequestParam("archivo") MultipartFile archivo) {

        SolicitudFotocopiaDTO dto = new SolicitudFotocopiaDTO();
        dto.setIdCliente(idCliente);
        dto.setTipoFotocopia(tipoFotocopia);
        dto.setNumeroPaginas(numeroPaginas);
        dto.setNumeroCopias(numeroCopias);
        dto.setNombreArchivo(archivo != null ? archivo.getOriginalFilename() : "documento");
        dto.setObservaciones(observaciones);

        return solicitarFotocopias(dto);
    }

    /**
     * Solicitar / Encargar un libro bajo demanda (conforme a la pantalla 'Pedir libros').
     */
    @PostMapping("/libros")
    public ResponseEntity<Pedido> pedirLibro(@RequestBody SolicitudLibroDTO solicitud) {
        if (solicitud.getIdCliente() == null || solicitud.getTitulo() == null || solicitud.getTitulo().isBlank()) {
            return ResponseEntity.badRequest().build();
        }
        Pedido guardado = pedidoService.pedirLibro(solicitud);
        return ResponseEntity.status(HttpStatus.CREATED).body(guardado);
    }

    /**
     * Actualizar estado del pedido (ej: PENDIENTE -> EN_PROCESO -> LISTO / PREPARADO -> ENTREGADO).
     */
    @PatchMapping("/{id}/estado")
    public ResponseEntity<Pedido> actualizarEstado(@PathVariable Long id, @RequestBody ActualizarEstadoDTO dto) {
        if (dto.getNuevoEstado() == null || dto.getNuevoEstado().isBlank()) {
            return ResponseEntity.badRequest().build();
        }
        return pedidoService.actualizarEstado(id, dto)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    /**
     * Cancelar o eliminar un pedido.
     */
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> eliminarPedido(@PathVariable Long id) {
        if (!pedidoService.eliminarPedido(id)) {
            return ResponseEntity.notFound().build();
        }
        return ResponseEntity.noContent().build();
    }
}
