package proyecto.backend.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import proyecto.backend.model.Usuario;

@Repository
public interface UsuarioRepository extends JpaRepository<Usuario, Long> {
    Optional<Usuario> findByEmail(String email);
    List<Usuario> findByEmailIgnoreCase(String email);
    List<Usuario> findByNombreIgnoreCase(String nombre);

    /**
     * Si otro usuario ya usa ese texto como nombre o como email. Se miran los dos porque con
     * cualquiera de ellos se inicia sesión. Para una cuenta nueva, idPropio es 0.
     */
    @Query("SELECT COUNT(u) > 0 FROM Usuario u WHERE u.idUsuario <> :idPropio "
            + "AND (LOWER(u.nombre) = LOWER(:texto) OR LOWER(u.email) = LOWER(:texto))")
    boolean existeIdentificador(@Param("texto") String texto, @Param("idPropio") Long idPropio);
}
