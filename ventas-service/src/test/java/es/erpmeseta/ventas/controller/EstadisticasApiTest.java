package es.erpmeseta.ventas.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import es.erpmeseta.ventas.model.EstadoPedidoVenta;
import es.erpmeseta.ventas.model.Factura;
import es.erpmeseta.ventas.model.LineaPedidoVenta;
import es.erpmeseta.ventas.model.PedidoVenta;
import es.erpmeseta.ventas.repository.FacturaRepository;
import es.erpmeseta.ventas.repository.PedidoVentaRepository;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.support.TransactionTemplate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles({"local", "test"})
class EstadisticasApiTest {
    @Autowired MockMvc api;
    @Autowired ObjectMapper json;
    @Autowired FacturaRepository facturas;
    @Autowired PedidoVentaRepository pedidos;
    @Autowired TransactionTemplate transaccion;
    @Autowired Clock reloj;

    @BeforeEach
    void limpiarDatos() {
        transaccion.executeWithoutResult(tx -> {
            facturas.deleteAll();
            pedidos.deleteAll();
        });
    }

    @Test
    void devuelveEstructuraYSeriesVaciasCuandoNoHayVentas() throws Exception {
        JsonNode respuesta = json.readTree(api.perform(get("/api/estadisticas"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());

        assertThat(respuesta.path("modulo").asText()).isEqualTo("ventas");
        assertThat(respuesta.path("generadoEn").asText()).isNotBlank();
        assertThat(valorKpi(respuesta, "facturadoMes")).isEqualByComparingTo("0.00");
        assertThat(valorKpi(respuesta, "pedidosPendientes")).isEqualByComparingTo("0");
        assertThat(valorKpi(respuesta, "ticketMedio")).isEqualByComparingTo("0.00");
        assertThat(serie(respuesta, "ventasPorMes").path("puntos").size()).isEqualTo(12);
        assertThat(serie(respuesta, "topProductos").path("puntos").isEmpty()).isTrue();
        for (JsonNode punto : serie(respuesta, "ventasPorMes").path("puntos")) {
            assertThat(punto.path("valor").decimalValue()).isEqualByComparingTo("0.00");
        }

        api.perform(get("/api/estadisticas/ventas-por-comercial")
                        .param("mes", Integer.toString(LocalDate.now(reloj).getMonthValue()))
                        .param("anio", Integer.toString(LocalDate.now(reloj).getYear())))
                .andExpect(status().isOk()).andExpect(jsonPath("$").isArray())
                .andExpect(jsonPath("$").isEmpty());

        api.perform(get("/api/estadisticas/ventas-por-comercial")
                        .param("mes", "12").param("anio", "9999"))
                .andExpect(status().isOk()).andExpect(jsonPath("$").isEmpty());
    }

    @Test
    void calculaKpisTopProductosYDoceMesesExcluyendoFacturasAnuladas() throws Exception {
        YearMonth actual = YearMonth.from(LocalDate.now(reloj));
        crearFactura(actual.atDay(4), 11L, 2L, "Monitor 24 pulgadas", 2, "100.00", 21, false);
        crearFactura(actual.atDay(8), 11L, 3L, "Teclado", 1, "50.00", 21, false);
        crearFactura(actual.minusMonths(1).atDay(10), 22L, 2L,
                "Monitor 24 pulgadas", 3, "100.00", 21, false);
        crearFactura(actual.atDay(9), 99L, 4L, "Ratón", 8, "10.00", 21, true);
        crearPedidoPendiente(EstadoPedidoVenta.BORRADOR);
        crearPedidoPendiente(EstadoPedidoVenta.CONFIRMADO);

        JsonNode respuesta = json.readTree(api.perform(get("/api/estadisticas"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());

        assertThat(valorKpi(respuesta, "facturadoMes")).isEqualByComparingTo("302.50");
        assertThat(valorKpi(respuesta, "pedidosPendientes")).isEqualByComparingTo("2");
        assertThat(valorKpi(respuesta, "ticketMedio")).isEqualByComparingTo("151.25");

        JsonNode ventas = serie(respuesta, "ventasPorMes").path("puntos");
        assertThat(ventas.size()).isEqualTo(12);
        assertThat(ventas.get(10).path("etiqueta").asText()).isEqualTo(actual.minusMonths(1).toString());
        assertThat(ventas.get(10).path("valor").decimalValue()).isEqualByComparingTo("363.00");
        assertThat(ventas.get(11).path("etiqueta").asText()).isEqualTo(actual.toString());
        assertThat(ventas.get(11).path("valor").decimalValue()).isEqualByComparingTo("302.50");

        JsonNode productos = serie(respuesta, "topProductos").path("puntos");
        assertThat(productos.size()).isEqualTo(2);
        assertThat(productos.get(0).path("etiqueta").asText()).isEqualTo("2 - Monitor 24 pulgadas");
        assertThat(productos.get(0).path("valor").decimalValue()).isEqualByComparingTo("2");
        assertThat(productos.get(1).path("etiqueta").asText()).isEqualTo("3 - Teclado");
        assertThat(productos.get(1).path("valor").decimalValue()).isEqualByComparingTo("1");

        api.perform(get("/api/estadisticas/ventas-por-comercial")
                        .param("mes", Integer.toString(actual.getMonthValue()))
                        .param("anio", Integer.toString(actual.getYear())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", org.hamcrest.Matchers.hasSize(1)))
                .andExpect(jsonPath("$[0].comercialId").value(11))
                .andExpect(jsonPath("$[0].totalFacturado").value(302.50));
    }

    @Test
    void limitaElTopACincoYOrdenaLosEmpatesPorIdentificadorDeProducto() throws Exception {
        YearMonth actual = YearMonth.from(LocalDate.now(reloj));
        crearFactura(actual.atDay(3), 1L, 9L, "Producto nueve", 10, "1.00", 21, false);
        crearFactura(actual.atDay(3), 1L, 8L, "Producto ocho", 9, "1.00", 21, false);
        crearFactura(actual.atDay(3), 1L, 6L, "Producto seis", 8, "1.00", 21, false);
        crearFactura(actual.atDay(3), 1L, 4L, "Producto cuatro", 6, "1.00", 21, false);
        crearFactura(actual.atDay(3), 1L, 2L, "Producto dos", 6, "1.00", 21, false);
        crearFactura(actual.atDay(3), 1L, 3L, "Producto tres", 5, "1.00", 21, false);

        JsonNode respuesta = json.readTree(api.perform(get("/api/estadisticas"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
        JsonNode productos = serie(respuesta, "topProductos").path("puntos");

        assertThat(productos.size()).isEqualTo(5);
        assertThat(productos.get(0).path("etiqueta").asText()).isEqualTo("9 - Producto nueve");
        assertThat(productos.get(1).path("etiqueta").asText()).isEqualTo("8 - Producto ocho");
        assertThat(productos.get(2).path("etiqueta").asText()).isEqualTo("6 - Producto seis");
        assertThat(productos.get(3).path("etiqueta").asText()).isEqualTo("2 - Producto dos");
        assertThat(productos.get(4).path("etiqueta").asText()).isEqualTo("4 - Producto cuatro");
    }

    @Test
    void rechazaMesYAnioFueraDelContrato() throws Exception {
        api.perform(get("/api/estadisticas/ventas-por-comercial")
                        .param("mes", "13").param("anio", "2026"))
                .andExpect(status().isBadRequest());
        api.perform(get("/api/estadisticas/ventas-por-comercial")
                        .param("mes", "12").param("anio", "1999"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void respondeConElFormatoComunSiFaltaUnParametroDeI9() throws Exception {
        String ruta = "/api/estadisticas/ventas-por-comercial";
        for (String parametroPresente : List.of("mes", "anio")) {
            String valor = "mes".equals(parametroPresente) ? "12" : "2026";
            api.perform(get(ruta).param(parametroPresente, valor))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.timestamp").isString())
                    .andExpect(jsonPath("$.status").value(400))
                    .andExpect(jsonPath("$.error").value("Bad Request"))
                    .andExpect(jsonPath("$.message").isNotEmpty())
                    .andExpect(jsonPath("$.path").value(ruta));
        }
    }

    private BigDecimal valorKpi(JsonNode respuesta, String clave) {
        for (JsonNode kpi : respuesta.path("kpis")) {
            if (clave.equals(kpi.path("clave").asText())) {
                return kpi.path("valor").decimalValue();
            }
        }
        throw new AssertionError("No se encontró el KPI " + clave);
    }

    private JsonNode serie(JsonNode respuesta, String nombre) {
        for (JsonNode serie : respuesta.path("series")) {
            if (nombre.equals(serie.path("nombre").asText())) {
                return serie;
            }
        }
        throw new AssertionError("No se encontró la serie " + nombre);
    }

    private void crearPedidoPendiente(EstadoPedidoVenta estado) {
        transaccion.executeWithoutResult(tx -> {
            PedidoVenta pedido = nuevoPedido(LocalDate.now(reloj), 2L, 1L, "Pedido pendiente", 1,
                    "100.00", 21);
            pedido.cambiarEstado(estado);
            pedidos.save(pedido);
        });
    }

    private void crearFactura(LocalDate fecha, Long comercial, Long productoId, String descripcion,
                              int cantidad, String precio, int iva, boolean anular) {
        transaccion.executeWithoutResult(tx -> {
            PedidoVenta pedido = nuevoPedido(fecha, comercial, productoId, descripcion, cantidad, precio, iva);
            pedido.cambiarEstado(EstadoPedidoVenta.FACTURADO);
            PedidoVenta guardado = pedidos.saveAndFlush(pedido);
            Factura factura = facturas.saveAndFlush(new Factura(
                    "F-" + UUID.randomUUID().toString().substring(0, 12), fecha,
                    guardado, "B00000000", "Empresa de prueba"));
            if (anular) {
                factura.anular();
            }
        });
    }

    private PedidoVenta nuevoPedido(LocalDate fecha, Long comercial, Long productoId,
                                    String descripcion, int cantidad, String precio, int iva) {
        LineaPedidoVenta linea = new LineaPedidoVenta(productoId, descripcion, cantidad,
                new BigDecimal(precio), BigDecimal.ZERO.setScale(2), iva);
        return new PedidoVenta("PV-" + UUID.randomUUID().toString().substring(0, 12),
                fecha, 3L, comercial, "", List.of(linea));
    }
}
