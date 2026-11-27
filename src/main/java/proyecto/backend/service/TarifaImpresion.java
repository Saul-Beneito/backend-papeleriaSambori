package proyecto.backend.service;

import java.util.Map;

import org.springframework.stereotype.Component;

/**
 * Tarifas de la tienda para fotocopias, encuadernación, plastificado y fotografías.
 * Todos los precios están en euros.
 */
@Component
public class TarifaImpresion {

    // Límites de hojas de cada tramo de precio: "hasta 10 hojas", "hasta 100", etc.
    private static final int[] TRAMOS_80G = {10, 100, 200, 300};
    private static final int[] TRAMOS_80G_A4_COLOR = {10, 25, 50, 100};
    private static final int[] TRAMOS_PAPEL_GRUESO = {5, 10, 20, 30};

    // Precio por copia según el número de páginas que se encuadernan.
    private static final Map<Integer, Double> ENCUADERNADO = Map.ofEntries(
            Map.entry(6, 1.60), Map.entry(8, 1.80), Map.entry(10, 2.00), Map.entry(12, 2.50),
            Map.entry(14, 3.00), Map.entry(16, 3.20), Map.entry(18, 3.30), Map.entry(20, 3.50),
            Map.entry(22, 3.80), Map.entry(24, 4.00), Map.entry(26, 4.20), Map.entry(28, 4.40),
            Map.entry(30, 4.60), Map.entry(32, 4.80), Map.entry(34, 5.00), Map.entry(36, 5.20),
            Map.entry(38, 5.40), Map.entry(40, 5.60), Map.entry(46, 5.80), Map.entry(50, 6.00));

    /**
     * Precio de cada hoja impresa.
     *
     * @param tipoFotocopia tipo indicado por el cliente, en minúsculas ("color", "blanco y negro", "doble cara")
     * @param hojas         hojas de todo el pedido, contando las copias (decide el tramo de precio)
     */
    public double precioHoja(String tipoFotocopia, String tamano, String gramaje, boolean color, String caras, int hojas) {
        boolean a3 = "A3".equals(tamano);

        // Tarifa antigua "doble cara" pedida a una sola cara.
        if (tipoFotocopia.contains("doble") && "1".equals(caras)) {
            return 0.08;
        }
        if ("2".equals(caras) && ("185g".equals(gramaje) || "200g".equals(gramaje))) {
            return color ? 0.40 : 0.30;
        }
        if ("80g".equals(gramaje)) {
            if (a3) {
                return color ? tramo(hojas, TRAMOS_80G, 0.70, 0.60, 0.50, 0.40, 0.30)
                        : tramo(hojas, TRAMOS_80G, 0.40, 0.30, 0.28, 0.26, 0.24);
            }
            return color ? tramo(hojas, TRAMOS_80G_A4_COLOR, 0.40, 0.35, 0.30, 0.25, 0.20)
                    : tramo(hojas, TRAMOS_80G, 0.15, 0.10, 0.09, 0.08, 0.07);
        }

        // Papel grueso (185 g o 200 g). En A3 los dos gramajes cuestan lo mismo.
        if (a3) {
            return color ? tramo(hojas, TRAMOS_PAPEL_GRUESO, 1.50, 1.40, 1.30, 1.20, 1.10)
                    : tramo(hojas, TRAMOS_PAPEL_GRUESO, 1.20, 1.10, 1.00, 0.90, 0.80);
        }
        if ("200g".equals(gramaje)) {
            return color ? tramo(hojas, TRAMOS_PAPEL_GRUESO, 1.90, 1.80, 1.70, 1.60, 1.50)
                    : tramo(hojas, TRAMOS_PAPEL_GRUESO, 1.40, 1.30, 1.20, 1.10, 1.00);
        }
        return color ? tramo(hojas, TRAMOS_PAPEL_GRUESO, 1.15, 1.10, 1.00, 0.90, 0.80)
                : tramo(hojas, TRAMOS_PAPEL_GRUESO, 0.90, 0.80, 0.70, 0.60, 0.50);
    }

    /** Precio del plastificado por copia. */
    public double precioPlastificado(String tamano) {
        return "A3".equals(tamano) ? 3.80 : 1.90;
    }

    /** Precio de la encuadernación por copia; "ninguno" o un valor desconocido cuesta 0. */
    public double precioEncuadernado(String encuadernado) {
        try {
            return ENCUADERNADO.getOrDefault(Integer.parseInt(encuadernado), 0.0);
        } catch (NumberFormatException exception) {
            return 0.0;
        }
    }

    /** Precio de cada copia de una fotografía. */
    public double precioFotografia(String tipoImpresion, String tamano) {
        return switch (tipoImpresion.toLowerCase()) {
            case "fotomontaje" -> 1.80;
            case "borde" -> switch (tamano.toLowerCase()) {
                case "10x15" -> 0.60;
                case "13x18" -> 0.80;
                default -> 1.00;
            };
            case "calendario-anual", "calendario-mensual" -> 1.00;
            case "mini-prints" -> "mini-4-7.5x7.5".equalsIgnoreCase(tamano) ? 1.20 : 0.60;
            default -> switch (tamano.toLowerCase()) {
                case "10x15" -> 0.40;
                case "15x15" -> 0.70;
                default -> 0.75;
            };
        };
    }

    /** Devuelve el precio del primer tramo cuyo límite no se supera; si se superan todos, el último precio. */
    private double tramo(int hojas, int[] limites, double... precios) {
        for (int i = 0; i < limites.length; i++) {
            if (hojas <= limites[i]) {
                return precios[i];
            }
        }
        return precios[precios.length - 1];
    }
}
