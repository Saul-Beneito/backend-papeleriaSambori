package proyecto.backend.controller;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import proyecto.backend.dto.LoginDTO;
import proyecto.backend.model.Usuario;
import proyecto.backend.service.UsuarioService;

@RestController
@RequestMapping("/api/usuarios")
@CrossOrigin(originPatterns = "*")
public class UsuarioController {

    private final UsuarioService usuarioService;

    public UsuarioController(UsuarioService usuarioService) {
        this.usuarioService = usuarioService;
    }

    /**
     * Listar todos los usuarios registrados (Gestión de usuarios en Panel Administrador).
     */
    @GetMapping
    public ResponseEntity<List<Usuario>> listarUsuarios() {
        return ResponseEntity.ok(usuarioService.listarUsuarios());
    }

    /**
     * Obtener un usuario por su identificador.
     */
    @GetMapping("/{id}")
    public ResponseEntity<Usuario> obtenerPorId(@PathVariable Long id) {
        return usuarioService.obtenerPorId(id)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    /**
     * Buscar un usuario por su correo electrónico.
     */
    @GetMapping("/email/{email}")
    public ResponseEntity<Usuario> obtenerPorEmail(@PathVariable String email) {
        return usuarioService.obtenerPorEmail(email)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    /**
     * Registrar un nuevo usuario (cliente o personal de la papelería).
     */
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

        usuario.setNombre(nombre);
        usuario.setEmail(email);
        usuario.setRol("CLIENTE");
        Usuario guardado = usuarioService.registrarUsuario(usuario);
        return ResponseEntity.status(HttpStatus.CREATED).body(guardado);
    }

    /**
     * Iniciar sesión / validación de credenciales de usuario.
     */
    @PostMapping("/login")
    public ResponseEntity<Object> login(@RequestBody LoginDTO loginDTO) {
        if (loginDTO.getEmail() == null || loginDTO.getPassword() == null) {
            return ResponseEntity.badRequest().body("Email y contraseña requeridos");
        }

        return usuarioService.login(loginDTO)
                .<ResponseEntity<Object>>map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.status(HttpStatus.UNAUTHORIZED).body("Credenciales incorrectas"));
    }

    /**
     * Actualizar datos de un usuario (nombre, contraseña o rol).
     */
    @PutMapping("/{id}")
    public ResponseEntity<Object> actualizarUsuario(@PathVariable Long id, @RequestBody Usuario datos) {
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

    @PatchMapping("/{id}/bloqueo")
    public ResponseEntity<Object> actualizarBloqueo(@PathVariable Long id, @RequestBody BloqueoDTO datos) {
        if (datos == null || datos.bloqueado() == null) {
            return ResponseEntity.badRequest().body("El estado de bloqueo es obligatorio");
        }
        return usuarioService.actualizarBloqueo(id, datos.bloqueado())
                .<ResponseEntity<Object>>map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    /**
     * Eliminar la cuenta de un usuario.
     */
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> eliminarUsuario(@PathVariable Long id) {
        if (!usuarioService.eliminarUsuario(id)) {
            return ResponseEntity.notFound().build();
        }
        return ResponseEntity.noContent().build();
    }

    private record BloqueoDTO(Boolean bloqueado) {
    }
}
