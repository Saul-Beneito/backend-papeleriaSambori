package proyecto.backend.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

/**
 * Sesión iniciada por un usuario. Solo se guarda el hash SHA-256 del token,
 * así que una copia de la base de datos no permite suplantar a nadie.
 */
@Entity
@Table(name = "sesiones")
public class Sesion {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_sesion")
    private Long idSesion;

    @Column(name = "token_hash", nullable = false, unique = true, length = 64)
    private String tokenHash;

    @Column(name = "id_usuario", nullable = false)
    private Long idUsuario;

    @Column(name = "expira", nullable = false)
    private Instant expira;

    public Sesion() {
    }

    public Sesion(String tokenHash, Long idUsuario, Instant expira) {
        this.tokenHash = tokenHash;
        this.idUsuario = idUsuario;
        this.expira = expira;
    }

    public Long getIdSesion() {
        return idSesion;
    }

    public String getTokenHash() {
        return tokenHash;
    }

    public Long getIdUsuario() {
        return idUsuario;
    }

    public Instant getExpira() {
        return expira;
    }
}
