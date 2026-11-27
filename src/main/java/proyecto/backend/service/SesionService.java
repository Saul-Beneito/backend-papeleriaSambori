package proyecto.backend.service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Optional;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import proyecto.backend.model.Sesion;
import proyecto.backend.model.Usuario;
import proyecto.backend.repository.SesionRepository;
import proyecto.backend.repository.UsuarioRepository;

@Service
public class SesionService {

    public static final String NOMBRE_COOKIE = "sambori_session";
    private static final Duration DURACION = Duration.ofDays(30);

    private final SesionRepository sesionRepository;
    private final UsuarioRepository usuarioRepository;
    private final boolean cookieSegura;
    private final SecureRandom secureRandom = new SecureRandom();

    public SesionService(SesionRepository sesionRepository, UsuarioRepository usuarioRepository,
            @Value("${app.auth.cookie-secure:false}") boolean cookieSegura) {
        this.sesionRepository = sesionRepository;
        this.usuarioRepository = usuarioRepository;
        this.cookieSegura = cookieSegura;
    }

    /** Crea una sesión nueva y devuelve la cookie que hay que enviar al navegador. */
    @Transactional
    public ResponseCookie iniciarSesion(Usuario usuario) {
        byte[] bytes = new byte[32];
        secureRandom.nextBytes(bytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        sesionRepository.save(new Sesion(hash(token), usuario.getIdUsuario(), Instant.now().plus(DURACION)));
        return cookie(token, DURACION);
    }

    /** Devuelve el usuario de la sesión de la petición, si es válida y el usuario puede entrar. */
    @Transactional
    public Optional<Usuario> usuarioDePeticion(HttpServletRequest request) {
        String token = tokenDePeticion(request);
        if (token == null) {
            return Optional.empty();
        }
        String tokenHash = hash(token);
        Optional<Sesion> sesion = sesionRepository.findByTokenHash(tokenHash);
        if (sesion.isEmpty()) {
            return Optional.empty();
        }
        if (sesion.get().getExpira().isBefore(Instant.now())) {
            sesionRepository.deleteByTokenHash(tokenHash);
            return Optional.empty();
        }
        return usuarioRepository.findById(sesion.get().getIdUsuario())
                .filter(usuario -> !usuario.isBloqueado() && usuario.isEmailVerificado());
    }

    /** Borra la sesión de la petición y devuelve una cookie que la elimina del navegador. */
    @Transactional
    public ResponseCookie cerrarSesion(HttpServletRequest request) {
        String token = tokenDePeticion(request);
        if (token != null) {
            sesionRepository.deleteByTokenHash(hash(token));
        }
        return cookie("", Duration.ZERO);
    }

    @Transactional
    public void cerrarSesionesDeUsuario(Long idUsuario) {
        sesionRepository.deleteByIdUsuario(idUsuario);
    }

    /** Cierra las sesiones del usuario en otros dispositivos. La de esta petición sigue abierta. */
    @Transactional
    public void cerrarOtrasSesiones(Long idUsuario, HttpServletRequest request) {
        String token = tokenDePeticion(request);
        sesionRepository.deleteByIdUsuarioAndTokenHashNot(idUsuario, token != null ? hash(token) : "");
    }

    private ResponseCookie cookie(String valor, Duration duracion) {
        return ResponseCookie.from(NOMBRE_COOKIE, valor)
                .httpOnly(true)
                .secure(cookieSegura)
                .sameSite("Strict")
                .path("/")
                .maxAge(duracion)
                .build();
    }

    private String tokenDePeticion(HttpServletRequest request) {
        Cookie[] cookies = request.getCookies();
        if (cookies == null) {
            return null;
        }
        for (Cookie cookie : cookies) {
            if (NOMBRE_COOKIE.equals(cookie.getName()) && cookie.getValue() != null && !cookie.getValue().isBlank()) {
                return cookie.getValue();
            }
        }
        return null;
    }

    private String hash(String token) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(token.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 no disponible", exception);
        }
    }
}
