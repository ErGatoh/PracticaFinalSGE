package es.erpmeseta.ventas.client;

/**
 * Lo que Ventas necesita de Inventario al servir un pedido (I2).
 * Con ventas.catalogo.rest=true se usa SalidasInventarioRest; si no, la simulación local.
 * Los errores llegan ya traducidos como ErrorVentas: 404, 409 o 503.
 */
public interface SalidasInventario {
    /** Stock actual del producto (GET /api/productos/{id}). */
    int stockDisponible(Long productoId);

    /**
     * Registra una SALIDA (POST /api/movimientos) con el número PV como referenciaExterna.
     * Lanza SalidaIncierta si no se sabe si Inventario la llegó a registrar.
     */
    void registrarSalida(Salida salida);

    /**
     * Cuántas SALIDAS de ese producto, cantidad y referencia tiene ya Inventario
     * (GET /api/movimientos?productoId=&tipo=SALIDA). Sirve para resolver una salida incierta.
     */
    int contarSalidas(Salida salida);

    record Salida(String referenciaExterna, Long productoId, int cantidad) {}
}
