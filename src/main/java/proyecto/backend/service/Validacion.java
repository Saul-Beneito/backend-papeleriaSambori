package proyecto.backend.service;

import java.nio.charset.StandardCharsets;
import java.util.regex.Pattern;

/** Reglas de los datos que escriben los usuarios. Lanzan {@link IllegalArgumentException} (respuesta 400). */
public final class Validacion {

    private static final Pattern EMAIL = Pattern.compile("[^\\s@]+@[^\\s@]+\\.[^\\s@]+");
    private static final int MAX_TEXTO = 150;
    private static final int MIN_CONTRASENA = 8;
    /** BCrypt no admite contraseñas más largas. */
    private static final int MAX_BYTES_CONTRASENA = 72;

    private Validacion() {
    }

    public static void nombre(String nombre) {
        if (nombre == null || nombre.isBlank() || nombre.length() > MAX_TEXTO) {
            throw new IllegalArgumentException("El nombre es obligatorio y puede tener hasta " + MAX_TEXTO + " caracteres.");
        }
    }

    public static void email(String email) {
        if (email == null || email.length() > MAX_TEXTO || !EMAIL.matcher(email).matches()) {
            throw new IllegalArgumentException("El correo electrónico no es válido.");
        }
    }

    public static void contrasena(String contrasena) {
        if (contrasena == null || contrasena.isBlank() || contrasena.length() < MIN_CONTRASENA) {
            throw new IllegalArgumentException("La contraseña debe tener al menos " + MIN_CONTRASENA + " caracteres.");
        }
        if (contrasena.getBytes(StandardCharsets.UTF_8).length > MAX_BYTES_CONTRASENA) {
            throw new IllegalArgumentException("La contraseña es demasiado larga.");
        }
    }

    public static void precio(Double precio) {
        if (precio == null || !Double.isFinite(precio) || precio <= 0) {
            throw new IllegalArgumentException("El precio debe ser mayor que cero.");
        }
    }
}
