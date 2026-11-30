package es.erpmeseta.ventas.client;

import java.math.BigDecimal;
import java.util.Optional;

/** Datos externos que Ventas consulta. La implementación local usa datos de prueba. */
public interface CatalogoVentas {
    Optional<Cliente> buscarCliente(Long id);
    Optional<Comercial> buscarComercial(Long id);
    Optional<Producto> buscarProducto(Long id);

    record Cliente(boolean activo) {}
    record Comercial(String rol) {}
    record Producto(String descripcion, BigDecimal precioVenta, int iva) {}
}
