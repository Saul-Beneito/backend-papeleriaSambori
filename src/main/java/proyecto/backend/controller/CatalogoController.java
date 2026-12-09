package proyecto.backend.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import proyecto.backend.dto.PaginaCatalogoDTO;
import proyecto.backend.security.Publico;
import proyecto.backend.service.CatalogoService;

/** Catálogo de libros de la distribuidora, de 20 en 20, para la pantalla «Libros». */
@RestController
@RequestMapping("/api/catalogo")
public class CatalogoController {

    private final CatalogoService catalogo;

    public CatalogoController(CatalogoService catalogo) {
        this.catalogo = catalogo;
    }

    /**
     * Ejemplo: {@code /api/catalogo?texto=quijote&idioma=es&precioMax=20&orden=precio-asc&pagina=2}.
     * Todos los filtros son opcionales.
     */
    @Publico
    @GetMapping
    public ResponseEntity<PaginaCatalogoDTO> buscar(
            @RequestParam(defaultValue = "") String texto,
            @RequestParam(defaultValue = "") String idioma,
            @RequestParam(required = false) Double precioMin,
            @RequestParam(required = false) Double precioMax,
            @RequestParam(defaultValue = "titulo") String orden,
            @RequestParam(defaultValue = "1") int pagina) {
        return ResponseEntity.ok(catalogo.buscar(texto, idioma, precioMin, precioMax, orden, pagina));
    }
}
