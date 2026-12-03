package es.erpmeseta.ventas.client;

import java.util.List;

/**
 * Salidas de stock que Ventas registra en Inventario al servir un pedido (I2).
 * En Sprint 1 se usa la simulación local; la llamada real a inventario-service llega en Sprint 2.
 */
public interface SalidasInventario {
    /**
     * Registra una SALIDA por línea con referenciaExterna igual al número del pedido (PV-...).
     * Si falta stock de algún producto lanza ErrorVentas CONFLICTO (409) y no registra ninguna salida.
     */
    void registrarSalidas(String referenciaExterna, List<Salida> salidas);

    record Salida(Long productoId, int cantidad) {}
}
