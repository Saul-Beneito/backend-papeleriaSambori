package proyecto.backend.security;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import jakarta.servlet.http.HttpServletRequest;

/**
 * IP de quien hace la petición, para el límite de intentos. En Google Cloud las peticiones llegan a
 * través del servidor de la web, así que todas traerían su IP: ese servidor envía la del cliente en
 * {@code X-Cliente-IP} junto con una clave compartida ({@code PROXY_SECRETO}). Sin la clave correcta
 * la cabecera se ignora, para que nadie pueda inventarse IPs y saltarse el límite.
 */
@Component
public class IpCliente {

    private final byte[] secreto;

    public IpCliente(@Value("${app.proxy.secreto:}") String secreto) {
        this.secreto = secreto.getBytes(StandardCharsets.UTF_8);
    }

    public String de(HttpServletRequest peticion) {
        String clave = peticion.getHeader("X-Proxy-Secreto");
        String ip = peticion.getHeader("X-Cliente-IP");
        if (secreto.length > 0 && clave != null && ip != null && !ip.isBlank()
                && MessageDigest.isEqual(secreto, clave.getBytes(StandardCharsets.UTF_8))) {
            return ip.strip();
        }
        return peticion.getRemoteAddr();
    }
}
