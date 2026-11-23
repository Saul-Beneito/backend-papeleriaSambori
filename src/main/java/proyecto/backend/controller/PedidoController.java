package proyecto.backend.controller;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;

import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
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
import proyecto.backend.model.Usuario;
import proyecto.backend.security.AuthInterceptor;
import proyecto.backend.security.SoloAdmin;
import proyecto.backend.service.ArchivoAdjunto;
import proyecto.backend.service.PedidoService;

@RestController
@RequestMapping("/api/pedidos")
public class PedidoController {

    private static final String USUARIO = AuthInterceptor.ATRIBUTO_USUARIO;

    private final PedidoService pedidoService;

    public PedidoController(PedidoService pedidoService) {
        this.pedidoService = pedidoService;
    }

    // ---------------------------------------------------------------- Consultas

    /** Todos los pedidos, con filtro opcional por estado o tipo (panel de administración). */
    @SoloAdmin
    @GetMapping
    public List<Pedido> listarPedidos(@RequestParam(required = false) String estado,
            @RequestParam(required = false) String tipoPedido) {
        return pedidoService.listarPedidos(estado, tipoPedido);
    }

    /** Detalle de un pedido (su cliente o la administración). */
    @GetMapping("/{id}")
    public ResponseEntity<Pedido> obtenerPorId(@PathVariable Long id, @RequestAttribute(USUARIO) Usuario actual) {
        return pedidoService.obtenerPorId(id)
                .map(pedido -> puedeVer(actual, pedido)
                        ? ResponseEntity.ok(pedido)
                        : ResponseEntity.status(HttpStatus.FORBIDDEN).<Pedido>build())
                .orElse(ResponseEntity.notFound().build());
    }

    /** Pedidos de un cliente ("Mis pedidos"). */
    @GetMapping("/cliente/{idCliente}")
    public ResponseEntity<List<Pedido>> listarPorCliente(@PathVariable Long idCliente,
            @RequestAttribute(USUARIO) Usuario actual) {
        if (!AuthInterceptor.esAdmin(actual) && !idCliente.equals(actual.getIdUsuario())) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }
        return ResponseEntity.ok(pedidoService.listarPorCliente(idCliente));
    }

    /** Descargar el archivo adjunto de un pedido (panel de administración). */
    @SoloAdmin
    @GetMapping("/{id}/archivo")
    public ResponseEntity<ByteArrayResource> descargarArchivo(@PathVariable Long id) {
        Pedido pedido = pedidoService.obtenerPorId(id).orElse(null);
        if (pedido == null) {
            return ResponseEntity.notFound().build();
        }
        return pedidoService.archivoDe(pedido)
                .map(archivo -> ResponseEntity.ok()
                        // Siempre como descarga y sin que el navegador adivine el tipo: un archivo subido
                        // por un cliente nunca debe abrirse como página dentro del dominio del backend.
                        .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
                                .filename(archivo.nombre().replaceAll("[\\r\\n\"\\\\]", "_"), StandardCharsets.UTF_8)
                                .build().toString())
                        .header(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_OCTET_STREAM_VALUE)
                        .header("X-Content-Type-Options", "nosniff")
                        .body(new ByteArrayResource(archivo.contenido())))
                .orElseGet(() -> ResponseEntity.status(HttpStatus.GONE)
                        .header(HttpHeaders.CONTENT_TYPE, MediaType.TEXT_PLAIN_VALUE + ";charset=UTF-8")
                        .body(new ByteArrayResource("El archivo ha sido eliminado del servidor porque el pedido ya está acabado."
                                .getBytes(StandardCharsets.UTF_8))));
    }

    // ---------------------------------------------------------------- Nuevos pedidos

    /** Pedido creado a mano por la administración (sin cálculo de precio). */
    @SoloAdmin
    @PostMapping
    public ResponseEntity<Pedido> crearPedido(@RequestBody Pedido pedido) {
        if (pedido.getIdCliente() == null || pedido.getTipoPedido() == null) {
            return ResponseEntity.badRequest().build();
        }
        pedido.setIdPedido(null);
        return creado(pedidoService.crearPedido(pedido));
    }

    /** Compra de productos del catálogo. */
    @PostMapping("/compra")
    public ResponseEntity<Pedido> crearPedidoCompra(@RequestBody SolicitudCompraDTO solicitud,
            @RequestAttribute(USUARIO) Usuario actual) {
        if (solicitud.items() == null || solicitud.items().isEmpty()) {
            return ResponseEntity.badRequest().build();
        }
        return creado(pedidoService.crearPedidoCompra(clienteDelPedido(actual, solicitud.idCliente()), solicitud));
    }

    /** Fotocopias sin archivo adjunto (JSON). */
    @PostMapping("/fotocopias")
    public ResponseEntity<Pedido> solicitarFotocopias(@RequestBody SolicitudFotocopiaDTO solicitud,
            @RequestAttribute(USUARIO) Usuario actual) {
        if (solicitud.tipoFotocopia() == null) {
            return ResponseEntity.badRequest().build();
        }
        return creado(pedidoService.solicitarFotocopias(clienteDelPedido(actual, solicitud.idCliente()), solicitud, null));
    }

    /** Fotocopias con archivo (PDF, DOC, DOCX, ODT, JPG o PNG) en multipart/form-data. */
    @PostMapping(value = "/fotocopias/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<Pedido> solicitarFotocopiasConArchivo(@ModelAttribute SolicitudFotocopiaDTO solicitud,
            @RequestParam("archivo") MultipartFile archivo, @RequestAttribute(USUARIO) Usuario actual) throws IOException {
        if (solicitud.tipoFotocopia() == null) {
            return ResponseEntity.badRequest().build();
        }
        Long idCliente = clienteDelPedido(actual, solicitud.idCliente());
        return creado(pedidoService.solicitarFotocopias(idCliente, solicitud, adjunto(archivo)));
    }

    /** Impresión de fotografías con archivo (JPG, JPEG, PNG o WEBP) en multipart/form-data. */
    @PostMapping(value = "/fotografias/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<Pedido> solicitarFotografiasConArchivo(@ModelAttribute SolicitudFotografiaDTO solicitud,
            @RequestParam("archivo") MultipartFile archivo, @RequestAttribute(USUARIO) Usuario actual) throws IOException {
        Long idCliente = clienteDelPedido(actual, solicitud.idCliente());
        return creado(pedidoService.solicitarFotografias(idCliente, solicitud, adjunto(archivo)));
    }

    /** Encargo de un libro del catálogo (idProducto) o libre (por título). */
    @PostMapping("/libros")
    public ResponseEntity<Pedido> pedirLibro(@RequestBody SolicitudLibroDTO solicitud,
            @RequestAttribute(USUARIO) Usuario actual) {
        boolean sinTitulo = solicitud.titulo() == null || solicitud.titulo().isBlank();
        if (solicitud.idProducto() == null && sinTitulo) {
            return ResponseEntity.badRequest().build();
        }
        return creado(pedidoService.pedirLibro(clienteDelPedido(actual, solicitud.idCliente()), solicitud));
    }

    // ---------------------------------------------------------------- Cambios

    /**
     * Cambiar el estado del pedido. La administración puede poner cualquier estado;
     * un cliente solo puede cancelar sus propios pedidos mientras no estén acabados.
     */
    @PatchMapping("/{id}/estado")
    public ResponseEntity<Object> actualizarEstado(@PathVariable Long id, @RequestBody ActualizarEstadoDTO dto,
            @RequestAttribute(USUARIO) Usuario actual) {
        if (dto.nuevoEstado() == null || dto.nuevoEstado().isBlank()) {
            return ResponseEntity.badRequest().build();
        }
        Pedido pedido = pedidoService.obtenerPorId(id).orElse(null);
        if (pedido == null) {
            return ResponseEntity.notFound().build();
        }
        boolean cancelar = "CANCELADO".equalsIgnoreCase(dto.nuevoEstado());
        if (!AuthInterceptor.esAdmin(actual) && (!cancelar || !puedeVer(actual, pedido))) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body("Solo puedes cancelar tus propios pedidos");
        }
        if (cancelar && PedidoService.estaAcabado(pedido.getEstado())) {
            return ResponseEntity.status(HttpStatus.CONFLICT).body("El pedido ya está listo y no se puede cancelar");
        }
        return pedidoService.actualizarEstado(id, dto.nuevoEstado())
                .<ResponseEntity<Object>>map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @SoloAdmin
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> eliminarPedido(@PathVariable Long id) {
        return pedidoService.eliminarPedido(id)
                ? ResponseEntity.noContent().build()
                : ResponseEntity.notFound().build();
    }

    // ---------------------------------------------------------------- Utilidades

    /** Un cliente siempre pide para sí mismo; solo la administración puede indicar otro cliente. */
    private static Long clienteDelPedido(Usuario actual, Long idSolicitado) {
        return AuthInterceptor.esAdmin(actual) && idSolicitado != null ? idSolicitado : actual.getIdUsuario();
    }

    private static boolean puedeVer(Usuario actual, Pedido pedido) {
        return AuthInterceptor.esAdmin(actual) || actual.getIdUsuario().equals(pedido.getIdCliente());
    }

    private static ArchivoAdjunto adjunto(MultipartFile archivo) throws IOException {
        return new ArchivoAdjunto(archivo.getOriginalFilename(), archivo.getBytes());
    }

    private static ResponseEntity<Pedido> creado(Pedido pedido) {
        return ResponseEntity.status(HttpStatus.CREATED).body(pedido);
    }
}
