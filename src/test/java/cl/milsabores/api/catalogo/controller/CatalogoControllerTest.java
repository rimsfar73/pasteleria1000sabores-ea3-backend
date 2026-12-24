package cl.milsabores.api.catalogo.controller;

import cl.milsabores.api.catalogo.entity.Categoria;
import cl.milsabores.api.catalogo.repository.*;
import cl.milsabores.api.catalogo.service.CatalogoService;
import cl.milsabores.api.common.Ubicaciones;
import cl.milsabores.api.common.exception.ApiException;
import cl.milsabores.api.dtos.Dtos;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class CatalogoControllerTest {

  private final CategoriaRepository categorias =
      mock(CategoriaRepository.class);

  private final ProductoRepository productos =
      mock(ProductoRepository.class);

  private final CatalogoController controller =
      new CatalogoController(
          mock(CatalogoService.class),
          categorias,
          productos,
          mock(Ubicaciones.class));

  @Test
  void rechazaCategoriaDuplicada() {
    var datos = mock(Dtos.CategoriaEntrada.class);

    when(datos.nombre()).thenReturn("Tortas");
    when(categorias.existsById("Tortas")).thenReturn(true);

    var error = assertThrows(ApiException.class,
        () -> controller.categoria(datos));

    assertEquals(409, error.status);
    verify(categorias, never()).save(any(Categoria.class));
  }

  @Test
  void creaCategoriaNueva() {
    var datos = mock(Dtos.CategoriaEntrada.class);

    when(datos.nombre()).thenReturn("Postres");
    when(categorias.existsById("Postres")).thenReturn(false);
    when(categorias.save(any(Categoria.class)))
        .thenAnswer(invocacion -> invocacion.getArgument(0));

    assertEquals("Postres", controller.categoria(datos).nombre);

    verify(categorias).save(any(Categoria.class));
  }

  @Test
  void impideEliminarCategoriaConProductos() {
    when(productos.existsByCategoriaNombre("Tortas"))
        .thenReturn(true);

    var error = assertThrows(ApiException.class,
        () -> controller.borrarCategoria("Tortas"));

    assertEquals(409, error.status);
    verify(categorias, never()).deleteById(anyString());
  }

  @Test
  void eliminaCategoriaSinProductosAsociados() {
    when(productos.existsByCategoriaNombre("Postres"))
        .thenReturn(false);

    controller.borrarCategoria("Postres");

    verify(categorias).deleteById("Postres");
  }
}
