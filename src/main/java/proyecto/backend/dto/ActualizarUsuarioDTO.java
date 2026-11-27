package proyecto.backend.dto;

/** Cambio de los datos de una cuenta. Lo que llega a null no se cambia. */
public record ActualizarUsuarioDTO(String nombre, String email, String password, String passwordActual) {
}
