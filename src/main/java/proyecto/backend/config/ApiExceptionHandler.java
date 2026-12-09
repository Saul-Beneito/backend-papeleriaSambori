package proyecto.backend.config;

import java.io.UncheckedIOException;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.multipart.MaxUploadSizeExceededException;

@RestControllerAdvice
public class ApiExceptionHandler {

    /** Los datos no válidos que detectan los servicios se devuelven como 400 con su mensaje. */
    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<String> datosNoValidos(IllegalArgumentException exception) {
        return ResponseEntity.badRequest().body(exception.getMessage());
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<String> archivoDemasiadoGrande(MaxUploadSizeExceededException exception) {
        return ResponseEntity.status(413).body("El archivo supera el máximo de 30 MB.");
    }

    /** No se pudo guardar el archivo de un pedido (disco lleno, sin permisos...): el pedido no se crea. */
    @ExceptionHandler(UncheckedIOException.class)
    public ResponseEntity<String> archivoNoGuardado(UncheckedIOException exception) {
        return ResponseEntity.internalServerError()
                .body("No se ha podido guardar el archivo y el pedido no se ha creado. Inténtalo de nuevo.");
    }
}
