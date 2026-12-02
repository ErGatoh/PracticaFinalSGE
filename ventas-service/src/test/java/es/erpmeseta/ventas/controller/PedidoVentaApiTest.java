package es.erpmeseta.ventas.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import es.erpmeseta.ventas.model.EstadoPedidoVenta;
import es.erpmeseta.ventas.repository.PedidoVentaRepository;
import es.erpmeseta.ventas.service.NumeracionVenta;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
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
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles({"local", "test"})
class PedidoVentaApiTest {
    private static final String CUERPO = """
            {"clienteId":3,"comercialId":2,"observaciones":"Prueba",
             "lineas":[{"productoId":2,"cantidad":2,"descuento":12.35}]}
            """;

    @Autowired MockMvc api;
    @Autowired ObjectMapper json;
    @Autowired PedidoVentaRepository repo;
    @Autowired TransactionTemplate transaccion;
    @Autowired NumeracionVenta numeracion;

    @ParameterizedTest
    @ValueSource(strings = {"http://localhost:8093", "http://localhost:5500", "http://127.0.0.1:5500"})
    void admiteElOrigenDelFrontalParaLeerYGuardarPedidos(String origen) throws Exception {
        api.perform(get("/api/pedidos").header("Origin", origen))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", origen));
        api.perform(options("/api/pedidos").header("Origin", origen)
                        .header("Access-Control-Request-Method", "POST")
                        .header("Access-Control-Request-Headers", "Content-Type"))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", origen))
                .andExpect(header().string("Access-Control-Allow-Methods", containsString("POST")));
        api.perform(post("/api/pedidos").header("Origin", origen)
                        .contentType(MediaType.APPLICATION_JSON).content(CUERPO))
                .andExpect(status().isCreated())
                .andExpect(header().string("Access-Control-Allow-Origin", origen));
    }

    @Test
    void rechazaPeticionesDeUnOrigenNoConfigurado() throws Exception {
        api.perform(options("/api/pedidos").header("Origin", "http://localhost:8999")
                        .header("Access-Control-Request-Method", "POST"))
                .andExpect(status().isForbidden())
                .andExpect(header().doesNotExist("Access-Control-Allow-Origin"));
    }

    @Test
    void creaUnPedidoYRedondeaElIvaPorLinea() throws Exception {
        String cuerpo = """
                {"clienteId":3,"comercialId":2,"lineas":[
                    {"productoId":2,"cantidad":1,"descuento":12.50},
                    {"productoId":2,"cantidad":1,"descuento":12.50}
                ]}
                """;
        crear(cuerpo).andExpect(status().isCreated())
                .andExpect(jsonPath("$.estado").value("BORRADOR"))
                .andExpect(jsonPath("$.observaciones").value(""))
                .andExpect(jsonPath("$.lineas[0].descripcion").value("Monitor 24\""))
                .andExpect(jsonPath("$.lineas[0].precioUnitario").value(100))
                .andExpect(jsonPath("$.lineas[0].baseImponible").value(87.50))
                .andExpect(jsonPath("$.lineas[0].cuotaIva").value(18.38))
                .andExpect(jsonPath("$.lineas[0].id").isNumber())
                .andExpect(jsonPath("$.totalIva").value(36.76))
                .andExpect(jsonPath("$.total").value(211.76));
    }

    @Test
    void admiteUnBorradorSinLineas() throws Exception {
        crear("{\"clienteId\":3,\"comercialId\":2,\"lineas\":[]}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.lineas").isEmpty())
                .andExpect(jsonPath("$.total").value(0));
    }

    @Test
    void reemplazaLineasSinCambiarElNumeroNiLaFecha() throws Exception {
        var original = guardarPedido();
        long id = original.path("id").asLong();
        long lineaAnterior = original.path("lineas").get(0).path("id").asLong();
        api.perform(put("/api/pedidos/{id}", id).contentType(MediaType.APPLICATION_JSON)
                        .content(CUERPO.replace("\"cantidad\":2", "\"cantidad\":3")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.numero").value(original.path("numero").asText()))
                .andExpect(jsonPath("$.fecha").value(original.path("fecha").asText()))
                .andExpect(jsonPath("$.lineas", hasSize(1)))
                .andExpect(jsonPath("$.lineas[0].cantidad").value(3))
                .andExpect(jsonPath("$.lineas[0].id").isNumber());
        var guardado = json.readTree(api.perform(get("/api/pedidos/{id}", id))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
        assertThat(guardado.path("lineas").get(0).path("id").asLong()).isNotEqualTo(lineaAnterior);
        assertThat(guardado.path("lineas").get(0).path("cantidad").asInt()).isEqualTo(3);
    }

    @Test
    void rechazaEditarUnPedidoConfirmado() throws Exception {
        long id = guardarPedido().path("id").asLong();
        transaccion.executeWithoutResult(tx -> repo.findById(id).orElseThrow()
                .cambiarEstado(EstadoPedidoVenta.CONFIRMADO));
        api.perform(put("/api/pedidos/{id}", id).contentType(MediaType.APPLICATION_JSON).content(CUERPO))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Solo se pueden editar pedidos en BORRADOR."));
    }

    @Test
    void combinaFiltrosEIncluyeLosExtremosDeFecha() throws Exception {
        var pedido = guardarPedido();
        String fecha = pedido.path("fecha").asText();
        api.perform(get("/api/pedidos").param("clienteId", "3").param("comercialId", "2")
                        .param("estado", "BORRADOR").param("desde", fecha).param("hasta", fecha))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id == " + pedido.path("id").asLong() + ")]", hasSize(1)));
        api.perform(get("/api/pedidos").param("clienteId", "999"))
                .andExpect(status().isOk()).andExpect(jsonPath("$").isEmpty());
        api.perform(get("/api/pedidos").param("desde", "2026-12-02").param("hasta", "2026-12-01"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.path").value("/api/pedidos"));
    }

    @Test
    void distingueReferenciasInexistentesDeReglasDeNegocio() throws Exception {
        crear(CUERPO.replace("\"clienteId\":3", "\"clienteId\":999")).andExpect(status().isNotFound());
        crear(CUERPO.replace("\"clienteId\":3", "\"clienteId\":4")).andExpect(status().isConflict());
        crear(CUERPO.replace("\"comercialId\":2", "\"comercialId\":999")).andExpect(status().isNotFound());
        crear(CUERPO.replace("\"comercialId\":2", "\"comercialId\":1")).andExpect(status().isConflict());
        crear(CUERPO.replace("\"productoId\":2", "\"productoId\":999")).andExpect(status().isNotFound());
        api.perform(get("/api/pedidos/999999")).andExpect(status().isNotFound());
    }

    @Test
    void rechazaEntradasInvalidasConElFormatoComun() throws Exception {
        crear(CUERPO.replace("\"cantidad\":2", "\"cantidad\":0"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.timestamp").isString())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("Bad Request"))
                .andExpect(jsonPath("$.message").isString())
                .andExpect(jsonPath("$.path").value("/api/pedidos"));
        crear(CUERPO.replace("12.35", "101")).andExpect(status().isBadRequest());
        crear(CUERPO.replace("12.35", "12.345")).andExpect(status().isBadRequest());
        crear(CUERPO.replace("\"cantidad\":2", "\"cantidad\":2.5")).andExpect(status().isBadRequest());
        crear(CUERPO.replace("\"clienteId\":3", "\"total\":1,\"clienteId\":3"))
                .andExpect(status().isBadRequest());
        api.perform(get("/api/pedidos/0")).andExpect(status().isBadRequest());
        api.perform(get("/api/pedidos").param("estado", "OTRO")).andExpect(status().isBadRequest());
    }

    @Test
    void numeracionRevierteAlFallarYReiniciaCadaAnio() {
        transaccion.executeWithoutResult(tx -> {
            assertThat(numeracion.siguientePedido(2090)).isEqualTo("PV-2090-0001");
            tx.setRollbackOnly();
        });
        transaccion.executeWithoutResult(tx -> {
            assertThat(numeracion.siguientePedido(2090)).isEqualTo("PV-2090-0001");
            assertThat(numeracion.siguientePedido(2090)).isEqualTo("PV-2090-0002");
            assertThat(numeracion.siguientePedido(2091)).isEqualTo("PV-2091-0001");
        });
    }

    @Test
    void dosTransaccionesConcurrentesNoRepitenNumero() throws Exception {
        try (var trabajadores = Executors.newFixedThreadPool(2)) {
            Callable<String> solicitar = () -> transaccion.execute(tx -> numeracion.siguientePedido(2092));
            var primero = trabajadores.submit(solicitar);
            var segundo = trabajadores.submit(solicitar);
            assertThat(primero.get(10, TimeUnit.SECONDS))
                    .isNotEqualTo(segundo.get(10, TimeUnit.SECONDS));
        }
    }

    private ResultActions crear(String cuerpo) throws Exception {
        return api.perform(post("/api/pedidos").contentType(MediaType.APPLICATION_JSON).content(cuerpo));
    }

    private com.fasterxml.jackson.databind.JsonNode guardarPedido() throws Exception {
        return json.readTree(crear(CUERPO).andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString());
    }
}
