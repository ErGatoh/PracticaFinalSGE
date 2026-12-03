package es.erpmeseta.ventas.client;

import es.erpmeseta.ventas.exception.ErrorVentas;
import es.erpmeseta.ventas.exception.ErrorVentas.Tipo;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/**
 * Simulación de Inventario para desarrollo y pruebas. El stock vive en memoria:
 * al reiniciar la aplicación vuelve al inicial.
 */
@Component
@Profile("local")
public class SalidasInventarioLocal implements SalidasInventario {
    // productoId 2 = MON-024, stock inicial 6 (datos semilla del PDF, pág. 13).
    private static final Map<Long, Integer> STOCK_INICIAL = Map.of(2L, 6);

    private final Map<Long, Integer> stock = new HashMap<>(STOCK_INICIAL);
    private final List<Movimiento> movimientos = new ArrayList<>();

    @Override
    public synchronized void registrarSalidas(String referenciaExterna, List<Salida> salidas) {
        // Primero se comprueba todo y después se descuenta: o salen todas las líneas o ninguna.
        Map<Long, Long> solicitado = new LinkedHashMap<>();
        for (Salida salida : salidas) {
            solicitado.merge(salida.productoId(), (long) salida.cantidad(), Math::addExact);
        }
        solicitado.forEach((productoId, cantidad) -> {
            Integer disponible = stock.get(productoId);
            if (disponible == null) {
                throw new ErrorVentas(Tipo.NO_ENCONTRADO,
                        "Producto " + productoId + " no encontrado en Inventario.");
            }
            if (disponible < cantidad) {
                throw new ErrorVentas(Tipo.CONFLICTO, "Stock insuficiente del producto " + productoId
                        + ": disponible " + disponible + ", solicitado " + cantidad + ".");
            }
        });
        solicitado.forEach((productoId, cantidad) ->
                stock.computeIfPresent(productoId, (id, disponible) -> disponible - Math.toIntExact(cantidad)));
        for (Salida salida : salidas) {
            movimientos.add(new Movimiento(referenciaExterna, salida.productoId(), salida.cantidad()));
        }
    }

    public synchronized int stockDisponible(Long productoId) {
        return stock.getOrDefault(productoId, 0);
    }

    public synchronized List<Movimiento> movimientos() {
        return List.copyOf(movimientos);
    }

    /** Vuelve al stock inicial. Lo usan los tests; equivale a reiniciar la aplicación. */
    public synchronized void reiniciarStock() {
        stock.clear();
        stock.putAll(STOCK_INICIAL);
        movimientos.clear();
    }

    /** SALIDA registrada en la simulación, con el número del pedido como referencia externa. */
    public record Movimiento(String referenciaExterna, Long productoId, int cantidad) {}
}
