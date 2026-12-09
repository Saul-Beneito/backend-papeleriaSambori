package proyecto.backend.dto;

import java.util.List;

import proyecto.backend.model.LibroCatalogo;

/**
 * Una página del catálogo. {@code hayMas} indica que hay más resultados de los que se cuentan
 * ({@code total} se queda en el máximo): la web pide entonces afinar la búsqueda.
 */
public record PaginaCatalogoDTO(List<LibroCatalogo> libros, int pagina, int totalPaginas, long total, boolean hayMas) {
}
