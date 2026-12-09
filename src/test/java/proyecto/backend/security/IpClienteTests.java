package proyecto.backend.security;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

class IpClienteTests {

    @Test
    void soloSeFiaDeLaIpQueMandaElServidorDeLaWebConLaClave() {
        IpCliente ip = new IpCliente("clave-larga");
        MockHttpServletRequest peticion = new MockHttpServletRequest();
        peticion.setRemoteAddr("10.0.0.1");
        peticion.addHeader("X-Cliente-IP", "83.1.2.3");
        assertEquals("10.0.0.1", ip.de(peticion), "sin la clave no vale");

        peticion.addHeader("X-Proxy-Secreto", "otra");
        assertEquals("10.0.0.1", ip.de(peticion), "con una clave equivocada tampoco");

        MockHttpServletRequest buena = new MockHttpServletRequest();
        buena.setRemoteAddr("10.0.0.1");
        buena.addHeader("X-Cliente-IP", "83.1.2.3");
        buena.addHeader("X-Proxy-Secreto", "clave-larga");
        assertEquals("83.1.2.3", ip.de(buena));
        assertEquals("10.0.0.1", new IpCliente("").de(buena), "en local no hay clave y se usa la IP real");
    }
}
