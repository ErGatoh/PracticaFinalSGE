package es.erpmeseta.ventas.client;

import java.math.BigDecimal;
import java.util.Map;
import java.util.Optional;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "ventas.catalogo.rest", havingValue = "false", matchIfMissing = true)
class CatalogoVentasLocal implements CatalogoVentas {
    private static final Map<Long, Cliente> CLIENTES = Map.of(
            1L, new Cliente(true),
            2L, new Cliente(true),
            3L, new Cliente(true),
            4L, new Cliente(false),
            5L, new Cliente(false));
    
    private static final Map<Long, Comercial> COMERCIALES = Map.of(
            1L, new Comercial("DIRECCION"),
            2L, new Comercial("COMERCIAL"),
            3L, new Comercial("COMERCIAL"),
            4L, new Comercial("ALMACEN"),
            5L, new Comercial("COMPRAS"),
            6L, new Comercial("ADMINISTRACION"));
    
    // Precio de prueba del ejemplo de OpenAPI. El catálogo real vive en Inventario.
    private static final Map<Long, Producto> PRODUCTOS = Map.of(
            2L, new Producto("Monitor 24\"", new BigDecimal("100.00"), 21));

    @Override
    public Optional<Cliente> buscarCliente(Long id) {
        return Optional.ofNullable(CLIENTES.get(id));
    }

    @Override
    public Optional<Comercial> buscarComercial(Long id) {
        return Optional.ofNullable(COMERCIALES.get(id));
    }

    @Override
    public Optional<Producto> buscarProducto(Long id) {
        return Optional.ofNullable(PRODUCTOS.get(id));
    }
}
