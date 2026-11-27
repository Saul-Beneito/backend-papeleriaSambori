package proyecto.backend.dto;

/** Cambia el stock a un valor fijo (nuevoStock) o lo suma/resta (delta: -1 al vender, +10 al reponer). */
public record ActualizarStockDTO(Integer nuevoStock, Integer delta) {
}
