
package cl.milsabores.api.common;

import cl.milsabores.api.common.exception.ApiException;
import com.fasterxml.jackson.databind.ObjectMapper;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class UbicacionesTest {

    private Ubicaciones ubicaciones;

    @BeforeEach
    void preparar() throws Exception {
        ubicaciones = new Ubicaciones(
                new ObjectMapper());
    }

    @Test
    void aceptaRegionYComunaValidas() {
        assertDoesNotThrow(() ->
                ubicaciones.validar(
                        "Metropolitana de Santiago",
                        "Melipilla"));
    }

    @Test
    void rechazaComunaQueNoPerteneceALaRegion() {
        ApiException error = assertThrows(
                ApiException.class,
                () -> ubicaciones.validar(
                        "Metropolitana de Santiago",
                        "Valparaíso"));

        assertEquals(400, error.status);

        assertEquals(
                "Selecciona una región y comuna válidas.",
                error.getMessage());
    }

    @Test
    void rechazaRegionInexistente() {
        ApiException error = assertThrows(
                ApiException.class,
                () -> ubicaciones.validar(
                        "Region inexistente",
                        "Santiago"));

        assertEquals(400, error.status);
    }
}
