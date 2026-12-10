
package cl.milsabores.api.usuario.service;

import cl.milsabores.api.common.Ubicaciones;
import cl.milsabores.api.common.exception.ApiException;
import cl.milsabores.api.dtos.Dtos;
import cl.milsabores.api.usuario.entity.Usuario;
import cl.milsabores.api.usuario.entity.SesionRefresh;
import cl.milsabores.api.usuario.repository.UsuarioRepository;
import cl.milsabores.api.usuario.repository.SesionRefreshRepository;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class UsuariosServiceTest {

    @Mock
    UsuarioRepository repo;

    @Mock
    PasswordEncoder passwords;

    @Mock
    Ubicaciones ubicaciones;

    @Mock
    SesionRefreshRepository sesiones;

    UsuariosService servicio;

    @BeforeEach
    void configurar() {
        servicio = new UsuariosService(
                repo, passwords, ubicaciones, sesiones);
    }

    private Usuario usuario(String rol) {
        Usuario u = new Usuario();

        u.id = "usuario-test";
        u.run = "123456785";
        u.correo = "cliente@gmail.com";
        u.nombre = "Juan";
        u.apellidos = "Perez";
        u.direccion = "Calle 123";
        u.region = "Metropolitana de Santiago";
        u.comuna = "Melipilla";
        u.rol = rol;
        u.activo = true;
        u.claveHash = "hash-anterior";
        u.tokenVersion = 1;

        return u;
    }

    private Dtos.UsuarioEntrada entrada(
            String run,
            String correo,
            String clave,
            String confirmacion,
            String rol) {

        return new Dtos.UsuarioEntrada(
                run,
                "Juan",
                "Perez",
                correo,
                clave,
                confirmacion,
                "Calle 123",
                "Metropolitana de Santiago",
                "Melipilla",
                rol);
    }

    private void simularGuardado() {
        when(repo.save(any(Usuario.class)))
                .thenAnswer(inv -> inv.getArgument(0));
    }

    // BUSQUEDA DE USUARIOS

    @Test
    void encuentraUsuarioActivo() {
        Usuario u = usuario("cliente");

        when(repo.findById(u.id))
                .thenReturn(Optional.of(u));

        assertSame(u, servicio.buscar(u.id));
    }

    @Test
    void rechazaUsuarioInexistente() {
        when(repo.findById("inexistente"))
                .thenReturn(Optional.empty());

        ApiException error = assertThrows(
                ApiException.class,
                () -> servicio.buscar("inexistente"));

        assertEquals(404, error.status);
    }

    @Test
    void rechazaUsuarioInactivo() {
        Usuario u = usuario("cliente");
        u.activo = false;

        when(repo.findById(u.id))
                .thenReturn(Optional.of(u));

        ApiException error = assertThrows(
                ApiException.class,
                () -> servicio.buscar(u.id));

        assertEquals(404, error.status);
    }

    // VALIDACION DE RUN

    @ParameterizedTest
    @ValueSource(strings = {
            "123456785",
            "12345670K",
            "123456750"
    })
    void aceptaRunValido(String run) {
        assertTrue(UsuariosService.runValido(run));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "",
            "123",
            "123456784",
            "12.345.678-5",
            "ABCDEFGHK"
    })
    void rechazaRunInvalido(String run) {
        assertFalse(UsuariosService.runValido(run));
    }

    @Test
    void rechazaRegistroConRunInvalido() {
        var dto = entrada(
                "123456784",
                "cliente@gmail.com",
                "Clave123",
                "Clave123",
                "cliente");

        ApiException error = assertThrows(
                ApiException.class,
                () -> servicio.guardar(null, dto, false));

        assertEquals(400, error.status);
        assertTrue(error.getMessage().contains("RUN"));

        verify(repo, never()).save(any(Usuario.class));
    }

    @Test
    void rechazaModificacionDelRun() {
        Usuario u = usuario("cliente");

        when(repo.findById(u.id))
                .thenReturn(Optional.of(u));

        var dto = entrada(
                "12345670K",
                u.correo,
                null,
                null,
                "cliente");

        ApiException error = assertThrows(
                ApiException.class,
                () -> servicio.guardar(u.id, dto, true));

        assertEquals(400, error.status);
        assertEquals(
                "El RUN no puede cambiar una vez registrada la cuenta.",
                error.getMessage());
    }

    // REGISTRO Y DUPLICADOS

    @Test
    void registraUsuarioCorrectamente() {
        simularGuardado();

        when(passwords.encode("Clave123"))
                .thenReturn("hash-seguro");

        var dto = entrada(
                "123456785",
                "cliente@gmail.com",
                "Clave123",
                "Clave123",
                "cliente");

        Usuario resultado =
                servicio.guardar(null, dto, false);

        assertNotNull(resultado.id);
        assertEquals("cliente", resultado.rol);
        assertEquals("hash-seguro", resultado.claveHash);
        assertEquals(1, resultado.tokenVersion);
        assertTrue(resultado.activo);

        verify(ubicaciones).validar(
                "Metropolitana de Santiago", "Melipilla");

        verify(repo).save(resultado);
    }

    @Test
    void registroPublicoNoPermiteAutoAsignarseAdmin() {
        simularGuardado();

        when(passwords.encode("Clave123"))
                .thenReturn("hash-seguro");

        var dto = entrada(
                "123456785",
                "cliente@gmail.com",
                "Clave123",
                "Clave123",
                "admin");

        Usuario resultado =
                servicio.guardar(null, dto, false);

        assertEquals("cliente", resultado.rol);
    }

    @Test
    void administradorPuedeRegistrarVendedor() {
        simularGuardado();

        when(passwords.encode("Clave123"))
                .thenReturn("hash-seguro");

        var dto = entrada(
                "123456785",
                "vendedor@gmail.com",
                "Clave123",
                "Clave123",
                "vendedor");

        Usuario resultado =
                servicio.guardar(null, dto, true);

        assertEquals("vendedor", resultado.rol);
    }

    @Test
    void asignaRolClienteCuandoAdminNoIndicaRol() {
        simularGuardado();

        when(passwords.encode("Clave123"))
                .thenReturn("hash-seguro");

        var dto = entrada(
                "123456785",
                "cliente@gmail.com",
                "Clave123",
                "Clave123",
                null);

        Usuario resultado =
                servicio.guardar(null, dto, true);

        assertEquals("cliente", resultado.rol);
    }

    @Test
    void rechazaRunDuplicado() {
        when(repo.existsByRunAndIdNot(
                eq("123456785"), anyString()))
                .thenReturn(true);

        var dto = entrada(
                "123456785",
                "cliente@gmail.com",
                "Clave123",
                "Clave123",
                "cliente");

        ApiException error = assertThrows(
                ApiException.class,
                () -> servicio.guardar(null, dto, false));

        assertEquals(409, error.status);

        verify(repo, never()).save(any(Usuario.class));
    }

    @Test
    void rechazaCorreoDuplicado() {
        when(repo.existsByCorreoAndIdNot(
                eq("cliente@gmail.com"), anyString()))
                .thenReturn(true);

        var dto = entrada(
                "123456785",
                "cliente@gmail.com",
                "Clave123",
                "Clave123",
                "cliente");

        ApiException error = assertThrows(
                ApiException.class,
                () -> servicio.guardar(null, dto, false));

        assertEquals(409, error.status);

        verify(repo, never()).save(any(Usuario.class));
    }

    @Test
    void rechazaDominioDeCorreoNoAutorizado() {
        var dto = entrada(
                "123456785",
                "cliente@hotmail.com",
                "Clave123",
                "Clave123",
                "cliente");

        ApiException error = assertThrows(
                ApiException.class,
                () -> servicio.guardar(null, dto, false));

        assertEquals(400, error.status);
        assertTrue(error.getMessage().contains("dominio"));
    }

    @Test
    void rechazaRolDesconocido() {
        var dto = entrada(
                "123456785",
                "cliente@gmail.com",
                "Clave123",
                "Clave123",
                "superusuario");

        ApiException error = assertThrows(
                ApiException.class,
                () -> servicio.guardar(null, dto, true));

        assertEquals(400, error.status);
        assertEquals("Rol inválido.", error.getMessage());
    }

    // CONTRASENAS

    @Test
    void rechazaContrasenaNulaEnRegistro() {
        var dto = entrada(
                "123456785",
                "cliente@gmail.com",
                null,
                null,
                "cliente");

        ApiException error = assertThrows(
                ApiException.class,
                () -> servicio.guardar(null, dto, false));

        assertEquals(400, error.status);

        verify(passwords, never()).encode(anyString());
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "",
            "12345678",
            "abcdefgh",
            "abc123",
            "Clave123456",
            "Clave@123"
    })
    void rechazaContrasenaConFormatoInvalido(String clave) {
        var dto = entrada(
                "123456785",
                "cliente@gmail.com",
                clave,
                clave,
                "cliente");

        ApiException error = assertThrows(
                ApiException.class,
                () -> servicio.guardar(null, dto, false));

        assertEquals(400, error.status);

        verify(passwords, never()).encode(anyString());
    }

    @Test
    void rechazaConfirmacionDeContrasenaIncorrecta() {
        var dto = entrada(
                "123456785",
                "cliente@gmail.com",
                "Clave123",
                "Otra1234",
                "cliente");

        ApiException error = assertThrows(
                ApiException.class,
                () -> servicio.guardar(null, dto, false));

        assertEquals(400, error.status);
    }

    @Test
    void administradorNoPuedeCambiarClaveDeOtroUsuario() {
        Usuario u = usuario("cliente");

        when(repo.findById(u.id))
                .thenReturn(Optional.of(u));

        var dto = entrada(
                u.run,
                u.correo,
                "Nueva123",
                "Nueva123",
                "cliente");

        ApiException error = assertThrows(
                ApiException.class,
                () -> servicio.guardar(u.id, dto, true));

        assertEquals(403, error.status);

        verify(passwords, never()).encode(anyString());

        assertEquals("hash-anterior", u.claveHash);
        assertEquals(1, u.tokenVersion);
    }

    @Test
    void cambioDeClaveRevocaSesiones() {
        Usuario u = usuario("cliente");
        SesionRefresh sesion = new SesionRefresh();

        when(repo.findById(u.id))
                .thenReturn(Optional.of(u));

        when(sesiones.findByUsuarioId(u.id))
                .thenReturn(List.of(sesion));

        when(passwords.encode("Nueva123"))
                .thenReturn("hash-nuevo");

        simularGuardado();

        var dto = entrada(
                u.run,
                u.correo,
                "Nueva123",
                "Nueva123",
                "cliente");

        Usuario resultado =
                servicio.guardar(u.id, dto, false);

        assertTrue(sesion.revocada);
        assertEquals("hash-nuevo", resultado.claveHash);
        assertEquals(2, resultado.tokenVersion);
    }

    // ROLES Y CONTROL DE ACCESO

    @Test
    void actualizacionSinCambioDeClaveConservaHash() {
        Usuario u = usuario("cliente");

        when(repo.findById(u.id))
                .thenReturn(Optional.of(u));

        simularGuardado();

        var dto = entrada(
                u.run, u.correo,
                null, null, "cliente");

        Usuario resultado =
                servicio.guardar(u.id, dto, true);

        assertEquals("hash-anterior", resultado.claveHash);
        assertEquals(1, resultado.tokenVersion);

        verifyNoInteractions(passwords, sesiones);
    }

    @Test
    void usuarioNoPuedeCambiarSuPropioRol() {
        Usuario u = usuario("cliente");

        when(repo.findById(u.id))
                .thenReturn(Optional.of(u));

        simularGuardado();

        var dto = entrada(
                u.run, u.correo,
                null, null, "admin");

        Usuario resultado =
                servicio.guardar(u.id, dto, false);

        assertEquals("cliente", resultado.rol);
        assertEquals(1, resultado.tokenVersion);
    }

    @Test
    void cambioDeRolRevocaSesiones() {
        Usuario u = usuario("cliente");
        SesionRefresh sesion = new SesionRefresh();

        when(repo.findById(u.id))
                .thenReturn(Optional.of(u));

        when(sesiones.findByUsuarioId(u.id))
                .thenReturn(List.of(sesion));

        simularGuardado();

        var dto = entrada(
                u.run, u.correo,
                null, null, "vendedor");

        Usuario resultado =
                servicio.guardar(u.id, dto, true);

        assertEquals("vendedor", resultado.rol);
        assertTrue(sesion.revocada);
        assertEquals(2, resultado.tokenVersion);
    }

    @Test
    void protegeRolDelUltimoAdministrador() {
        Usuario u = usuario("admin");

        when(repo.findById(u.id))
                .thenReturn(Optional.of(u));

        when(repo.bloquearAdministradores())
                .thenReturn(List.of(u));

        var dto = entrada(
                u.run, u.correo,
                null, null, "cliente");

        ApiException error = assertThrows(
                ApiException.class,
                () -> servicio.guardar(u.id, dto, true));

        assertEquals(409, error.status);
        assertEquals("admin", u.rol);
    }

    @Test
    void permiteCambiarRolSiExisteOtroAdministrador() {
        Usuario u = usuario("admin");
        Usuario otro = usuario("admin");
        otro.id = "otro-admin";

        when(repo.findById(u.id))
                .thenReturn(Optional.of(u));

        when(repo.bloquearAdministradores())
                .thenReturn(List.of(u, otro));

        when(sesiones.findByUsuarioId(u.id))
                .thenReturn(List.of());

        simularGuardado();

        var dto = entrada(
                u.run, u.correo,
                null, null, "vendedor");

        Usuario resultado =
                servicio.guardar(u.id, dto, true);

        assertEquals("vendedor", resultado.rol);
        assertEquals(2, resultado.tokenVersion);
    }

    @Test
    void permiteConservarCorreoInternoDePasteleria() {
        Usuario u = usuario("admin");
        u.correo = "admin@pasteleria.cl";

        when(repo.findById(u.id))
                .thenReturn(Optional.of(u));

        simularGuardado();

        var dto = entrada(
                u.run, u.correo,
                null, null, "admin");

        Usuario resultado =
                servicio.guardar(u.id, dto, true);

        assertEquals(
                "admin@pasteleria.cl",
                resultado.correo);
    }

    // ELIMINACION LOGICA

    @Test
    void impideEliminarCuentaPropia() {
        Usuario u = usuario("admin");

        when(repo.findById(u.id))
                .thenReturn(Optional.of(u));

        ApiException error = assertThrows(
                ApiException.class,
                () -> servicio.eliminar(u.id, u.id));

        assertEquals(409, error.status);
        assertTrue(u.activo);
    }

    @Test
    void impideEliminarUltimoAdministrador() {
        Usuario u = usuario("admin");

        when(repo.findById(u.id))
                .thenReturn(Optional.of(u));

        when(repo.bloquearAdministradores())
                .thenReturn(List.of(u));

        ApiException error = assertThrows(
                ApiException.class,
                () -> servicio.eliminar(u.id, "otro"));

        assertEquals(409, error.status);
        assertTrue(u.activo);
    }

    @Test
    void eliminaUsuarioDeFormaLogica() {
        Usuario u = usuario("cliente");

        when(repo.findById(u.id))
                .thenReturn(Optional.of(u));

        servicio.eliminar(u.id, "admin");

        assertFalse(u.activo);
        assertEquals(2, u.tokenVersion);

        verify(repo, never()).delete(any(Usuario.class));
    }

    @Test
    void permiteEliminarAdminSiExisteOtroActivo() {
        Usuario u = usuario("admin");
        Usuario otro = usuario("admin");
        otro.id = "otro-admin";

        when(repo.findById(u.id))
                .thenReturn(Optional.of(u));

        when(repo.bloquearAdministradores())
                .thenReturn(List.of(u, otro));

        servicio.eliminar(u.id, otro.id);

        assertFalse(u.activo);
        assertEquals(2, u.tokenVersion);
        assertTrue(otro.activo);
    }

    // CERTIFICACION DUOC

    @Test
    void certificaEstudianteDuoc() {
        Usuario u = usuario("cliente");

        when(repo.findById(u.id))
                .thenReturn(Optional.of(u));

        simularGuardado();

        Usuario resultado = servicio.certificarDuoc(
                u.id, true, "Alumno@DUOC.CL");

        assertTrue(resultado.estudianteDuoc);
        assertEquals(
                "alumno@duoc.cl",
                resultado.correoInstitucional);
    }

    @Test
    void rechazaCertificacionConCorreoPersonal() {
        Usuario u = usuario("cliente");

        when(repo.findById(u.id))
                .thenReturn(Optional.of(u));

        ApiException error = assertThrows(
                ApiException.class,
                () -> servicio.certificarDuoc(
                        u.id, true, "cliente@gmail.com"));

        assertEquals(400, error.status);
        assertFalse(u.estudianteDuoc);
    }

    @Test
    void rechazaCertificacionSinCorreo() {
        Usuario u = usuario("cliente");

        when(repo.findById(u.id))
                .thenReturn(Optional.of(u));

        ApiException error = assertThrows(
                ApiException.class,
                () -> servicio.certificarDuoc(
                        u.id, true, null));

        assertEquals(400, error.status);
    }

    @Test
    void revocaCertificacionDuoc() {
        Usuario u = usuario("cliente");

        u.estudianteDuoc = true;
        u.correoInstitucional = "alumno@duoc.cl";

        when(repo.findById(u.id))
                .thenReturn(Optional.of(u));

        simularGuardado();

        Usuario resultado =
                servicio.certificarDuoc(u.id, false, null);

        assertFalse(resultado.estudianteDuoc);
        assertNull(resultado.correoInstitucional);
    }
}
