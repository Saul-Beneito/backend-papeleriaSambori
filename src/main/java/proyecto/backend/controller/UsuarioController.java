package proyecto.backend.controller;

import java.util.List;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.mail.MailException;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import jakarta.servlet.http.HttpServletRequest;
import proyecto.backend.dto.LoginDTO;
import proyecto.backend.dto.VerificarEmailDTO;
import proyecto.backend.model.Usuario;
import proyecto.backend.security.AuthInterceptor;
import proyecto.backend.security.Publico;
import proyecto.backend.security.SoloAdmin;
import proyecto.backend.service.SesionService;
import proyecto.backend.service.UsuarioService;

@RestController
@RequestMapping("/api/usuarios")
public class UsuarioController {

    private final UsuarioService usuarioService;
    private final SesionService sesionService;

    public UsuarioController(UsuarioService usuarioService, SesionService sesionService) {
        this.usuarioService = usuarioService;
        this.sesionService = sesionService;
    }

    /**
     * Listar todos los usuarios registrados (Gestión de usuarios en Panel Administrador).
     */
    @SoloAdmin
    @GetMapping
    public ResponseEntity<List<Usuario>> listarUsuarios() {
        return ResponseEntity.ok(usuarioService.listarUsuarios());
    }

    /**
     * Usuario de la sesión actual (lo usa el frontend al recargar la página).
     */
    @GetMapping("/me")
    public ResponseEntity<Usuario> usuarioActual(
            @RequestAttribute(AuthInterceptor.ATRIBUTO_USUARIO) Usuario actual) {
        return ResponseEntity.ok(actual);
    }

    /**
     * Obtener un usuario por su identificador (el propio usuario o un administrador).
     */
    @GetMapping("/{id}")
    public ResponseEntity<Usuario> obtenerPorId(@PathVariable Long id,
            @RequestAttribute(AuthInterceptor.ATRIBUTO_USUARIO) Usuario actual) {
        if (!esElMismoOAdmin(actual, id)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }
        return usuarioService.obtenerPorId(id)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    /**
     * Buscar un usuario por su correo electrónico.
     */
    @SoloAdmin
    @GetMapping("/email/{email}")
    public ResponseEntity<Usuario> obtenerPorEmail(@PathVariable String email) {
        return usuarioService.obtenerPorEmail(email)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    /**
     * Registrar un nuevo cliente.
     */
    @Publico
    @PostMapping
    public ResponseEntity<Object> registrarUsuario(@RequestBody Usuario usuario) {
        if (usuario.getEmail() == null || usuario.getEmail().isBlank() ||
            usuario.getPassword() == null || usuario.getPassword().isBlank() ||
            usuario.getNombre() == null || usuario.getNombre().isBlank()) {
            return ResponseEntity.badRequest().body("Nombre, email y contraseña son obligatorios");
        }

        String nombre = usuario.getNombre().trim();
        String email = usuario.getEmail().trim();
        if (usuarioService.existePorNombre(nombre)) {
            return ResponseEntity.status(HttpStatus.CONFLICT).body("El nombre de usuario ya se encuentra registrado");
        }
        if (usuarioService.existePorEmailIgnoreCase(email)) {
            return ResponseEntity.status(HttpStatus.CONFLICT).body("El email ya se encuentra registrado");
        }

        // Nunca se acepta un id del cliente: con él se podría sobrescribir una cuenta existente.
        usuario.setIdUsuario(null);
        usuario.setNombre(nombre);
        usuario.setEmail(email);
        usuario.setRol("CLIENTE");
        usuario.setBloqueado(false);
        try {
            Usuario guardado = usuarioService.registrarUsuarioPendiente(usuario);
            return ResponseEntity.status(HttpStatus.CREATED).body(guardado);
        } catch (MailException exception) {
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                    .body("No se pudo enviar el correo de verificación. Comprueba la configuración SMTP.");
        }
    }

    @Publico
    @PostMapping("/verificar-email")
    public ResponseEntity<String> verificarEmail(@RequestBody VerificarEmailDTO datos) {
        if (datos.email() == null || datos.codigo() == null || datos.codigo().isBlank()) {
            return ResponseEntity.badRequest().body("Email y código requeridos");
        }
        return usuarioService.verificarEmail(datos.email().trim(), datos.codigo().trim())
                ? ResponseEntity.ok("Correo verificado correctamente")
                : ResponseEntity.status(HttpStatus.BAD_REQUEST).body("Código no válido o caducado");
    }

    /**
     * Iniciar sesión: valida las credenciales y entrega la cookie de sesión (HttpOnly).
     */
    @Publico
    @PostMapping("/login")
    public ResponseEntity<Object> login(@RequestBody LoginDTO loginDTO) {
        if (loginDTO.email() == null || loginDTO.password() == null) {
            return ResponseEntity.badRequest().body("Email y contraseña requeridos");
        }

        return usuarioService.login(loginDTO)
                .<ResponseEntity<Object>>map(usuario -> ResponseEntity.ok()
                        .header(HttpHeaders.SET_COOKIE, sesionService.iniciarSesion(usuario).toString())
                        .body(usuario))
                .orElseGet(() -> ResponseEntity.status(HttpStatus.UNAUTHORIZED).body("Credenciales incorrectas"));
    }

    /**
     * Cerrar sesión: borra la sesión del servidor y la cookie del navegador.
     */
    @Publico
    @PostMapping("/logout")
    public ResponseEntity<Void> logout(HttpServletRequest request) {
        ResponseCookie cookie = sesionService.cerrarSesion(request);
        return ResponseEntity.noContent().header(HttpHeaders.SET_COOKIE, cookie.toString()).build();
    }

    /**
     * Actualizar datos de un usuario (nombre, email o contraseña). Solo el propio usuario o un administrador.
     */
    @PutMapping("/{id}")
    public ResponseEntity<Object> actualizarUsuario(@PathVariable Long id, @RequestBody Usuario datos,
            @RequestAttribute(AuthInterceptor.ATRIBUTO_USUARIO) Usuario actual) {
        if (!esElMismoOAdmin(actual, id)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body("No puedes modificar otra cuenta");
        }
        if (datos.getNombre() != null && datos.getNombre().isBlank()) {
            return ResponseEntity.badRequest().body("El nombre no puede estar vacío");
        }
        if (datos.getEmail() != null && datos.getEmail().isBlank()) {
            return ResponseEntity.badRequest().body("El email no puede estar vacío");
        }
        return usuarioService.actualizarUsuario(id, datos)
                .<ResponseEntity<Object>>map(ResponseEntity::ok)
                .orElseGet(() -> datos.getEmail() != null && usuarioService.existePorEmail(datos.getEmail())
                        ? ResponseEntity.status(HttpStatus.CONFLICT).body("El email ya se encuentra registrado")
                        : ResponseEntity.notFound().build());
    }

    @SoloAdmin
    @PatchMapping("/{id}/bloqueo")
    public ResponseEntity<Object> actualizarBloqueo(@PathVariable Long id, @RequestBody BloqueoDTO datos,
            @RequestAttribute(AuthInterceptor.ATRIBUTO_USUARIO) Usuario actual) {
        if (datos == null || datos.bloqueado() == null) {
            return ResponseEntity.badRequest().body("El estado de bloqueo es obligatorio");
        }
        if (id.equals(actual.getIdUsuario())) {
            return ResponseEntity.badRequest().body("No puedes bloquear tu propia cuenta");
        }
        return usuarioService.actualizarBloqueo(id, datos.bloqueado())
                .<ResponseEntity<Object>>map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    /**
     * Eliminar la cuenta de un usuario.
     */
    @SoloAdmin
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> eliminarUsuario(@PathVariable Long id) {
        if (!usuarioService.eliminarUsuario(id)) {
            return ResponseEntity.notFound().build();
        }
        return ResponseEntity.noContent().build();
    }

    private boolean esElMismoOAdmin(Usuario actual, Long id) {
        return AuthInterceptor.esAdmin(actual) || id.equals(actual.getIdUsuario());
    }

    private record BloqueoDTO(Boolean bloqueado) {
    }
}
