
package cl.milsabores.api.security;

import cl.milsabores.api.auth.controller.AuthController;
import cl.milsabores.api.auth.service.AuthService;
import cl.milsabores.api.usuario.controller.UsuariosController;
import cl.milsabores.api.usuario.entity.SesionRefresh;
import cl.milsabores.api.usuario.entity.Usuario;
import cl.milsabores.api.usuario.repository.SesionRefreshRepository;
import cl.milsabores.api.usuario.repository.UsuarioRepository;
import cl.milsabores.api.usuario.service.UsuariosService;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import static org.junit.jupiter.api.Assertions.*;

@WebMvcTest(
        controllers = {
                AuthController.class,
                UsuariosController.class
        },
        properties = {
                "app.issuer=pasteleria-api-test",
                "app.audience=pasteleria-web-test",
                "app.origin=https://frontend.example",
                "app.cookie-secure=true",
                "app.refresh-days=7",
                "app.key-directory=target/security-http-test-keys"
        }
)
@Import(Seguridad.class)
class SeguridadHttpTest {

    private static final String ISSUER = "pasteleria-api-test";
    private static final String AUDIENCE = "pasteleria-web-test";
    private static final String USUARIO = "usuario-test-001";
    private static final String SID = "sesion-test-001";
    private static final int VERSION = 3;

    @Autowired
    MockMvc mvc;

    @Autowired
    JwtEncoder encoder;

    @MockitoBean
    UsuarioRepository usuarios;

    @MockitoBean
    SesionRefreshRepository sesiones;

    @MockitoBean
    UsuariosService usuariosService;

    @MockitoBean
    AuthService authService;

    // DATOS Y METODOS AUXILIARES

    private Usuario usuario(String rol) {
        Usuario u = new Usuario();

        u.id = USUARIO;
        u.rol = rol;
        u.activo = true;
        u.tokenVersion = VERSION;
        u.nombre = "Usuario de prueba";
        u.correo = "usuario@example.com";

        return u;
    }

    private Usuario usuarioValido(String rol) {
        Usuario u = usuario(rol);

        when(usuarios.findById(USUARIO))
                .thenReturn(Optional.of(u));

        return u;
    }

    private SesionRefresh sesion(Usuario u) {
        SesionRefresh s = new SesionRefresh();

        s.hash = SID;
        s.usuario = u;
        s.revocada = false;
        s.vence = Instant.now().plusSeconds(3600);

        return s;
    }

    private SesionRefresh sesionValida(Usuario u) {
        SesionRefresh s = sesion(u);

        when(sesiones.findById(SID))
                .thenReturn(Optional.of(s));

        return s;
    }

    private String token(
            String issuer,
            String audience,
            String sid,
            int version,
            String rol,
            Instant expiracion) {

        var claims = JwtClaimsSet.builder()
                .issuer(issuer)
                .audience(List.of(audience))
                .subject(USUARIO)
                .issuedAt(Instant.now().minusSeconds(600))
                .expiresAt(expiracion)
                .claim("rol", rol)
                .claim("ver", version);

        if (sid != null) {
            claims.claim("sid", sid);
        }

        return encoder.encode(
                JwtEncoderParameters.from(claims.build())
        ).getTokenValue();
    }

    private String tokenValido() {
        return token(
                ISSUER,
                AUDIENCE,
                SID,
                VERSION,
                "admin",
                Instant.now().plusSeconds(600));
    }

    private ResultActions consultar(String token)
            throws Exception {

        return mvc.perform(
                get("/api/v1/usuarios")
                        .header(
                                HttpHeaders.AUTHORIZATION,
                                "Bearer " + token));
    }

    private void verificarNoAutorizado(String token)
            throws Exception {

        consultar(token)
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.mensaje")
                        .value("Debes iniciar sesión."));

        verify(usuarios, never())
                .findByActivoTrueOrderByNombre();
    }

    // AUTENTICACION VALIDA

    @Test
    void aceptaJwtFirmadoConSesionVigente()
            throws Exception {

        Usuario u = usuarioValido("admin");
        sesionValida(u);

        when(usuarios.findByActivoTrueOrderByNombre())
                .thenReturn(List.of());

        consultar(tokenValido())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray());

        verify(usuarios).findById(USUARIO);
        verify(sesiones).findById(SID);
        verify(usuarios).findByActivoTrueOrderByNombre();
    }

    // AUTORIZACION SEGUN ROL REAL

    @Test
    void rolDelJwtNoReemplazaRolActualDeBaseDeDatos()
            throws Exception {

        Usuario u = usuarioValido("cliente");
        sesionValida(u);

        // El JWT declara admin, pero el usuario real es cliente.
        consultar(tokenValido())
                .andExpect(status().isForbidden());

        verify(usuarios).findById(USUARIO);
        verify(sesiones).findById(SID);

        verify(usuarios, never())
                .findByActivoTrueOrderByNombre();
    }

    // VALIDACION CRIPTOGRAFICA Y DE CLAIMS

    @Test
    void rechazaJwtConAudienciaIncorrecta()
            throws Exception {

        String jwt = token(
                ISSUER,
                "otra-aplicacion",
                SID,
                VERSION,
                "admin",
                Instant.now().plusSeconds(600));

        verificarNoAutorizado(jwt);

        verifyNoInteractions(usuarios, sesiones);
    }

    @Test
    void rechazaJwtConEmisorIncorrecto()
            throws Exception {

        String jwt = token(
                "emisor-no-autorizado",
                AUDIENCE,
                SID,
                VERSION,
                "admin",
                Instant.now().plusSeconds(600));

        verificarNoAutorizado(jwt);

        verifyNoInteractions(usuarios, sesiones);
    }

    @Test
    void rechazaJwtExpirado()
            throws Exception {

        String jwt = token(
                ISSUER,
                AUDIENCE,
                SID,
                VERSION,
                "admin",
                Instant.now().minusSeconds(300));

        verificarNoAutorizado(jwt);

        verifyNoInteractions(usuarios, sesiones);
    }

    // VALIDACION DE SESIONES


    @Test
    void rechazaJwtSinIdentificadorDeSesion() throws Exception {
        verificarNoAutorizado(token(
                ISSUER, AUDIENCE, null, VERSION, "admin",
                Instant.now().plusSeconds(600)));

        verifyNoInteractions(usuarios, sesiones);
    }

    @Test
    void rechazaJwtConSesionInexistente()
            throws Exception {

        usuarioValido("admin");

        when(sesiones.findById(SID))
                .thenReturn(Optional.empty());

        verificarNoAutorizado(tokenValido());

        verify(sesiones).findById(SID);
    }

    @Test
    void rechazaJwtConSesionRevocada()
            throws Exception {

        Usuario u = usuarioValido("admin");
        SesionRefresh s = sesionValida(u);

        s.revocada = true;

        verificarNoAutorizado(tokenValido());

        verify(sesiones).findById(SID);
    }

    @Test
    void rechazaJwtConSesionExpirada()
            throws Exception {

        Usuario u = usuarioValido("admin");
        SesionRefresh s = sesionValida(u);

        s.vence = Instant.now().minusSeconds(300);

        verificarNoAutorizado(tokenValido());

        verify(sesiones).findById(SID);
    }

    @Test
    void rechazaSesionQuePerteneceAOtroUsuario()
            throws Exception {

        usuarioValido("admin");

        Usuario otro = usuario("admin");
        otro.id = "otro-usuario";

        sesionValida(otro);

        verificarNoAutorizado(tokenValido());

        verify(sesiones).findById(SID);
    }

    // VERSION DEL TOKEN

    @Test
    void rechazaJwtConVersionDesactualizada()
            throws Exception {

        Usuario u = usuarioValido("admin");
        sesionValida(u);

        String jwt = token(
                ISSUER,
                AUDIENCE,
                SID,
                VERSION - 1,
                "admin",
                Instant.now().plusSeconds(600));

        verificarNoAutorizado(jwt);

        verify(sesiones).findById(SID);
    }

    // ESTADO DE USUARIO

    @Test
    void rechazaJwtDeUsuarioInactivo()
            throws Exception {

        Usuario u = usuarioValido("admin");
        u.activo = false;

        verificarNoAutorizado(tokenValido());

        verify(usuarios).findById(USUARIO);
        verifyNoInteractions(sesiones);
    }

    @Test
    void rechazaJwtDeUsuarioInexistente()
            throws Exception {

        when(usuarios.findById(USUARIO))
                .thenReturn(Optional.empty());

        verificarNoAutorizado(tokenValido());

        verifyNoInteractions(sesiones);
    }

    // PROTECCION CSRF


@Test
void generaCookieCsrfConAtributosDeSeguridad()
        throws Exception {

    var resultado = mvc.perform(
            get("/api/v1/auth/csrf")
                    .secure(true))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.token").isNotEmpty())
            .andExpect(header().string(
                    HttpHeaders.SET_COOKIE,
                    containsString("XSRF-TOKEN=")))
            .andReturn();

    var cookie = resultado.getResponse()
            .getCookie("XSRF-TOKEN");

    assertNotNull(cookie);
    assertNotNull(cookie.getValue());
    assertFalse(cookie.getValue().isBlank());

    assertEquals("/", cookie.getPath());
    assertTrue(cookie.getSecure());
    assertFalse(cookie.isHttpOnly());

    assertEquals("Strict",
            cookie.getAttribute("SameSite"));

    verifyNoInteractions(usuarios, sesiones);
}


    private JwtClaimsSet.Builder claimsPrueba() {
        return JwtClaimsSet.builder()
                .issuer(ISSUER)
                .audience(List.of(AUDIENCE))
                .subject(USUARIO)
                .issuedAt(Instant.now())
                .expiresAt(Instant.now().plusSeconds(600))
                .claim("sid", SID)
                .claim("ver", VERSION)
                .claim("rol", "admin");
    }

    @org.junit.jupiter.params.ParameterizedTest
    @org.junit.jupiter.params.provider.ValueSource(
            strings = {"aud", "sub", "exp", "ver"})
    void rechazaJwtConClaimObligatorioAusente(String claim) throws Exception {
        var claims = claimsPrueba()
                .claims(m -> m.remove(claim))
                .build();

        String jwt = encoder.encode(
                JwtEncoderParameters.from(claims)).getTokenValue();

        verificarNoAutorizado(jwt);
        verifyNoInteractions(usuarios, sesiones);
    }

    @Test
    void rechazaJwtConVersionInvalida() throws Exception {
        for (Object version : List.of("3", -1, 3.5, 4294967299L)) {
            var claims = claimsPrueba()
                    .claim("ver", version)
                    .build();

            String jwt = encoder.encode(
                    JwtEncoderParameters.from(claims)).getTokenValue();

            verificarNoAutorizado(jwt);
        }
        verifyNoInteractions(usuarios, sesiones);
    }


    @Test
    void aplicaCabecerasDeSeguridadHttps() throws Exception {
        mvc.perform(get("/api/v1/auth/csrf").secure(true))
            .andExpect(status().isOk())
            .andExpect(header().string("X-Content-Type-Options", "nosniff"))
            .andExpect(header().string("X-Frame-Options", "DENY"))
            .andExpect(header().string("Cache-Control", containsString("no-store")))
            .andExpect(header().string(
                "Strict-Transport-Security", containsString("max-age=")));
    }

    @org.junit.jupiter.params.ParameterizedTest
    @org.junit.jupiter.params.provider.ValueSource(strings = {"sub", "sid"})
    void rechazaJwtConIdentificadorVacio(String claim) throws Exception {
        var claims = claimsPrueba().claim(claim, " ").build();

        verificarNoAutorizado(encoder.encode(
            JwtEncoderParameters.from(claims)).getTokenValue());

        verifyNoInteractions(usuarios, sesiones);
    }

    @Test
    void rechazaJwtConSidNumerico() throws Exception {
        var claims = claimsPrueba().claim("sid", 123).build();

        verificarNoAutorizado(encoder.encode(
            JwtEncoderParameters.from(claims)).getTokenValue());

        verifyNoInteractions(usuarios, sesiones);
    }

}
