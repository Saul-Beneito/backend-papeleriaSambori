package proyecto.backend.controller;

import java.util.List;
import java.util.Optional;

import org.springframework.dao.ConcurrencyFailureException;
import org.springframework.dao.DataIntegrityViolationException;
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

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import jakarta.servlet.http.HttpServletRequest;
import proyecto.backend.dto.ActualizarUsuarioDTO;
import proyecto.backend.dto.LoginDTO;
import proyecto.backend.dto.VerificarEmailDTO;
import proyecto.backend.model.Usuario;
import proyecto.backend.security.AuthInterceptor;
import proyecto.backend.security.IpCliente;
import proyecto.backend.security.LimitadorIntentos;
import proyecto.backend.security.Publico;
import proyecto.backend.security.SoloAdmin;
import proyecto.backend.service.SesionService;
import proyecto.backend.service.UsuarioService;
import proyecto.backend.service.Validacion;

@RestController
@RequestMapping("/api/usuarios")
public class UsuarioController {

    private static final Logger log = LoggerFactory.getLogger(UsuarioController.class);

    private final UsuarioService usuarioService;
    private final SesionService sesionService;
    private final LimitadorIntentos limitador;
    private final IpCliente ipCliente;

    public UsuarioController(UsuarioService usuarioService, SesionService sesionService, LimitadorIntentos limitador,
            IpCliente ipCliente) {
        this.limitador = limitador;
        this.ipCliente = ipCliente;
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
    public ResponseEntity<Object> registrarUsuario(@RequestBody Usuario usuario, HttpServletRequest request) {
        // Cada registro envía un correo desde la cuenta de la tienda: como mucho 5 cada 15 minutos por conexión,
        // para que nadie pueda usarla para mandar correos en masa.
        if (!limitador.intentar("registro", ipCliente.de(request))) {
            return demasiadosIntentos();
        }
        if (usuario.getEmail() == null || usuario.getEmail().isBlank() ||
            usuario.getPassword() == null || usuario.getPassword().isBlank() ||
            usuario.getNombre() == null || usuario.getNombre().isBlank()) {
            return ResponseEntity.badRequest().body("Nombre, email y contraseña son obligatorios");
        }

        String nombre = usuario.getNombre().trim();
        String email = usuario.getEmail().trim();
        if (usuarioService.identificadorOcupado(nombre, null)) {
            return ResponseEntity.status(HttpStatus.CONFLICT).body("El nombre de usuario ya se encuentra registrado");
        }
        if (usuarioService.identificadorOcupado(email, null)) {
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
        } catch (DataIntegrityViolationException | ConcurrencyFailureException exception) {
            // Dos registros con el mismo email a la vez: el otro ha llegado antes.
            return ResponseEntity.status(HttpStatus.CONFLICT).body("El email ya se encuentra registrado");
        } catch (MailException exception) {
            // El motivo (contraseña de Gmail no aceptada, red bloqueada...) solo se ve aquí, en la consola.
            log.error("No se pudo enviar el correo de verificación: {}", motivo(exception));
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
     * Enviar otro código de verificación (si el anterior caducó, se perdió o se agotaron los intentos).
     */
    @Publico
    @PostMapping("/reenviar-codigo")
    public ResponseEntity<String> reenviarCodigo(@RequestBody ReenvioDTO datos) {
        if (datos.email() == null || datos.email().isBlank()) {
            return ResponseEntity.badRequest().body("Email requerido");
        }
        try {
            return usuarioService.reenviarCodigo(datos.email().trim())
                    ? ResponseEntity.noContent().build()
                    : ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                            .body("Espera unos minutos antes de pedir otro código.");
        } catch (MailException exception) {
            // El motivo (contraseña de Gmail no aceptada, red bloqueada...) solo se ve aquí, en la consola.
            log.error("No se pudo enviar el correo de verificación: {}", motivo(exception));
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                    .body("No se pudo enviar el correo de verificación.");
        }
    }

    /**
     * Iniciar sesión: valida las credenciales y entrega la cookie de sesión (HttpOnly).
     * Si el email está sin verificar responde 403 con ese email, para poder terminar el registro.
     */
    @Publico
    @PostMapping("/login")
    public ResponseEntity<Object> login(@RequestBody LoginDTO loginDTO, HttpServletRequest request) {
        if (loginDTO.email() == null || loginDTO.password() == null) {
            return ResponseEntity.badRequest().body("Email y contraseña requeridos");
        }

        if (!limitador.intentar(loginDTO.email(), ipCliente.de(request))) {
            return demasiadosIntentos();
        }
        Optional<Usuario> identificado = usuarioService.login(loginDTO);
        if (identificado.isPresent()) {
            limitador.acierto(loginDTO.email(), ipCliente.de(request));
        }
        return identificado
                .<ResponseEntity<Object>>map(usuario -> usuario.isEmailVerificado()
                        ? ResponseEntity.ok()
                                .header(HttpHeaders.SET_COOKIE, sesionService.iniciarSesion(usuario).toString())
                                .body(usuario)
                        : ResponseEntity.status(HttpStatus.FORBIDDEN)
                                .body(new SinVerificarDTO(usuario.getEmail())))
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
    public ResponseEntity<Object> actualizarUsuario(@PathVariable Long id, @RequestBody ActualizarUsuarioDTO datos,
            @RequestAttribute(AuthInterceptor.ATRIBUTO_USUARIO) Usuario actual, HttpServletRequest request) {
        if (!esElMismoOAdmin(actual, id)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body("No puedes modificar otra cuenta");
        }
        if (datos.nombre() != null && usuarioService.identificadorOcupado(datos.nombre().trim(), id)) {
            return ResponseEntity.status(HttpStatus.CONFLICT).body("El nombre de usuario ya se encuentra registrado");
        }
        if (datos.email() != null && usuarioService.identificadorOcupado(datos.email().trim(), id)) {
            return ResponseEntity.status(HttpStatus.CONFLICT).body("El email ya se encuentra registrado");
        }

        boolean cambiaContrasena = UsuarioService.cambiaContrasena(datos);
        boolean pedirActual = cambiaContrasena && id.equals(actual.getIdUsuario());
        String cuenta = "contrasena de " + id;
        if (pedirActual) {
            Validacion.contrasena(datos.password()); // antes de contar el intento
            if (!limitador.intentar(cuenta, ipCliente.de(request))) {
                return demasiadosIntentos();
            }
        }
        Optional<Usuario> actualizado = usuarioService.actualizarUsuario(id, datos, pedirActual);
        if (actualizado.isPresent() && cambiaContrasena) {
            sesionService.cerrarOtrasSesiones(id, request);
            if (pedirActual) {
                limitador.acierto(cuenta, ipCliente.de(request));
            }
        }
        return actualizado
                .<ResponseEntity<Object>>map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.notFound().build());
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

    /** Mensaje del error de correo y de su causa: suele ser la respuesta de Gmail. */
    private static String motivo(Throwable error) {
        StringBuilder texto = new StringBuilder(String.valueOf(error.getMessage()));
        for (Throwable causa = error.getCause(); causa != null && causa != causa.getCause(); causa = causa.getCause()) {
            texto.append(" | ").append(causa.getMessage());
        }
        return texto.toString();
    }

    private static ResponseEntity<Object> demasiadosIntentos() {
        return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                .body("Demasiados intentos fallidos. Espera 15 minutos y vuelve a probar.");
    }

    private boolean esElMismoOAdmin(Usuario actual, Long id) {
        return AuthInterceptor.esAdmin(actual) || id.equals(actual.getIdUsuario());
    }

    private record BloqueoDTO(Boolean bloqueado) {
    }

    private record ReenvioDTO(String email) {
    }

    /** Respuesta del login cuando la contraseña es correcta pero falta verificar el email. */
    private record SinVerificarDTO(String emailSinVerificar) {
    }
}
