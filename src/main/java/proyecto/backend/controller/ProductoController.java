package proyecto.backend.controller;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import proyecto.backend.dto.ActualizarStockDTO;
import proyecto.backend.model.Producto;
import proyecto.backend.security.Publico;
import proyecto.backend.security.SoloAdmin;
import proyecto.backend.service.ProductoService;

import java.util.List;

@RestController
@RequestMapping("/api/productos")
public class ProductoController {

    private final ProductoService productoService;

    public ProductoController(ProductoService productoService) {
        this.productoService = productoService;
    }

    /**
     * Obtener listado de productos con filtros opcionales por categoría o término de búsqueda.
     */
    @Publico
    @GetMapping
    public ResponseEntity<List<Producto>> listarProductos(
            @RequestParam(required = false) String categoria,
            @RequestParam(required = false) String buscar) {
        return ResponseEntity.ok(productoService.listarProductos(categoria, buscar));
    }

    /**
     * Obtener el detalle de un producto por su ID.
     */
    @Publico
    @GetMapping("/{id}")
    public ResponseEntity<Producto> obtenerPorId(@PathVariable Long id) {
        return productoService.obtenerPorId(id)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    /**
     * Obtener todas las categorías distintas de productos.
     */
    @Publico
    @GetMapping("/categorias")
    public ResponseEntity<List<String>> listarCategorias() {
        return ResponseEntity.ok(productoService.listarCategorias());
    }

    /**
     * Buscar libros disponibles por título, autor o ISBN (conforme a la pantalla 'Pedir libros').
     */
    @Publico
    @GetMapping("/buscar-libros")
    public ResponseEntity<List<Producto>> buscarLibros(@RequestParam(defaultValue = "") String termino) {
        return ResponseEntity.ok(productoService.buscarLibros(termino));
    }

    /**
     * Crear un nuevo producto en el catálogo / inventario (Panel de administración).
     */
    @SoloAdmin
    @PostMapping
    public ResponseEntity<Producto> crearProducto(@RequestBody Producto producto) {
        if (producto.getNombre() == null || producto.getPrecio() == null) {
            return ResponseEntity.badRequest().build();
        }
        producto.setIdProducto(null);
        Producto guardado = productoService.crearProducto(producto);
        return ResponseEntity.status(HttpStatus.CREATED).body(guardado);
    }

    /**
     * Actualizar los datos de un producto existente.
     */
    @SoloAdmin
    @PutMapping("/{id}")
    public ResponseEntity<Producto> actualizarProducto(@PathVariable Long id, @RequestBody Producto datos) {
        return productoService.actualizarProducto(id, datos)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    /**
     * Actualizar únicamente el stock de un producto (control de inventario).
     */
    @SoloAdmin
    @PatchMapping("/{id}/stock")
    public ResponseEntity<Producto> actualizarStock(@PathVariable Long id, @RequestBody ActualizarStockDTO dto) {
        return productoService.actualizarStock(id, dto)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    /**
     * Eliminar un producto del catálogo.
     */
    @SoloAdmin
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> eliminarProducto(@PathVariable Long id) {
        if (!productoService.eliminarProducto(id)) {
            return ResponseEntity.notFound().build();
        }
        return ResponseEntity.noContent().build();
    }
}
