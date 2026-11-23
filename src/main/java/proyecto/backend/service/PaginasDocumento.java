package proyecto.backend.service;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.springframework.stereotype.Component;

/**
 * Interpreta selecciones de páginas como "1,3-5,8" y las comprueba contra el documento real.
 * Los Word y Writer se convierten antes a PDF con LibreOffice ({@code soffice}).
 */
@Component
public class PaginasDocumento {

    private static final Set<String> EXTENSIONES_CONVERTIBLES = Set.of("doc", "docx", "odt");
    private static final int MAX_PAGINAS_POR_RANGO = 10_000;
    private static final int SEGUNDOS_MAXIMOS_CONVERSION = 30;

    private record Rango(int inicio, int fin) {
    }

    /** Número de páginas distintas de la selección, o 0 si está vacía. */
    public int contar(String seleccion) {
        Set<Integer> paginas = new HashSet<>();
        for (Rango rango : rangos(seleccion)) {
            for (int pagina = rango.inicio(); pagina <= rango.fin(); pagina++) {
                paginas.add(pagina);
            }
        }
        return paginas.size();
    }

    /** Comprueba que ninguna página seleccionada supera las que tiene el documento. */
    public void validarContraDocumento(String seleccion, ArchivoAdjunto archivo) {
        List<Rango> rangos = rangos(seleccion);
        if (rangos.isEmpty()) {
            return;
        }
        if (archivo == null || archivo.estaVacio()) {
            throw new IllegalArgumentException("No se ha recibido ningún archivo para validar las páginas.");
        }
        int paginaMaxima = rangos.stream().mapToInt(Rango::fin).max().orElse(0);
        int totalPaginas = paginasDe(archivo);
        if (paginaMaxima > totalPaginas) {
            throw new IllegalArgumentException(
                    "El PDF tiene " + totalPaginas + " páginas y se ha solicitado la página " + paginaMaxima + ".");
        }
    }

    private List<Rango> rangos(String seleccion) {
        List<Rango> rangos = new ArrayList<>();
        if (seleccion == null || seleccion.isBlank()) {
            return rangos;
        }
        for (String parte : seleccion.split(",")) {
            String elemento = parte.trim();
            if (!elemento.matches("\\d+(\\s*-\\s*\\d+)?")) {
                throw new IllegalArgumentException("Formato de páginas no válido: " + seleccion);
            }
            String[] extremos = elemento.split("\\s*-\\s*");
            int inicio = Integer.parseInt(extremos[0]);
            int fin = extremos.length == 1 ? inicio : Integer.parseInt(extremos[1]);
            if (inicio < 1 || fin < inicio || fin - inicio > MAX_PAGINAS_POR_RANGO) {
                throw new IllegalArgumentException("Rango de páginas no válido: " + seleccion);
            }
            rangos.add(new Rango(inicio, fin));
        }
        return rangos;
    }

    private int paginasDe(ArchivoAdjunto archivo) {
        try (PDDocument pdf = Loader.loadPDF(comoPdf(archivo))) {
            return pdf.getNumberOfPages();
        } catch (IOException exception) {
            throw new IllegalArgumentException("No se ha podido leer el PDF para comprobar sus páginas.", exception);
        }
    }

    private byte[] comoPdf(ArchivoAdjunto archivo) {
        if (esPdf(archivo.contenido())) {
            return archivo.contenido();
        }
        if (!EXTENSIONES_CONVERTIBLES.contains(archivo.extension())) {
            throw new IllegalArgumentException(
                    "Para seleccionar páginas concretas debes adjuntar un PDF, Word o Writer válido.");
        }
        return convertirConLibreOffice(archivo);
    }

    private byte[] convertirConLibreOffice(ArchivoAdjunto archivo) {
        Path carpetaTemporal = null;
        try {
            carpetaTemporal = Files.createTempDirectory("papeleria-paginacion-");
            String nombre = Paths.get(archivo.nombre() == null ? "documento.docx" : archivo.nombre()).getFileName().toString();
            Path entrada = carpetaTemporal.resolve(nombre.isBlank() ? "documento.docx" : nombre);
            Files.write(entrada, archivo.contenido());

            Process proceso = new ProcessBuilder(
                    "soffice", "--headless", "--convert-to", "pdf",
                    "--outdir", carpetaTemporal.toString(), entrada.toString())
                    .redirectErrorStream(true)
                    .start();
            String salida;
            try (InputStream stream = proceso.getInputStream()) {
                salida = new String(stream.readAllBytes(), StandardCharsets.UTF_8);
            }
            if (!proceso.waitFor(SEGUNDOS_MAXIMOS_CONVERSION, TimeUnit.SECONDS)) {
                proceso.destroyForcibly();
                throw new IllegalArgumentException("La conversión del documento ha tardado demasiado.");
            }

            Path pdf = carpetaTemporal.resolve(sinExtension(entrada.getFileName().toString()) + ".pdf");
            if (proceso.exitValue() != 0 || !Files.isRegularFile(pdf)) {
                throw new IllegalArgumentException("No se ha podido convertir el documento para comprobar sus páginas."
                        + (salida.isBlank() ? "" : " " + salida.trim()));
            }
            return Files.readAllBytes(pdf);
        } catch (IOException exception) {
            throw new IllegalArgumentException(
                    "No se puede comprobar este documento porque LibreOffice no está instalado o no está disponible.", exception);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new IllegalArgumentException("Se interrumpió la comprobación de páginas del documento.", exception);
        } finally {
            borrarCarpeta(carpetaTemporal);
        }
    }

    private static boolean esPdf(byte[] contenido) {
        return contenido.length >= 5 && new String(contenido, 0, 5, StandardCharsets.US_ASCII).equals("%PDF-");
    }

    private static String sinExtension(String nombre) {
        int punto = nombre.lastIndexOf('.');
        return punto > 0 ? nombre.substring(0, punto) : nombre;
    }

    private static void borrarCarpeta(Path carpeta) {
        if (carpeta == null) {
            return;
        }
        try (Stream<Path> archivos = Files.walk(carpeta)) {
            archivos.sorted(Comparator.reverseOrder()).forEach(path -> path.toFile().delete());
        } catch (IOException ignored) {
            // La limpieza no debe ocultar el resultado de la validación.
        }
    }
}
