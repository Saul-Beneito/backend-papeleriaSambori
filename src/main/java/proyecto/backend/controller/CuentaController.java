package proyecto.backend.controller;

import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import proyecto.backend.dto.ResumenMensualDTO;
import proyecto.backend.service.CuentaService;

@RestController
@RequestMapping("/api/cuentas")
@CrossOrigin(originPatterns = "*")
public class CuentaController {

    private final CuentaService cuentaService;

    public CuentaController(CuentaService cuentaService) {
        this.cuentaService = cuentaService;
    }

    /**
     * Obtener las cuentas y resumen económico del mes (Panel de administración: 'Cuentas por mes').
     * Retorna ventas del mes, pedidos totales, ingresos, gastos y beneficio neto.
     */
    @GetMapping("/resumen")
    public ResponseEntity<ResumenMensualDTO> obtenerResumenMensual(
            @RequestParam(required = false) Integer mes,
            @RequestParam(required = false) Integer anio,
            @RequestParam(required = false, defaultValue = "0.4") Double factorGastos) {

        ResumenMensualDTO resumen = cuentaService.obtenerResumenMensual(mes, anio, factorGastos);
        return ResponseEntity.ok(resumen);
    }

    /**
     * Exportar informe mensual (conforme al botón 'Exportar informe' en el panel del administrador).
     * Devuelve un informe en formato CSV descargable.
     */
    @GetMapping("/exportar")
    public ResponseEntity<String> exportarInformeMensual(
            @RequestParam(required = false) Integer mes,
            @RequestParam(required = false) Integer anio) {

        ResumenMensualDTO resumen = cuentaService.obtenerResumenMensual(mes, anio, 0.4);
        String csv = cuentaService.exportarInformeMensualCSV(mes, anio);

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.parseMediaType("text/csv; charset=UTF-8"));
        headers.setContentDispositionFormData("attachment", "informe_" + resumen.getMes() + "_" + resumen.getAnio() + ".csv");

        return ResponseEntity.ok()
                .headers(headers)
                .body(csv);
    }
}
