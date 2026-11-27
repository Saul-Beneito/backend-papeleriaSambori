package proyecto.backend.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import proyecto.backend.dto.ActualizarUsuarioDTO;
import proyecto.backend.dto.LoginDTO;
import proyecto.backend.model.Usuario;
import proyecto.backend.repository.UsuarioRepository;

/** Código de verificación e inicio de sesión por nombre. No necesita base de datos ni correo. */
class VerificacionUsuarioTests {

    private static final String EMAIL = "ana@ejemplo.test";

    private final UsuarioRepository usuarios = mock(UsuarioRepository.class);
    private final JavaMailSender correo = mock(JavaMailSender.class);
    private final BCryptPasswordEncoder codificador = new BCryptPasswordEncoder(4);
    private final UsuarioService servicio = new UsuarioService(usuarios, codificador, correo, "tienda@ejemplo.test",
            mock(SesionService.class));
    private final Usuario ana = new Usuario(1L, "ana", EMAIL, codificador.encode("clave"), "CLIENTE");

    @BeforeEach
    void cuentaSinVerificar() {
        ana.setEmailVerificado(false);
        codigoEnviadoHace(Duration.ofMinutes(2));
        when(usuarios.findByEmail(EMAIL)).thenReturn(Optional.of(ana));
    }

    @Test
    void elCodigoReenviadoSirve() {
        assertTrue(servicio.reenviarCodigo(EMAIL));
        verify(correo).send(any(SimpleMailMessage.class));
        assertTrue(servicio.verificarEmail(EMAIL, ana.getCodigoVerificacion()));
        assertTrue(ana.isEmailVerificado());
    }

    @Test
    void unCodigoCaducadoSePuedeRenovar() {
        codigoEnviadoHace(Duration.ofMinutes(11));
        assertFalse(servicio.verificarEmail(EMAIL, "111111"));
        assertTrue(servicio.reenviarCodigo(EMAIL));
        assertTrue(servicio.verificarEmail(EMAIL, ana.getCodigoVerificacion()));
    }

    @Test
    void hayQueEsperarUnMinutoEntreEnvios() {
        codigoEnviadoHace(Duration.ofSeconds(30));
        assertFalse(servicio.reenviarCodigo(EMAIL));
        verify(correo, never()).send(any(SimpleMailMessage.class));
    }

    @Test
    void conLosIntentosAgotadosHayQueEsperarAQueCaduque() {
        for (int i = 0; i < 5; i++) {
            assertFalse(servicio.verificarEmail(EMAIL, "000000"));
        }
        assertFalse(servicio.verificarEmail(EMAIL, "111111"));
        assertFalse(servicio.reenviarCodigo(EMAIL));

        ana.setCodigoVerificacionExpira(Instant.now().minusSeconds(1));
        assertTrue(servicio.reenviarCodigo(EMAIL));
        assertNotNull(ana.getCodigoVerificacion());
        assertTrue(servicio.verificarEmail(EMAIL, ana.getCodigoVerificacion()));
    }

    @Test
    void noSeEnviaNadaACuentasVerificadasNiInexistentes() {
        ana.setEmailVerificado(true);
        assertTrue(servicio.reenviarCodigo(EMAIL));
        assertTrue(servicio.reenviarCodigo("nadie@ejemplo.test"));
        verify(correo, never()).send(any(SimpleMailMessage.class));
    }

    @Test
    void conNombresRepetidosSoloSeEntraConElEmail() {
        Usuario otra = new Usuario(2L, "ana", "otra@ejemplo.test", codificador.encode("otra"), "CLIENTE");
        when(usuarios.findByNombreIgnoreCase("ana")).thenReturn(List.of(ana, otra));
        assertTrue(servicio.login(new LoginDTO("ana", "clave")).isEmpty());
        assertEquals(ana, servicio.login(new LoginDTO(EMAIL, "clave")).orElseThrow());
    }

    @Test
    void elEmailNoDistingueMayusculas() {
        when(usuarios.findByEmailIgnoreCase("Ana@Ejemplo.test")).thenReturn(List.of(ana));
        assertEquals(ana, servicio.login(new LoginDTO("Ana@Ejemplo.test", "clave")).orElseThrow());
    }

    @Test
    void cambiarLaContrasenaPideLaActual() {
        when(usuarios.findById(1L)).thenReturn(Optional.of(ana));
        when(usuarios.save(any(Usuario.class))).thenAnswer(llamada -> llamada.getArgument(0));
        assertThrows(IllegalArgumentException.class, () -> cambiar(null, null, "contraseña-nueva", "mal"));
        assertThrows(IllegalArgumentException.class, () -> cambiar(null, null, "contraseña-nueva", null));
        assertTrue(codificador.matches("clave", ana.getPassword()));

        cambiar(null, null, "contraseña-nueva", "clave");
        assertTrue(codificador.matches("contraseña-nueva", ana.getPassword()));
    }

    @Test
    void seRechazanLosDatosNoValidos() {
        when(usuarios.findById(1L)).thenReturn(Optional.of(ana));
        assertThrows(IllegalArgumentException.class, () -> cambiar("  ", null, null, null));
        assertThrows(IllegalArgumentException.class, () -> cambiar(null, "noesunemail", null, null));
        assertThrows(IllegalArgumentException.class, () -> cambiar(null, null, "a", "clave"));
        assertThrows(IllegalArgumentException.class, () -> cambiar(null, null, "a".repeat(73), "clave"));
        assertThrows(IllegalArgumentException.class, () -> Validacion.precio(-5.0));
        assertThrows(IllegalArgumentException.class, () -> Validacion.precio(Double.NaN));
    }

    private Optional<Usuario> cambiar(String nombre, String email, String nueva, String actual) {
        return servicio.actualizarUsuario(1L, new ActualizarUsuarioDTO(nombre, email, nueva, actual), true);
    }

    private void codigoEnviadoHace(Duration tiempo) {
        ana.setCodigoVerificacion("111111");
        ana.setCodigoVerificacionExpira(Instant.now().minus(tiempo).plus(Duration.ofMinutes(10)));
        ana.setIntentosVerificacion(0);
    }
}
