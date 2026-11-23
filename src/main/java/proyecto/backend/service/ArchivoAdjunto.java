package proyecto.backend.service;

import java.util.Locale;

/** Archivo que un cliente sube con su pedido (documento para fotocopiar o fotografía). */
public record ArchivoAdjunto(String nombre, byte[] contenido) {

    public boolean estaVacio() {
        return contenido == null || contenido.length == 0;
    }

    /** Extensión en minúsculas y sin punto, o "" si no tiene. */
    public String extension() {
        String texto = nombre != null ? nombre.toLowerCase(Locale.ROOT) : "";
        int punto = texto.lastIndexOf('.');
        return punto >= 0 ? texto.substring(punto + 1) : "";
    }
}
