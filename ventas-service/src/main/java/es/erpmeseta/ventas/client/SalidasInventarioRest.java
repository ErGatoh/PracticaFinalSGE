package es.erpmeseta.ventas.client;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import es.erpmeseta.ventas.exception.ErrorVentas;
import es.erpmeseta.ventas.exception.ErrorVentas.Tipo;
import java.net.http.HttpClient;
import java.time.Duration;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

/**
 * Salidas de stock en inventario-service (I2). Mismo interruptor y tiempos que CatalogoVentasRest.
 * Usa las referencias por pedido y línea acordadas en I2.
 */
@Component
@ConditionalOnProperty(name = "ventas.catalogo.rest", havingValue = "true")
class SalidasInventarioRest implements SalidasInventario {
    private static final Duration TIMEOUT = Duration.ofSeconds(3);
    private static final Pattern DISPONIBLE = Pattern.compile("disponible\\D*(\\d+)", Pattern.CASE_INSENSITIVE);
    private static final Pattern SOLICITADO = Pattern.compile("solicitado\\D*(\\d+)", Pattern.CASE_INSENSITIVE);

    private final RestClient inventario;

    SalidasInventarioRest(RestClient.Builder builder, @Value("${inventario.service.url}") String inventarioUrl) {
        var http = HttpClient.newBuilder().connectTimeout(TIMEOUT).build();
        var peticiones = new JdkClientHttpRequestFactory(http);
        peticiones.setReadTimeout(TIMEOUT);
        inventario = builder.clone().requestFactory(peticiones).baseUrl(inventarioUrl).build();
    }

    @Override
    public int stockDisponible(Long productoId) {
        ProductoInventario producto;
        try {
            producto = inventario.get().uri("/api/productos/{id}", productoId).retrieve()
                    .body(ProductoInventario.class);
        } catch (HttpClientErrorException.NotFound error) {
            throw productoNoEncontrado(productoId);
        } catch (RestClientException error) {
            throw noDisponible();
        }
        if (producto == null || producto.stockActual() == null || producto.stockActual() < 0) {
            throw new ErrorVentas(Tipo.DEPENDENCIA_NO_DISPONIBLE, "Inventario devolvió una respuesta no válida.");
        }
        return producto.stockActual();
    }

    @Override
    public void registrarSalida(Salida salida) {
        try {
            var respuesta = inventario.post().uri("/api/movimientos").contentType(MediaType.APPLICATION_JSON)
                    .body(new MovimientoEntrada(salida.productoId(), "SALIDA", "VENTA", salida.cantidad(),
                            "Pedido de venta servido", salida.referenciaExterna(), salida.referenciaLinea()))
                    .retrieve().toEntity(MovimientoInventario.class);
            int estado = respuesta.getStatusCode().value();
            if ((estado != 200 && estado != 201) || !coincide(respuesta.getBody(), salida)) {
                throw salidaNoConfirmada(salida);
            }
        } catch (HttpClientErrorException.Conflict error) {
            throw new ErrorVentas(Tipo.CONFLICTO, traducirConflicto(salida, mensajeDe(error)));
        } catch (HttpClientErrorException.NotFound error) {
            throw productoNoEncontrado(salida.productoId());
        } catch (HttpClientErrorException error) {
            // Otro 4xx: Inventario rechazó la petición y no la registró.
            throw new ErrorVentas(Tipo.DEPENDENCIA_NO_DISPONIBLE,
                    "Inventario rechazó la salida del producto " + salida.productoId() + ".");
        } catch (RestClientException error) {
            // Error 5xx, tiempo agotado o conexión cortada: pudo registrarla o no.
            throw salidaNoConfirmada(salida);
        }
    }

    @Override
    public boolean salidaRegistrada(Salida salida) {
        List<MovimientoInventario> movimientos;
        try {
            movimientos = inventario.get()
                    .uri(uri -> uri.path("/api/movimientos").queryParam("productoId", salida.productoId())
                            .queryParam("tipo", "SALIDA")
                            .queryParam("referenciaExterna", salida.referenciaExterna())
                            .queryParam("referenciaLinea", salida.referenciaLinea()).build())
                    .retrieve().body(new ParameterizedTypeReference<List<MovimientoInventario>>() {});
        } catch (RestClientException error) {
            throw noDisponible();
        }
        if (movimientos == null) {
            throw noDisponible();
        }
        return movimientos.stream().anyMatch(movimiento -> coincide(movimiento, salida));
    }

    private static boolean coincide(MovimientoInventario movimiento, Salida salida) {
        return movimiento != null && salida.referenciaExterna().equals(movimiento.referenciaExterna())
                && salida.referenciaLinea().equals(movimiento.referenciaLinea())
                && salida.productoId().equals(movimiento.productoId())
                && "SALIDA".equals(movimiento.tipo()) && "VENTA".equals(movimiento.origen())
                && movimiento.cantidad() != null && movimiento.cantidad() == salida.cantidad();
    }

    /** Traduce el 409 de Inventario a un mensaje de Ventas, con disponible y solicitado si los indica. */
    static String traducirConflicto(Salida salida, String mensajeInventario) {
        String mensaje = mensajeInventario == null ? "" : mensajeInventario;
        if (mensaje.toLowerCase(java.util.Locale.ROOT).contains("inactivo")) {
            return "El producto " + salida.productoId() + " está inactivo y no admite movimientos.";
        }
        Matcher disponible = DISPONIBLE.matcher(mensaje);
        Matcher solicitado = SOLICITADO.matcher(mensaje);
        if (disponible.find() && solicitado.find()) {
            return "Stock insuficiente del producto " + salida.productoId() + ": disponible " + disponible.group(1)
                    + ", solicitado " + solicitado.group(1) + ".";
        }
        return "Inventario rechazó la salida del producto " + salida.productoId() + ".";
    }

    private static String mensajeDe(RestClientResponseException error) {
        try {
            ErrorInventario cuerpo = error.getResponseBodyAs(ErrorInventario.class);
            return cuerpo == null ? null : cuerpo.message();
        } catch (RuntimeException ilegible) {
            return null;
        }
    }

    private static ErrorVentas productoNoEncontrado(Long productoId) {
        return new ErrorVentas(Tipo.NO_ENCONTRADO, "Producto " + productoId + " no encontrado en Inventario.");
    }

    private static ErrorVentas noDisponible() {
        return new ErrorVentas(Tipo.DEPENDENCIA_NO_DISPONIBLE, "No se pudo consultar Inventario. Inténtalo más tarde.");
    }

    private static SalidaIncierta salidaNoConfirmada(Salida salida) {
        return new SalidaIncierta("Inventario no confirmó la salida del producto " + salida.productoId()
                + ". Inténtalo más tarde.");
    }

    // Cuerpo de POST /api/movimientos (I2).
    record MovimientoEntrada(Long productoId, String tipo, String origen, int cantidad, String motivo,
                             String referenciaExterna, String referenciaLinea) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record ProductoInventario(Integer stockActual) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record MovimientoInventario(Long productoId, String tipo, String origen, Integer cantidad,
                                        String referenciaExterna, String referenciaLinea) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record ErrorInventario(String message) {}
}
