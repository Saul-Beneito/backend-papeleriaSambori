package proyecto.backend.security;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Optional;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import proyecto.backend.model.Usuario;
import proyecto.backend.service.SesionService;

/**
 * Identifica al usuario a partir de la cookie de sesión y aplica las reglas de acceso:
 * - {@link Publico}: no hace falta sesión.
 * - {@link SoloAdmin}: hace falta sesión de un ADMIN.
 * - Sin anotación: hace falta cualquier sesión válida.
 * Los controladores reciben al usuario en el atributo {@link #ATRIBUTO_USUARIO}.
 */
@Component
public class AuthInterceptor implements HandlerInterceptor {

    public static final String ATRIBUTO_USUARIO = "usuarioActual";

    private final SesionService sesionService;

    public AuthInterceptor(SesionService sesionService) {
        this.sesionService = sesionService;
    }

    public static boolean esAdmin(Usuario usuario) {
        return usuario != null && "ADMIN".equalsIgnoreCase(usuario.getRol());
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws IOException {
        if ("OPTIONS".equalsIgnoreCase(request.getMethod()) || !(handler instanceof HandlerMethod metodo)) {
            return true;
        }

        Optional<Usuario> usuario = sesionService.usuarioDePeticion(request);
        usuario.ifPresent(u -> request.setAttribute(ATRIBUTO_USUARIO, u));

        if (metodo.hasMethodAnnotation(Publico.class)) {
            return true;
        }
        if (usuario.isEmpty()) {
            return rechazar(response, HttpStatus.UNAUTHORIZED, "Debes iniciar sesión");
        }
        boolean requiereAdmin = metodo.hasMethodAnnotation(SoloAdmin.class)
                || metodo.getBeanType().isAnnotationPresent(SoloAdmin.class);
        if (requiereAdmin && !esAdmin(usuario.get())) {
            return rechazar(response, HttpStatus.FORBIDDEN, "No tienes permiso para esta acción");
        }
        return true;
    }

    private boolean rechazar(HttpServletResponse response, HttpStatus estado, String mensaje) throws IOException {
        response.setStatus(estado.value());
        response.setContentType(MediaType.TEXT_PLAIN_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.getWriter().write(mensaje);
        return false;
    }
}
