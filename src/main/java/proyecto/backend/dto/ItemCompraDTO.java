package proyecto.backend.dto;

/** Producto y cantidad de una compra. El precio siempre sale del catálogo. */
public record ItemCompraDTO(Long idProducto, Integer cantidad) {
}
