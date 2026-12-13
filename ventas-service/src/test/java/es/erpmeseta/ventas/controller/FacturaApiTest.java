package es.erpmeseta.ventas.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import es.erpmeseta.ventas.model.EstadoPedidoVenta;
import es.erpmeseta.ventas.model.Factura;
import es.erpmeseta.ventas.repository.FacturaRepository;
import es.erpmeseta.ventas.repository.PedidoVentaRepository;
import es.erpmeseta.ventas.service.FacturaService;
import java.time.Clock;
import java.time.LocalDate;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.support.TransactionTemplate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles({"local", "test"})
class FacturaApiTest {
    @Autowired MockMvc api;
    @Autowired ObjectMapper json;
    @Autowired PedidoVentaRepository pedidos;
    @Autowired FacturaRepository facturas;
    @Autowired FacturaService servicio;
    @Autowired TransactionTemplate transaccion;
    @Autowired Clock reloj;

    @Test
    void emiteLaFacturaDeUnPedidoServidoYLoMarcaFacturado() throws Exception {
        LocalDate hoy = LocalDate.now(reloj);
        long pedidoId = pedidoEn(EstadoPedidoVenta.SERVIDO);
        emitir(pedidoId).andExpect(status().isCreated())
                .andExpect(jsonPath("$.pedidoId").value(pedidoId))
                .andExpect(jsonPath("$.serie").value("F"))
                .andExpect(jsonPath("$.fechaEmision").value(hoy.toString()))
                .andExpect(jsonPath("$.fechaVencimiento").value(hoy.plusDays(30).toString()))
                .andExpect(jsonPath("$.clienteId").value(3))
                .andExpect(jsonPath("$.comercialId").value(2))
                .andExpect(jsonPath("$.nifCliente").value("B00000000"))
                .andExpect(jsonPath("$.razonSocialCliente").value("Academia Tormes"))
                .andExpect(jsonPath("$.estado").value("EMITIDA"))
                .andExpect(jsonPath("$.lineas", hasSize(1)))
                .andExpect(jsonPath("$.lineas[0].total").value(242))
                .andExpect(jsonPath("$.baseImponible").value(200))
                .andExpect(jsonPath("$.totalIva").value(42))
                .andExpect(jsonPath("$.total").value(242))
                .andExpect(jsonPath("$.totalCobrado").value(0))
                .andExpect(jsonPath("$.pendiente").value(242))
                .andExpect(jsonPath("$.cobros").isEmpty());
        api.perform(get("/api/pedidos/{id}", pedidoId))
                .andExpect(jsonPath("$.estado").value("FACTURADO"));
    }

    @ParameterizedTest
    @EnumSource(value = EstadoPedidoVenta.class, names = "SERVIDO", mode = EnumSource.Mode.EXCLUDE)
    void rechazaPedidosQueNoEstanServidos(EstadoPedidoVenta estado) throws Exception {
        long pedidoId = pedidoEn(estado);
        emitir(pedidoId).andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.message").isString())
                .andExpect(jsonPath("$.path").value("/api/facturas"));
        api.perform(get("/api/pedidos/{id}", pedidoId))
                .andExpect(jsonPath("$.estado").value(estado.name()));
    }

    @Test
    void losIntentosFallidosNoDejanHuecosEnLaNumeracion() throws Exception {
        JsonNode primera = facturaNueva();
        emitir(primera.path("pedidoId").asLong()).andExpect(status().isConflict());

        // La factura, su número y el cambio de estado del pedido se deshacen juntos.
        long pedidoId = pedidoEn(EstadoPedidoVenta.SERVIDO);
        transaccion.executeWithoutResult(tx -> {
            servicio.emitir(pedidoId);
            tx.setRollbackOnly();
        });
        api.perform(get("/api/pedidos/{id}", pedidoId))
                .andExpect(jsonPath("$.estado").value("SERVIDO"));

        JsonNode segunda = leer(emitir(pedidoId).andExpect(status().isCreated()));
        assertThat(primera.path("numero").asText()).matches("F-\\d{4}-\\d{4,}");
        assertThat(correlativo(segunda)).isEqualTo(correlativo(primera) + 1);
    }

    @Test
    void registraCobrosHastaCompletarElTotal() throws Exception {
        long id = facturaNueva().path("id").asLong();
        cobrar(id, "200.50").andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.importe").value(200.50))
                .andExpect(jsonPath("$.metodo").value("TRANSFERENCIA"));
        cobrar(id, "41.51").andExpect(status().isConflict());
        JsonNode parcial = facturaListada(id);
        assertThat(parcial.path("estado").asText()).isEqualTo("EMITIDA");
        assertThat(parcial.path("pendiente").decimalValue()).isEqualByComparingTo("41.50");

        cobrar(id, "41.50").andExpect(status().isCreated());
        JsonNode cobrada = facturaListada(id);
        assertThat(cobrada.path("estado").asText()).isEqualTo("COBRADA");
        assertThat(cobrada.path("cobros")).hasSize(2);
        cobrar(id, "0.01").andExpect(status().isConflict());
        api.perform(post("/api/facturas/{id}/anular", id)).andExpect(status().isConflict());
    }

    @Test
    void dosCobrosSimultaneosNoSuperanElTotal() throws Exception {
        long id = facturaNueva().path("id").asLong();
        try (var trabajadores = Executors.newFixedThreadPool(2)) {
            Callable<Integer> cobro = () -> cobrar(id, "200.00").andReturn().getResponse().getStatus();
            var primero = trabajadores.submit(cobro);
            var segundo = trabajadores.submit(cobro);
            assertThat(new int[] {primero.get(10, TimeUnit.SECONDS), segundo.get(10, TimeUnit.SECONDS)})
                    .containsExactlyInAnyOrder(201, 409);
        }
        assertThat(facturaListada(id).path("totalCobrado").decimalValue()).isEqualByComparingTo("200");
    }

    @Test
    void anulaSinCobrosYConservaNumeroYPedidoFacturado() throws Exception {
        JsonNode factura = facturaNueva();
        long id = factura.path("id").asLong();
        long pedidoId = factura.path("pedidoId").asLong();
        api.perform(post("/api/facturas/{id}/anular", id)).andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("ANULADA"))
                .andExpect(jsonPath("$.numero").value(factura.path("numero").asText()));
        assertThat(facturaListada(id).path("estado").asText()).isEqualTo("ANULADA");
        api.perform(post("/api/facturas/{id}/anular", id)).andExpect(status().isConflict());
        cobrar(id, "10").andExpect(status().isConflict());
        emitir(pedidoId).andExpect(status().isConflict());
    }

    @Test
    void filtraPorClienteYPorEstadoIncluidaVencida() throws Exception {
        long emitida = facturaNueva().path("id").asLong();
        long vencida = facturaVencida();
        for (var caso : new Object[][] {{"VENCIDA", vencida, emitida}, {"EMITIDA", emitida, vencida}}) {
            api.perform(get("/api/facturas").param("clienteId", "3").param("estado", (String) caso[0]))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$[?(@.id == " + caso[1] + ")]", hasSize(1)))
                    .andExpect(jsonPath("$[?(@.id == " + caso[2] + ")]", hasSize(0)));
        }
        api.perform(get("/api/facturas").param("clienteId", "999"))
                .andExpect(status().isOk()).andExpect(jsonPath("$").isEmpty());
        cobrar(vencida, "242").andExpect(status().isCreated());
        assertThat(facturaListada(vencida).path("estado").asText()).isEqualTo("COBRADA");
    }

    @Test
    void distingueRecursosInexistentesYEntradasInvalidas() throws Exception {
        emitir(999999).andExpect(status().isNotFound());
        cobrar(999999, "10").andExpect(status().isNotFound());
        api.perform(post("/api/facturas/999999/anular")).andExpect(status().isNotFound());

        enviar("/api/facturas", "{}").andExpect(status().isBadRequest());
        emitir(0).andExpect(status().isBadRequest());
        api.perform(get("/api/facturas").param("estado", "OTRO")).andExpect(status().isBadRequest());
        api.perform(get("/api/facturas").param("clienteId", "0")).andExpect(status().isBadRequest());

        long id = facturaNueva().path("id").asLong();
        for (String importe : new String[] {"0", "-5", "10.001", "null"}) {
            cobrar(id, importe).andExpect(status().isBadRequest());
        }
        String hoy = LocalDate.now(reloj).toString();
        String manana = LocalDate.now(reloj).plusDays(1).toString();
        String ruta = "/api/facturas/" + id + "/cobros";
        enviar(ruta, cuerpoCobro(manana, "10", "TARJETA")).andExpect(status().isBadRequest());
        enviar(ruta, cuerpoCobro(hoy, "10", "BIZUM")).andExpect(status().isBadRequest());
        assertThat(facturaListada(id).path("cobros")).isEmpty();
    }

    @Test
    void exportaSoloFacturasDelIntervaloYEscapaLosDatosFiscales() throws Exception {
        LocalDate hoy = LocalDate.now(reloj);
        long id = pedidoEn(EstadoPedidoVenta.FACTURADO);
        String numero = "F-2001-" + id;
        transaccion.executeWithoutResult(tx -> facturas.save(new Factura(numero, hoy,
                pedidos.findById(id).orElseThrow(), "B00000000", "=dato;\"Academía\"")));
        JsonNode anulada = facturaNueva();
        api.perform(post("/api/facturas/{id}/anular", anulada.path("id").asLong()))
                .andExpect(status().isOk());

        String csv = api.perform(get("/api/facturas/export.csv").param("desde", hoy.toString())
                        .param("hasta", hoy.toString()))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Disposition", "attachment; filename=\"facturas.csv\""))
                .andExpect(content().contentType("text/csv;charset=UTF-8"))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertThat(csv).startsWith("numero;fechaEmision;fechaVencimiento;")
                .contains(numero + ";", "\"'=dato;\"\"Academía\"\"\";EMITIDA;200.00;42.00;242.00;0.00;242.00")
                .doesNotContain(anulada.path("numero").asText() + ";");

        String sinFilas = api.perform(get("/api/facturas/export.csv").param("hasta", "2000-01-01"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        assertThat(sinFilas.lines()).hasSize(1);
        api.perform(get("/api/facturas/export.csv").param("desde", "2026-12-03")
                        .param("hasta", "2026-12-02").accept("application/json"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentType("application/json"))
                .andExpect(jsonPath("$.path").value("/api/facturas/export.csv"))
                .andExpect(jsonPath("$.message").isNotEmpty());
        api.perform(get("/api/facturas/export.csv").param("desde", "31-12-2026").accept("text/csv"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentType("application/json"))
                .andExpect(jsonPath("$.message").isNotEmpty());
    }

    private long pedidoEn(EstadoPedidoVenta estado) throws Exception {
        long id = leer(enviar("/api/pedidos", """
                {"clienteId":3,"comercialId":2,
                 "lineas":[{"productoId":2,"cantidad":2,"descuento":0}]}
                """).andExpect(status().isCreated())).path("id").asLong();
        transaccion.executeWithoutResult(tx -> pedidos.findById(id).orElseThrow().cambiarEstado(estado));
        return id;
    }

    private JsonNode facturaNueva() throws Exception {
        return leer(emitir(pedidoEn(EstadoPedidoVenta.SERVIDO)).andExpect(status().isCreated()));
    }

    /** Emitida hace 31 días: se guarda directamente porque la API siempre usa la fecha de hoy. */
    private long facturaVencida() throws Exception {
        long pedidoId = pedidoEn(EstadoPedidoVenta.FACTURADO);
        return transaccion.execute(tx -> facturas.save(new Factura("F-2000-" + pedidoId,
                LocalDate.now(reloj).minusDays(31), pedidos.findById(pedidoId).orElseThrow(),
                "B00000000", "Academia Tormes")).getId());
    }

    private JsonNode facturaListada(long id) throws Exception {
        for (JsonNode factura : leer(api.perform(get("/api/facturas")).andExpect(status().isOk()))) {
            if (factura.path("id").asLong() == id) return factura;
        }
        throw new AssertionError("La factura " + id + " no está en el listado.");
    }

    private ResultActions emitir(long pedidoId) throws Exception {
        return enviar("/api/facturas", "{\"pedidoId\":" + pedidoId + "}");
    }

    private ResultActions cobrar(long id, String importe) throws Exception {
        return enviar("/api/facturas/" + id + "/cobros",
                cuerpoCobro(LocalDate.now(reloj).toString(), importe, "TRANSFERENCIA"));
    }

    private String cuerpoCobro(String fecha, String importe, String metodo) {
        return "{\"fecha\":\"%s\",\"importe\":%s,\"metodo\":\"%s\"}".formatted(fecha, importe, metodo);
    }

    private ResultActions enviar(String ruta, String cuerpo) throws Exception {
        return api.perform(post(ruta).contentType(MediaType.APPLICATION_JSON).content(cuerpo));
    }

    private JsonNode leer(ResultActions respuesta) throws Exception {
        return json.readTree(respuesta.andReturn().getResponse().getContentAsByteArray());
    }

    private int correlativo(JsonNode factura) {
        String numero = factura.path("numero").asText();
        return Integer.parseInt(numero.substring(numero.lastIndexOf('-') + 1));
    }
}
