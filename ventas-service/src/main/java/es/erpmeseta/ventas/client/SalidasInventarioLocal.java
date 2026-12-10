package es.erpmeseta.ventas.client;

import es.erpmeseta.ventas.exception.ErrorVentas;
import es.erpmeseta.ventas.exception.ErrorVentas.Tipo;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * Simulación de Inventario para la demo aislada y las pruebas. Se usa mientras
 * ventas.catalogo.rest no sea true, igual que CatalogoVentasLocal.
 * El stock vive en memoria: al reiniciar la aplicación vuelve al inicial.
 */
@Component
@ConditionalOnProperty(name = "ventas.catalogo.rest", havingValue = "false", matchIfMissing = true)
public class SalidasInventarioLocal implements SalidasInventario {
    // productoId 2 = MON-024, stock inicial 6 (datos semilla del PDF, pág. 13).
    private static final Map<Long, Integer> STOCK_INICIAL = Map.of(2L, 6);

    private final Map<Long, Integer> stock = new HashMap<>(STOCK_INICIAL);
    private final List<Movimiento> movimientos = new ArrayList<>();

    @Override
    public synchronized int stockDisponible(Long productoId) {
        Integer disponible = stock.get(productoId);
        if (disponible == null) {
            throw new ErrorVentas(Tipo.NO_ENCONTRADO, "Producto " + productoId + " no encontrado en Inventario.");
        }
        return disponible;
    }

    @Override
    public synchronized void registrarSalida(Salida salida) {
        if (salidaRegistrada(salida)) {
            return;
        }
        int disponible = stockDisponible(salida.productoId());
        if (disponible < salida.cantidad()) {
            throw new ErrorVentas(Tipo.CONFLICTO, "Stock insuficiente del producto " + salida.productoId()
                    + ": disponible " + disponible + ", solicitado " + salida.cantidad() + ".");
        }
        stock.put(salida.productoId(), disponible - salida.cantidad());
        movimientos.add(new Movimiento(salida.referenciaExterna(), salida.referenciaLinea(),
                salida.productoId(), salida.cantidad()));
    }

    @Override
    public synchronized boolean salidaRegistrada(Salida salida) {
        return movimientos.stream().anyMatch(movimiento ->
                movimiento.referenciaExterna().equals(salida.referenciaExterna())
                        && movimiento.referenciaLinea().equals(salida.referenciaLinea()));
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
    public record Movimiento(String referenciaExterna, String referenciaLinea, Long productoId, int cantidad) {}
}
