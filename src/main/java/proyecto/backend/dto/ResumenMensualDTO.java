package proyecto.backend.dto;

public class ResumenMensualDTO {
    private Integer mes;
    private Integer anio;
    private String nombreMes;
    private Double ventasDelMes;
    private Long totalPedidos;
    private Double ingresos;
    private Double gastos;
    private Double beneficio;

    public ResumenMensualDTO() {
    }

    public ResumenMensualDTO(Integer mes, Integer anio, String nombreMes, Double ventasDelMes, Long totalPedidos, Double ingresos, Double gastos, Double beneficio) {
        this.mes = mes;
        this.anio = anio;
        this.nombreMes = nombreMes;
        this.ventasDelMes = ventasDelMes;
        this.totalPedidos = totalPedidos;
        this.ingresos = ingresos;
        this.gastos = gastos;
        this.beneficio = beneficio;
    }

    public Integer getMes() {
        return mes;
    }

    public void setMes(Integer mes) {
        this.mes = mes;
    }

    public Integer getAnio() {
        return anio;
    }

    public void setAnio(Integer anio) {
        this.anio = anio;
    }

    public String getNombreMes() {
        return nombreMes;
    }

    public void setNombreMes(String nombreMes) {
        this.nombreMes = nombreMes;
    }

    public Double getVentasDelMes() {
        return ventasDelMes;
    }

    public void setVentasDelMes(Double ventasDelMes) {
        this.ventasDelMes = ventasDelMes;
    }

    public Long getTotalPedidos() {
        return totalPedidos;
    }

    public void setTotalPedidos(Long totalPedidos) {
        this.totalPedidos = totalPedidos;
    }

    public Double getIngresos() {
        return ingresos;
    }

    public void setIngresos(Double ingresos) {
        this.ingresos = ingresos;
    }

    public Double getGastos() {
        return gastos;
    }

    public void setGastos(Double gastos) {
        this.gastos = gastos;
    }

    public Double getBeneficio() {
        return beneficio;
    }

    public void setBeneficio(Double beneficio) {
        this.beneficio = beneficio;
    }
}

