package proyecto.backend.config;

import java.io.BufferedReader;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.jdbc.core.ConnectionCallback;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import proyecto.backend.service.CatalogoService;

/**
 * Carga en la tabla {@code catalogo_libros} el CSV del scraper (Titulo;ISBN;PVP;Imagen;URL y, desde que
 * el scraper los guarda, Autor;Editorial;Coleccion;Anio) y
 * termina. Solo se activa al arrancar con {@code --catalogo.importar=ruta.csv}
 * (lo hace {@code importar-catalogo.bat}). Sustituye el catálogo anterior.
 */
@Component
@ConditionalOnProperty(name = "catalogo.importar")
public class ImportadorCatalogo implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(ImportadorCatalogo.class);
    private static final int LOTE = 5000;
    private static final String[] INDICES = {
        "CREATE INDEX catalogo_titulo ON catalogo_libros (titulo_orden, isbn)",
        "CREATE INDEX catalogo_precio ON catalogo_libros (precio, isbn)",
        "CREATE INDEX catalogo_idioma_titulo ON catalogo_libros (idioma, titulo_orden, isbn)",
        "CREATE INDEX catalogo_idioma_precio ON catalogo_libros (idioma, precio, isbn)",
        "CREATE INDEX catalogo_titulo_trgm ON catalogo_libros USING gin (titulo gin_trgm_ops)",
    };

    private final JdbcTemplate jdbc;
    private final ConfigurableApplicationContext contexto;
    private final String ruta;
    private boolean postgres;

    public ImportadorCatalogo(JdbcTemplate jdbc, ConfigurableApplicationContext contexto,
            @Value("${catalogo.importar}") String ruta) {
        this.jdbc = jdbc;
        this.contexto = contexto;
        this.ruta = ruta;
    }

    @Override
    public void run(ApplicationArguments argumentos) throws IOException {
        Path archivo = Path.of(ruta).toAbsolutePath();
        if (!Files.isRegularFile(archivo)) {
            throw new IllegalStateException("No encuentro el archivo del catálogo: " + archivo);
        }
        log.info("Importando el catálogo desde {}", archivo);
        postgres = jdbc.execute((ConnectionCallback<Boolean>) conexion ->
                conexion.getMetaData().getDatabaseProductName().toLowerCase().contains("postgres"));
        if (postgres) {
            jdbc.execute("CREATE EXTENSION IF NOT EXISTS pg_trgm");
        }
        jdbc.execute("TRUNCATE TABLE catalogo_libros");
        for (String indice : INDICES) {
            jdbc.execute("DROP INDEX IF EXISTS " + indice.split(" ")[2]);
        }

        long leidos = 0;
        long descartados = 0;
        List<Object[]> lote = new ArrayList<>(LOTE);
        try (BufferedReader lector = Files.newBufferedReader(archivo, StandardCharsets.UTF_8)) {
            lector.readLine(); // cabecera
            String linea;
            while ((linea = lector.readLine()) != null) {
                leidos++;
                Object[] fila = fila(linea);
                if (fila == null) {
                    descartados++;
                    continue;
                }
                lote.add(fila);
                if (lote.size() == LOTE) {
                    guardar(lote);
                }
                if (leidos % 500_000 == 0) {
                    log.info("{} líneas leídas...", leidos);
                }
            }
        }
        guardar(lote);

        log.info("Creando índices (puede tardar unos minutos)...");
        for (String indice : INDICES) {
            if (postgres || !indice.contains("gin")) { // el índice de búsqueda por palabras es de PostgreSQL
                jdbc.execute(indice);
            }
        }
        if (postgres) {
            jdbc.execute("ANALYZE catalogo_libros");
        }
        Long total = jdbc.queryForObject("SELECT COUNT(*) FROM catalogo_libros", Long.class);
        log.info("Catálogo importado: {} libros ({} líneas descartadas por datos incompletos o ilegibles).",
                total, descartados);
        System.exit(SpringApplication.exit(contexto, () -> 0));
    }

    private void guardar(List<Object[]> lote) {
        if (!lote.isEmpty()) {
            jdbc.batchUpdate("INSERT INTO catalogo_libros (isbn, titulo, precio, idioma, imagen_url, url_arnoia, titulo_orden, "
                    + "autor, editorial, coleccion, anio) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)" + (postgres ? " ON CONFLICT (isbn) DO NOTHING" : ""), lote);
            lote.clear();
        }
    }

    /** Una línea válida como fila de la tabla, o null si hay que descartarla. */
    public static Object[] fila(String linea) {
        List<String> campos = campos(linea);
        if (campos.size() != 5 && campos.size() != 9) {
            return null;
        }
        boolean conFicha = campos.size() == 9;
        String titulo = campos.get(0).strip();
        String isbn = campos.get(1).strip();
        // "??" es texto que el scraper no pudo leer (alfabetos no latinos)
        if (titulo.isEmpty() || titulo.contains("??") || !titulo.matches(".*[\\p{L}\\p{N}].*")
                || !isbn.matches("97[89]\\d{10}")) {
            return null;
        }
        titulo = signosDeApertura(titulo);
        double precio;
        try {
            precio = Double.parseDouble(campos.get(2).strip().replace(',', '.'));
        } catch (NumberFormatException e) {
            return null;
        }
        if (!(precio > 0 && precio < 100_000)) {
            return null;
        }
        String imagen = campos.get(3).strip();
        String url = campos.get(4).strip();
        titulo = titulo.length() > 500 ? titulo.substring(0, 500) : titulo;
        return new Object[] {
            isbn,
            titulo,
            precio,
            CatalogoService.idioma(isbn),
            enlace(imagen),
            enlace(url),
            tituloParaOrdenar(titulo),
            conFicha ? autores(campos.get(5)) : null,
            conFicha ? texto(campos.get(6), 150) : null,
            conFicha ? texto(campos.get(7), 200) : null,
            conFicha && campos.get(8).strip().matches("[0-9]{4}") ? Integer.valueOf(campos.get(8).strip()) : null,
        };
    }

    /**
     * "HERNÁNDEZ GARRIDO, RAÚL" → "Raúl Hernández Garrido"; varios autores separados por ";" o "/".
     * Vacío → null, para que la web lo busque en Open Library.
     */
    public static String autores(String texto) {
        List<String> nombres = new ArrayList<>();
        for (String autor : texto.split("[;/]")) {
            String limpio = autor.strip();
            int coma = limpio.indexOf(',');
            if (coma > 0 && limpio.indexOf(',', coma + 1) < 0) {
                limpio = (limpio.substring(coma + 1).strip() + " " + limpio.substring(0, coma).strip()).strip();
            }
            if (!limpio.isEmpty()) {
                nombres.add(mayusculasDeNombre(limpio));
            }
        }
        if (nombres.isEmpty()) {
            return null;
        }
        String todos = String.join(", ", nombres.subList(0, Math.min(2, nombres.size())))
                + (nombres.size() > 2 ? " y otros" : "");
        return todos.length() > 300 ? todos.substring(0, 300) : todos;
    }

    /** Editorial y colección: "EDICIONES INVASORAS" → "Ediciones Invasoras". */
    public static String texto(String valor, int maximo) {
        String limpio = mayusculasDeNombre(valor.strip());
        return limpio.isEmpty() ? null : limpio.length() > maximo ? limpio.substring(0, maximo) : limpio;
    }

    /** Solo cambia lo que está todo en mayúsculas; "de", "la", "y"... quedan en minúscula. */
    static String mayusculasDeNombre(String texto) {
        if (!texto.equals(texto.toUpperCase(Locale.ROOT)) || texto.matches("[^ ]{1,4}")) {
            return texto; // ya está bien escrito, o son siglas como "SM" o "RBA"
        }
        StringBuilder resultado = new StringBuilder();
        for (String palabra : texto.toLowerCase(Locale.ROOT).split(" ")) {
            if (palabra.isEmpty()) {
                continue;
            }
            boolean menor = resultado.length() > 0
                    && List.of("de", "del", "la", "las", "los", "el", "y", "e", "o", "en", "a").contains(palabra);
            resultado.append(resultado.isEmpty() ? "" : " ")
                    .append(menor ? palabra : Character.toUpperCase(palabra.charAt(0)) + palabra.substring(1));
        }
        return resultado.toString();
    }

    /** Sin tildes, en minúsculas y sin los signos y espacios del principio, para ordenar por título. */
    public static String tituloParaOrdenar(String titulo) {
        String sinTildes = Normalizer.normalize(titulo, Normalizer.Form.NFD).replaceAll("\\p{M}", "");
        return sinTildes.toLowerCase(Locale.ROOT).replaceFirst("^[^\\p{L}\\p{N}]+", "");
    }

    /** El scraper guardó "¡" y "¿" iniciales como "!" y "?": "!NO QUIERO!" pasa a "¡NO QUIERO!". */
    static String signosDeApertura(String titulo) {
        if (titulo.length() > 2 && titulo.charAt(0) == '!' && titulo.charAt(1) != '!' && titulo.indexOf('!', 1) > 0) {
            return "¡" + titulo.substring(1);
        }
        if (titulo.length() > 2 && titulo.charAt(0) == '?' && titulo.charAt(1) != '?' && titulo.indexOf('?', 1) > 0) {
            return "¿" + titulo.substring(1);
        }
        return titulo;
    }

    private static String enlace(String texto) {
        return texto.startsWith("https://") && texto.length() <= 400 ? texto : null;
    }

    /** Separa por ";" respetando los campos entre comillas (con "" como comilla escapada). */
    public static List<String> campos(String linea) {
        List<String> campos = new ArrayList<>(5);
        StringBuilder actual = new StringBuilder();
        boolean entreComillas = false;
        for (int i = 0; i < linea.length(); i++) {
            char c = linea.charAt(i);
            if (entreComillas) {
                if (c == '"' && i + 1 < linea.length() && linea.charAt(i + 1) == '"') {
                    actual.append('"');
                    i++;
                } else if (c == '"') {
                    entreComillas = false;
                } else {
                    actual.append(c);
                }
            } else if (c == '"' && actual.isEmpty()) {
                entreComillas = true;
            } else if (c == ';') {
                campos.add(actual.toString());
                actual.setLength(0);
            } else {
                actual.append(c);
            }
        }
        campos.add(actual.toString());
        return campos;
    }
}
