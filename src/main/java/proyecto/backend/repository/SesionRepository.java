package proyecto.backend.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import proyecto.backend.model.Sesion;

@Repository
public interface SesionRepository extends JpaRepository<Sesion, Long> {
    Optional<Sesion> findByTokenHash(String tokenHash);
    void deleteByTokenHash(String tokenHash);
    void deleteByIdUsuario(Long idUsuario);
    void deleteByIdUsuarioAndTokenHashNot(Long idUsuario, String tokenHash);
}
