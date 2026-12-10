package es.erpmeseta.ventas.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import es.erpmeseta.ventas.model.EstadoPedidoVenta;
import es.erpmeseta.ventas.repository.PedidoVentaRepository;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.support.TransactionTemplate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Facturación con CRM por HTTP (I1) y consulta del historial para la ficha 360 (I6). */
@SpringBootTest(properties = {
        "ventas.catalogo.rest=true",
        "spring.datasource.url=jdbc:h2:mem:facturas_rest_test;MODE=MySQL;DB_CLOSE_DELAY=-1"
})
@AutoConfigureMockMvc
@ActiveProfiles({"local", "test"})
class FacturaIntegracionRestTest {
    private static final String CLIENTE = "/api/clientes/3";
    private static final String CLIENTE_CRM = """
            {"id":3,"nif":"B37000003","razonSocial":"Academia Tormes S.L.","estado":"ACTIVO","provincia":"Salamanca"}
            """;

    private static final Map<String, Respuesta> RESPUESTAS = new ConcurrentHashMap<>();
    private static final HttpServer PROVEEDORES = arrancarProveedores();

    @Autowired MockMvc api;
    @Autowired ObjectMapper json;
    @Autowired PedidoVentaRepository pedidos;
    @Autowired TransactionTemplate transaccion;

    @DynamicPropertySource
    static void urls(DynamicPropertyRegistry propiedades) {
        String base = "http://127.0.0.1:" + PROVEEDORES.getAddress().getPort();
        propiedades.add("crm.service.url", () -> base);
        propiedades.add("rrhh.service.url", () -> base);
        propiedades.add("inventario.service.url", () -> base);
    }

    @BeforeEach
    void prepararRespuestas() {
        RESPUESTAS.clear();
        RESPUESTAS.put(CLIENTE, ok(CLIENTE_CRM));
        RESPUESTAS.put("/api/empleados/2", ok("{\"id\":2,\"rol\":\"COMERCIAL\",\"activo\":true}"));
        RESPUESTAS.put("/api/productos/2", ok(
                "{\"id\":2,\"nombre\":\"Monitor 24 pulgadas\",\"precioVenta\":100.00,\"iva\":21,\"stockActual\":6}"));
    }

    @AfterAll
    static void pararProveedores() {
        PROVEEDORES.stop(0);
    }

    @Test
    void copiaNifYRazonSocialDeCrmYLosConservaSiCrmCambia() throws Exception {
        long pedidoId = pedidoServido();
        long id = leer(emitir(pedidoId).andExpect(status().isCreated())
                .andExpect(jsonPath("$.nifCliente").value("B37000003"))
                .andExpect(jsonPath("$.razonSocialCliente").value("Academia Tormes S.L."))
                .andExpect(jsonPath("$.total").value(242))).path("id").asLong();
        api.perform(get("/api/pedidos/{id}", pedidoId)).andExpect(jsonPath("$.estado").value("FACTURADO"));

        RESPUESTAS.put(CLIENTE, ok(CLIENTE_CRM.replace("Academia Tormes S.L.", "Nuevo nombre S.A.")));
        JsonNode guardada = facturaDelHistorial(id);
        assertThat(guardada.path("razonSocialCliente").asText()).isEqualTo("Academia Tormes S.L.");
        assertThat(guardada.path("nifCliente").asText()).isEqualTo("B37000003");
    }

    @ParameterizedTest(name = "CRM {0}")
    @CsvSource({"responde 500,500,0", "tarda más de 3 s,200,3500"})
    void crmCaidoNoDejaUnaEmisionAMedias(String caso, int estado, int demoraMs) throws Exception {
        int anterior = correlativo(leer(emitir(pedidoServido()).andExpect(status().isCreated())));
        long pedidoId = pedidoServido();

        RESPUESTAS.put(CLIENTE, new Respuesta(estado, CLIENTE_CRM, demoraMs));
        emitir(pedidoId).andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.status").value(503))
                .andExpect(jsonPath("$.message").value("No se pudo consultar CRM. Inténtalo más tarde."))
                .andExpect(jsonPath("$.path").value("/api/facturas"));
        api.perform(get("/api/pedidos/{id}", pedidoId)).andExpect(jsonPath("$.estado").value("SERVIDO"));
        api.perform(get("/api/facturas"))
                .andExpect(jsonPath("$[?(@.pedidoId == " + pedidoId + ")]", hasSize(0)));

        // Al volver CRM se factura con el número siguiente: el intento fallido no dejó hueco.
        RESPUESTAS.put(CLIENTE, ok(CLIENTE_CRM));
        assertThat(correlativo(leer(emitir(pedidoId).andExpect(status().isCreated())))).isEqualTo(anterior + 1);
    }

    @Test
    void rechazaDatosFiscalesIncompletosYClientesQueYaNoExisten() throws Exception {
        long pedidoId = pedidoServido();
        RESPUESTAS.put(CLIENTE, ok("{\"id\":3,\"nif\":\" \",\"razonSocial\":\"Academia Tormes\",\"estado\":\"ACTIVO\"}"));
        emitir(pedidoId).andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.message").value("CRM devolvió una respuesta no válida."));

        RESPUESTAS.remove(CLIENTE);
        emitir(pedidoId).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Cliente 3 no encontrado."));
        api.perform(get("/api/pedidos/{id}", pedidoId)).andExpect(jsonPath("$.estado").value("SERVIDO"));
    }

    @Test
    void elHistorialDeUnClienteSoloIncluyeSusPedidosYFacturas() throws Exception {
        long pedidoId = pedidoServido();
        long facturaId = leer(emitir(pedidoId).andExpect(status().isCreated())).path("id").asLong();

        // Lo que pide CRM para la ficha 360 (I6): todo del cliente 3 y nada de otros clientes.
        api.perform(get("/api/facturas").param("clienteId", "3")).andExpect(status().isOk())
                .andExpect(jsonPath("$[*].clienteId", org.hamcrest.Matchers.everyItem(
                        org.hamcrest.Matchers.is(3))))
                .andExpect(jsonPath("$[?(@.id == " + facturaId + ")].numero").isNotEmpty());
        api.perform(get("/api/pedidos").param("clienteId", "3")).andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id == " + pedidoId + ")].estado").value("FACTURADO"));
        api.perform(get("/api/facturas").param("clienteId", "1"))
                .andExpect(status().isOk()).andExpect(jsonPath("$").isEmpty());
        api.perform(get("/api/pedidos").param("clienteId", "1"))
                .andExpect(status().isOk()).andExpect(jsonPath("$").isEmpty());
    }

    /** Crea el pedido con CRM, RRHH e Inventario simulados y lo deja SERVIDO sin pasar por servir. */
    private long pedidoServido() throws Exception {
        long id = leer(api.perform(post("/api/pedidos").contentType(MediaType.APPLICATION_JSON).content("""
                {"clienteId":3,"comercialId":2,"lineas":[{"productoId":2,"cantidad":2,"descuento":0}]}
                """)).andExpect(status().isCreated())).path("id").asLong();
        transaccion.executeWithoutResult(tx -> pedidos.findById(id).orElseThrow()
                .cambiarEstado(EstadoPedidoVenta.SERVIDO));
        return id;
    }

    private ResultActions emitir(long pedidoId) throws Exception {
        return api.perform(post("/api/facturas").contentType(MediaType.APPLICATION_JSON)
                .content("{\"pedidoId\":" + pedidoId + "}"));
    }

    private JsonNode facturaDelHistorial(long id) throws Exception {
        for (JsonNode factura : leer(api.perform(get("/api/facturas").param("clienteId", "3")))) {
            if (factura.path("id").asLong() == id) return factura;
        }
        throw new AssertionError("La factura " + id + " no está en el historial.");
    }

    private JsonNode leer(ResultActions respuesta) throws Exception {
        return json.readTree(respuesta.andReturn().getResponse().getContentAsByteArray());
    }

    private static int correlativo(JsonNode factura) {
        String numero = factura.path("numero").asText();
        return Integer.parseInt(numero.substring(numero.lastIndexOf('-') + 1));
    }

    private static Respuesta ok(String cuerpo) {
        return new Respuesta(200, cuerpo, 0);
    }

    private static HttpServer arrancarProveedores() {
        try {
            HttpServer servidor = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
            servidor.createContext("/", intercambio -> {
                try (intercambio) {
                    Respuesta respuesta = RESPUESTAS.getOrDefault(intercambio.getRequestURI().getPath(),
                            new Respuesta(404, "{}", 0));
                    if (respuesta.demoraMs() > 0) {
                        Thread.sleep(respuesta.demoraMs());
                    }
                    byte[] cuerpo = respuesta.cuerpo().getBytes(StandardCharsets.UTF_8);
                    intercambio.getResponseHeaders().set("Content-Type", "application/json");
                    intercambio.sendResponseHeaders(respuesta.estado(), cuerpo.length);
                    intercambio.getResponseBody().write(cuerpo);
                } catch (InterruptedException error) {
                    Thread.currentThread().interrupt();
                } catch (IOException error) {
                    // El cliente ya cortó por timeout: no hay a quién responder.
                }
            });
            servidor.start();
            return servidor;
        } catch (IOException error) {
            throw new UncheckedIOException(error);
        }
    }

    private record Respuesta(int estado, String cuerpo, int demoraMs) {}
}
