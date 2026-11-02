package proyecto.backend.dto;

public class SolicitudFotocopiaDTO {
    private Long idCliente;
    private String tipoFotocopia; // "Blanco y negro", "Color", "Doble cara"
    private Integer numeroPaginas;
    private Integer numeroCopias;
    private String nombreArchivo;
    private String observaciones;
    private String notas;
    private byte[] archivoContenido;
    private String archivoContentType;

    public SolicitudFotocopiaDTO() {
        this.numeroPaginas = 1;
        this.numeroCopias = 1;
    }

    public SolicitudFotocopiaDTO(Long idCliente, String tipoFotocopia, Integer numeroPaginas, Integer numeroCopias, String nombreArchivo, String observaciones) {
        this.idCliente = idCliente;
        this.tipoFotocopia = tipoFotocopia;
        this.numeroPaginas = numeroPaginas != null ? numeroPaginas : 1;
        this.numeroCopias = numeroCopias != null ? numeroCopias : 1;
        this.nombreArchivo = nombreArchivo;
        this.observaciones = observaciones;
    }

    public Long getIdCliente() {
        return idCliente;
    }

    public void setIdCliente(Long idCliente) {
        this.idCliente = idCliente;
    }

    public String getTipoFotocopia() {
        return tipoFotocopia;
    }

    public void setTipoFotocopia(String tipoFotocopia) {
        this.tipoFotocopia = tipoFotocopia;
    }

    public Integer getNumeroPaginas() {
        return numeroPaginas;
    }

    public void setNumeroPaginas(Integer numeroPaginas) {
        this.numeroPaginas = numeroPaginas;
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
