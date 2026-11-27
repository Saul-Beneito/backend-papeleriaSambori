package proyecto.backend.service;

import java.util.Locale;

/** Archivo que un cliente sube con su pedido (documento para fotocopiar o fotografía). */
public record ArchivoAdjunto(String nombre, byte[] contenido) {

    public boolean estaVacio() {
        return contenido == null || contenido.length == 0;
    }

    /** Si el contenido es de verdad una imagen JPG, PNG o WEBP, diga lo que diga la extensión. */
    public boolean esImagen() {
        return !estaVacio() && (empiezaPor(0, 0xFF, 0xD8, 0xFF)
                || empiezaPor(0, 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A)
                || empiezaPor(0, 'R', 'I', 'F', 'F') && empiezaPor(8, 'W', 'E', 'B', 'P'));
    }

    private boolean empiezaPor(int posicion, int... bytes) {
        if (contenido.length < posicion + bytes.length) {
            return false;
        }
        for (int i = 0; i < bytes.length; i++) {
            if ((contenido[posicion + i] & 0xFF) != bytes[i]) {
                return false;
            }
        }
        return true;
    }

    /** Extensión en minúsculas y sin punto, o "" si no tiene. */
    public String extension() {
        String texto = nombre != null ? nombre.toLowerCase(Locale.ROOT) : "";
        int punto = texto.lastIndexOf('.');
        return punto >= 0 ? texto.substring(punto + 1) : "";
    }
}
