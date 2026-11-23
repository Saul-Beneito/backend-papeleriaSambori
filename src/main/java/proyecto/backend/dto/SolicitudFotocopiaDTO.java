package proyecto.backend.dto;

/**
 * Opciones de una solicitud de fotocopias. Los campos que falten toman el valor por defecto
 * en el servicio (A4, 80 g, una cara, sin encuadernar, una copia...).
 */
public record SolicitudFotocopiaDTO(
        Long idCliente,
        String tipoFotocopia, // "Blanco y negro", "Color" o "Doble cara"
        String tamanoPapel,
        String gramaje,
        String caras,
        String encuadernado,
        Boolean plastificado,
        String paginasSeleccionadas,
        Integer diapositivasPorPagina,
        Integer numeroPaginas,
        Integer numeroCopias,
        String nombreArchivo,
        String observaciones,
        String notas) {
}
