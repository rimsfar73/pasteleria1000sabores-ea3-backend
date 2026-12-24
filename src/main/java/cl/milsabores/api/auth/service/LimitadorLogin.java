package cl.milsabores.api.auth.service;

import cl.milsabores.api.common.exception.ApiException;
import java.time.Duration;
import java.util.HashMap;
import java.util.Map;
import java.util.function.LongSupplier;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class LimitadorLogin {

    private record Ventana(long inicio, int intentos) {}

    private final Map<String, Ventana> registros = new HashMap<>();
    private final int maxIntentos;
    private final long duracion;
    private final int capacidad;
    private final LongSupplier reloj;

    @Autowired
    public LimitadorLogin(
            @Value("${app.login-max-attempts:5}") int maxIntentos,
            @Value("${app.login-window-seconds:60}") long segundos) {
        this(maxIntentos, segundos, 10000, System::nanoTime);
    }

    LimitadorLogin(int maxIntentos, long segundos,
                   int capacidad, LongSupplier reloj) {
        if (maxIntentos < 1 || segundos < 1 || capacidad < 1)
            throw new IllegalArgumentException("Configuracion invalida");

        this.maxIntentos = maxIntentos;
        this.duracion = Duration.ofSeconds(segundos).toNanos();
        this.capacidad = capacidad;
        this.reloj = reloj;
    }

    public synchronized void registrarIntento(String correo) {
        long ahora = reloj.getAsLong();
        Ventana v = registros.get(correo);

        if (v == null || ahora - v.inicio() >= duracion) {
            registros.remove(correo);

            if (registros.size() >= capacidad) {
                registros.entrySet().removeIf(
                    e -> ahora - e.getValue().inicio() >= duracion);
            }

            if (registros.size() >= capacidad)
                throw limiteExcedido();

            registros.put(correo, new Ventana(ahora, 1));
            return;
        }

        if (v.intentos() >= maxIntentos)
            throw limiteExcedido();

        registros.put(correo,
            new Ventana(v.inicio(), v.intentos() + 1));
    }

    public synchronized void exito(String correo) {
        registros.remove(correo);
    }

    private ApiException limiteExcedido() {
        return new ApiException(429,
            "Demasiados intentos. Intenta nuevamente más tarde.");
    }
}
