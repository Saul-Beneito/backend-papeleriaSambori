package proyecto.backend.dto;

public class SolicitudFotografiaDTO {
    private Long idCliente;
    private String tamano; // "10x15", "13x18", "15x20", "A4", "A3"
    private String acabado; // "brillo", "mate"
    private Integer numeroCopias;
    private String nombreArchivo;
    private String observaciones;
    private String notas;
    private byte[] archivoContenido;
    private String archivoContentType;

    public SolicitudFotografiaDTO() {
        this.tamano = "10x15";
        this.acabado = "brillo";
        this.numeroCopias = 1;
    }

    public SolicitudFotografiaDTO(Long idCliente, String tamano, String acabado, Integer numeroCopias, String nombreArchivo) {
        this.idCliente = idCliente;
        this.tamano = tamano != null ? tamano : "10x15";
        this.acabado = acabado != null ? acabado : "brillo";
        this.numeroCopias = numeroCopias != null && numeroCopias > 0 ? numeroCopias : 1;
        this.nombreArchivo = nombreArchivo;
    }

    public Long getIdCliente() {
        return idCliente;
    }

    public void setIdCliente(Long idCliente) {
        this.idCliente = idCliente;
    }

    public String getTamano() {
        return tamano;
    }

    public void setTamano(String tamano) {
        this.tamano = tamano;
    }

    public String getAcabado() {
        return acabado;
    }

    public void setAcabado(String acabado) {
        this.acabado = acabado;
    }

    public Integer getNumeroCopias() {
        return numeroCopias;
    }

    public void setNumeroCopias(Integer numeroCopias) {
        this.numeroCopias = numeroCopias;
    }

    public String getNombreArchivo() {
        return nombreArchivo;
    }

    public void setNombreArchivo(String nombreArchivo) {
        this.nombreArchivo = nombreArchivo;
    }

    public String getObservaciones() {
        return observaciones;
    }

    public void setObservaciones(String observaciones) {
        this.observaciones = observaciones;
    }

    public String getNotas() {
        return notas;
    }

    public void setNotas(String notas) {
        this.notas = notas;
    }

    public byte[] getArchivoContenido() {
        return archivoContenido;
    }

    public void setArchivoContenido(byte[] archivoContenido) {
        this.archivoContenido = archivoContenido;
    }

    public String getArchivoContentType() {
        return archivoContentType;
    }

    public void setArchivoContentType(String archivoContentType) {
        this.archivoContentType = archivoContentType;
    }
}

