package proyecto.backend.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import proyecto.backend.dto.ResumenMensualDTO;
import proyecto.backend.model.Pedido;
import proyecto.backend.repository.PedidoRepository;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.List;
import java.util.Locale;

@Service
public class CuentaService {

    private final PedidoRepository pedidoRepository;

    private static final String[] MESES_ES = {
        "Enero", "Febrero", "Marzo", "Abril", "Mayo", "Junio",
        "Julio", "Agosto", "Septiembre", "Octubre", "Noviembre", "Diciembre"
    };

    public CuentaService(PedidoRepository pedidoRepository) {
        this.pedidoRepository = pedidoRepository;
    }

    @Transactional(readOnly = true)
    public ResumenMensualDTO obtenerResumenMensual(Integer mes, Integer anio, Double factorGastos) {
        LocalDate hoy = LocalDate.now();
        int mesConsulta = (mes != null && mes >= 1 && mes <= 12) ? mes : hoy.getMonthValue();
        int anioConsulta = (anio != null && anio >= 2000) ? anio : hoy.getYear();

        YearMonth ym = YearMonth.of(anioConsulta, mesConsulta);
        LocalDateTime inicio = ym.atDay(1).atStartOfDay();
        LocalDateTime fin = ym.atEndOfMonth().atTime(23, 59, 59);

        List<Pedido> pedidosMes = pedidoRepository.findByFechaBetween(inicio, fin);

        double totalVentas = 0.0;
        long totalPedidosValidos = 0;

        for (Pedido p : pedidosMes) {
            // No contabilizar pedidos cancelados
            if (p.getEstado() == null || !p.getEstado().equalsIgnoreCase("CANCELADO")) {
                if (p.getMontoTotal() != null) {
                    totalVentas += p.getMontoTotal();
                }
                totalPedidosValidos++;
            }
        }

        totalVentas = Math.round(totalVentas * 100.0) / 100.0;
        double factor = factorGastos != null ? factorGastos : 0.4;
        double gastos = Math.round((totalVentas * factor) * 100.0) / 100.0;
        double beneficio = Math.round((totalVentas - gastos) * 100.0) / 100.0;

        String nombreMes = MESES_ES[mesConsulta - 1];

        return new ResumenMensualDTO(
                mesConsulta,
                anioConsulta,
                nombreMes + " " + anioConsulta,
                totalVentas,
                totalPedidosValidos,
                totalVentas,
                gastos,
                beneficio
        );
    }

    @Transactional(readOnly = true)
    public String exportarInformeMensualCSV(Integer mes, Integer anio) {
        ResumenMensualDTO resumen = obtenerResumenMensual(mes, anio, 0.4);

        StringBuilder csv = new StringBuilder();
        csv.append("Concepto,Valor\n");
        csv.append("Periodo,").append(resumen.getNombreMes()).append("\n");
        csv.append("Pedidos Totales,").append(resumen.getTotalPedidos()).append("\n");
        csv.append("Ventas del Mes (€),").append(String.format(Locale.US, "%.2f", resumen.getVentasDelMes())).append("\n");
        csv.append("Ingresos (€),").append(String.format(Locale.US, "%.2f", resumen.getIngresos())).append("\n");
        csv.append("Gastos Estimados (€),").append(String.format(Locale.US, "%.2f", resumen.getGastos())).append("\n");
        csv.append("Beneficio Neto (€),").append(String.format(Locale.US, "%.2f", resumen.getBeneficio())).append("\n");

        return csv.toString();
    }
}

