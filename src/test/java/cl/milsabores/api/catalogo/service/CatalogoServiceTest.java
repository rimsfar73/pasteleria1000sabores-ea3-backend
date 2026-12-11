
package cl.milsabores.api.catalogo.service;

import cl.milsabores.api.catalogo.entity.Categoria;
import cl.milsabores.api.catalogo.entity.Producto;
import cl.milsabores.api.catalogo.entity.ProductoPrecioHist;
import cl.milsabores.api.catalogo.repository.CategoriaRepository;
import cl.milsabores.api.catalogo.repository.ProductoRepository;
import cl.milsabores.api.catalogo.repository.ProductoPrecioHistRepository;
import cl.milsabores.api.common.exception.ApiException;
import cl.milsabores.api.dtos.Dtos;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CatalogoServiceTest {

    @Mock
    ProductoRepository productos;

    @Mock
    CategoriaRepository categorias;

    @Mock
    ProductoPrecioHistRepository historial;

    CatalogoService servicio;

    @BeforeEach
    void configurar() {
        servicio = new CatalogoService(
                productos, categorias, historial);
    }

    // DATOS DE PRUEBA

    private Categoria categoria() {
        Categoria c = new Categoria();
        c.nombre = "Tortas";
        return c;
    }

    private Producto producto() {
        Producto p = new Producto();

        p.codigo = "T001";
        p.nombre = "Torta de chocolate";
        p.descripcion = "Torta artesanal";
        p.categoria = categoria();
        p.precio = new BigDecimal("15000");
        p.stock = 10;
        p.imagen = "/img/torta.jpg";
        p.disponible = true;
        p.personalizable = true;
        p.eliminado = false;

        return p;
    }

    private Dtos.ProductoEntrada entrada(
            String codigo,
            String categoria,
            String precio,
            String imagen) {

        return new Dtos.ProductoEntrada(
                codigo,
                "Torta de chocolate",
                "Torta artesanal",
                categoria,
                new BigDecimal(precio),
                10,
                imagen,
                true,
                true,
                false,
                false,
                false);
    }

    private void simularGuardado() {
        when(categorias.findById("Tortas"))
                .thenReturn(Optional.of(categoria()));

        when(productos.save(any(Producto.class)))
                .thenAnswer(inv -> inv.getArgument(0));
    }

    // LISTADO Y BUSQUEDA

    @Test
    void listaProductosDelCatalogo() {
        Producto p = producto();

        when(productos.findByEliminadoFalseOrderByCodigo())
                .thenReturn(List.of(p));

        var resultado = servicio.listar();

        assertEquals(1, resultado.size());
        assertEquals("T001", resultado.get(0).codigo());
        assertEquals("Tortas", resultado.get(0).categoria());
        assertEquals(p.precio, resultado.get(0).precio());
        assertEquals(10, resultado.get(0).stock());
        assertTrue(resultado.get(0).disponible());

        verify(productos)
                .findByEliminadoFalseOrderByCodigo();
    }

    @Test
    void devuelveCatalogoVacio() {
        when(productos.findByEliminadoFalseOrderByCodigo())
                .thenReturn(List.of());

        assertTrue(servicio.listar().isEmpty());
    }

    @Test
    void encuentraProductoExistente() {
        Producto p = producto();

        when(productos.findById("T001"))
                .thenReturn(Optional.of(p));

        assertSame(p, servicio.buscar("T001"));
    }

    @Test
    void rechazaProductoInexistente() {
        when(productos.findById("T999"))
                .thenReturn(Optional.empty());

        ApiException error = assertThrows(
                ApiException.class,
                () -> servicio.buscar("T999"));

        assertEquals(404, error.status);
    }

    @Test
    void rechazaBusquedaDeProductoEliminado() {
        Producto p = producto();
        p.eliminado = true;

        when(productos.findById("T001"))
                .thenReturn(Optional.of(p));

        ApiException error = assertThrows(
                ApiException.class,
                () -> servicio.buscar("T001"));

        assertEquals(404, error.status);
    }

    // CREACION DE PRODUCTOS

    @Test
    void creaProductoCorrectamente() {
        simularGuardado();

        var dto = entrada(
                "T001", "Tortas",
                "15000", "/img/torta.jpg");

        var resultado = servicio.guardar(null, dto);

        assertEquals("T001", resultado.codigo());
        assertEquals("Torta de chocolate", resultado.nombre());
        assertEquals("Torta artesanal", resultado.descripcion());
        assertEquals("Tortas", resultado.categoria());
        assertEquals(new BigDecimal("15000"), resultado.precio());
        assertEquals(10, resultado.stock());
        assertEquals("/img/torta.jpg", resultado.imagen());
        assertTrue(resultado.disponible());
        assertTrue(resultado.personalizable());

        verify(productos).save(any(Producto.class));
        verifyNoInteractions(historial);
    }

    @Test
    void rechazaCodigoDuplicado() {
        when(productos.existsById("T001"))
                .thenReturn(true);

        var dto = entrada(
                "T001", "Tortas",
                "15000", "/img/torta.jpg");

        ApiException error = assertThrows(
                ApiException.class,
                () -> servicio.guardar(null, dto));

        assertEquals(409, error.status);

        verify(productos, never()).save(any());
        verifyNoInteractions(categorias, historial);
    }

    @Test
    void rechazaCategoriaInexistente() {
        when(categorias.findById("Inexistente"))
                .thenReturn(Optional.empty());

        var dto = entrada(
                "T001", "Inexistente",
                "15000", "/img/torta.jpg");

        ApiException error = assertThrows(
                ApiException.class,
                () -> servicio.guardar(null, dto));

        assertEquals(400, error.status);
        assertEquals("Categoría inválida.", error.getMessage());

        verify(productos, never()).save(any());
        verifyNoInteractions(historial);
    }

    // VALIDACION DE IMAGENES

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {
            "/img/torta.jpg",
            "https://ejemplo.cl/torta.jpg",
            "http://ejemplo.cl/torta.jpg"
    })
    void aceptaImagenPermitida(String imagen) {
        simularGuardado();

        var dto = entrada(
                "T001", "Tortas",
                "15000", imagen);

        var resultado = servicio.guardar(null, dto);

        assertEquals(imagen, resultado.imagen());

        verify(productos).save(any());
        verifyNoInteractions(historial);
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "torta.jpg",
            "ftp://ejemplo.cl/torta.jpg",
            "/img/../archivo.txt",
            "javascript:alert(1)"
    })
    void rechazaRutaDeImagenInvalida(String imagen) {
        var dto = entrada(
                "T001", "Tortas",
                "15000", imagen);

        ApiException error = assertThrows(
                ApiException.class,
                () -> servicio.guardar(null, dto));

        assertEquals(400, error.status);
        assertEquals("Ruta de imagen inválida.", error.getMessage());

        verify(productos, never()).save(any());
        verifyNoInteractions(categorias, historial);
    }

    // ACTUALIZACION DE PRODUCTOS

    @Test
    void impideModificarCodigoDelProducto() {
        var dto = entrada(
                "T002", "Tortas",
                "15000", "/img/torta.jpg");

        ApiException error = assertThrows(
                ApiException.class,
                () -> servicio.guardar("T001", dto));

        assertEquals(400, error.status);

        verify(productos, never()).bloquear(anyString());
        verify(productos, never()).save(any());
    }

    @Test
    void rechazaActualizacionDeProductoInexistente() {
        when(productos.bloquear("T001"))
                .thenReturn(Optional.empty());

        var dto = entrada(
                "T001", "Tortas",
                "15000", "/img/torta.jpg");

        ApiException error = assertThrows(
                ApiException.class,
                () -> servicio.guardar("T001", dto));

        assertEquals(404, error.status);

        verify(productos, never()).save(any());
    }

    @Test
    void rechazaActualizacionDeProductoEliminado() {
        Producto p = producto();
        p.eliminado = true;

        when(productos.bloquear("T001"))
                .thenReturn(Optional.of(p));

        var dto = entrada(
                "T001", "Tortas",
                "15000", "/img/torta.jpg");

        ApiException error = assertThrows(
                ApiException.class,
                () -> servicio.guardar("T001", dto));

        assertEquals(404, error.status);

        verify(productos, never()).save(any());
    }

    @Test
    void actualizaStockSinModificarPrecio() {
        Producto p = producto();

        when(productos.bloquear("T001"))
                .thenReturn(Optional.of(p));

        simularGuardado();

        var dto = new Dtos.ProductoEntrada(
                "T001",
                "Torta de chocolate",
                "Descripcion actualizada",
                "Tortas",
                new BigDecimal("15000"),
                25,
                "/img/torta.jpg",
                true,
                false,
                true,
                true,
                true);

        var resultado = servicio.guardar("T001", dto);

        assertEquals(25, resultado.stock());
        assertEquals("Descripcion actualizada",
                resultado.descripcion());

        assertFalse(resultado.personalizable());
        assertTrue(resultado.sinAzucar());
        assertTrue(resultado.sinGluten());
        assertTrue(resultado.vegano());

        verify(productos).bloquear("T001");
        verify(productos).save(p);
        verifyNoInteractions(historial);
    }

    // HISTORIAL DE PRECIOS

    @Test
    void registraHistorialCuandoCambiaPrecio() {
        Producto p = producto();

        when(productos.bloquear("T001"))
                .thenReturn(Optional.of(p));

        simularGuardado();

        var dto = entrada(
                "T001", "Tortas",
                "18000", "/img/torta.jpg");

        var resultado = servicio.guardar("T001", dto);

        ArgumentCaptor<ProductoPrecioHist> captor =
                ArgumentCaptor.forClass(ProductoPrecioHist.class);

        verify(historial).save(captor.capture());

        ProductoPrecioHist registro = captor.getValue();

        assertSame(p, registro.producto);
        assertEquals(new BigDecimal("15000"),
                registro.precioAnterior);
        assertEquals(new BigDecimal("18000"),
                registro.precioNuevo);
        assertNotNull(registro.fecha);

        assertEquals(new BigDecimal("18000"),
                resultado.precio());
    }

    @Test
    void noRegistraHistorialSiPrecioNoCambia() {
        Producto p = producto();

        when(productos.bloquear("T001"))
                .thenReturn(Optional.of(p));

        simularGuardado();

        var dto = entrada(
                "T001", "Tortas",
                "15000", "/img/torta.jpg");

        servicio.guardar("T001", dto);

        verifyNoInteractions(historial);
    }

    // ELIMINACION LOGICA

    @Test
    void eliminaProductoDeFormaLogica() {
        Producto p = producto();

        when(productos.bloquear("T001"))
                .thenReturn(Optional.of(p));

        servicio.eliminar("T001");

        assertTrue(p.eliminado);
        assertFalse(p.disponible);
        assertEquals(10, p.stock);

        verify(productos).bloquear("T001");
        verify(productos, never()).delete(any(Producto.class));
        verify(productos, never()).deleteById(anyString());
    }

    @Test
    void rechazaEliminacionDeProductoInexistente() {
        when(productos.bloquear("T999"))
                .thenReturn(Optional.empty());

        ApiException error = assertThrows(
                ApiException.class,
                () -> servicio.eliminar("T999"));

        assertEquals(404, error.status);
    }
}
