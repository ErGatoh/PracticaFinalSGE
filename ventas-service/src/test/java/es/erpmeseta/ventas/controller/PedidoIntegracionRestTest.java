package es.erpmeseta.ventas.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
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

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.is;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "ventas.catalogo.rest=true",
        "spring.datasource.url=jdbc:h2:mem:pedidos_rest_test;MODE=MySQL;DB_CLOSE_DELAY=-1"
})
@AutoConfigureMockMvc
@ActiveProfiles({"local", "test"})
class PedidoIntegracionRestTest {
    private static final String CLIENTE = "/api/clientes/3";
    private static final String COMERCIAL = "/api/empleados/2";
    private static final String PRODUCTO = "/api/productos/2";
    private static final String PRECIO = "/api/pedidos/productos/2/precio";
    private static final String PEDIDO = """
            {"clienteId":3,"comercialId":2,"lineas":[{"productoId":2,"cantidad":2,"descuento":10}]}
            """;

    private static final Map<String, Respuesta> RESPUESTAS = new ConcurrentHashMap<>();
    private static final HttpServer PROVEEDORES = arrancarProveedores();

    @Autowired MockMvc api;
    @Autowired ObjectMapper json;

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
        RESPUESTAS.put(CLIENTE, ok("{\"id\":3,\"estado\":\"ACTIVO\",\"razonSocial\":\"Academia Tormes\"}"));
        RESPUESTAS.put(COMERCIAL, ok("{\"id\":2,\"rol\":\"COMERCIAL\",\"activo\":true}"));
        RESPUESTAS.put(PRODUCTO, ok(producto("149.90")));
    }

    @AfterAll
    static void pararProveedores() {
        PROVEEDORES.stop(0);
    }

    @Test
    void conservaPrecioHistoricoHastaEditar() throws Exception {
        String descripcion = "X".repeat(500);
        RESPUESTAS.put(PRODUCTO, ok(producto("149.90").replace("\"stockActual\":6",
                "\"descripcion\":\"" + descripcion + "\",\"stockActual\":6")));
        api.perform(get(PRECIO)).andExpect(status().isOk())
                .andExpect(jsonPath("$.precioUnitario").value(149.90))
                .andExpect(jsonPath("$.iva").value(21));
        long id = obtenerId(crear()
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.estado").value("BORRADOR"))
                .andExpect(jsonPath("$.lineas[0].descripcion").value(descripcion))
                .andExpect(jsonPath("$.lineas[0].precioUnitario").value(149.90))
                .andExpect(jsonPath("$.total").value(326.48)));

        RESPUESTAS.put(PRODUCTO, ok(producto("200.00")));
        api.perform(get("/api/pedidos/{id}", id)).andExpect(status().isOk())
                .andExpect(jsonPath("$.lineas[0].descripcion").value(descripcion))
                .andExpect(jsonPath("$.lineas[0].precioUnitario").value(149.90));

        api.perform(put("/api/pedidos/{id}", id).contentType(MediaType.APPLICATION_JSON).content(PEDIDO))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id))
                .andExpect(jsonPath("$.lineas[0].descripcion").value("Monitor 24 pulgadas"))
                .andExpect(jsonPath("$.lineas[0].precioUnitario").value(200.00))
                .andExpect(jsonPath("$.total").value(435.60));
    }

    @Test
    void rechazaImporteFueraDeRango() throws Exception {
        long id = obtenerId(crear().andExpect(status().isCreated()));
        RESPUESTAS.put(PRODUCTO, ok(producto("45000000000000000.00")));
        String pedidoExcesivo = PEDIDO.replace("\"descuento\":10", "\"descuento\":0");

        api.perform(post("/api/pedidos").contentType(MediaType.APPLICATION_JSON).content(pedidoExcesivo))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("importe")));
        api.perform(put("/api/pedidos/{id}", id).contentType(MediaType.APPLICATION_JSON).content(pedidoExcesivo))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("importe")));
        api.perform(get("/api/pedidos/{id}", id)).andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("BORRADOR"))
                .andExpect(jsonPath("$.total").value(326.48));
    }

    @Test
    void filtraPedidosPorClienteSinProveedores() throws Exception {
        crear().andExpect(status().isCreated());
        RESPUESTAS.put("/api/clientes/1", ok("{\"estado\":\"ACTIVO\"}"));
        api.perform(post("/api/pedidos").contentType(MediaType.APPLICATION_JSON)
                        .content(PEDIDO.replace("\"clienteId\":3", "\"clienteId\":1")))
                .andExpect(status().isCreated());
        RESPUESTAS.clear();
        api.perform(get("/api/pedidos").param("clienteId", "3")).andExpect(status().isOk())
                .andExpect(jsonPath("$").isNotEmpty())
                .andExpect(jsonPath("$[*].clienteId", everyItem(is(3))));
    }

    @ParameterizedTest
    @CsvSource({"/api/clientes/3, Cliente", "/api/empleados/2, Empleado", "/api/productos/2, Producto"})
    void traduceLasReferenciasInexistentes(String ruta, String recurso) throws Exception {
        RESPUESTAS.remove(ruta);
        crear().andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message", containsString(recurso)));
    }

    @Test
    void rechazaClienteLeadYEmpleadoSinRolComercial() throws Exception {
        RESPUESTAS.put(CLIENTE, ok("{\"estado\":\"LEAD\"}"));
        crear().andExpect(status().isConflict()).andExpect(jsonPath("$.message", containsString("ACTIVO")));
        RESPUESTAS.put(CLIENTE, ok("{\"estado\":\"ACTIVO\"}"));
        RESPUESTAS.put(COMERCIAL, ok("{\"rol\":\"DIRECCION\"}"));
        crear().andExpect(status().isConflict()).andExpect(jsonPath("$.message", containsString("COMERCIAL")));
    }

    @Test
    void conservaBorradorSiFallaRrhh() throws Exception {
        long id = obtenerId(crear().andExpect(status().isCreated()));
        RESPUESTAS.put(COMERCIAL, new Respuesta(503, "{}", 0));
        crear().andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.message", containsString("RRHH")));
        RESPUESTAS.put(COMERCIAL, new Respuesta(200, "{\"rol\":\"COMERCIAL\"}", 4000));
        api.perform(put("/api/pedidos/{id}", id).contentType(MediaType.APPLICATION_JSON)
                        .content(PEDIDO.replace("\"cantidad\":2", "\"cantidad\":1")))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.message", containsString("RRHH")));
        api.perform(get("/api/pedidos/{id}", id)).andExpect(status().isOk())
                .andExpect(jsonPath("$.lineas[0].cantidad").value(2));
    }

    @Test
    void manejaErroresAlConsultarPrecio() throws Exception {
        RESPUESTAS.put(PRODUCTO, ok("{\"nombre\":\"Monitor\",\"iva\":21}"));
        api.perform(get(PRECIO)).andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.message", containsString("Inventario")));
        RESPUESTAS.remove(PRODUCTO);
        api.perform(get(PRECIO)).andExpect(status().isNotFound());
        RESPUESTAS.put(PRODUCTO, new Respuesta(409, "{\"message\":\"interno\"}", 0));
        api.perform(get(PRECIO)).andExpect(status().isConflict())
                .andExpect(jsonPath("$.message", containsString("Inventario")));
    }

    private ResultActions crear() throws Exception {
        return api.perform(post("/api/pedidos").contentType(MediaType.APPLICATION_JSON).content(PEDIDO));
    }

    private long obtenerId(ResultActions resultado) throws Exception {
        return json.readTree(resultado.andReturn().getResponse().getContentAsByteArray()).get("id").asLong();
    }

    private static String producto(String precio) {
        return "{\"id\":2,\"sku\":\"MON-024\",\"nombre\":\"Monitor 24 pulgadas\",\"precioVenta\":"
                + precio + ",\"iva\":21,\"stockActual\":6,\"activo\":true}";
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
