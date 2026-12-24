package cl.milsabores.api.auth.service;

import cl.milsabores.api.common.exception.ApiException;
import org.junit.jupiter.api.Test;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicLong;
import java.util.ArrayList;
import static org.junit.jupiter.api.Assertions.*;

class LimitadorLoginTest {

    private final AtomicLong reloj = new AtomicLong();
    private final LimitadorLogin limite =
        new LimitadorLogin(5, 60, 100, reloj::get);

    private final String correo = "cliente@gmail.com";

    private void agotarIntentos() {
        for (int i = 0; i < 5; i++) {
            limite.registrarIntento(correo);
        }
    }

    @Test
    void recuperaAccesoAlVencerVentana() {
        agotarIntentos();

        assertThrows(ApiException.class,
            () -> limite.registrarIntento(correo));

        reloj.addAndGet(TimeUnit.SECONDS.toNanos(60));

        assertDoesNotThrow(
            () -> limite.registrarIntento(correo));
    }

    @Test
    void loginExitosoRestableceContador() {
        agotarIntentos();
        limite.exito(correo);

        assertDoesNotThrow(
            () -> limite.registrarIntento(correo));
    }

    @Test
    void bloqueoNoAfectaOtrasCuentas() {
        agotarIntentos();

        assertDoesNotThrow(
            () -> limite.registrarIntento("otro@gmail.com"));
    }

    @Test
    void respetaCapacidadMaximaYLiberaRegistrosVencidos() {
        var pequeno = new LimitadorLogin(5, 60, 1, reloj::get);

        pequeno.registrarIntento(correo);

        var error = assertThrows(ApiException.class,
            () -> pequeno.registrarIntento("otro@gmail.com"));

        assertEquals(429, error.status);

        reloj.addAndGet(TimeUnit.SECONDS.toNanos(60));

        assertDoesNotThrow(
            () -> pequeno.registrarIntento("otro@gmail.com"));
    }

    @Test
    void controlaIntentosConcurrentes() throws Exception {
        var inicio = new CountDownLatch(1);

        try (var executor = Executors.newFixedThreadPool(12)) {
            var tareas = new ArrayList<Future<Integer>>();

            for (int i = 0; i < 12; i++) {
                tareas.add(executor.submit(() -> {
                    inicio.await();

                    try {
                        limite.registrarIntento(correo);
                        return 1;
                    } catch (ApiException e) {
                        assertEquals(429, e.status);
                        return 0;
                    }
                }));
            }

            inicio.countDown();

            int permitidos = 0;

            for (var tarea : tareas) {
                permitidos += tarea.get(5, TimeUnit.SECONDS);
            }

            assertEquals(5, permitidos);
        }
    }

    @Test
    void rechazaConfiguracionInvalida() {
        assertThrows(IllegalArgumentException.class,
            () -> new LimitadorLogin(0, 60, 100, reloj::get));
    }
}
