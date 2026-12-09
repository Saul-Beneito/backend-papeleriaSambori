package proyecto.backend.service;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;

import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;

import proyecto.backend.dto.PaginaCatalogoDTO;
import proyecto.backend.model.LibroCatalogo;

/**
 * Búsqueda en el catálogo de la distribuidora: millones de libros, así que se pide a la base
 * de datos solo la página que se ve (20 libros) y se cuentan como mucho {@value #MAX_CONTADOS}.
 */
@Service
public class CatalogoService {

    public static final int POR_PAGINA = 20;
    /** Más allá de esto se pide afinar con los filtros: contar o saltar millones de filas es lento. */
    static final int MAX_CONTADOS = 10_000;
    private static final int MAX_PALABRAS = 6;
    private static final Pattern TRES_LETRAS_SEGUIDAS = Pattern.compile("[\\p{L}\\p{N}]{3}");
    private static final Set<String> IDIOMAS = Set.of("es", "en", "fr", "de", "it", "otro");

    private static final RowMapper<LibroCatalogo> FILA = (fila, numero) -> {
        LibroCatalogo libro = new LibroCatalogo(fila.getString("isbn"), fila.getString("titulo"),
                fila.getDouble("precio"), fila.getString("idioma"), fila.getString("imagen_url"),
                fila.getString("url_arnoia"));
        libro.setAutor(fila.getString("autor"));
        libro.setFicha(fila.getString("editorial"), fila.getString("coleccion"), fila.getObject("anio", Integer.class));
        return libro;
    };

    private final NamedParameterJdbcTemplate jdbc;
    private final AutoresService autores;

    public CatalogoService(NamedParameterJdbcTemplate jdbc, AutoresService autores) {
        this.jdbc = jdbc;
        this.autores = autores;
    }

    /**
     * Una página de resultados.
     *
     * @param texto  palabras del título, o un ISBN (con o sin guiones)
     * @param idioma es, en, fr, de, it u otro; vacío para todos
     * @param orden  titulo, precio-asc o precio-desc
     */
    public PaginaCatalogoDTO buscar(String texto, String idioma, Double precioMin, Double precioMax, String orden,
            int pagina) {
        List<String> condiciones = new ArrayList<>();
        MapSqlParameterSource parametros = new MapSqlParameterSource();

        String isbn = isbn(texto);
        if (isbn != null) {
            condiciones.add("isbn = :isbn");
            parametros.addValue("isbn", isbn);
        } else {
            List<String> palabras = palabras(texto);
            for (int i = 0; i < palabras.size(); i++) {
                condiciones.add("titulo ILIKE :palabra" + i + " ESCAPE '\\'");
                parametros.addValue("palabra" + i, "%" + escaparLike(palabras.get(i)) + "%");
            }
        }
        if (idioma != null && IDIOMAS.contains(idioma)) {
            condiciones.add("idioma = :idioma");
            parametros.addValue("idioma", idioma);
        }
        if (precioMin != null && precioMin > 0) {
            condiciones.add("precio >= :precioMin");
            parametros.addValue("precioMin", precioMin);
        }
        if (precioMax != null && precioMax > 0) {
            condiciones.add("precio <= :precioMax");
            parametros.addValue("precioMax", precioMax);
        }
        String donde = condiciones.isEmpty() ? "" : " WHERE " + String.join(" AND ", condiciones);

        long contados = jdbc.queryForObject("SELECT COUNT(*) FROM (SELECT 1 FROM catalogo_libros" + donde
                + " LIMIT " + (MAX_CONTADOS + 1) + ") encontrados", parametros, Long.class);
        boolean hayMas = contados > MAX_CONTADOS;
        long total = Math.min(contados, MAX_CONTADOS);
        int totalPaginas = (int) Math.max(1, (total + POR_PAGINA - 1) / POR_PAGINA);
        int actual = Math.min(Math.max(pagina, 1), totalPaginas);

        parametros.addValue("limite", POR_PAGINA);
        parametros.addValue("salto", (actual - 1) * POR_PAGINA);
        List<LibroCatalogo> libros = total == 0 ? List.of() : jdbc.query("SELECT * FROM catalogo_libros" + donde
                + " ORDER BY " + ordenSql(orden) + " LIMIT :limite OFFSET :salto", parametros, FILA);
        autores.completar(libros);
        return new PaginaCatalogoDTO(libros, actual, totalPaginas, total, hayMas);
    }

    public Optional<LibroCatalogo> porIsbn(String texto) {
        String isbn = isbn(texto);
        if (isbn == null) {
            return Optional.empty();
        }
        return jdbc.query("SELECT * FROM catalogo_libros WHERE isbn = :isbn",
                new MapSqlParameterSource("isbn", isbn), FILA).stream().findFirst();
    }

    /** Idioma aproximado por el grupo del ISBN (84 España, 0/1 y 979-8 inglés...). */
    public static String idioma(String isbn) {
        if (isbn.startsWith("97884")) {
            return "es";
        }
        if (isbn.startsWith("9780") || isbn.startsWith("9781") || isbn.startsWith("9798")) {
            return "en";
        }
        if (isbn.startsWith("9782") || isbn.startsWith("97910")) {
            return "fr";
        }
        if (isbn.startsWith("9783")) {
            return "de";
        }
        if (isbn.startsWith("97888") || isbn.startsWith("97912")) {
            return "it";
        }
        return "otro";
    }

    /** El texto como ISBN-13, si lo es (acepta guiones, espacios e ISBN-10). */
    static String isbn(String texto) {
        if (texto == null) {
            return null;
        }
        String limpio = texto.replaceAll("[\\s-]", "").toUpperCase(Locale.ROOT);
        if (limpio.matches("97[89]\\d{10}")) {
            return limpio;
        }
        if (limpio.matches("\\d{9}[\\dX]")) {
            String base = "978" + limpio.substring(0, 9);
            int suma = 0;
            for (int i = 0; i < 12; i++) {
                suma += (base.charAt(i) - '0') * (i % 2 == 0 ? 1 : 3);
            }
            return base + (10 - suma % 10) % 10;
        }
        return null;
    }

    static List<String> palabras(String texto) {
        if (texto == null || texto.isBlank()) {
            return List.of();
        }
        return List.of(texto.trim().split("\\s+")).stream()
                // El índice solo sirve con 3 letras o números seguidos. Las palabras cortas («el», «de») y las
                // de signos («...», «%%%») obligarían a recorrer los millones de títulos: se ignoran.
                .filter(palabra -> TRES_LETRAS_SEGUIDAS.matcher(palabra).find())
                .map(palabra -> palabra.length() > 60 ? palabra.substring(0, 60) : palabra)
                .limit(MAX_PALABRAS)
                .toList();
    }

    private static String escaparLike(String palabra) {
        return palabra.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }

    private static String ordenSql(String orden) {
        return switch (orden == null ? "" : orden) {
            case "precio-asc" -> "precio, isbn";
            case "precio-desc" -> "precio DESC, isbn";
            default -> "titulo_orden, isbn";
        };
    }
}
