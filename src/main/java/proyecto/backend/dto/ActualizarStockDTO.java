package proyecto.backend.dto;

public class ActualizarStockDTO {
    private Integer nuevoStock;
    private Integer delta; // Para sumar o restar (ej: -1 al vender, +10 al reponer)

    public ActualizarStockDTO() {
    }

    public ActualizarStockDTO(Integer nuevoStock, Integer delta) {
        this.nuevoStock = nuevoStock;
        this.delta = delta;
    }

    public Integer getNuevoStock() {
        return nuevoStock;
    }

    public void setNuevoStock(Integer nuevoStock) {
        this.nuevoStock = nuevoStock;
    }

    public Integer getDelta() {
        return delta;
    }

    public void setDelta(Integer delta) {
        this.delta = delta;
    }
}

