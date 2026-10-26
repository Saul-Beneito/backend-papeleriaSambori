package proyecto.backend.dto;

public class SolicitudLibroDTO {
    private Long idCliente;
    private String titulo;
    private String autor;
    private String isbn;
    private String notas;
    private Double precioEstimado;

    public SolicitudLibroDTO() {
    }

    public SolicitudLibroDTO(Long idCliente, String titulo, String autor, String isbn, String notas, Double precioEstimado) {
        this.idCliente = idCliente;
        this.titulo = titulo;
        this.autor = autor;
        this.isbn = isbn;
        this.notas = notas;
        this.precioEstimado = precioEstimado;
    }

    public Long getIdCliente() {
        return idCliente;
    }

    public void setIdCliente(Long idCliente) {
        this.idCliente = idCliente;
    }

    public String getTitulo() {
        return titulo;
    }

    public void setTitulo(String titulo) {
        this.titulo = titulo;
    }

    public String getAutor() {
        return autor;
    }

    public void setAutor(String autor) {
        this.autor = autor;
    }

    public String getIsbn() {
        return isbn;
    }

    public void setIsbn(String isbn) {
        this.isbn = isbn;
    }

    public String getNotas() {
        return notas;
    }

    public void setNotas(String notas) {
        this.notas = notas;
    }

    public Double getPrecioEstimado() {
        return precioEstimado;
    }

    public void setPrecioEstimado(Double precioEstimado) {
        this.precioEstimado = precioEstimado;
    }
}
