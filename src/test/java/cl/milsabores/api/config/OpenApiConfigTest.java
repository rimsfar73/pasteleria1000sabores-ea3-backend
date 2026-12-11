package cl.milsabores.api.config;

import io.swagger.v3.oas.models.Operation;
import io.swagger.v3.oas.models.PathItem;
import io.swagger.v3.oas.models.Paths;
import io.swagger.v3.oas.models.responses.ApiResponse;
import io.swagger.v3.oas.models.responses.ApiResponses;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class OpenApiConfigTest {

    private final OpenApiConfig config = new OpenApiConfig();

    @Test
    void generaResumenCuandoLaOperacionNoTieneUno() {
        var operacion = new Operation()
                .responses(new ApiResponses()
                        .addApiResponse("200",
                                new ApiResponse().description("OK")));

        var api = config.documentacion()
                .paths(new Paths().addPathItem(
                        "/api/v1/health",
                        new PathItem().get(operacion)));

        config.contratos().customise(api);

        assertEquals("GET /health", operacion.getSummary());
        assertNotNull(operacion.getSecurity());
        assertTrue(operacion.getSecurity().isEmpty());
    }

    @Test
    void conservaResumenExplicitoYProtegeOperacionPrivada() {
        var operacion = new Operation()
                .summary("Consultar usuarios")
                .responses(new ApiResponses()
                        .addApiResponse("200",
                                new ApiResponse().description("OK")));

        var api = config.documentacion()
                .paths(new Paths().addPathItem(
                        "/api/v1/usuarios",
                        new PathItem().get(operacion)));

        config.contratos().customise(api);

        assertEquals("Consultar usuarios", operacion.getSummary());
        assertEquals(1, operacion.getSecurity().size());
        assertTrue(operacion.getSecurity().get(0)
                .containsKey("bearerAuth"));
        assertTrue(operacion.getResponses().containsKey("401"));
        assertTrue(operacion.getResponses().containsKey("403"));
    }
}
