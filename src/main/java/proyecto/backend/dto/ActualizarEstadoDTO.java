package proyecto.backend.dto;

public class ActualizarEstadoDTO {
    private String nuevoEstado; // PENDIENTE, EN_PROCESO, LISTO, ENTREGADO, CANCELADO

    public ActualizarEstadoDTO() {
    }

    public ActualizarEstadoDTO(String nuevoEstado) {
        this.nuevoEstado = nuevoEstado;
    }

    public String getNuevoEstado() {
        return nuevoEstado;
    }

    public void setNuevoEstado(String nuevoEstado) {
        this.nuevoEstado = nuevoEstado;
    }
}

