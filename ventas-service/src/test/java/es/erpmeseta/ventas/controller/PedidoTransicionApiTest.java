package es.erpmeseta.ventas.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.endsWith;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import es.erpmeseta.ventas.client.SalidasInventarioLocal;
import es.erpmeseta.ventas.model.EstadoPedidoVenta;
import es.erpmeseta.ventas.model.PedidoVenta;
import es.erpmeseta.ventas.service.PedidoFacturacionService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.IllegalTransactionStateException;
import org.springframework.transaction.support.TransactionTemplate;

/** Recorrido completo por HTTP con H2 y las simulaciones locales de CRM, RRHH e Inventario. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles({"local", "test"})
class PedidoTransicionApiTest {
    // Datos comunes del reparto: cliente 3 ACTIVO, comercial 2 y producto 2 (MON-024, stock 6).
    private static final String PEDIDO = """
            {"clienteId":3,"comercialId":2,"lineas":[{"productoId":2,"cantidad":%d,"descuento":0}]}
            """;

    @Autowired MockMvc api;
    @Autowired ObjectMapper json;
    @Autowired SalidasInventarioLocal inventario;
    @Autowired PedidoFacturacionService facturacion;
    @Autowired TransactionTemplate transaccion;

    @BeforeEach
    void reiniciarStock() {
        inventario.reiniciarStock();
    }

    @Test
    void recorridoConfirmarServirYFacturarConStockSuficiente() throws Exception {
        JsonNode pedido = crearPedido(2);
        long id = pedido.path("id").asLong();
        String numero = pedido.path("numero").asText();

        accion(id, "confirmar").andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("CONFIRMADO"))
                .andExpect(jsonPath("$.numero").value(numero))
                .andExpect(jsonPath("$.lineas[0].cantidad").value(2))
                .andExpect(jsonPath("$.total").value(242.00));
        accion(id, "servir").andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("SERVIDO"));

        api.perform(get("/api/pedidos/{id}", id)).andExpect(jsonPath("$.estado").value("SERVIDO"));
        assertThat(inventario.stockDisponible(2L)).isEqualTo(4);
        assertThat(inventario.movimientos()).singleElement().satisfies(movimiento -> {
            assertThat(movimiento.referenciaExterna()).isEqualTo(numero);
            assertThat(movimiento.referenciaLinea()).startsWith(numero + "-");
            assertThat(movimiento.productoId()).isEqualTo(2L);
            assertThat(movimiento.cantidad()).isEqualTo(2);
        });

        // Facturación (paquete C) usa PedidoFacturacionService: emite y deja el pedido FACTURADO.
        api.perform(post("/api/facturas").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"pedidoId\":" + id + "}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.pedidoId").value(id))
                .andExpect(jsonPath("$.total").value(242.00));
        api.perform(get("/api/pedidos/{id}", id)).andExpect(jsonPath("$.estado").value("FACTURADO"));
        accion(id, "cancelar").andExpect(status().isConflict());
    }

    @Test
    void sinStockDevuelve409YConservaConfirmado() throws Exception {
        long id = crearPedido(7).path("id").asLong();
        accion(id, "confirmar").andExpect(status().isOk());

        accion(id, "servir").andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.error").value("Conflict"))
                .andExpect(jsonPath("$.message")
                        .value("Stock insuficiente del producto 2: disponible 6, solicitado 7."))
                .andExpect(jsonPath("$.path").value("/api/pedidos/" + id + "/servir"));

        api.perform(get("/api/pedidos/{id}", id)).andExpect(jsonPath("$.estado").value("CONFIRMADO"));
        assertThat(inventario.stockDisponible(2L)).isEqualTo(6);
        assertThat(inventario.movimientos()).isEmpty();
    }

    @Test
    void sumaCantidadesDeVariasLineasSinDesbordarNiMoverStock() throws Exception {
        long id = json.readTree(api.perform(post("/api/pedidos").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"clienteId":3,"comercialId":2,"lineas":[
                                  {"productoId":2,"cantidad":2147483647,"descuento":0},
                                  {"productoId":2,"cantidad":2147483647,"descuento":0}
                                ]}
                                """))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsByteArray())
                .path("id").asLong();

        accion(id, "confirmar").andExpect(status().isOk());
        accion(id, "servir").andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value(containsString("solicitado 4294967294")));
        api.perform(get("/api/pedidos/{id}", id)).andExpect(jsonPath("$.estado").value("CONFIRMADO"));
        assertThat(inventario.stockDisponible(2L)).isEqualTo(6);
        assertThat(inventario.movimientos()).isEmpty();
    }

    @Test
    void noConfirmaUnBorradorSinLineas() throws Exception {
        long id = json.readTree(api.perform(post("/api/pedidos").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"clienteId\":3,\"comercialId\":2,\"lineas\":[]}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString())
                .path("id").asLong();

        accion(id, "confirmar").andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value(containsString("para confirmarse.")));
        api.perform(get("/api/pedidos/{id}", id)).andExpect(jsonPath("$.estado").value("BORRADOR"));
    }

    @Test
    void rechazaTransicionesFueraDelDiagrama() throws Exception {
        long id = crearPedido(2).path("id").asLong();
        accion(id, "servir").andExpect(status().isConflict());          // BORRADOR no se sirve
        accion(id, "confirmar").andExpect(status().isOk());
        accion(id, "confirmar").andExpect(status().isConflict())        // repetir la acción
                .andExpect(jsonPath("$.message").value(endsWith(" CONFIRMADO.")));
        accion(id, "servir").andExpect(status().isOk());
        accion(id, "cancelar").andExpect(status().isConflict())         // SERVIDO no se cancela
                .andExpect(jsonPath("$.message").value(endsWith("en estado SERVIDO.")));
        api.perform(get("/api/pedidos/{id}", id)).andExpect(jsonPath("$.estado").value("SERVIDO"));
    }

    @Test
    void cancelaDesdeBorradorYDesdeConfirmadoSinMoverStock() throws Exception {
        long borrador = crearPedido(2).path("id").asLong();
        accion(borrador, "cancelar").andExpect(status().isOk()).andExpect(jsonPath("$.estado").value("CANCELADO"));
        accion(borrador, "cancelar").andExpect(status().isConflict());
        accion(borrador, "confirmar").andExpect(status().isConflict());

        long confirmado = crearPedido(2).path("id").asLong();
        accion(confirmado, "confirmar").andExpect(status().isOk());
        accion(confirmado, "cancelar").andExpect(status().isOk()).andExpect(jsonPath("$.estado").value("CANCELADO"));

        assertThat(inventario.stockDisponible(2L)).isEqualTo(6);
    }

    @Test
    void identificadoresInexistentesOInvalidos() throws Exception {
        accion(999999, "confirmar").andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Pedido 999999 no encontrado."));
        accion(0, "servir").andExpect(status().isBadRequest());
        api.perform(post("/api/pedidos/abc/cancelar")).andExpect(status().isBadRequest());
    }

    @Test
    void facturacionObtieneElPedidoServidoYLoMarcaFacturado() throws Exception {
        long id = crearPedido(2).path("id").asLong();
        accion(id, "confirmar").andExpect(status().isOk());
        accion(id, "servir").andExpect(status().isOk());

        // Así lo usará Facturación: las dos operaciones en la transacción que crea la factura.
        transaccion.executeWithoutResult(tx -> {
            PedidoVenta pedido = facturacion.obtenerPedidoServido(id);
            assertThat(pedido.getLineas()).hasSize(1);
            assertThat(pedido.getTotal()).isEqualByComparingTo("242.00");
            facturacion.marcarFacturado(id);
        });
        api.perform(get("/api/pedidos/{id}", id)).andExpect(jsonPath("$.estado").value("FACTURADO"));
        accion(id, "cancelar").andExpect(status().isConflict());
    }

    @Test
    void facturacionNoAdmitePedidosNoServidosNiLlamadasSinTransaccion() throws Exception {
        long id = crearPedido(2).path("id").asLong();
        accion(id, "confirmar").andExpect(status().isOk());

        assertThatThrownBy(() -> transaccion.executeWithoutResult(tx -> facturacion.obtenerPedidoServido(id)))
                .hasMessage("No se puede facturar el pedido " + numero(id) + " en estado CONFIRMADO.");
        assertThatThrownBy(() -> facturacion.marcarFacturado(id))
                .isInstanceOf(IllegalTransactionStateException.class);
        api.perform(get("/api/pedidos/{id}", id))
                .andExpect(jsonPath("$.estado").value(EstadoPedidoVenta.CONFIRMADO.name()));
    }

    private JsonNode crearPedido(int cantidad) throws Exception {
        return json.readTree(api.perform(post("/api/pedidos").contentType(MediaType.APPLICATION_JSON)
                        .content(PEDIDO.formatted(cantidad)))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString());
    }

    private ResultActions accion(long id, String accion) throws Exception {
        return api.perform(post("/api/pedidos/{id}/{accion}", id, accion));
    }

    private String numero(long id) throws Exception {
        return json.readTree(api.perform(get("/api/pedidos/{id}", id))
                .andReturn().getResponse().getContentAsString()).path("numero").asText();
    }
}
