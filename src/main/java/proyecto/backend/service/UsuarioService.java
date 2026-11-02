package proyecto.backend.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.security.crypto.password.PasswordEncoder;
import proyecto.backend.dto.LoginDTO;
import proyecto.backend.model.Usuario;
import proyecto.backend.repository.UsuarioRepository;

import java.util.List;
import java.util.Optional;

@Service
public class UsuarioService {

    private final UsuarioRepository usuarioRepository;
    private final PasswordEncoder passwordEncoder;

    public UsuarioService(UsuarioRepository usuarioRepository, PasswordEncoder passwordEncoder) {
        this.usuarioRepository = usuarioRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional(readOnly = true)
    public List<Usuario> listarUsuarios() {
        return usuarioRepository.findAll();
    }

    @Transactional(readOnly = true)
    public Optional<Usuario> obtenerPorId(Long id) {
        return usuarioRepository.findById(id);
    }

    @Transactional(readOnly = true)
    public Optional<Usuario> obtenerPorEmail(String email) {
        return usuarioRepository.findByEmail(email);
    }

    @Transactional(readOnly = true)
    public boolean existePorEmail(String email) {
        return usuarioRepository.existsByEmail(email);
    }

    @Transactional(readOnly = true)
    public boolean existePorEmailIgnoreCase(String email) {
        return usuarioRepository.existsByEmailIgnoreCase(email);
    }

    @Transactional(readOnly = true)
    public boolean existePorNombre(String nombre) {
        return usuarioRepository.existsByNombreIgnoreCase(nombre);
    }

    @Transactional
    public Usuario registrarUsuario(Usuario usuario) {
        if (usuario.getRol() == null || usuario.getRol().isBlank()) {
            usuario.setRol("CLIENTE");
        } else {
            usuario.setRol(usuario.getRol().toUpperCase());
        }
        usuario.setPassword(passwordEncoder.encode(usuario.getPassword()));
        return usuarioRepository.save(usuario);
    }

    @Transactional
    public Optional<Usuario> login(LoginDTO loginDTO) {
        if (loginDTO.getEmail() == null || loginDTO.getPassword() == null) {
            return Optional.empty();
        }

        Optional<Usuario> usuarioOpt = usuarioRepository.findByEmail(loginDTO.getEmail());
        if (usuarioOpt.isEmpty()) {
            usuarioOpt = usuarioRepository.findByNombreIgnoreCase(loginDTO.getEmail());
        }
        if (usuarioOpt.isEmpty()) {
            return Optional.empty();
        }

        Usuario usuario = usuarioOpt.get();
        if (usuario.isBloqueado()) {
            return Optional.empty();
        }
        boolean validPassword = isPasswordHash(usuario.getPassword())
                ? passwordEncoder.matches(loginDTO.getPassword(), usuario.getPassword())
                : usuario.getPassword().equals(loginDTO.getPassword());
        if (!validPassword) {
            return Optional.empty();
        }

        if (!isPasswordHash(usuario.getPassword())) {
            usuario.setPassword(passwordEncoder.encode(loginDTO.getPassword()));
            usuarioRepository.save(usuario);
        }
        return Optional.of(usuario);
    }

    private boolean isPasswordHash(String password) {
        return password != null && password.startsWith("$2");
    }

    @Transactional
    public Optional<Usuario> actualizarUsuario(Long id, Usuario datos) {
        Optional<Usuario> existenteOpt = usuarioRepository.findById(id);
        if (existenteOpt.isEmpty()) {
            return Optional.empty();
        }

        Usuario usuario = existenteOpt.get();
        if (datos.getNombre() != null) usuario.setNombre(datos.getNombre());
        if (datos.getEmail() != null && !datos.getEmail().isBlank()
                && !datos.getEmail().equalsIgnoreCase(usuario.getEmail())) {
            Optional<Usuario> usuarioConEmail = usuarioRepository.findByEmail(datos.getEmail());
            if (usuarioConEmail.isPresent() && !usuarioConEmail.get().getIdUsuario().equals(id)) {
                return Optional.empty();
            }
            usuario.setEmail(datos.getEmail());
        }
        if (datos.getPassword() != null && !datos.getPassword().isBlank()) {
            usuario.setPassword(passwordEncoder.encode(datos.getPassword()));
        }

        return Optional.of(usuarioRepository.save(usuario));
    }

    @Transactional
    public Optional<Usuario> actualizarBloqueo(Long id, boolean bloqueado) {
        return usuarioRepository.findById(id).map(usuario -> {
            usuario.setBloqueado(bloqueado);
            return usuarioRepository.save(usuario);
        });
    }

    @Transactional
    public boolean eliminarUsuario(Long id) {
        if (!usuarioRepository.existsById(id)) {
            return false;
        }
        usuarioRepository.deleteById(id);
        return true;
    }
}
