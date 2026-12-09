package proyecto.backend.service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import proyecto.backend.dto.SolicitudFotocopiaDTO;
import proyecto.backend.dto.SolicitudFotografiaDTO;
import proyecto.backend.dto.SolicitudLibroDTO;
import proyecto.backend.model.LibroCatalogo;
import proyecto.backend.model.Pedido;
import proyecto.backend.model.Producto;
import proyecto.backend.repository.PedidoRepository;
import proyecto.backend.repository.ProductoRepository;
import tools.jackson.databind.json.JsonMapper;

/**
 * Crea y gestiona los pedidos. Los precios los calcula {@link TarifaImpresion}, las páginas
 * las comprueba {@link PaginasDocumento} y los archivos los guarda {@link ArchivoPedidoService}.
 */
@Service
public class PedidoService {

    private static final Set<String> EXTENSIONES_FOTOCOPIA = Set.of("pdf", "doc", "docx", "odt", "jpg", "jpeg", "png");
    private static final Set<String> EXTENSIONES_FOTOGRAFIA = Set.of("jpg", "jpeg", "png", "webp");
    private static final Set<String> ESTADOS_ACABADOS = Set.of("LISTO", "ACABADO", "TERMINADO", "ENTREGADO");
    private static final int MAX_COPIAS = 10_000;
    private static final int MAX_COPIAS_FOTO = 1000;
    private static final int MAX_PAGINAS = 10_000;
    private static final int MAX_DIAPOSITIVAS_POR_PAGINA = 16;

    /** Archivo listo para descargar. */
    public record ArchivoDescarga(String nombre, byte[] contenido) {
    }

    private final PedidoRepository pedidoRepository;
    private final ProductoRepository productoRepository;
    private final ArchivoPedidoService archivos;
    private final TarifaImpresion tarifas;
    private final PaginasDocumento paginas;
    private final JsonMapper jsonMapper;
    private final ApplicationEventPublisher eventos;
    private final CatalogoService catalogo;

    public PedidoService(PedidoRepository pedidoRepository, ProductoRepository productoRepository,
            ArchivoPedidoService archivos, TarifaImpresion tarifas, PaginasDocumento paginas, JsonMapper jsonMapper,
            ApplicationEventPublisher eventos, CatalogoService catalogo) {
        this.catalogo = catalogo;
        this.eventos = eventos;
        this.pedidoRepository = pedidoRepository;
        this.productoRepository = productoRepository;
        this.archivos = archivos;
        this.tarifas = tarifas;
        this.paginas = paginas;
        this.jsonMapper = jsonMapper;
    }

    /** LISTO, ACABADO, TERMINADO y ENTREGADO: el pedido ya no se puede cancelar y su archivo se borra. */
    public static boolean estaAcabado(String estado) {
        return estado != null && ESTADOS_ACABADOS.contains(estado.toUpperCase(Locale.ROOT));
    }

    // ---------------------------------------------------------------- Consultas

    @Transactional(readOnly = true)
    public List<Pedido> listarPedidos(String estado, String tipoPedido) {
        List<Pedido> pedidos;
        if (estado != null && !estado.isBlank()) {
            pedidos = pedidoRepository.findByEstado(estado.toUpperCase(Locale.ROOT));
        } else if (tipoPedido != null && !tipoPedido.isBlank()) {
            pedidos = pedidoRepository.findByTipoPedido(tipoPedido.toUpperCase(Locale.ROOT));
        } else {
            pedidos = pedidoRepository.findAllByOrderByFechaDesc();
        }
        return marcarArchivosDisponibles(pedidos);
    }

    @Transactional(readOnly = true)
    public Optional<Pedido> obtenerPorId(Long id) {
        return pedidoRepository.findById(id).map(pedido -> {
            pedido.setArchivoDisponible(archivos.buscar(pedido.getIdPedido()).isPresent());
            return pedido;
        });
    }

    @Transactional(readOnly = true)
    public List<Pedido> listarPorCliente(Long idCliente) {
        return marcarArchivosDisponibles(pedidoRepository.findByIdClienteOrderByFechaDesc(idCliente));
    }

    /** Archivo adjunto del pedido, si todavía está en el servidor. */
    public Optional<ArchivoDescarga> archivoDe(Pedido pedido) {
        return archivos.buscar(pedido.getIdPedido()).map(ruta -> {
            try {
                return new ArchivoDescarga(nombreOriginal(pedido, ruta), Files.readAllBytes(ruta));
            } catch (IOException exception) {
                return null;
            }
        });
    }

    // ---------------------------------------------------------------- Creación de pedidos

    /** Pedido creado a mano por la administración, sin cálculo de precio. */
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

    /** Fotocopias: el precio depende del papel, el color, las caras, las hojas, el plastificado y la encuadernación. */
    @Transactional
    public Pedido solicitarFotocopias(Long idCliente, SolicitudFotocopiaDTO solicitud, ArchivoAdjunto archivo) {
        archivos.validarExtension(archivo, EXTENSIONES_FOTOCOPIA, "Solo se aceptan archivos PDF, DOC, DOCX, ODT, JPG y PNG.");

        String seleccion = texto(solicitud.paginasSeleccionadas()).trim();
        int copias = positivo(solicitud.numeroCopias(), 1);
        if (copias > MAX_COPIAS) {
            throw new IllegalArgumentException("No se pueden pedir más de " + MAX_COPIAS + " copias.");
        }
        int numeroPaginas = numeroPaginas(solicitud, seleccion, archivo);
        if (numeroPaginas > MAX_PAGINAS) {
            throw new IllegalArgumentException("El documento no puede tener más de " + MAX_PAGINAS + " páginas.");
        }
        int diapositivasPorPagina = positivo(solicitud.diapositivasPorPagina(), 1);
        if (diapositivasPorPagina > MAX_DIAPOSITIVAS_POR_PAGINA) {
            throw new IllegalArgumentException("No se pueden poner más de " + MAX_DIAPOSITIVAS_POR_PAGINA + " diapositivas por página.");
        }
        int hojas = (numeroPaginas + diapositivasPorPagina - 1) / diapositivasPorPagina; // redondeo hacia arriba
        int totalHojas = hojas * copias;

        String tipoFotocopia = texto(solicitud.tipoFotocopia());
        String tamano = solicitud.tamanoPapel() != null ? solicitud.tamanoPapel().toUpperCase(Locale.ROOT) : "A4";
        String gramaje = solicitud.gramaje() != null ? solicitud.gramaje().toLowerCase(Locale.ROOT) : "80g";
        String caras = solicitud.caras() != null ? solicitud.caras() : "1";
        String encuadernado = solicitud.encuadernado() != null ? solicitud.encuadernado().toLowerCase(Locale.ROOT) : "ninguno";
        boolean plastificado = Boolean.TRUE.equals(solicitud.plastificado());
        boolean color = tipoFotocopia.toLowerCase(Locale.ROOT).contains("color");

        double precioHoja = tarifas.precioHoja(tipoFotocopia.toLowerCase(Locale.ROOT), tamano, gramaje, color, caras, totalHojas);
        double total = totalHojas * precioHoja
                + copias * tarifas.precioEncuadernado(encuadernado)
                + (plastificado ? copias * tarifas.precioPlastificado(tamano) : 0.0);

        Map<String, Object> detalles = detalles(
                "tipo", "FOTOCOPIAS",
                "tipoFotocopia", tipoFotocopia,
                "tamanoPapel", tamano,
                "gramaje", gramaje,
                "caras", caras,
                "encuadernado", encuadernado,
                "plastificado", plastificado,
                "paginasSeleccionadas", seleccion,
                "numeroPaginas", numeroPaginas,
                "hojasImpresion", hojas,
                "diapositivasPorPagina", diapositivasPorPagina,
                "numeroCopias", copias,
                "nombreArchivo", archivo != null ? archivo.nombre() : solicitud.nombreArchivo(),
                "observaciones", solicitud.observaciones(),
                "notas", solicitud.notas());
        return guardarNuevo(idCliente, "FOTOCOPIAS", detalles, total, archivo);
    }

    @Transactional
    public Pedido solicitarFotografias(Long idCliente, SolicitudFotografiaDTO solicitud, ArchivoAdjunto archivo) {
        archivos.validarExtension(archivo, EXTENSIONES_FOTOGRAFIA, "Solo se aceptan fotografías JPG, JPEG, PNG y WEBP.");
        if (archivo != null && !archivo.esImagen()) {
            throw new IllegalArgumentException("El archivo no es una fotografía JPG, PNG o WEBP válida.");
        }

        String tipoImpresion = solicitud.tipoImpresion() != null ? solicitud.tipoImpresion() : "fotos";
        String tamano = solicitud.tamano() != null ? solicitud.tamano() : "10x15";
        int copias = positivo(solicitud.numeroCopias(), 1);
        if (copias > MAX_COPIAS_FOTO) {
            throw new IllegalArgumentException("No se pueden pedir más de " + MAX_COPIAS_FOTO + " copias.");
        }
        double total = copias * tarifas.precioFotografia(tipoImpresion, tamano);

        Map<String, Object> detalles = detalles(
                "tipo", "FOTOGRAFIAS",
                "tipoImpresion", tipoImpresion,
                "tamano", tamano,
                "acabado", solicitud.acabado() != null ? solicitud.acabado() : "brillo",
                "numeroCopias", copias,
                "nombreArchivo", archivo != null ? archivo.nombre() : null,
                "observaciones", solicitud.observaciones(),
                "notas", solicitud.notas());
        return guardarNuevo(idCliente, "FOTOGRAFIAS", detalles, total, archivo);
    }

    /**
     * Encargo de libro. Si es de los libros de la tienda (idProducto) o del catálogo de la distribuidora
     * (ISBN) se usan sus datos y su precio; si es un encargo libre queda a 0 € hasta que la tienda lo presupueste.
     */
    @Transactional
    public Pedido pedirLibro(Long idCliente, SolicitudLibroDTO solicitud) {
        String titulo = solicitud.titulo();
        String autor = solicitud.autor();
        String isbn = solicitud.isbn();
        double precio = 0.0;
        if (solicitud.idProducto() != null) {
            Producto libro = productoRepository.findById(solicitud.idProducto())
                    .filter(producto -> "Libros".equalsIgnoreCase(producto.getCategoria()))
                    .orElseThrow(() -> new IllegalArgumentException("El libro " + solicitud.idProducto() + " no existe."));
            titulo = libro.getNombre();
            autor = libro.getAutor();
            isbn = libro.getIsbn();
            precio = libro.getPrecio() != null ? libro.getPrecio() : 0.0;
        } else {
            Optional<LibroCatalogo> delCatalogo = catalogo.porIsbn(isbn);
            if (delCatalogo.isPresent()) {
                titulo = delCatalogo.get().getTitulo();
                isbn = delCatalogo.get().getIsbn();
                precio = delCatalogo.get().getPrecio();
            }
        }
        if (titulo == null || titulo.isBlank()) {
            throw new IllegalArgumentException("Indica el título del libro.");
        }

        Map<String, Object> detalles = detalles(
                "tipo", "LIBRO", "titulo", titulo, "autor", autor, "isbn", isbn, "notas", solicitud.notas());
        return guardarNuevo(idCliente, "LIBRO", detalles, precio, null);
    }

    // ---------------------------------------------------------------- Cambios de estado

    /** Cambia el estado. Al acabar o cancelar el pedido se borra su archivo: ya no hace falta. */
    @Transactional
    public Optional<Pedido> actualizarEstado(Long id, String nuevoEstado) {
        return pedidoRepository.findById(id).map(pedido -> {
            boolean yaEstabaAcabado = estaAcabado(pedido.getEstado());
            pedido.setEstado(nuevoEstado.toUpperCase(Locale.ROOT));
            Pedido guardado = pedidoRepository.save(pedido);
            if (estaAcabado(guardado.getEstado()) || "CANCELADO".equals(guardado.getEstado())) {
                if (!yaEstabaAcabado && !"CANCELADO".equals(guardado.getEstado()) && !"ENTREGADO".equals(guardado.getEstado())) {
                    eventos.publishEvent(new AvisosPedidoService.PedidoListo(guardado));
                }
                archivos.eliminar(id);
                guardado.setArchivoDisponible(false);
            } else {
                guardado.setArchivoDisponible(archivos.buscar(id).isPresent());
            }
            return guardado;
        });
    }

    @Transactional
    public boolean eliminarPedido(Long id) {
        if (!pedidoRepository.existsById(id)) {
            return false;
        }
        archivos.eliminar(id);
        pedidoRepository.deleteById(id);
        return true;
    }

    // ---------------------------------------------------------------- Utilidades

    /** Con archivo, las páginas se cuentan en el documento; lo que diga el cliente solo vale si no lo adjunta. */
    private int numeroPaginas(SolicitudFotocopiaDTO solicitud, String seleccion, ArchivoAdjunto archivo) {
        if (archivo != null && !archivo.estaVacio()) {
            return paginas.paginasAImprimir(seleccion, archivo);
        }
        if (!seleccion.isEmpty()) {
            throw new IllegalArgumentException("No se ha recibido ningún archivo para validar las páginas.");
        }
        return positivo(solicitud.numeroPaginas(), 1);
    }

    private Pedido guardarNuevo(Long idCliente, String tipo, Map<String, Object> detalles, double total,
            ArchivoAdjunto archivo) {
        Pedido pedido = new Pedido();
        pedido.setIdCliente(idCliente);
        pedido.setTipoPedido(tipo);
        pedido.setDetallesPedido(jsonMapper.writeValueAsString(detalles));
        pedido.setMontoTotal(Math.round(total * 100.0) / 100.0);
        pedido.setEstado("PENDIENTE");
        pedido.setFecha(LocalDateTime.now());

        Pedido guardado = pedidoRepository.save(pedido);
        guardado.setArchivoDisponible(archivos.guardar(guardado.getIdPedido(), archivo));
        eventos.publishEvent(new AvisosPedidoService.PedidoNuevo(guardado));
        return guardado;
    }

    /** Marca qué pedidos tienen archivo leyendo la carpeta una sola vez para toda la lista. */
    private List<Pedido> marcarArchivosDisponibles(List<Pedido> pedidos) {
        Set<Long> conArchivo = archivos.pedidosConArchivo();
        pedidos.forEach(pedido -> pedido.setArchivoDisponible(conArchivo.contains(pedido.getIdPedido())));
        return pedidos;
    }

    /** Nombre con el que lo subió el cliente; si no consta, el del disco. */
    private String nombreOriginal(Pedido pedido, Path ruta) {
        try {
            Object nombre = jsonMapper.readValue(pedido.getDetallesPedido(), Map.class).get("nombreArchivo");
            if (nombre instanceof String texto && !texto.isBlank()) {
                return texto;
            }
        } catch (RuntimeException ignored) {
            // Detalles antiguos o mal formados: se usa el nombre del disco.
        }
        return ruta.getFileName().toString();
    }

    /** Mapa ordenado a partir de pares clave, valor. Los textos nulos se guardan como "". */
    private static Map<String, Object> detalles(Object... claveValor) {
        Map<String, Object> mapa = new LinkedHashMap<>();
        for (int i = 0; i < claveValor.length; i += 2) {
            Object valor = claveValor[i + 1];
            mapa.put((String) claveValor[i], valor != null ? valor : "");
        }
        return mapa;
    }

    private static String texto(String valor) {
        return valor != null ? valor : "";
    }

    private static int positivo(Integer valor, int porDefecto) {
        return valor != null && valor > 0 ? valor : porDefecto;
    }
}
