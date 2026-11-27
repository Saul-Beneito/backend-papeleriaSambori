package proyecto.backend.dto;

public record SolicitudFotografiaDTO(
        Long idCliente,
        String tipoImpresion,
        String tamano,
        String acabado, // "brillo" o "mate"
        Integer numeroCopias,
        String observaciones,
        String notas) {
}
