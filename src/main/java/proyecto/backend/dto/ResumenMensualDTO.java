package proyecto.backend.dto;

public record ResumenMensualDTO(
        Integer mes,
        Integer anio,
        String nombreMes,
        Double ventasDelMes,
        Long totalPedidos,
        Double ingresos,
        Double gastos,
        Double beneficio) {
}
