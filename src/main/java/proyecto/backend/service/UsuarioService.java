package proyecto.backend.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import proyecto.backend.dto.ActualizarUsuarioDTO;
import proyecto.backend.dto.LoginDTO;
import proyecto.backend.model.Usuario;
import proyecto.backend.repository.UsuarioRepository;

import java.util.List;
import java.util.Locale;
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
    private static final Duration VALIDEZ_CODIGO = Duration.ofMinutes(10);
    private static final Duration ESPERA_REENVIO = Duration.ofMinutes(1);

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
        return buscarPorEmail(email);
    }

    /** Si otra cuenta ya usa ese nombre o email. Para una cuenta nueva, idPropio es null. */
    @Transactional(readOnly = true)
    public boolean identificadorOcupado(String texto, Long idPropio) {
        return usuarioRepository.existeIdentificador(texto, idPropio != null ? idPropio : 0L);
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
        Validacion.nombre(usuario.getNombre());
        Validacion.email(usuario.getEmail());
        Validacion.contrasena(usuario.getPassword());
        usuario.setEmail(usuario.getEmail().toLowerCase(Locale.ROOT));
        usuario.setEmailVerificado(false);
        ponerCodigoNuevo(usuario);
        Usuario guardado = registrarUsuario(usuario);
        enviarCodigo(guardado);
        return guardado;
    }

    /**
     * Envía otro código a una cuenta sin verificar. Devuelve false si todavía hay que esperar:
     * un minuto desde el último envío o, si se agotaron los intentos, hasta que caduque el código
     * (si no, pidiendo códigos se podrían probar combinaciones sin límite).
     * Si la cuenta no existe o ya está verificada no hace nada, para no revelar quién está registrado.
     */
    @Transactional
    public boolean reenviarCodigo(String email) {
        Usuario usuario = buscarPorEmail(email).orElse(null);
        if (usuario == null || usuario.isEmailVerificado() || usuario.isBloqueado()) {
            return true;
        }
        Instant expira = usuario.getCodigoVerificacionExpira();
        if (expira != null) {
            boolean agotado = intentos(usuario) >= MAX_INTENTOS_VERIFICACION;
            Instant disponible = agotado ? expira : expira.minus(VALIDEZ_CODIGO).plus(ESPERA_REENVIO);
            if (Instant.now().isBefore(disponible)) {
                return false;
            }
        }
        ponerCodigoNuevo(usuario);
        usuarioRepository.save(usuario);
        enviarCodigo(usuario);
        return true;
    }

    private void ponerCodigoNuevo(Usuario usuario) {
        usuario.setCodigoVerificacion(generarCodigo());
        usuario.setCodigoVerificacionExpira(Instant.now().plus(VALIDEZ_CODIGO));
        usuario.setIntentosVerificacion(0);
    }

    private static int intentos(Usuario usuario) {
        return usuario.getIntentosVerificacion() != null ? usuario.getIntentosVerificacion() : 0;
    }

    @Transactional
    public boolean verificarEmail(String email, String codigo) {
        Optional<Usuario> usuarioOpt = buscarPorEmail(email);
        if (usuarioOpt.isEmpty()) {
            return false;
        }
        Usuario usuario = usuarioOpt.get();
        int intentos = intentos(usuario);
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
                // La caducidad se conserva: hasta entonces no se puede pedir otro código.
                usuario.setCodigoVerificacion(null);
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

    /** Usuario con esas credenciales, aunque su email esté sin verificar: eso lo comprueba quien llama. */
    @Transactional
    public Optional<Usuario> login(LoginDTO loginDTO) {
        if (loginDTO.email() == null || loginDTO.password() == null) {
            return Optional.empty();
        }

        Optional<Usuario> usuarioOpt = buscarPorEmail(loginDTO.email());
        if (usuarioOpt.isEmpty()) {
            // Si hay nombres repetidos de antes no se sabe quién es: tendrá que entrar con su email.
            List<Usuario> porNombre = usuarioRepository.findByNombreIgnoreCase(loginDTO.email());
            usuarioOpt = porNombre.size() == 1 ? Optional.of(porNombre.get(0)) : Optional.empty();
        }
        if (usuarioOpt.isEmpty()) {
            return Optional.empty();
        }

        Usuario usuario = usuarioOpt.get();
        if (usuario.isBloqueado()) {
            return Optional.empty();
        }
        if (!contrasenaCorrecta(usuario, loginDTO.password())) {
            return Optional.empty();
        }

        if (!isPasswordHash(usuario.getPassword())) {
            usuario.setPassword(passwordEncoder.encode(loginDTO.password()));
            usuarioRepository.save(usuario);
        }
        return Optional.of(usuario);
    }

    /** Da igual escribirlo con mayúsculas o minúsculas, salvo que haya dos cuentas antiguas que solo difieran en eso. */
    private Optional<Usuario> buscarPorEmail(String email) {
        Optional<Usuario> exacto = usuarioRepository.findByEmail(email);
        if (exacto.isPresent()) {
            return exacto;
        }
        List<Usuario> parecidos = usuarioRepository.findByEmailIgnoreCase(email);
        return parecidos.size() == 1 ? Optional.of(parecidos.get(0)) : Optional.empty();
    }

    private boolean contrasenaCorrecta(Usuario usuario, String contrasena) {
        if (contrasena == null) {
            return false;
        }
        return isPasswordHash(usuario.getPassword())
                ? passwordEncoder.matches(contrasena, usuario.getPassword())
                : usuario.getPassword().equals(contrasena); // cuentas muy antiguas: se cifra al iniciar sesión
    }

    private boolean isPasswordHash(String password) {
        return password != null && password.startsWith("$2");
    }

    /**
     * Cambia los datos de una cuenta. Para poner otra contraseña, el propio usuario tiene que
     * escribir la actual ({@code pedirActual}).
     */
    @Transactional
    public Optional<Usuario> actualizarUsuario(Long id, ActualizarUsuarioDTO datos, boolean pedirActual) {
        Optional<Usuario> existenteOpt = usuarioRepository.findById(id);
        if (existenteOpt.isEmpty()) {
            return Optional.empty();
        }

        Usuario usuario = existenteOpt.get();
        // Los datos que no cambian no se validan: hay cuentas antiguas que no cumplen las reglas.
        if (datos.nombre() != null && !datos.nombre().trim().equals(usuario.getNombre())) {
            Validacion.nombre(datos.nombre().trim());
            usuario.setNombre(datos.nombre().trim());
        }
        if (datos.email() != null && !datos.email().trim().equalsIgnoreCase(usuario.getEmail())) {
            Validacion.email(datos.email().trim());
            usuario.setEmail(datos.email().trim().toLowerCase(Locale.ROOT));
        }
        if (cambiaContrasena(datos)) {
            Validacion.contrasena(datos.password());
            if (pedirActual && !contrasenaCorrecta(usuario, datos.passwordActual())) {
                throw new IllegalArgumentException("La contraseña actual no es correcta.");
            }
            usuario.setPassword(passwordEncoder.encode(datos.password()));
        }

        return Optional.of(usuarioRepository.save(usuario));
    }

    /** Si se deja vacía, la contraseña no cambia. */
    public static boolean cambiaContrasena(ActualizarUsuarioDTO datos) {
        return datos.password() != null && !datos.password().isEmpty();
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
