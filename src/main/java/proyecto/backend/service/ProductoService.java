package proyecto.backend.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import proyecto.backend.dto.ActualizarStockDTO;
import proyecto.backend.model.Producto;
import proyecto.backend.repository.ProductoRepository;

import java.util.List;
import java.util.Optional;

@Service
public class ProductoService {

    private final ProductoRepository productoRepository;

    public ProductoService(ProductoRepository productoRepository) {
        this.productoRepository = productoRepository;
    }

    @Transactional(readOnly = true)
    public List<Producto> listarProductos(String categoria, String buscar) {
        if (buscar != null && !buscar.isBlank()) {
            return productoRepository.findByNombreContainingIgnoreCaseOrDescripcionContainingIgnoreCase(buscar, buscar);
        }
        if (categoria != null && !categoria.isBlank()) {
            return productoRepository.findByCategoriaIgnoreCase(categoria);
        }
        return productoRepository.findAll();
    }

    @Transactional(readOnly = true)
    public Optional<Producto> obtenerPorId(Long id) {
        return productoRepository.findById(id);
    }

    @Transactional(readOnly = true)
    public List<String> listarCategorias() {
        return productoRepository.findDistinctCategorias();
    }

    @Transactional(readOnly = true)
    public List<Producto> buscarLibros(String termino) {
        if (termino == null || termino.isBlank()) {
            return productoRepository.findByCategoriaIgnoreCase("Libros");
        }
        return productoRepository.buscarLibros(termino);
    }

    @Transactional
    public Producto crearProducto(Producto producto) {
        if (producto.getStock() == null) {
            producto.setStock(0);
        }
        return productoRepository.save(producto);
    }

    @Transactional
    public Optional<Producto> actualizarProducto(Long id, Producto datos) {
        Optional<Producto> existenteOpt = productoRepository.findById(id);
        if (existenteOpt.isEmpty()) {
            return Optional.empty();
        }

        Producto producto = existenteOpt.get();
        if (datos.getNombre() != null) producto.setNombre(datos.getNombre());
        if (datos.getDescripcion() != null) producto.setDescripcion(datos.getDescripcion());
        if (datos.getPrecio() != null) producto.setPrecio(datos.getPrecio());
        if (datos.getStock() != null) producto.setStock(datos.getStock());
        if (datos.getCategoria() != null) producto.setCategoria(datos.getCategoria());
        if (datos.getAutor() != null) producto.setAutor(datos.getAutor());
        if (datos.getIsbn() != null) producto.setIsbn(datos.getIsbn());

        return Optional.of(productoRepository.save(producto));
    }

    @Transactional
    public Optional<Producto> actualizarStock(Long id, ActualizarStockDTO dto) {
        Optional<Producto> existenteOpt = productoRepository.findById(id);
        if (existenteOpt.isEmpty()) {
            return Optional.empty();
        }

        Producto producto = existenteOpt.get();
        if (dto.getNuevoStock() != null) {
            producto.setStock(Math.max(0, dto.getNuevoStock()));
        } else if (dto.getDelta() != null) {
            int actual = producto.getStock() != null ? producto.getStock() : 0;
            producto.setStock(Math.max(0, actual + dto.getDelta()));
        }

        return Optional.of(productoRepository.save(producto));
    }

    @Transactional
    public boolean eliminarProducto(Long id) {
        if (!productoRepository.existsById(id)) {
            return false;
        }
        productoRepository.deleteById(id);
        return true;
    }
}

