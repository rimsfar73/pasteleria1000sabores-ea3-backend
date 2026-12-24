package cl.milsabores.api.config;

import cl.milsabores.api.common.exception.ApiException;
import java.math.BigDecimal;
import java.util.Optional;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ConfiguracionComercialServiceTest {

  private final ConfiguracionComercialRepository repo =
      mock(ConfiguracionComercialRepository.class);

  private final ConfiguracionComercialService service =
      new ConfiguracionComercialService(repo);

  @Test
  void obtieneParametroNumericoValido() {
    var config = mock(ConfiguracionComercial.class);
    config.valor = "0.19";

    when(repo.findById("IVA"))
        .thenReturn(Optional.of(config));

    assertEquals(new BigDecimal("0.19"),
        service.numero("IVA"));
  }

  @Test
  void rechazaParametroInexistente() {
    when(repo.findById("IVA"))
        .thenReturn(Optional.empty());

    var error = assertThrows(ApiException.class,
        () -> service.numero("IVA"));

    assertEquals(500, error.status);
  }

  @Test
  void rechazaParametroNoNumerico() {
    var config = mock(ConfiguracionComercial.class);
    config.valor = "invalido";

    when(repo.findById("IVA"))
        .thenReturn(Optional.of(config));

    var error = assertThrows(ApiException.class,
        () -> service.numero("IVA"));

    assertEquals(500, error.status);
  }
}
