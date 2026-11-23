package proyecto.backend.dto;

/**
 * Encargo de un libro. Con idProducto se toma el libro del catálogo (título, autor, ISBN y precio);
 * sin él, es un encargo libre por título que la tienda presupuesta después.
 */
public record SolicitudLibroDTO(Long idCliente, Long idProducto, String titulo, String autor, String isbn, String notas) {
}
