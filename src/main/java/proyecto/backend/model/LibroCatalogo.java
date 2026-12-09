package proyecto.backend.model;

import com.fasterxml.jackson.annotation.JsonIgnore;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * Libro del catálogo de la distribuidora (Arnoia), cargado desde el archivo del scraper con
 * {@code importar-catalogo.bat}. No es un producto de la tienda: se encarga cuando un cliente lo pide.
 * Los índices los crea el importador, después de cargar los datos.
 */
@Entity
@Table(name = "catalogo_libros")
public class LibroCatalogo {

    @Id
    @Column(name = "isbn", length = 13)
    private String isbn;

    @Column(name = "titulo", nullable = false, length = 500)
    private String titulo;

    @Column(name = "precio", nullable = false)
    private Double precio;

    /** Título para ordenar: sin tildes, en minúsculas y sin signos delante ("¡Hola!" → "hola!"). */
    @JsonIgnore
    @Column(name = "titulo_orden", nullable = false, length = 500)
    private String tituloOrden = "";

    /** Autores, buscados por ISBN la primera vez que se muestra. null: sin buscar; vacío: no se encontró. */
    @Column(name = "autor", length = 300)
    private String autor;

    @Column(name = "editorial", length = 150)
    private String editorial;

    @Column(name = "coleccion", length = 200)
    private String coleccion;

    /** Año de edición. */
    @Column(name = "anio")
    private Integer anio;

    /** Idioma aproximado según el prefijo del ISBN: es, en, fr, de, it u otro. */
    @Column(name = "idioma", nullable = false, length = 5)
    private String idioma;

    /** Portada que guardó el scraper. La web la usa si la API de portadas no tiene una. */
    @Column(name = "imagen_url", length = 400)
    private String imagenUrl;

    /** Ficha en la web de Arnoia, para que la tienda sepa dónde pedirlo. */
    @JsonIgnore
    @Column(name = "url_arnoia", length = 400)
    private String urlArnoia;

    public LibroCatalogo() {
    }

    public LibroCatalogo(String isbn, String titulo, Double precio, String idioma, String imagenUrl, String urlArnoia) {
        this.isbn = isbn;
        this.titulo = titulo;
        this.precio = precio;
        this.idioma = idioma;
        this.imagenUrl = imagenUrl;
        this.urlArnoia = urlArnoia;
    }

    public String getIsbn() {
        return isbn;
    }

    public String getTitulo() {
        return titulo;
    }

    public Double getPrecio() {
        return precio;
    }

    public String getAutor() {
        return autor;
    }

    public void setAutor(String autor) {
        this.autor = autor;
    }

    public String getEditorial() {
        return editorial;
    }

    public String getColeccion() {
        return coleccion;
    }

    public Integer getAnio() {
        return anio;
    }

    public void setFicha(String editorial, String coleccion, Integer anio) {
        this.editorial = editorial;
        this.coleccion = coleccion;
        this.anio = anio;
    }

    public String getIdioma() {
        return idioma;
    }

    public String getImagenUrl() {
        return imagenUrl;
    }

    public String getUrlArnoia() {
        return urlArnoia;
    }
}
