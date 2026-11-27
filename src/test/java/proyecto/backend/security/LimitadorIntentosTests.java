package proyecto.backend.security;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;

import org.junit.jupiter.api.Test;

class LimitadorIntentosTests {

    private Instant ahora = Instant.parse("2026-01-01T10:00:00Z");
    private final LimitadorIntentos limitador = new LimitadorIntentos(new Clock() {
        @Override
        public Instant instant() {
            return ahora;
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zona) {
            return this;
        }
    });

    @Test
    void alSextoFalloSeBloqueaQuinceMinutos() {
        fallar("ana", "1.1.1.1", 5);
        assertFalse(limitador.intentar("ANA ", "1.1.1.1"));
        assertTrue(limitador.intentar("ana", "2.2.2.2"), "otra conexión no se ve afectada");
        assertTrue(limitador.intentar("juan", "1.1.1.1"), "otra cuenta tampoco");

        ahora = ahora.plus(Duration.ofMinutes(15));
        assertTrue(limitador.intentar("ana", "1.1.1.1"));
    }

    @Test
    void acertarBorraLosFallos() {
        fallar("ana", "1.1.1.1", 4);
        assertTrue(limitador.intentar("ana", "1.1.1.1"));
        limitador.acierto("ana", "1.1.1.1");
        fallar("ana", "1.1.1.1", 5);
    }

    @Test
    void probarMuchasCuentasTambienSeFrena() {
        for (int i = 0; i < 50; i++) {
            assertTrue(limitador.intentar("cuenta" + i, "1.1.1.1"));
        }
        assertFalse(limitador.intentar("otra", "1.1.1.1"));
    }

    private void fallar(String cuenta, String ip, int veces) {
        for (int i = 0; i < veces; i++) {
            assertTrue(limitador.intentar(cuenta, ip));
        }
    }
}
