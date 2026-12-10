
package cl.milsabores.api;

import cl.milsabores.api.dtos.Dtos;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;

import java.math.BigDecimal;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class DtosValidacionTest {

    private static ValidatorFactory factory;
    private static Validator validator;

    @BeforeAll
    static void configurar() {
        factory = Validation.buildDefaultValidatorFactory();
        validator = factory.getValidator();
    }

    @AfterAll
    static void cerrar() {
        factory.close();
    }

    private <T> void verificarError(
            T dto, String campo, String mensaje) {

        Set<ConstraintViolation<T>> errores =
                validator.validate(dto);

        assertTrue(
                errores.stream().anyMatch(error ->
                        error.getPropertyPath().toString().equals(campo)
                                && error.getMessage().equals(mensaje)),
                () -> "No se encontró el error esperado en "
                        + campo + ". Errores: " + errores);
    }

    @Test
    void loginValido() {
        var dto = new Dtos.Login(
                "cliente@gmail.com", "Clave123");

        assertTrue(validator.validate(dto).isEmpty());
    }

    @Test
    void loginCorreoVacio() {
        verificarError(
                new Dtos.Login("", "Clave123"),
                "correo",
                "El correo es obligatorio.");
    }

    @Test
    void loginCorreoInvalido() {
        verificarError(
                new Dtos.Login("correo-invalido", "Clave123"),
                "correo",
                "Ingresa un correo electrónico válido.");
    }

    @Test
    void loginClaveVacia() {
        verificarError(
                new Dtos.Login("cliente@gmail.com", ""),
                "clave",
                "La contraseña es obligatoria.");
    }

    @Test
    void usuarioRunDemasiadoLargo() {
        var dto = new Dtos.UsuarioEntrada(
                "1234567890",
                "Juan",
                "Pérez",
                "juan@gmail.com",
                "Clave123",
                "Clave123",
                "Calle 123",
                "Metropolitana de Santiago",
                "Melipilla",
                "CLIENTE");

        verificarError(
                dto,
                "run",
                "El RUN no puede superar los 9 caracteres.");
    }

    @Test
    void categoriaVacia() {
        verificarError(
                new Dtos.CategoriaEntrada(""),
                "nombre",
                "El nombre de la categoría es obligatorio.");
    }

    @Test
    void categoriaDemasiadoLarga() {
        verificarError(
                new Dtos.CategoriaEntrada("A".repeat(101)),
                "nombre",
                "La categoría no puede superar los 100 caracteres.");
    }

    private Dtos.ProductoEntrada producto(
            String codigo, BigDecimal precio, Integer stock) {

        return new Dtos.ProductoEntrada(
                codigo,
                "Torta de chocolate",
                "Torta artesanal",
                "Tortas Cuadradas",
                precio,
                stock,
                "/img/torta.jpg",
                true,
                false,
                false,
                false,
                false);
    }

    @Test
    void productoValido() {
        var dto = producto(
                "TC001", new BigDecimal("15000"), 10);

        assertTrue(validator.validate(dto).isEmpty());
    }

    @Test
    void productoCodigoInvalido() {
        verificarError(
                producto("codigo invalido",
                        new BigDecimal("15000"), 10),
                "codigo",
                "El código debe contener entre 1 y 30 caracteres: letras mayúsculas, números, guiones o guiones bajos.");
    }

    @Test
    void productoPrecioCero() {
        verificarError(
                producto("TC001", BigDecimal.ZERO, 10),
                "precio",
                "El precio debe ser igual o superior a $1.");
    }

    @Test
    void productoPrecioDecimal() {
        verificarError(
                producto("TC001", new BigDecimal("15000.50"), 10),
                "precio",
                "El precio debe ser un número entero de hasta 10 dígitos.");
    }

    @Test
    void productoPrecioNulo() {
        verificarError(
                producto("TC001", null, 10),
                "precio",
                "El precio es obligatorio.");
    }

    @Test
    void productoStockNegativo() {
        verificarError(
                producto("TC001", new BigDecimal("15000"), -1),
                "stock",
                "El stock no puede ser negativo.");
    }

    @Test
    void productoStockExcesivo() {
        verificarError(
                producto("TC001", new BigDecimal("15000"), 1000001),
                "stock",
                "El stock no puede superar las 1.000.000 de unidades.");
    }

    @Test
    void productoStockNulo() {
        verificarError(
                producto("TC001", new BigDecimal("15000"), null),
                "stock",
                "El stock es obligatorio.");
    }

    @Test
    void pedidoSinProductos() {
        var dto = new Dtos.PedidoEntrada(
                List.of(),
                null,
                "Calle 123",
                "Metropolitana de Santiago",
                "Melipilla");

        verificarError(
                dto,
                "items",
                "El pedido debe contener al menos un producto.");
    }

    @Test
    void pedidoCantidadInvalidaEnLinea() {
        var dto = new Dtos.PedidoEntrada(
                List.of(new Dtos.Linea("TC001", 0)),
                null,
                "Calle 123",
                "Metropolitana de Santiago",
                "Melipilla");

        verificarError(
                dto,
                "items[0].cantidad",
                "La cantidad mínima es de una unidad.");
    }

    @Test
    void pedidoCantidadExcesiva() {
        verificarError(
                new Dtos.Linea("TC001", 1000001),
                "cantidad",
                "La cantidad no puede superar las 1.000.000 de unidades.");
    }

    @Test
    void pedidoResultadoPagoInvalido() {
        var dto = new Dtos.PedidoEntrada(
                List.of(new Dtos.Linea("TC001", 1)),
                null,
                "Calle 123",
                "Metropolitana de Santiago",
                "Melipilla",
                null, null, null, null, null,
                new BigDecimal("15000"),
                "DESCONOCIDO");

        verificarError(
                dto,
                "resultadoPago",
                "El resultado del pago debe ser APROBADO o RECHAZADO.");
    }

    @Test
    void consultaCorreoInvalido() {
        verificarError(
                new Dtos.ConsultaEntrada(
                        "Juan", "incorrecto", "Consulta"),
                "correo",
                "Ingresa un correo electrónico válido.");
    }

    @Test
    void consultaComentarioVacio() {
        verificarError(
                new Dtos.ConsultaEntrada(
                        "Juan", "juan@gmail.com", ""),
                "comentario",
                "El comentario es obligatorio.");
    }

    @Test
    void consultaComentarioExcesivo() {
        verificarError(
                new Dtos.ConsultaEntrada(
                        "Juan", "juan@gmail.com", "A".repeat(501)),
                "comentario",
                "El comentario no puede superar los 500 caracteres.");
    }
}
