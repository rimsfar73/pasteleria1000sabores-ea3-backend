package cl.milsabores.api.venta.service;

import cl.milsabores.api.venta.service.CalculadoraVenta;
import cl.milsabores.api.common.exception.ApiException;

import static org.junit.jupiter.api.Assertions.*;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

class CalculadoraVentaTest {
  private static BigDecimal n(String n) { return new BigDecimal(n); }

  @Test void casoDefinitivoOracleConIvaIncluido() {
    var r=CalculadoraVenta.calcular(n("45000"),n("4500"),n("20000"),n("0.19"));
    assertEquals(n("40500"),r.totalBruto());
    assertEquals(n("34034"),r.totalNeto());
    assertEquals(n("6466"),r.totalIva());
    assertEquals(r.totalBruto(),r.totalNeto().add(r.totalIva()));
    assertEquals(r.subtotal(),r.totalBruto().add(r.descuento()));
  }
  @Test void limiteDescuentoConfigurado() {
    var r=CalculadoraVenta.calcular(n("200000"),n("30000"),n("20000"),n("0.19"));
    assertEquals(n("20000"),r.descuento());
    assertEquals(n("180000"),r.totalBruto());
  }
  @Test void descuentoNoSuperaPedido() {
    var r=CalculadoraVenta.calcular(n("5000"),n("6000"),n("20000"),n("0.19"));
    assertEquals(n("0"),r.totalBruto());
  }
  @Test void evitaConfiguracionTributariaInvalida() {
    assertThrows(ApiException.class, () -> CalculadoraVenta.calcular(n("1000"),n("0"),n("0"),n("1.99")));
  }

    // VALIDACION DEL SUBTOTAL

    @Test
    void rechazaSubtotalNulo() {
        verificarError(400, "Pedido sin detalles válidos.",
                null, n("0"), n("20000"), n("0.19"));
    }

    @Test
    void rechazaSubtotalCero() {
        verificarError(400, "Pedido sin detalles válidos.",
                n("0"), n("0"), n("20000"), n("0.19"));
    }

    @Test
    void rechazaSubtotalNegativo() {
        verificarError(400, "Pedido sin detalles válidos.",
                n("-1000"), n("0"), n("20000"), n("0.19"));
    }

    // VALIDACION DE DESCUENTOS

    @Test
    void rechazaDescuentoNulo() {
        verificarError(400, "Configuración de descuento inválida.",
                n("10000"), null, n("20000"), n("0.19"));
    }

    @Test
    void rechazaDescuentoNegativo() {
        verificarError(400, "Configuración de descuento inválida.",
                n("10000"), n("-100"), n("20000"), n("0.19"));
    }

    @Test
    void rechazaLimiteDescuentoNulo() {
        verificarError(400, "Configuración de descuento inválida.",
                n("10000"), n("100"), null, n("0.19"));
    }

    @Test
    void rechazaLimiteDescuentoNegativo() {
        verificarError(400, "Configuración de descuento inválida.",
                n("10000"), n("100"), n("-100"), n("0.19"));
    }

    // VALIDACION TRIBUTARIA

    @Test
    void rechazaTasaIvaNula() {
        verificarError(500, "Configuración de IVA inválida.",
                n("10000"), n("0"), n("20000"), null);
    }

    @Test
    void rechazaTasaIvaNegativa() {
        verificarError(500, "Configuración de IVA inválida.",
                n("10000"), n("0"), n("20000"), n("-0.19"));
    }

    @Test
    void calculaOperacionConTasaIvaCero() {
        var r = CalculadoraVenta.calcular(
                n("1000"), n("100"), n("20000"), n("0"));

        assertEquals(n("1000"), r.subtotal());
        assertEquals(n("100"), r.descuento());
        assertEquals(n("900"), r.totalNeto());
        assertEquals(n("0"), r.totalIva());
        assertEquals(n("900"), r.totalBruto());
        assertEquals(n("0"), r.tasaIva());
    }

    @Test
    void aceptaLimiteSuperiorDeTasaIva() {
        var r = CalculadoraVenta.calcular(
                n("1001"), n("0"), n("20000"), n("1"));

        assertEquals(n("501"), r.totalNeto());
        assertEquals(n("500"), r.totalIva());
        assertEquals(n("1001"), r.totalBruto());
        assertEquals(n("1"), r.tasaIva());

        assertEquals(r.totalBruto(),
                r.totalNeto().add(r.totalIva()));
    }

    // REDONDEO Y CONSISTENCIA CONTABLE

    @Test
    void aplicaRedondeoMonetarioHalfUp() {
        var r = CalculadoraVenta.calcular(
                n("1000.50"),
                n("100.50"),
                n("20000"),
                n("0.19"));

        assertEquals(n("1001"), r.subtotal());
        assertEquals(n("101"), r.descuento());
        assertEquals(n("756"), r.totalNeto());
        assertEquals(n("144"), r.totalIva());
        assertEquals(n("900"), r.totalBruto());

        assertEquals(r.totalBruto(),
                r.totalNeto().add(r.totalIva()));

        assertEquals(r.subtotal(),
                r.totalBruto().add(r.descuento()));
    }

    // METODO AUXILIAR

    private void verificarError(
            int estado,
            String mensaje,
            BigDecimal subtotal,
            BigDecimal descuento,
            BigDecimal limite,
            BigDecimal iva) {

        ApiException error = assertThrows(
                ApiException.class,
                () -> CalculadoraVenta.calcular(
                        subtotal, descuento, limite, iva));

        assertEquals(estado, error.status);
        assertEquals(mensaje, error.getMessage());
    }


}
