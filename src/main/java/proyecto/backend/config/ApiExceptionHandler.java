package proyecto.backend.config;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class ApiExceptionHandler {

    /** Los datos no válidos que detectan los servicios se devuelven como 400 con su mensaje. */
    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<String> datosNoValidos(IllegalArgumentException exception) {
        return ResponseEntity.badRequest().body(exception.getMessage());
    }
}
