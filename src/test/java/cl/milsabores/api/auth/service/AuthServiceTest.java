
package cl.milsabores.api.auth.service;

import cl.milsabores.api.common.exception.ApiException;
import cl.milsabores.api.dtos.Dtos;
import cl.milsabores.api.usuario.entity.SesionRefresh;
import cl.milsabores.api.usuario.entity.Usuario;
import cl.milsabores.api.usuario.repository.SesionRefreshRepository;
import cl.milsabores.api.usuario.repository.UsuarioRepository;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    private static final String CORREO = "cliente@example.com";
    private static final String CLAVE = "ClaveDemo123!";
    private static final String HASH_CLAVE = "hash-bcrypt-simulado";
    private static final String REFRESH = "refresh-anterior-prueba";
    private static final String ISSUER = "pasteleria-api-test";
    private static final String AUDIENCE = "pasteleria-web-test";

    @Mock
    UsuarioRepository usuarios;

    @Mock
    SesionRefreshRepository sesiones;

    @Mock
    PasswordEncoder passwords;

    @Mock
    JwtEncoder encoder;

    AuthService servicio;

    @BeforeEach
    void preparar() {
        servicio = new AuthService(
                usuarios, sesiones, passwords, encoder, new LimitadorLogin(5, 60));

        servicio.issuer = ISSUER;
        servicio.audience = AUDIENCE;
        servicio.minutes = 15;
        servicio.days = 7;
    }

    // DATOS AUXILIARES

    private Usuario usuario() {
        Usuario u = new Usuario();

        u.id = "cliente-test-001";
        u.nombre = "Cliente";
        u.apellidos = "Prueba";
        u.correo = CORREO;
        u.claveHash = HASH_CLAVE;
        u.rol = "cliente";
        u.activo = true;
        u.tokenVersion = 3;

        return u;
    }

    private SesionRefresh sesion(Usuario u) {
        SesionRefresh s = new SesionRefresh();

        s.hash = AuthService.hash(REFRESH);
        s.usuario = u;
        s.revocada = false;
        s.vence = Instant.now().plusSeconds(3600);

        return s;
    }

    private SesionRefresh sesionRegistrada(Usuario u) {
        SesionRefresh s = sesion(u);

        when(sesiones.bloquear(s.hash))
                .thenReturn(Optional.of(s));

        return s;
    }

    private void prepararEncoder() {
        Jwt jwt = mock(Jwt.class);

        when(jwt.getTokenValue())
                .thenReturn("access-token-simulado");

        when(encoder.encode(any(JwtEncoderParameters.class)))
                .thenReturn(jwt);
    }

    private void verificarErrorLogin() {
        ApiException error = assertThrows(
                ApiException.class,
                () -> servicio.login(
                        new Dtos.Login(CORREO, CLAVE)));

        assertEquals(401, error.status);
        assertEquals(
                "Correo o contraseña incorrectos.",
                error.getMessage());

        verifyNoInteractions(sesiones, encoder);
    }

    private void verificarErrorRenovacion(String refresh) {
        ApiException error = assertThrows(
                ApiException.class,
                () -> servicio.renovar(refresh));

        assertEquals(401, error.status);
        assertEquals("Sesión vencida.", error.getMessage());

        verify(sesiones, never()).save(any());
        verifyNoInteractions(encoder);
    }

    // LOGIN

    @Test
    void rechazaLoginDeUsuarioInexistente() {
        when(usuarios.findByCorreo(CORREO))
                .thenReturn(Optional.empty());

        verificarErrorLogin();

        verify(passwords).matches(eq(CLAVE), anyString());
    }

    @Test
    void rechazaLoginDeUsuarioInactivo() {
        Usuario u = usuario();
        u.activo = false;

        when(usuarios.findByCorreo(CORREO))
                .thenReturn(Optional.of(u));

        verificarErrorLogin();

        verify(passwords).matches(eq(CLAVE), anyString());
    }

    @Test
    void rechazaLoginConClaveIncorrecta() {
        Usuario u = usuario();

        when(usuarios.findByCorreo(CORREO))
                .thenReturn(Optional.of(u));

        when(passwords.matches(CLAVE, HASH_CLAVE))
                .thenReturn(false);

        verificarErrorLogin();

        verify(passwords).matches(CLAVE, HASH_CLAVE);
    }

    @Test
    void loginNormalizaCorreoYGeneraSesionSegura() {
        Usuario u = usuario();

        when(usuarios.findByCorreo(CORREO))
                .thenReturn(Optional.of(u));

        when(passwords.matches(CLAVE, HASH_CLAVE))
                .thenReturn(true);

        prepararEncoder();

        var resultado = servicio.login(
                new Dtos.Login(
                        "  CLIENTE@EXAMPLE.COM  ", CLAVE));

        assertEquals(
                "access-token-simulado",
                resultado.accessToken());

        assertEquals(u.id, resultado.usuario().id());
        assertEquals(u.rol, resultado.usuario().rol());

        assertNotNull(resultado.refresh());
        assertEquals(64, resultado.refresh().length());

        var captor = ArgumentCaptor.forClass(
                SesionRefresh.class);

        verify(sesiones).save(captor.capture());

        SesionRefresh guardada = captor.getValue();

        assertEquals(
                AuthService.hash(resultado.refresh()),
                guardada.hash);

        assertNotEquals(
                resultado.refresh(),
                guardada.hash);

        assertEquals(64, guardada.hash.length());
        assertSame(u, guardada.usuario);
        assertFalse(guardada.revocada);
        assertTrue(guardada.vence.isAfter(Instant.now()));

        var jwtCaptor = ArgumentCaptor.forClass(
                JwtEncoderParameters.class);

        verify(encoder).encode(jwtCaptor.capture());

        var claims = jwtCaptor.getValue().getClaims();

        assertEquals(
                ISSUER,
                claims.getClaims().get("iss"));

        assertEquals(
                List.of(AUDIENCE),
                claims.getAudience());

        assertEquals(u.id, claims.getSubject());

        assertEquals(
                u.rol,
                claims.getClaims().get("rol"));

        assertEquals(
                u.tokenVersion,
                claims.getClaims().get("ver"));

        assertEquals(
                guardada.hash,
                claims.getClaims().get("sid"));

        assertEquals(
                900L,
                claims.getExpiresAt().getEpochSecond()
                        - claims.getIssuedAt().getEpochSecond());
    }

    // RENOVACION DE SESION

    @Test
    void rechazaRenovacionSinRefreshToken() {
        verificarErrorRenovacion(null);

        verifyNoInteractions(sesiones);
    }

    @Test
    void rechazaRenovacionDeSesionInexistente() {
        when(sesiones.bloquear(AuthService.hash(REFRESH)))
                .thenReturn(Optional.empty());

        verificarErrorRenovacion(REFRESH);
    }

    @Test
    void rechazaRenovacionDeSesionRevocada() {
        SesionRefresh s = sesionRegistrada(usuario());
        s.revocada = true;

        verificarErrorRenovacion(REFRESH);
    }

    @Test
    void rechazaRenovacionDeSesionExpirada() {
        SesionRefresh s = sesionRegistrada(usuario());
        s.vence = Instant.now().minusSeconds(3600);

        verificarErrorRenovacion(REFRESH);

        assertFalse(s.revocada);
    }

    @Test
    void rechazaRenovacionDeUsuarioInactivo() {
        Usuario u = usuario();
        u.activo = false;

        SesionRefresh s = sesionRegistrada(u);

        verificarErrorRenovacion(REFRESH);

        assertFalse(s.revocada);
    }

    @Test
    void renovacionRevocaSesionAnteriorYGeneraOtra() {
        Usuario u = usuario();
        SesionRefresh anterior = sesionRegistrada(u);

        prepararEncoder();

        var resultado = servicio.renovar(REFRESH);

        assertTrue(anterior.revocada);
        assertNotNull(resultado.refresh());
        assertNotEquals(REFRESH, resultado.refresh());

        var captor = ArgumentCaptor.forClass(
                SesionRefresh.class);

        verify(sesiones).save(captor.capture());

        SesionRefresh nueva = captor.getValue();

        assertNotSame(anterior, nueva);
        assertNotEquals(anterior.hash, nueva.hash);

        assertEquals(
                AuthService.hash(resultado.refresh()),
                nueva.hash);

        assertSame(u, nueva.usuario);
        assertFalse(nueva.revocada);
        assertTrue(nueva.vence.isAfter(Instant.now()));

        assertEquals(
                "access-token-simulado",
                resultado.accessToken());

        verify(sesiones).bloquear(AuthService.hash(REFRESH));
        verifyNoInteractions(passwords, usuarios);
    }

    // CIERRE DE SESION

    @Test
    void logoutSinRefreshNoRealizaOperaciones() {
        assertDoesNotThrow(() -> servicio.salir(null));

        verifyNoInteractions(
                usuarios, sesiones, passwords, encoder);
    }

    @Test
    void logoutDeSesionInexistenteEsIdempotente() {
        when(sesiones.bloquear(AuthService.hash(REFRESH)))
                .thenReturn(Optional.empty());

        assertDoesNotThrow(() -> servicio.salir(REFRESH));

        verify(sesiones).bloquear(AuthService.hash(REFRESH));
        verify(sesiones, never()).save(any());
        verifyNoInteractions(encoder);
    }

    @Test
    void logoutRevocaSesionExistente() {
        SesionRefresh s = sesionRegistrada(usuario());

        servicio.salir(REFRESH);

        assertTrue(s.revocada);

        verify(sesiones).bloquear(AuthService.hash(REFRESH));
        verifyNoInteractions(encoder);
    }

    @Test
    void hashFicticioNuncaAutorizaUsuarioInexistente() {
        when(usuarios.findByCorreo(CORREO))
                .thenReturn(Optional.empty());

        when(passwords.matches(eq(CLAVE), anyString()))
                .thenReturn(true);

        verificarErrorLogin();
        verify(passwords).matches(eq(CLAVE), anyString());
    }


    @Test
    void bloqueaLoginTrasCincoIntentos() {
        when(usuarios.findByCorreo(CORREO))
                .thenReturn(Optional.empty());

        for (int i = 0; i < 5; i++) {
            verificarErrorLogin();
        }

        var error = assertThrows(ApiException.class,
            () -> servicio.login(new Dtos.Login(CORREO, CLAVE)));

        assertEquals(429, error.status);

        verify(usuarios, times(5)).findByCorreo(CORREO);
        verify(passwords, times(5)).matches(eq(CLAVE), anyString());
        verifyNoInteractions(sesiones, encoder);
    }

}
