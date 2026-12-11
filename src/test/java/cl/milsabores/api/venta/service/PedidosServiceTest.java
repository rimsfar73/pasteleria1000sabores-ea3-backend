
package cl.milsabores.api.venta.service;

import cl.milsabores.api.auditoria.AuditoriaPedido;
import cl.milsabores.api.auditoria.AuditoriaPedidoRepository;
import cl.milsabores.api.auth.service.AuthService;
import cl.milsabores.api.catalogo.entity.Producto;
import cl.milsabores.api.catalogo.repository.ProductoRepository;
import cl.milsabores.api.common.Ubicaciones;
import cl.milsabores.api.common.exception.ApiException;
import cl.milsabores.api.config.ConfiguracionComercialService;
import cl.milsabores.api.descuento.Cupon;
import cl.milsabores.api.descuento.CuponRepository;
import cl.milsabores.api.dtos.Dtos;
import cl.milsabores.api.usuario.entity.Usuario;
import cl.milsabores.api.usuario.repository.UsuarioRepository;
import cl.milsabores.api.venta.entity.Pedido;
import cl.milsabores.api.venta.repository.PedidoRepository;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PedidosServiceTest {

    private static final String CLIENTE = "cliente-001";
    private static final String CLAVE = "pedido-test-001";

    @Mock
    PedidoRepository pedidos;

    @Mock
    ProductoRepository productos;

    @Mock
    UsuarioRepository usuarios;

    @Mock
    CuponRepository cupones;

    @Mock
    Ubicaciones ubicaciones;

    @Mock
    ConfiguracionComercialService config;

    @Mock
    AuditoriaPedidoRepository auditoria;

    PedidosService servicio;

    @BeforeEach
    void configurar() {
        servicio = new PedidosService(
                pedidos,
                productos,
                usuarios,
                cupones,
                ubicaciones,
                config,
                auditoria);
    }

    // DATOS Y METODOS AUXILIARES

    private BigDecimal n(String valor) {
        return new BigDecimal(valor);
    }

    private Usuario usuario() {
        Usuario u = new Usuario();
        u.id = CLIENTE;
        u.rol = "cliente";
        u.activo = true;
        u.estudianteDuoc = false;
        return u;
    }

    private Usuario clienteValido() {
        Usuario u = usuario();

        when(usuarios.bloquear(CLIENTE))
                .thenReturn(Optional.of(u));

        return u;
    }

    private Producto producto() {
        Producto p = new Producto();

        p.codigo = "T001";
        p.nombre = "Torta de chocolate";
        p.precio = n("5000");
        p.stock = 10;
        p.disponible = true;
        p.eliminado = false;

        return p;
    }

    private Producto productoValido() {
        Producto p = producto();

        when(productos.bloquear("T001"))
                .thenReturn(Optional.of(p));

        return p;
    }

    private Cupon cuponFijo() {
        Cupon c = new Cupon();

        c.codigo = "FIJO1500";
        c.tipo = "fijo";
        c.valor = n("1500");
        c.minimo = n("5000");
        c.activo = true;
        c.requiereDuoc = false;

        return c;
    }

    private void configuracionComercial() {
        when(config.numero("LIMITE_DESCUENTO"))
                .thenReturn(n("20000"));

        when(config.numero("IVA"))
                .thenReturn(n("0.19"));
    }

    private Dtos.PedidoEntrada entrada(
            List<Dtos.Linea> items,
            String cupon,
            BigDecimal totalEsperado) {

        return new Dtos.PedidoEntrada(
                items,
                cupon,
                "Avenida Principal",
                "Metropolitana",
                "Melipilla",
                "Cliente de prueba",
                "cliente@ejemplo.cl",
                "+56912345678",
                "123",
                "Pedido de prueba",
                totalEsperado,
                "APROBADO");
    }

    private Dtos.PedidoEntrada entrada(
            String cupon,
            BigDecimal totalEsperado) {

        return entrada(
                List.of(new Dtos.Linea("T001", 2)),
                cupon,
                totalEsperado);
    }

    private Pedido pedidoGuardado() {
        Pedido p = new Pedido();

        p.id = "pedido-existente";
        p.usuario = usuario();
        p.fecha = Instant.now();
        p.estado = "CONFIRMADO";
        p.idempotencia = CLAVE;
        p.direccion = "Avenida Principal";
        p.region = "Metropolitana";
        p.comuna = "Melipilla";
        p.cupon = "";
        p.subtotal = n("10000");
        p.descuento = n("0");
        p.total = n("10000");
        p.totalNeto = n("8403");
        p.totalIva = n("1597");
        p.tasaIva = n("0.19");

        return p;
    }

    private void verificarError(
            int estado,
            String mensaje,
            Dtos.PedidoEntrada dto,
            String clave,
            boolean confirmar) {

        ApiException error = assertThrows(
                ApiException.class,
                () -> servicio.crear(
                        CLIENTE, dto, clave, confirmar));

        assertEquals(estado, error.status);
        assertEquals(mensaje, error.getMessage());
    }

    // IDEMPOTENCIA

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"abc"})
    void rechazaClaveIdempotenciaInvalida(String clave) {

        verificarError(
                400,
                "Falta una clave de idempotencia válida.",
                entrada("", n("10000")),
                clave,
                true);

        verifyNoInteractions(
                usuarios, productos, pedidos,
                cupones, auditoria, config, ubicaciones);
    }

    // AUTORIZACION COMERCIAL

    @Test
    void rechazaCompraDeUsuarioInactivo() {
        Usuario u = usuario();
        u.activo = false;

        when(usuarios.bloquear(CLIENTE))
                .thenReturn(Optional.of(u));

        verificarError(
                403,
                "Solo clientes pueden comprar.",
                entrada("", n("10000")),
                CLAVE,
                true);

        verifyNoInteractions(
                productos, pedidos, auditoria);
    }

    @Test
    void rechazaCompraDeUsuarioConRolVendedor() {
        Usuario u = usuario();
        u.rol = "vendedor";

        when(usuarios.bloquear(CLIENTE))
                .thenReturn(Optional.of(u));

        verificarError(
                403,
                "Solo clientes pueden comprar.",
                entrada("", n("10000")),
                CLAVE,
                true);

        verifyNoInteractions(
                productos, pedidos, auditoria);
    }

    // VALIDACION DEL INVENTARIO

    @Test
    void rechazaProductosDuplicadosEnPedido() {
        clienteValido();
        Producto p = productoValido();

        var dto = entrada(
                List.of(
                        new Dtos.Linea("T001", 1),
                        new Dtos.Linea("T001", 2)),
                "",
                null);

        verificarError(
                400,
                "No repitas códigos en el pedido.",
                dto,
                CLAVE,
                false);

        assertEquals(10, p.stock);

        verify(productos, times(1)).bloquear("T001");
        verifyNoInteractions(pedidos, auditoria);
    }

    @Test
    void rechazaProductoEliminado() {
        clienteValido();
        Producto p = productoValido();

        p.eliminado = true;

        verificarError(
                404,
                "No se encontró el registro solicitado.",
                entrada("", null),
                CLAVE,
                false);

        assertEquals(10, p.stock);

        verifyNoInteractions(pedidos, auditoria);
    }

    @Test
    void rechazaProductoNoDisponibleAunqueTengaStock() {
        clienteValido();
        Producto p = productoValido();

        p.disponible = false;

        verificarError(
                409,
                "Stock insuficiente para Torta de chocolate.",
                entrada("", null),
                CLAVE,
                false);

        assertEquals(10, p.stock);

        verifyNoInteractions(pedidos, auditoria);
    }

    // CUPONES Y DESCUENTOS

    @Test
    void rechazaCuponCuandoNoCumpleMontoMinimo() {
        clienteValido();
        Producto p = productoValido();

        Cupon c = cuponFijo();
        c.minimo = n("20000");

        when(cupones.findById("FIJO1500"))
                .thenReturn(Optional.of(c));

        verificarError(
                400,
                "No se cumple el mínimo del cupón.",
                entrada("FIJO1500", null),
                CLAVE,
                false);

        assertEquals(10, p.stock);

        verifyNoInteractions(pedidos, auditoria);
    }

    @Test
    void aplicaCuponDeMontoFijo() {
        clienteValido();
        Producto p = productoValido();

        when(cupones.findById("FIJO1500"))
                .thenReturn(Optional.of(cuponFijo()));

        configuracionComercial();

        var resultado = servicio.crear(
                CLIENTE,
                entrada(" fijo1500 ", null),
                CLAVE,
                false);

        assertEquals("FIJO1500", resultado.cupon());
        assertEquals(n("10000"), resultado.subtotal());
        assertEquals(n("1500"), resultado.descuento());
        assertEquals(n("8500"), resultado.total());
        assertEquals(n("7143"), resultado.totalNeto());
        assertEquals(n("1357"), resultado.totalIva());

        assertEquals(10, p.stock);

        verifyNoInteractions(pedidos, auditoria);
    }

    // COTIZACION Y CONFIRMACION

    @Test
    void cotizacionNoPersistePedidoNiDescuentaStock() {
        clienteValido();
        Producto p = productoValido();

        configuracionComercial();

        var resultado = servicio.crear(
                CLIENTE,
                entrada(null, null),
                CLAVE,
                false);

        assertEquals(n("10000"), resultado.subtotal());
        assertEquals(n("10000"), resultado.total());
        assertEquals(n("8403"), resultado.totalNeto());
        assertEquals(n("1597"), resultado.totalIva());
        assertEquals(n("0"), resultado.descuento());
        assertEquals("", resultado.cupon());

        assertEquals(1, resultado.items().size());
        assertEquals(2, resultado.items().get(0).cantidad());
        assertEquals(n("5000"),
                resultado.items().get(0).precio());

        assertEquals(10, p.stock);

        verify(ubicaciones)
                .validar("Metropolitana", "Melipilla");

        verifyNoInteractions(pedidos, auditoria, cupones);
    }

    @Test
    void confirmaPedidoDescuentaStockYRegistraAuditoria() {
        clienteValido();
        Producto p = productoValido();

        configuracionComercial();

        when(pedidos.findByUsuarioIdAndIdempotencia(
                CLIENTE, CLAVE))
                .thenReturn(Optional.empty());

        var dto = entrada("", n("10000"));

        var resultado = servicio.crear(
                CLIENTE, dto, CLAVE, true);

        assertNotNull(resultado.id());
        assertEquals("CONFIRMADO", resultado.estado());
        assertEquals(CLIENTE, resultado.usuarioId());
        assertEquals(n("10000"), resultado.total());
        assertEquals(8, p.stock);

        ArgumentCaptor<Pedido> pedidoCaptor =
                ArgumentCaptor.forClass(Pedido.class);

        verify(pedidos).save(pedidoCaptor.capture());

        Pedido guardado = pedidoCaptor.getValue();

        assertEquals(CLAVE, guardado.idempotencia);
        assertEquals(AuthService.hash(dto.toString()),
                guardado.huella);

        assertEquals(1, guardado.detalles.size());
        assertSame(p, guardado.detalles.get(0).producto);
        assertSame(guardado, guardado.detalles.get(0).pedido);

        ArgumentCaptor<AuditoriaPedido> auditoriaCaptor =
                ArgumentCaptor.forClass(AuditoriaPedido.class);

        verify(auditoria).save(auditoriaCaptor.capture());

        AuditoriaPedido evento = auditoriaCaptor.getValue();

        assertSame(guardado, evento.pedido);
        assertEquals("CREACION", evento.evento);
        assertEquals(CLIENTE, evento.usuarioId);
        assertNotNull(evento.fecha);
        assertNotNull(evento.detalle);
    }

    // REINTENTOS Y CONFLICTOS

    @Test
    void reintentoIdenticoDevuelvePedidoAnterior() {
        clienteValido();

        var dto = entrada("", n("10000"));

        Pedido anterior = pedidoGuardado();
        anterior.huella = AuthService.hash(dto.toString());

        when(pedidos.findByUsuarioIdAndIdempotencia(
                CLIENTE, CLAVE))
                .thenReturn(Optional.of(anterior));

        var resultado = servicio.crear(
                CLIENTE, dto, CLAVE, true);

        assertEquals(anterior.id, resultado.id());
        assertEquals(anterior.total, resultado.total());

        verify(pedidos, never()).save(any(Pedido.class));

        verifyNoInteractions(
                productos, cupones, config,
                auditoria, ubicaciones);
    }

    @Test
    void rechazaReutilizacionDeClaveConSolicitudDiferente() {
        clienteValido();

        Pedido anterior = pedidoGuardado();

        anterior.huella = AuthService.hash(
                entrada("", n("10000")).toString());

        when(pedidos.findByUsuarioIdAndIdempotencia(
                CLIENTE, CLAVE))
                .thenReturn(Optional.of(anterior));

        verificarError(
                409,
                "La clave ya se usó para otra solicitud.",
                entrada("", n("15000")),
                CLAVE,
                true);

        verify(pedidos, never()).save(any(Pedido.class));

        verifyNoInteractions(
                productos, auditoria, cupones, config);
    }

    // LISTADO DE PEDIDOS

    @Test
    void gestionPuedeListarTodosLosPedidos() {
        Pedido p = pedidoGuardado();

        when(pedidos.findAllByOrderByFechaDesc())
                .thenReturn(List.of(p));

        var resultado = servicio.listar("admin-001", true);

        assertEquals(1, resultado.size());
        assertEquals(p.id, resultado.get(0).id());

        verify(pedidos).findAllByOrderByFechaDesc();

        verify(pedidos, never())
                .findByUsuarioIdOrderByFechaDesc(anyString());
    }

    @Test
    void clienteListaSoloSusPedidos() {
        Pedido p = pedidoGuardado();

        when(pedidos.findByUsuarioIdOrderByFechaDesc(CLIENTE))
                .thenReturn(List.of(p));

        var resultado = servicio.listar(CLIENTE, false);

        assertEquals(1, resultado.size());
        assertEquals(CLIENTE, resultado.get(0).usuarioId());

        verify(pedidos)
                .findByUsuarioIdOrderByFechaDesc(CLIENTE);

        verify(pedidos, never())
                .findAllByOrderByFechaDesc();
    }

    // CONTROL DE ACCESO AL DETALLE

    @Test
    void clientePuedeConsultarSuPropioPedido() {
        Pedido p = pedidoGuardado();

        when(pedidos.findById(p.id))
                .thenReturn(Optional.of(p));

        var resultado = servicio.detalle(
                p.id, CLIENTE, false);

        assertEquals(p.id, resultado.id());
        assertEquals(CLIENTE, resultado.usuarioId());
        assertEquals(p.total, resultado.total());
    }

    @Test
    void gestionPuedeConsultarPedidoDeOtroUsuario() {
        Pedido p = pedidoGuardado();

        when(pedidos.findById(p.id))
                .thenReturn(Optional.of(p));

        var resultado = servicio.detalle(
                p.id, "admin-001", true);

        assertEquals(p.id, resultado.id());
        assertEquals(CLIENTE, resultado.usuarioId());
    }

    @Test
    void clienteNoPuedeConsultarPedidoAjeno() {
        Pedido p = pedidoGuardado();

        when(pedidos.findById(p.id))
                .thenReturn(Optional.of(p));

        ApiException error = assertThrows(
                ApiException.class,
                () -> servicio.detalle(
                        p.id, "otro-cliente", false));

        assertEquals(403, error.status);

        assertEquals(
                "El pedido pertenece a otro usuario.",
                error.getMessage());
    }
}
