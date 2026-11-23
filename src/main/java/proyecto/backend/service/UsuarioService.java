package proyecto.backend.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import proyecto.backend.dto.LoginDTO;
import proyecto.backend.model.Usuario;
import proyecto.backend.repository.UsuarioRepository;

import java.util.List;
import java.util.Optional;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;

@Service
public class UsuarioService {

    private final UsuarioRepository usuarioRepository;
    private final PasswordEncoder passwordEncoder;
    private final JavaMailSender mailSender;
    private final String mailFrom;
    private final SesionService sesionService;
    private final SecureRandom secureRandom = new SecureRandom();
    private static final int MAX_INTENTOS_VERIFICACION = 5;

    public UsuarioService(UsuarioRepository usuarioRepository, PasswordEncoder passwordEncoder,
            JavaMailSender mailSender, @Value("${app.mail.from}") String mailFrom,
            SesionService sesionService) {
        this.usuarioRepository = usuarioRepository;
        this.passwordEncoder = passwordEncoder;
        this.mailSender = mailSender;
        this.mailFrom = mailFrom;
        this.sesionService = sesionService;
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
    public Usuario registrarUsuarioPendiente(Usuario usuario) {
        usuario.setEmailVerificado(false);
        usuario.setCodigoVerificacion(generarCodigo());
        usuario.setCodigoVerificacionExpira(Instant.now().plus(Duration.ofMinutes(10)));
        usuario.setIntentosVerificacion(0);
        Usuario guardado = registrarUsuario(usuario);
        enviarCodigo(guardado);
        return guardado;
    }

    @Transactional
    public boolean verificarEmail(String email, String codigo) {
        Optional<Usuario> usuarioOpt = usuarioRepository.findByEmail(email);
        if (usuarioOpt.isEmpty()) {
            return false;
        }
        Usuario usuario = usuarioOpt.get();
        int intentos = usuario.getIntentosVerificacion() != null ? usuario.getIntentosVerificacion() : 0;
        if (usuario.isEmailVerificado()
                || usuario.getCodigoVerificacion() == null
                || usuario.getCodigoVerificacionExpira() == null
                || usuario.getCodigoVerificacionExpira().isBefore(Instant.now())
                || intentos >= MAX_INTENTOS_VERIFICACION) {
            return false;
        }
        if (!usuario.getCodigoVerificacion().equals(codigo)) {
            // Con 6 dígitos y sin límite se podría adivinar el código probando todos.
            usuario.setIntentosVerificacion(intentos + 1);
            if (intentos + 1 >= MAX_INTENTOS_VERIFICACION) {
                usuario.setCodigoVerificacion(null);
                usuario.setCodigoVerificacionExpira(null);
            }
            usuarioRepository.save(usuario);
            return false;
        }
        usuario.setEmailVerificado(true);
        usuario.setCodigoVerificacion(null);
        usuario.setCodigoVerificacionExpira(null);
        usuario.setIntentosVerificacion(null);
        usuarioRepository.save(usuario);
        return true;
    }

    private String generarCodigo() {
        return String.format("%06d", secureRandom.nextInt(1_000_000));
    }

    private void enviarCodigo(Usuario usuario) {
        SimpleMailMessage mensaje = new SimpleMailMessage();
        mensaje.setFrom(mailFrom);
        mensaje.setTo(usuario.getEmail());
        mensaje.setSubject("Código de verificación - Papelería Sambori");
        mensaje.setText("Tu código de verificación es: " + usuario.getCodigoVerificacion()
                + "\n\nCaduca en 10 minutos.");
        mailSender.send(mensaje);
    }

    @Transactional
    public Optional<Usuario> login(LoginDTO loginDTO) {
        if (loginDTO.email() == null || loginDTO.password() == null) {
            return Optional.empty();
        }

        Optional<Usuario> usuarioOpt = usuarioRepository.findByEmail(loginDTO.email());
        if (usuarioOpt.isEmpty()) {
            usuarioOpt = usuarioRepository.findByNombreIgnoreCase(loginDTO.email());
        }
        if (usuarioOpt.isEmpty()) {
            return Optional.empty();
        }

        Usuario usuario = usuarioOpt.get();
        if (usuario.isBloqueado() || !usuario.isEmailVerificado()) {
            return Optional.empty();
        }
        boolean validPassword = isPasswordHash(usuario.getPassword())
                ? passwordEncoder.matches(loginDTO.password(), usuario.getPassword())
                : usuario.getPassword().equals(loginDTO.password());
        if (!validPassword) {
            return Optional.empty();
        }

        if (!isPasswordHash(usuario.getPassword())) {
            usuario.setPassword(passwordEncoder.encode(loginDTO.password()));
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
            if (bloqueado) {
                sesionService.cerrarSesionesDeUsuario(id);
            }
            return usuarioRepository.save(usuario);
        });
    }

    @Transactional
    public boolean eliminarUsuario(Long id) {
        if (!usuarioRepository.existsById(id)) {
            return false;
        }
        sesionService.cerrarSesionesDeUsuario(id);
        usuarioRepository.deleteById(id);
        return true;
    }
}
