package es.erpmeseta.ventas.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/**
 * Confirmar y servir con CRM e Inventario por HTTP (Sprint 2, paquete B).
 * Un servidor local simula CRM, RRHH e Inventario y aplica el contrato I2 acordado.
 */
@SpringBootTest(properties = {
        "ventas.catalogo.rest=true",
        "spring.datasource.url=jdbc:h2:mem:servir_rest_test;MODE=MySQL;DB_CLOSE_DELAY=-1"
})
@AutoConfigureMockMvc
@ActiveProfiles({"local", "test"})
class PedidoServirRestTest {
    private static final String DOS_LINEAS = """
            {"clienteId":3,"comercialId":2,"lineas":[
              {"productoId":2,"cantidad":2,"descuento":0},{"productoId":5,"cantidad":1,"descuento":0}]}
            """;
    private static final String UNA_LINEA = """
            {"clienteId":3,"comercialId":2,"lineas":[{"productoId":2,"cantidad":%d,"descuento":0}]}
            """;

    private static final Proveedores PROVEEDORES = new Proveedores();

    @Autowired MockMvc api;
    @Autowired ObjectMapper json;

    @DynamicPropertySource
    static void urls(DynamicPropertyRegistry propiedades) {
        String base = "http://127.0.0.1:" + PROVEEDORES.puerto();
        propiedades.add("crm.service.url", () -> base);
        propiedades.add("rrhh.service.url", () -> base);
        propiedades.add("inventario.service.url", () -> base);
    }

    @BeforeEach
    void reiniciar() {
        PROVEEDORES.reiniciar();
    }

    @AfterAll
    static void parar() {
        PROVEEDORES.parar();
    }

    @Test
    void confirmaConsultandoQueElClienteSigueActivoEnCrm() throws Exception {
        long id = crear(UNA_LINEA.formatted(2));
        accion(id, "confirmar").andExpect(status().isOk()).andExpect(jsonPath("$.estado").value("CONFIRMADO"));
        assertThat(PROVEEDORES.consultasCliente.get()).isGreaterThanOrEqualTo(2); // alta y confirmación
    }

    @Test
    void noConfirmaSiCrmDiceQueNoEstaActivoOSiNoResponde() throws Exception {
        long id = crear(UNA_LINEA.formatted(2));

        PROVEEDORES.cliente = "{\"id\":3,\"estado\":\"INACTIVO\"}";
        accion(id, "confirmar").andExpect(status().isConflict())
                .andExpect(jsonPath("$.message", containsString("ACTIVO")));

        PROVEEDORES.crmCaido = true;
        accion(id, "confirmar").andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.message", containsString("CRM")));
        estado(id, "BORRADOR");
    }

    @Test
    void sirveConUnaSalidaPorLineaConLaReferenciaPv() throws Exception {
        long id = crear(DOS_LINEAS);
        String numero = numero(id);
        accion(id, "confirmar").andExpect(status().isOk());

        accion(id, "servir").andExpect(status().isOk()).andExpect(jsonPath("$.estado").value("SERVIDO"));

        assertThat(PROVEEDORES.movimientos).extracting(Movimiento::productoId).containsExactly(2L, 5L);
        assertThat(PROVEEDORES.movimientos).extracting(Movimiento::referenciaLinea).doesNotHaveDuplicates();
        assertThat(PROVEEDORES.movimientos).allSatisfy(movimiento -> {
            assertThat(movimiento.referenciaExterna()).isEqualTo(numero);
            assertThat(movimiento.referenciaLinea()).startsWith(numero + "-");
            assertThat(movimiento.tipo()).isEqualTo("SALIDA");
            assertThat(movimiento.origen()).isEqualTo("VENTA");
            assertThat(movimiento.motivo()).isNotBlank();
        });
        assertThat(PROVEEDORES.stock).containsEntry(2L, 4).containsEntry(5L, 9);
    }

    @Test
    void sinStockDevuelve409SinEnviarSalidasYConservaConfirmado() throws Exception {
        long id = crear(UNA_LINEA.formatted(7));
        accion(id, "confirmar").andExpect(status().isOk());

        accion(id, "servir").andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Stock insuficiente del producto 2: disponible 6, solicitado 7."));

        estado(id, "CONFIRMADO");
        assertThat(PROVEEDORES.peticionesMovimiento.get()).isZero();
    }

    @Test
    void traduceElMensajeDeStockDeInventario() throws Exception {
        long id = crear(UNA_LINEA.formatted(5));
        accion(id, "confirmar").andExpect(status().isOk());
        // El producto aparenta stock, pero otra venta se lo lleva antes de que llegue la salida.
        PROVEEDORES.stockVisible = 10;
        PROVEEDORES.stock.put(2L, 2);

        accion(id, "servir").andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Stock insuficiente del producto 2: disponible 2, solicitado 5."));
        estado(id, "CONFIRMADO");
    }

    @Test
    void distingueProductoInactivoDeStockInsuficiente() throws Exception {
        long id = crear(UNA_LINEA.formatted(2));
        accion(id, "confirmar").andExpect(status().isOk());
        PROVEEDORES.productoInactivo = 2L;

        accion(id, "servir").andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("El producto 2 está inactivo y no admite movimientos."));

        estado(id, "CONFIRMADO");
        assertThat(PROVEEDORES.movimientos).isEmpty();
    }

    @Test
    void inventarioCaidoDevuelve503YConservaConfirmado() throws Exception {
        long id = crear(UNA_LINEA.formatted(2));
        accion(id, "confirmar").andExpect(status().isOk());
        PROVEEDORES.inventarioCaido = true;

        accion(id, "servir").andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.status").value(503))
                .andExpect(jsonPath("$.message", containsString("Inventario")));

        estado(id, "CONFIRMADO");
        assertThat(PROVEEDORES.movimientos).isEmpty();
    }

    @Test
    void falloTrasAceptarUnaLineaYReintentoSinDuplicar() throws Exception {
        long id = crear(DOS_LINEAS);
        accion(id, "confirmar").andExpect(status().isOk());
        PROVEEDORES.errorSinRegistrar = 5L; // Inventario falla con el producto 5 y no lo registra

        accion(id, "servir").andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.message", containsString("Ya se registró la salida de 1 de 2 líneas")));
        estado(id, "CONFIRMADO");
        accion(id, "cancelar").andExpect(status().isConflict())
                .andExpect(jsonPath("$.message", containsString("salidas registradas")));

        PROVEEDORES.errorSinRegistrar = null;
        accion(id, "servir").andExpect(status().isOk()).andExpect(jsonPath("$.estado").value("SERVIDO"));

        assertThat(PROVEEDORES.movimientos).extracting(Movimiento::productoId).containsExactly(2L, 5L);
        assertThat(PROVEEDORES.stock).containsEntry(2L, 4).containsEntry(5L, 9);
    }

    @Test
    void salidaSinRespuestaQueSiLlegoNoSeRepite() throws Exception {
        long id = crear(DOS_LINEAS);
        accion(id, "confirmar").andExpect(status().isOk());
        PROVEEDORES.demoraTrasRegistrar = 5L; // registra el producto 5 y tarda más de 3 s en responder

        accion(id, "servir").andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.message", containsString("no confirmó")));
        estado(id, "CONFIRMADO");

        PROVEEDORES.demoraTrasRegistrar = null;
        int peticionesAntes = PROVEEDORES.peticionesMovimiento.get();
        accion(id, "servir").andExpect(status().isOk()).andExpect(jsonPath("$.estado").value("SERVIDO"));

        assertThat(PROVEEDORES.peticionesMovimiento.get()).isEqualTo(peticionesAntes); // consultó, no reenvió
        assertThat(PROVEEDORES.movimientos).extracting(Movimiento::productoId).containsExactly(2L, 5L);
    }

    @Test
    void elReintentoRecibe200ConStockCeroAunqueLaSalidaNoEstabaVisibleEnElHistorial() throws Exception {
        long id = crear(UNA_LINEA.formatted(6));
        accion(id, "confirmar").andExpect(status().isOk());
        PROVEEDORES.errorTrasRegistrar = 2L;

        accion(id, "servir").andExpect(status().isServiceUnavailable());
        estado(id, "CONFIRMADO");
        assertThat(PROVEEDORES.stock).containsEntry(2L, 0);

        PROVEEDORES.errorTrasRegistrar = null;
        PROVEEDORES.historialVacio = true;
        accion(id, "servir").andExpect(status().isOk()).andExpect(jsonPath("$.estado").value("SERVIDO"));

        assertThat(PROVEEDORES.reintentosAceptados.get()).isEqualTo(1);
        assertThat(PROVEEDORES.peticionesMovimiento.get()).isEqualTo(2);
        assertThat(PROVEEDORES.movimientos).hasSize(1);
        assertThat(PROVEEDORES.stock).containsEntry(2L, 0);
    }

    @Test
    void transicionNoValidaNoLlamaAInventario() throws Exception {
        long id = crear(UNA_LINEA.formatted(2));

        accion(id, "servir").andExpect(status().isConflict())
                .andExpect(jsonPath("$.message", containsString("en estado BORRADOR")));
        assertThat(PROVEEDORES.peticionesMovimiento.get()).isZero();
    }

    private long crear(String pedido) throws Exception {
        String respuesta = api.perform(post("/api/pedidos").contentType(MediaType.APPLICATION_JSON).content(pedido))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return json.readTree(respuesta).path("id").asLong();
    }

    private ResultActions accion(long id, String accion) throws Exception {
        return api.perform(post("/api/pedidos/{id}/{accion}", id, accion));
    }

    private void estado(long id, String esperado) throws Exception {
        api.perform(get("/api/pedidos/{id}", id)).andExpect(jsonPath("$.estado").value(esperado));
    }

    private String numero(long id) throws Exception {
        JsonNode pedido = json.readTree(api.perform(get("/api/pedidos/{id}", id))
                .andReturn().getResponse().getContentAsString());
        return pedido.path("numero").asText();
    }

    record Movimiento(Long productoId, String tipo, String origen, int cantidad, String motivo,
                      String referenciaExterna, String referenciaLinea) {}

    /** CRM, RRHH e Inventario simulados en un único servidor HTTP local. */
    static final class Proveedores {
        private final HttpServer servidor;
        private final ObjectMapper json = new ObjectMapper();
        final Map<Long, Integer> stock = new ConcurrentHashMap<>();
        final List<Movimiento> movimientos = new ArrayList<>();
        final AtomicInteger peticionesMovimiento = new AtomicInteger();
        final AtomicInteger reintentosAceptados = new AtomicInteger();
        final AtomicInteger consultasCliente = new AtomicInteger();
        volatile String cliente;
        volatile boolean crmCaido;
        volatile boolean inventarioCaido;
        volatile Integer stockVisible;
        volatile Long errorSinRegistrar;
        volatile Long demoraTrasRegistrar;
        volatile Long errorTrasRegistrar;
        volatile Long productoInactivo;
        volatile boolean historialVacio;

        Proveedores() {
            try {
                servidor = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
            } catch (IOException error) {
                throw new UncheckedIOException(error);
            }
            servidor.createContext("/", this::atender);
            servidor.setExecutor(Executors.newFixedThreadPool(4));
            servidor.start();
        }

        int puerto() {
            return servidor.getAddress().getPort();
        }

        void parar() {
            servidor.stop(0);
        }

        synchronized void reiniciar() {
            stock.clear();
            stock.put(2L, 6);
            stock.put(5L, 10);
            movimientos.clear();
            peticionesMovimiento.set(0);
            reintentosAceptados.set(0);
            consultasCliente.set(0);
            cliente = "{\"id\":3,\"estado\":\"ACTIVO\",\"nif\":\"B37000003\",\"razonSocial\":\"Academia Tormes\"}";
            crmCaido = false;
            inventarioCaido = false;
            stockVisible = null;
            errorSinRegistrar = null;
            demoraTrasRegistrar = null;
            errorTrasRegistrar = null;
            productoInactivo = null;
            historialVacio = false;
        }

        private void atender(HttpExchange intercambio) throws IOException {
            try (intercambio) {
                String ruta = intercambio.getRequestURI().getPath();
                String metodo = intercambio.getRequestMethod();
                if (ruta.equals("/api/clientes/3")) {
                    consultasCliente.incrementAndGet();
                    responder(intercambio, crmCaido ? 503 : 200, crmCaido ? "{}" : cliente);
                } else if (ruta.equals("/api/empleados/2")) {
                    responder(intercambio, 200, "{\"id\":2,\"rol\":\"COMERCIAL\"}");
                } else if (ruta.startsWith("/api/productos/")) {
                    producto(intercambio, Long.valueOf(ruta.substring("/api/productos/".length())));
                } else if (ruta.equals("/api/movimientos") && metodo.equals("POST")) {
                    registrarMovimiento(intercambio);
                } else if (ruta.equals("/api/movimientos") && metodo.equals("GET")) {
                    listarMovimientos(intercambio);
                } else {
                    responder(intercambio, 404, "{}");
                }
            } catch (InterruptedException error) {
                Thread.currentThread().interrupt();
            }
        }

        private void producto(HttpExchange intercambio, Long id) throws IOException {
            if (inventarioCaido) {
                responder(intercambio, 503, "{}");
                return;
            }
            Integer disponible = stock.get(id);
            if (disponible == null) {
                responder(intercambio, 404, "{}");
                return;
            }
            int visible = stockVisible == null ? disponible : stockVisible;
            responder(intercambio, 200, "{\"id\":" + id + ",\"sku\":\"P-" + id + "\",\"nombre\":\"Producto " + id
                    + "\",\"precioVenta\":100.00,\"iva\":21,\"stockActual\":" + visible
                    + ",\"activo\":" + !id.equals(productoInactivo) + "}");
        }

        private void registrarMovimiento(HttpExchange intercambio) throws IOException, InterruptedException {
            peticionesMovimiento.incrementAndGet();
            Movimiento movimiento = json.readValue(intercambio.getRequestBody(), Movimiento.class);
            if (!"VENTA".equals(movimiento.origen()) || !"SALIDA".equals(movimiento.tipo())
                    || movimiento.motivo() == null || movimiento.motivo().isBlank()
                    || movimiento.referenciaExterna() == null || movimiento.referenciaLinea() == null
                    || movimiento.referenciaLinea().length() > 30) {
                responder(intercambio, 400, "{}");
                return;
            }
            if (inventarioCaido || movimiento.productoId().equals(errorSinRegistrar)) {
                responder(intercambio, 500, "{}");
                return;
            }
            int restante;
            synchronized (this) {
                int disponible = stock.getOrDefault(movimiento.productoId(), 0);
                var anterior = movimientos.stream().filter(m -> m.referenciaExterna().equals(movimiento.referenciaExterna())
                        && m.referenciaLinea().equals(movimiento.referenciaLinea())).findFirst();
                if (anterior.isPresent()) {
                    reintentosAceptados.incrementAndGet();
                    responderMovimiento(intercambio, 200, anterior.get(), disponible);
                    return;
                }
                if (movimiento.productoId().equals(productoInactivo)) {
                    responder(intercambio, 409, "{\"message\":\"El producto MON-024 está inactivo y no admite movimientos\"}");
                    return;
                }
                if (disponible < movimiento.cantidad()) {
                    responder(intercambio, 409, "{\"status\":409,\"error\":\"Conflict\",\"message\":\"Stock insuficiente"
                            + " para P-" + movimiento.productoId() + ": disponible " + disponible + ", solicitado "
                            + movimiento.cantidad() + "\",\"path\":\"/api/movimientos\"}");
                    return;
                }
                restante = disponible - movimiento.cantidad();
                stock.put(movimiento.productoId(), restante);
                movimientos.add(movimiento);
            }
            if (movimiento.productoId().equals(errorTrasRegistrar)) {
                responder(intercambio, 503, "{}");
                return;
            }
            if (movimiento.productoId().equals(demoraTrasRegistrar)) {
                Thread.sleep(4000);
            }
            responderMovimiento(intercambio, 201, movimiento, restante);
        }

        private void listarMovimientos(HttpExchange intercambio) throws IOException {
            Map<String, String> filtros = new HashMap<>();
            for (String parametro : intercambio.getRequestURI().getRawQuery().split("&")) {
                String[] par = parametro.split("=", 2);
                filtros.put(par[0], URLDecoder.decode(par[1], StandardCharsets.UTF_8));
            }
            if (!filtros.keySet().containsAll(List.of("productoId", "tipo", "referenciaExterna", "referenciaLinea"))) {
                responder(intercambio, 400, "{}");
                return;
            }
            List<Movimiento> delProducto;
            synchronized (this) {
                delProducto = historialVacio ? List.of() : movimientos.stream()
                        .filter(m -> m.productoId().toString().equals(filtros.get("productoId")))
                        .filter(m -> m.tipo().equals(filtros.get("tipo")))
                        .filter(m -> m.referenciaExterna().equals(filtros.get("referenciaExterna")))
                        .filter(m -> m.referenciaLinea().equals(filtros.get("referenciaLinea"))).toList();
            }
            responder(intercambio, 200, json.writeValueAsString(delProducto));
        }

        private void responderMovimiento(HttpExchange intercambio, int estado, Movimiento movimiento, int restante)
                throws IOException {
            ObjectNode cuerpo = json.valueToTree(movimiento);
            cuerpo.put("stockResultante", restante);
            responder(intercambio, estado, json.writeValueAsString(cuerpo));
        }

        private static void responder(HttpExchange intercambio, int estado, String cuerpo) throws IOException {
            byte[] bytes = cuerpo.getBytes(StandardCharsets.UTF_8);
            intercambio.getResponseHeaders().set("Content-Type", "application/json");
            intercambio.sendResponseHeaders(estado, bytes.length);
            intercambio.getResponseBody().write(bytes);
        }
    }
}
