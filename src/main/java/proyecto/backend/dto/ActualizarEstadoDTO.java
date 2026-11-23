package proyecto.backend.dto;

/** Nuevo estado: PENDIENTE, EN_PROCESO, LISTO, ENTREGADO o CANCELADO. */
public record ActualizarEstadoDTO(String nuevoEstado) {
}
