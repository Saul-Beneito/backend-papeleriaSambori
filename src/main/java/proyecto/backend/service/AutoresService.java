package proyecto.backend.service;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Semaphore;
import java.util.stream.Collectors;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import proyecto.backend.model.LibroCatalogo;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * El scraper no trae el autor: se busca por ISBN la primera vez que un libro sale en pantalla y se
 * guarda en la base de datos. Primero en Open Library (gratis, sin clave, todos los libros de la página
 * en una sola consulta) y, si hay clave de Google Books en {@code GOOGLE_BOOKS_KEY}, después allí.
 * Si no se encuentra se guarda vacío para no volver a preguntar; si la API no responde se reintenta otro día.
 */
@Service
public class AutoresService {

    private static final Logger log = LoggerFactory.getLogger(AutoresService.class);
    private static final Duration ESPERA = Duration.ofSeconds(4);
    private static final int MAX_LARGO = 300;

    private final JdbcTemplate jdbc;
    private final JsonMapper json;
    private final String claveGoogle;
    /** Como mucho dos búsquedas de autores a la vez: si alguien pide muchas páginas seguidas, el resto se busca otro día. */
    private final Semaphore turnos = new Semaphore(2);
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(ESPERA)
            .followRedirects(HttpClient.Redirect.NORMAL).build();

    public AutoresService(JdbcTemplate jdbc, JsonMapper json, @Value("${app.google-books.key:}") String claveGoogle) {
        this.jdbc = jdbc;
        this.json = json;
        this.claveGoogle = claveGoogle;
    }

    /** Pone el autor a los libros que aún no lo tienen buscado. */
    public void completar(List<LibroCatalogo> libros) {
        List<LibroCatalogo> pendientes = libros.stream().filter(libro -> libro.getAutor() == null).toList();
        if (pendientes.isEmpty() || !turnos.tryAcquire()) {
            return;
        }
        try {
            buscar(pendientes);
        } finally {
            turnos.release();
        }
    }

    private void buscar(List<LibroCatalogo> pendientes) {
        Map<String, String> encontrados = openLibrary(pendientes.stream().map(LibroCatalogo::getIsbn).toList());
        if (encontrados == null) {
            return; // sin respuesta: se intentará en la próxima visita
        }
        if (!claveGoogle.isBlank()) {
            encontrados.putAll(googleBooks(pendientes.stream().map(LibroCatalogo::getIsbn)
                    .filter(isbn -> !encontrados.containsKey(isbn)).toList()));
        }
        for (LibroCatalogo libro : pendientes) {
            libro.setAutor(encontrados.getOrDefault(libro.getIsbn(), ""));
        }
        jdbc.batchUpdate("UPDATE catalogo_libros SET autor = ? WHERE isbn = ?",
                pendientes.stream().map(libro -> new Object[] {libro.getAutor(), libro.getIsbn()}).toList());
    }

    /** ISBN → autores, o null si la API no ha respondido. */
    private Map<String, String> openLibrary(List<String> isbns) {
        String claves = isbns.stream().map(isbn -> "ISBN:" + isbn).collect(Collectors.joining(","));
        String url = "https://openlibrary.org/api/books?format=json&jscmd=data&bibkeys="
                + URLEncoder.encode(claves, StandardCharsets.UTF_8);
        try {
            HttpResponse<String> respuesta = http.send(peticion(url), HttpResponse.BodyHandlers.ofString());
            if (respuesta.statusCode() != 200) {
                log.warn("Open Library respondió {} al buscar autores", respuesta.statusCode());
                return null;
            }
            return autoresOpenLibrary(json, respuesta.body());
        } catch (Exception e) {
            if (e instanceof InterruptedException) {
                Thread.currentThread().interrupt();
            }
            log.warn("No se pudo consultar Open Library: {}", e.toString());
            return null;
        }
    }

    private Map<String, String> googleBooks(List<String> isbns) {
        Map<String, CompletableFuture<String>> consultas = new HashMap<>();
        for (String isbn : isbns) {
            String url = "https://www.googleapis.com/books/v1/volumes?fields=items(volumeInfo/authors)&q=isbn:"
                    + isbn + "&key=" + URLEncoder.encode(claveGoogle, StandardCharsets.UTF_8);
            consultas.put(isbn, http.sendAsync(peticion(url), HttpResponse.BodyHandlers.ofString())
                    .thenApply(respuesta -> respuesta.statusCode() == 200 ? autoresGoogle(json, respuesta.body()) : null)
                    .exceptionally(error -> null));
        }
        Map<String, String> encontrados = new HashMap<>();
        consultas.forEach((isbn, consulta) -> {
            String autor = consulta.join();
            if (autor != null && !autor.isBlank()) {
                encontrados.put(isbn, autor);
            }
        });
        return encontrados;
    }

    private static HttpRequest peticion(String url) {
        return HttpRequest.newBuilder(URI.create(url)).timeout(ESPERA)
                .header("User-Agent", "PapeleriaSambori/1.0").GET().build();
    }

    /** Lee la respuesta de Open Library: {"ISBN:978...": {"authors": [{"name": "..."}]}}. */
    static Map<String, String> autoresOpenLibrary(JsonMapper json, String cuerpo) {
        Map<String, String> autores = new HashMap<>();
        for (Map.Entry<String, JsonNode> libro : json.readTree(cuerpo).properties()) {
            String nombres = nombres(libro.getValue().path("authors"), "name");
            if (!nombres.isBlank()) {
                autores.put(libro.getKey().replace("ISBN:", ""), nombres);
            }
        }
        return autores;
    }

    /** Lee la respuesta de Google Books: {"items": [{"volumeInfo": {"authors": ["..."]}}]}. */
    static String autoresGoogle(JsonMapper json, String cuerpo) {
        return nombres(json.readTree(cuerpo).path("items").path(0).path("volumeInfo").path("authors"), null);
    }

    /** Como mucho dos nombres: "Ana Pérez, Luis Gil y otros". */
    private static String nombres(JsonNode lista, String campo) {
        List<String> nombres = new ArrayList<>();
        for (JsonNode autor : lista) {
            String nombre = (campo == null ? autor : autor.path(campo)).asString("").strip();
            if (!nombre.isEmpty() && !nombres.contains(nombre)) {
                nombres.add(nombre);
            }
        }
        String texto = String.join(", ", nombres.subList(0, Math.min(2, nombres.size())))
                + (nombres.size() > 2 ? " y otros" : "");
        return texto.length() > MAX_LARGO ? texto.substring(0, MAX_LARGO) : texto;
    }
}
