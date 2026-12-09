package proyecto.backend.service;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.HashSet;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/**
 * Guarda en disco los archivos adjuntos de los pedidos, en
 * {@code <UPLOADS_DIR>/pedidos/pedido-<id>-<nombre>}. En local es la carpeta {@code uploads}; en Google
 * Cloud, un bucket de Cloud Storage montado como carpeta.
 */
@Service
public class ArchivoPedidoService {

    private static final Logger log = LoggerFactory.getLogger(ArchivoPedidoService.class);
    private static final Pattern NOMBRE_EN_DISCO = Pattern.compile("^pedido-(\\d+)-.+");

    private final Path directorio;

    public ArchivoPedidoService(@Value("${app.uploads.dir:uploads}") String carpeta) {
        this.directorio = Paths.get(carpeta, "pedidos").toAbsolutePath().normalize();
    }

    /** Lanza {@link IllegalArgumentException} si el archivo no tiene una de las extensiones permitidas. */
    public void validarExtension(ArchivoAdjunto archivo, Set<String> permitidas, String mensajeError) {
        if (archivo != null && !archivo.estaVacio() && !permitidas.contains(archivo.extension())) {
            throw new IllegalArgumentException(mensajeError);
        }
    }

    /**
     * Guarda el archivo del pedido. Devuelve false si el pedido no lleva archivo y lanza
     * {@link UncheckedIOException} si no se puede guardar, para que el pedido no se cree sin él.
     */
    public boolean guardar(Long idPedido, ArchivoAdjunto archivo) {
        if (archivo == null || archivo.estaVacio()) {
            return false;
        }
        String nombre = archivo.nombre() != null ? Paths.get(archivo.nombre()).getFileName().toString() : "archivo";
        String nombreSeguro = nombre.replaceAll("[^a-zA-Z0-9._-]", "_");
        try {
            Files.createDirectories(directorio);
            Files.write(directorio.resolve("pedido-" + idPedido + "-" + nombreSeguro), archivo.contenido());
            return true;
        } catch (IOException exception) {
            log.error("No se pudo guardar el archivo del pedido {}", idPedido, exception);
            eliminar(idPedido); // por si se llegó a escribir una parte
            throw new UncheckedIOException(exception);
        }
    }

    public Optional<Path> buscar(Long idPedido) {
        if (idPedido == null || !Files.isDirectory(directorio)) {
            return Optional.empty();
        }
        try (DirectoryStream<Path> archivos = Files.newDirectoryStream(directorio, "pedido-" + idPedido + "-*")) {
            for (Path archivo : archivos) {
                if (Files.isRegularFile(archivo)) {
                    return Optional.of(archivo);
                }
            }
        } catch (IOException exception) {
            log.warn("No se pudo buscar el archivo del pedido {}: {}", idPedido, exception.getMessage());
        }
        return Optional.empty();
    }

    /** Ids de todos los pedidos que tienen archivo, leyendo la carpeta una sola vez. */
    public Set<Long> pedidosConArchivo() {
        Set<Long> ids = new HashSet<>();
        if (!Files.isDirectory(directorio)) {
            return ids;
        }
        try (DirectoryStream<Path> archivos = Files.newDirectoryStream(directorio, "pedido-*")) {
            for (Path archivo : archivos) {
                Matcher matcher = NOMBRE_EN_DISCO.matcher(archivo.getFileName().toString());
                if (matcher.matches() && Files.isRegularFile(archivo)) {
                    ids.add(Long.valueOf(matcher.group(1)));
                }
            }
        } catch (IOException exception) {
            log.warn("No se pudo leer la carpeta de archivos de pedidos: {}", exception.getMessage());
        }
        return ids;
    }

    public void eliminar(Long idPedido) {
        if (idPedido == null || !Files.isDirectory(directorio)) {
            return;
        }
        try (DirectoryStream<Path> archivos = Files.newDirectoryStream(directorio, "pedido-" + idPedido + "-*")) {
            for (Path archivo : archivos) {
                Files.deleteIfExists(archivo);
            }
        } catch (IOException exception) {
            log.warn("No se pudo borrar el archivo del pedido {}: {}", idPedido, exception.getMessage());
        }
    }
}
