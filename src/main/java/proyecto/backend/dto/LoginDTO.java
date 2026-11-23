package proyecto.backend.dto;

/** El campo email admite también el nombre de usuario. */
public record LoginDTO(String email, String password) {
}
