package cl.milsabores.api.config;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;

class ConfiguracionProduccionTest {
  @Test void rechazaOpcionesDeDemostracion() {
    assertThrows(IllegalStateException.class,
        () -> new ConfiguracionProduccion("http://localhost:5173", true, false));
    assertThrows(IllegalStateException.class,
        () -> new ConfiguracionProduccion("https://pasteleria.example", false, false));
    assertThrows(IllegalStateException.class,
        () -> new ConfiguracionProduccion("https://pasteleria.example", true, true));
  }

  @Test void aceptaOpcionesSeguras() {
    assertDoesNotThrow(() -> new ConfiguracionProduccion("https://pasteleria.example", true, false));
  }

  @Test
  void swaggerDeshabilitadoEnProduccion() throws Exception {
    var loader = new org.springframework.boot.env.YamlPropertySourceLoader();
    var archivo = new org.springframework.core.io.ClassPathResource(
        "application-prod.yml");

    var propiedades = loader.load("prod", archivo).getFirst();

    assertEquals("false", String.valueOf(
        propiedades.getProperty("springdoc.api-docs.enabled")));

    assertEquals("false", String.valueOf(
        propiedades.getProperty("springdoc.swagger-ui.enabled")));
  }

}
