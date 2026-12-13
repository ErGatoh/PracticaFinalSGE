package es.erpmeseta.ventas.client;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import es.erpmeseta.ventas.exception.ErrorVentas;
import es.erpmeseta.ventas.exception.ErrorVentas.Tipo;
import java.math.BigDecimal;
import java.net.http.HttpClient;
import java.time.Duration;
import java.util.Optional;
import java.util.Set;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

@Component
@ConditionalOnProperty(name = "ventas.catalogo.rest", havingValue = "true")
class CatalogoVentasRest implements CatalogoVentas, DatosFiscales {
    private static final Duration TIMEOUT = Duration.ofSeconds(3);
    private static final Set<String> ESTADOS_CLIENTE = Set.of("ACTIVO", "LEAD", "INACTIVO");
    private static final Set<Integer> TIPOS_IVA = Set.of(4, 10, 21);

    private final RestClient crm;
    private final RestClient rrhh;
    private final RestClient inventario;

    CatalogoVentasRest(RestClient.Builder builder,
                      @Value("${crm.service.url}") String crmUrl,
                      @Value("${rrhh.service.url}") String rrhhUrl,
                      @Value("${inventario.service.url}") String inventarioUrl) {
        var http = HttpClient.newBuilder().connectTimeout(TIMEOUT).build();
        var peticiones = new JdkClientHttpRequestFactory(http);
        peticiones.setReadTimeout(TIMEOUT);
        builder.requestFactory(peticiones);
        crm = builder.clone().baseUrl(crmUrl).build();
        rrhh = builder.clone().baseUrl(rrhhUrl).build();
        inventario = builder.baseUrl(inventarioUrl).build();
    }

    @Override
    public Optional<Cliente> buscarCliente(Long id) {
        return consultar(crm, "CRM", "/api/clientes/{id}", id, ClienteCrm.class).map(cliente -> {
            if (cliente.estado() == null || !ESTADOS_CLIENTE.contains(cliente.estado())) {
                throw respuestaInvalida("CRM");
            }
            return new Cliente("ACTIVO".equals(cliente.estado()));
        });
    }

    /** I1 al facturar: la factura guarda el NIF y la razón social que CRM tiene en ese momento. */
    @Override
    public Optional<ClienteFiscal> buscar(Long clienteId) {
        return consultar(crm, "CRM", "/api/clientes/{id}", clienteId, ClienteCrm.class).map(cliente -> {
            if (esTextoInvalido(cliente.nif(), 20) || esTextoInvalido(cliente.razonSocial(), 255)) {
                throw respuestaInvalida("CRM");
            }
            return new ClienteFiscal(cliente.nif().strip(), cliente.razonSocial().strip());
        });
    }

    /** Las columnas de la factura no admiten vacíos ni textos más largos. */
    private static boolean esTextoInvalido(String texto, int maximo) {
        return texto == null || texto.isBlank() || texto.strip().length() > maximo;
    }

    @Override
    public Optional<Comercial> buscarComercial(Long id) {
        return consultar(rrhh, "RRHH", "/api/empleados/{id}", id, EmpleadoRrhh.class).map(empleado -> {
            if (empleado.rol() == null || empleado.rol().isBlank()) {
                throw respuestaInvalida("RRHH");
            }
            return new Comercial(empleado.rol());
        });
    }

    @Override
    public Optional<Producto> buscarProducto(Long id) {
        return consultar(inventario, "Inventario", "/api/productos/{id}", id, ProductoInventario.class)
                .map(this::convertirProducto);
    }

    private Producto convertirProducto(ProductoInventario producto) {
        String descripcion = producto.descripcion();
        if (descripcion == null || descripcion.isBlank()) {
            descripcion = producto.nombre();
        }
        BigDecimal precio = producto.precioVenta();
        Integer iva = producto.iva();
        if (descripcion == null || descripcion.isBlank() || descripcion.length() > 500
                || precio == null || precio.signum() <= 0 || precio.stripTrailingZeros().scale() > 2
                || precio.compareTo(new BigDecimal("100000000000000000")) >= 0
                || iva == null || !TIPOS_IVA.contains(iva)) {
            throw respuestaInvalida("Inventario");
        }
        return new Producto(descripcion, precio, iva);
    }

    private <T> Optional<T> consultar(RestClient cliente, String servicio, String ruta, Long id, Class<T> tipo) {
        try {
            T respuesta = cliente.get().uri(ruta, id).retrieve().body(tipo);
            if (respuesta == null) {
                throw respuestaInvalida(servicio);
            }
            return Optional.of(respuesta);
        } catch (HttpClientErrorException.NotFound error) {
            return Optional.empty();
        } catch (HttpClientErrorException.Conflict error) {
            throw new ErrorVentas(Tipo.CONFLICTO, servicio + " rechazó la consulta de la referencia " + id + ".");
        } catch (RestClientException error) {
            throw new ErrorVentas(Tipo.DEPENDENCIA_NO_DISPONIBLE,
                    "No se pudo consultar " + servicio + ". Inténtalo más tarde.");
        }
    }

    private ErrorVentas respuestaInvalida(String servicio) {
        return new ErrorVentas(Tipo.DEPENDENCIA_NO_DISPONIBLE, servicio + " devolvió una respuesta no válida.");
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record ClienteCrm(String estado, String nif, String razonSocial) {}

    // I3 usa el rol; el formato definitivo debe confirmarse con RRHH.
    @JsonIgnoreProperties(ignoreUnknown = true)
    private record EmpleadoRrhh(String rol) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record ProductoInventario(String nombre, String descripcion, BigDecimal precioVenta, Integer iva) {}
}
