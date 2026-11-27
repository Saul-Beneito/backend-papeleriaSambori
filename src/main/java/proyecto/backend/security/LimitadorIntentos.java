package proyecto.backend.security;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.stereotype.Component;

/**
 * Frena a quien prueba contraseñas: 5 fallos por cuenta y conexión, o 50 por conexión, cada 15 minutos.
 * La cuenta se bloquea solo para esa conexión, así nadie puede dejar fuera a otro usuario a propósito.
 * Se guarda en memoria: se pone a cero al reiniciar el servidor.
 */
@Component
public class LimitadorIntentos {

    private static final int MAX_POR_CUENTA = 5;
    private static final int MAX_POR_CONEXION = 50;
    private static final int MAX_ENTRADAS = 10_000;
    private static final Duration VENTANA = Duration.ofMinutes(15);

    private record Intentos(int cuantos, Instant fin) {
    }

    private final Map<String, Intentos> intentos = new ConcurrentHashMap<>();
    private final Clock reloj;

    public LimitadorIntentos() {
        this(Clock.systemUTC());
    }

    LimitadorIntentos(Clock reloj) {
        this.reloj = reloj;
    }

    /** Apunta un intento antes de comprobar la contraseña. Devuelve false si ya hay demasiados. */
    public boolean intentar(String cuenta, String ip) {
        limpiar();
        return sumar("ip|" + ip) <= MAX_POR_CONEXION && sumar(clave(cuenta, ip)) <= MAX_POR_CUENTA;
    }

    /** La contraseña era correcta: se olvidan los intentos de esa cuenta y el de esta vez no cuenta. */
    public void acierto(String cuenta, String ip) {
        intentos.remove(clave(cuenta, ip));
        intentos.computeIfPresent("ip|" + ip, (clave, actual) -> new Intentos(actual.cuantos() - 1, actual.fin()));
    }

    private int sumar(String clave) {
        Instant ahora = reloj.instant();
        return intentos.compute(clave, (k, actual) -> actual == null || !ahora.isBefore(actual.fin())
                ? new Intentos(1, ahora.plus(VENTANA))
                : new Intentos(actual.cuantos() + 1, actual.fin())).cuantos();
    }

    private void limpiar() {
        if (intentos.size() > MAX_ENTRADAS) {
            Instant ahora = reloj.instant();
            intentos.values().removeIf(actual -> !ahora.isBefore(actual.fin()));
        }
    }

    private static String clave(String cuenta, String ip) {
        return "cuenta|" + ip + "|" + cuenta.trim().toLowerCase(Locale.ROOT);
    }
}
