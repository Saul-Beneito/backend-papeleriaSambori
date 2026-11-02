package proyecto.backend.controller;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.HttpHeaders;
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
import proyecto.backend.dto.SolicitudFotografiaDTO;
import proyecto.backend.dto.SolicitudLibroDTO;
import proyecto.backend.model.Pedido;
import proyecto.backend.service.PedidoService;

import java.util.List;
import org.springframework.core.io.ByteArrayResource;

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
            @RequestParam(value = "notas", required = false) String notas,
            @RequestParam("archivo") MultipartFile archivo) {

        SolicitudFotocopiaDTO dto = new SolicitudFotocopiaDTO();
        dto.setIdCliente(idCliente);
        dto.setTipoFotocopia(tipoFotocopia);
        dto.setNumeroPaginas(numeroPaginas);
        dto.setNumeroCopias(numeroCopias);
        dto.setNombreArchivo(archivo != null ? archivo.getOriginalFilename() : "documento");
        dto.setObservaciones(observaciones);
        dto.setNotas(notas);
        try {
            dto.setArchivoContenido(archivo != null ? archivo.getBytes() : null);
        } catch (java.io.IOException exception) {
            return ResponseEntity.badRequest().build();
        }
        dto.setArchivoContentType(archivo != null ? archivo.getContentType() : null);

        return solicitarFotocopias(dto);
    }

    /**
     * Solicitar impresión de fotografías adjuntando archivo (JPG, JPEG, PNG, WEBP) mediante multipart/form-data.
     */
    @PostMapping(value = "/fotografias/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<Pedido> solicitarFotografiasConArchivo(
            @RequestParam("idCliente") Long idCliente,
            @RequestParam(value = "tamano", defaultValue = "10x15") String tamano,
            @RequestParam(value = "acabado", defaultValue = "brillo") String acabado,
            @RequestParam(value = "numeroCopias", defaultValue = "1") Integer numeroCopias,
            @RequestParam(value = "observaciones", required = false) String observaciones,
            @RequestParam(value = "notas", required = false) String notas,
            @RequestParam("archivo") MultipartFile archivo) {

        SolicitudFotografiaDTO dto = new SolicitudFotografiaDTO();
        dto.setIdCliente(idCliente);
        dto.setTamano(tamano);
        dto.setAcabado(acabado);
        dto.setNumeroCopias(numeroCopias);
        dto.setNombreArchivo(archivo != null ? archivo.getOriginalFilename() : "fotografia.jpg");
        dto.setObservaciones(observaciones);
        dto.setNotas(notas);
        try {
            dto.setArchivoContenido(archivo != null ? archivo.getBytes() : null);
        } catch (java.io.IOException exception) {
            return ResponseEntity.badRequest().build();
        }
        dto.setArchivoContentType(archivo != null ? archivo.getContentType() : null);

        Pedido guardado = pedidoService.solicitarFotografias(dto);
        return ResponseEntity.status(HttpStatus.CREATED).body(guardado);
    }

    /**
     * Descargar el archivo adjunto de un pedido (para el panel de administración).
     */
    @GetMapping("/{id}/archivo")
    public ResponseEntity<ByteArrayResource> descargarArchivo(@PathVariable Long id) {
        Pedido pedido = pedidoService.obtenerPorId(id).orElse(null);
        if (pedido == null) {
            return ResponseEntity.notFound().build();
        }

        byte[] contenido = pedido.getArchivoContenido();
        if ((contenido == null || contenido.length == 0) && pedido.getRutaArchivo() != null) {
            try {
                java.nio.file.Path p = java.nio.file.Paths.get(pedido.getRutaArchivo());
                if (java.nio.file.Files.exists(p)) {
                    contenido = java.nio.file.Files.readAllBytes(p);
                }
            } catch (Exception ignored) {}
        }

        if (contenido == null || contenido.length == 0) {
            return ResponseEntity.status(HttpStatus.GONE)
                    .header(HttpHeaders.CONTENT_TYPE, MediaType.TEXT_PLAIN_VALUE)
                    .body(new ByteArrayResource("El archivo ha sido eliminado del servidor porque el pedido ya está acabado.".getBytes(java.nio.charset.StandardCharsets.UTF_8)));
        }

        String filename = "archivo-" + id;
        if (pedido.getDetallesPedido() != null) {
            java.util.regex.Matcher m = java.util.regex.Pattern.compile("\"nombreArchivo\"\\s*:\\s*\"([^\"]+)\"").matcher(pedido.getDetallesPedido());
            if (m.find()) {
                filename = m.group(1);
            }
        }

        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + filename.replace("\"", "") + "\"")
                .header(HttpHeaders.CONTENT_TYPE, pedido.getArchivoContentType() != null ? pedido.getArchivoContentType() : MediaType.APPLICATION_OCTET_STREAM_VALUE)
                .body(new ByteArrayResource(contenido));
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
     * Actualizar estado del pedido (ej: PENDIENTE -> EN_PROCESO -> LISTO / ACABADO -> ENTREGADO).
     */
    @PatchMapping("/{id}/estado")
    public ResponseEntity<Object> actualizarEstado(@PathVariable Long id, @RequestBody ActualizarEstadoDTO dto) {
        if (dto.getNuevoEstado() == null || dto.getNuevoEstado().isBlank()) {
            return ResponseEntity.badRequest().build();
        }
        if ("CANCELADO".equalsIgnoreCase(dto.getNuevoEstado())) {
            Pedido pedido = pedidoService.obtenerPorId(id).orElse(null);
            if (pedido == null) {
                return ResponseEntity.notFound().build();
            }
            if ("LISTO".equalsIgnoreCase(pedido.getEstado()) || "ENTREGADO".equalsIgnoreCase(pedido.getEstado()) || "ACABADO".equalsIgnoreCase(pedido.getEstado())) {
                return ResponseEntity.status(HttpStatus.CONFLICT)
                        .body("El pedido ya está listo y no se puede cancelar");
            }
        }
        return pedidoService.actualizarEstado(id, dto)
                .<ResponseEntity<Object>>map(ResponseEntity::ok)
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
